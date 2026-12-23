package com.frontline.tickets.base;

import static io.restassured.RestAssured.given;

import com.frontline.tickets.specs.RequestSpecs;
import com.frontline.tickets.utils.Catalogue;
import com.frontline.tickets.utils.TicketClaims;
import io.restassured.RestAssured;
import io.restassured.http.Method;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;

/** Connects each test to the API, and deletes the events and ticket types it created. */
public abstract class BaseTest {

    private static final String BASE_URI_PROPERTY = "api.baseUri";
    private static final String BASE_URI_VARIABLE = "API_BASE_URI";

    protected final RequestSpecification api = RequestSpecs.buildJsonSpec(readBaseUri());
    protected final Catalogue catalogue = new Catalogue(api);
    protected final TicketClaims ticketClaims = new TicketClaims(api);

    @BeforeAll
    static void logFailedCalls() {
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    @AfterEach
    void deleteCreatedData() {
        catalogue.deleteAll();
    }

    /** Starts a request that carries the body only when the method sends one. */
    protected RequestSpecification buildRequest(Method method, Object body) {
        RequestSpecification request = given().spec(api);
        if (method == Method.POST || method == Method.PUT) {
            request.body(body);
        }
        return request;
    }

    private static String readBaseUri() {
        String baseUri = System.getProperty(BASE_URI_PROPERTY, System.getenv(BASE_URI_VARIABLE));
        if (baseUri == null || baseUri.isBlank()) {
            throw new IllegalStateException("No API address. Run the tests with -D"
                    + BASE_URI_PROPERTY + "=http://host:port, or set " + BASE_URI_VARIABLE);
        }
        return baseUri;
    }
}
