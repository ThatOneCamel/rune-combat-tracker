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

## Debug log

`./gradlew run` also loads **Combat Tracker Debug Log**, which is among the test sources and is not
part of the released plugin. It is off until enabled in the plugin list. It records attack, prayer,
projectile, experience, hitsplat and open-interface timing to
`.runelite/rune-combat-tracker/debug/`, one file each time it is enabled. It names creatures and your
equipped items, but no players, and records no chat.

## Switched-off features

Both are built and held back by flags in `Features`.

### Multiplayer

Showing party members' damage has not been tested with a second player. The 'Others' total, rank,
damage share and list of players are off with it. While off, nothing is sent or received. To turn it
on, follow the note on `Features.MULTIPLAYER`. Party sharing also needs RuneLite's Party plugin,
which supplies member names. Update the README when this ships, including its privacy section.

### Offensive prayer uptime

Only the crossbow and Twinflame staff attack animations are recognised. While off, attacks are not
counted and its setting is hidden. To turn it on, set `Features.PRAYER_UPTIME` to true and remove
`hidden = true` from `trackUptime`. Use the debug log to find other weapons' attack animations, and
check whether RuneLite has named constants for them.

## Older fight logs

Builds from before the move to the plugin data folder saved to `.runelite/rune-combat-tracker/`.
Those files are not moved.
