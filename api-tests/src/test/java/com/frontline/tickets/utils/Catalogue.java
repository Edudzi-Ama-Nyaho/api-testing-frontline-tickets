package com.frontline.tickets.utils;

import static io.restassured.RestAssured.given;

import com.frontline.tickets.models.EventBody;
import com.frontline.tickets.models.TicketTypeBody;
import com.frontline.tickets.specs.Endpoints;
import io.restassured.specification.RequestSpecification;
import java.util.ArrayList;
import java.util.List;

/**
 * Creates the events and ticket types a test needs, and deletes them afterwards. IDs are int, not
 * long, because REST Assured reads a small JSON number as an Integer and 5 does not equal 5L.
 */
public class Catalogue {

    private static final EventBody VALID_EVENT =
            TestDataReader.readObject("valid-event.json", EventBody.class);
    private static final TicketTypeBody VALID_TICKET_TYPE =
            TestDataReader.readObject("valid-ticket-type.json", TicketTypeBody.class);

    private final RequestSpecification api;
    private final List<Integer> createdEventIds = new ArrayList<>();

    public Catalogue(RequestSpecification api) {
        this.api = api;
    }

    /** Creates a valid event and returns its ID. */
    public int createEvent() {
        int eventId = given().spec(api).body(VALID_EVENT)
                .when().post(Endpoints.EVENTS)
                .then().statusCode(201)
                .extract().jsonPath().getInt("id");
        trackEvent(eventId);
        return eventId;
    }

    /** Remembers an event that a test created itself, so that it is deleted afterwards. */
    public void trackEvent(int eventId) {
        createdEventIds.add(eventId);
    }

    /** Creates the ticket type in valid-ticket-type.json and returns its ID. */
    public int createTicketType(int eventId) {
        return createTicketType(eventId, VALID_TICKET_TYPE);
    }

    /** Creates a valid ticket type with this many places and returns its ID. */
    public int createTicketType(int eventId, int capacity) {
        return createTicketType(eventId, VALID_TICKET_TYPE.withCapacity(capacity));
    }

    /** Creates this ticket type and returns its ID. */
    public int createTicketType(int eventId, TicketTypeBody ticketType) {
        return given().spec(api).body(ticketType)
                .when().post(Endpoints.TICKET_TYPES, eventId)
                .then().statusCode(201)
                .extract().jsonPath().getInt("id");
    }

    /** Deletes every tracked event that still exists, with its ticket types. Tickets stay. */
    public void deleteAll() {
        List<Integer> existingEventIds = given().spec(api)
                .when().get(Endpoints.EVENTS)
                .then().statusCode(200)
                .extract().jsonPath().getList("id", Integer.class);
        createdEventIds.stream()
                .filter(existingEventIds::contains)
                .forEach(this::deleteEvent);
        createdEventIds.clear();
    }

    private void deleteEvent(int eventId) {
        deleteTicketTypes(eventId);
        given().spec(api)
                .when().delete(Endpoints.EVENT, eventId)
                .then().statusCode(204);
    }

    /** Deleting an event leaves its ticket types behind in the API, so they go first. */
    private void deleteTicketTypes(int eventId) {
        List<Integer> ticketTypeIds = given().spec(api)
                .when().get(Endpoints.TICKET_TYPES, eventId)
                .then().statusCode(200)
                .extract().jsonPath().getList("id", Integer.class);
        for (int ticketTypeId : ticketTypeIds) {
            given().spec(api)
                    .when().delete(Endpoints.TICKET_TYPE, eventId, ticketTypeId)
                    .then().statusCode(204);
        }
    }
}
