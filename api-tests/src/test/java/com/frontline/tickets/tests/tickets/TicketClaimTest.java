package com.frontline.tickets.tests.tickets;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import com.frontline.tickets.base.BaseTest;
import com.frontline.tickets.models.ClaimBody;
import com.frontline.tickets.specs.Endpoints;
import com.frontline.tickets.utils.TestDataReader;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.qameta.allure.TmsLink;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Claiming a ticket: TESTPLAN.md, test cases TC-CLM. */
@Feature("Claiming a ticket")
class TicketClaimTest extends BaseTest {

    private static final String TICKET_SCHEMA = "schemas/ticket.json";
    private static final String API_ERROR_SCHEMA = "schemas/api-error.json";

    @ParameterizedTest(name = "({0})")
    @MethodSource("readRepeatedClaims")
    @DisplayName("Issues one ticket when the same claim is repeated")
    @Description("A buyer's browser sends the same claim again. The buyer must still have one "
            + "ticket, and only one place may be used.")
    @Story("REQ-2: A repeated claim never issues a second ticket")
    @TmsLink("TC-CLM-02")
    @Severity(SeverityLevel.BLOCKER)
    @Tag("positive")
    void issuesOneTicketWhenClaimIsRepeated(RepeatedClaim repeatedClaim) {
        long eventId = catalogue.createEvent();
        long ticketTypeId = catalogue.createTicketType(eventId, repeatedClaim.capacity());
        String buyerEmail = createUniqueEmail();
        RequestSpecification claim = buildClaim(buyerEmail);

        String ticketId = given().spec(claim)
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201)
                .extract().path("id");
        for (int sent = 1; sent < repeatedClaim.timesSent(); sent++) {
            given().spec(claim)
                    .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                    .then().statusCode(200).contentType(ContentType.JSON)
                    .header("Location", endsWith(Endpoints.TICKETS + "/" + ticketId))
                    .body(matchesJsonSchemaInClasspath(TICKET_SCHEMA))
                    .body("id", equalTo(ticketId));
        }

        readTicketsOf(buyerEmail).body("id", contains(ticketId));
        readAvailability(eventId, ticketTypeId)
                .body("issued", equalTo(1))
                .body("placesLeft", equalTo(repeatedClaim.placesLeft()));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readSoldOutClaims")
    @DisplayName("Rejects a claim when the event is sold out")
    @Description("Every place is taken and one more buyer claims. The buyer must be refused, and "
            + "nothing may be saved.")
    @Story("REQ-3: A sold-out event is refused, and nothing is saved")
    @TmsLink("TC-CLM-03")
    @Severity(SeverityLevel.BLOCKER)
    @Tag("negative")
    void rejectsClaimWhenSoldOut(SoldOutClaim soldOutClaim) {
        long eventId = catalogue.createEvent();
        long ticketTypeId = catalogue.createTicketType(eventId, soldOutClaim.capacity());
        for (int issued = 0; issued < soldOutClaim.capacity(); issued++) {
            given().spec(buildClaim(createUniqueEmail()))
                    .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                    .then().statusCode(201);
        }
        String refusedEmail = createUniqueEmail();

        given().spec(buildClaim(refusedEmail))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(409).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(API_ERROR_SCHEMA))
                .body("message", containsString("Ticket type " + ticketTypeId));

        readTicketsOf(refusedEmail).body("id", empty());
        readAvailability(eventId, ticketTypeId)
                .body("issued", equalTo(soldOutClaim.capacity()))
                .body("placesLeft", equalTo(0))
                .body("soldOut", equalTo(true));
    }

    static List<RepeatedClaim> readRepeatedClaims() {
        return TestDataReader.readList("repeated-claims.json", RepeatedClaim.class);
    }

    static List<SoldOutClaim> readSoldOutClaims() {
        return TestDataReader.readList("sold-out-claims.json", SoldOutClaim.class);
    }

    private static String createUniqueEmail() {
        return "buyer-" + UUID.randomUUID() + "@example.com";
    }

    /** Builds a claim with a new key. Sending the result again is an exact repeat. */
    private RequestSpecification buildClaim(String buyerEmail) {
        return new RequestSpecBuilder()
                .addRequestSpecification(api)
                .addHeader("Idempotency-Key", UUID.randomUUID().toString())
                .setBody(new ClaimBody(buyerEmail))
                .build();
    }

    private ValidatableResponse readTicketsOf(String buyerEmail) {
        return given().spec(api).queryParam("buyerEmail", buyerEmail)
                .when().get(Endpoints.TICKETS)
                .then().statusCode(200);
    }

    private ValidatableResponse readAvailability(long eventId, long ticketTypeId) {
        return given().spec(api)
                .when().get(Endpoints.AVAILABILITY, eventId, ticketTypeId)
                .then().statusCode(200);
    }

    /** One case from repeated-claims.json. */
    record RepeatedClaim(String scenario, int capacity, int timesSent, int placesLeft) {

        /** Names the case in the test report. */
        @Override
        public String toString() {
            return scenario;
        }
    }

    /** One case from sold-out-claims.json. */
    record SoldOutClaim(String scenario, int capacity) {

        /** Names the case in the test report. */
        @Override
        public String toString() {
            return scenario;
        }
    }
}
