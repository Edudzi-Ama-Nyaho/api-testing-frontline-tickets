package com.frontline.tickets.models;

/** IDs that the API never gives out, for asking about things that do not exist. */
public record UnknownIds(int eventId, int ticketTypeId) {
}
