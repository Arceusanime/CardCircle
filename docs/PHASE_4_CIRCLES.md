# Phase 4 | Circles and membership

Task 4.1 design record. No rules, indexes or Android features are deployed by this document.

## Confirmed requirements

| Choice | Required behavior |
|---|---|
| 1A | Require a name and an icon from the app's selection. Description is optional. |
| 2A | At most ten people per circle, including its creator. |
| 3A | A user can create up to five circles. Joining someone else's circle does not consume a creation slot. |
| 4B | An invitation is valid for seven days. |
| 5B | Only the creator can see the full member list. Members can see their own membership and the creator. |
| 6A | Only the creator can invite people by exact CardCircle ID. |
| 7B | A member cannot voluntarily leave while they owe a repayment in that circle. |
| 8A | Archive instead of deleting. Preserve transaction history. |
| 9A | Deliver invitations through the in-app inbox. No push provider is required. |
| 10A | Separate My Circles (created) and Joined Circles (accepted invitations). |
| 11A | Archive releases one of the creator's five active circle slots. |
| 12A | Pending invitations reserve no seats. Block new invitations when full. The first valid acceptance to commit gets the seat. |
| 13A | Allow immediate access revocation. Require settlement before removal or archival. |

Roles apply per circle. Only the creator may contribute their own synthetic cards. Invitation acceptance confers membership only. The later 24-hour card grant and individual simulated purchase approvals remain separate.

## Firestore design

Use the existing private account mapping to identify the caller in rules. Validate recipient existence against the private reservation inside rules. Clients must never read the reservation directory. Shared documents use CardCircle codes. Keep email, Firebase UID, Google photo and private profile fields out of these records.

| Document | Fields and invariants |
|---|---|
| `circles/{circleId}` | Generated ID, immutable creatorCode, slot, name, optional description, selected iconKey, status, createdAt and archivedAt when archived. No member array or invitation list. |
| `circleMembers/{circleId}_{code}` | circleId, memberCode, creatorCode, joinedAt, changedAt on transitions and membership status. One current record per person per circle. Derive administration from the circle creator. |
| `circleInvites/{circleId}_{code}` | circleId, recipientCode, creatorCode, circle name and icon snapshot, issuedAt, status and decision timestamp. Enforce snapshot consistency on issue. One current invitation per pair. |

Use a fixed unambiguous circle ID format when constructing composite keys. Validate IDs against fields in rules. Clients cannot choose arbitrary extra fields. Use server timestamps for writes. Expiry is derived from issuedAt plus seven days. An acceptance at the deadline is too late. No background expiration job is necessary.

## Access and query boundaries

- My Circles queries by the caller's creatorCode. Joined Circles queries only the caller's own memberships and excludes creator memberships. Restrict reads of circle details to the creator and active participants.
- Only the creator can query a roster for a specified circle. A member may read their own membership record. Reject peer reads, broad queries, and attempts to reconstruct other members through invitations or capacity records.
- The inbox queries by the caller's recipientCode. Only the creator may see the outgoing invitations of their own circle. An invitee receives enough context to decide without gaining access to the roster, circle details or cards.
- A creator can cancel a pending invitation. Only the addressed person can accept or decline it. Verify the current invitation version on every decision to reject stale responses after reissue.
- Enforce active status in all new actions. Archived circles cannot accept invitations, enroll members or authorize card use. Preserve existing records and prevent historical access from becoming a new grant.

## Enforcement for Task 4.2

Use five numbered creator slots and a permanent creator membership. Keep up to nine additional seats in a private occupancy map keyed by member code. This lets an invitee claim a seat without reading peer identities or guessing an available seat number. Validate each change against the corresponding membership in the same commit. Never expose the occupancy map or last-changed member to a shared reader.

For acceptance, verify pending status, recipient, deadline and active circle, then commit membership, capacity and invitation changes together. Reject missing or mismatched writes, duplicate acceptance, self-invites, invitations to active members and replay. A failed operation must leave no partial membership. Removal must invalidate access immediately. An old grant must not revive after rejoining.

