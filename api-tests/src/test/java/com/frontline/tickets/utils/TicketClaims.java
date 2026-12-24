package com.frontline.tickets.utils;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import com.frontline.tickets.models.ClaimBody;
import com.frontline.tickets.specs.Endpoints;
import com.frontline.tickets.specs.Schemas;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.util.UUID;

/** Claims the tickets a test needs, and reads back what was issued. */
public class TicketClaims {

    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final RequestSpecification api;

    public TicketClaims(RequestSpecification api) {
        this.api = api;
    }

    /** Returns an email that no other test has used. */
    public static String createUniqueEmail() {
        return "buyer-" + UUID.randomUUID() + "@example.com";
    }

    /** Claims a place for each of this many different buyers. */
    public void issueTickets(int eventId, int ticketTypeId, int count) {
        for (int issued = 0; issued < count; issued++) {
            issueTicket(eventId, ticketTypeId, createUniqueEmail());
        }
    }

    /** Claims one ticket for this buyer and returns its ID. */
    public String issueTicket(int eventId, int ticketTypeId, String buyerEmail) {
        return given().spec(buildClaim(buyerEmail))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201)
                .extract().path("id");
    }

    /** Builds a claim with a new key. Sending the result again is an exact repeat. */
    public RequestSpecification buildClaim(String buyerEmail) {
        return buildClaim(UUID.randomUUID().toString(), buyerEmail);
    }

    /** Builds a claim with this key. A null key leaves the header out. */
    public RequestSpecification buildClaim(String idempotencyKey, String buyerEmail) {
        RequestSpecBuilder claim = new RequestSpecBuilder()
                .addRequestSpecification(api)
                .setBody(new ClaimBody(buyerEmail));
        if (idempotencyKey != null) {
            claim.addHeader(IDEMPOTENCY_KEY_HEADER, idempotencyKey);
        }
        return claim.build();
    }

    /** Reads the tickets this buyer has. */
    public ValidatableResponse readTicketsOf(String buyerEmail) {
        return given().spec(api).queryParam("buyerEmail", buyerEmail)
                .when().get(Endpoints.TICKETS)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKETS));
    }

    /** Reads how many places of this ticket type are used and left. */
    public ValidatableResponse readAvailability(int eventId, int ticketTypeId) {
        return given().spec(api)
                .when().get(Endpoints.AVAILABILITY, eventId, ticketTypeId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.AVAILABILITY));
    }
}
