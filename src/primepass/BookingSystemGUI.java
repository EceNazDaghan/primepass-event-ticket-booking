package primepass;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

/** Original class name retained; this class is the UI-independent booking service. */
public final class BookingSystemGUI implements AutoCloseable {
    private static final int MAX_TICKETS = 10_000;
    private final FileHandler fileHandler;
    private final LinkedHashMap<String, Event> events = new LinkedHashMap<>();
    private final LinkedHashMap<String, Ticket> tickets = new LinkedHashMap<>();
    private boolean closed;

    public BookingSystemGUI(FileHandler fileHandler) throws IOException { this(fileHandler, EventCatalog.sampleEvents()); }

    public BookingSystemGUI(FileHandler fileHandler, Collection<Event> catalogue) throws IOException {
        this.fileHandler = Objects.requireNonNull(fileHandler, "Storage is required.");
        try {
            for (Event event : catalogue) {
                Objects.requireNonNull(event, "Event is required.");
                if (event.getSoldTickets() != 0 || event.isCancelled()) throw new IllegalArgumentException("Use a fresh catalogue when opening storage.");
                if (events.putIfAbsent(event.getEventID(), event) != null) throw new IllegalArgumentException("Duplicate event ID.");
                Validation.money(event.calculatePrice());
            }
            if (events.isEmpty()) throw new IllegalArgumentException("At least one event is required.");
            restore(fileHandler.load());
        } catch (IOException | RuntimeException ex) {
            try { fileHandler.close(); } catch (IOException closeError) { ex.addSuppressed(closeError); }
            if (ex instanceof IOException) throw (IOException) ex;
            throw new IOException("Cannot load this catalogue/storage: " + ex.getMessage() + ". Existing data was not changed.", ex);
        }
    }

    public synchronized List<Event> getEvents() { return List.copyOf(events.values()); }
    public synchronized List<Ticket> getTickets() { return List.copyOf(tickets.values()); }
    public synchronized Ticket getTicket(String id) { return tickets.get(id); }
    public synchronized Ticket getLastTicket() {
        Ticket last = null;
        for (Ticket ticket : tickets.values()) last = ticket;
        return last;
    }

    public synchronized Ticket selectEvent(User customer, Event event, String seatNumber, String discountCode)
            throws EventSoldOutException, EventCancelledException, IOException {
        ensureOpen();
        Objects.requireNonNull(customer, "Customer is required.");
        if (event == null || events.get(event.getEventID()) != event) throw new IllegalArgumentException("Choose an event from this catalogue.");
        if (event.isCancelled()) throw new EventCancelledException(event.getTitle() + " has been cancelled.");
        if (!event.checkAvailability()) throw new EventSoldOutException(event.getTitle() + " is sold out.");
        String seat = event.getVenue().normalizeSeat(seatNumber);
        if (event.isSeatBooked(seat)) throw new IllegalArgumentException("Seat " + seat + " is already booked for this event.");
        if (tickets.size() >= MAX_TICKETS) throw new IllegalStateException("The local demo history limit is 10,000 tickets. Archive the data before continuing.");
        String code = discountCode == null ? "" : discountCode.trim();
        double amount;
        if (event instanceof Concert) amount = ((Concert) event).calculatePrice(code);
        else {
            if (!code.isEmpty()) throw new IllegalArgumentException("Discount codes are available only for concerts.");
            amount = event.calculatePrice();
        }
        String id;
        do { id = "TCK-" + UUID.randomUUID(); } while (tickets.containsKey(id));
        Ticket ticket = new Ticket(id, Validation.money(amount), event, seat, customer, Instant.now(), Ticket.Status.PURCHASED);
        LinkedHashMap<String, Ticket> next = new LinkedHashMap<>(tickets);
        next.put(id, ticket);
        // No in-memory seat/ticket changes occur before the atomic save succeeds.
        fileHandler.save(cancellations(), next.values());
        event.reserveSeat(seat);
        tickets.put(id, ticket);
        return ticket;
    }

    public synchronized Ticket refundTicket(String id) throws IOException {
        ensureOpen();
        Ticket ticket = tickets.get(id);
        if (ticket == null) throw new IllegalArgumentException("Choose a purchased ticket to refund.");
        if (ticket.getStatus() == Ticket.Status.REFUNDED) throw new IllegalStateException("This ticket has already been refunded.");
        Event event = ticket.getEvent();
        boolean eligible = event.isCancelled() || (event instanceof Refundable && ((Refundable) event).allowsRefund());
        if (!eligible) throw new IllegalStateException("This event type is not refundable unless the event is cancelled.");
        Ticket refunded = ticket.refundedCopy();
        LinkedHashMap<String, Ticket> next = new LinkedHashMap<>(tickets);
        next.put(id, refunded);
        fileHandler.save(cancellations(), next.values());
        event.releaseSeat(ticket.getSeatNumber());
        tickets.put(id, refunded);
        return refunded;
    }

