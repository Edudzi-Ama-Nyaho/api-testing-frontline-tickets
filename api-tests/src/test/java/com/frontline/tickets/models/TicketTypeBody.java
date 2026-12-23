package com.frontline.tickets.models;

import java.math.BigDecimal;

/** The JSON body that creates or replaces a ticket type. */
public record TicketTypeBody(String name, BigDecimal price, int capacity) {

    /** Returns the same ticket type with another number of places. */
    public TicketTypeBody withCapacity(int newCapacity) {
        return new TicketTypeBody(name, price, newCapacity);
    }
}
