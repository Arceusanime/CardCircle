// Test-only fixtures for the loopback Firestore emulator.
import test from 'node:test'
import { user, commit, read, base, emulatorHeaders } from './emulator.mjs'
import { ok, denied, write, remove, person, setup, issue, decision, accept, exit, change, enroll } from './circleFixtures.mjs'

const key = () => user().replaceAll('-', '').slice(0,20)
const inbox = p => 'notifications/'+p.id+'/items'
const item = p => inbox(p)+'/'+key()
const notice = (g,actor,kind,path,cardId='') => write(path,{
  circleId:g.id, actorCode:actor.id, kind, name:g.name, cardId
},'createdAt')
const mark = path => write(path,{},'readAt',[])
const list = (viewer,p) => fetch(base+'/'+inbox(p),{headers:emulatorHeaders(viewer.uid)})

test('invitation history is private, server timed, and supports marking multiple items read', async () => {
  const g = await setup(), a=g.owner, b=await person(), outsider=await person()
  const path=item(b), second=item(b), note=notice(g,a,'invited',path)
  await denied(commit(a.uid,[note]))
  await denied(commit(a.uid,[issue(g,b),notice(g,a,'invited',item(outsider))]))
  const extra=notice(g,a,'invited',path)
  extra.update.fields.body={stringValue:'untrusted text'}
  await denied(commit(a.uid,[issue(g,b),extra]))
  await ok(commit(a.uid,[issue(g,b),note]))
  await denied(commit(a.uid,[notice(g,a,'invited',item(b))]))
  await ok(read(b.uid,path))
  await ok(list(b,b))
  await denied(list(outsider,b))
  await denied(read(a.uid,path))
  await denied(read(null,path))
  const issued=(await ok(read(b.uid,'circleInvites/'+g.id+'_'+b.id))).fields.issuedAt
  await ok(commit(a.uid,[decision(g,b,issued,'cancelled'),notice(g,a,'cancelled',second)]))
  await denied(commit(a.uid,[mark(path)]))
  await denied(commit(b.uid,[write(path,{kind:'accepted'},'readAt',['kind'])]))
  await ok(commit(b.uid,[mark(path),mark(second)]))
  await denied(commit(b.uid,[remove(path)]))
  await denied(commit(b.uid,[write(path,{},null,['readAt'])]))
})

test('acceptance, decline and membership notices require the corresponding change', async () => {
  for(const result of ['accepted','declined']) {
    const g=await setup(), a=g.owner, b=await person()
    await ok(commit(a.uid,[issue(g,b)]))
    const issued=(await ok(read(b.uid,'circleInvites/'+g.id+'_'+b.id))).fields.issuedAt
    await denied(commit(b.uid,[notice(g,b,result,item(a))]))
    await denied(commit(b.uid,[notice(g,a,'expired',item(b))]))
    const changes=result==='accepted'?accept(g,b,issued):[decision(g,b,issued,result)]
    await ok(commit(b.uid,[...changes,notice(g,b,result,item(a))]))
    if(result==='accepted'){
      await ok(commit(a.uid,[change(g,b,'revoked'),notice(g,a,'revoked',item(b))]))
      await ok(commit(a.uid,[...exit(g,b,'removed'),notice(g,a,'removed',item(b))]))
    }
  }
  const g=await setup(), b=await person()
  await enroll(g,b)
  await ok(commit(b.uid,[...exit(g,b,'left'),notice(g,b,'left',item(g.owner))]))
})

test('sharing and unlinking only notify active members, including a full circle',async()=>{
  const g=await setup(), a=g.owner, people=[]
  for(let k=0;k<9;k++){const p=await person();await enroll(g,p);people.push(p)}
  const id=key(), preview={ownerCode:a.id,nickname:'Travel',finish:'gold',ending:'1234'}
  await ok(commit(a.uid,[
    write('walletCards/'+id,{...preview,slot:'1',status:'active',limitPaise:{integerValue:'10000'}},'createdAt'),
    write('accountIds/'+a.uid+'/cardSlots/1',{cardId:id}),
    write('demoDetails/'+id,{demoId:'DEMO-ABCD-EFGH-1234',demoExpiry:'SIM-05/32',demoCode:'SIM-TEST'})
  ]))
  const edge='circles/'+g.id+'/cardLinks/'+id, mask='circles/'+g.id+'/cardPreviews/'+id
  const link=[write(edge,{},'linkedAt'),write(mask,preview)]
  await denied(commit(a.uid,[...link,notice(g,a,'shared',item(await person()),id)]))
  await ok(commit(a.uid,[...link,...people.map(p=>notice(g,a,'shared',item(p),id))]))
  await denied(commit(a.uid,[notice(g,a,'shared',item(people[0]),id)]))
  await ok(commit(a.uid,[remove(edge),remove(mask),...people.map(p=>notice(g,a,'unshared',item(p),id))]))
})

test('expiry can be recorded once by the recipient after seven days',async()=>{
  const g=await setup(), b=await person(), issued=Date.now()-8*86400000
  const fixture=issue(g,b)
  delete fixture.updateTransforms
  fixture.update.fields.issuedAt={timestampValue:new Date(issued).toISOString()}
  // Emulator-only privileged seed to age the invitation without changing production clocks.
  if(!base.startsWith('http://127.0.0.1:8787/')) throw Error('Loopback only')
  await ok(fetch(base+':commit',{method:'POST',redirect:'error',
    headers:{Authorization:'Bearer owner','Content-Type':'application/json'},body:JSON.stringify({writes:[fixture]})}))
  const path=inbox(b)+'/'+g.id+'_'+issued
  const expired=notice(g,g.owner,'expired',path)
  delete expired.updateTransforms
  expired.update.fields.createdAt={timestampValue:new Date(issued+7*86400000).toISOString()}
  await denied(commit(g.owner.uid,[expired]))
  await ok(commit(b.uid,[expired]))
  await denied(commit(b.uid,[expired]))
})
