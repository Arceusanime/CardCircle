// Test-only Firestore emulator fixtures. Never use a live project or real credentials.
// Start the emulator with firestore.rules on 127.0.0.1:8787, project demo-cardcircle.
// Run with node --test tests/firestore/identity.test.mjs
import test from 'node:test'
import assert from 'node:assert/strict'
import { user, code, doc, pair, commit, read, root, expectStatus } from './emulator.mjs'

test('Google user can create a pair and read only their own mapping', async () => {
  const uid = user(), id = code(), path = 'accountIds/' + uid
  await expectStatus(read(uid, path), 404)
  await expectStatus(commit(uid, pair(uid, id)), 200)
  const account = await expectStatus(read(uid, path), 200)
  assert.equal(account.fields.code.stringValue, id)
  for (const forbidden of [read(user(), path), read(null, path), read(uid, 'accountIds'),
    read(uid, 'reservedIds/' + id), read(uid, 'reservedIds')]) {
    await expectStatus(forbidden, 403)
  }
})

test('unauthenticated, password and cross-account claims are denied', async () => {
  const uid = user(), writes = pair(uid, code())
  await expectStatus(commit(null, writes), 403)
  await expectStatus(commit(uid, writes, 'password'), 403)
  await expectStatus(commit(user(), writes), 403)
})

test('partial, mismatched, malformed and extra-field writes fail atomically', async () => {
  const uid = user(), id = code(), [account, reservation] = pair(uid, id)
  for (const writes of [[account], [reservation], [account, pair(uid, code())[1]],
    [account, pair(user(), id)[1]], pair(uid, 'CC-abc12345'),
    [doc('accountIds/' + uid, { code: id, extra: 'denied' }), reservation],
    [account, doc('reservedIds/' + id, { uid, extra: 'denied' })],
    [doc('users/' + uid, { code: id })]]) {
    await expectStatus(commit(uid, writes), 403)
  }
  await expectStatus(commit(uid, [account, reservation]), 200)
})

test('existing mappings cannot be replaced, reused or deleted', async () => {
  const uid = user(), id = code(), writes = pair(uid, id)
  await expectStatus(commit(uid, writes), 200)
  await expectStatus(commit(uid, pair(uid, code())), 403)
  const other = user()
  await expectStatus(commit(other, pair(other, id)), 403)
  await expectStatus(read(other, 'accountIds/' + other), 404)
  for (const write of writes) {
    await expectStatus(commit(uid, [{ delete: write.update.name }]), 403)
  }
})

test('competing claims for one code have a single winner', async () => {
  const id = code()
  const responses = await Promise.all([user(), user()].map(uid => commit(uid, pair(uid, id))))
  assert.deepEqual(responses.map(response => response.status).sort(), [200, 403])
})

test('two devices on the same account cannot assign different IDs', async () => {
  const uid = user(), ids = [code(), code()]
  const responses = await Promise.all(ids.map(id => commit(uid, pair(uid, id))))
  const statuses = responses.map(response => response.status)
  assert.deepEqual([...statuses].sort(), [200, 403])
  const account = await expectStatus(read(uid, 'accountIds/' + uid), 200)
  assert.equal(account.fields.code.stringValue, ids[statuses.indexOf(200)])
  const other = user()
  await expectStatus(commit(other, pair(other, ids[statuses.indexOf(403)])), 200)
})

test('Google user can create, read and edit their own private display name', async () => {
  const uid = user(), path = 'users/' + uid
  await expectStatus(read(uid, path), 404)
  for (const displayName of ['Vikas N', 'ವಿಕಾಸ್', 'Ana María']) {
    await expectStatus(commit(uid, [doc(path, { displayName })]), 200)
    const profile = await expectStatus(read(uid, path), 200)
    assert.deepEqual(profile.fields, { displayName: { stringValue: displayName } })
  }
})

test('profiles reject cross-account access, anonymous access, listing and deletion', async () => {
  const uid = user(), other = user(), path = 'users/' + uid
  const profile = doc(path, { displayName: 'Test user' })
  await expectStatus(commit(null, [profile]), 403)
  await expectStatus(commit(uid, [profile], 'password'), 403)
  await expectStatus(commit(other, [profile]), 403)
  await expectStatus(commit(uid, [profile]), 200)
  await expectStatus(read(other, path), 403)
  await expectStatus(read(null, path), 403)
  await expectStatus(read(uid, 'users'), 403)
  await expectStatus(commit(other, [doc(path, { displayName: 'Changed' })]), 403)
  await expectStatus(commit(uid, [{ delete: profile.update.name }]), 403)
})

test('profiles reject invalid names and additional fields on creation and edit', async () => {
  const uid = user(), path = 'users/' + uid
  for (const displayName of ['', '   ', '\u00a0', 'A\nB', 'A\u202eB']) {
    await expectStatus(commit(uid, [doc(path, { displayName })]), 403)
  }
  const numeric = doc(path, {})
  numeric.update.fields.displayName = { integerValue: '42' }
  await expectStatus(commit(uid, [numeric]), 403)
  const name = { displayName: 'Test user' }
  await expectStatus(commit(uid, [doc(path, { ...name, uid })]), 403)
  await expectStatus(commit(uid, [doc(path, name)]), 200)
  for (const key of ['email', 'photoUrl', 'createdAt', 'cardCircleId', 'role']) {
    await expectStatus(commit(uid, [doc(path, { ...name, [key]: 'denied' })]), 403)
  }
})
