package com.automation.sites.skyline.data;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One row of the 7-day forecast.
 *
 * @param label      "Hôm nay", "Ngày mai" or the date for later days
 * @param date       e.g. "14 thg 12"
 * @param selected   the row is the selected day (marked with ✓)
 * @param rainChance precipitation probability in %
 * @param rainMm     precipitation amount in mm
 * @param high       max temperature in the unit currently shown
 * @param low        min temperature in the unit currently shown
 */
public record DayForecast(String label, String date, boolean selected, String condition,
                          int rainChance, double rainMm, int high, int low) {

    public static final String SELECTED_MARK = "✓";
    private static final Pattern RAIN = Pattern.compile("(\\d+)\\s*%\\s*\\(\\s*([\\d.]+)\\s*mm\\s*\\)");
    private static final Pattern TEMP = Pattern.compile("(-?\\d+)\\s*°");

    public static DayForecast parse(String nameText, String dateText, String conditionText, String rainText,
                                    String highText, String lowText) {
        Matcher rain = RAIN.matcher(rainText);
        if (!rain.find()) {
            throw new IllegalStateException("Unexpected rain text: '" + rainText + "'");
        }
        return new DayForecast(nameText.replace(SELECTED_MARK, "").trim(), dateText.trim(),
                nameText.contains(SELECTED_MARK), conditionText.trim(), Integer.parseInt(rain.group(1)),
                Double.parseDouble(rain.group(2)), temperature(highText), temperature(lowText));
    }

    private static int temperature(String text) {
        Matcher m = TEMP.matcher(text);
        if (!m.find()) {
            throw new IllegalStateException("Unexpected temperature text: '" + text + "'");
        }
        return Integer.parseInt(m.group(1));
    }
}
