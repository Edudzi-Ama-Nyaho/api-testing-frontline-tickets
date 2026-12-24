# Frontline Tickets API test plan

Version 1.0 · Last updated: 24 Dec 2026 · Owner: Edudzi Ama Nyaho

**The two tests that matter most**

| Guarantee | Proved by | Bug it would catch |
|---|---|---|
| A repeated claim never issues a second ticket | TC-CLM-02, `TicketClaimTest.issuesOneTicketWhenClaimIsRepeated` | A retry saves a second ticket, even if its reply looks right |
| A sold-out event is refused | TC-CLM-03, `TicketClaimTest.rejectsClaimWhenSoldOut` | The capacity check is missing or off by one, or a refused claim is saved anyway |

## 1. Introduction

Frontline Tickets sells event tickets through its website. The website depends on this API for every
sale: a buyer claims a ticket, a sold-out event is refused, and a claim sent twice still gives one
ticket. An untested change once broke that last promise, and the founder refunded the duplicate by
hand. This plan describes the tests that run on every push to stop that happening again.

The contract is the API's OpenAPI document, served at `/v3/api-docs`. The requirements below come
from the brief and that contract.

| ID | Requirement |
|---|---|
| REQ-1 | A buyer can claim a ticket for an event |
| REQ-2 | A repeated claim never issues a second ticket |
| REQ-3 | A sold-out event is refused, and nothing is saved |
| REQ-4 | Issued tickets can always be read back |
| REQ-5 | Events and ticket types can be created, read, replaced and deleted as the contract says |
| REQ-6 | Availability and sales match the tickets issued |

Capacity belongs to a ticket type, so "a sold-out event" means the ticket type being claimed has no
places left.

## 2. Scope and objectives

**In scope:** all 15 operations of the API in `api/`, with their status codes, headers and bodies.

**Out of scope, and why:**
- **Requests arriving at the same instant.** This suite proves that retries sent one after the other
  are safe. The API's own `TicketConcurrencyTest` in `api/` covers simultaneous claims.
- **Retrying after the event is deleted, and cutting capacity below the tickets sold.** The API's
  own `TicketApiTest` covers both, and the pipeline runs it before this suite.
- **Repeating a POST for an event or ticket type.** It creates a second one by design; only claims
  promise retry safety.
- **Every validation rule.** A few invalid inputs per endpoint prove the 400 contract; the rest
  belongs in the API's own tests.
- **Load, security and login.** The API has no login, and the brief asks for neither load nor
  security tests.
- **The website itself.** Only the API is tested.

**Done means:** all 45 test cases below are automated and passing in the pipeline, a test broken on
purpose turns the pipeline red, and every run publishes its report.

The API's source is not changed. A bug found here is reported in section 8.

## 3. Test approach and technique

- **Three types of case** for every requirement: positive (valid input works), negative (invalid
  input is refused) and edge (values on a limit).
- **Equivalence partitioning:** inputs the API should treat the same are one group, tested with one
  value. For example, `not-an-email` stands for every badly formed email.
- **Boundary value analysis:** values on both sides of a limit. Capacity 0 and 1, price -0.01 and
  0.00, email length 254 and 255, and the last place against the first refusal.
- **Data-driven tests:** where a row lists "Cases", one test method runs once per case, read from a
  JSON file.
- **Independent tests:** each test creates its own event, ticket type, key and email, checks only
  those, and deletes its events and ticket types afterwards. Tickets cannot be deleted, by design.

Every test checks:

| Part | Check |
|---|---|
| Status | The exact documented code |
| Headers | `application/json` on every body; on a 201, a `Location` that a GET can follow |
| Body | The shape, against a JSON Schema, and the known values. New fields are allowed, so the coming ticket tiers do not break these tests |
| Errors | The `ApiError` shape, with the same status inside the body. A 400 names the bad input in `fields`; a 404, 409 or 422 names the problem in `message` |
| After a refusal | Where data could have changed, a read-back shows that it did not. The exception is a refused new event (TC-EVT-06, TC-EVT-09): it has no ID to look up, and the event list can hold other data |

The contract does not mark any response field as required, so this plan treats every documented
field as always present. The three null fields in TC-SAL-03 are the only exception.

