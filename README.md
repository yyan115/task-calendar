<p align="center">
  <img src="docs/branding/icon.png" width="96" alt="Task Calendar icon">
</p>

<h1 align="center">Task Calendar</h1>

<p align="center">Android calendar with repeating tasks, along with an optional self-hosted server to sync data.</p>

<p align="center">
  <a href="https://github.com/yyan115/task-calendar/actions/workflows/ci.yml"><img src="https://github.com/yyan115/task-calendar/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="https://github.com/yyan115/task-calendar/releases"><img src="https://img.shields.io/github/v/release/yyan115/task-calendar" alt="Release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/yyan115/task-calendar" alt="License"></a>
</p>

Task Calendar is a calendar app for Android with events and tasks. Events work like in any calendar app. Tasks stay on the schedule until you mark them done or skip them, which suits recurring chores such as changing filters, watering plants and paying bills. A repeating task can count its next date from the day you did it, so "Every 3 months" stays three months apart. Each task keeps a history of when it was done or skipped, with an optional remark.

The app works on its own. To share one calendar between several phones and a web page, run the optional server from this repo and connect it in Settings.

> [!NOTE]
> This app is currently **VERY** work in progress. Expect many features to change between versions.

<p align="center">
  <img src="docs/screenshots/calendar.png" width="23%" alt="Month view with the names of tasks and events in each day">
  <img src="docs/screenshots/week.png" width="23%" alt="Week view with items placed at their times">
  <img src="docs/screenshots/task.png" width="23%" alt="A task with its next date and history">
  <img src="docs/screenshots/schedule-dark.png" width="23%" alt="Overdue, today and upcoming items in the dark theme">
</p>

## Install

