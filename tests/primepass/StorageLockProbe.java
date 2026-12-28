package primepass;
import java.io.IOException;
import java.nio.file.Path;
public final class StorageLockProbe {
    private StorageLockProbe() { }
    public static void main(String[] args) throws Exception {
        try (FileHandler handler = new FileHandler(Path.of(args[0]))) { System.out.println(handler.getPath()); }
        catch (IOException expected) { System.exit(2); }
    }
}
