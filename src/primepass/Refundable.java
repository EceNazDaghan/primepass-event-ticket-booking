package primepass;

/** Refund eligibility; ticket state transitions are handled by BookingSystemGUI. */
public interface Refundable {
    boolean allowsRefund();
}
