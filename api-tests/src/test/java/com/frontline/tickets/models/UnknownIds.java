package com.frontline.tickets.models;

/** IDs that the API never gives out, for asking about things that do not exist. */
public record UnknownIds(long eventId, long ticketTypeId) {
}
