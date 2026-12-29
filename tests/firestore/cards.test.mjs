// Test-only, loopback Firestore emulator. These values cannot represent payment credentials.
import test from 'node:test'
import assert from 'node:assert/strict'
import { user, commit, read, base, emulatorHeaders } from './emulator.mjs'
import { ok, denied, write, remove, person, group, create, setup, enroll, change, exit, archive } from './circleFixtures.mjs'

const card = (owner, slot = '1') => ({
  owner, slot, id: user().replaceAll('-', '').slice(0,20),
  nickname: 'Family', finish: 'graphite', ending: '0042'
})
const wallet = c => 'walletCards/' + c.id
const details = c => 'demoDetails/' + c.id
const position = c => 'accountIds/' + c.owner.uid + '/cardSlots/' + c.slot
const preview = c => ({ ownerCode: c.owner.id, nickname: c.nickname, finish: c.finish, ending: c.ending })
const generate = c => [
  write(wallet(c), { ...preview(c), slot:c.slot, status:'active', limitPaise:{integerValue:'10000000'} }, 'createdAt'),
  write(position(c), { cardId:c.id }),
  write(details(c), { demoId:'DEMO-ABCD-EFGH-0042', demoExpiry:'SIM-05/32', demoCode:'SIM-TEST' })
]
const changeFields = (path, data) => write(path, data, null, Object.keys(data))
const status = (c, status) => write(wallet(c), { status }, status === 'frozen' ? 'frozenAt' : null, ['status'])
const retire = c => [write(wallet(c), {status:'archived'}, 'archivedAt', ['status']), remove(position(c))]
const send = (c, writes) => commit(c.owner.uid, writes)
const list = (p, path) => fetch(base+'/'+path, {redirect:'error',headers:emulatorHeaders(p.uid)})

test('wallet creation requires a Google owner, three paired writes and synthetic-only fields', async () => {
  const c = card(await person()), p = await person()
  await denied(commit(null,generate(c)))
  await denied(commit(c.owner.uid,generate(c),'password'))
  await denied(commit(p.uid,generate(c)))
  for (const i of [0,1,2]) await denied(send(c,generate(c).filter((_,n)=>n!==i)))
  for (const invalid of [{slot:'0'},{slot:'01'},{slot:'11'},{nickname:' '},{nickname:'1234567890123456'},
    {finish:'unknown'},{ending:'4444'},{ending:'00422'}]) await denied(send(c,generate({...c,...invalid})))
  for (const [index,key,value] of [[0,'pan','forbidden'],[1,'extra','bad'],[2,'demoId','1234567890123456'],
    [2,'demoExpiry','SIM-13/32'],[2,'demoCode','123'],[2,'cvv','forbidden']]) {
    const writes = generate(c)
    writes[index].update.fields[key] = {stringValue:value}
    await denied(send(c,writes))
  }
  await ok(send(c,generate(c)))
  for (const path of [wallet(c),position(c),details(c)]) {
    await ok(read(c.owner.uid,path))
    await denied(read(p.uid,path))
    await denied(read(null,path))
    await denied(send(c,[remove(path)]))
  }
  await denied(list(c.owner,'demoDetails'))
  await denied(list(p,'walletCards'))
  await denied(send(c,[changeFields(details(c),{demoCode:'SIM-DIFF'})]))
})

test('ten slots include frozen cards, archive releases one and never revives old details', async () => {
  const owner = await person()
  for(let n=1;n<10;n++) {
    const c = card(owner,String(n))
    await ok(send(c,generate(c)))
    if(n===1) await ok(send(c,[status(c,'frozen')]))
  }
  const choices = [card(owner,'10'),card(owner,'10')]
  const results = await Promise.all(choices.map(c=>send(c,generate(c))))
  assert.deepEqual(results.map(r=>r.status).sort(),[200,403])
  const c = choices[results.findIndex(r=>r.ok)]
  await denied(send(c,generate(card(owner,'11'))))
  await denied(send(c,generate(card(owner))))
  await denied(send(c,[retire(c)[0]]))
  await ok(send(c,[status(c,'frozen')]))
  await ok(send(c,retire(c)))
  await denied(send(c,[status(c,'active')]))
  await denied(read(owner.uid,details(c)))
  await ok(send(c,generate(card(owner,'10'))))
  await denied(read(owner.uid,details(c)))
})

test('only owner edits appearance and toggles freeze without replacing identity or ending', async () => {
  const c = card(await person()), p = await person()
  await ok(send(c,generate(c)))
  for(const finish of ['platinum','gold','rose_gold','midnight_blue','graphite'])
    await ok(send(c,[changeFields(wallet(c),{nickname:'Travel',finish})]))
  for(const data of [{ownerCode:p.id},{slot:'2'},{ending:'1111'},{status:'deleted'},{nickname:' '},{finish:'custom'}])
    await denied(send(c,[changeFields(wallet(c),data)]))
  await denied(commit(p.uid,[status(c,'frozen')]))
  await denied(commit(p.uid,retire(c)))
  await ok(send(c,[status(c,'frozen')]))
  await denied(read(c.owner.uid,details(c)))
  await ok(send(c,[status(c,'active')]))
  await ok(read(c.owner.uid,details(c)))
})

const links = g => 'circles/'+g.id+'/cardLinks'
const link = (g,c) => links(g)+'/'+c.id
const masked = (g,c) => 'circles/'+g.id+'/cardPreviews/'+c.id
const share = (g,c) => [write(link(g,c),{},'linkedAt'),write(masked(g,c),preview(c))]
const unlink = (g,c) => [remove(link(g,c)),remove(masked(g,c))]

