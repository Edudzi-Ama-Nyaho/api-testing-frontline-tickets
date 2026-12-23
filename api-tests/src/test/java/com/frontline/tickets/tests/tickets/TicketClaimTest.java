package com.frontline.tickets.tests.tickets;

import static com.frontline.tickets.specs.ResponseSpecs.buildErrorSpec;
import static com.frontline.tickets.utils.TicketClaims.createUniqueEmail;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import com.frontline.tickets.base.BaseTest;
import com.frontline.tickets.models.ClaimBody;
import com.frontline.tickets.models.TicketTypeBody;
import com.frontline.tickets.specs.Endpoints;
import com.frontline.tickets.specs.Schemas;
import com.frontline.tickets.utils.TestDataReader;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.qameta.allure.TmsLink;
import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Claiming a ticket: TESTPLAN.md, test cases TC-CLM. */
@Feature("Claiming a ticket")
class TicketClaimTest extends BaseTest {

    private static final TicketTypeBody VALID_TICKET_TYPE =
            TestDataReader.readObject("valid-ticket-type.json", TicketTypeBody.class);
    private static final ClaimBody LONGEST_EMAIL_CLAIM =
            TestDataReader.readObject("longest-email-claim.json", ClaimBody.class);

    @Test
    @DisplayName("Issues a ticket for a valid claim")
    @Story("REQ-1: A buyer can claim a ticket for an event")
    @TmsLink("TC-CLM-01")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void issuesTicketForValidClaim() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        String buyerEmail = createUniqueEmail();

