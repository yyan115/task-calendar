# Server

The server is optional. It keeps one copy of your calendar so several phones and a web page can use it, and it needs Docker with Compose.

## Setup

```sh
git clone https://github.com/yyan115/task-calendar.git
cd task-calendar
cp .env.example .env    # set APP_PASSWORD
docker compose up -d --build
```

In the app, open Settings, Server, enter the server address and password, and sign in. Put `http://` in front of a plain HTTP address.

## Web page

The web page has the same views and themes as the app. It is at `http://<server>:8080`, and `HOST_PORT` in `.env` changes the port.

Dates and notification times follow the phone or browser, and `TZ` only sets the time zone of the server logs.

## Internet access

If the server is reachable from the internet, put it behind a reverse proxy with HTTPS. After 10 wrong passwords from one address, sign-in is refused for 5 minutes.

## Backup and restore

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

## Update

```sh
git pull
docker compose up -d --build
```
