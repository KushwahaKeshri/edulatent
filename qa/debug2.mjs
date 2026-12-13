import { chromium } from '/opt/npm-tools/node_modules/playwright/index.mjs'
const b = await chromium.launch({ executablePath: '/usr/bin/google-chrome', args: ['--no-sandbox'] })
const p = await (await b.newContext({ viewport: { width: 1340, height: 940 } })).newPage()
const calls = []
p.on('request', r => { if (r.url().includes('/api/')) calls.push({ u: r.url().replace('http://localhost:8080',''), t: Date.now() }) })
p.on('response', async r => { if (r.url().includes('/api/')) { const c = calls.find(x => r.url().endsWith(x.u) && !x.done); if (c) { c.done = true; c.ms = Date.now()-c.t; c.status = r.status() } } })
p.on('console', m => m.type()==='error' && console.log('CONSOLE', m.text().slice(0,120)))
p.on('pageerror', e => console.log('PAGEERROR', e.message.slice(0,200)))

await p.goto('http://localhost:8080', { waitUntil: 'networkidle' })
await p.fill('input[type=email]', 'owner@edutenant.in')
await p.fill('input[type=password]', 'Owner@12345')
await p.click('button[type=submit]')
await p.waitForSelector('.sidebar')
for (const ms of [0, 300, 800, 2000]) {
  await p.waitForTimeout(ms ? 300 : 0)
  const tiles = await p.locator('.tile-value').allTextContents()
  const spin = await p.locator('.spinner').count()
  const msg  = await p.locator('.message-bad').allTextContents()
  console.log(`t+${ms}ms tiles=[${tiles.join(',')}] spinner=${spin} err=${msg.join('|')}`)
}
console.log('API calls:', JSON.stringify(calls.map(c => `${c.u} ${c.status} ${c.ms}ms`), null, 0))
await b.close()
