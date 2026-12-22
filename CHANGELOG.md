# Changelog

The in-game changelog (Settings → About) is generated from `src/main/resources/assets/lumio/changelog.txt`.

## 1.0.0-beta.5 (2026-12-22)

### Fixed
- The game no longer crashes on 26.3 when the first world of a session has no sky like the overworld's (the Nether, the End, or a server's lobby of that kind): the game has worked out no sky color then, and Lumio read it all the same, with its Sky on or off. The sky is now left as the game has it until there is one.
- The game no longer crashes in the first frame of a world next to Polydium (26.3 with Vulkan), which draws the sky after the terrain, where Lumio's sky cannot make its pictures. While Lumio's sky is on, Polydium is asked to leave the sky in its place, so both work; and nothing of Lumio sends a picture to the graphics card any more while another mod is in the middle of drawing.
- The game no longer stops while starting next to ImmediatelyFast 1.17.2: that version speeds up the same part of the HUD drawing as Lumio does, in the same place, and only one of the two can take it. Lumio now leaves it to ImmediatelyFast when it is there (and keeps its own speedup without it or with that ImmediatelyFast feature off).
- With the Inventory screen module off, the player's inventory is the game's own again: once the styled inventory had been open, its slots stayed 5 pixels lower (the hotbar 10) until the next join, so items, clicks and the highlight were beside the slots of the picture. Switched off while the inventory is open, the window's size and place and the recipe book button come back at once too.
- Typing works on 26.3 in the name of the new waypoint card and in the values and hex codes of the Customize sheet of the Colored theme: there the game only hands on typed characters while a field asks for them on every frame, and these two never did.
- Zoomify's zoom works next to Lumio: Lumio ended the calculation of the field of view early on every frame, also with the cinematic camera off, so what another mod changes there after it was never reached. Both apply now; a running film keeps its own field of view, also when it starts zoomed in.

## 1.0.0-beta.4 (2026-12-08)

### Changed
- Better performance with the inventory or a menu open: the glow around the held item (Radiance) is made again only when the item, its pose, the camera or the look change, not on every frame; and the glass and glow of HUD panels that an open window (the menu, the storage overlay) hides completely are no longer drawn behind it.
- A main menu that another mod (such as a modpack's, which shows its own instead of the game's) or a resource pack (its own logo or panorama) brings is left completely as it is: Lumio's main menu does not take its place, and its buttons, background and lists keep their own look. The Main menu setting keeps its value and says which mod or pack provides the main menu.

