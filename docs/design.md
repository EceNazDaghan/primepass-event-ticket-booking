# Design matching the maintenance release

## Use cases

The actor is a trusted **local operator**, not an authenticated customer/admin role.

```mermaid
flowchart LR
    Operator[Local operator] --> Browse[Browse four sample events]
    Operator --> Purchase[Enter customer and seat; purchase demo ticket]
    Operator --> Select[Select saved ticket]
    Select --> Refund[Request eligible refund]
    Operator --> Clear[Clear output only]
    Launch[Application launch] --> Load[Validate and reload saved history and seat occupancy]
```

The Java service also supports event cancellation for tests/integration. No administrator GUI or real payment gateway is implemented.

## Class diagram

```mermaid
classDiagram
    class Event {
      <<abstract>>
      -String eventID
      -Set reservedSeats
      -boolean cancelled
      +calculatePrice() double
      +checkAvailability() boolean
    }
    Event <|-- Concert
    Event <|-- Workshop
    Event <|-- SportsEvent
    Event <|-- Conference
    class Refundable {
      <<interface>>
      +allowsRefund() boolean
    }
    Refundable <|.. Concert
    Refundable <|.. Workshop
    Event --> Venue
    Ticket --> Event
    Ticket --> User
    class Ticket {
      -String ticketID
      -BigDecimal price
      -Status status
      -Instant purchasedAt
    }
    PrimePassFrame --> BookingSystemGUI
    BookingSystemGUI --> Event
    BookingSystemGUI --> Ticket
    BookingSystemGUI --> FileHandler
    FileHandler --> Ticket : serializes explicit fields
```

The original class name `BookingSystemGUI` is retained for continuity; it is now a UI-independent service. Owning state is coordinated there. Tickets/customers/venue configuration are immutable. Event occupancy and cancellation change only through package-private operations after storage commits. A ticket's UUID and event association remain unchanged on refund; refund creates an immutable record with a new status.

## Purchase activity

```mermaid
flowchart TD
    Start[Purchase requested] --> Validate[Validate customer, catalogue event, seat and discount]
    Validate --> Available{Not cancelled; capacity and seat available?}
    Available -- No --> Reject[Show validation or business-rule error; no state change]
    Available -- Yes --> Candidate[Create UUID ticket and candidate history]
    Candidate --> Save[Write and flush temporary snapshot; atomic replace]
    Save --> Durable{Save succeeded?}
    Durable -- No --> Error[Show save failure; previous disk and memory state retained]
    Durable -- Yes --> Commit[Reserve seat and publish ticket in memory]
    Commit --> Done[Display saved demo ticket]
```

## Purchase sequence

```mermaid
sequenceDiagram
    actor Operator
    participant UI as PrimePassFrame
    participant Service as BookingSystemGUI
    participant Event
    participant Store as FileHandler
    participant Disk
    Operator->>UI: Purchase Ticket
    UI->>Service: selectEvent(customer,event,seat,code)
    Service->>Event: Validate cancellation, capacity, seat and price
    Event-->>Service: Validated
    Service->>Store: save(candidate snapshot)
    Store->>Disk: Write temporary UTF-8 file, flush, atomic replace
    alt Save fails
        Store-->>UI: IOException propagated through service
        UI-->>Operator: No new sale recorded
    else Save succeeds
        Store-->>Service: Durable save completed
        Service->>Event: reserveSeat(seat)
        Service-->>UI: Saved Ticket
        UI-->>Operator: Display confirmation
    end
```

Refund follows the same save-before-memory pattern: look up the selected stored ticket, reject duplicate/ineligible refunds, save a refunded copy, then release its seat. The event dropdown is never consulted for refund identity.

## Storage format and boundaries

Format version 1 stores the catalogue event IDs/cancelled flags and every ticket's UUID, event ID, canonical seat, two-decimal price, customer name/email, purchase instant and status. Reload validates every field before applying any state, checks active-seat and ticket-ID uniqueness, and rejects missing/unknown/duplicate keys.

An exclusive lock protects the local store for the application's lifetime. The data is plain text and not tamper-evident or access-controlled by the application. It is not a database or a multi-user payment system. The sample catalogue is fixed in `EventCatalog`; an administrator authoring UI is outside this release.
