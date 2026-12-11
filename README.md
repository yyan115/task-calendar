<p align="center">
  <img src="docs/branding/icon.png" width="96" alt="Task Calendar icon">
</p>

<h1 align="center">Task Calendar</h1>

<p align="center">A calendar for Android where tasks stay on your list until you do them.</p>

<p align="center">
  <a href="https://github.com/yyan115/task-calendar/actions/workflows/ci.yml"><img src="https://github.com/yyan115/task-calendar/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="https://github.com/yyan115/task-calendar/releases"><img src="https://img.shields.io/github/v/release/yyan115/task-calendar" alt="Release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/yyan115/task-calendar" alt="License"></a>
</p>

Task Calendar is for things that come back: filters to change, plants to water, bills, appointments. Events work like in any calendar app. Tasks stay on your schedule until you mark them done or skip them, and a repeating task can count its next date from the day you actually did it, so "every 3 months" stays three months apart. Each task keeps a history of when it was done or skipped, with an optional note.

The app works on its own. If you want your phones and a web page to share one calendar, you can run the small server from this repo and connect it in Settings.

> [!NOTE]
> This app is currently **VERY** work in progress. Expect many features to change between versions.

<p align="center">
  <img src="docs/screenshots/calendar.png" width="23%" alt="Month view with the names of tasks and events in each day">
  <img src="docs/screenshots/week.png" width="23%" alt="Week view with items placed at their times">
  <img src="docs/screenshots/task.png" width="23%" alt="A task with its next date and history">
  <img src="docs/screenshots/schedule-dark.png" width="23%" alt="Overdue, today and upcoming items in the dark theme">
</p>

## Install

Get the latest APK from the [Releases](https://github.com/yyan115/task-calendar/releases) page and open it. It needs Android 12 or later. Android will ask you to confirm that the app you downloaded it with (a browser or a file manager) may install apps.

Every release is signed with the same certificate, and the checksum of its APK is in `SHA256SUMS`. The certificate fingerprint is:

```text
SHA-256  3F:40:41:9A:69:70:FD:AF:C6:1E:8C:17:33:27:0F:62:BF:C0:DD:12:6D:13:2A:FF:05:D2:F7:11:73:CB:0A:03
```

## Using it

On the first start the app asks for notifications and unrestricted battery use, so that reminders arrive on time. You can skip this and change it later in Settings, Permissions.

Tap + to add a task or an event. Tap a day in the month to see its list, and tap the circle next to a task to mark it done. The menu next to a task skips it or finishes it with a note. Open a task to see its history. The button in the top bar switches between month, week and day, and tapping the title jumps to any month or date. For the home screen widget, press and hold the home screen and choose Widgets.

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
cp .env.example .env    # set APP_PASSWORD
docker compose up -d --build
```

In the app, open Settings, Server, enter the server address and password, and sign in. Put `http://` in front of a plain HTTP address. The web page has the same views and themes as the app. It is at `http://<server>:8080`, and `HOST_PORT` in `.env` changes the port. Dates and notification times follow the phone or browser, and `TZ` only sets the time zone of the server logs.

If the server is reachable from the internet, put it behind a reverse proxy with HTTPS. After 10 wrong passwords from one address, sign-in is refused for 5 minutes.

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

There are no ads, analytics or accounts. The app connects to nothing unless you enter a server, and the server connects to nothing else. The app asks for no location, contacts, storage or camera access. Android backup is turned off for the app, so use Settings, Data to export a copy.

## Build

The repo has four modules: `core` (date rules and sync rules shared by the app and the server), `server` (Ktor and SQLite), `web` (React) and `android` (Kotlin and Compose). Building needs JDK 21, plus the Android SDK 37 for the app.

```sh
./gradlew -PskipAndroid :core:test :server:test     # rules and API
./gradlew -PskipAndroid :core:mutationTest          # mutation tests of the rules
./gradlew :android:assembleDebug                    # app
APP_PASSWORD=dev ./gradlew -PskipAndroid :server:run
cd web && npm ci && npm run dev                     # web page with live reload
```

Pull requests run the unit and mutation tests, the app tests on Android 12 to 17 on emulators, the browser tests, and CodeQL.

## License

Task Calendar is released under the [Apache License 2.0](LICENSE). You can use, change and redistribute it, including commercially, as long as you keep the license and copyright notice. Third-party notices are in [NOTICE](NOTICE).
