package com.automation.framework;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.testng.SkipException;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;
import com.automation.core.driver.BrowserType;
import com.automation.core.driver.DeviceProfile;
import com.automation.core.driver.DriverFactory;
import com.automation.framework.support.FixtureServer;

/** Device list and real emulation in the browser, against the local {@link FixtureServer}. */
public class MobileEmulationSelfTest {

    private FixtureServer server;

    @BeforeClass(alwaysRun = true)
    public void startServer() throws IOException {
        server = FixtureServer.start();
    }

    @AfterClass(alwaysRun = true)
    public void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test(groups = {"framework"}, description = "Danh sách thiết bị đọc đủ và đúng từ devices.properties")
    public void verifyDeviceListIsComplete() {
        List<DeviceProfile> devices = DeviceProfile.all();

        assertThat(devices).extracting(DeviceProfile::id).contains("iphone-14", "pixel-7", "ipad-air");
        assertThat(devices).allSatisfy(d -> {
            assertThat(d.id()).as("id").matches("[a-z0-9-]+");
            assertThat(d.width()).as("%s width", d.id()).isBetween(200, 2000);
            assertThat(d.pixelRatio()).as("%s pixel ratio", d.id()).isBetween(1.0, 4.0);
            assertThat(d.userAgent()).as("%s user agent", d.id()).contains("Mobile");
        });
        assertThatThrownBy(() -> DeviceProfile.of("nokia-3310"))
                .hasMessageContaining("Unknown device 'nokia-3310'").hasMessageContaining("iphone-14");
    }

    @Test(groups = {"framework"}, description = "Chrome/Edge giả lập đúng màn hình, độ nét, cảm ứng và user agent")
    public void verifyBrowserEmulatesThePhone() {
        BrowserType browser = BrowserType.from(ConfigManager.getInstance().get(ConfigKeys.BROWSER, "chrome"));
        DeviceProfile iphone = DeviceProfile.of("iphone-14");
        if (browser == BrowserType.FIREFOX) {
            assertThatThrownBy(() -> DriverFactory.createDriver(browser, iphone))
                    .hasMessageContaining("Chrome or Edge");
            throw new SkipException("Firefox cannot emulate devices");
        }
        WebDriver driver = DriverFactory.createDriver(browser, iphone);
        try {
            driver.get(server.url("/good"));
            @SuppressWarnings("unchecked")
            Map<String, Object> page = (Map<String, Object>) ((JavascriptExecutor) driver).executeScript(
                    "return {width: window.innerWidth, ratio: window.devicePixelRatio, agent: navigator.userAgent,"
                            + " touch: matchMedia('(pointer: coarse)').matches};");

            assertThat(((Number) page.get("width")).intValue()).as("Chiều rộng màn hình (CSS px)").isEqualTo(390);
            assertThat(((Number) page.get("ratio")).doubleValue()).as("devicePixelRatio").isEqualTo(3.0);
            assertThat(page.get("agent")).asString().as("User agent").contains("iPhone");
            assertThat(page.get("touch")).as("Màn hình cảm ứng (pointer: coarse)").isEqualTo(true);
        } finally {
            driver.quit();
        }
    }
}