test('only the creator can share their own active card, atomically and without extra fields', async () => {
  const g = await setup(), p = await person(), stranger = await person()
  await enroll(g,p)
  const c = card(g.owner), foreign = card(p)
  for(const item of [c,foreign]) await ok(send(item,generate(item)))
  await denied(send(c,share(g,foreign)))
  await denied(send(foreign,share(g,foreign)))
  await denied(send(foreign,share(g,c)))
  for(const part of share(g,c)) await denied(send(c,[part]))
  for(const [i,key,value] of [[0,'nickname','Bad'],[1,'demoId','secret'],[1,'ending','1000'],
      [1,'nickname','Other'],[1,'finish','gold'],[1,'ownerCode',p.id]]) {
    const writes = share(g,c)
    writes[i].update.fields[key] = {stringValue:value}
    await denied(send(c,writes))
  }
  await ok(send(c,share(g,c)))
  await denied(read(stranger.uid,masked(g,c)))
  await denied(read(null,masked(g,c)))
  await denied(list(stranger,links(g)))
  await denied(list(p,'circles/'+g.id+'/cardPreviews'))
  const directory = (await ok(list(p,links(g)))).documents
  assert.equal(directory.length,1)
  assert.deepEqual(Object.keys(directory[0].fields),['linkedAt'])
  assert.ok(directory[0].fields.linkedAt.timestampValue)
  const visible = (await ok(read(p.uid,masked(g,c)))).fields
  assert.deepEqual(Object.keys(visible).sort(),Object.keys(preview(c)).sort())
  for(const [key,value] of Object.entries(preview(c))) assert.equal(visible[key].stringValue,value)
  await denied(read(p.uid,details(c)))
  await denied(read(p.uid,wallet(c)))
  await denied(commit(p.uid,unlink(g,c)))
  await denied(commit(p.uid,[write(masked(g,c),preview(c))]))
  for(const part of unlink(g,c)) await denied(send(c,[part]))
})

test('freeze, edit, unfreeze, unlink and archive across two owned circles', async () => {
  const a = await setup(), b = group(a.owner,'2'), p = await person(), c = card(a.owner)
  await ok(send(c,create(b)))
  for (const g of [a,b]) await enroll(g,p)
  await ok(send(c,generate(c)))
  await ok(send(c,share(a,c)))
  await ok(send(c,[status(c,'frozen')]))
  await denied(send(c,share(b,c)))
  await denied(read(p.uid,masked(a,c)))
  await ok(send(c,[status(c,'active')]))
  await ok(read(p.uid,masked(a,c)))
  await ok(send(c,share(b,c)))
  await ok(send(c,[changeFields(wallet(c),{nickname:'Weekend'})]))
  await denied(read(p.uid,masked(a,c)))
  const edited = {...c,nickname:'Weekend',finish:'gold'}
  await ok(send(c,[changeFields(wallet(c),{finish:edited.finish}),
    ...[a,b].map(g=>write(masked(g,c),preview(edited)))]))
  for(const g of [a,b]) assert.equal((await ok(read(p.uid,masked(g,c)))).fields.nickname.stringValue,'Weekend')
  await ok(send(c,unlink(a,c)))
  await denied(read(p.uid,masked(a,c)))
  await ok(read(p.uid,masked(b,c)))
  await denied(send(c,retire(c)))
  await ok(send(c,unlink(b,c)))
  await ok(send(c,retire(c)))
  await denied(read(p.uid,masked(b,c)))
  await denied(send(c,share(a,edited)))
  await ok(send(c,generate(card(a.owner))))
  await denied(read(p.uid,masked(b,c)))
})

test('loss of membership and circle archival block both discovery and preview reads', async () => {
  const g = await setup(), c = card(g.owner), p = await person(), q = await person(), r = await person()
  await ok(send(c,generate(c)))
  await ok(send(c,share(g,c)))
  await denied(read(p.uid,masked(g,c)))
  for (const member of [p,q,r]) await enroll(g,member)
  await ok(send(c,[change(g,p,'revoked')]))
  await ok(send(c,exit(g,q,'removed')))
  for (const member of [p,q]) {
    await denied(list(member,links(g)))
    await denied(read(member.uid,masked(g,c)))
  }
  await ok(read(r.uid,masked(g,c)))
  await ok(send(c,archive(g)))
  await denied(list(r,links(g)))
  await denied(read(r.uid,masked(g,c)))
  await ok(read(g.owner.uid,details(c)))
})

test('owner wallet query and simultaneous preview refresh across all five circles', async () => {
  const owner = await person(), p = await person(), c = card(owner)
  const circles = Array.from({length:5},(_,i)=>group(owner,String(i+1)))
  await ok(send(c,generate(c)))
  const query = caller => fetch(base+':runQuery', {
    method:'POST', redirect:'error',
    headers: {...emulatorHeaders(caller.uid),'Content-Type':'application/json'},
    body:JSON.stringify({structuredQuery:{from:[{collectionId:'walletCards'}],where:{
      fieldFilter:{field:{fieldPath:'ownerCode'},op:'EQUAL',value:{stringValue:owner.id}}
    }}})
  })
  const rows = await ok(query(owner))
  assert.equal(rows.filter(r=>r.document).length,1)
  await denied(query(p))
  for (const g of circles) {
    await ok(send(c,create(g)))
    await ok(send(c,share(g,c)))
  }
  const edited = {...c,finish:'gold'}
  await ok(send(c,[changeFields(wallet(c),{finish:'gold'}),
    ...circles.map(g=>write(masked(g,c),preview(edited)))]))
  for (const g of circles)
    assert.equal((await ok(read(owner.uid,masked(g,c)))).fields.finish.stringValue,'gold')
})

