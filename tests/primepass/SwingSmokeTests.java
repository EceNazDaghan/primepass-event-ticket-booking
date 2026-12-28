package primepass;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** Real Swing component wiring tests. Requires a desktop; no external automation library. */
public final class SwingSmokeTests {
    private static int checks;
    private static void check(boolean result, String message) {checks++;if(!result)throw new AssertionError(message);}
    private static Component find(Container parent, String name) {
        for (Component c : parent.getComponents()) {
            if (name.equals(c.getName())) return c;
            if (c instanceof Container) {Component found = find((Container)c, name);if(found!=null)return found;}
        }
        return null;
    }
    private static JButton button(PrimePassFrame frame, String name) {return (JButton)find(frame, name);}
    private static JTextField field(PrimePassFrame frame, String name) {return (JTextField)find(frame, name);}
    private static String output(PrimePassFrame frame) {return ((JTextArea)find(frame,"output")).getText();}
    private static final class FailingStore extends FileHandler {
        boolean fail;
        FailingStore(Path p) throws IOException {super(p);}
        @Override protected void replaceSnapshot(Path source, Path target) throws IOException {
            if(fail)throw new IOException("Injected GUI save failure");super.replaceSnapshot(source,target);
        }
    }
    public static void main(String[] args) throws Exception {
        Path temp = Files.createTempDirectory("primepass-swing-").toAbsolutePath().normalize();
        Path file = temp.resolve("state.properties");
        FailingStore store = new FailingStore(file);
        BookingSystemGUI service = new BookingSystemGUI(store);
        AtomicReference<PrimePassFrame> ref = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                PrimePassFrame frame = new PrimePassFrame(service);ref.set(frame);
                check(output(frame).contains("Loaded 0"),"Initial state");
                check(frame.getWidth()>=760 && frame.getHeight()>=520,"Window dimensions");
                check(find(frame,"refundTicketSelector")!=null,"Refund selector missing");
                button(frame,"refundButton").doClick();check(output(frame).contains("No ticket"),"Empty refund");
                button(frame,"purchaseButton").doClick();
                check(output(frame).contains("540.00") && service.getTickets().size()==1,"Purchase wiring");
                button(frame,"purchaseButton").doClick();check(output(frame).contains("already booked"),"Duplicate seat wiring");
                ((JComboBox<?>)find(frame,"eventSelector")).setSelectedIndex(1);
                check(!field(frame,"discount").isEnabled() && field(frame,"discount").getText().isEmpty(),"Nonconcert discount");
                button(frame,"refundButton").doClick();
                check(service.getEvents().get(0).getSoldTickets()==0 && service.getEvents().get(1).getSoldTickets()==0,"Refund used selected event instead of ticket");
                check(output(frame).contains("REFUNDED"),"Refund status not displayed");
                button(frame,"refundButton").doClick();check(output(frame).contains("already been refunded"),"Double refund wiring");
                ((JComboBox<?>)find(frame,"eventSelector")).setSelectedIndex(0);
                field(frame,"customerEmail").setText("invalid");button(frame,"purchaseButton").doClick();
                check(output(frame).contains("valid email"),"Email validation wiring");
                field(frame,"customerEmail").setText("demo@example.com");field(frame,"seat").setText("A99");
                button(frame,"purchaseButton").doClick();check(output(frame).contains("Seat"),"Seat validation wiring");
                field(frame,"seat").setText("A12");button(frame,"purchaseButton").doClick();
                check(output(frame).contains("600.00") && service.getTickets().size()==2,"Rebook refunded seat");
                store.fail=true;field(frame,"seat").setText("A13");button(frame,"purchaseButton").doClick();
                check(output(frame).contains("No new sale") && service.getTickets().size()==2,"GUI save failure reports success");
                button(frame,"refundButton").doClick();
                check(output(frame).contains("ticket remains unchanged") && service.getEvents().get(0).isSeatBooked("A12"),"GUI refund failure changed state");
                button(frame,"clearButton").doClick();check(output(frame).isEmpty(),"Clear output");
            });
            SwingUtilities.invokeAndWait(() -> ref.get().dispose());
            SwingUtilities.invokeAndWait(() -> { }); // Dispatch windowClosed and release file lock.
            try (BookingSystemGUI reopened = new BookingSystemGUI(new FileHandler(file))) {
                SwingUtilities.invokeAndWait(() -> {
                    PrimePassFrame frame = new PrimePassFrame(reopened);ref.set(frame);
                    check(output(frame).contains("Loaded 2"),"UI restart did not restore history");
                    JComboBox<?> tickets = (JComboBox<?>)find(frame,"refundTicketSelector");
                    check(tickets.getItemCount()==2,"Restored ticket selection");
                    Ticket selected = (Ticket)tickets.getSelectedItem();
                    check(selected.getStatus()==Ticket.Status.PURCHASED,"Last-ticket selection");
                    button(frame,"refundButton").doClick();
                    check(output(frame).contains("REFUNDED") && reopened.getEvents().get(0).getSoldTickets()==0,"Refund restored ticket");
                });
                SwingUtilities.invokeAndWait(() -> ref.get().dispose());
                SwingUtilities.invokeAndWait(() -> { });
            }
            System.out.println("ALL SWING SMOKE TESTS PASSED; " + checks + " assertions.");
        } finally {
            if(ref.get()!=null)SwingUtilities.invokeAndWait(() -> ref.get().dispose());
            service.close();
            try(var paths=Files.walk(temp)) {
                for(Path p:paths.sorted(Comparator.reverseOrder()).toList()) {
                    if(!p.toAbsolutePath().normalize().startsWith(temp))throw new IOException("Unsafe cleanup");
                    Files.deleteIfExists(p);
                }
            }
        }
    }
}