    /** Domain operation for tests/integration; there is no administrator UI in this prototype. */
    public synchronized void cancelEvent(String eventId) throws IOException {
        ensureOpen();
        Event event = events.get(eventId);
        if (event == null) throw new IllegalArgumentException("Unknown event.");
        if (event.isCancelled()) return;
        Map<String, Boolean> next = cancellations();
        next.put(eventId, true);
        fileHandler.save(next, tickets.values());
        event.setCancelled(true);
    }

    private Map<String, Boolean> cancellations() {
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (Event event : events.values()) result.put(event.getEventID(), event.isCancelled());
        return result;
    }
    private void ensureOpen() throws IOException { if (closed) throw new IOException("Booking service is closed."); }

    private void restore(Properties p) throws IOException {
        if (p == null) return;
        Set<String> expected = new HashSet<>();
        if (!"1".equals(read(p, expected, "format.version"))) throw new IOException("Unsupported storage format. Existing data was not changed.");
        int eventCount = count(read(p, expected, "event.count"), 1000);
        if (eventCount != events.size()) throw new IOException("The saved event catalogue does not match this application.");
        Map<String, Boolean> restoredCancellations = new LinkedHashMap<>();
        for (int i = 0; i < eventCount; i++) {
            String key = "event." + i + ".";
            String id = read(p, expected, key + "id");
            String cancelled = read(p, expected, key + "cancelled");
            if (!events.containsKey(id) || restoredCancellations.containsKey(id) || !(cancelled.equals("true") || cancelled.equals("false"))) {
                throw new IOException("Invalid event record in storage.");
            }
            restoredCancellations.put(id, Boolean.parseBoolean(cancelled));
        }
        int ticketCount = count(read(p, expected, "ticket.count"), MAX_TICKETS);
        Set<String> occupied = new HashSet<>();
        LinkedHashMap<String, Ticket> restoredTickets = new LinkedHashMap<>();
        for (int i = 0; i < ticketCount; i++) {
            String key = "ticket." + i + ".";
            String id = read(p, expected, key + "id");
            Event event = events.get(read(p, expected, key + "eventId"));
            if (event == null) throw new IOException("Ticket references an unknown event.");
            String seat = read(p, expected, key + "seat");
            String priceText = read(p, expected, key + "price");
            if (!priceText.matches("(?:0|[1-9][0-9]{0,6})\\.[0-9]{2}")) throw new IOException("Invalid stored price.");
            BigDecimal price = Validation.money(new BigDecimal(priceText));
            User customer = new User(read(p, expected, key + "name"), read(p, expected, key + "email"));
            Instant at = Instant.parse(read(p, expected, key + "purchasedAt"));
            Ticket.Status status = Ticket.Status.valueOf(read(p, expected, key + "status"));
            Ticket ticket = new Ticket(id, price, event, seat, customer, at, status);
            if (!seat.equals(ticket.getSeatNumber()) || restoredTickets.putIfAbsent(id, ticket) != null) throw new IOException("Duplicate/invalid ticket record.");
            if (status == Ticket.Status.PURCHASED && !occupied.add(event.getEventID() + ":" + seat)) throw new IOException("A seat is occupied by multiple active tickets.");
        }
        if (!p.stringPropertyNames().equals(expected)) throw new IOException("Unexpected keys in storage; data was not changed.");
        // Apply only after every record has been validated.
        for (Event event : events.values()) event.setCancelled(restoredCancellations.get(event.getEventID()));
        tickets.putAll(restoredTickets);
        for (Ticket ticket : tickets.values()) {
            if (ticket.getStatus() == Ticket.Status.PURCHASED) ticket.getEvent().reserveSeat(ticket.getSeatNumber());
        }
    }
    private static String read(Properties p, Set<String> expected, String key) throws IOException {
        expected.add(key);
        String value = p.getProperty(key);
        if (value == null) throw new IOException("Missing storage field: " + key);
        return value;
    }
    private static int count(String text, int max) throws IOException {
        if (!text.matches("0|[1-9][0-9]{0,5}")) throw new IOException("Invalid storage record count.");
        int count = Integer.parseInt(text);
        if (count > max) throw new IOException("Storage record limit exceeded.");
        return count;
    }
    @Override public synchronized void close() throws IOException {
        if (!closed) { closed = true; fileHandler.close(); }
    }
}
