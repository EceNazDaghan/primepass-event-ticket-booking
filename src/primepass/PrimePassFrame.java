package primepass;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;


public final class PrimePassFrame extends JFrame {
    private static final long serialVersionUID = 1L;
    private JComboBox<Event> eventComboBox;
    private JTextField nameField;
    private JTextField emailField;
    private JTextField seatField;
    private JTextField discountField;
    private JTextArea outputArea;
    private final transient BookingSystemGUI bookingSystem;
    private JComboBox<Ticket> ticketComboBox;

    public PrimePassFrame() throws IOException {
        this(new BookingSystemGUI(new FileHandler()));
    }

    public PrimePassFrame(BookingSystemGUI service) {
        bookingSystem = java.util.Objects.requireNonNull(service, "Booking service is required.");

        setTitle("Prime Pass Ticket Booking");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                try { bookingSystem.close(); }
                catch (IOException error) { System.err.println("Could not close storage: " + error.getMessage()); }
            }
        });
        setMinimumSize(new Dimension(760, 520));
        setLocationRelativeTo(null);

        add(createHeaderPanel(), BorderLayout.NORTH);
        add(createFormPanel(), BorderLayout.CENTER);
        add(createOutputPanel(), BorderLayout.SOUTH);

        refreshTickets(bookingSystem.getLastTicket());
        updateDiscountField();
        outputArea.setText("Local booking demo - no real payments.\nLoaded "
                + bookingSystem.getTickets().size() + " saved ticket(s).\n"
                + "Seats: 20 per row (A1-A20, B1-B20, ...), within venue capacity.");
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel createHeaderPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(33, 150, 201));
        panel.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));

        JLabel titleLabel = new JLabel("Prime Pass");
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 28));

        JLabel subtitleLabel = new JLabel("Event Ticket Purchase System");
        subtitleLabel.setForeground(new Color(230, 247, 255));
        subtitleLabel.setFont(new Font("Arial", Font.PLAIN, 14));

        JPanel textPanel = new JPanel(new BorderLayout());
        textPanel.setOpaque(false);
        textPanel.add(titleLabel, BorderLayout.NORTH);
        textPanel.add(subtitleLabel, BorderLayout.SOUTH);

        panel.add(textPanel, BorderLayout.WEST);
        return panel;
    }

    private JPanel createFormPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(24, 28, 18, 28));

        eventComboBox = new JComboBox<Event>();
        for (Event event : bookingSystem.getEvents()) {
            eventComboBox.addItem(event);
        }

        nameField = new JTextField("Sudey", 20);
        emailField = new JTextField("sudey@example.com", 20);
        seatField = new JTextField("A12", 20);
        discountField = new JTextField("PRIME10", 20);

        addField(panel, 0, "Customer Name:", nameField);
        addField(panel, 1, "Email:", emailField);
        addField(panel, 2, "Event:", eventComboBox);
        addField(panel, 3, "Seat Number:", seatField);
        addField(panel, 4, "Discount Code:", discountField);
        ticketComboBox = new JComboBox<>();
        ticketComboBox.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                setText(value instanceof Ticket ? ((Ticket) value).getDisplayLabel() : "No saved tickets");
                return this;
            }
        });
        addField(panel, 5, "Ticket for Refund:", ticketComboBox);
        eventComboBox.addActionListener(e -> updateDiscountField());
        eventComboBox.setName("eventSelector");
        nameField.setName("customerName");
        emailField.setName("customerEmail");
        seatField.setName("seat");
        discountField.setName("discount");
        ticketComboBox.setName("refundTicketSelector");

        JButton purchaseButton = new JButton("Purchase Ticket");
        JButton refundButton = new JButton("Request Refund");
        JButton clearButton = new JButton("Clear");

        purchaseButton.setName("purchaseButton");
        refundButton.setName("refundButton");
        clearButton.setName("clearButton");
        purchaseButton.addActionListener(e -> purchaseTicket());
        refundButton.addActionListener(e -> requestRefund());
        clearButton.addActionListener(e -> outputArea.setText(""));

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttonPanel.add(clearButton);
        buttonPanel.add(refundButton);
        buttonPanel.add(purchaseButton);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 6;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(18, 0, 0, 0);
        panel.add(buttonPanel, gbc);

        return panel;
    }

    private JPanel createOutputPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(0, 28, 24, 28));

        outputArea = new JTextArea(8, 50);
        outputArea.setEditable(false);
        outputArea.setName("output");
        outputArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        outputArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JScrollPane scrollPane = new JScrollPane(outputArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Output"));

        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private void addField(JPanel panel, int row, String labelText, java.awt.Component field) {
        GridBagConstraints labelGbc = new GridBagConstraints();
        labelGbc.gridx = 0;
        labelGbc.gridy = row;
        labelGbc.anchor = GridBagConstraints.WEST;
        labelGbc.insets = new Insets(8, 0, 8, 14);

        JLabel label = new JLabel(labelText);
        label.setFont(new Font("Arial", Font.BOLD, 13));
        panel.add(label, labelGbc);

        GridBagConstraints fieldGbc = new GridBagConstraints();
        fieldGbc.gridx = 1;
        fieldGbc.gridy = row;
        fieldGbc.weightx = 1;
        fieldGbc.fill = GridBagConstraints.HORIZONTAL;
        fieldGbc.insets = new Insets(8, 0, 8, 0);
        panel.add(field, fieldGbc);
    }

    private void updateDiscountField() {
        boolean concert = eventComboBox.getSelectedItem() instanceof Concert;
        discountField.setEnabled(concert);
        if (!concert) discountField.setText("");
    }

    private void refreshTickets(Ticket selected) {
        ticketComboBox.removeAllItems();
        Ticket selection = null;
        for (Ticket ticket : bookingSystem.getTickets()) {
            ticketComboBox.addItem(ticket);
            if (selected != null && ticket.getTicketID().equals(selected.getTicketID())) selection = ticket;
        }
        if (selection != null) ticketComboBox.setSelectedItem(selection);
        eventComboBox.repaint();
    }

    private void purchaseTicket() {
        try {
            User customer = new User(nameField.getText(), emailField.getText());
            Ticket ticket = bookingSystem.selectEvent(customer, (Event) eventComboBox.getSelectedItem(),
                    seatField.getText(), discountField.getText());
            refreshTickets(ticket);
            outputArea.setText("Purchase saved successfully (demo; no real payment).\n\n" + ticket);
        } catch (IOException error) {
            outputArea.setText("Purchase could not be saved. No new sale was recorded.\n" + error.getMessage());
        } catch (EventSoldOutException | EventCancelledException | IllegalArgumentException | IllegalStateException error) {
            outputArea.setText("Purchase failed: " + error.getMessage());
        }
    }

    private void requestRefund() {
        Ticket selected = (Ticket) ticketComboBox.getSelectedItem();
        if (selected == null) {
            outputArea.setText("No ticket has been purchased yet.");
            return;
        }
        try {
            Ticket refunded = bookingSystem.refundTicket(selected.getTicketID());
            refreshTickets(refunded);
            outputArea.setText("Refund saved successfully (demo; no money transfer).\n\n" + refunded);
        } catch (IOException error) {
            outputArea.setText("Refund could not be saved. The ticket remains unchanged.\n" + error.getMessage());
        } catch (IllegalArgumentException | IllegalStateException error) {
            outputArea.setText("Refund failed: " + error.getMessage());
        }
    }
}