test('Android wallet listener includes active and frozen cards but excludes archived cards', async () => {
  const owner = await person(), guest = await person()
  const [active,frozen,archived] = ['1','2','3'].map(slot => card(owner,slot))
  for (const c of [active,frozen,archived]) await ok(send(c,generate(c)))
  await ok(send(frozen,[status(frozen,'frozen')]))
  await ok(send(archived,retire(archived)))
  const structuredQuery = {
    from:[{collectionId:'walletCards'}],
    where:{compositeFilter:{op:'AND',filters:[
      {fieldFilter:{field:{fieldPath:'ownerCode'},op:'EQUAL',value:{stringValue:owner.id}}},
      {fieldFilter:{field:{fieldPath:'status'},op:'IN',
        value:{arrayValue:{values:[{stringValue:'active'},{stringValue:'frozen'}]}}}}
    ]}}
  }
  const fetchWallet = p => fetch(base+':runQuery', {
    method:'POST', redirect:'error',
    headers:{...emulatorHeaders(p.uid),'Content-Type':'application/json'},
    body:JSON.stringify({structuredQuery})
  })
  const rows = await ok(fetchWallet(owner))
  assert.deepEqual(rows.filter(r=>r.document).map(r=>r.document.fields.status.stringValue).sort(),['active','frozen'])
  await denied(fetchWallet(guest))
})

test('display names use current membership or a live invitation, never a stale scope', async () => {
  const {send: invite, decision} = await import('./circleFixtures.mjs')
  const g = await setup(), a = g.owner, b = await person(), stranger = await person()
  const path = p => 'displayNames/'+p.id
  const scope = (p,t) => write('accountIds/'+p.uid+'/nameScopes/'+t.id,{circle:g.id})
  for(const p of [a,b]) {
    await ok(commit(p.uid,[write('users/'+p.uid,{displayName:'Test'}),write(path(p),{displayName:'Test'})]))
    await denied(commit(p.uid,[write(path(p),{displayName:'Different'})]))
    await denied(commit(p.uid,[write(path(p),{displayName:'Test',email:'private'})]))
  }
  await denied(list(a,'displayNames'))
  await denied(read(b.uid,path(a)))
  await denied(commit(stranger.uid,[scope(stranger,a)]))
  const issued = await invite(g,b)
  await ok(commit(b.uid,[scope(b,a)]))
  await ok(commit(a.uid,[scope(a,b)]))
  await ok(read(b.uid,path(a)))
  await ok(read(a.uid,path(b)))
  await denied(read(b.uid,'users/'+a.uid))
  await ok(commit(b.uid,[decision(g,b,issued,'declined')]))
  await denied(read(b.uid,path(a)))
  await denied(read(a.uid,path(b)))
  await enroll(g,b)
  await ok(read(b.uid,path(a)))
  await ok(commit(a.uid,exit(g,b,'removed')))
  await denied(read(b.uid,path(a)))
})

test('archive cannot release another card slot or replay against a replacement', async () => {
  const owner = await person()
  const a = card(owner, '1'), b = card(owner, '2')
  await ok(send(a,generate(a)))
  await ok(send(b,generate(b)))
  await denied(send(a,[retire(a)[0],remove(position(b))]))
  await denied(send(a,[remove(position(a))]))
  await ok(read(owner.uid,details(a)))
  await ok(send(a,retire(a)))
  const replacement = card(owner,'1')
  await ok(send(replacement,generate(replacement)))
  await denied(send(a,retire(a)))
  await ok(read(owner.uid,details(replacement)))
  await ok(read(owner.uid,details(b)))
})

test('archiving requires prior unlink in every active slot, even when frozen', async () => {
  const owner = await person(), c = card(owner)
  const groups = Array.from({length:5}, (_, i) => group(owner,String(i+1)))
  await ok(send(c,generate(c)))
  for (const g of groups) await ok(send(c,create(g)))
  for (const g of groups) {
    await ok(send(c,share(g,c)))
    await denied(send(c,retire(c)))
    await denied(send(c,[...unlink(g,c),...retire(c)]))
    await ok(send(c,[status(c,'frozen')]))
    await denied(send(c,retire(c)))
    await ok(send(c,unlink(g,c)))
    await ok(send(c,[status(c,'active')]))
  }
  await ok(send(c,retire(c)))
})

test('archived circles cannot permanently block wallet cleanup',async()=>{
  const g=await setup(), c=card(g.owner)
  await ok(send(c,generate(c)))
  await ok(send(c,share(g,c)))
  await ok(send(c,archive(g)))
  await ok(send(c,retire(c)))
})

test('freeze and relink require fresh timestamps and unfreeze preserves the freeze boundary', async () => {
  const g = await setup(), c = card(g.owner)
  await ok(send(c,generate(c)))
  const fields = async () => (await ok(read(g.owner.uid,wallet(c)))).fields
  await denied(send(c,[changeFields(wallet(c),{status:'frozen'})]))
  await denied(send(c,[changeFields(wallet(c),{status:'frozen',frozenAt:'fake'})]))
  await ok(send(c,[status(c,'frozen')]))
  const stamp = (await fields()).frozenAt.timestampValue
  assert.ok(stamp)
  await denied(send(c,[write(wallet(c),{status:'active'},null,['status','frozenAt'])]))
  await ok(send(c,[status(c,'active')]))
  assert.equal((await fields()).frozenAt.timestampValue,stamp)
  await denied(send(c,[write(link(g,c),{}),share(g,c)[1]]))
  await ok(send(c,share(g,c)))
  const first = (await ok(read(g.owner.uid,link(g,c)))).fields
  await ok(send(c,unlink(g,c)))
  const replay = write(link(g,c),{})
  replay.update.fields = first
  await denied(send(c,[replay,share(g,c)[1]]))
  await ok(send(c,share(g,c)))
})

const dayMs = 86400000, offsetMs = 19800000
const midnight = days => ({ timestampValue: new Date(
  (Math.floor((Date.now()+offsetMs)/dayMs)+days)*dayMs-offsetMs).toISOString() })
