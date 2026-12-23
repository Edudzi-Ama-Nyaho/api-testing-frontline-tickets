package com.frontline.tickets.models;

import java.util.Map;

/** Bad input for one test case, sent as a JSON body or as query parameters. */
public record InvalidBody(String scenario, Map<String, Object> values, String invalidField) {

    /** Names the case in the test report. */
    @Override
    public String toString() {
        return scenario;
    }
}