Get an APK from the [Releases](https://github.com/yyan115/task-calendar/releases) page and open it. It needs Android 12 or later. Android will ask you to confirm that the app you downloaded it with (a browser or a file manager) may install apps.

There are two versions of the app:

| File | Version |
|---|---|
| `task-calendar-X.Y.Z.apk` | Works on the phone only. It has no permission to use the network. |
| `task-calendar-sync-X.Y.Z.apk` | Also syncs with your own server. |

They are one app, so installing one over the other keeps your data.

Every release is signed with the same certificate, and the checksums of its APKs are in `SHA256SUMS`. The certificate fingerprint is:

```text
SHA-256  3F:40:41:9A:69:70:FD:AF:C6:1E:8C:17:33:27:0F:62:BF:C0:DD:12:6D:13:2A:FF:05:D2:F7:11:73:CB:0A:03
```

## Usage

On the first start the app asks for notifications and unrestricted battery use, so that reminders arrive on time. You can skip this and change it later in Settings, Permissions.

For the home screen widget, press and hold the home screen and choose Widgets.

Force stopping the app in Android's settings cancels its reminders until you open it again.

## Features

- Month, week and day views, and a Schedule list of what is overdue, due today and coming up.
- Repeat every day, week, month or year, or at a custom interval, counted from the schedule or from the day you finish.
- Reminders at a time you choose, with Done and Skip buttons in the notification. They are scheduled on the phone, so they work offline and survive restarts, updates and time zone changes.
- Home screen widget with overdue and upcoming items.
- Six colour themes in light, dark or pure black.
- 12-hour or 24-hour times and your choice of first day of the week. Dates follow the language of the phone.
- Export and import of everything, history included, as one file.
- Tablets and unfolded phones show the month and the selected day side by side.

## Server

The server is optional. It keeps one copy of your calendar so several phones and a web page can use it, and it needs Docker with Compose.

```sh
git clone https://github.com/yyan115/task-calendar.git
cd task-calendar
cp .env.example .env    # set APP_PASSWORD to a long password
docker compose up -d --build
```

In the sync version of the app, open Settings, Server, enter the server address and password, and sign in. Put `http://` in front of a plain HTTP address.

The web page has the same views and themes as the app, at `http://<server>:8080`. Dates and reminder times follow the phone or browser.

Plain HTTP works only on the local network or a private VPN. Elsewhere, both the app and the server require HTTPS, so put a server that is reachable from the internet behind a reverse proxy with HTTPS.

### Settings

| Variable | Default | Sets |
|---|---|---|
| `APP_PASSWORD` | None, required | The sign-in password |
| `HOST_PORT` | `8080` | The port of the host, with Docker Compose |
| `TZ` | `UTC` | The time zone of the server logs, with Docker Compose |
| `PORT` | `8080` | The port the server listens on |
| `DATA_DIR` | `data` | The folder of the database |
| `WEB_DIR` | None | The folder of the built web page to serve |
| `LOG_LEVEL` | `INFO` | How much the server writes to its log: `DEBUG`, `INFO`, `WARN` or `ERROR`. `DEBUG` adds each request and its status |

### Backup and restore

The data is one SQLite database in the `data` volume.

```sh
# Backup, into a folder that does not exist yet
docker compose stop
docker compose cp task-calendar:/data ./backup
docker compose start
```

```sh
# Restore
docker compose stop
docker compose run --rm --user root --entrypoint sh task-calendar -c 'rm -f /data/*'
docker compose cp ./backup/. task-calendar:/data
docker compose run --rm --user root --entrypoint chown task-calendar -R app /data
docker compose start
```

### Update

```sh
git pull
docker compose up -d --build
```

## API

The server has a JSON API, which the app and the web page use. Request and response bodies are UTF-8 JSON. Signed-in requests carry the session token as `Authorization: Bearer <token>` or in the session cookie that sign-in sets. Errors are `{"error": "..."}` with status 400, 401, 403, 404, 405, 408, 413 or 429.

| Request | Body | Answer |
|---|---|---|
| `GET /api/health` | | `{"status": "ok"}` |
| `POST /api/login` | `{"password": "..."}` | `{"token": "..."}` and a session cookie |
| `POST /api/logout` | | Ends the session |
| `GET /api/session` | | 204 when signed in |
| `GET /api/sessions` | | Signed-in devices and browsers |
| `DELETE /api/sessions/{id}` | `{"password": "..."}` | Signs that device out |
| `GET /api/calendar?from=&to=&today=` | | Items between two dates, at most 400 days apart |
| `GET /api/due?today=` | | Overdue, due today and upcoming items |
| `GET /api/entries/{id}` | | The item, its next due date and its history |
| `POST /api/entries` | Item fields | The new item. An `Idempotency-Key` header with a UUID adds it once |
| `PUT /api/entries/{id}` | Item fields | The changed item |
| `DELETE /api/entries/{id}` | | Deletes the item |
| `POST /api/entries/{id}/records` | `dueDate`, `action`, `actedDate`, `remark` | Marks an occurrence `DONE` or `SKIPPED` |
| `DELETE /api/entries/{id}/records/{dueDate}` | | Takes the mark back |
| `POST /api/sync` | `serverId`, `cursor`, `entries`, `records` | Changes since the cursor, for the app |

Item fields are `title`, `type` (`TASK` or `REMINDER`, which is an event), `date` (`YYYY-MM-DD`), `startTime` and `endTime` (`HH:MM`), `repeat` (`unit` of `DAY`, `WEEK`, `MONTH` or `YEAR`, and `interval`), `rule` (`FIXED` or `FROM_COMPLETION`), `alertTime` and `notes`.

The export file of the app is JSON with `"format": "task-calendar"`, `"version": 1`, `exportedAt`, `entries` and `records`. Version numbers follow [Semantic Versioning](https://semver.org/), and this API and the export format are the public interface.

## Security

### Reporting a vulnerability

Report it privately through [GitHub security advisories](https://github.com/yyan115/task-calendar/security/advisories/new). Do not open a public issue. The first reply comes within 14 days. Fixes are released with a note that names the vulnerability.

### Sign-in

The server has one user and one way to sign in: the password in `APP_PASSWORD`, sent to `POST /api/login`. The app and the web page then hold a session token. There is no default password, registration, password hint or reset link.

- The password needs at least 8 characters besides the words of this application.
- Context words, which do not count towards those 8 characters: `task`, `calendar`, `yyan115`.
- Any characters are allowed, long passphrases included. It is compared exactly as typed, and it never expires.
- To change it, set a new `APP_PASSWORD` and restart the server. Every device is signed out.
- After 10 wrong passwords from one address within 5 minutes, sign-in from that address is refused for 5 minutes. Other addresses are not affected.

### Sessions

A session ends after 30 days without use, after 365 days, on sign-out, when it is ended from the list of signed-in devices, or when the password changes. The phone syncs every 15 minutes, so a phone in use stays signed in. A lost phone can be signed out from the web page, which asks for the password again. The number of sessions is not limited.

### Access rules

| Who | May |
|---|---|
| Anyone | Read `/api/health` and the files of the web page, sign in and sign out |
| Signed in | Read and change all calendar data, see the signed-in devices |
| Signed in, with the password again | Sign out another device |

All signed-in devices have the same rights over every field. The server sets the order of changes and the identifier of a new item without a key. The time of a change comes from the device that made it, and the latest change wins.

The server also looks at where a request comes from:

- Plain HTTP is accepted only from the local network or a private VPN. Other addresses need HTTPS.
- `X-Forwarded-For` and `X-Forwarded-Proto` are trusted only from such a local address, where a reverse proxy runs.
- A change sent by a browser on behalf of another website is refused.
- Requests are counted per address.

### Input validation

- Title: 1 to 200 characters after trimming. Notes: up to 5,000 characters. Remark: up to 1,000 characters.
- Dates: `YYYY-MM-DD` between the years 1900 and 2200. Calendar ranges: 0 to 400 days.
- Times: an end time needs a start time and must be after it.
- Repeat interval: 1 to 999.
- Identifiers: 1 to 64 letters, digits or hyphens. `Idempotency-Key`: a UUID.
- Combined rules: only the pending occurrence of a task can be marked, history of an unknown item is ignored on import, and an export from a newer version is refused.

### Limits

| Limit | Value |
|---|---|
| Request body | 64 KiB, and 20 MiB for sync |
| Requests per address | 1,200 at once, then 20 per second. The health check is not counted |
| Wrong passwords per address | 10 in 5 minutes |
| Time for one request | 60 seconds |
| Idle connection | Closed after 20 seconds |
| Sessions per account | No limit |

### Browsers

The web page needs a current version of Chrome, Edge, Firefox or Safari (16.4 or later). Older browsers show a notice instead of the page. The page relies on HTTPS outside the local network, HTTP Strict Transport Security, Content Security Policy, same-site cookies with the `__Host-` prefix and request metadata from the browser. The server sends these headers itself.

### Connections and resources

The server connects to nothing. It accepts HTTP connections and stores data in one SQLite database, through one connection that requests share in turn and that waits up to 5 seconds for a lock. A request that runs longer than 60 seconds is answered with 408, and its work is dropped.

The app connects only to the server entered in Settings. It waits 10 seconds to connect, 30 seconds for each part of an answer and 60 seconds for a whole request. A sync that fails for a passing reason is tried again up to 5 times, after 15 seconds at first and twice as long each time up to 2 minutes, with a random spread. A refused request is not repeated. The web page gives up on a request after 60 seconds.

### Data protection

| Level | Data | Protection |
|---|---|---|
| Secret | Server password, session tokens, server key, release signing key | Never logged. Tokens are stored only as SHA-256 digests. The data folder is readable only by the server |
| Personal | Titles, notes, remarks, dates, client addresses | Sent only over HTTPS or the local network. Kept until deleted. A deleted item stays marked as deleted, so that other devices learn of it |
| Public | Source code and releases | Releases are signed and carry provenance |

The database is not encrypted by the server, so keep the disk of the host encrypted. Keep backups as private as the database.

### Cryptography and keys

| Use | Algorithm | Key |
|---|---|---|
| Password check | SHA-256, compared in constant time | None |
| Session tokens | 256 random bits, stored as SHA-256 digests | None |
| Session and password binding | HMAC-SHA256 | 256-bit server key in the database |
| Transport | TLS, from the reverse proxy | Certificate of the proxy |
| App releases | APK signature | Signing key of the publisher |
| Release provenance | Sigstore signature by GitHub | Short-lived, held by GitHub |

Keys follow NIST SP 800-57: they are generated by a cryptographically secure random generator, stored where only their user can read them, used for one purpose, replaced when exposed and destroyed with the data they protect. The symmetric algorithms above keep their strength against quantum computers. TLS moves to post-quantum key exchange with the reverse proxy, and APK signing moves to a post-quantum algorithm by key rotation once every supported Android version verifies it.

### Secrets and rotation

| Secret | Where | Replaced |
|---|---|---|
| `APP_PASSWORD` | `.env` on the server | When exposed, or after a device with a session is lost |
| Server key | Database | With a new database |
| Release signing key | GitHub Actions secret and an offline copy | When exposed, by key rotation |

### Logging

| Layer | Events | Kept |
|---|---|---|
| Server, `security` log | Sign-ins, wrong passwords, sign-outs, ended sessions and refused requests, with time in UTC, client address, method, path and reason | Container log, 5 files of 10 MB |
| Server, application log | Unexpected errors | Container log, as above |
| App | Nothing that identifies the user or the calendar | Android system log |
| Web page | Nothing | |

Only the administrator of the host can read the server logs. Logs never contain passwords, tokens or calendar text, and control characters in outside input are removed before writing.

### Dependencies

Dependabot proposes updates every month and security fixes at once. Dependencies are scanned for known vulnerabilities every night. A vulnerability is fixed within 7 days when critical, 30 days when high and 60 days when medium, and with the next update when low.

Components that need care are those that parse data from outside (Ktor, kotlinx.serialization) and the SQLite driver, which holds native code. The functions that use the most resources are sync and the calendar over long ranges, and the limits above bound them. The code evaluates no input, runs no commands and builds no file paths from input.

## Privacy

There are no ads, analytics, accounts or third-party services, and the developer receives no data.

- The app stores the calendar, its settings and, when signed in, the server address and session token on the phone.
- The version without server support has no network permission. The sync version sends the calendar only to the server you enter.
- The server stores the calendar, the signed-in devices with their addresses, and its logs, on the host you run it on.
- The app asks for no location, contacts, storage or camera access.
- When Android backup is on and the phone has a screen lock, the calendar and settings, the sign-in included, are part of the encrypted backup, which the backup provider cannot read. A transfer to a new phone copies them too.
- Use Settings, Data to export a copy. Delete items, or remove the app and its server data, to remove your data.

## Contributing

Open an issue to report a bug or suggest a change, or send a pull request against `main`.

- Every check must pass. `scripts/check-all.sh` runs those that need no device.
- A change in behaviour comes with tests, and a bug fix comes with a test that fails without it.
- Keep a pull request small, below 1,000 changed lines, and update this file when building, running or using the app changes.
- The first line of a commit or pull request title says what changes in the imperative, and the description says why.
- Code, comments, commits and issues are in English. Formatting and style are set by ktlint, detekt, ESLint, Ruff and ShellCheck.

## Testing

| Risk | Tests |
|---|---|
| A wrong due date | Unit, generated and mutation tests of the date rules |
| A lost change in sync | Contract tests of every store, sync tests against a real server |
| A missed reminder | Device tests with the app closed, after restarts, time zone and daylight saving changes and in battery saving |
| Data lost on update | Update tests from the previous release, for the app and the server |
| Access by someone else | Server security tests of every route |
| A layout that does not fit | Layout and theme matrix on phones, foldables and tablets, browser tests |
| A crash | App tests on Android 12 to 17 |

`scripts/check-all.sh` runs every check that needs no device or connection to GitHub. Run the tests alone with:

```sh
./gradlew -PskipAndroid :core:test :server:test     # rules and server
./gradlew -PskipAndroid :core:mutationTest          # mutation tests of the rules
./gradlew :android:koverXmlReportApp                # app, without a device, with coverage
./gradlew :android:connectedSyncDebugAndroidTest    # app, on a connected device or emulator
cd web && npm ci && npm run lint && npm run e2e     # web page
cd web && npm ci && npm test                        # web page, unit tests with coverage
scripts/check-scripts.sh                            # scripts, workflows and Dockerfile
```

## Feedback

Bugs, ideas and questions go to the [issue tracker](https://github.com/yyan115/task-calendar/issues), which keeps every report and answer searchable.

## Build

The repository holds these parts.

- `core`: date rules and sync rules shared by the app and the server
- `server`: Ktor and SQLite
- `web`: React
- `android`: Kotlin and Compose
- `benchmark`: start time and frame time measurements and the baseline profile
- `build-logic`: build settings shared by the modules
- `checks`: project checks, the faults that prove each of them, and in `standards.json` every rule of the engineering standards with its check
- `scripts`: checks and device tests

Building needs JDK 21, plus the Android SDK 37 for the app.

```sh
./gradlew :android:assembleDebug                    # app
APP_PASSWORD=change-this-password ./gradlew -PskipAndroid :server:run
cd web && npm ci && npm run dev                     # web page with live reload
```

## License

Task Calendar is licensed under the [Apache License 2.0](LICENSE). Copyright 2026 yyan115. Third-party notices are in [NOTICE](NOTICE).
