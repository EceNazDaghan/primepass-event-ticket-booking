# Verification

## Executed environment

Windows; JDK 25.0.2 compiling application and tests with `--release 17`, UTF-8, `-Xlint:all` and `-Werror`. The Java 17 API/bytecode target is enforced at compile time. A separate native JDK 17 runtime and Linux/macOS were not run.

## Results

| Check | Result |
| --- | --- |
| Application and regression source compilation | Passed; warnings treated as errors |
| Headless domain/storage regression suite | 24 groups, 242 assertions passed |
| Real Swing component smoke suite | 20 assertions passed |
| Python build/test/JAR entry point | Passed |
| Independent Ant clean/verify/gui-test entry point | Passed |
| NetBeans free-form metadata | General v2 and Java v5 fragments validated against installed NetBeans XSDs |
| Runnable JAR | Built with Main-Class primepass.Main |

The regression suite uses actual temporary disk stores. Save failures are injected before atomic replacement, and tests verify unchanged bytes and in-memory state. A second JVM attempts to open the same store to test cross-process locking. The concurrency test submits 30 competing same-seat purchases and expects exactly one sale. A 100-booking batch checks UUID uniqueness, capacity and restart recovery.

Swing tests instantiate the actual application frame, exercise its buttons and fields, switch the current event before refunding, reject repeat refunds/invalid input, inject save failures, close the frame, reopen its storage and refund a restored ticket. They do not use a fabricated UI or screenshot mockup.

[Recorded Ant output](test-results.txt) lists the regression groups, Swing result and build result. Reproduce with `python tools/build.py all` and `python tools/build.py gui-test`, or `ant clean verify gui-test`.

## Scope and limits

- The original screenshot/report proposal is not evidence of account management, admin screens, payment gateway integration or money movement; none is implemented or claimed.
- A single trusted operator can access all stored local tickets. There is no login, authorization or protection from a person who can read/edit the local files.
- Storage is plaintext, not tamper-evident. Valid-looking manual edits are not authenticated. Do not use real personal data in a public demo.
- Atomic save tests cover supported filesystem operations and injected write/replace errors; they are not a formal guarantee against power loss, disk hardware failure or all filesystem implementations. Unsupported atomic moves are rejected.
- The original append-only tickets.txt is preserved but not automatically imported. Backups/archiving are manual.
- The fixed catalogue, explicit 10,000-ticket/10-MB limits and synchronous local I/O are suitable for an educational desktop prototype, not a multi-user production booking platform.
- Metadata schema validation and Ant execution do not establish that every NetBeans IDE action/plugin combination works. The NetBeans IDE itself was not interactively tested.
- The build and test scripts do not connect to GitHub, publish repositories or edit the CV.
