package primepass;

import java.util.List;

/** The same four demonstration events supplied in the original submission. */
public final class EventCatalog {
    private EventCatalog() { }
    public static List<Event> sampleEvents() {
        return List.of(
            new Concert("E001", "Prime Pass Music Night", 500.0, new Venue("Prime Hall", "Istanbul", 100), "The Prime Band"),
            new Workshop("E002", "Java Workshop", 300.0, new Venue("Workshop Room", "Istanbul", 30), "Dr. Ada"),
            new SportsEvent("E003", "Final Match", 450.0, new Venue("City Stadium", "Istanbul", 500), "Blue Team vs Red Team"),
            new Conference("E004", "Tech Conference", 650.0, new Venue("Conference Center", "Istanbul", 200), "Alex Morgan")
        );
    }
}
