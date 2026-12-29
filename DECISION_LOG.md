# Decision log
## ADR 001 — Accepted
Users participate in multiple circles. Keep a single identity with circle-specific permissions. Separate account types would prevent flexible participation. Check membership per operation.
## ADR 002 — Accepted
Grants need a predictable end. Use 24 hours from approval instead of a selectable duration. Repayment dates remain independent.
## ADR 003 — Accepted
Academic demonstrations use synthetic cards and simulated transactions. Live payments are excluded. No fake authentication or bank OTP handling.
## ADR 004 — Accepted
Free hosting is a priority. Firebase Spark simplifies deployment but requires enforceable Firestore rules within free quotas. Express on Render with Atlas permits custom server logic but introduces cold starts and separate hosting. Selected Firebase Spark for the academic MVP.
## ADR 005 — Accepted
Payment confirmation could require a fresh owner decision per simulated purchase or use the original grant alone. A second decision adds effort and lets the owner review the exact purchase. Require separate owner authorization for every simulated transaction.
## ADR 006 - Accepted
Allow only the circle creator to link their own demo cards. Allowing all members to contribute would require separate ownership and approval routing. Members can create their own circles to contribute cards.
## ADR 007 - Accepted
The owner selected com.slabs.cardcircle over the template identifier. Use it for the application ID, namespace and future Firebase Android registration. Test packages follow the same namespace.
## ADR 008 - Superseded by ADR 009
Phase 2.1 considered several themes. Consider dark graphite, light neutral or system-adaptive. Require readable status bar icons and explicit text for approval states across supported palettes.
## ADR 009 - Theme selection
Owner requested theme switching in Settings and prioritizes polished artwork and motion. App follows system initially with local light and dark overrides. Store only the enum name in private appearance preferences. Use system fallback for unknown values.
## ADR 010 - Android Firebase compatibility
Firebase BoM 35.3.0 resolved Auth with Kotlin 2.4 metadata incompatible with the project compiler. Use tested BoM 34.7.0 and Google Services 4.6.0. Revisit the BoM when upgrading Kotlin.
## ADR 011 - Mandatory Google sign-in
Owner selected mandatory sign-in and a minimal animated metallic card screen over guest access and a logo-only layout. Only a non-anonymous Google-linked Firebase session opens the shell. UI gating does not replace backend access rules.
## ADR 012 - Authentication boundaries
The combined login implementation coupled the Activity and Firebase SDK to the ViewModel. Hilt now supplies the repository through an interface. The chooser runs in the screen scope and returns a typed outcome. Firebase session state governs access, so late callbacks cannot replace a restored session. This permits isolated tests without a live account.
## ADR 013 - Permanent public CardCircle ID
The owner selected an automatically assigned alphanumeric ID over numeric IDs and custom usernames. Each account keeps one CC- prefixed eight-character code for invitations. Keep the Firebase UID internal. Verify uniqueness before showing or copying an ID. The code grants no access by itself.
## ADR 014 - Accepted ID reservation
Use accountIds/{uid} for the account mapping and reservedIds/{code} for the private reservation. Require both records to match in an atomic create, enforced by Firestore rules. Deny client updates, deletes, listing and access to other accounts. A single mapping alone cannot enforce uniqueness in both directions. This costs two document writes per new identity. Reservation documents are never readable by clients.
## ADR 015 - Private profiles
Store only an editable displayName in users/{uid}. Use Firebase Authentication for Google details and account creation time. Avoid duplicating email, photo and immutable ID fields. No profile listing or cross-account reads.
## ADR 016 - Optional device lock
Owner selected opt-in locking on cold launch and after 30 seconds in the background. Use strong biometrics or system device credential fallback. Keep Google sign-in mandatory. Separate reauthentication for card reveal and simulated purchase approval is approved for those future features only.

## ADR 017 - Accepted circle and invitation model (Task 4.1)
The account ID mapping is private and reservations cannot be read by clients. Preserve these restrictions. Use the authenticated account mapping inside rules to verify the caller and check the recipient reservation inside rules during invitation creation. Never return a Firebase UID or expose a searchable user directory. An alternative client-readable directory would increase disclosure.

Proposed records
- circles/{circleId} with immutable creator CardCircle ID, name, status and creation time. Generate unrelated document IDs so names may repeat.
- circleMembers/{circleId}_{code} with circle ID, participant CardCircle ID and join time. Create the creator membership with the circle in one transaction. Derive administration from the immutable creator field.
- circleInvites/{circleId}_{code} with circle ID, creator and recipient CardCircle IDs, invitation time, expiry and status. One current invitation per pair. Show the recipient only minimal invitation details before acceptance.

List own memberships and incoming invites by verified participant or recipient code. Limit circle-specific queries to authorized participants. Accept an active, unexpired invitation and create membership atomically. Denial, cancellation or expiry never grant membership. Check active circle and membership on every protected operation. Prevent self-invites, duplicate joins and replay. Keep invitation and membership changes separate from card permissions.

