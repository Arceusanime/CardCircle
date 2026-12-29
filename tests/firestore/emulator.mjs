// Test-only utilities for the loopback demo project.
import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'
const project = 'demo-cardcircle'
const root = 'projects/' + project + '/databases/(default)/documents'
const base = 'http://127.0.0.1:8787/v1/' + root
const user = () => randomUUID()
const code = () => 'CC-' + randomUUID().slice(0, 8).toUpperCase()

function emulatorHeaders(uid, provider = 'google.com') {
  if (!uid) return {}
  const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url')
  const now = Math.floor(Date.now() / 1000)
  const claims = {
    sub: uid, user_id: uid, aud: project, iss: 'https://securetoken.google.com/' + project,
    iat: now, exp: now + 3600, auth_time: now, firebase: { sign_in_provider: provider }
  }
  return { Authorization: 'Bearer ' + encode({ alg: 'none' }) + '.' + encode(claims) + '.' }
}

const doc = (path, fields) => ({
  update: { name: root + '/' + path, fields: Object.fromEntries(
    Object.entries(fields).map(([key, stringValue]) => [key, { stringValue }])
  ) }
})
const pair = (uid, id) => [
  doc('accountIds/' + uid, { code: id }), doc('reservedIds/' + id, { uid })
]
const commit = (uid, writes, provider) => fetch(base + ':commit', {
  method: 'POST', redirect: 'error',
  headers: { ...emulatorHeaders(uid, provider), 'Content-Type': 'application/json' },
  body: JSON.stringify({ writes })
})
const read = (uid, path) => fetch(base + '/' + path, {
  redirect: 'error', headers: emulatorHeaders(uid)
})
async function expectStatus(request, status) {
  const response = await request
  const body = await response.text()
  assert.equal(response.status, status, body)
  return JSON.parse(body)
}

export { user, code, doc, pair, commit, read, root, base, emulatorHeaders, expectStatus }
