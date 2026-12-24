package com.frontline.tickets.tests.events;

import static com.frontline.tickets.specs.ResponseSpecs.buildErrorSpec;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import com.frontline.tickets.base.BaseTest;
import com.frontline.tickets.models.EventBody;
import com.frontline.tickets.models.InvalidBody;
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
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Creating, reading, replacing and deleting events: TESTPLAN.md, test cases TC-EVT. */
@Feature("Managing events")
class EventTest extends BaseTest {

    private static final String REQ_5 = "REQ-5: Events and ticket types can be created, read, "
            + "replaced and deleted as the contract says";
    private static final EventBody VALID_EVENT =
            TestDataReader.readObject("valid-event.json", EventBody.class);
    private static final EventBody REPLACEMENT_EVENT =
            TestDataReader.readObject("replacement-event.json", EventBody.class);
    private static final UnknownIds UNKNOWN_IDS =
            TestDataReader.readObject("unknown-ids.json", UnknownIds.class);

    @Test
    @DisplayName("Creates an event")
    @Story(REQ_5)
    @TmsLink("TC-EVT-01")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void createsEvent() {
        ExtractableResponse<Response> created = given().spec(api).body(VALID_EVENT)
                .when().post(Endpoints.EVENTS)
                .then().statusCode(201).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.EVENT))
                .extract();
        int eventId = created.path("id");
        catalogue.trackEvent(eventId);

        String location = created.header("Location");
        assertThat(location, endsWith(Endpoints.EVENTS + "/" + eventId));
        checkEventAt(location, VALID_EVENT);
    }

    @Test
    @DisplayName("Lists a created event once")
    @Story(REQ_5)
    @TmsLink("TC-EVT-02")
    @Severity(SeverityLevel.NORMAL)
    @Tag("positive")
    void listsCreatedEvent() {
        int eventId = catalogue.createEvent();

        given().spec(api)
                .when().get(Endpoints.EVENTS)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.EVENTS))
                .body("findAll { it.id == " + eventId + " }.name", contains(VALID_EVENT.name()));
    }

    @Test
    @DisplayName("Replaces an event")
    @Story(REQ_5)
    @TmsLink("TC-EVT-03")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void replacesEvent() {
        int eventId = catalogue.createEvent();

        given().spec(api).body(REPLACEMENT_EVENT)
                .when().put(Endpoints.EVENT, eventId)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.EVENT))
                .body("id", equalTo(eventId));

        checkEventAt(Endpoints.EVENTS + "/" + eventId, REPLACEMENT_EVENT);
    }

    @Test
    @DisplayName("Deletes an event")
    @Story(REQ_5)
    @TmsLink("TC-EVT-04")
    @Severity(SeverityLevel.CRITICAL)
    @Tag("positive")
    void deletesEvent() {
        int eventId = catalogue.createEvent();

        given().spec(api)
                .when().delete(Endpoints.EVENT, eventId)
                .then().statusCode(204).body(emptyOrNullString());

        given().spec(api)
                .when().get(Endpoints.EVENT, eventId)
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Event " + eventId));
    }

    @Test
    @DisplayName("Rejects a second delete of the same event")
    @Story(REQ_5)
    @TmsLink("TC-EVT-05")
    @Severity(SeverityLevel.NORMAL)
    @Tag("edge")
    void rejectsSecondDelete() {
        int eventId = catalogue.createEvent();
        given().spec(api)
                .when().delete(Endpoints.EVENT, eventId)
                .then().statusCode(204);

        given().spec(api)
                .when().delete(Endpoints.EVENT, eventId)
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Event " + eventId));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readInvalidEvents")
    @DisplayName("Rejects a new event with bad input")
    @Story(REQ_5)
    @TmsLink("TC-EVT-06")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsInvalidEvent(InvalidBody invalidEvent) {
        given().spec(api).body(invalidEvent.values())
                .when().post(Endpoints.EVENTS)
                .then().spec(buildErrorSpec(400))
                .body("fields", hasKey(invalidEvent.invalidField()));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readInvalidEvents")
    @DisplayName("Rejects a replacement with bad input and keeps the old event")
    @Story(REQ_5)
    @TmsLink("TC-EVT-07")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsInvalidReplacement(InvalidBody invalidEvent) {
        int eventId = catalogue.createEvent();

        given().spec(api).body(invalidEvent.values())
                .when().put(Endpoints.EVENT, eventId)
                .then().spec(buildErrorSpec(400))
                .body("fields", hasKey(invalidEvent.invalidField()));

        checkEventAt(Endpoints.EVENTS + "/" + eventId, VALID_EVENT);
    }

    @ParameterizedTest(name = "({0})")
    @EnumSource(value = Method.class, names = {"GET", "PUT", "DELETE"})
    @DisplayName("Rejects an event ID that does not exist")
    @Story(REQ_5)
    @TmsLink("TC-EVT-08")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsUnknownEvent(Method method) {
        buildRequest(method, REPLACEMENT_EVENT)
                .when().request(method, Endpoints.EVENT, UNKNOWN_IDS.eventId())
                .then().spec(buildErrorSpec(404))
                .body("message", containsString("Event " + UNKNOWN_IDS.eventId()));
    }

    @ParameterizedTest(name = "({0})")
    @MethodSource("readUnreadableEvents")
    @DisplayName("Rejects an event whose body cannot be read")
    @Story(REQ_5)
    @TmsLink("TC-EVT-09")
    @Severity(SeverityLevel.NORMAL)
    @Tag("negative")
    void rejectsUnreadableEvent(UnreadableBody unreadableEvent) {
        // The error body is not checked: it breaks the contract (TESTPLAN.md section 8, D1).
        given().spec(api).body(unreadableEvent.body())
                .when().post(Endpoints.EVENTS)
                .then().statusCode(400).contentType(ContentType.JSON);
    }

    static List<InvalidBody> readInvalidEvents() {
        return TestDataReader.readList("invalid-events.json", InvalidBody.class);
    }

    static List<UnreadableBody> readUnreadableEvents() {
        return TestDataReader.readList("unreadable-events.json", UnreadableBody.class);
    }

    private void checkEventAt(String location, EventBody expectedEvent) {
        given().spec(api)
                .when().get(location)
                .then().statusCode(200).contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(Schemas.EVENT))
                .body("name", equalTo(expectedEvent.name()))
                .body("venue", equalTo(expectedEvent.venue()))
                .body("startsAt", equalTo(expectedEvent.startsAt()));
    }

    /** One case from unreadable-events.json. The body is sent exactly as written there. */
    record UnreadableBody(String scenario, String body) {

        /** Names the case in the test report. */
        @Override
        public String toString() {
            return scenario;
        }
    }
}
