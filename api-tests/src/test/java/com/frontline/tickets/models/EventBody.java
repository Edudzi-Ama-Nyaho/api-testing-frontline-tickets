package com.frontline.tickets.models;

/** The JSON body that creates or replaces an event. */
public record EventBody(String name, String venue, String startsAt) {
}
