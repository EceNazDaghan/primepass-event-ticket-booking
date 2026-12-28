package primepass;

public final class User {
    private final String name;
    private final String email;
    public User(String name, String email) {
        this.name = Validation.text(name, "Customer name", 100);
        this.email = Validation.email(email);
    }
    public String getName() { return name; }
    public String getEmail() { return email; }
    @Override public String toString() { return name + " <" + email + ">"; }
}