## 4. Endpoints

| Endpoint | Method | Test cases |
|---|---|---|
| `/api/events/{eventId}/ticket-types/{ticketTypeId}/tickets` | POST | CLM-01 to CLM-12 |
| `/api/tickets/{ticketId}` | GET | LKP-01, LKP-02, LKP-06 |
| `/api/tickets?buyerEmail=` | GET | LKP-03 to LKP-05, LKP-07 |
| `/api/events` | GET | EVT-02 |
| `/api/events` | POST | EVT-01, EVT-06, EVT-09 |
| `/api/events/{id}` | GET | EVT-01, EVT-08 |
| `/api/events/{id}` | PUT | EVT-03, EVT-07, EVT-08 |
| `/api/events/{id}` | DELETE | EVT-04, EVT-05, EVT-08 |
| `/api/events/{eventId}/ticket-types` | GET | TYP-02, TYP-09 |
| `/api/events/{eventId}/ticket-types` | POST | TYP-01, TYP-05, TYP-06, TYP-09, TYP-11 |
| `/api/events/{eventId}/ticket-types/{id}` | GET | TYP-01, TYP-08, TYP-10 |
| `/api/events/{eventId}/ticket-types/{id}` | PUT | TYP-03, TYP-07, TYP-08 |
| `/api/events/{eventId}/ticket-types/{id}` | DELETE | TYP-04, TYP-08 |
| `/api/events/{eventId}/ticket-types/{ticketTypeId}/availability` | GET | SAL-01, SAL-04 |
| `/api/events/{eventId}/sales` | GET | SAL-02, SAL-03, SAL-05, SAL-06 |

| Requirement | Positive | Negative | Edge |
|---|---|---|---|
| REQ-1 Claim | CLM-01 | CLM-07, CLM-09, CLM-10 | CLM-08 |
| REQ-2 Retry | CLM-02 | CLM-06, CLM-12 | CLM-05, CLM-11 |
| REQ-3 Sold out | CLM-01 | CLM-03 | CLM-04 |
| REQ-4 Read tickets | LKP-01, LKP-03 | LKP-02, LKP-05 | LKP-04, LKP-06, LKP-07 |
| REQ-5 Events | EVT-01, EVT-02, EVT-03, EVT-04 | EVT-06, EVT-07, EVT-08, EVT-09 | EVT-05 |
| REQ-5 Ticket types | TYP-01, TYP-02, TYP-03, TYP-04 | TYP-06, TYP-07, TYP-08, TYP-09, TYP-10, TYP-11 | TYP-05 |
| REQ-6 Sales | SAL-01, SAL-02 | SAL-04, SAL-05 | SAL-03, SAL-06 |

## 5. Test cases

Unless a row says otherwise:
- requests with a body send `Content-Type: application/json`, and claims send an `Idempotency-Key`
  header holding a new UUID;
- the valid event is `Harmattan Jazz Night` at `Accra Arts Centre`, `2027-03-06T19:00:00`;
- the valid ticket type is `Balcony`, price 120.50, capacity 5;
- "unknown" means ID 999999999, or for a ticket `00000000-0000-0000-0000-000000000000`.

The actual result, pass or fail, is recorded for each test case in the Allure report of every run.

### TC-CLM-02, step by step: a repeated claim

1. Given a new event with one ticket type of capacity 5, a new key and a new buyer email.
2. When the claim is sent, then the reply is 201. Keep the ticket's `id`.
3. When exactly the same claim is sent again, then the reply is 200, with the same `id` and
   `Location`.
4. Then `GET /api/tickets?buyerEmail=` for that buyer returns exactly one ticket, with that `id`.
5. And the ticket type's availability shows `issued` 1 and `placesLeft` 4.

Steps 4 and 5 are the proof. The 200 in step 3 only shows what the API said.

### TC-CLM-03, step by step: a sold-out event

1. Given a new event with one ticket type of capacity 1, already claimed by a first buyer.
2. When a second buyer sends a valid claim with a new key, then the reply is 409, and its `message`
   names the ticket type.
