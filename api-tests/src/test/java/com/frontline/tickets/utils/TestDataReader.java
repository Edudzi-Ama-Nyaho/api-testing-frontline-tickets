package com.frontline.tickets.utils;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/** Reads test data from the JSON files in src/test/resources/testdata. */
public final class TestDataReader {

    private static final String TEST_DATA_FOLDER = "/testdata/";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private TestDataReader() {
    }

    /** Reads a file that holds one JSON object. */
    public static <T> T readObject(String fileName, Class<T> type) {
        return read(fileName, MAPPER.constructType(type));
    }

    /** Reads a file that holds a JSON list. */
    public static <T> List<T> readList(String fileName, Class<T> elementType) {
        return read(fileName,
                MAPPER.getTypeFactory().constructCollectionType(List.class, elementType));
    }

    private static <T> T read(String fileName, JavaType type) {
        String path = TEST_DATA_FOLDER + fileName;
        try (InputStream json = TestDataReader.class.getResourceAsStream(path)) {
            if (json == null) {
                throw new IllegalArgumentException("No test data file at " + path);
            }
            return MAPPER.readValue(json, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the test data in " + path, e);
        }
    }
}