### Fixed
- The shared background of the panels (info bar, hotbar, chat) and of the menu's window no longer flickers or goes missing, as a player's clip of beta.3 showed in the Colored theme: each pane now brings what its background is made of with its own draw, the glass and the Colored theme keep the values of the frame before to fall back on when an upload comes empty, and panes beyond the glass's places (more than 250 in one frame) are still drawn.
- The glass of the panels and the menu works again on OpenGL with NVIDIA graphics cards: since the fix above, its shader used a name that this driver refuses, and the panels and the menu had no background at all there.
- Next to Gnetum (a mod that keeps the HUD as a picture and draws it anew only now and then) the panels and the menu no longer flicker: the parts of the HUD with Lumio's glass are drawn in every frame. Elements Gnetum is set to always keep stay kept. Nor does the glow of the hotbar and the info bar change for a few frames when a screen such as the inventory opens or closes: Gnetum then runs the HUD a second time in the frame and drops the first run, and the second run now starts as if it were the first.
- Buttons that another mod draws with its own background (such as a modpack's main menu) no longer lose their text: Lumio's menu buttons left out the game's label also for buttons whose look they did not draw.

## 1.0.0-beta.3 (2026-12-06)

The third beta. Lumio tells you about it in game; Update installs it when you close the game.

### New

- **Plain**, a new HUD theme: the panels' text only, over the game, each panel as wide as its text, with sharp letters and icons in a dark outline that grows over a bright sky or snow.
- **A note on Home** when Minecraft 26.3 may crash while starting, with the launcher option that avoids it.
- **GitHub** on Home, also found by the settings search: a click shows the address first, and your browser opens it only when you say so.
- **Keys on mouse buttons**: middle click, Mouse 4, Mouse 5 and more, also together with Ctrl, Shift or Alt.

### Changed

- **Better performance**: the menu's fonts take far less memory, and starting the game does less.
- **Lyrics in the world** stand in the sky only while you look up into a piece of open sky large enough for them. Else they stand upright in free air in front of you, nearer where something is in the way, never in or under the ground. Where not even that is free (a narrow tunnel), the line shows with the song in the info bar or player until there is room again.
- **Lyrics in the world**: a switch, "Show through blocks" (on, as before). Off, blocks hide them like anything else, and every line starts where you see all of it.
- **Lyrics in the world** are as bright everywhere: before bright ground and sky they turned dark and lost their glow; they keep their light color and the glow now, with a thin shadow where it is bright.
- **Lyrics in the world, Glow**: the three choices look different. "Sung word" is the glow of that one word only (the classic look kept it under the whole sung part of the line), "Whole text" the same soft glow around every word, all the time: the sung word gets no burst of glow and no swell, it only fills in, softly. With "Sung word" the glow comes in and goes softly from word to word, and as a line is sung again where it stands nothing flashes. The glow reaches farther, and shows by day. In the Classic look the glow of the words not being sung was too faint to be seen before a lit wall or a colorful sky such as Molten (only the sung word seemed to glow); it is clearly stronger now.
- **Repeated lyrics**: a line sung again while it still stands stays where it is and lights up again word by word, however often it comes back, in the world, the info bar and the players.
- **Panels you can click** come up bright while the mouse is over them with an inventory or chat open, and the inventory still lies over them.
- **Scoreboard**: a line too long for its width writes its large amounts short before it cuts anything, always with K, M and B like the rest of the scoreboard; a number right after a color code is read without the code's digit.
- **Frame rate**: with a frame limit on it read a little under it all the time (237 at 240); while the game runs at its limit, or at the display's rate with VSync, that number shows. The info bar, Home and the party answer show the same.
- **Info bar**: it holds still while its values change: every value keeps the room of what it usually shows at its longest, also the time after the SkyBlock date and the direction after the coordinates, and gives room back only after a while, smoothly. The coordinates keep the digits in use and their sign and no more, so the gap before them is gone. Nothing runs over the bar's edge: it is as wide as the screen at most, and then its elements give way, the song first, then texts in a shorter form (the date without its first word, then the time alone), then cut texts, the frame rate's line, and last whole elements from its end. The Stacked style grows with its longest value.
- **Info bar**: paused, the song shows its artist, or its album, beside the title; a name too long for the bar scrolls gently along, pausing at its start each round.
- **Waypoint labels** stay where they belong and hold still: centered over their marker (beside it while its beam is on), whole, also while you jump or walk. They never move aside or shrink to their distance for another label any more. Where two overlap, the one whose marker is farther away fades out in its place and comes back once they are apart; it starts only after they overlap by more than 2 pixels for 0.4 s and comes back only after they are 3 pixels apart for 0.45 s (a jump keeps you up for about 0.4 s), fading out in 0.15 s and back in 0.2 s, so nothing blinks while you jump. The label the line leads to (a route's next point, the Diana guess with the warp hint) and a place a player posted never fade. A label's size and metres are measured from the ground you jumped from, so they no longer change in a jump (in Lumio's font a tiny size change could make a text a tenth wider for a moment). They read as one line, "Guess · 77 m", with a dot between the name and the distance, and are measured in the font and at the size they are drawn in, so they stand centered above their marker in Lumio's font and in the Minecraft font; in the Minecraft font a label grows and shrinks in whole pixels and stays sharp. In both fonts a label stands on whole screen pixels, so no letter loses a row or a column. Text measured in one font is never used in the other: switching the font, changing the GUI scale or loading resource packs measures every label, panel and chat time again. Their shadow is a crisp drop of whole screen pixels, no soft glow behind the text any more (far away it smeared larger than the text).
- **Waypoint settings** are tidier: 35 settings became 16. A group's settings fit on one screen in two columns (route and look), showing only the rows that apply; label size, label background, strength, chat waypoints and the keys are under All waypoints, first in the list. Everything removed keeps the look it had by default; only lines between the points of a group that shows all points at once are gone (the line is a route's). Every waypoint now shows through walls with its label and beam (yours, those from chat and those players share), so the "Through walls" switch is gone; a place posted in chat gets a slim beam. A whole-block marker (the Diana markers, corpses) is the real block at its real size at any distance: far away it simply gets small, with nothing drawn around it. Its label keeps its readable size and stands over the block, or beside it while the beam is on.
- **HUD editor**: nothing changes an element's size or place by itself any more; what overlaps or reaches past the screen stays there. "Fit to screen" and the automatic shrinking and moving are gone. The sizes to pick are 0.6, 0.8, 1.0, 1.2 and 1.4 for every element, the music player too; a size in between that you set stays. "Reset place" on an element's card in the HUD editor brings it back, also from off the screen, and a right-click in the Elements list opens its card. Elements that were only shrunk or moved on screen show at the size and place you set.
- **Red buttons** that reset or delete something ("Start over", Spotify's "Disconnect") ask for a second click within 4 seconds.
- **Settings sheets** are one list with sections instead of tabs; only Menu settings and the Dungeons page keep theirs. Small Advanced pages are gone, their rows stand in their sections. The line under a sheet's title and texts that said something twice are gone, some names are shorter; the search finds rows by their old names too, says which page a setting is on and opens it there.
- **Places on the screen** are reset in the HUD editor: "Reset place" puts an element back and keeps its size and look. "Reset position" on the Look sheets, in Chat and in Music is gone, and so is "Back to theme default" (the row "Look" does it). Notifications have the button in "Edit position".
- **Always on now**, without a setting: Chat › Clickable links (the game still asks before it opens one) and Search, Main menu › Song cover, Music › Adlibs in brackets, Player list › Steady size (it shrinks after 10 seconds, "Shrink after" is gone too), Walk effects › Bright at night.
- **Trails**: a new installation starts with 40 at once at most, within 48 blocks (it was 64 and 128). "Max trails" and "Max distance" are under Advanced, and what you set there stays.
- **Cinematic camera**: the vignette, the darkened edges of the picture, is gone with its switch.
- **Info bar**: the row "Exact width" is gone; a width set there stays until you pick Small, Medium or Large.
- **Features made of parts** (Corpses): switched off and on again, the parts that were on come back.

### Fixed

- **Outline colors**: with Vulkan, outlines around mobs could flash or keep a wrong color when letters were drawn for the first time in the same frame (seen on a Mac; whether it shows on Windows depends on the graphics driver). Every texture Lumio fills is now sent from a place the graphics card can copy from.
- **Item tooltips**: a long one no longer jumps back to the top while you scroll when the server changes the item under the mouse (a counter or timer in its lines); another item starts at the top, an equal one in another slot too; small touchpad turns add up instead of being lost.
- **Minecraft font**: bold names in panels have a clean shadow (a darker copy with other letter places lay behind them), texts are measured and cut as wide as they are drawn, a panel's title stays whole and its status gives way, and the text above the hotbar is no longer cut at small sizes. The labels of Home's status cards stay inside them with settings open beside the page: where one has no room it is shortened ("Config in use" to "Config", "Features on" to "Features").
- **Add-on outlines** (the SkyBlock add-on's highlights): Lumio's own outline is drawn as part of each entity's own draw, from the same place and pose in the same frame, and hidden pixel by pixel by anything in front of it. It is laid only in a frame where the game drew its outlines anew: before, a frame in which another mod (Sodium's entity culling) asked whether a mob glows but the frame did not draw the mob laid the last frame's outlines again, at their old places, which after a teleport looked like outlines at wrong places. When the outline cannot be drawn (a shader that did not compile), such an entity gets no outline at all instead of the game's glow through walls.
- **Waypoints** show through leaves, glass and water in front, and no longer crash the game with improved transparency. "+ Waypoint" shows on coordinates in every chat: public lines with a SkyBlock level and emblem before the name had none; the text after "|" ("x: 1, y: 2, z: 3 | Sphinx") names the waypoint. An add-on's beam (the Diana guess, rare mobs shared in party chat) is a slim column about a fifth of a block across, 2 to 6 pixels on the screen at any distance; the beams of your own waypoints look as before.
- **Chat tabs**: a message for a tab that was not open was lost for good; now every message is kept for each tab it belongs to, with its time, whatever is open. Each tab keeps its own number of lines, so a busy server pushes nothing out of the Party tab.
- **Chat**: the repeat counter "(xN)" starts over after the chat is cleared.
- **Safer chat**: links, Lumio's own lines, boss bars and long lines from a server are handled more carefully.
- **Settings search**: every result opens its setting, also on a sheet of a panel or a sub-page of Music; rows hidden at the moment (a custom color while the look follows the theme) and features on no page are no longer listed.
- **What is new**: an entry or a note takes the lines it needs instead of being cut after two (four for a note) with "…"; at GUI scale 4 even Beta 1's and Beta 2's lines were cut.
- **Sliders**: the value has a column of its own right of the track, as wide as the widest value the slider can show in the menu's font, so a long value ("100 blocks") no longer lies over the track's end; the track keeps its length while you drag.
- **Cut-out lyrics**: where the lyrics came on, or the column started anew, with a line that repeats the one before, all its words stood on one row over each other, and the next line on top of them; every row now has its own place. A long ad-lib under a line no longer runs into the next line. In the cinematic camera, where it started in the middle of a line, the words sung before came back over the top of the column once the line was over; they stay away.
- **Safer**: updates and the music players and lyrics are handled more carefully.
- **Lyrics in the world** only prefer to keep clear of the HUD: with many panels on they are shown whole at their size and reach behind the panels, where they were missing or had room for a single row.
- **Main menu**: the Song card switch works again; turned off, the music card under Options and Quit is hidden (the column ends at Quit).
- **Clicks over an inventory**: a click on a notification's button or on the music player's controls beside an open inventory or chest keeps its release, which the game took for a click beside the menu (throwing the item on the cursor) or on the slot under the mouse; a quick click on a slot right after it is no double click ("pick up all") any more. A command keybind on a mouse button (such as the middle one) keeps its release as well, so in a menu it sends its command and nothing else. Add-ons get the same for every click their screen hooks take.
- **Keys**: a game start without Lumio, or with the SkyBlock add-on switched off, wrote the game's options.txt without their keys, so the next start found every key of theirs unbound. Lumio now keeps a copy of its and its add-ons' keys in its own folder (`config/lumio/keys.json`, never part of a shared config) and sets a key again where options.txt lost its line; a line in options.txt, also "not bound", always wins. A key whose name changes keeps its key too. A key a module uses both in the world and in menus (the favorite key of Favorite items) is one row on its page, in Keybinds › Module keys and in the search, and still counts for both places when keys are checked for conflicts; before it was listed twice.
- **Safer files and configs**: settings, configs and waypoint files are read more carefully, and loading a config someone else shared asks first before it turns on or changes anything that sends chat messages or commands by itself or acts on your clicks (a config file copied into the folder by hand counts as someone else's); settings a module keeps beside its options are no longer lost when a config is loaded; the Debug log leaves out player names.
- **Keep server resource packs**: when a network moved you to one of its servers without a pack (on Hypixel the lobby, also for being AFK) and back, the game loaded all its resources twice and the pack saved for the next start was forgotten; now that is handled like leaving the server: the pack stays, nothing is reloaded, and it is still loaded with the next start.

## 1.0.0-beta.2 (2026-11-25)

The second beta. Coming from Beta 1? Install this one by hand once: replace the old jar. From Beta 2 on, Lumio tells you about new versions itself.

### New

- **Waypoints**: a page of their own under Extras. Points in groups, each with the areas it shows in and a look of its own; routes that go on as you reach each point and can start over in a new lobby; a corner map in the HUD and a big map while a key is held. Coordinates players share in chat get a "+ Waypoint" button. Lists from Skyblocker, SkyHanni, ColeWeight and Skytils can be imported, and Lumio's, Skyblocker's or SkyHanni's written out. Nothing is ever sent.
- **Cut-out lyrics in the world**: a second look beside Classic. The words come one by one as they are sung, in a column like paper cut-outs, with a box on a line's key word.
- **Molten**: a new sky style of glowing lines that drift across a dark sky by day and night, in a color you choose.
- **Camera and Visual Filter**: two new World modules. Camera lifts dark places without night vision and has a perspective key that skips the front view; Visual Filter leaves out what you don't want to see, such as falling blocks, lightning, death animations, block breaking particles, the fog and the fire, portal and underwater overlays.
- **Updates**: Lumio looks for a new version of itself and of its add-on once per game start, sending nothing personal. Nothing is downloaded until you press Update; every jar must carry Lumio's release signature, and it is swapped in when you close the game, with the old one kept so you can go back.
- **What is new**: a window with what each version added, changed and fixed, and a link to each feature. A dot on Home shows when there is something new.

### Changed

- **Lyrics in the world**: placed by what you see, in open sky where there is some, at a size that fits the room there. A line stays where it was placed and turns to face you, the words are sharp at every size, and the colors follow what lies behind them.
- **Sky**: a page with a live preview; layered clouds that slowly change their shape, a new aurora, calmer stars and shooting stars, and a quality that picks itself for your graphics card.
- **Menu**: a top bar with the search, back buttons, and a history you go through with the mouse's side buttons. Settings have short names with help on hover, sit in named groups, and show only what applies. Menu settings are in tabs.
- **The game's own screens**: buttons, sliders, switches and text fields in Lumio's look.
- **HUD**: a layout keeps its look on another screen or GUI scale; the editor snaps to the center and a grid; panels dim, blur or hide behind an open menu, as you choose; the info bar no longer jumps when a number grows, and the tab list keeps its size and its columns.
- **Keys**: no key is set at first. Any key can be a combination of up to three keys and mouse buttons, and every feature's keys are also in its own settings.
- **Chat**: Lumio's own lines start with "[Lumio]", and a server's centered lines are centered in the chat. A chat wide enough to reach the hotbar keeps its place and width and is drawn over the hotbar, its bars and what lies beside it (only the lines shown cover it); "At the hotbar: Move up" keeps the old way.
- **A fresh install** starts with a new look and default settings; settings you already have stay as they are.
- **Better performance** for the menu's glass and the sky on weaker graphics cards.

### Fixed

- Lyrics in the world no longer disappear when you turn or walk or when the cinematic camera cuts to a new shot, sung lines leave instead of piling up, and no words are skipped when a line repeats or the song is fast.
- Songs with only line timings move word by word again, in the world, the HUD and the info bar.
- Bows from a server's resource pack are held like bows in third person.
- Rejoin and quick play start clean; the game's start screen no longer stays over the world.
- The sky no longer pops or vanishes under an overhang or on the Crimson Isle, and clouds show through doors and windows.
- Server icons, such as the location pin, are drawn at the size of the text.
- Paged menus of a server (the Wardrobe, the storage, the Auction House) no longer flicker when you turn a page.
- Smaller fixes for the HUD theme, chat, clouds, lyrics, the menu, the scoreboard and the loading screen.

## 1.0.0-beta.1 (2026-11-07)

The first public version. This is a beta: feedback is welcome, and things may still change.

- **World**: clouds, aurora and shooting stars in 3D that never jump, fireflies at night and rain with wet ground, trails behind arrows and ender pearls, light around the held item, its size and swing, walk effects, and a block overlay.
- **Interface**: four themes (Glass, Dark, Light and Colored, whose colors can follow the song), a hotbar with status bars, an info bar, and panels for boss bars, armor, inventory, scoreboard and the player list, all arranged in a visual editor.
- **Settings**: short groups in the settings pane and the rest under Advanced; a HUD theme all panels follow, and one Look row on every panel for those you want different.
- **Chat**: its own page in the sidebar; a calm panel you can move, as wide as its lines or as you set it, with smooth scrolling and a scroll bar you can drag, with the time, player heads, channel stripes, highlights, Copy and Reply, tabs you can order and your own filtered tabs. Messages stay as the game sends them.
- **Item tooltips**: a frame and size of their own, scrolling for long ones, and whatever add-ons add in one separate block. The game's text stays exactly as it is.
- **Menus**: a main menu with a world that follows the seasons and the time of day, a settings menu on movable windows, and one loading screen for joining, loading and saving.
- **Music**: what is playing from Cider, Spotify or the Windows media controls, with players, and live lyrics in the info bar, the players and the world.
- **Cinematic camera**: a calm music video of your surroundings while you are away.
- **Everyday things**: keybinds for commands, shared configs and two presets to start from, notifications, borderless fullscreen, and server resource packs that load only once.
- **Add-ons**: an API for add-ons, such as [Lumio: Hypixel SkyBlock](https://github.com/tim1337xd/Lumio-SkyBlock).
