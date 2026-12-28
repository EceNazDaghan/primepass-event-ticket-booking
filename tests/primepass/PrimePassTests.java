package primepass;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

/** Dependency-free regression suite, run against actual temporary disk snapshots. */
public final class PrimePassTests {
    @FunctionalInterface private interface Checked { void run() throws Exception; }
    private static int checks;
    private static int groups;
    private static Path temp;
    private static final User CUSTOMER = new User("Demo User", "demo@example.com");

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
    private static <T extends Throwable> void expect(Class<T> type, Checked action) throws Exception {
        checks++;
        try { action.run(); }
        catch (Throwable ex) {
            if (type.isInstance(ex)) return;
            throw new AssertionError("Expected " + type.getSimpleName() + " but got " + ex, ex);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }
    private static void group(String name, Checked action) throws Exception {
        action.run(); groups++; System.out.println("PASS " + groups + ": " + name);
    }
    private static Path file() throws IOException { return Files.createTempDirectory(temp, "case-").resolve("state.properties"); }
    private static List<Event> catalogue(int capacity) {
        Venue v = new Venue("Demo venue", "Izmir", capacity);
        return List.of(new Concert("C", "Concert", 500, v, "Band"),
                new Workshop("W", "Workshop", 300, v, "Tutor"),
                new Conference("F", "Conference", 650, v, "Speaker"),
                new SportsEvent("S", "Sports", 450, v, "Teams"));
    }
    private static BookingSystemGUI open(Path p, int capacity) throws IOException { return new BookingSystemGUI(new FileHandler(p), catalogue(capacity)); }
    private static Ticket buy(BookingSystemGUI service, int eventIndex, String seat) throws Exception {
        return service.selectEvent(CUSTOMER, service.getEvents().get(eventIndex), seat, "");
    }
    private static Properties read(Path p) throws IOException {
        Properties result = new Properties();
        try (Reader reader = Files.newBufferedReader(p, StandardCharsets.UTF_8)) { result.load(reader); }
        return result;
    }
    private static void write(Path p, Properties properties) throws IOException {
        try (Writer writer = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) { properties.store(writer, "Test fixture"); }
    }
    private static final class FailingStore extends FileHandler {
        boolean fail;
        FailingStore(Path p) throws IOException { super(p); }
        @Override protected void replaceSnapshot(Path source, Path destination) throws IOException {
            if (fail) throw new IOException("Injected save failure");
            super.replaceSnapshot(source, destination);
        }
    }

    public static void main(String[] args) throws Exception {
        temp = Files.createTempDirectory("primepass-regression-").toAbsolutePath().normalize();
        try {
            group("Four event prices and concert discount", () -> {
                List<Event> events = catalogue(100);
                double[] prices = {600, 330, 682.5, 517.5};
                for (int i = 0; i < events.size(); i++) check(events.get(i).calculatePrice() == prices[i], "Price mismatch");
                Concert concert = (Concert) events.get(0);
                check(concert.calculatePrice(" prime10 ") == 540, "Discount mismatch");
                check(concert.calculatePrice("") == 600, "Empty discount mismatch");
                expect(IllegalArgumentException.class, () -> concert.calculatePrice("BAD"));
                Concert decimal = new Concert("D", "Decimal", 0.10, new Venue("V", "L", 1), "P");
                check(decimal.calculatePrice() == 0.12, "Decimal arithmetic mismatch");
            });
            group("User names and email syntax validation", () -> {
                check(new User(" Ece Naz ", "name+tag@example.com").getName().equals("Ece Naz"), "Name not trimmed");
                for (String name : new String[]{"", " ", "x\ny", "a".repeat(101)})
                    expect(IllegalArgumentException.class, () -> new User(name, "a@example.com"));
                for (String email : new String[]{"", "bad", "x@", "@example.com", "x@localhost", ".x@example.com", "x..y@example.com", "x.@example.com", "x@-example.com", "x@"+"a".repeat(64)+".com"})
                    expect(IllegalArgumentException.class, () -> new User("Demo", email));
                expect(IllegalArgumentException.class, () -> new User(null, "a@example.com"));
            });
            group("Venue, price and event field validation", () -> {
                expect(IllegalArgumentException.class, () -> new Venue("V", "L", 0));
                expect(IllegalArgumentException.class, () -> new Venue("V", "L", -1));
                expect(IllegalArgumentException.class, () -> new Venue("V", "L", 1_000_001));
                for (double amount : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY})
                    expect(IllegalArgumentException.class, () -> new Concert("C", "Concert", amount, new Venue("V", "L", 1), "P"));
                expect(IllegalArgumentException.class, () -> new Concert("", "Concert", 1, new Venue("V", "L", 1), "P"));
                expect(IllegalArgumentException.class, () -> new Concert("C", "", 1, new Venue("V", "L", 1), "P"));
                expect(IllegalArgumentException.class, () -> new Workshop("W", "W", 1, new Venue("V", "L", 1), ""));
            });
            group("Seat normalization, boundaries and row wrapping", () -> {
                Venue v = new Venue("V", "L", 21);
                check(v.normalizeSeat(" a12 ").equals("A12"), "Normalization");
                check(v.normalizeSeat("B1").equals("B1"), "Partial final row");
                for (String seat : new String[]{"B2", "A21", "A0", "A01", "1A", "", "A-1", "ZZZZ20"})
                    expect(IllegalArgumentException.class, () -> v.normalizeSeat(seat));
                check(new Venue("V", "L", 521).normalizeSeat("AA1").equals("AA1"), "Alphabetic row wrap");
            });
            group("Purchase persists customer, UUID, exact price and seat", () -> {
                Path p = file();
                try (BookingSystemGUI service = open(p, 20)) {
                    Ticket t = service.selectEvent(CUSTOMER, service.getEvents().get(0), " a12 ", "PRIME10");
                    check(t.getPriceAmount().equals(new BigDecimal("540.00")), "Stored money scale");
                    check(t.getTicketID().matches("TCK-.*"), "ID prefix");
                    check(UUID.fromString(t.getTicketID().substring(4)).version() == 4, "UUID version");
                    check(t.getSeatNumber().equals("A12") && t.getStatus() == Ticket.Status.PURCHASED, "Purchase record");
                    check(service.getEvents().get(0).getSoldTickets() == 1, "Occupancy count");
                    check(Files.isRegularFile(p) && read(p).getProperty("ticket.count").equals("1"), "Persistence missing");
                }
            });
            group("Duplicate normalized seats rejected within an event", () -> {
                try (BookingSystemGUI service = open(file(), 20)) {
                    buy(service, 0, "A1");
                    expect(IllegalArgumentException.class, () -> buy(service, 0, " a1 "));
                    check(service.getTickets().size() == 1, "Duplicate changed records");
                    buy(service, 1, "A1");
                    check(service.getTickets().size() == 2, "Different events may share seat labels");
                }
            });
            group("Capacity and cancellation have distinct exceptions", () -> {
                try (BookingSystemGUI service = open(file(), 1)) {
                    buy(service, 0, "A1");
                    expect(EventSoldOutException.class, () -> buy(service, 0, "A1"));
                    service.cancelEvent("C");
                    expect(EventCancelledException.class, () -> buy(service, 0, "A1"));
                }
            });
            group("Unknown discounts and foreign events do not create sales", () -> {
                try (BookingSystemGUI service = open(file(), 20)) {
                    expect(IllegalArgumentException.class, () -> service.selectEvent(CUSTOMER, service.getEvents().get(0), "A1", "TYPO"));
                    expect(IllegalArgumentException.class, () -> service.selectEvent(CUSTOMER, service.getEvents().get(1), "A1", "PRIME10"));
                    expect(IllegalArgumentException.class, () -> service.selectEvent(CUSTOMER, catalogue(20).get(0), "A1", ""));
                    check(service.getTickets().isEmpty(), "Invalid input sold tickets");
                }
            });
            group("Refund uses ticket event and releases that seat only", () -> {
                try (BookingSystemGUI service = open(file(), 20)) {
                    Ticket c = buy(service, 0, "A1");
                    buy(service, 1, "A1");
                    Ticket refunded = service.refundTicket(c.getTicketID());
                    check(refunded.getEvent().getEventID().equals("C"), "Wrong event refunded");
                    check(service.getEvents().get(0).getSoldTickets() == 0, "Concert seat not released");
                    check(service.getEvents().get(1).getSoldTickets() == 1, "Other event changed");
                    Ticket replacement = buy(service, 0, "A1");
                    check(!replacement.getTicketID().equals(c.getTicketID()), "Reused ID");
                }
            });
            group("Repeated and unknown-ticket refunds are rejected", () -> {
                Path p = file();
                try (BookingSystemGUI service = open(p, 1)) {
                    Ticket ticket = buy(service, 0, "A1");service.refundTicket(ticket.getTicketID());
                    byte[] before = Files.readAllBytes(p);
                    expect(IllegalStateException.class, () -> service.refundTicket(ticket.getTicketID()));
                    expect(IllegalArgumentException.class, () -> service.refundTicket("missing"));
                    check(Arrays.equals(before, Files.readAllBytes(p)), "Rejected refund changed storage");
                }
            });
            group("Nonrefundable events and cancellation exception to policy", () -> {
                try (BookingSystemGUI service = open(file(), 2)) {
                    Ticket ticket = buy(service, 2, "A1");
                    expect(IllegalStateException.class, () -> service.refundTicket(ticket.getTicketID()));
                    service.cancelEvent("F");
                    check(service.refundTicket(ticket.getTicketID()).getStatus() == Ticket.Status.REFUNDED, "Cancelled event refund");
                    check(service.getEvents().get(2).getSoldTickets() == 0, "Cancelled event capacity");
                }
            });
            group("Purchase write failure leaves disk and memory unchanged", () -> {
                Path p = file();FailingStore store = new FailingStore(p);
                try (BookingSystemGUI service = new BookingSystemGUI(store, catalogue(20))) {
                    buy(service, 0, "A1");byte[] before = Files.readAllBytes(p);store.fail = true;
                    expect(IOException.class, () -> buy(service, 0, "A2"));
                    check(service.getTickets().size() == 1 && !service.getEvents().get(0).isSeatBooked("A2"), "Failed sale changed memory");
                    check(Arrays.equals(before, Files.readAllBytes(p)), "Failed sale changed disk");
                    try (var paths = Files.list(p.getParent())) { check(paths.noneMatch(x -> x.toString().endsWith(".tmp")), "Temporary file leaked"); }
                }
            });
            group("Refund write failure preserves active ticket and seat", () -> {
                Path p = file();FailingStore store = new FailingStore(p);
                try (BookingSystemGUI service = new BookingSystemGUI(store, catalogue(20))) {
                    Ticket t = buy(service, 0, "A1");byte[] before = Files.readAllBytes(p);store.fail = true;
                    expect(IOException.class, () -> service.refundTicket(t.getTicketID()));
                    check(service.getTicket(t.getTicketID()).getStatus() == Ticket.Status.PURCHASED, "Status changed");
                    check(service.getEvents().get(0).isSeatBooked("A1"), "Seat released on failed save");
                    check(Arrays.equals(before, Files.readAllBytes(p)), "Refund failure changed disk");
                }
            });
            group("Cancellation write failure preserves event state", () -> {
                Path p = file();FailingStore store = new FailingStore(p);
                try (BookingSystemGUI service = new BookingSystemGUI(store, catalogue(20))) {
                    buy(service, 0, "A1");byte[] before = Files.readAllBytes(p);store.fail = true;
                    expect(IOException.class, () -> service.cancelEvent("C"));
                    check(!service.getEvents().get(0).isCancelled(), "Cancellation committed in memory");
                    check(Arrays.equals(before, Files.readAllBytes(p)), "Cancellation failure changed disk");
                }
            });
            group("Restart restores tickets, occupancy, refunds and cancellation", () -> {
                Path p = file();String refunded, active;
                try (BookingSystemGUI service = open(p, 20)) {
                    refunded = buy(service, 0, "A1").getTicketID();service.refundTicket(refunded);
                    active = buy(service, 1, "A2").getTicketID();service.cancelEvent("W");
                }
                try (BookingSystemGUI service = open(p, 20)) {
                    check(service.getTickets().size() == 2, "Lost history");
                    check(service.getTicket(refunded).getStatus() == Ticket.Status.REFUNDED, "Refund lost");
                    check(!service.getEvents().get(0).isSeatBooked("A1"), "Refunded seat occupied");
                    check(service.getEvents().get(1).isSeatBooked("A2") && service.getEvents().get(1).isCancelled(), "Active/cancelled state lost");
                    expect(IllegalStateException.class, () -> service.refundTicket(refunded));
                    check(service.getLastTicket().getTicketID().equals(active), "Last ticket restore");
                }
            });
            group("Unicode customer data round-trips", () -> {
                Path p = file();String id;
                try (BookingSystemGUI service = open(p, 2)) {
                    id = service.selectEvent(new User("Çağrı Öztürk", "cagri@example.com"), service.getEvents().get(0), "A1", "").getTicketID();
                }
                try (BookingSystemGUI service = open(p, 2)) { check(service.getTicket(id).getCustomer().getName().equals("Çağrı Öztürk"), "Unicode corruption"); }
            });
            group("Second instance cannot open the same file; close releases lock", () -> {
                Path p = file();
                try (BookingSystemGUI first = open(p, 2)) {
                    expect(IOException.class, () -> new FileHandler(p));
                    String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
                    Process child = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), "primepass.StorageLockProbe", p.toString())
                            .redirectErrorStream(true).start();
                    check(child.waitFor() == 2, "Cross-process lock not enforced");
                    check(first.getTickets().isEmpty(), "Lock probe changed data");
                }
                try (BookingSystemGUI reopened = open(p, 2)) { check(reopened.getTickets().isEmpty(), "Lock not released"); }
            });
            group("Corrupt, empty, unknown and duplicate-key stores fail closed", () -> {
                for (String contents : new String[]{"", "nonsense", "format.version=999\n", "format.version=1\nformat.version=1\n"}) {
                    Path p = file();Files.writeString(p, contents);byte[] before = Files.readAllBytes(p);
                    expect(IOException.class, () -> open(p, 20));
                    check(Arrays.equals(before, Files.readAllBytes(p)), "Corrupt file overwritten");
                    try (FileHandler unlocked = new FileHandler(p)) { check(unlocked.getPath().equals(p), "Failed load leaked lock"); }
                }
            });
            group("Malformed saved fields and catalogue mismatches rejected", () -> {
                Path original = file();
                try (BookingSystemGUI service = open(original, 20)) { buy(service, 0, "A1"); }
                String[][] invalid = {{"ticket.0.price","NaN"},{"ticket.0.price","-1.00"},{"ticket.0.price","1.234"},
                    {"ticket.0.status","BROKEN"},{"ticket.0.id","TCK-not-a-uuid"},{"ticket.0.seat","A999"},
                    {"ticket.0.seat","a1"},{"ticket.0.eventId","missing"},{"ticket.0.email","invalid"},
                    {"ticket.0.purchasedAt","not-a-time"},{"ticket.count","-1"},{"event.count","0"},
                    {"event.0.cancelled","yes"},{"unexpected","value"}};
                for (String[] change : invalid) {
                    Properties properties = read(original);properties.setProperty(change[0], change[1]);Path p = file();write(p, properties);
                    byte[] before = Files.readAllBytes(p);expect(IOException.class, () -> open(p, 20));
                    check(Arrays.equals(before, Files.readAllBytes(p)), "Invalid store changed");
                }
                Properties missing = read(original);missing.remove("ticket.0.name");Path p = file();write(p, missing);
                expect(IOException.class, () -> open(p, 20));
            });
            group("Duplicate active seats and ticket identities rejected on reload", () -> {
                Path p = file();
                try (BookingSystemGUI service = open(p, 20)) { buy(service, 0, "A1");buy(service, 0, "A2"); }
                Properties properties = read(p);properties.setProperty("ticket.1.seat", "A1");Path q = file();write(q, properties);
                final Path duplicateSeats = q;expect(IOException.class, () -> open(duplicateSeats, 20));
                properties = read(p);properties.setProperty("ticket.1.id", properties.getProperty("ticket.0.id"));q = file();write(q, properties);
                final Path duplicateIds = q;expect(IOException.class, () -> open(duplicateIds, 20));
            });
            group("Storage directory error does not return a successful purchase", () -> {
                Path p = file();Files.createDirectory(p);
                expect(IOException.class, () -> open(p, 20));
                try (FileHandler store = new FileHandler(p)) { check(Files.isDirectory(store.getPath()), "Directory unexpectedly replaced"); }
            });
            group("Closed service rejects writes", () -> {
                BookingSystemGUI service = open(file(), 20);service.close();
                expect(IOException.class, () -> buy(service, 0, "A1"));
                expect(IOException.class, () -> service.cancelEvent("C"));
                expect(IOException.class, () -> service.refundTicket("missing"));
                service.close();
            });
            group("Concurrent same-seat purchases result in exactly one sale", () -> {
                try (BookingSystemGUI service = open(file(), 20)) {
                    var pool = Executors.newFixedThreadPool(8);
                    try {
                        List<Callable<Boolean>> jobs = new ArrayList<>();
                        for (int i = 0; i < 30; i++) jobs.add(() -> {try {buy(service, 0, "A1");return true;}catch(IllegalArgumentException ex){return false;}});
                        int success = 0;
                        for (var future : pool.invokeAll(jobs)) if (future.get()) success++;
                        check(success == 1 && service.getTickets().size() == 1, "Concurrent overselling");
                    } finally {pool.shutdownNow();}
                }
            });
            group("UUID uniqueness and capacity under a larger booking batch", () -> {
                Path p = file();Set<String> ids = new HashSet<>();
                try (BookingSystemGUI service = open(p, 100)) {
                    for (int i = 0; i < 100; i++) {
                        String seat = Character.toString((char)('A' + i / 20)) + (i % 20 + 1);
                        Ticket t = buy(service, 0, seat);check(ids.add(t.getTicketID()), "Duplicate ID");
                    }
                    check(service.getEvents().get(0).getSoldTickets() == 100, "Batch count mismatch");
                }
                try (BookingSystemGUI service = open(p, 100)) {check(service.getTickets().size() == 100, "Batch restart mismatch");}
            });
            System.out.println("ALL " + groups + " REGRESSION GROUPS PASSED; " + checks + " assertions.");
        } finally {
            // Every deleted path is confined to the newly created test directory.
            try (var paths = Files.walk(temp)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) {
                    if (!p.toAbsolutePath().normalize().startsWith(temp)) throw new IOException("Unsafe cleanup path");
                    Files.deleteIfExists(p);
                }
            }
        }
    }
}
