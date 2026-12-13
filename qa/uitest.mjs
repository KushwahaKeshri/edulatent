/**
 * Drives the real EduTenant screens in a real browser, as all five kinds of user.
 *
 * Run it with ./run-ui-tests.sh, which starts the app on a brand-new database first.
 * Every screenshot lands in ./shots so the result can be looked at, not just trusted.
 */
import { chromium } from '/opt/npm-tools/node_modules/playwright/index.mjs'
import fs from 'node:fs'

const BASE = process.env.EDUTENANT_URL ?? 'http://localhost:8080'
const OUT = new URL('./shots/', import.meta.url).pathname
fs.mkdirSync(OUT, { recursive: true })

const results = []
const consoleErrors = []

function pass(name, detail = '') {
  results.push({ name, ok: true })
  console.log(`PASS  ${name}${detail ? ' — ' + detail : ''}`)
}

function fail(name, detail = '') {
  results.push({ name, ok: false, detail })
  console.log(`FAIL  ${name}${detail ? ' — ' + detail : ''}`)
}

function check(name, ok, detail = '') {
  if (ok) pass(name, detail)
  else fail(name, detail)
}

/** Waits until the text inside `selector` contains `needle`. Retries, so no sleeps are needed. */
async function waitText(page, selector, needle, name, { timeout = 20000, absent = false } = {}) {
  try {
    await page.waitForFunction(
      ([sel, want, mustBeAbsent]) => {
        const node = document.querySelector(sel)
        if (!node) return false
        const has = (node.textContent ?? '').includes(want)
        return mustBeAbsent ? !has : has
      },
      [selector, needle, absent],
      { timeout, polling: 120 },
    )
    pass(name)
    return true
  } catch {
    const seen = ((await page.locator(selector).first().textContent().catch(() => '')) ?? '').replace(/\s+/g, ' ')
    fail(name, `looked for ${absent ? 'absence of ' : ''}"${needle}"; screen said: ${seen.slice(0, 120)}`)
    return false
  }
}

/** Waits until the screen has at least `min` table rows, then returns how many there are. */
async function waitRows(page, min, name, { timeout = 20000 } = {}) {
  try {
    await page.waitForFunction(
      (wanted) => document.querySelectorAll('tbody tr').length >= wanted,
      min,
      { timeout, polling: 120 },
    )
    const count = await page.locator('tbody tr').count()
    pass(name, `${count} rows`)
    return count
  } catch {
    const count = await page.locator('tbody tr').count()
    fail(name, `wanted at least ${min} rows, found ${count}`)
    return count
  }
}

/** Nothing on screen is still loading. */
async function notLoading(page, timeout = 20000) {
  await page.waitForFunction(() => !document.querySelector('.spinner'), undefined, {
    timeout,
    polling: 120,
  })
}

const browser = await chromium.launch({
  executablePath: '/usr/bin/google-chrome',
  args: ['--no-sandbox'],
})

async function session(label, email, password, viewport = { width: 1340, height: 940 }) {
  const context = await browser.newContext({ viewport })
  const page = await context.newPage()
  page.on('console', (m) => {
    if (m.type() === 'error') consoleErrors.push(`[${label}] ${m.text()}`)
  })
  page.on('pageerror', (e) => consoleErrors.push(`[${label}] ${e.message}`))

  await page.goto(BASE, { waitUntil: 'domcontentloaded' })
  await page.locator('input[type=email]').fill(email)
  await page.locator('input[type=password]').fill(password)
  await page.locator('button[type=submit]').click()
  await page.waitForSelector('.sidebar', { timeout: 20000 })
  await notLoading(page)
  return { context, page }
}

/**
 * Opens a menu item and waits for that screen to actually be on display.
 *
 * Waiting for the heading matters: for a moment after the click the previous screen is
 * still in the page, so a check made too early can read the old screen's table and
 * appear to pass. On a phone the menu is behind the hamburger button, so it opens first.
 */
async function go(page, label, { phone = false } = {}) {
  if (phone) {
    await page.locator('.topbar button').first().click()
    await page.waitForTimeout(250)
  }
  await page.locator(`.nav a:has-text("${label}")`).click()
  await page.waitForFunction(
    (wanted) => (document.querySelector('.page-head h1')?.textContent ?? '').includes(wanted),
    label,
    { timeout: 20000, polling: 100 },
  )
  await notLoading(page)
}

async function shot(page, name) {
  await page.screenshot({ path: `${OUT}${name}.png`, fullPage: true })
}

/** Menu labels with the little icon glyph stripped off. */
async function menu(page) {
  const raw = await page.locator('.nav a').allTextContents()
  return raw.map((t) => t.replace(/[^A-Za-z& ]/g, '').trim())
}

