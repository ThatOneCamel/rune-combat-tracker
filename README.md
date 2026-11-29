# Rune Combat Tracker

A damage meter for your own attacks, with a small overlay for live numbers and a side panel that
breaks down each fight.

## Features

- **Overlay:** fight time, DPS, highest hit and swings at a glance. Hover for more detail.
  - Tweak the overlay to your liking, customize the color, sizing, what details are displayed etc.
- **Side panel:** your recent fights, with full stats, a DPS-over-time graph, and recent hits.
- **Extra tracking:** poison, venom and burn damage, prayer points and ammunition.
- **Fight logs:** optionally saved on your computer.

![The overlay: the Encounter bar above the player bar](docs/images/overlay.png)

![Details shown when hovering over the player bar](docs/images/overlay-hover-details.png)

## Using the overlay

| To do this | Do this |
|---|---|
| Move it | Alt-drag it |
| Resize it | Alt-drag an edge, or change **Size** in the settings |
| See more detail | Hover over your bar or the Encounter bar |
| End the fight | Shift+right-click it and choose **End fight** |

In the settings you can:

- Hide, compact or detach the **Encounter bar**, and choose what it shows.
- Hide or compact your **player bar**, and change its size, colour and the stats in its bottom corners.
- Change the font, alignment and opacity.
- Keep the overlay always visible, or hide it after a fight and while menus are open.

## Side panel

| Button | What it does |
|---|---|
| **End fight** | Ends the current fight |
| **Clear** | Clears the listed fights, after asking. Saved logs are kept. |
| **Log path** | Copies the log folder's location to paste into your file browser |
| **Keep last fight** | Adds your latest non-boss fight to the list, and to the logs if saving is on |

## Fights

A fight starts with your first hit and ends after 15 seconds without one. You can change this in the
settings.

By default, only boss fights are listed in the side panel and, if saving is on, logged. Other fights still show on the
overlay. Turn off **Sidebar and logs: bosses only** to include them all. If a boss is not
recognised, add its name to **Additional bosses to track**.

## How the numbers work

| Number | Meaning |
|---|---|
| **Fight time** | Starts with your first hit and stops when what you are fighting dies, or when the fight ends. This is separate from the game's kill time. |
| **DPS** | Your damage divided by time. It updates when you hit and when the fight ends. |
| **Swings** | Your damage hitsplats, including zeroes. |
| **Accuracy** | The share of swings that did more than 0. It is not your in-game hit chance. |
| **Highest hit** | Your biggest hit in the fight. |
| **Max hits rolled** | How many of your hits the game marked as max hits. |

- Magic splashes are **not** counted.
- Poison, venom and burn are shown separately as **DoT damage** and are not part of your DPS.
- Ammunition covers arrows, bolts and thrown weapons. It does not cover runes or item charges, and ammunition you pick back up is not subtracted.

## Logs

Fight logs are off by default. Turn on **Save fight logs** to save listed fights in:

```
.runelite/plugin-data/rune-combat-tracker/
```

Logs include your character name and details of each fight. They are kept until you delete them.