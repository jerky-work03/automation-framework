package com.automation.utils;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;

/**
 * Reads JSON test data from the classpath into typed objects.
 * <pre>{@code
 * List<LoginCase> cases = JsonReader.readList(TestDataPaths.forCurrentSite("login-data.json"), LoginCase.class);
 * }</pre>
 */
public final class JsonReader {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private JsonReader() {
    }

    public static <T> T read(String classpathPath, Class<T> type) {
        try (InputStream in = TestDataPaths.open(classpathPath)) {
            return MAPPER.readValue(in, type);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot parse JSON " + classpathPath + " as " + type.getSimpleName(), e);
        }
    }

    public static <T> List<T> readList(String classpathPath, Class<T> itemType) {
        CollectionType listType = MAPPER.getTypeFactory().constructCollectionType(List.class, itemType);
        try (InputStream in = TestDataPaths.open(classpathPath)) {
            return MAPPER.readValue(in, listType);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot parse JSON " + classpathPath
                    + " as List<" + itemType.getSimpleName() + ">", e);
        }
    }

    public static JsonNode readTree(String classpathPath) {
        try (InputStream in = TestDataPaths.open(classpathPath)) {
            return MAPPER.readTree(in);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot parse JSON " + classpathPath, e);
        }
    }

    /** Converts a JSON array file into TestNG {@code @DataProvider} rows (one object per row). */
    public static <T> Object[][] toDataProvider(String classpathPath, Class<T> itemType) {
        return DataProviders.oneColumn(readList(classpathPath, itemType));
    }
}