// ============================================================
// 1. Platform owner — sees every school, no school's inner data
// ============================================================
{
  const { context, page } = await session('owner', 'owner@edutenant.in', 'Owner@12345')
  await waitText(page, '.tiles', 'Schools', 'Owner home loads')
  const tiles = await page.locator('.tile-value').allTextContents()
  check('Owner home counts both schools', tiles[0] === '2', `tiles: ${tiles.join(', ')}`)
  await shot(page, '01-owner-home')

  const links = await menu(page)
  check(
    'Owner menu offers Schools and hides a school’s own screens',
    links.includes('Schools') && !links.includes('Fees') && !links.includes('Attendance'),
    links.join(' | '),
  )

  await go(page, 'Schools')
  await waitRows(page, 2, 'Owner sees both schools listed')
  await waitText(page, 'tbody', 'Sunrise Public School', 'Sunrise is in the school list')
  await waitText(page, 'tbody', 'Greenwood Academy', 'Greenwood is in the school list')
  await shot(page, '02-owner-schools')
  await context.close()
}

// ============================================================
// 2. School admin — runs one school, and only that school
// ============================================================
{
  const { context, page } = await session('admin', 'admin@sunrise.test', 'Test@12345')
  await waitText(page, 'h1', 'Anita', 'Admin home greets them by name')
  await waitText(page, '.sidebar-head', 'Sunrise Public School', 'Sidebar names their school')
  await shot(page, '03-admin-home')

  // ---- the roll ----
  await go(page, 'Students')
  await waitRows(page, 3, 'Admin sees the whole school roll')
  await waitText(page, 'tbody', 'Kabir', "Greenwood's child is not on Sunrise's roll", { absent: true })
  await shot(page, '04-admin-students')

  // Add a child through the actual form, with no admission number given.
  await page.locator('button:has-text("Add a student")').click()
  await page.waitForSelector('.modal')
  await page.locator('.modal input').first().fill('Meera From The Browser')
  await page.locator('.modal select').first().selectOption({ label: 'Class 5 A' })
  await page.locator('.modal button:has-text("Save")').click()
  await page.waitForSelector('.modal', { state: 'detached', timeout: 20000 })
  await notLoading(page)
  await waitText(page, 'tbody', 'Meera From The Browser', 'A student added in the form joins the roll')
  await waitText(page, 'tbody', 'Class 5 A', 'The new student lands in the chosen class')

  // ---- classes ----
  await go(page, 'Classes')
  await waitRows(page, 2, 'Admin sees every class')
  await waitText(page, 'tbody', 'Class 5 A', 'Class 5 A is listed')
  await shot(page, '05-admin-classes')

  // ---- fees: raise a bill, take a payment, read the receipt ----
  await go(page, 'Fees')
  await shot(page, '06-admin-fees')
  await page.locator('button:has-text("Raise a bill")').click()
  await page.waitForSelector('.modal')
  await page.locator('.modal select').first().selectOption({ index: 1 })
  await page.getByPlaceholder('Trip to the science museum').fill('Annual day costume')
  await page.locator('.modal input[type=number]').last().fill('2500')
  await page.locator('.modal button:has-text("Raise bill")').click()
  await page.waitForSelector('.modal', { state: 'detached', timeout: 20000 })
  await notLoading(page)
  await waitText(page, '.content', 'Annual day costume', 'The new bill shows on the fees screen')
  await waitText(page, '.content', '2,500.00', 'The bill shows the amount charged')

  await page.locator('button:has-text("Record a payment")').first().click()
  await page.waitForSelector('.modal')
  await page.locator('.modal button:has-text("Record payment")').click()
  await page.waitForSelector('.receipt', { timeout: 20000 })
  await waitText(page, '.receipt', 'RCP-', 'A receipt is produced with a receipt number')
  await waitText(page, '.receipt', 'Sunrise Public School', 'The receipt carries the school name')
  await shot(page, '07-admin-receipt')
  await page.locator('.modal button:has-text("Done")').click()
  await page.waitForSelector('.modal', { state: 'detached', timeout: 20000 })

  // ---- notices ----
  await go(page, 'Notices')
  await page.locator('button:has-text("Post a notice")').click()
  await page.waitForSelector('.modal')
  await page.locator('.modal input').first().fill('Sports day on Saturday')
  await page.locator('.modal textarea').fill('All children to wear house colours. Parents welcome from 9am.')
  await page.locator('.modal button:has-text("Post notice")').click()
  await page.waitForSelector('.modal', { state: 'detached', timeout: 20000 })
  await notLoading(page)
  await waitText(page, '.content', 'Sports day on Saturday', 'A whole-school notice posts')
  await waitText(page, '.content', 'Whole school', 'The notice is marked as reaching the whole school')
  await shot(page, '08-admin-notices')

  // ---- staff and parents ----
  await go(page, 'Staff & parents')
  await waitText(page, '.content', 'Parents', 'Staff and parents are listed separately')
  await waitText(page, '.content', 'Ravi Sharma', 'The teacher appears under staff')
  await shot(page, '09-admin-people')
  await context.close()
}

