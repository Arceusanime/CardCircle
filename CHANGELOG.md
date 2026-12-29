# Changelog
## 2026-12-22 — Phase 0 review
Created six root documents. Recorded one identity, circle-specific permissions, fixed 24-hour grants and synthetic transactions. Superseded early planning drafts. No implementation or external setup.
Finalized Phase 0 with Firebase Spark, creator-only card sharing and separate in-app owner approval for every simulated purchase. No application changes.
Phase 1 approved. Investigated baseline and verified temporary APK assembly and standalone sample test. No source or build file edits.
Phase 1.2 changed the application ID, namespace, source directories and instrumented package assertion to com.slabs.cardcircle.
Verified Git initialization and excluded local IDE, Firebase, build and signing files. Source, wrapper and .env.example remain trackable.
Added Compose plugin, BOM, UI, Material 3 and Activity Compose declarations. Build pending online dependency resolution.
Verified local Compose baseline. Added core.ui.UiState, core.error.AppError and docs/ARCHITECTURE.md.
Added Hilt and KSP declarations and registered CardCircleApplication. Pending online verification.
Verified Hilt code generation. Added MainActivity as the exported launcher with a centered Compose app name.
2026-12-22 Phase 1 complete. User screenshot confirmed the Compose launcher on Android.
Phase 2.1 started. Recorded design proposals for review. No UI changes.
Added selectable light, dark and system palettes, local preference restoration, system bar styling, silver ring artwork and theme resolution tests.
Verified theme switching and cold starts on physical Android device. Original System default restored.
Applied shared typography, spacing, dimensions, shapes and elevations to landing and theme picker. Clipped selection feedback to row corners.
Task 2.4 added Compose controls and moved appearance settings into a floating bottom sheet. Theme changes still apply immediately.
Fixed dark sheet status icon contrast and verified on a physical device.
Task 2.5 added graphite and silver demo artwork, grouped accessibility semantics, masked-number validation and four unit tests.
Added the four-tab floating dock, search, avatar settings, shortcuts and navigation tests. Removed repeated non-payable wording from card accessibility text.
Task 2.7 added tab crossfades, a larger card preview on Cards, press animations, animated sheet close and haptic feedback for destination and theme changes.
Task 2.8 completed Phase 2 Android UI QA. Recorded device checks, accessibility labels, compact layout, theme persistence and frame timings in DEVELOPMENT_PROGRESS.md.
Phase 3.1 recorded owner confirmation of Firebase Spark project cardcircle-8ab81. Android integration pending.
Task 3.2 integrated Firebase Auth and added FirebaseInitializationTest for the default project and Auth instance. No sign-in UI or authentication requests yet.
Task 3.3 added Credential Manager dependencies and a device test for the Google sign-in option.
Added mandatory Google sign-in with animated demo artwork, retry states and Google session checks. Google mark sourced from the official Google Identity Android sign-in assets.
Task 3.3 completed. Owner confirmed Google sign-in and the dashboard reopened after a cold launch without another prompt.
Task 3.4 separated the Credential Manager chooser, LoginViewModel and FirebaseAuthRepository. Added Hilt bindings, shared error mapping and seven tests for session restoration, cancellation, retries and concurrent results.
Task 3.5 added CardCircleId candidate generation and validation tests for format, leading zeros and invalid document keys.
Task 3.5 added firestore.rules and six emulator tests for private, immutable ID reservations.
Added the Task 3.5 Firestore identity repository and four resolution tests.
Completed Task 3.5. Profile and settings displays a server-confirmed permanent CardCircle ID with Copy ID, loading and retry states.
Added owner-only display name rules and three profile emulator tests. Existing ID rules preserved. Publication pending.
Added the private display name editor and Google account information to Profile and settings. Photo requests disable image disk caching.
Implemented opt-in Android app lock with strong biometric or device credential verification, cold-launch locking and a 30-second background timeout. No future transaction prompts added.
Owner confirmed profile edits and app lock. Added CardCircle vector logo to launcher icons and demo card artwork.
Added local Firebase sign-out, Credential Manager cleanup, busy and cleanup failure states, four session tests and an Android launcher rendering test.
Phase 3 complete. Added four sign-in and lock regression tests. Verified account continuity after re-login and the cold-launch lock on cancellation.
Started Phase 4 with a proposed circle and invitation model. No runtime changes.
Documented Phase 4 circle requirements, creator-only roster privacy and proposed capacity enforcement.
Task 4.2 added local circle, slot, invitation, capacity and membership rules plus seven emulator tests. Shared emulator helpers retain nine identity and profile tests. No Android UI change.
Added transactional circle creation and tests for slot selection, names and icon keys.
Connected Circles tab to Create Circle form with four icon choices, haptics, saving and error states. No live circle created by developer.
Fixed missing saved circles on Android. Added server-backed My circles, reload on failure, keyboard dismissal and explicit accessible creation confirmation.
Added bottom spacing inside scrollable tab content so the last panel shadow can fade before the dock.
Added creator invitation sheet, exact ID validation, self-invite rejection, server-confirmed send status and duplicate-name labels.
Fade scroll content above the navigation dock only when more content remains.
Added server-confirmed invitation listener, exact deadline tests, version checks and atomic acceptance transaction.
Added Requests inbox, pending count, creator and deadline details, accept and decline with haptics and result messages.
Circles now shows active member counts and member codes to the creator and a separate Joined circles section for recipients.
Added circle name validation during entry and creation. Local rules protect unique names and allow creator metadata edits. No data migration.
Added circle details, shared icon picker and creator-only editing with stale-data checks.
Added creator-scoped roster and pending invite reads, versioned membership changes and atomic archive.
Added member details, pending invitations, cancellation, revocation, removal, leave and archive confirmation dialogs. Management actions report success only after commit.
Requests can display the latest invitation record per recipient and circle, including resolved status.
Separated Home and Search from section actions with anchored expansion, sliding selection and animated content. Split created, add and joined circle pages. Added Requests filters and upcoming card destinations.
Phase 4.8 added swipe-controlled compact navigation, animated labels, a shared selection inset and direction regression tests.
Started Phase 5 synthetic card design review. No runtime changes.
Recorded approved Phase 5 wallet features and sharing limits.
Added local rules and emulator coverage for synthetic wallet creation, styling, freeze, unfreeze and archive. Extracted shared emulator fixtures.
Added owner-only card links, member-scoped masked previews and emulator tests for sharing and stale reads. No live deployment or Android wallet UI yet.
Added non-payable DEMO identifier generator and validation for nicknames, finishes and slots.
Enabled shared memory-only Firestore cache. Added Android configuration test and synthetic wallet transaction with server-confirmed masked listener.
Installed Cards and Add card with five finish previews, nickname validation and a masked wallet. Verified one occupied slot on the phone.
Added a secure owner dialog, fresh device authentication, validated server-only DEMO reads, animated flip, haptics and masking on pause.
Added owner nickname and finish editing, stale edit checks, confirmed freeze and unfreeze.
Added link and unlink transactions and masked preview listeners with server verification.
Replaced Shared placeholder with creator link confirmations, unlink controls and masked member previews.
Matched split navigation outer heights at 58 dp expanded and 48 dp compact.
Home now shows live counts, an invitation highlight and a horizontal card deck. Removed duplicate navigation shortcuts.
Staged scoped display name access rules and tests. No live name changes yet.
Integrated scoped participant names with profile sync, atomic edits and an unavailable label. Retained IDs for profile copy and invite input.
Added first sign-in profile review with name validation, confirmed saves, retry and sign-out.
Replaced horizontal Home carousel with a corner-pivoting fan gesture and the full Cards stack layout.
Limited collapsed wallet stacks to three cards, enabled the same fan swipe in Cards and removed swipe and slot counters.
Fixed the clipped shadow under the Cards stack without shifting Show all cards.
Updated Home header, display-name greeting, card position dots and two-column summary using existing theme colors.
Added local Firestore notification rules and emulator coverage for recipient access, marking read, invitation decisions, membership and sharing.
Added notification writes alongside invitation, membership and sharing actions.
Home bell now opens Notifications. Added unread dots, individual read actions, brush to mark all read, event routing and recipient-side expiry checks. Cancellations use the original invite name after circle renames.
Added archive regression coverage for mismatched slot deletion and replay after slot reuse.
Added permanent card archive confirmation, independent device prompt, active-circle unlink checks and atomic server slot release.
2026-12-25 | Phase 5 Android closed. Owner confirmed final archive rule publication. No live archive performed.

