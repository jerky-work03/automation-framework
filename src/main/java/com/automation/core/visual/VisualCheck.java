package com.automation.core.visual;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Platform;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.testng.SkipException;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;
import com.automation.core.driver.DriverManager;
import com.automation.core.reporting.AllureAttachments;
import com.automation.core.waits.WaitUtils;

import io.qameta.allure.Allure;

/**
 * Visual regression: compares a screenshot of the page (viewport) or of one element with a baseline image.
 * <ul>
 *   <li>Baselines: {@code <visual.baseline.dir>/<site>/<browser>-<os>-<screen>/<name>.png}, screen = window size
 *       or device id. Browsers and operating systems render fonts differently: each combination has its own.</li>
 *   <li>No baseline yet: the screenshot becomes the baseline and the test is SKIPPED, so a person reviews it
 *       before committing. On CI it goes to {@code target/visual/new-baselines/} (uploaded as an artifact).</li>
 *   <li>{@code -Dvisual.update=true}: replaces the baselines with the new screenshots (after a wanted change).</li>
 *   <li>Mismatch: fails with expected / actual / diff images attached to Allure and saved in
 *       {@code target/visual/failures/}.</li>
 * </ul>
 * Before each screenshot: animations, transitions, the text cursor and scrollbars are turned off, and web fonts
 * and images are waited for.
 */
public final class VisualCheck {

