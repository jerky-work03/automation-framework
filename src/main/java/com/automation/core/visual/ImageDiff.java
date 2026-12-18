package com.automation.core.visual;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Pixel comparison of two images. A pixel differs when one of its colour channels differs by more than
 * {@code tolerance} (0-255): anti-aliasing noise stays below it, a real change does not.
 * Pixels inside an ignored region are never compared.
 */
public final class ImageDiff {

    private static final int DIFF_COLOR = new Color(230, 30, 30).getRGB();

    private ImageDiff() {
    }

    /**
     * @param ignored regions in image pixels, left out of the comparison
     * @return differing pixels and an image showing them in red over a faded copy of {@code actual}
     */
    public static Result compare(BufferedImage expected, BufferedImage actual, int tolerance,
                                 List<Rectangle> ignored) {
        int width = Math.max(expected.getWidth(), actual.getWidth());
        int height = Math.max(expected.getHeight(), actual.getHeight());
        BufferedImage diff = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        long differing = 0;
        long compared = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean inBoth = x < expected.getWidth() && y < expected.getHeight()
                        && x < actual.getWidth() && y < actual.getHeight();
                int base = x < actual.getWidth() && y < actual.getHeight() ? actual.getRGB(x, y) : 0xFFFFFF;
                if (isIgnored(x, y, ignored)) {
                    diff.setRGB(x, y, fade(base, 0x9090C0));
                    continue;
                }
                compared++;
                if (!inBoth || differs(expected.getRGB(x, y), actual.getRGB(x, y), tolerance)) {
                    differing++;
                    diff.setRGB(x, y, DIFF_COLOR);
                } else {
                    diff.setRGB(x, y, fade(base, 0xFFFFFF));
                }
            }
        }
        boolean sameSize = expected.getWidth() == actual.getWidth() && expected.getHeight() == actual.getHeight();
        return new Result(differing, compared, sameSize, diff);
    }

    static boolean differs(int rgb1, int rgb2, int tolerance) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs(((rgb1 >> shift) & 0xFF) - ((rgb2 >> shift) & 0xFF)) > tolerance) {
                return true;
            }
        }
        return false;
    }

    private static boolean isIgnored(int x, int y, List<Rectangle> ignored) {
        for (Rectangle r : ignored) {
            if (r.contains(x, y)) {
                return true;
            }
        }
        return false;
    }

    /** Mixes a pixel 3:1 with {@code tint}, so red differences stand out. */
    private static int fade(int rgb, int tint) {
        int r = (((rgb >> 16) & 0xFF) + 3 * ((tint >> 16) & 0xFF)) / 4;
        int g = (((rgb >> 8) & 0xFF) + 3 * ((tint >> 8) & 0xFF)) / 4;
        int b = ((rgb & 0xFF) + 3 * (tint & 0xFF)) / 4;
        return (r << 16) | (g << 8) | b;
    }

    /** Outcome of {@link #compare}. */
    public record Result(long differingPixels, long comparedPixels, boolean sameSize, BufferedImage diffImage) {

        /** Share of compared pixels that differ, 0..1. */
        public double ratio() {
            return comparedPixels == 0 ? 0 : (double) differingPixels / comparedPixels;
        }

        public boolean matches(double maxRatio) {
            return sameSize && ratio() <= maxRatio;
        }
    }
}