2026-12-28 | Added local request validation and deadline calculations with six JVM tests. No UI or backend changes.

2026-12-28 | Require server times for new card links and freezes. Added emulator coverage for stale links and protected freeze times.

2026-12-28 | Added atomic request and tracker rules, participant reads, expiry, approval, cancellation, rejection, revocation and eligible DEMO reads. Seven new emulator cases.

2026-12-28 | Added owner limit input on new and existing cards, validated paise and checked individual requests at submission and approval. Local only.

2026-12-28 | Installed limit form and verified Add Card validation and six read-only device tests.

2026-12-28 | Added cross-circle reservation enforcement, protected limit edits, and masked available amounts. Verified local rules and installed updated debug build.
2026-12-28 | Added owner reservation refresh with atomic release and shared preview updates.

2026-12-28 | Added Android access notification titles and required matching event writes in local Firestore rules.
2026-12-28 | Added atomic Android access submission, participant history streams, India date and expiry tests.
2026-12-28 | Added member request sheet, success and failure states, date picker and sent/received history with invitation filters.
2026-12-28 | Corrected sharing notice and added isolated request form validation and date picker test.
2026-12-28 | Added authenticated approval and role-specific request actions with atomic reservation and notification updates.

2026-12-28 | Added member-only demo reveal after fresh authentication with a secure dialog, foreground cleanup, grant checks and protected server reads. Installed and verified on Android.
2026-12-29 | Added opt-in read-only live approval verification for owner and member. No app behavior changes.
2026-12-29 | Added opt-in revocation verification for the signed-in participant. Reads only metadata and no demo details.

2026-12-29 | Closed Phase 6 for Android after confirming full limit restoration and no remaining holds in the host ledger.
2026-12-29 | Added pure Phase 7 ledger calculations for purchases, expiry, partial repayment and overdue dates. No runtime writes enabled.

2026-12-29 | Added exact payment matching and authorization cutoff at the earlier of five minutes or grant expiry. Tested altered terms, competing spend, inactive grants and deadline boundaries.

Phase 7.4 | Added Firestore payment and repayment rules, debt protections and nine emulator tests. Publication and Android integration pending.

2026-12-29 | Add Card now uses a glass panel and masked live preview with nickname, finish and simulated limit. Existing card editing and storage unchanged.
2026-12-29 | Add Card uses the full selected metal gradient with contrasting text and masking dots.
Added numeric demo validation and compatible local Firestore rules. Manual and automatic UI pending.
