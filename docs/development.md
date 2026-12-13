# Development

The repo has four modules.

- `core`: date rules and sync rules shared by the app and the server
- `server`: Ktor and SQLite
- `web`: React
- `android`: Kotlin and Compose

Building needs JDK 21, plus the Android SDK 37 for the app.

```sh
./gradlew -PskipAndroid :core:test :server:test     # rules and API
./gradlew -PskipAndroid :core:mutationTest          # mutation tests of the rules
./gradlew :android:assembleDebug                    # app
APP_PASSWORD=dev ./gradlew -PskipAndroid :server:run
cd web && npm ci && npm run dev                     # web page with live reload
```

Pull requests run the unit and mutation tests, the app tests on Android 12 to 17 on emulators, the browser tests, and CodeQL.
