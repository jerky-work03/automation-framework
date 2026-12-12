package com.automation.utils;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Reads an Excel sheet (.xlsx / .xls) where row 1 is the header.
 * Every data row becomes a {@code Map<header, cellText>}; blank rows are skipped.
 * Cells are returned exactly as Excel displays them (numbers, dates, formula results).
 */
public final class ExcelReader {

    private ExcelReader() {
    }

    public static List<Map<String, String>> readSheet(String classpathPath, String sheetName) {
        try (InputStream in = TestDataPaths.open(classpathPath)) {
            return readSheet(in, sheetName, classpathPath);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read Excel file " + classpathPath, e);
        }
    }

    /** Reads from any stream (useful for files outside the classpath). The caller closes the stream. */
    public static List<Map<String, String>> readSheet(InputStream in, String sheetName, String sourceName)
            throws IOException {
        try (Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) {
                throw new IllegalStateException("Sheet '" + sheetName + "' not found in " + sourceName);
            }
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            return toRows(sheet, formatter, evaluator);
        }
    }

    /** Converts sheet rows into TestNG {@code @DataProvider} rows, one {@code Map} per row. */
    public static Object[][] toDataProvider(String classpathPath, String sheetName) {
        return DataProviders.oneColumn(readSheet(classpathPath, sheetName));
    }

    private static List<Map<String, String>> toRows(Sheet sheet, DataFormatter formatter,
                                                    FormulaEvaluator evaluator) {
        Row headerRow = sheet.getRow(sheet.getFirstRowNum());
        if (headerRow == null) {
            return List.of();
        }
        List<String> headers = new ArrayList<>();
        for (int c = 0; c < headerRow.getLastCellNum(); c++) {
            headers.add(cellText(headerRow.getCell(c), formatter, evaluator));
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            Map<String, String> values = new LinkedHashMap<>();
            boolean hasValue = false;
            for (int c = 0; c < headers.size(); c++) {
                String text = cellText(row.getCell(c), formatter, evaluator);
                hasValue |= !text.isEmpty();
                values.put(headers.get(c), text);
            }
            if (hasValue) {
                rows.add(values);
            }
        }
        return rows;
    }

    private static String cellText(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        return cell == null ? "" : formatter.formatCellValue(cell, evaluator).trim();
    }
}
