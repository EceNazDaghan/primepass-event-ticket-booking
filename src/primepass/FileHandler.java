package primepass;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Collection;
import java.util.Map;
import java.util.Properties;

/** Single-writer, atomic UTF-8 snapshots. No Java object deserialization. */
public class FileHandler implements AutoCloseable {
    private final Path file;
    private final FileChannel lockChannel;
    private final FileLock lock;
    private boolean closed;

    public FileHandler() throws IOException {
        this(Path.of(System.getProperty("primepass.dataFile", "data/primepass.properties")));
    }
    public FileHandler(Path path) throws IOException {
        file = path.toAbsolutePath().normalize();
        Files.createDirectories(file.getParent());
        Path lockFile = file.resolveSibling(file.getFileName() + ".lock");
        lockChannel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock acquired;
        try {
            acquired = lockChannel.tryLock();
            if (acquired == null) throw new IOException("The data file is already open in another PrimePass instance.");
        } catch (IOException | OverlappingFileLockException ex) {
            lockChannel.close();
            throw new IOException("Cannot lock data file. Close the other PrimePass instance and try again.", ex);
        }
        lock = acquired;
    }
    public Path getPath() { return file; }

    public synchronized Properties load() throws IOException {
        ensureOpen();
        BasicFileAttributes attributes;
        try { attributes = Files.readAttributes(file, BasicFileAttributes.class); }
        catch (NoSuchFileException missing) { return null; }
        if (!attributes.isRegularFile() || attributes.size() > 10 * 1024 * 1024) {
            throw new IOException("Storage must be a regular file of at most 10 MB. The existing data was not changed.");
        }
        Properties properties = new Properties() {
            private static final long serialVersionUID = 1L;
            @Override public synchronized Object put(Object key, Object value) {
                if (containsKey(key)) throw new IllegalArgumentException("Duplicate storage key: " + key);
                return super.put(key, value);
            }
        };
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IllegalArgumentException ex) {
            throw new IOException("Invalid storage file. The existing data was not changed.", ex);
        }
        return properties;
    }

    public synchronized void save(Map<String, Boolean> cancellations, Collection<Ticket> tickets) throws IOException {
        ensureOpen();
        Properties p = new Properties();
        p.setProperty("format.version", "1");
        p.setProperty("event.count", Integer.toString(cancellations.size()));
        int index = 0;
        for (Map.Entry<String, Boolean> entry : cancellations.entrySet()) {
            String key = "event." + index++ + ".";
            p.setProperty(key + "id", entry.getKey());
            p.setProperty(key + "cancelled", entry.getValue().toString());
        }
        p.setProperty("ticket.count", Integer.toString(tickets.size()));
        index = 0;
        for (Ticket ticket : tickets) {
            String key = "ticket." + index++ + ".";
            p.setProperty(key + "id", ticket.getTicketID());
            p.setProperty(key + "eventId", ticket.getEvent().getEventID());
            p.setProperty(key + "seat", ticket.getSeatNumber());
            p.setProperty(key + "price", ticket.getPriceAmount().toPlainString());
            p.setProperty(key + "name", ticket.getCustomer().getName());
            p.setProperty(key + "email", ticket.getCustomer().getEmail());
            p.setProperty(key + "purchasedAt", ticket.getPurchasedAt().toString());
            p.setProperty(key + "status", ticket.getStatus().name());
        }
        Path temporary = Files.createTempFile(file.getParent(), "primepass-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                p.store(writer, "PrimePass local demo storage, format 1. Contains customer data; do not publish.");
            }
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
            replaceSnapshot(temporary, file);
        } finally {
            try { Files.deleteIfExists(temporary); }
            catch (IOException cleanupError) { temporary.toFile().deleteOnExit(); }
        }
    }

    /** Test seam for a failed durable commit; unsupported atomic moves fail closed. */
    protected void replaceSnapshot(Path temporary, Path destination) throws IOException {
        try {
            Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            throw new IOException("This filesystem does not support atomic saves. Use a local filesystem with atomic rename support.", ex);
        }
    }
    private void ensureOpen() throws IOException {
        if (closed) throw new IOException("Storage is closed.");
    }
    @Override public synchronized void close() throws IOException {
        if (!closed) {
            closed = true;
            try { lock.release(); } finally { lockChannel.close(); }
        }
    }
}
