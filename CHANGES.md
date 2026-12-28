# Post-submission maintenance changes

Original team: Ece Naz Dağhan and Sude Yaşar. This is a subsequent maintenance release prepared with AI assistance, not a claim that these changes were part of the original coursework submission. The original uploaded archive remains untouched.

| Original issue | Maintenance change |
| --- | --- |
| Refund depended on the current event dropdown | Refund takes a stored ticket ID and uses that ticket's own event |
| Refund did not change ticket/capacity state | Persistent PURCHASED/REFUNDED state, single refund, seat release |
| Duplicate seats could be sold | Canonical per-event seat reservation and layout validation |
| Storage write errors were swallowed | Checked I/O failures; save must succeed before memory changes |
| Cancellation was reported as sold out | Cancellation checked before capacity, with its distinct exception |
| IDs depended on a millisecond timestamp | UUID v4 ticket IDs with an existing-ID collision check |
| Incomplete NetBeans build files | Standalone Ant build, schema-validated free-form metadata, Python build alternative |
| Sales disappeared after restart | Versioned UTF-8 snapshots and validated reload of ticket/event state |
| Minimal input validation | Shared domain validation for names, emails, seats, venues, prices and discounts |
| No included regression suite | Headless disk-backed tests and real Swing component smoke tests |
| Proposed features were described as implemented | Report/README/diagrams limited to the actual local prototype |
| Report retained submission placeholders and IDs | Rewritten public technical report without those placeholders/IDs |

The original Swing styling, customer fields, purchase/refund/clear buttons and four sample event types are retained. A saved-ticket selector was added so earlier tickets can be refunded after a restart. Discounts are disabled/cleared for non-concert events. Output explicitly identifies bookings/refunds as local simulations without real payment processing.

Not added: user accounts, role-based authentication, administrator screens, sales dashboards, external payment integration, multi-user server deployment or automatic legacy-file conversion. These would be separate scope expansions.