3. Then the second buyer's ticket list is empty.
4. And availability shows `issued` 1, `placesLeft` 0 and `soldOut` true.

### Claiming: `TicketClaimTest`

`POST /api/events/{eventId}/ticket-types/{ticketTypeId}/tickets`

| ID | Test method | Scenario | Type | Precondition | Request data | Expected result |
|---|---|---|---|---|---|---|
| TC-CLM-01 | `issuesTicketForValidClaim` | Claim a ticket | Positive | Capacity 5, none issued | New key, new email | 201; `Location` leads to the ticket; body holds the event, ticket type, name, price and email |
| TC-CLM-02 | `issuesOneTicketWhenClaimIsRepeated` | **Send the same claim twice** | Positive | None issued. Cases: capacity 5 sent twice; capacity 5 sent five times; capacity 2 sent three times | The same key and email each time | 201, then 200 with the same `id` and `Location`; one ticket exists (steps above) |
| TC-CLM-03 | `rejectsClaimWhenSoldOut` | **Claim when sold out** | Negative | Cases: capacity 1 or 3, all issued | New key, one more buyer | 409 naming the ticket type; nothing saved (steps above) |
| TC-CLM-04 | `issuesLastAvailableTicket` | Claim the last place | Edge | Cases: capacity 1 or 3, all but one issued | New key, new email | 201; availability shows 0 left and sold out |
| TC-CLM-05 | `returnsSameTicketWhenRepeatedAfterSellOut` | Retry the claim that took the last place | Edge | Cases: capacity 1 or 3, all issued | The last buyer's key and email again | 200 with the same `id`, not 409 |
| TC-CLM-06 | `rejectsKeyUsedByAnotherBuyer` | Use another buyer's key | Negative | One ticket issued | The used key, another email | 422 naming the key; the other buyer has no ticket and no place is taken |
| TC-CLM-07 | `rejectsInvalidClaim` | Claim with bad input | Negative | Capacity 5, none issued | Cases: key missing; key `not-a-uuid`; email missing; email blank; `not-an-email`; email of 255 characters | 400 naming `Idempotency-Key` or `buyerEmail`; no place taken |
| TC-CLM-08 | `acceptsLongestEmail` | Claim with the longest email allowed | Edge | Capacity 5, none issued | A valid email of 254 characters | 201 with that email |
| TC-CLM-09 | `rejectsClaimForUnknownEventOrTicketType` | Claim something that does not exist | Negative | One event with one ticket type | Cases: unknown event; unknown ticket type | 404 naming the ID; the buyer has no ticket |
| TC-CLM-10 | `rejectsClaimForTicketTypeOfAnotherEvent` | Mix up two events | Negative | Events A and B, each with a ticket type | Event A with B's ticket type | 404; no place taken |
| TC-CLM-11 | `returnsSameTicketForEmailInOtherCapitals` | Retry with the email in capitals and with spaces | Edge | One ticket issued | The same key; the same email in capitals, with a space on each side | 200 with the same `id`; still one ticket |
| TC-CLM-12 | `rejectsKeyUsedForAnotherTicketType` | Use a key again for another ticket type | Negative | Two ticket types, one ticket issued | The used key and the same email, for the other ticket type | 422 naming the key; no place taken |

### Reading tickets: `TicketLookupTest`

`GET /api/tickets/{ticketId}` and `GET /api/tickets?buyerEmail=`

| ID | Test method | Scenario | Type | Precondition | Request data | Expected result |
|---|---|---|---|---|---|---|
| TC-LKP-01 | `returnsTicketById` | Read a ticket | Positive | One ticket issued | Its ID in the path | 200, the same ticket |
| TC-LKP-02 | `rejectsUnknownTicketId` | Read a ticket that does not exist | Negative | None | Cases: the unknown UUID; `not-a-uuid` | 404 naming the ID |
| TC-LKP-03 | `listsTicketsOfOneBuyer` | List a buyer's tickets | Positive | Two tickets for one buyer, one for another | The first buyer's email | 200, exactly that buyer's two tickets |
| TC-LKP-04 | `listsNothingForBuyerWithoutTickets` | List for a buyer with no tickets | Edge | None | A new email | 200, `[]` |
| TC-LKP-05 | `rejectsInvalidBuyerEmail` | List with a bad email | Negative | None | Cases: missing; blank; `not-an-email` | 400 naming `buyerEmail` |
| TC-LKP-06 | `returnsTicketAfterItsTypeIsDeleted` | Read a ticket after its type is deleted | Edge | One ticket issued, then its type deleted | Its ID in the path | 200, the ticket unchanged |
| TC-LKP-07 | `listsTicketsForEmailInOtherCapitals` | List a buyer's tickets with the email in capitals | Edge | One ticket issued | The buyer's email in capitals | 200, that buyer's ticket |

