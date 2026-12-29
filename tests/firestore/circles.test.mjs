// Local emulator only. No production project or credentials.
import test from 'node:test'
import assert from 'node:assert/strict'
import { code, commit, read, base, emulatorHeaders } from './emulator.mjs'

import { ok, denied, map, write, remove, person, group, circle, slot, capacity, member, invite, join, create, archive, issue, send, decision, seat, accept, change, exit, enroll, setup } from './circleFixtures.mjs'
test('creation requires a Google owner, valid data and all four linked writes', async () => {
  const c = group(await person())
  await denied(commit(null, create(c)))
  await denied(commit(c.owner.uid, create(c), 'password'))
  await denied(commit((await person()).uid, create(c)))
  for (const field of [{ slot: '6' }, { name: '   ' }, { id: 'short' }, { iconKey: '' }]) {
    await denied(commit(c.owner.uid, create({ ...c, ...field })))
  }
  for (let i = 0; i < 4; i++) {
    await denied(commit(c.owner.uid, create(c).filter((_, index) => index !== i)))
  }
  await ok(commit(c.owner.uid, create(c)))
  await denied(commit(c.owner.uid, [remove(slot(c))]))
  await denied(commit(c.owner.uid, [remove(circle(c))]))
  await denied(commit(c.owner.uid, [change(c, c.owner, 'revoked')]))
})

test('only one concurrent fifth circle wins and archive frees its slot', async () => {
  const owner = await person()
  for (const index of ['1','2','3','4']) await ok(commit(owner.uid, create(group(owner, index))))
  const choices = [group(owner, '5'), group(owner, '5')]
  const responses = await Promise.all(choices.map(c => commit(owner.uid, create(c))))
  assert.deepEqual(responses.map(r => r.status).sort(), [200, 403])
  const winner = choices[responses.findIndex(r => r.ok)]
  await denied(commit(owner.uid, [archive(winner)[0]]))
  await ok(commit(owner.uid, archive(winner)))
  await ok(commit(owner.uid, create(group(owner, '5'))))
  assert.equal((await ok(read(owner.uid, circle(winner)))).fields.status.stringValue, 'archived')
})

test('only the creator invites registered nonmembers and only the recipient accepts', async () => {
  const c = await setup(), p = await person(), stranger = await person()
  await denied(commit(p.uid, [issue(c, stranger)]))
  await denied(commit(c.owner.uid, [issue(c, c.owner)]))
  await denied(commit(c.owner.uid, [issue(c, { id: code() })]))
  await denied(commit(c.owner.uid, [issue({ ...c, name: 'Other' }, p)]))
  const issued = await send(c, p)
  await denied(read(p.uid, circle(c)))
  await denied(read(stranger.uid, invite(c, p)))
  await denied(commit(c.owner.uid, [issue(c, p)]))
  const writes = accept(c, p, issued)
  await denied(commit(stranger.uid, writes))
  for (let i = 0; i < 3; i++) await denied(commit(p.uid, writes.filter((_, n) => n !== i)))
  await ok(commit(p.uid, writes))
  await ok(read(p.uid, circle(c)))
  await denied(commit(p.uid, writes))
  await denied(commit(c.owner.uid, [issue(c, p)]))
})

// Privileged fixture writes only for backdating and future server-owned holds.
const seed = writes => ok(fetch(base + ':commit', {
  method: 'POST', redirect: 'error',
  headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
  body: JSON.stringify({ writes })
}))
function query(p, collectionId, fieldPath, status, circleId) {
  const structuredQuery = { from: [{ collectionId }] }
  if (fieldPath) structuredQuery.where = { fieldFilter: {
    field: { fieldPath }, op: 'EQUAL', value: { stringValue: p.id }
  } }
  if (status) structuredQuery.where = { compositeFilter: { op: 'AND', filters: [
    structuredQuery.where, { fieldFilter: {
      field: { fieldPath: 'status' }, op: 'EQUAL', value: { stringValue: status }
    } }
  ] } }
  if (circleId) {
    const filters = structuredQuery.where.compositeFilter?.filters ?? [structuredQuery.where]
    filters.push({ fieldFilter: {
      field: { fieldPath: 'circleId' }, op: 'EQUAL', value: { stringValue: circleId }
    } })
    structuredQuery.where = { compositeFilter: { op: 'AND', filters } }
  }
  return fetch(base + ':runQuery', {
    method: 'POST', redirect: 'error',
    headers: { ...emulatorHeaders(p.uid), 'Content-Type': 'application/json' },
    body: JSON.stringify({ structuredQuery })
  })
}

