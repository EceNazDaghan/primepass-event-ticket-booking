package primepass;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public final class Ticket {
    public enum Status { PURCHASED, REFUNDED }
    private final String ticketID;
    private final BigDecimal price;
    private final Event event;
    private final String seatNumber;
    private final User customer;
    private final Instant purchasedAt;
    private final Status status;

    Ticket(String id, BigDecimal price, Event event, String seat, User customer, Instant time, Status status) {
        if (id == null || !id.matches("TCK-[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")) {
            throw new IllegalArgumentException("Invalid ticket ID.");
        }
        ticketID = id;
        this.price = Validation.money(price);
        this.event = Objects.requireNonNull(event, "Event is required.");
        seatNumber = event.getVenue().normalizeSeat(seat);
        this.customer = Objects.requireNonNull(customer, "Customer is required.");
        purchasedAt = Objects.requireNonNull(time, "Purchase time is required.");
        this.status = Objects.requireNonNull(status, "Ticket status is required.");
    }
    Ticket refundedCopy() { return new Ticket(ticketID, price, event, seatNumber, customer, purchasedAt, Status.REFUNDED); }
    public String getTicketID() { return ticketID; }
    public double getPrice() { return price.doubleValue(); }
    public BigDecimal getPriceAmount() { return price; }
    public Event getEvent() { return event; }
    public String getSeatNumber() { return seatNumber; }
    public User getCustomer() { return customer; }
    public Instant getPurchasedAt() { return purchasedAt; }
    public Status getStatus() { return status; }
    public String getDisplayLabel() { return event.getTitle() + " / " + seatNumber + " / " + ticketID.substring(0, 12) + " / " + status; }
    @Override public String toString() {
        return "Ticket ID: " + ticketID + "\nCustomer: " + customer.getName()
                + "\nEvent: " + event.getTitle() + "\nSeat: " + seatNumber
                + "\nPrice: " + price.toPlainString() + " TL\nStatus: " + status;
    }
}
