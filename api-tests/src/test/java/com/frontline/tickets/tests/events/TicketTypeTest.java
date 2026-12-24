package com.frontline.tickets.tests.events;

import static com.frontline.tickets.specs.ResponseSpecs.buildErrorSpec;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import com.frontline.tickets.base.BaseTest;
import com.frontline.tickets.models.InvalidBody;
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
import io.restassured.http.Method;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Creating, reading, replacing and deleting ticket types: TESTPLAN.md, test cases TC-TYP. */
@Feature("Managing ticket types")
class TicketTypeTest extends BaseTest {

    private static final String REQ_5 = "REQ-5: Events and ticket types can be created, read, "
            + "replaced and deleted as the contract says";
    private static final TicketTypeBody VALID_TICKET_TYPE =
            TestDataReader.readObject("valid-ticket-type.json", TicketTypeBody.class);
    private static final TicketTypeBody REPLACEMENT_TICKET_TYPE =
            TestDataReader.readObject("replacement-ticket-type.json", TicketTypeBody.class);
    private static final UnknownIds UNKNOWN_IDS =
            TestDataReader.readObject("unknown-ids.json", UnknownIds.class);

    @Test
    @DisplayName("Creates a ticket type")
    @Story(REQ_5)
    @TmsLink("TC-TYP-01")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void createsTicketType() {
        int eventId = catalogue.createEvent();

        ExtractableResponse<Response> created = given().spec(api).body(VALID_TICKET_TYPE)
                .when().post(Endpoints.TICKET_TYPES, eventId)
                .then().statusCode(201).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET_TYPE))
                .body("eventId", equalTo(eventId))
                .extract();

        int ticketTypeId = created.path("id");
        String location = created.header("Location");
        assertThat(location, endsWith("/" + eventId + "/ticket-types/" + ticketTypeId));
        given().spec(api)
                .when().get(location)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body("id", equalTo(ticketTypeId));
        checkTicketType(eventId, ticketTypeId, VALID_TICKET_TYPE);
    }

    @Test
    @DisplayName("Lists an event's ticket types")
    @Story(REQ_5)
    @TmsLink("TC-TYP-02")
    @Severity(SeverityLevel.NORMAL)
    @Tag("positive")
    void listsTicketTypesOfEvent() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);

        readTicketTypesOf(eventId).body("id", contains(ticketTypeId));
    }

    @Test
    @DisplayName("Replaces a ticket type")
    @Story(REQ_5)
    @TmsLink("TC-TYP-03")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void replacesTicketType() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);

        given().spec(api).body(REPLACEMENT_TICKET_TYPE)
                .when().put(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET_TYPE))
                .body("id", equalTo(ticketTypeId));

        checkTicketType(eventId, ticketTypeId, REPLACEMENT_TICKET_TYPE);
    }

    @Test
    @DisplayName("Deletes a ticket type")
    @Story(REQ_5)
    @TmsLink("TC-TYP-04")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void deletesTicketType() {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);

        given().spec(api)
                .when().delete(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                .then().statusCode(204).body(emptyOrNullString());

        given().spec(api)
                .when().get(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Ticket type " + ticketTypeId));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readSmallestTicketTypes")
    @DisplayName("Accepts the smallest price and the smallest capacity")
    @Story(REQ_5)
    @TmsLink("TC-TYP-05")
    @Severity(SeverityLevel.NORMAL)
    @Tag("edge")
    void acceptsSmallestValues(TicketTypeBody smallestTicketType) {
        int eventId = catalogue.createEvent();

        int ticketTypeId = catalogue.createTicketType(eventId, smallestTicketType);

        checkTicketType(eventId, ticketTypeId, smallestTicketType);
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readInvalidTicketTypes")
    @DisplayName("Rejects a new ticket type with bad input")
    @Story(REQ_5)
    @TmsLink("TC-TYP-06")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsInvalidTicketType(InvalidBody invalidTicketType) {
        int eventId = catalogue.createEvent();

        given().spec(api).body(invalidTicketType.values())
                .when().post(Endpoints.TICKET_TYPES, eventId)
                .then().spec(buildErrorSpec(400))
                .body("fields", hasKey(invalidTicketType.invalidField()));

        readTicketTypesOf(eventId).body("$", empty());
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readInvalidTicketTypes")
    @DisplayName("Rejects a replacement with bad input and keeps the old ticket type")
    @Story(REQ_5)
    @TmsLink("TC-TYP-07")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsInvalidReplacement(InvalidBody invalidTicketType) {
        int eventId = catalogue.createEvent();
        int ticketTypeId = catalogue.createTicketType(eventId);

        given().spec(api).body(invalidTicketType.values())
                .when().put(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                .then().spec(buildErrorSpec(400))
                .body("fields", hasKey(invalidTicketType.invalidField()));

        checkTicketType(eventId, ticketTypeId, VALID_TICKET_TYPE);
    }

    @ParameterizedTest(name = "({0})")
    @EnumSource(value = Method.class, names = {"GET", "PUT", "DELETE"})
    @DisplayName("Rejects a ticket type ID that does not exist")
    @Story(REQ_5)
    @TmsLink("TC-TYP-08")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsUnknownTicketType(Method method) {
        int eventId = catalogue.createEvent();

        buildRequest(method, REPLACEMENT_TICKET_TYPE)
                .when().request(method, Endpoints.TICKET_TYPE, eventId, UNKNOWN_IDS.ticketTypeId())
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Ticket type " + UNKNOWN_IDS.ticketTypeId()));
    }

    @ParameterizedTest(name = "({0})")
    @EnumSource(value = Method.class, names = {"GET", "POST"})
    @DisplayName("Rejects an event ID that does not exist")
    @Story(REQ_5)
    @TmsLink("TC-TYP-09")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsUnknownEvent(Method method) {
        buildRequest(method, VALID_TICKET_TYPE)
                .when().request(method, Endpoints.TICKET_TYPES, UNKNOWN_IDS.eventId())
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Event " + UNKNOWN_IDS.eventId()));
    }

    @Test
    @DisplayName("Rejects a ticket type that belongs to another event")
    @Story(REQ_5)
    @TmsLink("TC-TYP-10")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsTicketTypeOfAnotherEvent() {
        int eventId = catalogue.createEvent();
        int otherEventId = catalogue.createEvent();
        int otherTicketTypeId = catalogue.createTicketType(otherEventId);

        given().spec(api)
                .when().get(Endpoints.TICKET_TYPE, eventId, otherTicketTypeId)
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Ticket type " + otherTicketTypeId));
    }

    @Test
    @DisplayName("Rejects a ticket type without a capacity")
    @Story(REQ_5)
    @TmsLink("TC-TYP-11")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsMissingCapacity() {
        int eventId = catalogue.createEvent();
        Map<String, Object> withoutCapacity = Map.of(
                "name", VALID_TICKET_TYPE.name(), "price", VALID_TICKET_TYPE.price());

        // The error body is not checked: it breaks the contract (TESTPLAN.md section 8, D1).
        given().spec(api).body(withoutCapacity)
                .when().post(Endpoints.TICKET_TYPES, eventId)
                .then().statusCode(400).contentType(ContentType.JSON);

        readTicketTypesOf(eventId).body("$", empty());
    }

    static List<TicketTypeBody> readSmallestTicketTypes() {
        return TestDataReader.readList("smallest-ticket-types.json", TicketTypeBody.class);
    }

    static List<InvalidBody> readInvalidTicketTypes() {
        return TestDataReader.readList("invalid-ticket-types.json", InvalidBody.class);
    }

    private ValidatableResponse readTicketTypesOf(int eventId) {
        return given().spec(api)
                .when().get(Endpoints.TICKET_TYPES, eventId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET_TYPES));
    }

    private void checkTicketType(int eventId, int ticketTypeId, TicketTypeBody expected) {
        given().spec(api)
                .when().get(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.TICKET_TYPE))
                .body("name", equalTo(expected.name()))
                .body("price", equalTo(expected.price().floatValue()))
                .body("capacity", equalTo(expected.capacity()));
    }
}
