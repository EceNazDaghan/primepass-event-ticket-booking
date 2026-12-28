package primepass;

public class EventCancelledException extends Exception {
    private static final long serialVersionUID = 1L;
    public EventCancelledException(String message) { super(message); }
}
