package com.frontline.tickets.specs;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.ResponseSpecification;

/** The checks that every reply of one kind shares. */
public final class ResponseSpecs {

    private ResponseSpecs() {
    }

    /** Builds the checks for an error reply: this status, and a JSON body shaped as ApiError. */
    public static ResponseSpecification buildErrorSpec(int statusCode) {
        return new ResponseSpecBuilder()
                .expectStatusCode(statusCode)
                .expectContentType(ContentType.JSON)
                .expectBody(matchesJsonSchemaInClasspath(Schemas.API_ERROR))
                .build();
    }
}
