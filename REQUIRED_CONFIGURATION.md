# Required configuration
Phase 3 complete. Android registration confirmed by owner. Keep secrets out of docs and source control. Use .env.example for placeholders only if a server is selected.

| Variable | Purpose | Required by | Status | Configuration location |
|---|---|---|---|---|
| Android device security | Confirm each owner reveal | Task 5.4 | Owner confirmed successful reveal | Android Settings > Security > Screen lock or strong biometric |
| Wallet rules | Enforce synthetic records, ownership, slots and masked links | Task 5.2 | Owner confirmed publication | cardcircle-8ab81 > Firestore (default) > Rules, root firestore.rules |
| Circle names and edits | Creator-only metadata edits and unique active names | Task 4.6 | Owner confirmed publication | cardcircle-8ab81 > Firestore (default) > Rules, root firestore.rules |
| Circle rules | Enforce membership and invitation permissions | Task 4.2 | Published. Live save and read verified | cardcircle-8ab81 > Firestore (default) > Rules, use root firestore.rules |
| Application ID | Register Android client | Google login | com.slabs.cardcircle confirmed locally | app/build.gradle.kts |
| SHA fingerprints | Identify signing certificate | Google login | SHA-1 and SHA-256 match local debug APK. Owner confirmed console registration | Firebase console |
| Firebase project | Auth and data | Task 3.1 | cardcircle-8ab81 on Spark (owner confirmed) | Firebase console |
| Google provider | Google login | Task 3.3 | Owner confirmed setup. OAuth clients verified locally. Google sign-in and cold launch verified on Android | Firebase Authentication |
| google-services.json | Android client configuration | Firebase Spark | Refreshed Android and web clients verified. Ignored by Git. | app/google-services.json |
| Default Firestore database | Reserve unique CardCircle IDs | Task 3.5 | Live ID assignment and retrieval verified | Firebase console, Firestore Database |
| ID reservation rules | Authorize paired creates and private account reads | Task 3.5 | Emulator tested. Live paired assignment and owner read verified | Firestore Database > Rules (default database) |
| Private profile rules | Owner read and display name writes | Task 3.6 | Owner confirmed publication. Live owner read verified | Firestore > Rules, default database |
| Notification provider | Push alerts | Optional | Deferred | Firebase console |
| Signing keys | Sign release | Release | Deferred | Private keystore |

No bank OTP service planned. Obtain approval before registering or configuring services.
Owner confirmed Task 4.2 publication. Live creation and server read verified on Android.
Task 4.4 uses existing Firestore rules. No new provider or secrets. Live test needs an authorized second registered CardCircle account.
Owner confirmed invitation send. Task 4.5 reuses existing rules and requires sign-in as the addressed account on the updated app for verification.
Task 4.5 live acceptance verified via creator roster using existing rules. No configuration changes.
Task 4.7 requires no new setup. The existing recipientCode rule authorizes the incoming invitation list.
Task 4.8 uses existing Android device and loopback demo Firestore emulator. No new provider or Firebase changes.
Task 5.6 reuses the published wallet rules and existing Firebase registration. Live member verification needs a signed-in active member of the selected circle.
Owner confirmed scoped name rules published. Each account must open the updated app to sync its own display name.
First sign-in review reuses Google Auth and the existing profile rules. End-to-end verification requires an account that has never signed into CardCircle.
The wallet fan gesture is local to Compose and needs no Firebase changes.
Owner confirmed notification rules publication. Live recipient query verified. Both parties should use the updated app for new events.
Owner confirmed publication of the 470-line firestore.rules for cardcircle-8ab81 (default) on 2026-12-25. Deployment was not independently inspected.

Phase 6.2 requires no external configuration. Firestore access rules remain unpublished and await design approval and emulator verification.

| Phase 6.3 Firestore rules | Enforce freeze and sharing timestamps | Updated Android wallet | Pending owner publication with app update | cardcircle-8ab81 (default) Firestore Rules, full 473-line firestore.rules |

2026-12-28 | Phase 6.3 publication confirmed by owner for the 473-line rules. Console state not independently verified. Android update pending.

| 6.4 Firestore rules | Request lifecycle and limited DEMO reads | Android request workflow | Awaiting owner publication | cardcircle-8ab81 default Firestore Rules, full 549-line firestore.rules |

2026-12-28 | Owner confirmed 6.4 rules publication. Updated Android wallet build installed and verified by package hash. Console deployment not independently inspected.

6.5a | No external change yet. Local card limit rules require coordinated app rollout after reservation enforcement and testing.

6.5a update | Device APK installed at owner request before rules rollout. Firebase still on owner-confirmed 6.4.

| 6.5c Firestore rules | Allow limit setup and enforce reservations | Installed Android wallet | Awaiting publication | cardcircle-8ab81 default Firestore Rules, full 594-line firestore.rules |
2026-12-28 | Owner confirmed 6.5c publication. No separate service required for release on owner sync.

| 6.5e Firestore rules | Require matching request and inbox events | Access submission and decisions | Owner confirmed publication | cardcircle-8ab81 default Firestore Rules, entire 617-line file |
2026-12-28 | Owner confirmed 6.5e publication. No Firebase changes needed for submission.

6.7 | Owner-confirmed 617-line rules remain unchanged. Android live request queries verified. No new credentials or service configuration required.

2026-12-29 | Phase 6 closed with the existing Firebase Spark project and owner-confirmed 617-line rules. No pending Phase 6 configuration.

7.3 | No external configuration needed for local calculations. Phase 7 Firestore rules have not been written or published. No payment provider or OTP service required.

| Phase 7.4 Firestore rules | Secure simulated transactions | Before Android transaction integration | Awaiting user publication | cardcircle-8ab81 / Firestore / (default) / Rules, entire root firestore.rules |
| Combined Phase 7.4 and numeric demo rules | Permit restricted holder and numeric demos | Before client integration | Awaiting user publication | cardcircle-8ab81 / Firestore / (default) / Rules, entire 795-line firestore.rules |
