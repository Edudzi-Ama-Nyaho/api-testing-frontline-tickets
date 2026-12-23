package com.frontline.tickets.specs;

import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

/** The request settings that every call to the API shares. */
public final class RequestSpecs {

    private RequestSpecs() {
    }

    /** Builds the settings for sending JSON to this address and recording each call for Allure. */
    public static RequestSpecification buildJsonSpec(String baseUri) {
        return new RequestSpecBuilder()
                .setBaseUri(baseUri)
                .setContentType(ContentType.JSON)
                .addFilter(new AllureRestAssured())
                .build();
    }
}
