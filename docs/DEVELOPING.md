# Developing Rune Combat Tracker

The [README](README.md) is the player guide. Coding and Plugin Hub rules are in
[AGENTS.md](AGENTS.md).

## Running it

Requires JDK 11 or newer.

Build and run the tests:

```powershell
./gradlew build
```

Start a developer-mode client with the plugin loaded:

```powershell
./gradlew run
```

The development client uses the same `.runelite` folder as your normal client, including your
profile and installed Plugin Hub plugins. Close the normal client first so the two do not compete
over settings.

### Logging in with a Jagex account

The development client does not need the Jagex Launcher. The first time:

1. In the client's sidebar, open the Jagex sign-in panel.
2. Click **Add Jagex Account** and complete the sign-in window.
3. Select your character.
4. Click **Play Now** on the login screen.

On later runs, select your character and click **Play Now**. See RuneLite's
[Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) guide.
If you have a `.runelite/credentials.properties` file from the older setup method, the guide
recommends deleting it.