test('only creators see the roster and lists require scoped queries', async () => {
  const c = await setup(), p = await person(), q = await person()
  await enroll(c,p)
  await enroll(c,q)
  for (const path of [member(c,q), capacity(c), slot(c), invite(c,q)]) {
    await denied(read(p.uid,path))
    await ok(read(c.owner.uid,path))
  }
  await denied(commit(p.uid,[issue(c,await person())]))
  for (const [collection,field,caller] of [
    ['circles','creatorCode',c.owner], ['circleMembers','memberCode',p],
    ['circleMembers','creatorCode',c.owner], ['circleInvites','recipientCode',p]
  ]) {
    await denied(query(caller,collection))
    const rows = await ok(query(caller,collection,field))
    assert.ok(rows.some(row => row.document))
  }
})

test('cancel, decline, expiry and stale decisions are enforced', async () => {
  const c = await setup(), p = await person()
  const first = await send(c,p)
  const cancel = decision(c,p,first,'cancelled')
  await denied(commit(p.uid,[cancel]))
  await ok(commit(c.owner.uid,[cancel]))
  const second = await send(c,p)
  await denied(commit(p.uid,accept(c,p,first)))
  const decline = decision(c,p,second,'declined')
  await denied(commit(c.owner.uid,[decline]))
  await ok(commit(p.uid,[decline]))
  await send(c,p)
  const past = { timestampValue: new Date(Date.now()-7*86400000).toISOString() }
  await seed([write(invite(c,p),{issuedAt:past},null,['issuedAt'])])
  await denied(commit(p.uid,accept(c,p,past)))
  await enroll(c,p)
})

test('two invitations compete for seat ten and leaving frees it', async () => {
  const c = await setup()
  for (let n=0;n<8;n++) await enroll(c,await person())
  const people = [await person(),await person()]
  const writes = await Promise.all(people.map(async p => accept(c,p,await send(c,p))))
  const results = await Promise.all(people.map((p,i) => commit(p.uid,writes[i])))
  assert.deepEqual(results.map(r=>r.status).sort(),[200,403])
  const i = results.findIndex(r=>r.ok), winner = people[i], loser = people[1-i]
  await denied(commit(c.owner.uid,[issue(c,await person())]))
  await denied(commit(winner.uid,[change(c,winner,'left'),seat(c,loser,false)]))
  await ok(commit(winner.uid,exit(c,winner,'left')))
  await denied(read(winner.uid,circle(c)))
  await denied(commit(winner.uid,writes[i]))
  await ok(commit(loser.uid,writes[1-i]))
  await ok(commit(c.owner.uid,exit(c,loser,'removed')))
  await enroll(c,winner)
})

test('a hold blocks departure and archive while revocation takes effect immediately', async () => {
  const c = await setup(), p = await person(), q = await person()
  await enroll(c,p)
  const pending = await send(c,q)
  const path = 'settlementHolds/'+c.id
  const hold = write(path,{ members:map({[p.id]:{booleanValue:true}}) })
  await denied(commit(c.owner.uid,[hold]))
  await seed([hold])
  await denied(commit(p.uid,[remove(path)]))
  await denied(commit(c.owner.uid,archive(c)))
  await denied(commit(p.uid,exit(c,p,'left')))
  await ok(commit(c.owner.uid,[change(c,p,'revoked')]))
  await denied(read(p.uid,circle(c)))
  await denied(commit(c.owner.uid,exit(c,p,'removed')))
  await seed([remove(path)])
  await ok(commit(c.owner.uid,exit(c,p,'removed')))
  await enroll(c,p)
  await ok(commit(c.owner.uid,archive(c)))
  await denied(read(p.uid,circle(c)))
  await denied(commit(q.uid,accept(c,q,pending)))
})

test('recipient inbox returns only pending invitations and removes decided items', async () => {
  const p = await person(), other = await person(), a = await setup(), b = await setup()
  const first = await send(a,p), second = await send(b,p)
  await send(a,other)
  const inbox = async () => (await ok(query(p,'circleInvites','recipientCode','pending')))
    .filter(row => row.document).map(row => row.document.fields.circleId.stringValue).sort()
  assert.deepEqual(await inbox(), [a.id,b.id].sort())
  await ok(commit(p.uid,accept(a,p,first)))
  assert.deepEqual(await inbox(), [b.id])
  await ok(commit(p.uid,[decision(b,p,second,'declined')]))
  assert.deepEqual(await inbox(), [])
  await ok(read(p.uid,circle(a)))
  await denied(read(p.uid,circle(b)))
})

test('accepted seat appears in both active views without exposing other members', async () => {
  const c = await setup(), p = await person(), peer = await person()
  await enroll(c,peer)
  const members = async (who,field) => (await ok(query(who,'circleMembers',field,'active')))
    .filter(row => row.document).map(row => row.document.fields.memberCode.stringValue).sort()
  assert.deepEqual(await members(p,'memberCode'),[])
  await enroll(c,p)
  assert.deepEqual(await members(c.owner,'creatorCode'), [c.owner.id,peer.id,p.id].sort())
  assert.deepEqual(await members(p,'memberCode'),[p.id])
  await ok(read(p.uid,circle(c)))
  await ok(commit(c.owner.uid,[change(c,p,'revoked')]))
  assert.deepEqual(await members(p,'memberCode'),[])
})