async function accessFixture() {
  const g = await setup(), p = await person(), c = card(g.owner)
  await enroll(g,p)
  await ok(send(c,generate(c)))
  await ok(send(c,share(g,c)))
  const head = 'accessHeads/'+c.id+'_'+p.id
  function request(overrides={},memberUser=p,circleName=g.name) {
    const id = user().replaceAll('-','').slice(0,20), path = 'accessRequests/'+id
    const writes = [write(path,{cardId:c.id,circleId:g.id,memberCode:memberUser.id,ownerCode:g.owner.id,
      amountPaise:{integerValue:'1'},reason:'Travel',returnAt:midnight(2),status:'pending',
      ...overrides},'issuedAt'),write('accessHeads/'+c.id+'_'+memberUser.id,{requestId:id})]
    function notice(status) {
      const memberAction=['pending','cancelled'].includes(status)
      const recipient=memberAction?g.owner.id:memberUser.id
      const kind='access_'+status
      return write('notifications/'+recipient+'/items/'+id+'_'+kind,{
        kind,requestId:id,circleId:writes[0].update.fields.circleId.stringValue,
        cardId:c.id,name:circleName,actorCode:memberAction?memberUser.id:g.owner.id
      },'createdAt')
    }
    writes.push(notice('pending'))
    function decision(status,amount=Number(writes[0].update.fields.amountPaise.integerValue)) {
      if(!['approved','revoked','released'].includes(status))
        return [write(path,{status},'decidedAt',['status']),notice(status)]
      const approve=status==='approved'
      const stamp=approve?'decidedAt':status==='revoked'?'revokedAt':'releasedAt'
      const ledger=changeFields(wallet(c),{reservationId:id})
      ledger.updateTransforms=[{fieldPath:'reservedPaise',increment:{integerValue:String(approve?amount:-amount)}}]
      return [write(path,{status,held:{booleanValue:approve}},stamp,['status','held']),ledger,
        ...(status==='released'?[]:[notice(status)])]
    }
    const act = (who,status) => commit(who.uid,decision(status))
    return {path,writes,decision,act,submit:()=>commit(memberUser.uid,writes)}
  }
  return {g,p,c,head,request}
}

test('only an eligible member can create an atomic, valid pending request',async()=>{
  const {g,p,c,request,head}=await accessFixture()
  const other=await person()
  for(const patch of [{amountPaise:{integerValue:'0'}},{amountPaise:{integerValue:'10000001'}},
    {amountPaise:{doubleValue:1.5}},{reason:'   '},{reason:'x'.repeat(201)},
    {returnAt:midnight(0)},{returnAt:midnight(91)},{status:'approved'},
    {ownerCode:other.id},{memberCode:other.id},{extra:'field'}]) await denied(request(patch).submit())
  const r=request({returnAt:midnight(90),amountPaise:{integerValue:'10000000'},reason:'x'.repeat(200)})
  for(const part of r.writes) await denied(commit(p.uid,[part]))
  await denied(commit(other.uid,r.writes))
  await ok(r.submit())
  await ok(read(g.owner.uid,r.path))
  await denied(read(other.uid,r.path))
  await denied(read(other.uid,head))
  assert.equal((await ok(read(p.uid,head))).fields.requestId.stringValue,r.path.split("/")[1])
  await denied(commit(p.uid,[remove(head)]))
  await denied(read(p.uid,details(c)))
  await denied(r.act(p,'approved'))
  await denied(r.act(other,'approved'))
  await denied(send(c,[changeFields(r.path,{reason:'altered'})]))
  await ok(r.act(p,'cancelled'))
  await denied(r.act(g.owner,'approved'))
  const next=request()
  await ok(next.submit())
  await ok(next.act(g.owner,'rejected'))
  await denied(read(p.uid,details(c)))
})

test('one live request across circles, owner approval, immediate revoke and immutable history',async()=>{
  const {g,p,c,request}=await accessFixture(), b=group(g.owner,'2')
  await ok(send(c,create(b)))
  await enroll(b,p)
  await ok(send(c,share(b,c)))
  const r=request(), next=request({circleId:b.id},p,b.name)
  await ok(r.submit())
  await denied(next.submit())
  await ok(r.act(g.owner,'approved'))
  await denied(next.submit())
  await ok(read(p.uid,details(c)))
  await denied(read((await person()).uid,details(c)))
  await denied(r.act(g.owner,'approved'))
  await denied(r.act(p,'revoked'))
  await ok(r.act(g.owner,'revoked'))
  await denied(read(p.uid,details(c)))
  await ok(next.submit())
  assert.equal((await ok(read(p.uid,r.path))).fields.status.stringValue,'revoked')
})

for(const event of ['freeze','unlink','removal']) test(event+' permanently invalidates access',async()=>{
  const {g,p,c,request}=await accessFixture(), r=request()
  await ok(r.submit())
  await ok(r.act(g.owner,'approved'))
  await ok(read(p.uid,details(c)))
  if(event==='freeze') await ok(send(c,[status(c,'frozen')]))
  if(event==='unlink') await ok(send(c,unlink(g,c)))
  if(event==='removal') await ok(send(c,exit(g,p,'removed')))
  await denied(read(p.uid,details(c)))
  if(event==='freeze') await ok(send(c,[status(c,'active')]))
  if(event==='unlink') await ok(send(c,share(g,c)))
  if(event==='removal') await enroll(g,p)
  await denied(read(p.uid,details(c)))
  await ok(request().submit())
  await ok(r.act(g.owner,'released'))
  await denied(r.act(g.owner,'released'))
})

