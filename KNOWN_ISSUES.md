# Known issues
- Agent Gradle builds use a temporary source copy due to directory permissions. Final QA used cached dependencies.
- Platform fonts currently used. System bar contrast verified on one physical Android device.
- Demo card issuer and network labels exclude digits.

- Phase 2 QA covered one Android phone and a constrained Compose viewport. TalkBack speech, other devices and release performance remain unverified. Debug p99 frame time reached 46 ms.
- Cold launch verified local Firebase session restoration. Server-side revocation and expired-session handling remain untested.
- ID lookup requires network access on cold launch. Live verification used one Google account and one device. No reinstall or live second-account test performed.
- Older Android lock fallback has not been device tested. Logo installed. Round and standard resources passed Android rendering tests.
- Sign-out is device-local. Account deletion and remote session revocation are outside this phase.
Task 4.2 rules published. Only emulator fixtures exercise settlementHolds/{circleId}.members. No live repayment writer exists. Require trusted hold maintenance before simulated purchases.
Owned circles refresh on tab entry and after creation. The revised success wording and haptic feel still need checking on the next intentional creation.
Joined circles passed emulator tests. Recipient display verified on device. Decline tested in emulator only.
Task 4.6 rules publication confirmed by owner. Creator controls and duplicate warning verified on device without committing changes. Concurrent different-slot commits can both be denied. Retry after checking saved circles.
Management details are a server snapshot. Reopen to refresh. Archived circles reject acceptance but pending invitations can remain visible through expiry. Live management writes were not exercised.
Requests lists the latest invitation per circle and recipient. Reissue replaces the previous record. Card creation and sharing implemented. Navigation debug frame timings include occasional longer frames.
Task 4.8 compact dock verified on one Android phone. No iOS or additional screen size verification. The dock also responds on short pages.
Phase 5 wallet rules published per owner confirmation. Device authentication is a client gate. Direct owner reads are allowed by Firebase Auth for active DEMO details. Device tests verified memory-only settings. Owner confirmed reveal. Multi-card display verified. Background masking still needs live verification. Link IDs remain visible to active members during freeze, with no preview access.
Task 5.6 live member flow pending. Refresh after a denied preview read when the owner unfreezes a card.
Names may be unavailable before an account first syncs. Owner confirmed the updated name appeared.
Unfinished review state is local to the installation and does not follow a user to a second device.
Owner confirmed first sign-in review works. Initial diagonal swipe miss resolved and retested on four cards.
Older clients do not emit history. Expiry is recorded on an online recipient check while the expired invitation is still pending. Reissued invitations can replace an unseen expiry. Live write testing excluded by owner. Read changes, recipient isolation and expiry verified in emulator. No retroactive history or push service.
Archive unlink enforcement tested in the emulator. Owner confirmed publication. Live archive intentionally excluded from read-only verification.

Phase 6.2 | Empty card links and status-only freezes cannot distinguish restored sharing from uninterrupted access. Resolve before enabling member reads. Demo details remain owner-only.

6.3 | New freeze and link writes fail against old rules and vice versa. Update all test devices with publication. No device verification yet. Lifecycle timestamps alone do not implement access grants.

2026-12-28 | ADB returned no devices after publication. Until updated, older Android builds cannot freeze or newly share cards under 6.3 rules.

6.4 | Windows detects the MediaTek Android USB interface but workspace ADB reports access denied (5) opening the device. Installation and device verification outstanding. Firestore cannot attest to device authentication or recall already displayed demo data.

2026-12-28 | Previous ADB access-denied issue resolved on recheck. Verified install and cold launch. Production request writes remain untested.

6.5a local rules check one request against the total. Multiple grants can exceed it until aggregate enforcement is implemented. Published 6.4 rules have no limit checks. Do not rely on these versions for aggregate enforcement.

6.5a device | Installed app sends limitPaise on add/edit but deployed 6.4 rules reject this field. Add/edit saves unavailable until compatible rules are published. Existing card edit screen not verified.

6.5c | Aggregate enforcement passed locally only. Active access expires on server time. Stored reservations need a release write before availability increases. No automatic release client yet. Live writes remain untested. Legacy previews without availability require owner limit setup.

6.5d-e | Supersedes 6.5c cleanup note. Automatic owner synchronization built and rules tested locally, not verified on phone. USB interface present but no ADB device at install. No receipt or approval tested on live data.

6.7 | Form verified in an isolated device test. No live request writes, authentication for approval or member reveals tested. History derives state from timestamps and stored decisions. A freeze, unlink or membership loss can leave an old status visible until expiry or owner cleanup, although server rules deny the affected access. Device authentication is client-side.
2026-12-29 | Host-side reservation and approval confirmed live. Member-side receipt, fresh authentication, reveal and revocation still need verification.
Member revocation confirmed in UI and server metadata. Host-side exact limit restoration remains unverified live. Protected reads after revocation tested only in emulator.

2026-12-29 | Resolved the outstanding live host ledger check. Full limit restored. Natural 24-hour timeout and direct post-revocation denial were tested in the emulator only. Offline availability and stale status limitations documented in 6.7 remain.

7.3 | Payment logic is local only. Phase 6 cleanup, edits and shared preview rules do not yet account for unpaid spending. Migrate these together before permitting simulated purchases. Never assume the local clock or client approval alone is authoritative.

7.4 | Local rules now account for debt. Android still needs updated reservation release, previews, authorization, transaction screens and notices. Firestore checks owner identity and timing. Fresh device authentication still requires client implementation.
New card format is not enabled on the phone. Client readers, form and save handling still need integration after rule publication.
