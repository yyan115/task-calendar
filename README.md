<p align="center">
  <img src="docs/branding/icon.svg" width="96" alt="Task Calendar icon">
</p>

<h1 align="center">Task Calendar</h1>

<p align="center">A self-hosted calendar for Android and the web, with tasks that keep their history.</p>

<p align="center">
  <a href="https://github.com/yyan115/task-calendar/actions/workflows/ci.yml"><img src="https://github.com/yyan115/task-calendar/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="https://github.com/yyan115/task-calendar/releases"><img src="https://img.shields.io/github/v/release/yyan115/task-calendar?include_prereleases" alt="Release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/yyan115/task-calendar" alt="License"></a>
</p>

Keep recurring jobs and appointments in one calendar. Mark a task as done or skipped, and see later when you last did it. Your data stays on your phone and on your own server.

> [!NOTE]
> Task Calendar is in early development, so features may change between versions. If you find a bug or have an idea for a feature, please open an issue. Your feedback is welcome!

<p align="center">
  <img src="docs/screenshots/calendar.png" width="23%" alt="Month view with the names of tasks and events in each day">
  <img src="docs/screenshots/day.png" width="23%" alt="List of a day with buttons that mark tasks as done">
  <img src="docs/screenshots/task.png" width="23%" alt="A task with its next date and history">
  <img src="docs/screenshots/agenda-dark.png" width="23%" alt="Agenda of overdue, today and upcoming entries in the dark theme">
</p>

<p align="center">
  <img src="docs/screenshots/web.png" width="93%" alt="Web page with the month and the selected day">
</p>

## Features

**Tasks and events**

- Events notify you. Tasks stay due until you mark them as done or skip them.
- One-off or repeating, all day or at a time, every day, week, month, year or a custom interval.
- A repeating task keeps a fixed schedule or counts from the day you complete it.
- History records when each task was due, when you completed or skipped it, and your remark.
- A missed task stays overdue and is listed once.

**Calendar**

- A month view with names in each day, a list for each day and an agenda.
- Side by side month and day on tablets, unfolded phones and desktop browsers.
- Light and dark themes.

**Android**

- Notifications that work offline, with Done and Skip buttons.
- A home screen widget with overdue and upcoming entries.
- Works without a server, and syncs with one when you add it.

## Install

Download the APK from the [newest release](https://github.com/yyan115/task-calendar/releases) and open it. Task Calendar needs Android 12 or later. Android may ask you to allow installs from your browser or file manager.

To receive updates automatically, add `https://github.com/yyan115/task-calendar` to [Obtainium](https://obtainium.imranr.dev/) and turn on **Include prereleases**.

Releases are signed with one certificate. Compare it with the fingerprint below before you install, for example with [AppVerifier](https://github.com/soupslurpr/AppVerifier).

```text
SHA-256  3F:40:41:9A:69:70:FD:AF:C6:1E:8C:17:33:27:0F:62:BF:C0:DD:12:6D:13:2A:FF:05:D2:F7:11:73:CB:0A:03
```

Each release also includes a `SHA256SUMS` file.

For sync, open **Settings** in the app, enter the server address and password, then **Sign in**. Type `http://` in front of a plain HTTP address. For the widget, press and hold the home screen, then choose **Widgets**.

If notifications arrive late, open **Settings**, **Battery settings** and allow unrestricted battery use. Force stopping the app in the system settings cancels its reminders until you open it again.

## Server

The server needs Docker with Compose.

```sh
git clone https://github.com/yyan115/task-calendar.git
cd task-calendar
cp .env.example .env    # set APP_PASSWORD
docker compose up -d --build
```

The web page is at `http://<server>:8080`. Set `HOST_PORT` in `.env` to use another port. Dates and notification times follow the phone or browser, and `TZ` only sets the time zone of the server logs.

If the server is reachable from the internet, put it behind a reverse proxy with HTTPS. After 10 wrong passwords from one address, sign-in is refused for 5 minutes.

### Backup and update

The data is one SQLite database in the `data` volume.

```sh
# Backup, into a folder that does not exist yet
docker compose stop
docker compose cp task-calendar:/data ./backup
docker compose start

# Restore
docker compose stop
docker compose run --rm --user root --entrypoint sh task-calendar -c 'rm -f /data/*'
docker compose cp ./backup/. task-calendar:/data
docker compose run --rm --user root --entrypoint chown task-calendar -R app /data
docker compose start

# Update
git pull
docker compose up -d --build
```

## Privacy

Task Calendar has no ads, analytics, crash reporting or account with a third party. The app connects only to the server that you enter, and the server connects to nothing.

- The app asks for notifications. It requests no location, contacts, storage or camera permissions.
- The server reads the password from its settings and stores only your calendar. The app stores a sign-in token, not your password.
- Android backup excludes the data of the app. Your server holds the copy.

## Development

| Directory | Contents |
|-----------|----------|
| `core`    | Model, date rules, notification planning and sync rules, shared by the server and the app |
| `server`  | Ktor REST API and SQLite storage |
| `web`     | React and TypeScript web page |
| `android` | Kotlin app with Compose, Room, alarms and widget |

You need JDK 21, and for the app the Android SDK with API 37.

```sh
./gradlew -PskipAndroid :core:test :server:test     # rules and API
./gradlew -PskipAndroid :core:mutationTest          # mutation testing of the rules
./gradlew :android:assembleDebug                    # app
APP_PASSWORD=dev ./gradlew -PskipAndroid :server:run
cd web && npm ci && npm run dev                     # web page with live reload
```

Every pull request runs:

- Unit and API tests, date rules over thousands of generated cases and mutation testing
- App tests on Android 12 to 17, with gesture and three-button navigation
- Layout checks on six screen sizes, three font sizes, light and dark, portrait and landscape
- Notification checks with the app closed, offline, after restart, update, time zone and daylight saving changes, and with battery saver
- Update checks from the previous release for the app and the server
- Browser tests on Chromium, Firefox and WebKit with accessibility checks
- Docker Compose, lint, wording and CodeQL checks

## Releases

Version numbers follow [Semantic Versioning](https://semver.org). Changes are listed in [CHANGELOG.md](CHANGELOG.md), and the steps to cut a release are at the top of [the release workflow](.github/workflows/release.yml).

## License

[Apache-2.0](LICENSE)
