package primepass;

public class EventSoldOutException extends Exception {
    private static final long serialVersionUID = 1L;
    public EventSoldOutException(String message) { super(message); }
}
