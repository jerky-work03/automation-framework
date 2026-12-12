package com.automation.framework;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.testng.annotations.Test;

import com.automation.utils.ExcelReader;

/** Self-test of the framework's Excel reader — no browser needed. */
public class ExcelReaderTest {

    @Test(groups = {"framework"}, description = "ExcelReader đọc header + dữ liệu, bỏ qua dòng trống")
    public void verifyExcelReaderReadsRowsAsMaps() throws IOException {
        byte[] xlsx = workbookWith(new Object[][] {
            {"username", "password", "age"},
            {"alice", "pw1", 30},
            {null, null, null},
            {"bob", "", 41.5},
        });

        List<Map<String, String>> rows = ExcelReader.readSheet(new ByteArrayInputStream(xlsx), "Login", "in-memory");

        assertThat(rows).as("Số dòng dữ liệu (dòng trống bị bỏ qua)").hasSize(2);
        assertThat(rows.get(0)).containsEntry("username", "alice").containsEntry("age", "30");
        assertThat(rows.get(1)).containsEntry("username", "bob").containsEntry("password", "")
                .containsEntry("age", "41.5");
    }

    @Test(groups = {"framework"}, description = "ExcelReader báo lỗi rõ ràng khi sheet không tồn tại")
    public void verifyExcelReaderFailsOnMissingSheet() throws IOException {
        byte[] xlsx = workbookWith(new Object[][] {{"a"}});

        assertThatThrownBy(() -> ExcelReader.readSheet(new ByteArrayInputStream(xlsx), "Nope", "in-memory"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Sheet 'Nope' not found");
    }

    private static byte[] workbookWith(Object[][] data) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Login");
            for (int r = 0; r < data.length; r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < data[r].length; c++) {
                    Object value = data[r][c];
                    if (value instanceof Number number) {
                        row.createCell(c).setCellValue(number.doubleValue());
                    } else if (value != null) {
                        row.createCell(c).setCellValue(value.toString());
                    }
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }
}