Owner confirmed seven-day invitations, creator-only rosters, and archiving. Derive expiry from issuedAt. See docs/PHASE_4_CIRCLES.md for access boundaries and remaining decisions. No deployed changes.

## ADR 018 - Accepted circle requirements
Owner selected 1A, 2A, 3A, 4B, 5B, 6A, 7B, 8A, 9A, 10A. Creator-only roster visibility avoids sharing member identities across the circle. Use a name, optional description and selectable icon, five created circles, ten participants including the creator, creator-issued seven-day inbox invitations, settlement before voluntary exit, archival and separate created/joined sections. No push setup or image upload needed.
## ADR 019 - Capacity and settlement
Approved 11A, 12A and 13A. Archive releases a creation slot. Pending invites do not occupy seats. Full circles block issuance and acceptance. Immediate revocation preserves membership and settlement obligations. Removal, voluntary exit and archival require settlement.
Task 4.2 implements ADR 019 with private slots and a creator-readable seat map. A shared roster would disclose peer IDs. Atomic masked writes let members claim a seat without reading that map.
Task 4.3 correction. A transient confirmation left no visible record after navigation. Query active circles scoped to the creator on tab entry and after submission. This requires connectivity and avoids maintaining a separate local list.
Task 4.4 uses document IDs to target circles. Duplicate names display a distinguishing suffix because a name alone could lead to invitations to the wrong circle. The creator does not receive private profile data.
Task 4.5 shares a recipient-scoped listener between the dock and Requests. Cache-only snapshots show a connection notice until server confirmation. Device time controls display expiry and Firestore request time enforces decisions.
Membership visibility follows accepted invitations. Query active memberships separately by creatorCode and memberCode. Group by document circle ID to keep identically named circles distinct. Only the creator receives a roster.
## ADR 020 - Active circle names per creator (4.6A)
Trim outer whitespace and compare lowercase names across active slots. Allow reuse after archival and by other creators. Preserve existing duplicates and unchanged names on metadata edits. Checking four other slots avoids a new registry at the cost of additional reads.
Task 4.6 membership profiles use circle-scoped ID, join date and status. Personal account records remain private. Verify joinedAt or issuedAt on changes to avoid acting on replaced memberships or invitations.
## Phase 4 navigation
Home separates on section entry. The three choices expand from the original tab. Search remains available. Back from a child returns to its section, then Home. Cards includes upcoming Add card and Shared. Circles includes Add circle and Joined. Requests includes all recipient records, Pending and Expired. Keeping a single inbox listener keeps the badge and filters consistent.

## Phase 4.8 - Scroll-responsive dock
The dock can obscure the lower screen and shift its contents if resizing changes the scroll range. Keep a fixed layout slot and animate the pill within it. Upward swipes collapse the bar, downward swipes restore labels. Ignore small and horizontal motion and keep accessibility names on compact controls. A common inset and split fraction keep edge selections concentric as the bar moves.
## Phase 5.1 - Synthetic wallet
All ten recommended choices accepted in docs/PHASE_5_CARDS.md. Generated cards avoid manual credential entry. Use a stacked wallet, five finishes and a maximum of ten cards. One card can serve several creator-owned circles. Members see only a masked preview. Owner reveal requires a fresh local challenge.
## Phase 5.2 - Owner boundary and lifecycle
Owner opted to proceed with recommended defaults. Enforce at most ten non-archived cards via private slots. Frozen cards retain the slot. Archive is terminal. Synthetic formats are deliberately incompatible with live payment details. Owner-only rules are distinct from the local Android authentication gate. Device prompt verification is not a Firestore capability.
Phase 5.2 masked sharing uses empty link documents and individually authorized previews. Listing wallet documents would expose owner-private state. The extra lookup permits a server-side freeze or revocation to deny the next read without updating every link.
Task 5.3 owner selected memory-only caching for the shared Firestore client to keep restricted generated details out of persistent Firestore storage. Existing app flows already require server confirmation.

## Task 5.4 - Owner authentication
The previous prompt inferred enable or disable from the current lock preference. A distinct Reveal action reuses the Android prompt without changing that preference. Only a masked card can open the secure dialog. Hold the response in temporary Compose state and discard it on pause or dismissal. The Firestore SDK may retain a copy in memory, so always request a fresh server result.