// ============================================================
// 3. Teacher with a class — their class and nothing else
// ============================================================
{
  const { context, page } = await session('teacher', 'teacher@sunrise.test', 'Test@12345')
  const links = await menu(page)
  check(
    'Teacher menu hides fees and staff accounts',
    !links.includes('Fees') && !links.includes('Staff & parents'),
    links.join(' | '),
  )
  await waitText(page, '.tiles', 'My classes', 'Teacher home shows their own classes')
  await shot(page, '10-teacher-home')

  await go(page, 'Attendance')
  await page.waitForSelector('.mark-choice', { timeout: 20000 })
  const options = await page.locator('.page-actions select option').allTextContents()
  check(
    'Teacher is offered only the class they are in charge of',
    options.length === 1 && options[0].includes('Class 5'),
    options.join(' | '),
  )

  await page.locator('button:has-text("Mark everyone present")').click()
  await page.locator('tbody tr').first().locator('button:has-text("Absent")').click()
  await waitText(page, '.card-head', 'absent', 'The running count follows what is marked')
  await shot(page, '11-teacher-register')

  await page.locator('button:has-text("Save attendance"), button:has-text("Save correction")').first().click()
  await waitText(page, '.message-good', 'saved', 'The teacher gets told the register was saved')
  await shot(page, '12-teacher-saved')

  await go(page, 'Students')
  await waitRows(page, 1, 'Teacher sees the children in their class')
  await waitText(page, 'tbody', 'Diya', "A child from another class is not in the teacher's list", { absent: true })
  await context.close()
}

// ============================================================
// 4. Teacher with no class — told so, never handed someone else's register
// ============================================================
{
  const { context, page } = await session('teacher2', 'teacher2@sunrise.test', 'Test@12345')
  await go(page, 'Attendance')
  await waitText(
    page,
    '.content',
    'not the class teacher of any class',
    'A teacher with no class is told so, not shown another register',
  )
  const marking = await page.locator('.mark-choice').count()
  check('No register is offered to a teacher with no class', marking === 0, `${marking} marking controls`)
  await shot(page, '13-teacher-no-class')
  await context.close()
}

// ============================================================
// 5. Parent on a phone — their own children only
// ============================================================
{
  const { context, page } = await session(
    'parent',
    'parent.aarav@sunrise.test',
    'Test@12345',
    { width: 390, height: 844 },
  )
  await waitText(page, '.content', 'Aarav', 'Parent home shows their own child')
  await waitText(page, '.content', 'Diya', "Parent home does not show another family's child", { absent: true })
  await shot(page, '14-parent-home-phone')

  const links = await menu(page)
  check(
    'Parent menu hides classes and staff accounts',
    !links.includes('Classes') && !links.includes('Staff & parents'),
    links.join(' | '),
  )

  await page.locator('.topbar button').first().click()
  await page.waitForTimeout(300)
  await shot(page, '15-parent-menu-phone')

  await page.locator('.nav a:has-text("Attendance")').click()
  await page.waitForFunction(
    () => (document.querySelector('.page-head h1')?.textContent ?? '').includes('Attendance'),
    undefined,
    { timeout: 20000, polling: 100 },
  )
  await notLoading(page)
  await waitText(page, '.content', 'Aarav', "Parent sees their own child's attendance")
  await waitText(page, '.content', '%', 'The attendance figure is shown as a percentage')
  await shot(page, '16-parent-attendance-phone')

  await go(page, 'Fees', { phone: true })
  await waitText(page, '.content', 'INV-', 'Parent sees their own bills')
  await waitText(page, '.content', 'Diya', "Parent does not see another family's bills", { absent: true })
  await shot(page, '17-parent-fees-phone')

  await go(page, 'Notices', { phone: true })
  await waitText(page, '.content', 'Sports day on Saturday', 'Parent sees the whole-school notice')
  await shot(page, '18-parent-notices-phone')
  await context.close()
}

// ============================================================
// 6. The door is locked
// ============================================================
{
  const context = await browser.newContext()
  const page = await context.newPage()
  await page.goto(`${BASE}/fees`, { waitUntil: 'domcontentloaded' })
  await page.waitForSelector('.signin-card', { timeout: 20000 })
  check('Opening a screen without signing in shows the sign-in page', true)
  await shot(page, '19-signin')
  await context.close()
}

await browser.close()

console.log('\n===== SUMMARY =====')
const failed = results.filter((r) => !r.ok)
console.log(`${results.length - failed.length}/${results.length} checks passed`)
for (const f of failed) console.log(` FAILED: ${f.name} — ${f.detail}`)
console.log(`console errors in the browser: ${consoleErrors.length}`)
for (const e of consoleErrors.slice(0, 10)) console.log(' ! ' + e)
process.exit(failed.length ? 1 : 0)
