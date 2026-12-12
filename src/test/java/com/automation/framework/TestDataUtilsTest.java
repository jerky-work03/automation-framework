package com.automation.framework;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.testng.annotations.Test;

import com.automation.sites.demo_site.data.LoginCase;
import com.automation.utils.FakerUtils;
import com.automation.utils.JsonReader;
import com.automation.utils.TestDataPaths;

/** Self-tests of JSON reading, data paths and random data — no browser needed. */
public class TestDataUtilsTest {

    @Test(groups = {"framework"}, description = "JsonReader đọc file JSON thành list object")
    public void verifyJsonReaderReadsTypedList() {
        List<LoginCase> cases = JsonReader.readList("testdata/demo_site/login-data.json", LoginCase.class);

        assertThat(cases).as("Số case trong login-data.json").isNotEmpty();
        assertThat(cases).allSatisfy(c -> assertThat(c.expectedError()).isNotBlank());
    }

    @Test(groups = {"framework"}, description = "JsonReader chuyển JSON thành dữ liệu cho @DataProvider")
    public void verifyJsonReaderBuildsDataProviderRows() {
        Object[][] rows = JsonReader.toDataProvider("testdata/demo_site/login-data.json", LoginCase.class);

        assertThat(rows).isNotEmpty();
        assertThat(rows[0]).hasSize(1);
        assertThat(rows[0][0]).isInstanceOf(LoginCase.class);
    }

    @Test(groups = {"framework"}, description = "TestDataPaths báo lỗi rõ ràng khi file không tồn tại")
    public void verifyMissingDataFileGivesClearError() {
        assertThatThrownBy(() -> JsonReader.readTree("testdata/does-not-exist.json"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not found on classpath");
    }

    @Test(groups = {"framework"}, description = "TestDataPaths trỏ vào thư mục của site hiện tại")
    public void verifyDataPathUsesCurrentSite() {
        assertThat(TestDataPaths.forCurrentSite("x.json")).isEqualTo("testdata/demo_site/x.json");
    }

    @Test(groups = {"framework"}, description = "FakerUtils sinh email/username không trùng lặp")
    public void verifyFakerGeneratesUniqueValues() {
        Set<String> emails = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            emails.add(FakerUtils.uniqueEmail());
        }
        assertThat(emails).as("200 email ngẫu nhiên đều khác nhau").hasSize(200);
        assertThat(FakerUtils.strongPassword()).matches("^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*\\W).{8,}$");
    }
}