Task 4.2 must test rule access-call budgets, ownership filters, paired writes, simultaneous attempts at the fifth circle and tenth seat, exact expiry, stale decisions, private roster reads and archive behavior in the emulator. Re-run the existing identity and profile tests. Determine required indexes from real queries before requesting console configuration.

Repayment tracking is a later feature. Do not invent balances or claim debt enforcement has been tested. Before simulated purchases are enabled, require authoritative settlement checks for voluntary departure. Never rely on a client-supplied settled flag.

Revoked members retain their seat until departure or removal. Archiving cannot erase history. No later-phase card or payment logic is part of Task 4.1.

## Task 4.2 write and query contract

Create a 20-character alphanumeric circle ID. Commit the circle, accountIds/{uid}/circleSlots/{slot} containing circleId (slot strings 1 through 5), creator membership and circleCapacity/{circleId} with empty seats together. Use lowercase icon identifiers starting with a letter, followed by letters, digits or underscores. Archive with archivedAt and delete the slot atomically.

Filter owned circles, rosters and outgoing invitations by creatorCode. Narrow rosters by circleId. Filter incoming invitations by recipientCode and personal memberships by memberCode. Fetch joined circles individually. Invites snapshot name and iconKey. On decision send decisionFor equal to the original issuedAt and a server timestamp for decidedAt. Acceptance also writes active membership and patches changedCode and the matching nested seats field to true. Use a literal field path segment for the code. Leaving or removal deletes that seat in the same commit. Revocation retains it.

Run node --test tests/firestore/identity.test.mjs tests/firestore/circles.test.mjs against the loopback Firestore emulator on 127.0.0.1 port 8787 with demo-cardcircle and root firestore.rules. All 16 tests passed. The expiry test backdates issuedAt by seven days. The rule rejects equality by inspection. Exact server time was not frozen. Real deployment and index requirements remain unverified.
Task 4.3 uses a Firestore transaction reading the private account code and slots before committing four records. The Android form offers home, friends, travel and heart. Success appears only after commit. Verify with a real first circle and check the four records in Firestore.
My circles lists active creator-owned circles newest first using a server read. Verified on the connected phone after restart. No new index was requested.

## Task 4.4 creator invitations

Each owned circle targets its immutable document ID. Same-name circles show a short distinguishing suffix. The creator enters an exact CardCircle ID and explicitly sends the invitation. Reject malformed codes and self-invites locally. Read the active circle in a transaction and set the deterministic invitation document with the circle snapshot and server timestamp. Rules check the private reservation, membership, capacity and duplicate status. A permission denial intentionally does not disclose whether the recipient exists. Only a confirmed commit shows success.

Device verification requires a second registered test account and permission to send an invitation. Do not record IDs in documentation. Receiving, accepting and declining are Task 4.5.
Task 4.5 listens for pending invitations by recipientCode. Expired entries have no actions and do not count toward the badge. Version checks reject stale decisions. Acceptance uses a transaction with a blind seat update. Decline updates the invitation alone. Neither grants card access.
While Circles is open, subscribe to active membership rows for the current creator and member. Resolve joined circles through individual authorized server reads. Exclude own circles and inaccessible archived records.
Task 4.6 checks active slot names in the creation transaction. Rules compare final linked circles during slot binding and renaming. Only creators may edit name, description and icon.
Task 4.6 creator management queries creatorCode and circleId for membership records and pending invitations. A member reads only their own record. Creator edits check prior metadata. Revocation retains the seat. Removal and leave release it atomically. Archive releases the creation slot. Actions are tested against emulator data. No live destructive action taken.
Task 4.7 supersedes the pending-only listener. Requests reads recipientCode-scoped records of every status. Pending excludes expired and resolved invitations. Expired includes only unresolved records past the deadline. No card access or payment features are enabled by the dock.
Phase 4.8 navigation QA covers upward and downward gestures over page content, preserving tap targets and checking selected edge tabs. Changing destination resets the dock to expanded. Live removal, revocation, cancellation and archival were intentionally avoided on real circles.