### Events: `EventTest`

`/api/events` and `/api/events/{id}`

| ID | Test method | Scenario | Type | Precondition | Request data | Expected result |
|---|---|---|---|---|---|---|
| TC-EVT-01 | `createsEvent` | POST: create an event | Positive | None | The valid event | 201; `Location` leads to the event; the values sent |
| TC-EVT-02 | `listsCreatedEvent` | GET: list the events | Positive | One event created | None | 200, the new event once |
| TC-EVT-03 | `replacesEvent` | PUT: replace an event | Positive | One event created | New name, venue and time | 200; a later GET shows the new values |
| TC-EVT-04 | `deletesEvent` | DELETE: delete an event | Positive | One event created | Its ID in the path | 204 with no body; a later GET gives 404 |
| TC-EVT-05 | `rejectsSecondDelete` | DELETE: delete it twice | Edge | One event created, then deleted | Its ID again | 404 naming the ID |
| TC-EVT-06 | `rejectsInvalidEvent` | POST: bad input | Negative | None | Cases: name missing; name blank; venue missing; venue blank; `startsAt` missing | 400 naming the field |
| TC-EVT-07 | `rejectsInvalidReplacement` | PUT: bad input | Negative | One event created | The cases of TC-EVT-06 | 400 naming the field; a later GET shows the old values |
| TC-EVT-08 | `rejectsUnknownEvent` | GET, PUT, DELETE: unknown event | Negative | None | Cases: each method on the unknown ID | 404 naming the ID |
| TC-EVT-09 | `rejectsUnreadableEvent` | POST: a body that cannot be read | Negative | None | Cases: malformed JSON; `startsAt` of `tomorrow` | 400; the body is not checked (defect D1) |

### Ticket types: `TicketTypeTest`

`/api/events/{eventId}/ticket-types` and `/api/events/{eventId}/ticket-types/{id}`

| ID | Test method | Scenario | Type | Precondition | Request data | Expected result |
|---|---|---|---|---|---|---|
| TC-TYP-01 | `createsTicketType` | POST: create a ticket type | Positive | One event | The valid ticket type | 201; `Location` leads to it; the values sent |
| TC-TYP-02 | `listsTicketTypesOfEvent` | GET: list an event's ticket types | Positive | One ticket type created | The event's ID | 200, exactly that ticket type |
| TC-TYP-03 | `replacesTicketType` | PUT: replace a ticket type | Positive | One ticket type created | New name, price and capacity | 200; a later GET shows the new values |
| TC-TYP-04 | `deletesTicketType` | DELETE: delete a ticket type | Positive | One ticket type created | Its ID in the path | 204 with no body; a later GET gives 404 |
| TC-TYP-05 | `acceptsSmallestValues` | POST: values on the limit | Edge | One event | Cases: price 0.00; capacity 1 | 201 with the values sent |
| TC-TYP-06 | `rejectsInvalidTicketType` | POST: bad input | Negative | One event | Cases: name blank; price missing; price -0.01; capacity 0 | 400 naming the field; the event has no ticket type |
| TC-TYP-07 | `rejectsInvalidReplacement` | PUT: bad input | Negative | One ticket type created | The cases of TC-TYP-06 | 400 naming the field; a later GET shows the old values |
| TC-TYP-08 | `rejectsUnknownTicketType` | GET, PUT, DELETE: unknown ticket type | Negative | One event | Cases: each method on the unknown ID | 404 naming the ID |
| TC-TYP-09 | `rejectsUnknownEvent` | GET, POST: unknown event | Negative | None | Cases: each method on the unknown event | 404 naming the event |
| TC-TYP-10 | `rejectsTicketTypeOfAnotherEvent` | GET: mix up two events | Negative | Events A and B, each with a ticket type | Event A with B's ticket type | 404 |
| TC-TYP-11 | `rejectsMissingCapacity` | POST: no capacity | Negative | One event | The valid ticket type without `capacity` | 400; the body is not checked (defect D1); the event has no ticket type |

