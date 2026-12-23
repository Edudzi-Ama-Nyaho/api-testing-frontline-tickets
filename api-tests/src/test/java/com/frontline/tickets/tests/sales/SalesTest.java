package com.frontline.tickets.tests.sales;

import static com.frontline.tickets.specs.ResponseSpecs.buildErrorSpec;
import static com.frontline.tickets.utils.TicketClaims.createUniqueEmail;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

import com.frontline.tickets.base.BaseTest;
import com.frontline.tickets.models.TicketTypeBody;
import com.frontline.tickets.models.UnknownIds;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Availability and sales: TESTPLAN.md, test cases TC-SAL. */
@Feature("Following sales")
class SalesTest extends BaseTest {

    private static final String REQ_6 = "REQ-6: Availability and sales match the tickets issued";
    private static final TicketTypeBody VALID_TICKET_TYPE =
            TestDataReader.readObject("valid-ticket-type.json", TicketTypeBody.class);
    private static final TicketTypeBody SECOND_TICKET_TYPE =
            TestDataReader.readObject("replacement-ticket-type.json", TicketTypeBody.class);
    private static final UnknownIds UNKNOWN_IDS =
            TestDataReader.readObject("unknown-ids.json", UnknownIds.class);

    /** Worked out by hand from the two files above: 120.50, 2 x 150.75, and their sum. */
    private static final float REVENUE_OF_ONE_VALID = 120.50f;
    private static final float REVENUE_OF_TWO_SECOND = 301.50f;
    private static final float TOTAL_REVENUE = 422.00f;

    @ParameterizedTest(name = "({0})")
    @MethodSource("readAvailabilityCases")
    @DisplayName("Counts the tickets issued and the places left")
    @Story(REQ_6)
    @TmsLink("TC-SAL-01")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void countsIssuedTickets(AvailabilityCase availabilityCase) {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId, availabilityCase.capacity());
        ticketClaims.issueTickets(eventId, ticketTypeId, availabilityCase.issued());

        ticketClaims.readAvailability(eventId, ticketTypeId)
                .contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.AVAILABILITY))
                .body("ticketTypeId", equalTo(ticketTypeId))
                .body("capacity", equalTo(availabilityCase.capacity()))
                .body("issued", equalTo(availabilityCase.issued()))
                .body("placesLeft", equalTo(availabilityCase.placesLeft()))
                .body("soldOut", equalTo(availabilityCase.soldOut()));
    }

    @Test
    @DisplayName("Adds up the sales of all ticket types")
    @Story(REQ_6)
    @TmsLink("TC-SAL-02")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void addsUpSalesOfAllTicketTypes() {
        int eventId = catalogue.createEvent();
        int firstTypeId = catalogue.createTicketType(eventId, VALID_TICKET_TYPE);
        int secondTypeId = catalogue.createTicketType(eventId, SECOND_TICKET_TYPE);
        ticketClaims.issueTickets(eventId, firstTypeId, 1);
        ticketClaims.issueTickets(eventId, secondTypeId, 2);

        readSalesOf(eventId)
                .body("eventId", equalTo(eventId))
                .body("totalIssued", equalTo(3))
                .body("totalRevenue", equalTo(TOTAL_REVENUE))
                .body("ticketTypes.ticketTypeId", containsInAnyOrder(firstTypeId, secondTypeId))
                .body(buildRevenuePath(firstTypeId), equalTo(REVENUE_OF_ONE_VALID))
                .body(buildRevenuePath(secondTypeId), equalTo(REVENUE_OF_TWO_SECOND));
    }

    @Test
    @DisplayName("Keeps the sales of a deleted ticket type")
    @Story(REQ_6)
    @TmsLink("TC-SAL-03")
    @Severity(SeverityLevel.NORMAL)
    @Tag("edge")
    void keepsSalesOfDeletedTicketType() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId, VALID_TICKET_TYPE);
        ticketClaims.issueTicket(eventId, ticketTypeId, createUniqueEmail());
        given().spec(api)
                .when().delete(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                .then().statusCode(204);

        readSalesOf(eventId)
                .body("totalRevenue", equalTo(REVENUE_OF_ONE_VALID))
                .body("ticketTypes", hasSize(1))
                .body("ticketTypes[0].ticketTypeId", equalTo(ticketTypeId))
                .body("ticketTypes[0].name", equalTo(VALID_TICKET_TYPE.name()))
                .body("ticketTypes[0].revenue", equalTo(REVENUE_OF_ONE_VALID))
                .body("ticketTypes[0].capacity", nullValue())
                .body("ticketTypes[0].placesLeft", nullValue())
                .body("ticketTypes[0].soldOut", nullValue());
    }

    @Test
    @DisplayName("Rejects availability of a ticket type that does not exist")
    @Story(REQ_6)
    @TmsLink("TC-SAL-04")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsUnknownTicketType() {
        int eventId = catalogue.createEvent();

        given().spec(api)
                .when().get(Endpoints.AVAILABILITY, eventId, UNKNOWN_IDS.ticketTypeId())
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Ticket type " + UNKNOWN_IDS.ticketTypeId()));
    }

    @Test
    @DisplayName("Rejects sales of an event that does not exist")
    @Story(REQ_6)
    @TmsLink("TC-SAL-05")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsUnknownEvent() {
        given().spec(api)
                .when().get(Endpoints.SALES, UNKNOWN_IDS.eventId())
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Event " + UNKNOWN_IDS.eventId()));
    }

    @Test
    @DisplayName("Keeps the price a ticket was sold at when the price changes")
    @Story(REQ_6)
    @TmsLink("TC-SAL-06")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("edge")
    void keepsSalePriceAfterPriceChange() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId, VALID_TICKET_TYPE);
        ticketClaims.issueTickets(eventId, ticketTypeId, 1);
        given().spec(api).body(SECOND_TICKET_TYPE)
                .when().put(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                .then().statusCode(200)
                .body("price", equalTo(SECOND_TICKET_TYPE.price().floatValue()));

        readSalesOf(eventId)
                .body("totalRevenue", equalTo(REVENUE_OF_ONE_VALID))
                .body(buildRevenuePath(ticketTypeId), equalTo(REVENUE_OF_ONE_VALID));
    }

    static List<AvailabilityCase> readAvailabilityCases() {
        return TestDataReader.readList("availability-cases.json", AvailabilityCase.class);
    }

    private ValidatableResponse readSalesOf(int eventId) {
        return given().spec(api)
                .when().get(Endpoints.SALES, eventId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.EVENT_SALES));
    }

    /** Builds the path to one ticket type's revenue in the sales reply. */
    private static String buildRevenuePath(int ticketTypeId) {
        return "ticketTypes.find { it.ticketTypeId == " + ticketTypeId + " }.revenue";
    }

    /** One case from availability-cases.json. */
    record AvailabilityCase(
            String scenario, int capacity, int issued, int placesLeft, boolean soldOut) {

        /** Names the case in the test report. */
        @Override
        public String toString() {
            return scenario;
        }
    }
}
