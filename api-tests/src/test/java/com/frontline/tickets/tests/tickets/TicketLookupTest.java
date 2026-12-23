package com.frontline.tickets.tests.tickets;

import static com.frontline.tickets.specs.ResponseSpecs.buildErrorSpec;
import static com.frontline.tickets.utils.TicketClaims.createUniqueEmail;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import com.frontline.tickets.base.BaseTest;
import com.frontline.tickets.models.InvalidBody;
import com.frontline.tickets.specs.Endpoints;
import com.frontline.tickets.specs.Schemas;
import com.frontline.tickets.utils.TestDataReader;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.qameta.allure.TmsLink;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Reading tickets: TESTPLAN.md, test cases TC-LKP. */
@Feature("Reading tickets")
class TicketLookupTest extends BaseTest {

    @Test
    @DisplayName("Returns a ticket by its ID")
    @Story("REQ-4: Issued tickets can always be read back")
    @TmsLink("TC-LKP-01")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void returnsTicketById() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        String buyerEmail = createUniqueEmail();
        String ticketId = ticketClaims.issueTicket(eventId, ticketTypeId, buyerEmail);

        readTicket(ticketId)
                .body("id", equalTo(ticketId))
                .body("eventId", equalTo(eventId))
                .body("ticketTypeId", equalTo(ticketTypeId))
                .body("buyerEmail", equalTo(buyerEmail));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readUnknownTicketIds")
    @DisplayName("Rejects a ticket ID that does not exist")
    @Story("REQ-4: Issued tickets can always be read back")
    @TmsLink("TC-LKP-02")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsUnknownTicketId(String unknownTicketId) {
        given().spec(api)
                .when().get(Endpoints.TICKET, unknownTicketId)
                .then().spec(buildErrorSpec(404))
                .body("message", containsString(unknownTicketId));
    }

    @Test
    @DisplayName("Lists the tickets of one buyer only")
    @Story("REQ-4: Issued tickets can always be read back")
    @TmsLink("TC-LKP-03")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void listsTicketsOfOneBuyer() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        String buyerEmail = createUniqueEmail();
        String firstTicketId = ticketClaims.issueTicket(eventId, ticketTypeId, buyerEmail);
        String secondTicketId = ticketClaims.issueTicket(eventId, ticketTypeId, buyerEmail);
        ticketClaims.issueTicket(eventId, ticketTypeId, createUniqueEmail());

        ticketClaims.readTicketsOf(buyerEmail)
                .contentType(ContentType.JSON)
                .body("id", containsInAnyOrder(firstTicketId, secondTicketId));
    }

    @Test
    @DisplayName("Lists nothing for a buyer without tickets")
    @Story("REQ-4: Issued tickets can always be read back")
    @TmsLink("TC-LKP-04")
    @Severity(SeverityLevel.NORMAL)
    @Tag("edge")
    void listsNothingForBuyerWithoutTickets() {
        ticketClaims.readTicketsOf(createUniqueEmail())
                .contentType(ContentType.JSON)
                .body("$", empty());
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readInvalidBuyerEmails")
    @DisplayName("Rejects a list request with a bad email")
    @Story("REQ-4: Issued tickets can always be read back")
    @TmsLink("TC-LKP-05")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsInvalidBuyerEmail(InvalidBody invalidEmail) {
        given().spec(api).queryParams(invalidEmail.values())
                .when().get(Endpoints.TICKETS)
                .then().spec(buildErrorSpec(400))
                .body("fields", hasKey(invalidEmail.invalidField()));
    }

    @Test
    @DisplayName("Returns a ticket after its ticket type is deleted")
    @Story("REQ-4: Issued tickets can always be read back")
    @TmsLink("TC-LKP-06")
    @Severity(SeverityLevel.NORMAL)
    @Tag("edge")
    void returnsTicketAfterItsTypeIsDeleted() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        String ticketId = ticketClaims.issueTicket(eventId, ticketTypeId, createUniqueEmail());
        Map<String, Object> ticketBefore = readTicket(ticketId).extract().jsonPath().getMap("$");

        given().spec(api)
                .when().delete(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                .then().statusCode(204);

        readTicket(ticketId).body("$", equalTo(ticketBefore));
    }

    @Test
    @DisplayName("Lists a buyer's tickets when the email is in capitals")
    @Story("REQ-4: Issued tickets can always be read back")
    @TmsLink("TC-LKP-07")
    @Severity(SeverityLevel.NORMAL)
    @Tag("edge")
    void listsTicketsForEmailInOtherCapitals() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);
        String buyerEmail = createUniqueEmail();
        String ticketId = ticketClaims.issueTicket(eventId, ticketTypeId, buyerEmail);

        ticketClaims.readTicketsOf(buyerEmail.toUpperCase(Locale.ROOT))
                .contentType(ContentType.JSON)
                .body("id", contains(ticketId));
    }

    static List<String> readUnknownTicketIds() {
        return TestDataReader.readList("unknown-ticket-ids.json", String.class);
    }

    static List<InvalidBody> readInvalidBuyerEmails() {
        return TestDataReader.readList("invalid-buyer-emails.json", InvalidBody.class);
    }

    private ValidatableResponse readTicket(String ticketId) {
        return given().spec(api)
                .when().get(Endpoints.TICKET, ticketId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET));
    }
}
