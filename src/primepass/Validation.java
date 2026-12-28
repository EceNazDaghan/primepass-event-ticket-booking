package primepass;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Shared domain validation, independent of the Swing UI. */
final class Validation {
    static final int MAX_CAPACITY = 1_000_000;
    private Validation() { }

    static String text(String value, String label, int maxLength) {
        if (value == null) throw new IllegalArgumentException(label + " is required.");
        String result = value.trim();
        if (result.isEmpty() || result.length() > maxLength
                || result.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(label + " must contain 1-" + maxLength + " characters without control characters.");
        }
        return result;
    }

    static BigDecimal money(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Price must be finite.");
        return money(BigDecimal.valueOf(value));
    }

    static BigDecimal money(BigDecimal value) {
        if (value == null || value.signum() < 0 || value.compareTo(new BigDecimal("1000000")) > 0) {
            throw new IllegalArgumentException("Price must be between 0 and 1,000,000.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    static String email(String value) {
        String result = text(value, "Email", 254);
        if (!result.matches("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+")
                || result.substring(0, result.indexOf('@')).length() > 64
                || result.startsWith(".") || result.contains("..") || result.contains(".@")
                || java.util.Arrays.stream(result.substring(result.indexOf('@') + 1).split("\\.")).anyMatch(label -> label.length() > 63)) {
            throw new IllegalArgumentException("Enter a valid email address, for example name@example.com.");
        }
        return result;
    }

    static String seat(String value, int capacity) {
        String result = text(value, "Seat", 10).toUpperCase(Locale.ROOT);
        if (!result.matches("[A-Z]{1,4}(?:[1-9]|1[0-9]|20)")) {
            throw new IllegalArgumentException("Seat format is a row and a number from 1 to 20, for example A12.");
        }
        int pos = 0;
        long row = 0;
        while (pos < result.length() && Character.isLetter(result.charAt(pos))) {
            row = row * 26 + result.charAt(pos++) - 'A' + 1;
        }
        long ordinal = (row - 1) * 20 + Integer.parseInt(result.substring(pos));
        if (ordinal > capacity) throw new IllegalArgumentException("Seat " + result + " is outside this venue's capacity of " + capacity + ".");
        return result;
    }
}
