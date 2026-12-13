# EduTenant

School management software that several schools can use at once, each one's records
sealed off from every other school's.

This is the pilot build: it runs on one machine, needs no accounts and no payment,
and can be opened from a phone on the same wifi.

---

## What it does

| Who | What they can do |
|---|---|
| **Platform owner** (you) | Enrol schools, see how many students each has. Nothing inside a school's records. |
| **School office** | The roll, classes, fees and bills, receipts, notices, teacher and parent accounts. |
| **Teacher** | Mark the register for their own class, see their own students, post to their own class. |
| **Parent** | Their own children only: attendance, bills, receipts, notices. |

---

## Running it

You need **Java 21 or newer**. Check with `java -version`. If it is missing:

```
brew install openjdk@21
```

Then, in this folder:

```
./build.sh          # first time only, or after changing the code
./start.command     # starts it
```

Or just double-click `start.command` in Finder.

It prints two addresses:

- `http://localhost:8080` — on this machine
- `http://192.168.x.x:8080` — on a phone or another computer on the same wifi

Stop it with Control-C.

### Signing in

The first run creates two demo schools so every screen has something in it.

| Role | Email | Password |
|---|---|---|
| Platform owner | `owner@edutenant.in` | `Owner@12345` |
| School office (Sunrise) | `admin@sunrise.test` | `Test@12345` |
| Teacher, Class 5 A | `teacher@sunrise.test` | `Test@12345` |
| Teacher, no class yet | `teacher2@sunrise.test` | `Test@12345` |
| Parent of Aarav | `parent.aarav@sunrise.test` | `Test@12345` |
| Parent of Diya | `parent.diya@sunrise.test` | `Test@12345` |
| School office (Greenwood) | `admin@greenwood.test` | `Test@12345` |

Sign in as the Sunrise office and then as the Greenwood office: neither can see
anything belonging to the other. That is the thing to show a school.

**Before a real school uses this**, set `SEED_DEMO_DATA=false` so no demo
accounts are created, and set your own `JWT_SECRET` and `SUPERADMIN_PASSWORD`.
See `.env.example`.

---

## Testing it

```
./test.sh
```

55 tests. They cover signing in, attendance, fees and the CSV import, and —
most importantly — the rules that keep records private:

- a school admin cannot read, bill, or open anything belonging to another school
- a parent cannot see another family's child, attendance, bills or receipts
- a teacher cannot open a register for a class they do not teach
- a teacher cannot mark a child who sits in another class
- fees are not part of a teacher's account at all

There is also a browser test that drives the real screens as all five kinds of
user and saves a screenshot of each one:

```
cd qa && ./run-ui-tests.sh
```

---

## How it is built

```
edutenant/
├── backend/          Java 21, Spring Boot. The API and the database.
│   └── src/main/
│       ├── java/in/edutenant/
│       │   ├── security/     signing in, tokens, who you are
│       │   ├── tenant/       AccessGuard — every privacy rule lives here
│       │   ├── school/ user/ academic/ student/
│       │   ├── attendance/ fee/ notice/ dashboard/
│       │   └── config/       first-run data
│       └── resources/
│           ├── application.yml       every setting, all overridable
│           └── db/migration/         the database schema
├── frontend/         React 19 + TypeScript. The screens.
│   └── src/
│       ├── api.ts            every call to the backend, in one file
│       ├── auth.tsx          who is signed in
│       ├── components/       shared pieces and the look
│       └── pages/            one file per screen
└── qa/               the browser test and its screenshots
```

**One thing to keep in mind if you change the code:** every rule about who may
see what is in `backend/src/main/java/in/edutenant/tenant/AccessGuard.java`.
The screens hide what a person cannot use, but hiding a button is not security —
the backend refuses it too, and that refusal is what the tests check.

The school a request belongs to is read from the signed-in token, never from
anything the browser sends. That is why one school cannot ask for another's data
by changing a number in the address bar.

---

## Changing where it runs

Nothing about the host is written into the code. Every setting is an environment
variable, listed in `.env.example`.

| To do this | Set this |
|---|---|
| Use PostgreSQL instead of the local file | `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| Run on a different port | `PORT` |
| Serve the screens from somewhere else | `CORS_ALLOWED_ORIGINS` |
| Stop creating demo data | `SEED_DEMO_DATA=false` |
| Use your own sign-in secret | `JWT_SECRET` |

Moving to a paid host later is: dump the database, restore it there, run the same
jar, point the domain at it. No code changes.

---

## What is not in this build

Deliberately left out so it stays small enough for one person to run:

- online fee payment (a payment gateway can be added behind one interface)
- SMS and email sending (same — the interface is there, no provider wired up)
- timetables, exams and report cards
- a mobile app (the screens work on a phone browser)
