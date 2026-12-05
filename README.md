# Task Calendar

A calendar with reminders and tickable tasks, for Android and the web, with data on your own server.

## Features

- Month view, day list and due list (Overdue, Today, Upcoming).
- Two entry types, one-off or repeating, all day or timed:

  | Type     | Notification | Done and Skip | History |
  |----------|--------------|---------------|---------|
  | Reminder | Yes          | No            | No      |
  | Task     | Yes          | Yes           | Yes     |

- History records the due date, the date ticked, the result and an optional remark.
- Android notifications work offline, with Done and Skip buttons.
- Home screen widget for overdue and upcoming entries.
- Sync between several phones and the web page. The phone app also works without a server.

## Rules

- A missed task stays overdue until it is done or skipped. It is listed and notified once.
- Each repeating task calculates its next date in one of two ways:
  - **Fixed schedule:** the first date in the series after both the due date and the day you tick it.
  - **From completion date:** one interval after the day you tick it.
- Repeats shorter than four weeks default to a fixed schedule. Longer ones default to the completion date.
- Changing the date, repeat or type of a task restarts its schedule from the date in the form. History is kept.
- A phone only notifies entries that came due after the app was installed on it.

## Server

Requires Docker with Compose.

```sh
git clone https://github.com/yyan115/task-calendar.git
cd task-calendar
cp .env.example .env    # set APP_PASSWORD, and TZ if wanted
docker compose up -d --build
```

The web page is at `http://<server>:8080`. Change `HOST_PORT` in `.env` to use another port.
Dates and notification times follow the phone or browser. `TZ` only sets the time zone of the server logs.

If the server is reachable from the internet, put it behind a reverse proxy with HTTPS.
After 10 wrong passwords from one address, sign-in is refused for 5 minutes.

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

## Android app

Requires Android 12 or later.

1. Download the APK from the [Releases page](https://github.com/yyan115/task-calendar/releases) and install it.
2. Allow notifications.
3. For sync, open **Settings**, enter the server address and password, then **Sign in**.
   Type `http://` in front of a plain HTTP address.
4. For the widget, press and hold the home screen, then **Widgets**, then **Task Calendar**.

If notifications arrive late, open **Settings**, **Battery settings**, and allow unrestricted battery use.
Force stopping the app in the system settings cancels its reminders until it is opened again.

Changes from other devices arrive when the app is opened, and about every 15 minutes in the background.

## Development

| Directory | Contents                                               |
|-----------|--------------------------------------------------------|
| `core`    | Model, date rules, notification planning and sync rules |
| `server`  | Ktor REST API and SQLite storage                       |
| `web`     | React and TypeScript web page                          |
| `android` | Kotlin app with Compose, Room, alarms and widget       |

`core` is shared by the server and the app, so each rule exists once.

```sh
./gradlew -PskipAndroid :core:test :server:test     # rules and API
APP_PASSWORD=dev ./gradlew -PskipAndroid :server:run
cd web && npm ci && npm run dev                     # web page with live reload
```

CI runs the unit tests, browser tests, a Docker Compose check, and app tests and device checks on
Android 14, 16 and 17 emulators.

## Releases

Push a version tag. The release workflow builds a signed APK, starts it on an emulator and publishes it.
Version numbers follow [Semantic Versioning](https://semver.org). The app is in 0.x while it is still changing.

```sh
git tag v0.2.0
git push origin v0.2.0
```

The signing key is in the repository secrets `KEYSTORE_BASE64` and `SIGNING_PASSWORD`.
Keep your own copy. Android only installs an update that is signed with the same key.
