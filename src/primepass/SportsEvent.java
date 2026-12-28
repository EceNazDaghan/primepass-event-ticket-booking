package primepass;

public final class SportsEvent extends Event {
    private final String teamNames;
    public SportsEvent(String id, String title, double price, Venue venue, String teams) {
        super(id, title, price, venue);
        teamNames = Validation.text(teams, "Teams", 120);
    }
    @Override public double calculatePrice() { return priceWithMultiplier("1.15"); }
    public String getTeamNames() { return teamNames; }
}