## Task 5.5 - Avoid stale edits
An owner can open the same wallet on multiple devices. Compare the original masked card to the server document inside a transaction before writing. Reject stale edits instead of replacing a newer change. Update nickname and finish together or status alone. Both operations preserve slots, endings and restricted details.
Task 5.6 uses the existing separate link and preview documents. A list of private wallet cards would expose restricted fields. Listen to the link list and then to individual masked previews, discarding cached and pending snapshots. A denied preview listener can be retried with Refresh.
Owner chose relationship-scoped names. Each viewer selects a circle via a private nameScopes document. Firestore checks active membership or a pending unexpired creator-recipient invitation at read time. Only a matching owner profile name can be mirrored. Keep IDs for copy and invite entry.
Use the Google provider name only when a saved CardCircle name is absent. Only the name is mirrored. Email, photo and UID stay private.
First sign-in review uses Firebase isNewUser. A device-local pending flag keyed by Firebase UID survives interruption until the profile save succeeds. Returning accounts skip review. Google email and photo remain read-only. No new server field.
Home uses the Cards stack spacing and a lower corner pivot chosen by the starting touch. The front card cycles locally in either direction. Only a drag on the front card manipulates the deck. No wallet documents are reordered.
Owner selected Pending as the Home bell destination. Reuse live inbox state without new notification infrastructure.
Notification history supersedes the Pending bell shortcut. Deriving the feed from current invitations loses previous outcomes on reissue. Validate notification creation against the associated atomic change. Only recipients can set server read timestamps. Expiry can be recorded on a recipient check after seven days. This is in-app history only.
Use the existing recipient invitation listener for expiry checks and keep notification unread counts separate from actionable invitation counts. Navigation opens the matching circle for responses, Requests for received invitations, Joined for access loss, Expired for expiry and Shared for card link changes.
Owner approved permanent archiving with prior unlink from all active circles and separate Android device authentication. Check five slots on the client twice and across both required Firestore writes. Firebase cannot attest to a local authentication prompt.
Phase 5 closeout uses emulator evidence for destructive operations and notification writes to respect the owner restriction on live testing. No Phase 6 implementation authorized.

ADR Phase 6.2 (2026-12-28). To avoid rounding and device timezone errors, use integer paise and India civil days instead of floating point and device-local dates. Accept 1 to 10000000 paise, 1 to 200 trimmed Unicode code points and tomorrow through day 90. Pending ends after 24 hours or when the return day ends, whichever comes first. Approval starts an independent 24 hours. Server enforcement remains pending.

ADR 6.3 | Owner selected server timestamps over separate event records to distinguish restored sharing from continuous sharing. Preserve frozenAt on unfreeze. This requires coordinated Android and rules updates.

ADR 6.4 | Owner selected separate requests plus a tracker over rewriting one record. Preserves participant history at the cost of a second atomic write. Approval is bound to the current request and expires 24 hours after decidedAt.

ADR 6.5a | Owner chose custom limits and explicit setup for existing cards over a default balance. The INR 100000 ceiling applies per request. The limit stays on the private card. Shared previews still exclude private fields. Aggregate reservation design pending.

ADR 6.5b | Use the existing private card as a shared ledger across circles. Firestore verifies both writes together. Pending requests do not reserve funds. Approval commits the exact amount. Revocation releases it immediately. Expired or invalid grants can be released once by the owner. Release scheduling awaits owner choice. Future simulation must retain unpaid spending separately.
6.5d | Selected owner foreground and Requests refresh on Spark. The device clock only identifies candidates. Firestore validates release time and continued eligibility. Offline expiry can reduce displayed availability until the next owner sync.

6.5e | Use a deterministic event ID and verify the source transition in the same commit. This prevents missing or replayed access notifications. No push service is required for the in-app feed.

6.7 | Keep revealed demo fields out of retained request state. A fresh prompt precedes each reveal, with independent server checks and no cached fallback. Production write tests remain subject to the read-only boundary.

2026-12-29 | Phase 6 verification combined user-operated live actions with read-only checks of both accounts. Kept denial and time manipulation tests in the emulator to avoid exposing demo details or altering live clocks.
2026-12-29 | Phase 7.1 approved. In-app synthetic payments with custom merchants and multiple purchases per grant. Each exact payment requires fresh owner authentication within five minutes and before grant expiry. Support owner-confirmed full and partial repayment. Overdue debt blocks new requests from the same member to that owner. Protect the affected card, circle and membership while unpaid. Add dedicated filterable history and decision notifications.

7.3 | Integer paise preserve exact amounts. Available credit equals limit less unused reservations and unpaid purchases. Confirmed repayment restores available credit without increasing the original spending allowance. Repayment is due through the existing India return day.
2026-12-29 | 7.4 owner approved one pending payment per grant, combined repayments per grant, and a single member-owner overdue record across all circles.

7.4 | Store one deadline per unpaid grant, including duplicates. A single earliest deadline would lose the next due date after settlement. Rules check ordered insertion and removal when debt crosses zero.
2026-12-29 | Approved manual and automatic synthetic cards with editable holder prefilled from display name. Fix the first eight digits to zeros to prevent arbitrary PAN input. Store the holder in restricted details only, preserving separate shared nicknames and legacy demo readers.
2026-12-29 | Approved a dedicated phase for application-level encryption and secure sharing after card entry. Firebase-managed encryption alone allows privileged readers to see demo details. Plan key recovery, recipient verification, migration and revocation before implementation. Revocation cannot erase details already copied.