test('expired requests cannot be approved and expired approvals cannot reveal',async()=>{
  if(!base.startsWith('http://127.0.0.1:8787/')) throw Error('Loopback only')
  const {g,p,c,request}=await accessFixture()
  for(const approved of [false,true]){
    const r=request()
    await ok(r.submit())
    if(approved) await ok(r.act(g.owner,'approved'))
    const key=approved?'decidedAt':'issuedAt'
    const patch=write(r.path,{[key]:{timestampValue:new Date(Date.now()-dayMs-1000).toISOString()}},null,[key])
    await ok(fetch(base+':commit',{method:'POST',redirect:'error',
      headers:{Authorization:'Bearer owner','Content-Type':'application/json'},body:JSON.stringify({writes:[patch]})}))
    await denied(r.act(g.owner,'approved'))
    await denied(read(p.uid,details(c)))
    if(approved) await ok(r.act(g.owner,'released'))
  }
  await ok(request().submit())
})

test('racing submissions have one winner and a subsequent freeze retires it',async()=>{
  const {g,c,request}=await accessFixture()
  const contenders=[request(),request()]
  const results=await Promise.all(contenders.map(r=>r.submit()))
  const winners=contenders.filter((_,i)=>results[i].ok)
  assert.equal(winners.length,1)
  await ok(send(c,[status(c,'frozen')]))
  await ok(send(c,[status(c,'active')]))
  await denied(winners[0].act(g.owner,'approved'))
  await ok(request().submit())
})

test('only the owner sets a positive limit and approval checks it again',async()=>{
  const {c,p,g,request}=await accessFixture()
  const setLimit = n => changeFields(wallet(c),{limitPaise:{integerValue:String(n)}})
  await denied(commit(p.uid,[setLimit(1)]))
  await denied(send(c,[setLimit(0)]))
  await denied(send(c,[changeFields(wallet(c),{limitPaise:{doubleValue:1.5}})]))
  await ok(send(c,[setLimit(50)]))
  await denied(request({amountPaise:{integerValue:'51'}}).submit())
  const r=request({amountPaise:{integerValue:'50'}})
  await ok(r.submit())
  await ok(send(c,[setLimit(49)]))
  await denied(r.act(g.owner,'approved'))
  await ok(r.act(g.owner,'rejected'))
})

test('legacy cards require explicit limit setup before requests',async()=>{
  const {c,request}=await accessFixture()
  const missing=generate(card(c.owner,'2'))
  delete missing[0].update.fields.limitPaise
  await denied(send(c,missing))
  if(!base.startsWith('http://127.0.0.1:8787/')) throw Error('Loopback only')
  const legacy=write(wallet(c),{},null,['limitPaise'])
  await ok(fetch(base+':commit',{method:'POST',redirect:'error',
    headers:{Authorization:'Bearer owner','Content-Type':'application/json'},body:JSON.stringify({writes:[legacy]})}))
  await denied(request().submit())
  await ok(send(c,[changeFields(wallet(c),{limitPaise:{integerValue:'1'}})]))
  await ok(request().submit())
})

test('reservations require matched amounts, cannot be erased or released twice',async()=>{
  const {g,c,request}=await accessFixture()
  const r=request({amountPaise:{integerValue:'800'}})
  await ok(r.submit())
  for(const op of r.decision('approved')) await denied(send(c,[op]))
  await denied(send(c,r.decision('approved',799)))
  await ok(r.act(g.owner,'approved'))
  await denied(send(c,[changeFields(wallet(c),{reservedPaise:{integerValue:'0'}})]))
  await denied(send(c,[changeFields(wallet(c),{limitPaise:{integerValue:'799'}})]))
  await ok(send(c,[changeFields(wallet(c),{limitPaise:{integerValue:'800'}})]))
  await denied(r.act(g.owner,'released'))
  await denied(send(c,r.decision('revoked',799)))
  await ok(r.act(g.owner,'revoked'))
  await denied(r.act(g.owner,'revoked'))
  await ok(send(c,[changeFields(wallet(c),{limitPaise:{integerValue:'1'}})]))
})

test('pending requests across circles share one limit and concurrent approvals cannot overspend',async()=>{
  const {g,c,request}=await accessFixture(), q=await person(), b=group(g.owner,'2')
  await ok(send(c,create(b)))
  await enroll(b,q)
  await ok(send(c,share(b,c)))
  await ok(send(c,[changeFields(wallet(c),{limitPaise:{integerValue:'100'}})]))
  const terms={amountPaise:{integerValue:'60'}}
  const rs=[request(terms),request({...terms,circleId:b.id},q,b.name)]
  for(const r of rs) await ok(r.submit())
  const results=await Promise.all(rs.map(r=>r.act(g.owner,'approved')))
  assert.equal(results.filter(r=>r.ok).length,1)
  const winner=results.findIndex(r=>r.ok)
  const held=async()=>Number((await ok(read(g.owner.uid,wallet(c)))).fields.reservedPaise.integerValue)
  assert.equal(await held(),60)
  await denied(rs[1-winner].act(g.owner,'approved'))
  await ok(rs[winner].act(g.owner,'revoked'))
  assert.equal(await held(),0)
  await ok(rs[1-winner].act(g.owner,'approved'))
  assert.equal(await held(),60)
})

test('shared availability must match the post-approval wallet without exposing private fields',async()=>{
  const {c,g,request,p}=await accessFixture()
  const r=request({amountPaise:{integerValue:'25'}})
  const show=n=>write(masked(g,c),{...preview(c),availablePaise:{integerValue:String(n)}})
  await ok(r.submit())
  await denied(send(c,[...r.decision('approved'),show(10000000)]))
  await ok(send(c,[...r.decision('approved'),show(9999975)]))
  const fields=(await ok(read(p.uid,masked(g,c)))).fields
  assert.equal(fields.availablePaise.integerValue,'9999975')
  assert.equal(fields.reservedPaise,undefined)
  assert.equal(fields.limitPaise,undefined)
  await denied(read(p.uid,wallet(c)))
  await ok(send(c,[...r.decision('revoked'),show(10000000)]))
})

