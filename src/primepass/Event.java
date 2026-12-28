package primepass;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Objects;

public abstract class Event {
    private final String eventID;
    private final String title;
    private final BigDecimal basePrice;
    private final Venue venue;
    private final Set<String> reservedSeats = new LinkedHashSet<>();
    private boolean cancelled;

    public Event(String eventID, String title, double basePrice, Venue venue) {
        this.eventID = Validation.text(eventID, "Event ID", 50);
        this.title = Validation.text(title, "Event title", 160);
        this.basePrice = Validation.money(basePrice);
        this.venue = Objects.requireNonNull(venue, "Venue is required.");
    }
    public abstract double calculatePrice();
    protected final double priceWithMultiplier(String multiplier) {
        return Validation.money(basePrice.multiply(new BigDecimal(multiplier))).doubleValue();
    }
    public final boolean checkAvailability() { return !cancelled && reservedSeats.size() < venue.getCapacity(); }
    public final boolean isSeatBooked(String seat) { return reservedSeats.contains(venue.normalizeSeat(seat)); }
    public final String getEventID() { return eventID; }
    public final String getTitle() { return title; }
    public final double getBasePrice() { return basePrice.doubleValue(); }
    public final Venue getVenue() { return venue; }
    public final int getSoldTickets() { return reservedSeats.size(); }
    public final boolean isCancelled() { return cancelled; }
    // Only the booking service mutates occupancy, after durable storage succeeds.
    final void reserveSeat(String seat) { reservedSeats.add(seat); }
    final void releaseSeat(String seat) { reservedSeats.remove(seat); }
    final void setCancelled(boolean value) { cancelled = value; }
    final void resetOccupancy() { reservedSeats.clear(); }
    @Override public String toString() {
        return title + " - " + venue.getVenueName() + " - "
                + BigDecimal.valueOf(calculatePrice()).setScale(2, RoundingMode.HALF_UP).toPlainString() + " TL"
                + (cancelled ? " [CANCELLED]" : "");
    }
}
