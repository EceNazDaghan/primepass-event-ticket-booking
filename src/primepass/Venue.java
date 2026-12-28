package primepass;

public final class Venue {
    private final String venueName;
    private final String location;
    private final int capacity;

    public Venue(String venueName, String location, int capacity) {
        this.venueName = Validation.text(venueName, "Venue name", 120);
        this.location = Validation.text(location, "Location", 120);
        if (capacity <= 0 || capacity > Validation.MAX_CAPACITY) {
            throw new IllegalArgumentException("Capacity must be between 1 and " + Validation.MAX_CAPACITY + ".");
        }
        this.capacity = capacity;
    }
    public String getVenueName() { return venueName; }
    public String getLocation() { return location; }
    public int getCapacity() { return capacity; }
    public String normalizeSeat(String seat) { return Validation.seat(seat, capacity); }
    @Override public String toString() { return venueName + " - " + location + " (capacity: " + capacity + ")"; }
}