test('owner cleanup query and one atomic release refresh five linked previews',async()=>{
  const {c,g,p,request}=await accessFixture()
  const circles=[g]
  for(let i=2;i<=5;i++){
    const b=group(g.owner,String(i))
    await ok(send(c,create(b)))
    await ok(send(c,share(b,c)))
    circles.push(b)
  }
  const field=(fieldPath,value)=>({fieldFilter:{field:{fieldPath},op:'EQUAL',value}})
  const query=who=>fetch(base+':runQuery',{method:'POST',redirect:'error',
    headers:{...emulatorHeaders(who.uid),'Content-Type':'application/json'},
    body:JSON.stringify({structuredQuery:{from:[{collectionId:'accessRequests'}],
      where:{compositeFilter:{op:'AND',filters:[field('ownerCode',{stringValue:g.owner.id}),
        field('held',{booleanValue:true})]}}}})})
  const r=request()
  await ok(r.submit())
  const previews=n=>circles.map(b=>changeFields(masked(b,c),{availablePaise:{integerValue:String(n)}}))
  await ok(send(c,[...r.decision('approved'),...previews(9999999)]))
  assert.equal((await ok(query(g.owner))).filter(row=>row.document).length,1)
  await denied(query(p))
  await denied(send(c,[...r.decision('released'),...previews(10000000)]))
  await ok(send(c,[status(c,'frozen')]))
  const release=[...r.decision('released'),...previews(10000000)]
  await ok(send(c,release))
  await denied(send(c,release))
  assert.equal((await ok(query(g.owner))).filter(row=>row.document).length,0)
  await ok(send(c,[status(c,'active')]))
  for(const b of circles)
    assert.equal((await ok(read(g.owner.uid,masked(b,c)))).fields.availablePaise.integerValue,'10000000')
})


test('request and owner inbox item must commit together, without forgery or replay',async()=>{
  const {g,c,p,request}=await accessFixture(), r=request()
  const [record,head,notice]=r.writes
  await denied(commit(p.uid,[record,head]))
  await denied(commit(p.uid,[notice]))
  const altered=structuredClone(notice)
  altered.update.fields.name.stringValue='Unrelated'
  await denied(commit(p.uid,[record,head,altered]))
  await ok(r.submit())
  const path=notice.update.name.split('/documents/')[1]
  const fields=(await ok(read(g.owner.uid,path))).fields
  assert.equal(fields.kind.stringValue,'access_pending')
  assert.equal(fields.readAt,undefined)
  assert.equal(fields.reason,undefined)
  await denied(read(p.uid,path))
  await denied(commit(p.uid,[notice]))
  await denied(send(c,r.decision('approved').slice(0,2)))
  await ok(r.act(g.owner,'approved'))
  const reply=r.decision('approved')[2].update.name.split('/documents/')[1]
  assert.equal((await ok(read(p.uid,reply))).fields.kind.stringValue,'access_approved')
})

test('Android request history requires a participant-scoped query in each direction',async()=>{
  const {c,g,p,request}=await accessFixture(), other=await person()
  await enroll(g,other)
  await ok(read(p.uid,'circles/'+g.id))
  await ok(read(p.uid,masked(g,c)))
  const r=request()
  await ok(r.submit())
  const query=(actor,fieldPath,code)=>fetch(base+':runQuery',{method:'POST',redirect:'error',
    headers:{...emulatorHeaders(actor.uid),'Content-Type':'application/json'},
    body:JSON.stringify({structuredQuery:{from:[{collectionId:'accessRequests'}],
      where:{fieldFilter:{field:{fieldPath},op:'EQUAL',value:{stringValue:code}}}}})})
  for(const [actor,key] of [[p,'memberCode'],[g.owner,'ownerCode']]){
    const rows=await ok(query(actor,key,actor.id))
    assert.equal(rows.filter(row=>row.document).length,1)
    await denied(query(other,key,actor.id))
  }
})

async function spendingFixture() {
  const f=await accessFixture()
  const {g,p,c,request}=f
  const grant=request({amountPaise:{integerValue:'10000'}})
  await ok(grant.submit())
  await ok(grant.act(g.owner,'approved'))
  const grantId=grant.path.split('/')[1]
  function payment(amount=4500,merchant='Book shop',type='payment') {
    const id=user().replaceAll('-','').slice(0,20),path='transactions/'+id
    const notice=status=>{
      const initial=status==='pending', kind=type+'_'+status
      return write('notifications/'+(initial?g.owner.id:p.id)+'/items/'+id+'_'+kind,
        {kind,transactionId:id,actorCode:initial?p.id:g.owner.id,circleId:g.id,cardId:c.id,name:g.name},'createdAt')
    }
    const writes=[write(path,{type,grantId,ownerCode:g.owner.id,memberCode:p.id,
      amountPaise:{integerValue:String(amount)},...(type==='payment'?{merchant}:{}),status:'pending'},'createdAt'),
      ...(type==='payment'?[write('paymentHeads/'+grantId,{paymentId:id})]:[]),notice('pending')]
    const decide=status=>[write(path,{status},'decidedAt',['status']),notice(status)]
    return {id,path,writes,decide,submit:()=>commit(p.uid,writes)}
  }
  return {...f,grant,grantId,payment}
}

// Local emulator only. Set timestamps in the past for exact policy boundaries.
async function ageDocument(path,key,age,now=Date.now()) {
  if(!base.startsWith('http://127.0.0.1:8787/')) throw Error('Loopback only')
  const patch=changeFields(path,{[key]:{timestampValue:new Date(now-age).toISOString()}})
  await ok(fetch(base+':commit',{method:'POST',redirect:'error',
    headers:{Authorization:'Bearer owner','Content-Type':'application/json'},body:JSON.stringify({writes:[patch]})}))
}

