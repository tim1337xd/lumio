Third beta: a Plain HUD theme and keys on mouse buttons.
For Minecraft 26.2 and 26.3, with Fabric Loader 0.20.1 or newer.
Needs Fabric API and Java 25.

<img src="https://github.com/tim1337xd/Lumio/raw/v1.0.0-beta.3/docs/readme/release.png" alt="Lumio 1.0.0 Beta 3 · Minecraft 26.2 · 26.3 · Fabric · Java 25" width="100%">

## Download

| Minecraft | File | Needs |
|---|---|---|
| 26.3 | [lumio-1.0.0-beta.3-26.3.jar](https://github.com/tim1337xd/Lumio/releases/download/v1.0.0-beta.3/lumio-1.0.0-beta.3-26.3.jar) | Fabric API 0.165.0+26.3 |
| 26.2 | [lumio-1.0.0-beta.3-26.2.jar](https://github.com/tim1337xd/Lumio/releases/download/v1.0.0-beta.3/lumio-1.0.0-beta.3-26.2.jar) | Fabric API 0.161.0+26.2 |

Playing SkyBlock? Get the [Lumio: Hypixel SkyBlock](https://github.com/tim1337xd/Lumio-SkyBlock/releases/tag/v1.0.0-beta.3) add-on too.

## Highlights

- **A new HUD theme**, Plain: the panels' text only, over the game, each panel as wide as its text, sharp letters and icons with a dark outline that grows over a bright sky or snow.

## All changes

<details>
<summary><b>Added</b> 4</summary>

- A new HUD theme, Plain: the panels' text only, over the game, each panel as wide as its text, sharp letters and icons with a dark outline that grows over a bright sky or snow.
- A note on Home when Minecraft 26.3 may crash while starting, with the launcher option that avoids it.
- Home has a button for Lumio on GitHub: it shows the address first and opens it in your browser only when you say so.
- Keys can be set to mouse buttons: middle click, Mouse 4, Mouse 5 and more, also together with Ctrl, Shift or Alt.

</details>

<details>
<summary><b>Changed</b> 9</summary>

- Better performance: the menu's fonts take far less memory, and starting the game does less.
- Lyrics in the world: in the sky when you look up at it, else in free air or on screen, as bright everywhere; blocks can hide them, repeated lines light up again, a calm, even glow in both looks.
- With an inventory or chat open, the panels you can click come up bright while the mouse is over them, and the inventory still lies over them.
- Info bar: it holds still while its values change and nothing sticks out of it; the frame rate reads the limit, long song names scroll; long scoreboard lines shorten large amounts before they cut.
- Waypoints: labels stay at their marker and hold still when you jump, a farther one fades where two meet; sharp in either font, all show through walls, shared look under All waypoints.
- HUD elements keep the size and place you gave them, with better first ones at GUI scale 3 and 4; "Reset place" in the HUD editor and in Edit position of the notifications puts them back.
- Settings: every sheet is one list with sections, not tabs; fewer texts and names said twice; the search says where a setting is and opens it there; red buttons ask for a second click.
- Always on now: chat links and search, the main menu's song cover, ad-libs in brackets, a steady player list, walk effects bright at night; the cinematic camera keeps the edges bright.
- Safer by default: chat links follow the game's Web Links option; a config from someone else, or copied in by hand, asks before it turns on what sends or acts on your clicks; Spotify links ask first.

</details>

<details>
<summary><b>Fixed</b> 9</summary>

- Waypoints show through leaves, glass and water in front without crashing with improved transparency, and "+ Waypoint" shows on coordinates in public chat too.
- Tooltips and outlines: a long tooltip keeps its place while you scroll and small touchpad turns count; outlines around mobs no longer flash or keep wrong colors (Vulkan).
- Minecraft font: panels grow where their texts need the room, names in them have a clean shadow, the text above the hotbar is whole at small sizes, and Home's labels stay in their cards.
- Chat tabs: a message that comes while another tab is open is there when you open its own, and each tab keeps its own history; the repeat counter starts over after a clear.
- An error in one feature no longer closes the game: that feature stays off until the next start, and everything else keeps running; a server's resource pack is no longer loaded again after a lobby.
- A damaged file of waypoints, favorites, keys or settings is kept as a backup; keys you set are no longer lost after a game start without Lumio or its add-on; a key is no longer listed twice.
- The settings search only lists what it can open, and every result opens its setting, also on a sheet or a sub-page; a slider's value no longer runs into its track; What is new no longer cuts lines.
- The main menu's Song card switch works again: turned off, the music card is hidden; a click on a notice, the music player or a mouse keybind over an inventory never throws or clicks there.
- Safer: chat, server texts, files, shared configs, music data and updates are checked more strictly, a loaded config keeps your layouts, and the debug log leaves out other players' names.

</details>

## Good to know

<details>
<summary><b>Minecraft 26.3 crashes while starting</b> · a Java option fixes it</summary>

Minecraft 26.3 can crash while starting on some PCs, also without Lumio: add `-XX:StackShadowPages=32` to the Java arguments in your launcher.

</details>

<details>
<summary><b>Check your download</b> · SHA-256 and signature</summary>

| File | SHA-256 |
|---|---|
| `lumio-1.0.0-beta.3-26.3.jar` | `772ddded09d19407bf4dd0f7072d45f3665df0477823190a4027b7b2f722c994` |
| `lumio-1.0.0-beta.3-26.2.jar` | `a5f4d80264fd14c98f0969ab0ccc5cb648797e7fcc246d73d5f9d424cda028f2` |

Each jar has its `.sig` beside it: the jar's Ed25519 signature, which Lumio's updater checks against the key built into Lumio before it installs an update.

</details>

**Full changelog:** [v1.0.0-beta.2...v1.0.0-beta.3](https://github.com/tim1337xd/Lumio/compare/v1.0.0-beta.2...v1.0.0-beta.3)
