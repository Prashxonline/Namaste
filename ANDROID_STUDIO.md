# Open in Android Studio

1. **File > Open** and pick this folder (the one containing `settings.gradle`).
2. Use Android Studio **Koala (2024.1.1) or newer** (AGP 8.5.2, Gradle 8.7 wrapper).
3. Gradle JDK must be **17** (Settings > Build Tools > Gradle > Gradle JDK). The project is preset to the
   JDK Android Studio uses to run Gradle; if that isn't 17, change it there.
4. Install SDK Platform **34** and Build Tools **34.x** via SDK Manager. Android Studio creates
   `local.properties` (`sdk.dir`) itself; it is git-ignored.
5. Wait for Gradle sync, choose the **app** run configuration and a device (API 26+), then Run.

Debug builds are non-debuggable by default for speed. To attach the debugger, add
`-PnoobDebuggable=true` under Settings > Build Tools > Gradle > Gradle VM options... or run
`./gradlew assembleDebug -PnoobDebuggable=true`. Better: add it to your user-level
`~/.gradle/gradle.properties` as `noobDebuggable=true`.

Unit tests: right-click `app/src/test` > Run Tests, or `./gradlew testDebugUnitTest`.
Release signing: create `keystore.properties` at the repo root (see `app/build.gradle`); never commit it.
