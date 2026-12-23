package com.frontline.tickets.specs;

/** The API's paths, as its OpenAPI document names them. */
public final class Endpoints {

    public static final String EVENTS = "/api/events";
    public static final String EVENT = EVENTS + "/{eventId}";
    public static final String TICKET_TYPES = EVENT + "/ticket-types";
    public static final String TICKET_TYPE = TICKET_TYPES + "/{ticketTypeId}";
    public static final String CLAIMS = TICKET_TYPE + "/tickets";
    public static final String AVAILABILITY = TICKET_TYPE + "/availability";
    public static final String SALES = EVENT + "/sales";
    public static final String TICKETS = "/api/tickets";
    public static final String TICKET = TICKETS + "/{ticketId}";

    private Endpoints() {
    }
}