test('only the member can submit exact pending payment terms with a matching owner event',async()=>{
  const {g,p,c,payment}=await spendingFixture(), other=await person()
  const t=payment()
  for(const bad of [payment(0),payment(10001),payment(1,' '),payment(1,' X')]) await denied(bad.submit())
  for(const omit of [0,1,2]) await denied(commit(p.uid,t.writes.filter((_,i)=>i!==omit)))
  await denied(send(c,t.writes))
  await denied(commit(other.uid,t.writes))
  await ok(t.submit())
  await denied(read(other.uid,t.path))
  await ok(read(g.owner.uid,t.path))
  await ok(read(p.uid,t.path))
  await denied(commit(p.uid,[changeFields(t.path,{merchant:'Different'})]))
  await denied(commit(p.uid,t.decide('rejected')))
  await denied(send(c,t.decide('approved')))
  await denied(send(c,t.decide('rejected').slice(0,1)))
  await ok(send(c,t.decide('rejected')))
  await denied(send(c,t.decide('rejected')))
  await ok(payment().submit())
})

test('one pending payment per grant survives concurrent writes and expires after five minutes',async()=>{
  const {payment,c}=await spendingFixture()
  const attempts=[payment(),payment()]
  const responses=await Promise.all(attempts.map(t=>t.submit()))
  assert.equal(responses.filter(r=>r.ok).length,1)
  const first=attempts[responses.findIndex(r=>r.ok)]
  await denied(payment().submit())
  await ageDocument(first.path,'createdAt',301000)
  await denied(send(c,first.decide('rejected')))
  await ok(payment().submit())
  await denied(send(c,first.decide('rejected')))
})

test('payment window cannot outlive grant expiry or a card freeze',async()=>{
  const {payment,grant,c}=await spendingFixture(), t=payment()
  await ok(t.submit())
  await ageDocument(grant.path,'decidedAt',dayMs+1000)
  await denied(send(c,t.decide('rejected')))
  const second=await spendingFixture()
  await ok(send(second.c,[status(second.c,'frozen')]))
  await denied(second.payment().submit())
})


const integer = n=>({integerValue:String(n)})
const pairKey = f=>'debtPairs/'+f.p.id+'_'+f.g.owner.id
const settlement = f=>'settlementHolds/'+f.g.id
function posting(f,t,spent,repaid,reserved,cross=false){
  const {c,g,p,grant,grantId}=f
  const payment=t.writes[0].update.fields.type.stringValue==='payment'
  const pointers={transactionId:t.id,grantId}
  const outstanding=spent-repaid
  const result=[...t.decide('approved'),
    changeFields(grant.path,{transactionId:t.id,...(payment?{spentPaise:integer(spent)}:{repaidPaise:integer(repaid)})}),
    changeFields(wallet(c),{...pointers,reservedPaise:integer(reserved),outstandingPaise:integer(outstanding)})]
  if(cross){
    const due=grant.writes[0].update.fields.returnAt
    result.push(write(settlement(f),{...pointers,members:{mapValue:{fields:payment?{[p.id]:integer(1)}:{}}}}),
      write(pairKey(f),{...pointers,index:integer(0),dues:{arrayValue:{values:payment?[due]:[]}}}))
  }
  return result
}

test('a purchase requires an exact owner posting across grant, wallet, holds and notification',async()=>{
  const f=await spendingFixture(), {c,p,g,payment}=f
  const t=payment()
  await ok(t.submit())
  const writes=posting(f,t,4500,0,5500,true)
  for(let i=0;i<writes.length;i++) await denied(send(c,writes.filter((_,j)=>i!==j)))
  await denied(commit(p.uid,writes))
  await denied(send(c,posting(f,t,4400,0,5600,true)))
  await denied(send(c,posting(f,t,4500,0,6000,true)))
  await ok(send(c,writes))
  await denied(send(c,writes))
  await denied(send(c,exit(g,p,'removed')))
  await denied(commit(p.uid,exit(g,p,'left')))
  await denied(send(c,archive(g)))
  await denied(send(c,[changeFields(wallet(c),{limitPaise:integer(9999)})]))
  await denied(payment(5501).submit())
  await denied(read((await person()).uid,pairKey(f)))
  await ok(read(p.uid,pairKey(f)))
  await ok(read(g.owner.uid,settlement(f)))
})

test('multiple payments, revocation and confirmed partial repayments preserve outstanding debt',async()=>{
  const f=await spendingFixture(), {c,g,p,grant,payment}=f
  const first=payment(3000),second=payment(2000)
  await ok(first.submit())
  await ok(send(c,posting(f,first,3000,0,7000,true)))
  await ok(second.submit())
  await ok(send(c,posting(f,second,5000,0,5000)))
  await denied(grant.act(g.owner,'revoked'))
  await ok(send(c,grant.decision('revoked',5000)))
  await denied(payment(1).submit())
  await denied(payment(5001,'','repayment').submit())
  const partial=payment(2000,'','repayment')
  await ok(partial.submit())
  await denied(commit(p.uid,posting(f,partial,5000,2000,0)))
  await ok(send(c,posting(f,partial,5000,2000,0)))
  await denied(send(c,exit(g,p,'removed')))
  await denied(payment(3001,'','repayment').submit())
  const rest=payment(3000,'','repayment')
  await ok(rest.submit())
  await denied(send(c,posting(f,rest,5000,5000,0)))
  await ok(send(c,posting(f,rest,5000,5000,0,true)))
  await ok(send(c,exit(g,p,'removed')))
  const fields=(await ok(read(g.owner.uid,wallet(c)))).fields
  assert.equal(fields.reservedPaise.integerValue,'0')
  assert.equal(fields.outstandingPaise.integerValue,'0')
})


