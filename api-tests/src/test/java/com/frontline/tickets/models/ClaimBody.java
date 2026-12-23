package com.frontline.tickets.models;

import com.fasterxml.jackson.annotation.JsonInclude;

/** The JSON body that claims a ticket. A null email is left out, to test a missing field. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ClaimBody(String buyerEmail) {
}