test('active names are unique per creator across slots, edits and archives', async () => {
  const c = await setup()
  const other = group(c.owner,'2')
  const edit = (target,data) => write(circle(target),data,null,Object.keys(data))
  const duplicate = '  fRiEnDs 1  '
  await denied(commit(c.owner.uid,create({...other,name:duplicate})))
  await ok(commit(c.owner.uid,create(other)))
  await denied(commit(c.owner.uid,[edit(other,{name:duplicate})]))
  await denied(commit(c.owner.uid,[edit(other,{slot:'4'})]))
  await denied(commit(c.owner.uid,[edit(other,{creatorCode:code()})]))
  await denied(commit(c.owner.uid,[edit(other,{name:' '})]))
  await denied(commit(c.owner.uid,[edit(other,{description: {integerValue: 1}})]))
  await denied(commit(c.owner.uid,[edit(other,{iconKey:'../'})]))
  const outsider = await person()
  await enroll(c,outsider)
  await denied(commit(outsider.uid,[edit(c,{name:'Other'})]))
  await ok(commit(outsider.uid,create({...group(outsider),name:c.name})))
  await ok(commit(c.owner.uid,[edit(c,{name:'Trips',description:'Weekend',iconKey:'travel'})]))
  await ok(commit(c.owner.uid,[edit(other,{name:c.name})]))
  await ok(commit(c.owner.uid,archive(c)))
  await denied(commit(c.owner.uid,[edit(c,{name:'Archived'})]))
  await ok(commit(c.owner.uid,create({...group(c.owner),name:'trips'})))
})

test('same-name concurrent creations in different slots cannot both win', async () => {
  const owner = await person()
  const a = {...group(owner),name:'Family'}
  const b = {...group(owner,'2'),name:' FAMILY '}
  await denied(commit(owner.uid,[...create(a),...create(b)]))
  const results = await Promise.all([a,b].map(c=>commit(owner.uid,create(c))))
  assert.ok(results.every(r => [200,403,409].includes(r.status)))
  assert.ok(results.filter(r => r.ok).length <= 1)
  // Cross-slot lock contention may reject both commits. Retry sequentially in that case.
  if (!results.some(r => r.ok)) await ok(commit(owner.uid,create(a)))
  await denied(commit(owner.uid,create(results[1].ok ? a : b)))
  const rows = await ok(query(owner,'circles','creatorCode'))
  assert.equal(rows.filter(row => row.document).length,1)
})

test('legacy duplicates remain editable without permitting another duplicate', async () => {
  const c = await setup(), legacy = {...group(c.owner,'2'),name:c.name}
  await seed(create(legacy))
  await ok(commit(c.owner.uid,[write(circle(legacy),{description:'Saved'},null,['description'])]))
  await denied(commit(c.owner.uid,create({...group(c.owner,'3'),name:c.name})))
  for(const n of ['3','4','5']) await ok(commit(c.owner.uid,create(group(c.owner,n))))
  await ok(commit(c.owner.uid,[write(circle(legacy),{name:'Work'},null,['name'])]))
  await denied(commit(c.owner.uid,[write(circle(legacy),{name:'friends 5'},null,['name'])]))
})

test('management scopes roster and outstanding invitations to one circle', async () => {
  const c = await setup(), other = group(c.owner,'2'), guest = await person(), pending = await person()
  await ok(commit(c.owner.uid,create(other)))
  await enroll(c,guest)
  const sent = await send(c,pending)
  await send(other,pending)
  const rows = async (collection,status) => (await ok(query(c.owner,collection,'creatorCode',status,c.id)))
    .filter(row => row.document).map(row => row.document.fields)
  assert.equal((await rows('circleMembers')).length,2)
  assert.equal((await rows('circleInvites','pending')).length,1)
  await denied(commit(guest.uid,archive(c)))
  await denied(commit(guest.uid,[change(c,guest,'revoked')]))
  await denied(commit(guest.uid,exit(c,guest,'removed')))
  await ok(commit(c.owner.uid,[decision(c,pending,sent,'cancelled')]))
  assert.equal((await rows('circleInvites','pending')).length,0)
  await denied(commit(pending.uid,accept(c,pending,sent)))
  await ok(commit(c.owner.uid,[change(c,guest,'revoked')]))
  await denied(read(guest.uid,circle(c)))
  await ok(commit(c.owner.uid,exit(c,guest,'removed')))
  await ok(commit(c.owner.uid,archive(c)))
  await ok(read(c.owner.uid,circle(other)))
})
