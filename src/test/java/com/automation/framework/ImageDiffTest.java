package com.automation.framework;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

import org.testng.annotations.Test;

import com.automation.core.visual.ImageDiff;

/** Self-tests of the pixel comparison used by VisualCheck - no browser needed. */
public class ImageDiffTest {

    private static final int TOLERANCE = 16;

    private static BufferedImage image(int width, int height, Color color) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        return img;
    }

    private static BufferedImage withBox(BufferedImage source, Rectangle box, Color color) {
        BufferedImage copy = image(source.getWidth(), source.getHeight(), Color.WHITE);
        Graphics2D g = copy.createGraphics();
        g.drawImage(source, 0, 0, null);
        g.setColor(color);
        g.fill(box);
        g.dispose();
        return copy;
    }

    @Test(groups = {"framework"}, description = "Ảnh giống nhau thì không có pixel khác")
    public void verifyIdenticalImagesMatch() {
        BufferedImage img = image(100, 50, Color.WHITE);

        ImageDiff.Result result = ImageDiff.compare(img, image(100, 50, Color.WHITE), TOLERANCE, List.of());

        assertThat(result.differingPixels()).as("Pixel khác").isZero();
        assertThat(result.matches(0)).as("Khớp tuyệt đối").isTrue();
    }

    @Test(groups = {"framework"}, description = "Sai lệch màu nhỏ (khử răng cưa) nằm trong ngưỡng cho phép")
    public void verifySmallColourNoiseIsTolerated() {
        ImageDiff.Result result = ImageDiff.compare(image(10, 10, new Color(200, 200, 200)),
                image(10, 10, new Color(210, 195, 200)), TOLERANCE, List.of());

        assertThat(result.differingPixels()).as("Pixel khác khi lệch <= ngưỡng").isZero();
    }

    @Test(groups = {"framework"}, description = "Thay đổi thật được đếm đúng số pixel và tô đỏ")
    public void verifyRealChangeIsCountedAndMarked() {
        BufferedImage expected = image(100, 100, Color.WHITE);
        BufferedImage actual = withBox(expected, new Rectangle(10, 10, 5, 4), Color.BLUE);

        ImageDiff.Result result = ImageDiff.compare(expected, actual, TOLERANCE, List.of());

        assertThat(result.differingPixels()).as("Pixel khác").isEqualTo(20);
        assertThat(result.ratio()).as("Tỉ lệ khác").isEqualTo(0.002);
        assertThat(result.matches(0.001)).as("Vượt ngưỡng 0.1%").isFalse();
        assertThat(new Color(result.diffImage().getRGB(12, 12)).getRed()).as("Pixel khác được tô đỏ")
                .isGreaterThan(200);
        assertThat(new Color(result.diffImage().getRGB(50, 50)).getBlue()).as("Pixel giống nhau bị làm mờ")
                .isGreaterThan(200);
    }

    @Test(groups = {"framework"}, description = "Vùng được bỏ qua không bị so sánh")
    public void verifyIgnoredRegionIsSkipped() {
        BufferedImage expected = image(100, 100, Color.WHITE);
        BufferedImage actual = withBox(expected, new Rectangle(10, 10, 20, 20), Color.BLACK);

        ImageDiff.Result result = ImageDiff.compare(expected, actual, TOLERANCE,
                List.of(new Rectangle(5, 5, 30, 30)));

        assertThat(result.differingPixels()).as("Pixel khác ngoài vùng bỏ qua").isZero();
        assertThat(result.comparedPixels()).as("Pixel được so sánh").isEqualTo(10_000 - 900);
    }

    @Test(groups = {"framework"}, description = "Ảnh khác kích thước không bao giờ được coi là khớp")
    public void verifyDifferentSizeNeverMatches() {
        ImageDiff.Result result = ImageDiff.compare(image(100, 100, Color.WHITE), image(100, 101, Color.WHITE),
                TOLERANCE, List.of());

        assertThat(result.sameSize()).as("Cùng kích thước").isFalse();
        assertThat(result.matches(0.5)).as("Khớp dù tỉ lệ khác rất nhỏ").isFalse();
        assertThat(result.differingPixels()).as("Hàng pixel thừa").isEqualTo(100);
    }
}