test('an overdue grant blocks only this member-owner pair across circles until settlement',async()=>{
  const f=await spendingFixture(), {g,c,p,grant,request,payment}=f
  const second=group(g.owner,'2'), other=await person()
  await ok(send(c,create(second)))
  await enroll(second,p)
  await enroll(second,other)
  await ok(send(c,share(second,c)))
  // Test-only past due date, representing approval near the end of the return day.
  const due=midnight(-1)
  await ageDocument(grant.path,'returnAt',0,Date.parse(due.timestampValue))
  grant.writes[0].update.fields.returnAt=due
  const purchase=payment()
  await ok(purchase.submit())
  await ok(send(c,posting(f,purchase,4500,0,5500,true)))
  await ok(send(c,grant.decision('revoked',5500)))
  const next=request({circleId:second.id},p,second.name)
  await denied(next.submit())
  await ok(request({circleId:second.id},other,second.name).submit())
  const rest=payment(4500,'','repayment')
  await ok(rest.submit())
  await denied(next.submit())
  await ok(send(c,posting(f,rest,4500,4500,0,true)))
  await ok(next.submit())
})

test('distinct grant deadlines stay ordered and settlement cannot discard another debt',async()=>{
  const f=await spendingFixture(), {c,g,p,grant,payment}=f
  const due=grant.writes[0].update.fields.returnAt
  const earlier=midnight(1), later=midnight(3)
  // Local-only seed for two other unpaid grants in different circles.
  if(!base.startsWith('http://127.0.0.1:8787/')) throw Error('Loopback only')
  const seed=write(pairKey(f),{dues:{arrayValue:{values:[earlier,later]}}})
  await ok(fetch(base+':commit',{method:'POST',redirect:'error',
    headers:{Authorization:'Bearer owner','Content-Type':'application/json'},body:JSON.stringify({writes:[seed]})}))
  const change=(ops,dates,i)=>{
    const fields=ops.at(-1).update.fields
    fields.index=integer(i)
    fields.dues={arrayValue:{values:dates}}
    return ops
  }
  const t=payment()
  await ok(t.submit())
  const add=posting(f,t,4500,0,5500,true)
  await denied(send(c,change(add,[earlier,later,due],2)))
  await denied(send(c,change(add,[earlier,due,due],1)))
  await ok(send(c,change(add,[earlier,due,later],1)))
  const repay=payment(4500,'','repayment')
  await ok(repay.submit())
  const removeDebt=posting(f,repay,4500,4500,5500,true)
  await denied(send(c,change(removeDebt,[due,later],0)))
  await ok(send(c,change(removeDebt,[earlier,later],1)))
  assert.equal((await ok(read(p.uid,pairKey(f)))).fields.dues.arrayValue.values.length,2)
})

test('repayment restores all five shared previews and cannot be confirmed twice',async()=>{
  const f=await spendingFixture(), {c,g,payment}=f
  const circles=[g]
  for(let i=2;i<=5;i++){
    const b=group(g.owner,String(i))
    await ok(send(c,create(b)))
    await ok(send(c,share(b,c)))
    circles.push(b)
  }
  const buy=payment(10000)
  await ok(buy.submit())
  await ok(send(c,posting(f,buy,10000,0,0,true)))
  const repay=payment(10000,'','repayment')
  await ok(repay.submit())
  const writes=[...posting(f,repay,10000,10000,0,true),
    ...circles.map(b=>changeFields(masked(b,c),{availablePaise:integer(10000000)}))]
  await ok(send(c,writes))
  await denied(send(c,writes))
  for(const b of circles) assert.equal((await ok(read(g.owner.uid,masked(b,c)))).fields.availablePaise.integerValue,'10000000')
})

test('unpaid spending prevents card archive even after unlink and full use of the grant',async()=>{
  const f=await spendingFixture(), {c,g,payment,grant}=f
  const buy=payment(10000)
  await ok(buy.submit())
  await ok(send(c,posting(f,buy,10000,0,0,true)))
  await ok(send(c,grant.decision('revoked',0)))
  await ok(send(c,unlink(g,c)))
  await denied(send(c,retire(c)))
  const repay=payment(10000,'','repayment')
  await ok(repay.submit())
  await ok(send(c,posting(f,repay,10000,10000,0,true)))
  await ok(send(c,retire(c)))
})


test('numeric demos bind the private holder, fixed prefix and code to the wallet ending', async () => {
  const c = card(await person()), stranger = await person()
  const numeric = {demoId:'DEMO-0000000012340042', demoExpiry:'SIM-05/32', demoCode:'SIM-007', holder:'Alex'}
  const writes = (values) => [...generate(c).slice(0,2),write(details(c),values)]
  const {holder, ...missingHolder} = numeric
  await denied(send(c,writes(missingHolder)))
  for (const patch of [
    {demoId:'DEMO-1111111112340042'}, {demoId:'DEMO-0000000012340043'},
    {demoId:'0000000012340042'}, {demoCode:'SIM-TEST'}, {demoCode:'SIM-1234'},
    {demoCode:'007'}, {demoExpiry:'SIM-00/32'}, {holder:'Alex 123'},
    {holder:' '}, {holder:'A'.repeat(81)}, {extra:'forbidden'}
  ]) await denied(send(c,writes({...numeric,...patch})))
  const leak = writes(numeric)
  leak[0].update.fields.holder = {stringValue:holder}
  await denied(send(c,leak))
  await ok(send(c,writes(numeric)))
  await ok(read(c.owner.uid,details(c)))
  await denied(read(stranger.uid,details(c)))
  await denied(send(c,[changeFields(details(c),{holder:'Sam'})]))
})
