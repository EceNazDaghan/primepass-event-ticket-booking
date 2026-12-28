package primepass;

public final class Conference extends Event {
    private final String keynoteSpeaker;
    public Conference(String id, String title, double price, Venue venue, String speaker) {
        super(id, title, price, venue);
        keynoteSpeaker = Validation.text(speaker, "Speaker", 120);
    }
    @Override public double calculatePrice() { return priceWithMultiplier("1.05"); }
    public String getKeynoteSpeaker() { return keynoteSpeaker; }
}
