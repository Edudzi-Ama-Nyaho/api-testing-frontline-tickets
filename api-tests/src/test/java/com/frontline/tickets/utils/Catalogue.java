package com.frontline.tickets.utils;

import static io.restassured.RestAssured.given;

import com.frontline.tickets.models.EventBody;
import com.frontline.tickets.models.TicketTypeBody;
import com.frontline.tickets.specs.Endpoints;
import io.restassured.specification.RequestSpecification;
import java.util.ArrayList;
import java.util.List;

/** Creates the events and ticket types a test needs, and deletes them afterwards. */
public class Catalogue {

    private static final EventBody VALID_EVENT =
            TestDataReader.readObject("valid-event.json", EventBody.class);
    private static final TicketTypeBody VALID_TICKET_TYPE =
            TestDataReader.readObject("valid-ticket-type.json", TicketTypeBody.class);

    private final RequestSpecification api;
    private final List<Long> createdEventIds = new ArrayList<>();

    public Catalogue(RequestSpecification api) {
        this.api = api;
    }

    /** Creates a valid event and returns its ID. */
    public long createEvent() {
        long eventId = given().spec(api).body(VALID_EVENT)
                .when().post(Endpoints.EVENTS)
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
        createdEventIds.add(eventId);
        return eventId;
    }

    /** Creates a valid ticket type with this many places and returns its ID. */
    public long createTicketType(long eventId, int capacity) {
        return given().spec(api).body(VALID_TICKET_TYPE.withCapacity(capacity))
                .when().post(Endpoints.TICKET_TYPES, eventId)
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
    }

    /** Deletes every event created here, with its ticket types. Issued tickets stay. */
    public void deleteAll() {
        for (long eventId : createdEventIds) {
            deleteTicketTypes(eventId);
            given().spec(api)
                    .when().delete(Endpoints.EVENT, eventId)
                    .then().statusCode(204);
        }
        createdEventIds.clear();
    }

    /** Deleting an event leaves its ticket types behind in the API, so they go first. */
    private void deleteTicketTypes(long eventId) {
        List<Long> ticketTypeIds = given().spec(api)
                .when().get(Endpoints.TICKET_TYPES, eventId)
                .then().statusCode(200)
                .extract().jsonPath().getList("id", Long.class);
        for (long ticketTypeId : ticketTypeIds) {
            given().spec(api)
                    .when().delete(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                    .then().statusCode(204);
        }
    }
}
