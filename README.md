# PrimePass - Event Ticket Booking (Java Swing)

A **Java 17 / Swing desktop ticket-booking prototype**, originally developed by **Ece Naz Dağhan and Sude Yaşar** for **COMP 2215 - Object Oriented Programming**.

This maintenance release preserves the original window style and four sample event types while fixing ticket identity, seat allocation, refunds, validation, storage and build packaging. Changes after the original submission are documented in [CHANGES.md](CHANGES.md). The original supplied ZIP has not been modified.

## Implemented features

- Browse the original concert, workshop, sports and conference examples.
- Enter a customer name/email and a seat within the venue's layout.
- Apply `PRIME10` to a concert for a 10% discount after its event markup.
- Save a ticket with a UUID, exact two-decimal price, customer, event, seat and status.
- Reject repeated seat bookings for the same event.
- Select a previously saved ticket for refund, independently of the current event dropdown.
- Refund eligible tickets once, release their seats and retain the refunded history.
- Reload tickets, cancellations and occupied seats when the application restarts.
- Reject corrupt storage and concurrent writers instead of silently resetting existing data.

**This is a local educational demo.** There is no registration/login, administrator UI, real payment provider or money transfer. The original report's proposed features should not be confused with implemented functionality. Cancellation exists as a service API used by integration/regression tests; it has no administrator screen.

## Requirements

- **JDK 17 or newer**, including `java`, `javac` and `jar`.
- Either **Python 3.9+** for the provided standard-library build tool, or **Apache Ant 1.10.2+**.
- A graphical desktop session to run the Swing application or its GUI smoke tests.

Publication verification used the installed **JDK 25.0.2** with `--release 17`, on Windows. A native JDK 17 runtime and Linux/macOS were not independently tested.

## Build, test and run

From the project root:

```sh
python tools/build.py all
python tools/build.py gui-test
python tools/build.py run
```

`all` compiles the application and tests, runs the headless regression suite, then builds `dist/PrimePass.jar`. `gui-test` checks real Swing components and requires a desktop. `run` compiles/packages and opens the application.

The Python tool looks for a JDK through `JAVA_HOME`, PATH, or the default bundled NetBeans JDK location on Windows. It uses no Python packages. For example, in PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Apache NetBeans\jdk"
python tools/build.py all
```

The equivalent Ant commands are:

```sh
ant verify
ant gui-test
ant run
```

A prebuilt JAR is supplied in the downloadable project package; after building or unpacking it, run:

```sh
java -jar dist/PrimePass.jar
```

## NetBeans

The included `nbproject/project.xml` defines an **Ant free-form Java project**. Open the project folder with **File > Open Project**. Build/Run/Test are mapped to the standalone root `build.xml`; there is no dependency on a missing generated `build-impl.xml`.

The metadata was validated against the schemas shipped with the installed NetBeans distribution. Ant and the Python build paths were executed. An interactive NetBeans IDE session was not part of verification.

## Reproduce the key fixes

1. Buy the default concert seat `A12` with `PRIME10`: the stored price is **540.00 TL**.
2. Try to buy that same concert seat again: the purchase is rejected.
3. Change the event dropdown to the workshop. Select the concert ticket in **Ticket for Refund**, then click **Request Refund**: the concert ticket, not the workshop, is refunded.
4. Request the same refund again: it is rejected.
5. Buy that concert seat again: it is available and gets a new ticket ID.
6. Close and reopen the app: both the refunded history and the new active ticket are restored.

The **Clear** button clears only the output panel; it does not delete tickets or reset storage.

## Rules

- **Seat layout:** each alphabetic row has 20 seats: `A1`-`A20`, `B1`-`B20`, ..., `Z20`, `AA1`, etc. The final row stops at the venue's exact capacity. Seat input is trimmed and normalized to uppercase. Thus a capacity-30 room allows `A1`-`A20` and `B1`-`B10`.
- **Prices:** event markups are concert 20%, workshop 10%, sports 15%, conference 5%. Prices use decimal arithmetic and round half-up to two decimals. Zero-price events are valid; negative/non-finite prices are rejected. `PRIME10` is concert-only; unknown/non-applicable codes are rejected.
- **Refunds:** concerts and workshops are refundable. A cancelled event of any type is refundable. Sports/conferences otherwise reject refunds. Refunded tickets remain in history and cannot be refunded twice.
- **Cancellation:** stops new sales; it does not automatically refund every existing ticket. The service exposes `cancelEvent(eventId)` and persists the state.
- **Demo limits:** 10,000 historical tickets, 10 MB storage input, venue capacities from 1 to 1,000,000. These are explicit local-demo bounds, not scalability claims.

## Storage and privacy

The default file is `data/primepass.properties`, relative to the launch working directory. Use a stable working directory. An absolute override can be supplied with:

```sh
java -Dprimepass.dataFile=/absolute/path/to/primepass.properties -jar dist/PrimePass.jar
```

The UTF-8 snapshot stores customer names/emails and ticket history in plain text. It is intended for one trusted local operator, not an authenticated multi-user service. Do not publish real customer data. `data/`, lock files and the legacy `tickets.txt` are ignored by Git. Filesystem access controls and backups remain the operator's responsibility.

A separate file lock prevents another application instance from writing the same data. Each operation builds a candidate snapshot, writes it to a temporary file in the same directory, flushes it and atomically replaces the previous snapshot. Only then does the service update in-memory ticket/seat state. Save failures propagate to the UI. Filesystems without atomic rename support are rejected instead of using an unsafe fallback.

A corrupt or incompatible file causes startup to fail with an error; it is not overwritten with empty data. Preserve it and investigate or restore a known-good backup. The old append-only `tickets.txt` does not contain enough customer/status data for reliable automatic migration; it is left untouched and is not imported.

## Design and verification

- [Matching use-case, class, activity and sequence diagrams](docs/design.md)
- [Updated technical report](docs/PrimePass_Project_Report.pdf)
- [Verification results and limits](docs/verification.md)
- [Post-submission change log](CHANGES.md)

The public package contains application source, regression tests, build scripts, NetBeans metadata, documentation and a runnable JAR. It contains no student IDs, login credentials, real customer records or original submission-template placeholders. No GitHub publication or CV update is performed by these build scripts.
