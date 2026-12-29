// Test-only fixtures for the loopback demo project.
import { user, code, pair, commit, read, root, expectStatus } from './emulator.mjs'
const ok = request => expectStatus(request, 200)
const denied = request => expectStatus(request, 403)
const fields = values => Object.fromEntries(Object.entries(values).map(([k, v]) =>
  [k, typeof v === 'string' ? { stringValue: v } : v]))
const map = values => ({ mapValue: { fields: fields(values) } })
function write(path, data, timestamp, mask) {
  const item = { update: { name: root + '/' + path, fields: fields(data) } }
  if (timestamp) item.updateTransforms = [{ fieldPath: timestamp, setToServerValue: 'REQUEST_TIME' }]
  if (mask) item.updateMask = { fieldPaths: mask }
  return item
}
const remove = path => ({ delete: root + '/' + path })
async function person() {
  const uid = user(), id = code()
  await ok(commit(uid, pair(uid, id)))
  return { uid, id }
}
const group = (owner, slot = '1') => ({
  owner, slot, id: user().replaceAll('-', '').slice(0, 20), name: 'Friends ' + slot, iconKey: 'people'
})
const circle = c => 'circles/' + c.id
const slot = c => 'accountIds/' + c.owner.uid + '/circleSlots/' + c.slot
const capacity = c => 'circleCapacity/' + c.id
const member = (c, p) => 'circleMembers/' + c.id + '_' + p.id
const invite = (c, p) => 'circleInvites/' + c.id + '_' + p.id
const join = (c, p) => write(member(c, p), {
  memberCode: p.id, circleId: c.id, creatorCode: c.owner.id, status: 'active'
}, 'joinedAt')
const create = c => [
  write(circle(c), { name: c.name, creatorCode: c.owner.id, slot: c.slot,
    iconKey: c.iconKey, status: 'active' }, 'createdAt'),
  write(slot(c), { circleId: c.id }), join(c, c.owner), write(capacity(c), { seats: map({}) })
]
const archive = c => [
  write(circle(c), { status: 'archived' }, 'archivedAt', ['status']), remove(slot(c))
]
async function setup() {
  const c = group(await person())
  await ok(commit(c.owner.uid, create(c)))
  return c
}
const issue = (c, p) => write(invite(c, p), {
  circleId: c.id, creatorCode: c.owner.id, recipientCode: p.id,
  name: c.name, iconKey: c.iconKey, status: 'pending'
}, 'issuedAt')
async function send(c, p) {
  await ok(commit(c.owner.uid, [issue(c, p)]))
  return (await ok(read(p.uid, invite(c, p)))).fields.issuedAt
}
const decision = (c, p, issuedAt, status) => write(invite(c, p),
  { status, decisionFor: issuedAt }, 'decidedAt', ['status', 'decisionFor'])
const seat = (c, p, add) => write(capacity(c), {
  changedCode: p.id, seats: map(add ? { [p.id]: { booleanValue: true } } : {})
}, null, ['changedCode', 'seats.`' + p.id + '`'])
const accept = (c, p, issuedAt) => [
  decision(c, p, issuedAt, 'accepted'), join(c, p), seat(c, p, true)
]
const change = (c, p, status) => write(member(c, p), { status }, 'changedAt', ['status'])
const exit = (c, p, status) => [change(c, p, status), seat(c, p, false)]
async function enroll(c, p) {
  await ok(commit(p.uid, accept(c, p, await send(c, p))))
}

export { ok, denied, map, write, remove, person, group, circle, slot, capacity, member, invite, join, create, archive, issue, send, decision, seat, accept, change, exit, enroll, setup }
