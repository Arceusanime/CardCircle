# Phase 5 | Synthetic card management

## Task 5.1 review
Phase approved. All ten recommended product choices accepted.

The owner confirmed publication of the wallet rules. Cards shows a masked wallet. Add card previews five finishes and creates a private synthetic card, slot and restricted details atomically. Generated expiry uses the UTC month three years ahead. Shared lists owner controls and masked previews for joined circles.

## Existing constraints
- Academic use only. No real credentials, bank OTPs, balances or payment integrations.
- Only a circle creator can link their own synthetic cards. Membership alone never authorizes a reveal.
- Separate masked metadata, restricted details and circle-card links. The design must prevent direct reads of restricted details through shared queries, persistent caches or logs.
- Future grants last 24 hours from trusted approval time. Each simulated purchase requires separate owner approval. Neither workflow belongs to Phase 5.

## Approved choices

1. Generate synthetic cards from a nickname and design choice.
2. Offer Graphite, Platinum, Gold, Rose Gold and Midnight Blue.
3. Stack wallet cards and allow expansion and flipping.
4. Allow the owner to link one card to multiple circles they created.
5. Limit the member preview to nickname, finish, owner display name and four-digit ending.
6. Require fingerprint or device authentication for owner reveal.
7. Support editing nickname and finish, freeze, unfreeze, unlink and archive.
8. Enforce a ten-card limit per user.
9. Use stacking, expansion, subtle tilt, metallic reflections and haptics.
10. Show the user's synthetic cards on Home and an Add card action when empty.

## Wallet data contract

Use generated, non-payable details only. The owner authenticates on Android before each reveal. Rules verify Google authentication and ownership but cannot attest to a local device prompt. Do not use a persistent Firestore cache for the restricted read. An Android device test verified memory-only Firestore settings across the app. Task 5.4 uses a secure dialog. Open a single or expanded card, choose Reveal demo details and complete device authentication. Each reveal uses a fresh server read. The app validates synthetic formats and the matching ending. Hide, close or pause to clear visible details. Frozen cards retain management controls but cannot reveal details.

Create the following documents together using a fresh 20-character alphanumeric Firestore ID.

- walletCards/{id} contains ownerCode, nickname, finish, ending, slot, status and server createdAt. The owner can query by ownerCode. The ending is four digits. Finish keys are graphite, platinum, gold, rose_gold and midnight_blue.
- accountIds/{uid}/cardSlots/{slot} contains only cardId. Slots are strings 1 through 10. Only the account owner can read them. Slot reassignment requires archive, followed by a new creation.
- demoDetails/{id} has only demoId, demoExpiry and demoCode. Format is DEMO-AAAA-BBBB-1234 with two uppercase-letter groups and the matching ending, SIM-MM/YY with a valid month, and SIM-AAAA with four uppercase letters. Immutable, no list access. Only the active card owner can get this document.

Frozen cards retain their slot and links. Unfreezing restores eligible previews. Archiving from either active or frozen requires a server archivedAt and deletion of the matching slot in one commit. An archived card cannot be reactivated. No client may hard-delete wallet records or restricted details.

## Proposed verification
Test an owner, an active member and an unrelated account. Deny cross-owner writes, unauthorized links, unmasked shared reads and access after revocation, removal, unlinking or archive. Exercise the owner flow on Android. Verify the Firebase client cache behavior before any restricted detail reads. Require owner publication of the tested rules before live verification.

## Sharing contract and verification

An active circle creator may link only their own active card. Commit an empty circles/{circleId}/cardLinks/{cardId} document and a sibling cardPreviews/{cardId} in the same batch. Delete both to unlink. Active members may list opaque link IDs and individually get a currently authorized preview. They cannot query the preview collection or read wallet or detail documents. Directory entries carry no card fields. A retained link can still be discovered when frozen or archived. The app must omit denied previews and must not render cached values. Remove obsolete link pairs during archive when possible.

Preview fields are ownerCode, nickname, finish and ending only. Use a digit-free nickname containing a letter, consistent with DemoCardFace. Validate previews against current wallet metadata on every server read. Update linked previews and wallet metadata together. Stale previews fail closed. Use individual link operations. One wallet edit with five preview refreshes passed the emulator. Reread on foreground and invalidate UI state on account, membership, link and card changes. No rule can retract data already displayed.

Run node --test tests/firestore/identity.test.mjs tests/firestore/circles.test.mjs tests/firestore/cards.test.mjs with the demo-cardcircle emulator serving the root rules on 127.0.0.1:8787. Only local fixtures were used. The Phase 5 suite includes partial commit denial, owner-scoped queries, the tenth-slot race, invalid synthetic fields, edits, freeze, unfreeze, archive, unlink, multi-circle sharing, stale preview denial, revocation, member removal and circle archival.

## Task 5.5 - Manage a card
Open a single card or expand the stack and select one. Edit card reuses the finish preview and nickname validation. Save changes requires a difference. Freeze and unfreeze require confirmation. Frozen cards keep their edit controls and slot while reveal is unavailable. The owner must authenticate again to reveal after unfreezing.

## Task 5.6 - Circle sharing
Cards > Shared groups owner actions by circle. Link or unlink one card at a time after checking the confirmation. Resolve the internal owner code to a relationship-scoped display name above the artwork. Joined members have no reveal action. Returning to the foreground renews listeners. Refresh retries unavailable previews after access changes or an unfreeze.
Archive requires unlinking in Cards > Shared first. The owner reviews the nickname and ending, then authenticates. A final transaction checks all active circle slots, original card metadata, account and wallet slot before archiving and releasing the slot. Inactive circles do not block archive.
