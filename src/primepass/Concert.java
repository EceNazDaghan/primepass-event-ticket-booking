package primepass;

import java.math.BigDecimal;

public final class Concert extends Event implements Refundable {
    private final String performer;
    public Concert(String eventID, String title, double basePrice, Venue venue, String performer) {
        super(eventID, title, basePrice, venue);
        this.performer = Validation.text(performer, "Performer", 120);
    }
    @Override public double calculatePrice() { return priceWithMultiplier("1.20"); }
    public double calculatePrice(String discountCode) {
        String code = discountCode == null ? "" : discountCode.trim();
        if (code.isEmpty()) return calculatePrice();
        if (!"PRIME10".equalsIgnoreCase(code)) throw new IllegalArgumentException("Unknown discount code. Use PRIME10 for concerts.");
        return Validation.money(BigDecimal.valueOf(calculatePrice()).multiply(new BigDecimal("0.90"))).doubleValue();
    }
    @Override public boolean allowsRefund() { return true; }
    public String getPerformer() { return performer; }
}