### Sales: `SalesTest`

`GET /api/events/{eventId}/ticket-types/{ticketTypeId}/availability` and
`GET /api/events/{eventId}/sales`

| ID | Test method | Scenario | Type | Precondition | Request data | Expected result |
|---|---|---|---|---|---|---|
| TC-SAL-01 | `countsIssuedTickets` | Availability after claims | Positive | Cases: capacity 5, none issued; capacity 5, two issued; capacity 2, both issued | The IDs in the path | 200: left 5, 3 and 0; sold out only in the last case |
| TC-SAL-02 | `addsUpSalesOfAllTicketTypes` | Sales of two ticket types | Positive | One ticket at 120.50, two at 150.75 | The event's ID | 200: 3 issued, revenue 422.00, one line per ticket type |
| TC-SAL-03 | `keepsSalesOfDeletedTicketType` | Sales after a type is deleted | Edge | One ticket at 120.50, then its type deleted | The event's ID | 200: its line stays, with name and revenue; `capacity`, `placesLeft` and `soldOut` are null |
| TC-SAL-04 | `rejectsUnknownTicketType` | Availability: unknown ticket type | Negative | One event | The unknown ID | 404 naming the ID |
| TC-SAL-05 | `rejectsUnknownEvent` | Sales: unknown event | Negative | None | The unknown ID | 404 naming the ID |
| TC-SAL-06 | `keepsSalePriceAfterPriceChange` | Sales after a price change | Edge | One ticket at 120.50, then the price becomes 150.75 | The event's ID | 200: revenue stays 120.50 |

## 6. Environment and tools

| Tool | Used for |
|---|---|
| Postman | Exploring and sanity-checking the endpoints by hand (`postman/`) |
| REST Assured, JUnit 5 and Maven | The automated suite (`api-tests/`), on Java 21 |
| Docker and GitHub Actions | Running the suite the same way on every push |
| Allure | A report of every run, readable without the console log |

To run the tests, open a terminal in `api-tests/`. These commands are for Windows; on Linux and
macOS, start them with `./mvnw` instead of `mvnw.cmd`. Only Java 21 or later is needed: the wrapper
downloads Maven.
1. Start the API and leave it running. It is ready when it prints `Started TicketsApiApplication`,
   and it listens on port 8080: `mvnw.cmd --file ../api/pom.xml spring-boot:run`
2. Postman: import both files in `postman/`, select the `local` environment and run the collection
   from top to bottom.
3. Automated suite, in a second terminal: `mvnw.cmd test -Dapi.baseUri=http://localhost:8080`

The address always comes from outside the code. The run stops with a clear message if none is given.

## 7. Deliverables

- This test plan
- The Postman collection and its environment (`postman/`)
- The automated suite (`api-tests/`), its Dockerfile and its GitHub Actions workflow
- An Allure report from every run, with a sample kept in the repository
- The defect log (section 8)
- A README with the test note, the rationale and the summary of the final run

## 8. Defect log

Found while exploring with Postman on 23 December 2026. They are reported, not fixed.
Their owner is the team that maintains the API.

| ID | Contract says | API does | How the suite treats it |
|---|---|---|---|
| D1 | Every 400 is an `ApiError` | A body that cannot be read (malformed JSON, or no `capacity`) gets Spring's default error, with `path` but without `message` and `fields` | Checks the 400, not the body; TC-TYP-11 also checks that nothing was saved. Demanding `ApiError` would keep the pipeline red for a bug this project may not fix |
| D2 | `capacity` is optional when creating or replacing a ticket type | Leaving it out gives 400 | Expects the 400 |
| D3 | No response field is marked as required | Every field is sent | The schemas require every documented field (section 3) |