        ExtractableResponse<Response> claimed = given().spec(ticketClaims.buildClaim(buyerEmail))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET))
                .body("eventId", equalTo(eventId))
                .body("ticketTypeId", equalTo(ticketTypeId))
                .body("ticketTypeName", equalTo(VALID_TICKET_TYPE.name()))
                .body("price", equalTo(VALID_TICKET_TYPE.price().floatValue()))
                .body("buyerEmail", equalTo(buyerEmail))
                .extract();

        given().spec(api)
                .when().get(claimed.header("Location"))
                .then().statusCode(200).body("id", equalTo(claimed.path("id")));
    }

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
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId, repeatedClaim.capacity());
        String buyerEmail = createUniqueEmail();
        RequestSpecification claim = ticketClaims.buildClaim(buyerEmail);

        String ticketId = given().spec(claim)
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201)
                .extract().path("id");
        for (int sent = 1; sent < repeatedClaim.timesSent(); sent++) {
            given().spec(claim)
                    .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                    .then().statusCode(200).contentType(ContentType.JSON)
                    .header("Location", endsWith(Endpoints.TICKETS + "/" + ticketId))
                    .body(matchesJsonSchemaInClasspath(Schemas.TICKET))
                    .body("id", equalTo(ticketId));
        }

        ticketClaims.readTicketsOf(buyerEmail).body("id", contains(ticketId));
        ticketClaims.readAvailability(eventId, ticketTypeId)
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
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId, soldOutClaim.capacity());
        ticketClaims.issueTickets(eventId, ticketTypeId, soldOutClaim.capacity());
        String refusedEmail = createUniqueEmail();

        given().spec(ticketClaims.buildClaim(refusedEmail))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().spec(buildErrorSpec(409))
                .body("message", containsString("Ticket type " + ticketTypeId));

        ticketClaims.readTicketsOf(refusedEmail).body("id", empty());
        ticketClaims.readAvailability(eventId, ticketTypeId)
                .body("issued", equalTo(soldOutClaim.capacity()))
                .body("placesLeft", equalTo(0))
                .body("soldOut", equalTo(true));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readSoldOutClaims")
    @DisplayName("Issues the last available ticket")
    @Story("REQ-3: A sold-out event is refused, and nothing is saved")
    @TmsLink("TC-CLM-04")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("edge")
    void issuesLastAvailableTicket(SoldOutClaim soldOutClaim) {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId, soldOutClaim.capacity());
        ticketClaims.issueTickets(eventId, ticketTypeId, soldOutClaim.capacity() - 1);

        given().spec(ticketClaims.buildClaim(createUniqueEmail()))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET));

        ticketClaims.readAvailability(eventId, ticketTypeId)
                .body("issued", equalTo(soldOutClaim.capacity()))
                .body("placesLeft", equalTo(0))
                .body("soldOut", equalTo(true));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readSoldOutClaims")
    @DisplayName("Returns the same ticket when the last claim is repeated after selling out")
    @Story("REQ-2: A repeated claim never issues a second ticket")
    @TmsLink("TC-CLM-05")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("edge")
    void returnsSameTicketWhenRepeatedAfterSellOut(SoldOutClaim soldOutClaim) {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId, soldOutClaim.capacity());
        ticketClaims.issueTickets(eventId, ticketTypeId, soldOutClaim.capacity() - 1);
        RequestSpecification lastClaim = ticketClaims.buildClaim(createUniqueEmail());
        String ticketId = given().spec(lastClaim)
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201)
                .extract().path("id");

        given().spec(lastClaim)
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET))
                .body("id", equalTo(ticketId));

        ticketClaims.readAvailability(eventId, ticketTypeId)
                .body("issued", equalTo(soldOutClaim.capacity()));
    }

    @Test
    @DisplayName("Rejects a key that another buyer has used")
    @Story("REQ-2: A repeated claim never issues a second ticket")
    @TmsLink("TC-CLM-06")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("negative")
    void rejectsKeyUsedByAnotherBuyer() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        String usedKey = UUID.randomUUID().toString();
        given().spec(ticketClaims.buildClaim(usedKey, createUniqueEmail()))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201);
        String refusedEmail = createUniqueEmail();

        given().spec(ticketClaims.buildClaim(usedKey, refusedEmail))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().spec(buildErrorSpec(422))
                .body("message", containsString(usedKey));

        ticketClaims.readTicketsOf(refusedEmail).body("id", empty());
        ticketClaims.readAvailability(eventId, ticketTypeId).body("issued", equalTo(1));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readInvalidClaims")
    @DisplayName("Rejects a claim with bad input")
    @Story("REQ-1: A buyer can claim a ticket for an event")
    @TmsLink("TC-CLM-07")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsInvalidClaim(InvalidClaim invalidClaim) {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        RequestSpecification claim = ticketClaims.buildClaim(
                invalidClaim.idempotencyKey(), invalidClaim.buyerEmail());

        given().spec(claim)
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().spec(buildErrorSpec(400))
                .body("fields", hasKey(invalidClaim.invalidField()));

        ticketClaims.readAvailability(eventId, ticketTypeId).body("issued", equalTo(0));
    }

    @Test
    @DisplayName("Accepts an email of 254 characters, the longest allowed")
    @Story("REQ-1: A buyer can claim a ticket for an event")
    @TmsLink("TC-CLM-08")
    @Severity(SeverityLevel.NORMAL)
    @Tag("edge")
    void acceptsLongestEmail() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);

        given().spec(ticketClaims.buildClaim(LONGEST_EMAIL_CLAIM.buyerEmail()))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET))
                .body("buyerEmail", equalTo(LONGEST_EMAIL_CLAIM.buyerEmail()));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readUnknownTargets")
    @DisplayName("Rejects a claim for something that does not exist")
    @Story("REQ-1: A buyer can claim a ticket for an event")
    @TmsLink("TC-CLM-09")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsClaimForUnknownEventOrTicketType(UnknownTarget unknownTarget) {
        int knownEventId = catalogue.createEvent();
        int knownTicketTypeId = catalogue.createTicketType(knownEventId);
        int eventId = Objects.requireNonNullElse(unknownTarget.eventId(), knownEventId);
        int ticketTypeId =
                Objects.requireNonNullElse(unknownTarget.ticketTypeId(), knownTicketTypeId);
        String refusedEmail = createUniqueEmail();

        given().spec(ticketClaims.buildClaim(refusedEmail))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().spec(buildErrorSpec(404))
                .body("message", containsString(unknownTarget.missing()));

        ticketClaims.readTicketsOf(refusedEmail).body("id", empty());
    }

    @Test
    @DisplayName("Rejects a claim for a ticket type of another event")
    @Story("REQ-1: A buyer can claim a ticket for an event")
    @TmsLink("TC-CLM-10")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsClaimForTicketTypeOfAnotherEvent() {
        int eventId = catalogue.createEvent();
        int otherEventId = catalogue.createEvent();
        int otherTicketTypeId = catalogue.createTicketType(otherEventId);
        String refusedEmail = createUniqueEmail();

        given().spec(ticketClaims.buildClaim(refusedEmail))
                .when().post(Endpoints.CLAIMS, eventId, otherTicketTypeId)
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Ticket type " + otherTicketTypeId));

        ticketClaims.readTicketsOf(refusedEmail).body("id", empty());
        ticketClaims.readAvailability(otherEventId, otherTicketTypeId)
                .body("issued", equalTo(0));
    }

    @Test
    @DisplayName("Returns the same ticket when only the capitals and spaces of the email differ")
    @Story("REQ-2: A repeated claim never issues a second ticket")
    @TmsLink("TC-CLM-11")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("edge")
    void returnsSameTicketForEmailInOtherCapitals() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        String idempotencyKey = UUID.randomUUID().toString();
        String buyerEmail = createUniqueEmail();
        String sameEmail = " " + buyerEmail.toUpperCase(Locale.ROOT) + " ";
        String ticketId = given().spec(ticketClaims.buildClaim(idempotencyKey, buyerEmail))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201)
                .extract().path("id");

        given().spec(ticketClaims.buildClaim(idempotencyKey, sameEmail))
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET))
                .body("id", equalTo(ticketId));

        ticketClaims.readTicketsOf(buyerEmail).body("id", contains(ticketId));
        ticketClaims.readAvailability(eventId, ticketTypeId).body("issued", equalTo(1));
    }

    @Test
    @DisplayName("Rejects a key that was used for another ticket type")
    @Story("REQ-2: A repeated claim never issues a second ticket")
    @TmsLink("TC-CLM-12")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("negative")
    void rejectsKeyUsedForAnotherTicketType() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        int otherTicketTypeId = catalogue.createTicketType(eventId);
        String usedKey = UUID.randomUUID().toString();
        RequestSpecification claim = ticketClaims.buildClaim(usedKey, createUniqueEmail());
        given().spec(claim)
                .when().post(Endpoints.CLAIMS, eventId, ticketTypeId)
                .then().statusCode(201);

        given().spec(claim)
                .when().post(Endpoints.CLAIMS, eventId, otherTicketTypeId)
                .then().spec(buildErrorSpec(422))
                .body("message", containsString(usedKey));

        ticketClaims.readAvailability(eventId, otherTicketTypeId).body("issued", equalTo(0));
    }

    static List<RepeatedClaim> readRepeatedClaims() {
        return TestDataReader.readList("repeated-claims.json", RepeatedClaim.class);
    }

    static List<SoldOutClaim> readSoldOutClaims() {
        return TestDataReader.readList("sold-out-claims.json", SoldOutClaim.class);
    }

    static List<InvalidClaim> readInvalidClaims() {
        return TestDataReader.readList("invalid-claims.json", InvalidClaim.class);
    }

    static List<UnknownTarget> readUnknownTargets() {
        return TestDataReader.readList("unknown-targets.json", UnknownTarget.class);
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

    /** One case from invalid-claims.json. A null key or email is not sent. */
    record InvalidClaim(
            String scenario, String idempotencyKey, String buyerEmail, String invalidField) {

        /** Names the case in the test report. */
        @Override
        public String toString() {
            return scenario;
        }
    }

    /** One case from unknown-targets.json. A null ID means the one the test created. */
    record UnknownTarget(
            String scenario, Integer eventId, Integer ticketTypeId, String missing) {

        /** Names the case in the test report. */
        @Override
        public String toString() {
            return scenario;
        }
    }
}