    private static final Logger LOG = LogManager.getLogger(VisualCheck.class);
    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9_-]{0,79}");
    private static final Path OUTPUT = Path.of("target", "visual");
    private static final String STABILIZE_SCRIPT = String.join("\n",
            "if (!document.getElementById('visual-check-style')) {",
            "  const s = document.createElement('style');",
            "  s.id = 'visual-check-style';",
            "  s.textContent = '*, *::before, *::after { animation: none !important; transition: none !important;'",
            "    + ' caret-color: transparent !important; } html { scrollbar-width: none; }'",
            "    + ' ::-webkit-scrollbar { display: none; }';",
            "  document.head.appendChild(s);",
            "}",
            "if (document.activeElement) { document.activeElement.blur(); }");
    /** Waits for web fonts and for every image still loading. */
    private static final String CONTENT_READY_SCRIPT = String.join("\n",
            "const done = arguments[arguments.length - 1];",
            "const images = Array.from(document.images).filter(i => !i.complete)",
            "  .map(i => new Promise(r => { i.addEventListener('load', r); i.addEventListener('error', r); }));",
            "Promise.all([document.fonts.ready, ...images]).then(() => done(true));");
    private static final String RECT_SCRIPT = "const r = arguments[0].getBoundingClientRect();"
            + " return [r.left, r.top, r.width, r.height, window.innerWidth];";

    private VisualCheck() {
    }

    /** Compares the visible part of the page. */
    public static void page(String name, By... ignored) {
        check(name, null, ignored);
    }

    /** Compares one element (it is scrolled into view first). */
    public static void element(String name, By element, By... ignored) {
        check(name, element, ignored);
    }

    private static void check(String name, By element, By... ignored) {
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Visual name must be lower-case a-z, 0-9, - or _: '" + name + "'");
        }
        ConfigManager config = ConfigManager.getInstance();
        WebDriver driver = DriverManager.getDriver();
        Allure.step("Visual check '" + name + "'", () -> {
            stabilize(driver);
            Capture capture = capture(driver, element, ignored);
            Path relative = Path.of(config.getRequired(ConfigKeys.SITE), variant(driver, config), name + ".png");
            compare(config, relative, capture);
        });
    }

    private static void compare(ConfigManager config, Path relative, Capture capture) throws IOException {
        Path baseline = Path.of(config.get(ConfigKeys.VISUAL_BASELINE_DIR, "src/test/resources/visual"))
                .resolve(relative);
        boolean update = config.getBoolean(ConfigKeys.VISUAL_UPDATE, false);
        if (update || !Files.isRegularFile(baseline)) {
            Path target = isCi() ? OUTPUT.resolve("new-baselines").resolve(relative) : baseline;
            write(capture.image(), target);
            attach("New baseline", capture.image());
            String message = (update ? "Baseline updated: " : "No baseline yet, saved the screenshot as ")
                    + slashes(target) + " - review it, then commit it to " + slashes(baseline);
            LOG.warn(message);
            throw new SkipException(message);
        }

        BufferedImage expected = ImageIO.read(baseline.toFile());
        int tolerance = config.getInt(ConfigKeys.VISUAL_TOLERANCE, 16);
        double maxRatio = Double.parseDouble(config.get(ConfigKeys.VISUAL_MAX_DIFF_RATIO, "0.001"));
        ImageDiff.Result result = ImageDiff.compare(expected, capture.image(), tolerance, capture.ignored());
        String summary = String.format(Locale.ROOT, "%s: %d of %d pixels differ (%.3f%%, allowed %.3f%%)%s",
                slashes(relative), result.differingPixels(), result.comparedPixels(), result.ratio() * 100,
                maxRatio * 100,
                result.sameSize() ? "" : String.format(Locale.ROOT, ", size %dx%d instead of %dx%d",
                        capture.image().getWidth(), capture.image().getHeight(),
                        expected.getWidth(), expected.getHeight()));
        LOG.info("Visual {}", summary);
        if (result.matches(maxRatio)) {
            return;
        }
        Path failures = OUTPUT.resolve("failures").resolve(relative.getParent());
        String base = relative.getFileName().toString().replace(".png", "");
        write(capture.image(), failures.resolve(base + "-actual.png"));
        write(result.diffImage(), failures.resolve(base + "-diff.png"));
        attach("Expected (baseline)", expected);
        attach("Actual", capture.image());
        attach("Diff (red = different)", result.diffImage());
        throw new AssertionError("Visual difference in " + summary
                + ". If the change is wanted, run again with -Dvisual.update=true and commit the new baseline.");
    }

    private static void stabilize(WebDriver driver) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript(STABILIZE_SCRIPT);
        js.executeAsyncScript(CONTENT_READY_SCRIPT);
    }

    private static Capture capture(WebDriver driver, By element, By... ignored) throws IOException {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        BufferedImage image;
        double originX = 0;
        double originY = 0;
        double scale;
        if (element == null) {
            image = toImage(((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES));
            Object innerWidth = js.executeScript("return window.innerWidth;");
            scale = image.getWidth() / ((Number) innerWidth).doubleValue();
        } else {
            WebElement target = WaitUtils.visible(element);
            js.executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", target);
            List<?> rect = (List<?>) js.executeScript(RECT_SCRIPT, target);
            image = toImage(target.getScreenshotAs(OutputType.BYTES));
            originX = number(rect, 0);
            originY = number(rect, 1);
            scale = image.getWidth() / Math.max(1, number(rect, 2));
        }
        List<Rectangle> regions = new ArrayList<>();
        for (By locator : ignored) {
            for (WebElement hidden : driver.findElements(locator)) {
                List<?> r = (List<?>) js.executeScript(RECT_SCRIPT, hidden);
                regions.add(new Rectangle((int) Math.floor((number(r, 0) - originX) * scale),
                        (int) Math.floor((number(r, 1) - originY) * scale),
                        (int) Math.ceil(number(r, 2) * scale) + 1, (int) Math.ceil(number(r, 3) * scale) + 1));
            }
        }
        return new Capture(image, regions);
    }

    /**
     * e.g. "chrome-windows-1920x1080" or "chrome-linux-iphone-14". Browser and OS come from the browser itself,
     * so a Grid run gets the Grid's OS.
     */
    private static String variant(WebDriver driver, ConfigManager config) {
        Capabilities caps = ((HasCapabilities) driver).getCapabilities();
        String browser = Map.of("microsoftedge", "edge").getOrDefault(
                caps.getBrowserName().toLowerCase(Locale.ROOT), caps.getBrowserName().toLowerCase(Locale.ROOT));
        String device = config.get(ConfigKeys.DEVICE, "").trim();
        String screen = device.isEmpty()
                ? config.getInt(ConfigKeys.WINDOW_WIDTH, 1920) + "x" + config.getInt(ConfigKeys.WINDOW_HEIGHT, 1080)
                : device;
        return browser + "-" + os(caps.getPlatformName()) + "-" + screen;
    }

    private static String os(Platform platform) {
        if (platform == null) {
            return "unknown";
        }
        for (Platform family : List.of(Platform.WINDOWS, Platform.MAC, Platform.LINUX)) {
            if (platform.is(family)) {
                return family.name().toLowerCase(Locale.ROOT);
            }
        }
        return platform.name().toLowerCase(Locale.ROOT);
    }

    private static String slashes(Path path) {
        return path.toString().replace('\\', '/');
    }

    private static double number(List<?> values, int index) {
        return ((Number) values.get(index)).doubleValue();
    }

    private static boolean isCi() {
        return "true".equalsIgnoreCase(System.getenv("CI"));
    }

    private static BufferedImage toImage(byte[] png) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (image == null) {
            throw new IOException("Screenshot is not a readable PNG");
        }
        return image;
    }

    private static void write(BufferedImage image, Path file) {
        try {
            Files.createDirectories(file.getParent());
            ImageIO.write(image, "png", file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file, e);
        }
    }

    private static void attach(String name, BufferedImage image) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            AllureAttachments.png(name, out.toByteArray());
        } catch (IOException e) {
            LOG.warn("Cannot attach '{}': {}", name, e.getMessage());
        }
    }

    private record Capture(BufferedImage image, List<Rectangle> ignored) {
    }
}
