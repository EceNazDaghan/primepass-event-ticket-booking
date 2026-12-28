package primepass;

public final class Workshop extends Event implements Refundable {
    private final String instructorName;
    public Workshop(String id, String title, double price, Venue venue, String instructor) {
        super(id, title, price, venue);
        instructorName = Validation.text(instructor, "Instructor", 120);
    }
    @Override public double calculatePrice() { return priceWithMultiplier("1.10"); }
    @Override public boolean allowsRefund() { return true; }
    public String getInstructorName() { return instructorName; }
}
