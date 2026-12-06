# Lumio API changelog

The changes of the add-on API (mod id `lumio-api`), by API version. The **stable** part follows the version rules in API.md: adding
raises the minor version, changing or removing raises the major version. The **experimental** part (`api.experimental`) may change in any
version, without a new version; its changes are listed here too, under "Experimental", so add-ons that use it can follow them.

## In development

1.38.0 (2026-12-05): `AddonPage.reportRow(category)`: a plain "Report a problem" row at the top of a category page, before its lead settings and on their card, without the tag or the note of `workInProgress`. It opens the issues page the add-on names (`contact.issues`) after the player confirms, as before.

Stable (behaviour, no change of shape): a key a feature adds with `addKey` for two places (`KeyPlace.WORLD` and `KeyPlace.SCREENS`) is one row on its page, in Keybinds › Module keys and in the search, and is checked for conflicts in both places. Before it was a row per call.

Experimental (2026-12-05): `KeyRenames.renamed(oldName, newName)`: a key mapping that gets a new name keeps the key the player set under the old one (from options.txt or Lumio's copy of the keys), once, at the next game start. Call it while the mod starts. Lumio keeps a copy of every key of itself and its add-ons (`config/lumio/keys.json`, never part of a config) and sets a key again where options.txt lost its line, as a game start without Lumio or without the add-on does.

Experimental (2026-12-05): `ResetNumbers.add(ResetAll)` and `ResetNumbers.resetAll()`: a button at the very end of the window "Reset numbers" that clears much at once (name, a line under it, the button's text, what it says after the first click, what it clears); like every red button it clears on the second click within a few seconds. A note's "Open ›" to the window opens it scrolled to that button (`MacScreen.openEditAt`, internal).

Experimental (2026-12-05): `WhatsNewNotes` (`show(modId, Note)`, `of`, `shown`, `changes`): a note of a mod for one player in What is new, at the top of the newest version on its tab, with an optional "Open ›" (`ResetNumbers.TITLE` or a feature's id). While it waits, its tab and Home have the dot and the window opens on its tab; once shown, it is gone from the next look and the mod's `seen` runs, so the mod can remember it. The changelog file stays the same for everyone.

Stable (behaviour, no change of shape): a feature with parts (`addChild`), switched off and on again (`setEnabled`, its switch, `/lumio toggle`), brings back the parts that were on, also after a restart, and all of them when none is remembered. `setEnabled(true)` on one that is on already leaves its parts as they are.

Stable (behaviour, no change of shape): a feature's settings are one list with its groups as sections, however many there are; tabs only where `alwaysTabbed()` asks for them. `AddonFeature.neverTabbed()` is deprecated: it has no effect any more. A panel's Look row stands at the end of the group "Look" (before in a group "Appearance"); `AddonPanel.lookIn(group)` still names another one. A feature made of parts (`addChild`) shows each part as an open section: its switch, then the rows of the part's own page, its Look row and sub-pages included; the search finds the parts and their rows.

Stable (behaviour, no change of shape): `SettingFactory.action` with `destructive` asks before it runs: the first click changes the button's text to "Click again", a second click within 4 seconds runs the action, and without one the button goes back by itself. It keeps its width.

Experimental (2026-12-05): `DebugNames` keeps player names out of what the debug tools write: `source(owner, names)` adds names to leave out (an add-on's party, who wrote in chat), `show(names)` is the debug tools' "Include names", `redact(text)` replaces every known name and every name in a chat place (after a rank, a party, guild or private message, a SkyBlock level) with `<player>` unless names are shown, `replace(text)` always. Lumio's Debug log file uses it.

Experimental (2026-12-05): `LabelRoom` places a text whole or not at all: `LabelRoom.Fit.DISTANCE` and the `place` with a second rectangle for the distance alone are removed (only Lumio's waypoints used them). Lumio's waypoint labels no longer give way: each stays at its marker with its whole text, and where two overlap the farther one fades out until they are apart. The farther of two fades whatever their `AddonWaypoints.Rank` (`LOOK`, `SEEN` and `GUESS` rank alike now; `TARGET` and `SHARED` come first and never fade). `place(key, always, left, top, right, bottom)`, `room`, `hold` and `order` are unchanged.

Experimental (2026-12-04): `InfoShortForms.of(segment, shorter)`: shorter forms of an info bar segment's text, shown one after the other where the whole text has no room; the bar never grows past the screen, its elements give way first. Info bar texts have their digits in equal cells, and a time keeps the room of two hour digits.

Experimental (2026-12-04, behaviour): `WorldLabel.draw` starts a label on a whole screen pixel in both fonts (before only in the pixel font): half way between two pixels letters lost a row or a column.

Experimental (2026-12-04): `WaypointLook.square(...)`, the flat square a far whole-block marker became, is removed again (it was in no release). A whole-block marker (`AddonWaypoints.Look.BLOCK...`, `SHARED`) is the real block at its real size at every distance; its label stands over it, with a beam beside it.

Experimental (2026-12-04): `HudTheme.behindText()`: how bright it typically is behind the text in the theme drawn now, for the contrast of colored texts.

Experimental (2026-12-04): `ShownFps.now()`: the frame rate as the info bar and the menu show it, the limit in force while the game runs at it.

Experimental (2026-12-04): `SettingRows.table(key, label, rowRgb, columns)`: several `MultiToggle`s of the same things as one table with a tick per thing and column; the columns stay settings of their own, added to the feature too, without rows.

Experimental (2026-12-04): `ResetNumbers` (`add(Tracker)`, `add(Saved)`, `link`): an add-on's lines in Lumio's window "Reset numbers", where what it counted is cleared, each button after a second click; `link(text)` is a quiet row for the end of a feature's sheet that opens it, and `AddonPage.pageLink(category, text, ResetNumbers.TITLE)` a link at the end of a page. The Look sheet of a panel has no "Reset position" and no "Back to theme default" any more: the HUD editor has "Reset place", and the sheet's first row goes back to the theme.

Experimental (2026-12-04): `SettingRows.link(key, text, target, inCard)`: a quiet row for the end of a sheet that opens another feature's settings. `SettingRows.color(row, color)`: a color's swatch with its picker in a row of buttons. `SettingRows.viewOnly(choices)`: a row of chips over switches saved on their own, the row saves nothing; the search finds such a row by its options' names. `SettingRows.whenEmpty(field, text)`: the grey text of an empty text field instead of "Not set". Page outlines (`page_outlines.txt`) take a seventh column, search words: a row is found in the settings search by them (its old name), they are never shown.

Experimental (2026-12-03): `FeatureGuard` (`of`, `shared`, `unnamed`; `tick`, `startTick`, `hud`, `world`, `slots`, `screen`; `wholly`, `letGo`, `off`): a feature's tick and draw listeners are registered through its guard, so one that fails is logged once and off until the game is started again (a shared reader is only skipped), and the rest of the frame is drawn as without it (`DrawBalance`). Panels (`AddonPanel.render`), `WorldLabels.add` and `SlotLayer.add` are guarded by Lumio itself, without any change in an add-on.

Experimental (2026-12-02): `BoldText` (`width`, `fit`, `shadow`): bold text measured, cut and shadowed in the face really drawn (see-through bold text is drawn in the regular face in the Minecraft font). `PanelKit.headerTitleX`, `headerTitleEnd`, `HEADER_GAP`, `statusBeside`, and `headerStatus` with the title's end: a panel's status gives way to its title.

Experimental (2026-12-02): `ChatClicks.addAnywhere(Listener)`: an add-on hears a click anywhere on the screen while the chat is open, asked last: only for a click that did nothing else (no link, line's button, tab, scroll bar, suggestion, the input with its drawn edges, HUD panel or other control over the chat, nor a listener of `ChatClicks.add`), and that did not close the chat's list of more tabs or take the keyboard from its search. `ChatClicks.add` is unchanged: only the open chat's box. The Diana Sphinx's "Answer with a click" uses the new one.
Experimental (2026-12-02): `AddonWaypoints.Look.SHARED`, the strongest add-on marker, for a place another player posted (a shared rare mob): the whole block with a strong outline, fill and glow, the thicker slim beam `WaypointLook.strongBeam` (3 to 8 pixels at 1080 lines, `strongBeamHalfWidth`) with a soft glow in its color, and a label half as large again whose name (the text before its first " · ") is in the marker's color, the rest beside it with the distance. `AddonWaypoints.Rank.SHARED`: such a label is placed before every other, the current target's too, never gives way; of two, the nearer first (`LabelRoom.order` with an "above" pair). `WaypointLook.label` and `plainLabel` take a name color (0 for the usual white).
Experimental: `Draw.wholeScreenPixels(menuPixels)`: a length made whole screen pixels where it is drawn, at least one. `WaypointLook.plainLabel` and `iconLabel` draw no soft glow behind the text any more, only a crisp drop of whole screen pixels (far away the glow smeared larger than the text).
Experimental: `WaypointLook.dottedLine` winds its dots to face the camera, as the other quads; the see-through pass (every waypoint since 2026-12-01) had dropped them all.
Experimental: `AddonWaypoints.distance(key, shown)` (`Shower.distance` with a default): whether an add-on's waypoint label names its distance (shown until set); without it the label is the name alone, the note under it stays, and where the whole text would touch another label nothing shows instead of the distance alone (the Diana markers leave it out within 50 blocks, as SBO does). Lumio eases a centered add-on label to its new middle when its text changes width, and renaming an add-on waypoint in place keeps it the same point (its label's settling and easing).
Experimental: `ChatClicks.add(Listener)`: an add-on hears a click of the player's in the open chat that nothing else took (no line, link, button, tab, scroll bar, suggestion or the input), and only inside the open chat's box as it is drawn (the panel of Lumio's chat look, wherever it is moved and however it is sized, or the game's own chat lines while the look is off); a listener that returns true takes it.

Experimental: world labels in the font they are drawn in. `WorldLabel.measuring(place)` / `measured(zoomBefore)`: measure a label's text at its size, as `draw` draws it (a width measured outside differs, most in the Minecraft font, and the label is not centered on its place); `WorldLabel.fontSize(size, guiScale)`: in the pixel font a label's size steps to whole screen pixels per label pixel (never below one), Lumio's font keeps its smooth size; `project` returns that size, a caller that sets `SIZE` itself after `place` passes it through `fontSize`; `draw` starts a pixel-font label on a whole screen pixel. `Draw.pixelFont()`, `Draw.wholePixelScale(scale, pixels)`, `Draw.pixelFontPixel(scale)`: whether text is drawn in the game's pixel font now, and its whole-pixel sizes (a drop shadow of one font pixel). `TextMeasures.generation()`: changes when the Font setting, the GUI scale or the loaded fonts change; a cache of widths, layouts or glyph runs keeps the generation it was made at and makes them again when it differs. `WaypointLook` labels put a middle dot between the name and the distance ("Guess · 77 m"; a name ending in its own dot gets none), and a plain label with the distance alone has no gap before it.

Experimental: `AddonWaypoints.chatPicker(ChatPicker)` and `AddonWaypoints.picked(...)`: an add-on hears the player's click on a chat line's "+ Waypoint" (sender, what the player wrote, the place and its name) before Lumio makes its own temporary waypoint, and may show the place its own way instead (returns true). Lumio's own waypoints all show through walls now (the group look part "Through walls" is gone); `AddonWaypoints.Look.BEAM` places get the slim beam of `wideBeam`.

## 1.37.0

`AddonContext.registerSettingsUpgrade(name, step)`: a step on the add-on's saved settings, run before any feature reads them, so values can move to
another feature or key. It runs for the settings file, a config saved in Configs and an imported one (none drops an old key before it), may run any number of
times, and sees only the add-on's own sections and those no feature has any more. Before the first save after it changed something, the settings file as it
was is kept beside it once (`config/lumio/addons/<add-on id>.before-<name>.bak`).

`Action.key(mapping, place)`: a button's row shows a key beside it, for a key that does what the button does, also among a page's lead settings
(`AddonPage.pageLead`). `AddonFeature.neverTabbed()`: the groups of a feature's settings stand under each other as sections, however many settings there are.
`AddonPanel.lookIn(group)`: the panel's Look row stands at the end of one of its own groups instead of in "Appearance".

`AddonPanel.defaultPlaceOn(screen, anchor, fromBottom, x, y, size)`: a default size of its own on a smaller screen too. It holds until the player sets a
size, for the panel or for all. (Behaviour: a place and size that a preset of Lumio or of the add-on gives a panel count as not moved and not set.)

## 1.36.0

`AddonPanel.defaultPlaceOn(screen, anchor, fromBottom, x, y)` with `AddonPanel.Screen` (MEDIUM, about 640x360 GUI pixels; SMALL, about 480x270): another
default place on a smaller screen, for a panel whose usual one covers the hotbar or leaves the screen there. It holds until the player moves the panel.

## 1.35.0

`AddonPage.linkRow(category, feature, group)`: a feature of another category page listed in this one's list as well, its own row with its switch
that opens its own settings; it still lives on its own page (the search, the sidebar count and the tiles count it there). `AddonPage.grouped(category)`:
a category page split into its features' groups however few they are (otherwise from eight on). `SettingFactory.derivedToggle(key, label, read,
write)`: a switch that saves nothing itself, for one value shown in the settings of several features (the Diana panels' "Only what I have").

Experimental: `LabelRoom` compares what labels really draw: callers pass the drawn rectangle (`WaypointLook.drawnBox`: a label with a background its box, a plain label its glyphs, an icon label its tile and text, at the label's size), not the box it is laid out in, and a text gives way only where it comes closer than `MARGIN_PIXELS` (3 screen pixels; `clear(guiScale)` sets the units, `clear()` takes screen pixels). `place(key, always, ...)` returns a `Fit` (`WHOLE`, `DISTANCE`, `NONE`): with a second rectangle, the distance alone where the whole text would touch; with a key (the same object every frame), it settles by `SETTLE_PIXELS` (a hidden text comes back only when clear by 5 pixels, a shown one goes only below 1); `always` keeps the text of the marker the line points to. `take` stays (no key, no fall-back), `GAP` is gone, `room` gives the room left. `order`'s first argument is now the marker the line points to (a route's next point or an add-on's target). `AddonWaypoints.rank(key, Rank)` (`LOOK`, `SEEN`, `GUESS`, `TARGET`; `Shower.rank` with a default): how an add-on's label ranks where labels meet, its current target first and always with its text, a thing seen before a guess.
Stable (behaviour, no change of shape): Lumio's own outline (`EntityHighlighter.outlineWidth` above 0) is drawn as part of the entity's own draw, in the frames the game draws the entity, tested against the world's depth pixel by pixel (anything in front hides it, never through walls); it is asked for only by an entity the frame extracts, and laid only in a frame where the game drew its outlines anew; no outline for an entity that went or whose death animation began. When Lumio's outline cannot be drawn (a shader did not compile), an entity that asks for it is not outlined at all, rather than with the game's glow through walls.
Experimental: `LabelRoom` (in `draw`, before inside Lumio's waypoints): keeps world labels from lying over each other, the one that matters most placed first and one that would touch it showing no text; add-ons that draw labels of their own place them by the same rule. `free` asks without placing, `hold` keeps a part of the screen (a nearer marker's own box) so later labels stay off it. `WaypointLook.labelWidth(Canvas, int, String, String)`, and `WaypointLook.label` with a number of 0 or less: the label with its background but no number disc, for a point that has no number.
Experimental: `WaypointLook.wideBeam` (the beam of `AddonWaypoints.Look.BLOCK_BEAM`) is a slim column now: about a fifth of a block across, kept between 2 and 6 pixels on the screen at 1080 lines at any distance (its core alone was at least 6 pixels before, with 5 more of soft edge on each side); `wideBeamHalfWidth` gives that whole half width, soft edge included. Same signatures.

Experimental: `HudEditor.drawGrid` fades its dots with `Draw.setAlpha`, as everything else drawn, so a drag's grid can fade in and out (it drew at full strength before).

Experimental: `Sight.partlyVisible(Minecraft, AABB)`: whether any part of a box shows on the screen (its middle line at the head, chest, hips and feet, and its four upright edges); a block hides only where it is not see-through and its real shape lies on the line, so ice, glass, panes, bars, leaves and plants never hide and the open part of a fence, slab or stair lets the line pass. `SightLine` is its plain logic.

Experimental: `AddonWaypoints.Look.BLOCK_STRONG` and `BLOCK_FAINT`: the whole block seen through walls, strong (a find) or faint (a place something may be); a faint one ranks below a solid marker where labels meet.

Experimental: `Draw.plain()`: whether the panel being drawn is in the Plain style, text only over the game; its surfaces (glass, the header tile, chips, cards, slot fills) are left out by Lumio, and a chart that needs a body of its own (the profit ring) is best left out by the panel.

Experimental: `PanelKit.simpleNameX()`: where a simple row's name starts; on a Plain panel right after its icon. On a Plain panel the icons, rings, bars and lines a panel draws get a dark edge from Lumio, as its text gets an outline.

## 1.34.0

`SettingFactory.preview(key, label, height, painter)`: a row that draws a small picture of what the settings around it do (the Diana markers in the
guess color). `AddonPage.pageLink(category, text, target)`: quiet lines in a group "Elsewhere" under a category page's features, each leading to a
page or a feature by its name.

Experimental: `HudEditor.open()`: opens the HUD editor (a "Place on screen" button).

## 1.33.0

`AddonPage.pageLead(category, section, settings...)`: settings at the top of a category page, above its features (the Diana page's "Pause after",
which applies to all of its features).

Experimental: `ChatMarks.add(Marker)`: an add-on marks a chat line with the theme's accent behind it or dims it, the line itself unchanged (the
Diana Sphinx's right answer among its options). Shown with Lumio's chat look.

Experimental: `Sight.visible(client, point)`: whether a point is on screen and in line of sight (a cocoon's place, half a block above its stand).

Experimental: `AddonWaypoints.note(key, text)`: a second line under an add-on waypoint's label, which then keeps a least size and stays bright
(the Diana warp hint under its guess). `WaypointLook.wideBeam(...)`: a beam never thinner on the screen than a few pixels; the `BLOCK_BEAM` look uses it.

## 1.32.0

`SettingFactory.choice(key, label, default, names, style, options)`: a choice that offers only some of an enum's constants, in the order given; a
saved value that is not one of them is not taken. For a time range that one panel offers and others do not (the Diana profit panel's "This event").

Experimental: `AddonWaypoints.Look` and `AddonWaypoints.show(key, name, x, y, z, rgb, label, look)`: `FLAT` draws an add-on's waypoint as a flat
marker on the block's top, without a beam and seen through walls with its label (the Diana burrow guess), with the distance in its label; `BEAM` is the look as before. `BLOCK`,
`BLOCK_DIM` (never labelled) and `BLOCK_BEAM` followed later: the whole block outlined and tinted through walls (the Diana markers).

Experimental: `ServerSounds.listen(Listener)`: the sounds the server plays at a place, with their id, place, volume and pitch, only observed (the note
that comes with each point of the Diana spade's trail).

Experimental: `DebugHooks.setFlag(name, on)` and `flag(name)`: named test switches the debug tools set; `flag` is false while the debug tools are
off, so a public game never acts on one.

Experimental: `ServerParticles.listenInDetail(DetailListener)`: the server's particles with their spread and speed as sent (servers use them as a
code: a color, a kind), for the Diana burrow guess.

## 1.31.0

`Changelog`: the format of a mod's `assets/<mod id>/changelog.txt` (versions with dates, Added, Changed and Fixed entries with an optional link to a feature), with `parse` and `path`. Lumio shows the changelog of every add-on that ships one in its What is new window, one tab per mod; an add-on needs no code for it.

Experimental: `AddonWaypoints.show(key, name, x, y, z)` / `remove(key)`: a temporary waypoint the add-on keeps up itself (moved by showing it again
under the same key), drawn and listed as the chat's temporary waypoints, without their time limit, count or "remove when reached"; gone on a
world change. `AddonWaypoints.show(key, name, x, y, z, rgb, label)`: the same in a color of the add-on's own, with or without its label.

## 1.30.0

Island skies are removed from the main mod: `LocationProvider.has` is no longer asked for the "sky:..." properties (1.9.0 to 1.29.0). No signature changed; an add-on that still answers them is simply not asked.

Experimental: `Threads.daemonExecutor(name)`: the one daemon single-thread executor the mods share.

Experimental: `PanelKit.segmented(ui, x, y, width, labels, ...)`: a segmented control of a given width, its parts even and its labels centered.

Experimental: `DebugHooks.setUpdateTestKey(publicKey)` / `updateTestKey()`: the key a local update test server signs with; taken only by a jar that is no public release, while a test server is set.

Experimental: `Draw.argb(rgb, alpha)`: a color from its RGB and an alpha from 0 to 1.

## 1.29.0

Every color offers "Menu theme" now. `ColorChoice.ownColorOnly()`: takes that away from a color that carries a meaning.

Experimental: removed what no add-on used: `PanelKit.ORANGE_TEXT`, `PanelKit.TILE_PURPLE`, `PanelKit.TILE_GRAY`, `SystemColors.SUCCESS`, `SystemColors.DANGER_TEXT` and `SystemColors.WARNING` (use `GREEN`, `RED_TEXT` and `ORANGE`).

## 1.28.0

`AddonSetting.setTooltip(text)`: a longer explanation shown while the pointer rests on the setting's name, which then has a small mark. For what its name and one-line description cannot say. Page outlines (`assets/<id>/page_outlines.txt`) take it as an optional last column.

Experimental: `TooltipRoom.keepClear(x, y, width, height)`: something that must stay usable under an item's tooltip (a search bar) names its box each frame, and the tooltip moves away from it.

Experimental: `WaypointStyle.TextScaling.SIGN` is called "Like a sign".

Experimental: `HudEditor.drawOnTop(drawing)`: a panel draws something (its tooltip) over the HUD editor's selection outline and handles, which are drawn after the panels.

Experimental: `ServerParticles.hide(Hider)`: an add-on can hide some of the server's particles from view (the player's choice, such as a hotspot's particles under its drawn circle); `received` returns whether a packet is hidden.

Experimental: `ScreenInput.BACK` and `ScreenInput.FORWARD`: the mouse's back and forward buttons (the fourth and fifth), as `ScreenInput.button` gives them on every Minecraft version.

## 1.27.0

`Slider.unit(suffix)`, `Slider.offAtZero()` and `Slider.offAtZero(shown)`: a slider shows its unit in the value (" s", " blocks") instead of the label, and its lowest value, 0, as "Off", "Auto" or "Any". Only the display; the stored value stays the number.


## 1.26.0

`AddonPanel.usedInMenus()`: a panel says that it is meant to be used while an inventory or another menu with slots is open (it takes clicks there). It then stays fully visible behind that menu, whatever the player set for "While a menu is open" (HUD), unless the player hides that panel in menus.
Experimental: `WaypointStyle.SMALLER_FAR` is labelled "Smaller far away" (a shorter label, so it fits with the Minecraft font).
Experimental: `ExtraStatusBar.standsFor(panel, asBar)`, `panel()`, `asBar()`: the extra bar and an add-on panel are one thing in two styles (the arrows); the HUD editor lists them as one entry, which selects the bar while it is the style used.
Experimental: `HudCover.addAreas(source)`: an add-on names the places its own menu overlays take on the screen (buttons around the inventory, a panel beside a chest); a HUD element behind a menu fades or hides where it lies under one of them.

## 1.25.0

`ScreenHooks.ownsWorldKey(key)`: an add-on says that it uses a key itself in the world right now, with no screen open (a key that stands for an action of the game while one of its features is active); Lumio's command keybinds leave that key alone meanwhile. The counterpart of `ownsKey(screen, key)` for menus.

## 1.24.0

`AddonFeature.searchWords(words)`: words the menu's search also finds a feature by, besides its name (what it was called before a rename, such as "toast"). Never shown.

Wording: the small box that slides in at a screen edge is a "pop-up" in every text a player reads, no longer a "toast"; class names (`Toasts`) and saved values stay.

## 1.23.0

Page groups: `AddonFeature.pageGroup(name)` names the group a feature is listed under on its page. A page (a category made a page of its own) with eight or more features shows them as named groups one under the other on the same scrolling page: the group's name in small capitals with a thin line to its right, its rows in one box, then space. A group stands where its first feature stands in the page's list; a feature without a group goes under "Other". Shorter pages and pages shown as tabs stay as they are.

## 1.22.0

Work in progress: `AddonFeature.workInProgress()` flags a feature, `AddonPage.workInProgress(category)` a whole category of a page. A flagged feature gets a small "Work in progress" tag after its name in the feature lists ("WIP" where the row is narrow, and in the search results). A flagged category also gets the tag on its tab, and at its top a note ("These features are still being tested on Hypixel. Some may be wrong or unfinished. Please report what doesn't work.") with a "Report a problem" button that opens Lumio's issues page after the player confirms. Only tags and the note: nothing about the features changes, and taking the call out takes them away.

## 1.21.0

Experimental: `ServerPing` (`api.experimental.util`) is the ping Lumio measures with the game's own ping request, the value its info bar shows: `millis(now, mostAgeMs)` gives it or `NONE`; `ask()` asks for one measurement while the info bar does not measure (one request, never sooner than four seconds after the last). For the SkyBlock add-on's party command "!ping".

## 1.20.0

Experimental: `WaypointStyle` (`api.experimental.waypoint`) is the look the player set for all waypoints (Waypoints › Look): `WaypointStyle.general()`, `pick(useGeneral, general, own)` for a kind of waypoint with a look of its own, and what it means for drawing (`boxed`, `fillOpacity`, `beamOn`, `inReach`, `labelScale`, `nearOpacity`, `iconLabel`). `WaypointLook` has a beam of any height, a plain label without its shadow, and `iconLabel` (the point's icon on a small box, then the text). `SettingRows.Question` has no `heading` any more: a question starts with its title.

`TabCard` has a `slot`: the card's fixed place among the tab list's info cards by its kind (from 0 on; -1 for none, as the two-argument constructor gives). The list gives every card its column by its slot (slot modulo the columns) and orders a column by it, so cards never jump between columns when others appear, disappear, grow or shrink; cards without a slot come after, in the order first seen, kept for the stay in a world.

The tab list reads only entries the server gave a display name as lines of the info columns: an NPC listed for a moment under its random name is no line any more.

## 1.19.0

`AddonFeature.addMenuKey(mapping, menu)`: a key that acts only while one menu is open (a key per slot of that menu), with the menu's name ("Loadouts"). In its menu it is used instead of any other key on the same key, so the Keybinds page shows no conflict for it (only with another key of the same menu), and a quiet note while its field has the focus. `KeyPlace.TYPING`: a key that acts only while a text field has the keyboard.

Key fields show a hint only for a real conflict, two keys on the same key that both act in the same situation: "Also triggers: <name>", each name once, at most two, then "and N more".

Experimental: `hud.GridSnap` and `HudEditor.gridSnap()`: snapping with the HUD editor's grid and logic (the grid's lines and the screen's center lines, no edges, no other elements) for panels an add-on lets the player move or pull on a screen; `HudEditor.drawGrid(canvas, width, height)` draws the editor's grid as it shows while dragging.

## 1.18.0

`ScreenHooks.ownsKey(screen, key)` (default false): an add-on that uses a key or mouse button itself in an open menu (such as a key per slot) says so, and Lumio's command keybinds leave that key alone there.

## Experimental changes after 1.17.0 (no new API version)

Icons: `pencil` joins Lumio's icon set (for `Canvas.icon`), for edit buttons.

Experimental: `util.ChatCoords.inChat(message)`, the block coordinates a player shared in chat ("x: 12, y: 70, z: -30" or "12 70 -30", with the place name before them), the same reader as Lumio's "+ Waypoint" buttons; `nameBefore(text)` for the name alone.

Experimental: `ui.SettingRows`: a row with several buttons (highlighted, with a choice in it, buttons that may change), colors for chip switches, and a question a settings sheet asks before something changes (what was found, a choice, Cancel and a confirming button). `waypoint.WaypointCards.placeKey()`: the waypoints' place key, for an add-on's own page.

Experimental: `util.KeyNames.of(mapping)`, a key mapping's keys as shown, also a key combination ("Tab + R"). Add-on key mappings take combinations without any change: players set them on the Keybinds page, and the mapping acts only when its whole combination is pressed.

Experimental: `hud.HudAnchors`, the HUD's anchor math (`start`, `offset`, `nearest` for the start, middle and end of the screen), for an add-on's panels kept relative to the screen like the HUD's.

Experimental: `api.experimental.debug`, the debug hooks: `DebugHooks` (probes `log`, `emit`, `event`, `passBegin`/`passEnd`/`frameBegin`,
`frameMark`, read-only `view`s, the guard `ACTIVE` and `wants(category)`; sinks, the log file's owners, the updater's local test server),
`DebugSink`, `DebugLevel`, `DebugCategory`, `DebugPass`, `FrameMark`.

Experimental: `Debug` (`util`) is removed: its `on()` is `DebugHooks.ACTIVE`, its `log(...)` is `DebugHooks.log(category, ...)` behind that guard.
Its lines no longer go to the game's log but to the Debug log's file and to a debug tool. The internal `Services.debugOn()` is gone with it.

## 1.17.0 (with Lumio 1.0.0 Beta 2)

`AddonFeature.badge`: a short badge after a feature's name in the feature lists, such as the floor or phase it is for ("F4", "P3", "F7 · M7").

Experimental: `Radius.box(height)`, the small corners of labels, chips, badges and panels (boxes, not pills).

Experimental: `ServerTicks.ping(id)` counts a tick ping once; the same ping twice is one tick. A ping with id 0 is no tick. `ServerTicks.serverGameTime()`: the world's game time the server last sent, a cross-check for the count. With Debug on it logs how the ids of the pings step.

Experimental: `ServerParticles.listen(listener)`: the particles the server sends, once per packet on the game's thread (type, position, count), for marks the server draws with particles.

Experimental: `AddonUpdates.offer(modId, owner, repository, jarName)`: an add-on takes part in Lumio's update check (Lumio takes only repositories it knows).

Experimental: `VisualFilters.add(...)`, an add-on's rule in the Visual Filter: a switch in a section of its own; an entity it matches is not drawn. Asked once per entity and again when its equipment changes.

Experimental: `HiddenEntities.set(ids)` and `clear()`: entities an add-on asks not to draw right now, by id (players too), followed at once; visual only.

Experimental: `Menus.openKeybinds()`: opens the menu's Keybinds page, for an add-on's "Set a key".

Experimental: `SlotLayer.addBehind(painter)`: drawing on a menu behind its items (over the background and the slot frames), for boxes that mark slots.

Experimental: `WaypointLook.labelSize(distance)`, how large a waypoint label is at a distance, for labels that look like Lumio's waypoints.

## 1.16.0 (with Lumio 1.0.0 Beta 2)

`EntityHighlighter.outlineWidth` and `glowWidth` (with defaults): Lumio's own outline instead of the game's glow, as wide as asked and with a soft glow, drawn only where the entity is seen, never through walls. In a frame where any glowing entity asks for it, all outlines of that frame are drawn this way.

## 1.15.0 (with Lumio 1.0.0 Beta 2)

`AddonPage.here` shows a "You are in ..." chip in a page's header while the player is where its features are used (the Dungeons page in a run).

## 1.14.0 (with Lumio 1.0.0 Beta 2)

`AddonPage.tabbed` shows a page's categories as tabs; `AddonPage.under` lists a page of its own under another one in the sidebar (the SkyBlock add-on's Dungeons page under SkyBlock). Pages of cards name their cards in a line above them.

Internal: `Services.chatNameColors()` (with a default) gives `LumioChat.prefix()` its two colors; the name in "[Lumio]" lines is now a soft gradient
between them.

## 1.13.0 (with Lumio 1.0.0 Beta 2)

`AddonFeature.cardSettings`: the one or two settings shown on a feature's card where its page shows features as cards (a group whose features all chose card settings is shown as a grid of cards, as the SkyBlock add-on's Dungeons page).

## 1.12.0 (with Lumio 1.0.0 Beta 2)

Experimental: `ServerTicks` (in `api.experimental.util`): real server ticks, counted from the ping the server sends every tick, with a listener for each. `WaypointCards.claim`: an add-on takes the place key's tap for a block (a point of the dungeon room the player is in).

`LocationProvider.placeAt`: the place a block is at by its coordinates alone, or "", for where an imported list of waypoints belongs. A
place's aliases may hold the server's own id of it as "id:<id>" (such as "id:mining_3"), which lists from other mods name it by.

Experimental: `WaypointCards`: the place card of the waypoints for an add-on's own points (such as points relative to a dungeon room), which gives the name
and color back instead of keeping the point in a group. `WaypointLook`: the glow on the block gave way to a filled box with a crisp outline
(`box`, `outline`, the same width on the screen at any distance), and `groundRing` for a ring on the ground around a point; `boxAt`, `outlineAt` and `line` for the parts of a block's shape (a slab, stairs), and `plainLabel` for a label without a box.

## 1.11.0 (with Lumio 1.0.0 Beta 2)

`LocationProvider.profileId`: an id of the player's current profile in the add-on's world, "" while unknown (the default). Waypoints are kept per
profile by it.

Experimental: `api.experimental.waypoint` with `WaypointColors`, the colors of waypoints in the order the Waypoints page shows them, and
`WaypointLook`: the beam, the glow on the block, the dotted line and the label pill every waypoint is drawn with. `WorldLabel` (in
`api.experimental.draw`, from the SkyBlock add-on): labels at a place in the world, drawn with the HUD; `place` finds a place on the screen
without a label's size, for marks with a size of their own.

## 1.10.0 (with Lumio 1.0.0 Beta 2)

`LumioChat`: the chat lines of Lumio and its add-ons, all with the same "[Lumio] " prefix (grey brackets, the name in the menu's accent
color). `line`, `info` and `alert` post a line; `prefixed` returns one, for a command's feedback.

## 1.9.0 (with Lumio 1.0.0 Beta 2)

`LocationProvider.has` takes the sky moods of the Sky page's Island skies: "sky:ember", "sky:void", "sky:dream", "sky:winter",
"sky:golden" and "sky:mist". A location that answers one of them gives the place that sky; the main mod blends its colors, the clouds' tint and the
sunset towards it and fades between places. No signature changed.

## 1.8.0 (with Lumio 1.0.0 Beta)

Experimental: `BreakingProgress` documents what 1 means: the moment the player can move on to the next block (with SkyBlock's Tick glide,
when its counter turns green, ping included), not necessarily the break. The block overlay fills to it exactly, without its own smoothing,
never goes back, holds full, and gives one short brighter cue when full. Without a source, or where it answers negative, the game's progress
is shown as before.

## 1.7.1 (with Lumio 1.0.0 Beta)

`FeatureSetProvider`: the Configs page no longer shows feature sets; it offers two whole presets instead (SkyBlock, Vanilla). An add-on's part of the SkyBlock preset is its file `assets/<add-on id>/presets/skyblock.json`. `sets()` and `switchOn()` are no longer called; `advanced()` still decides what the first-start setup turns on. No signature changed.

Experimental: `ModFiles.writeAtomically` writes through a temporary file of its own for every write, so two games writing the same file no longer share one.

Experimental: `BreakingProgress`, how far the block being mined is broken where the server breaks blocks itself.

Experimental: `HudTheme.blurBehind`, a blur of all that lies behind a full-screen overlay.

`LocationProvider.has`: new properties the ambience's Auto asks for: `ambience:snow`, `ambience:fireflies`, `ambience:mist`, `ambience:no_leaves`, `ambience:autumn`, `mood:ash`, `mood:sparks`, `mood:dust`, `mood:webs`. An add-on that does not know them answers false.

## 1.7.0 (with Lumio 1.0.0 Beta)

`AddonPanel.offerHeader`: the switches of the family header. `AddonFeature.hasPreview`, `drawPreview` and `previewNote` stay, without effect for now: the menu shows a feature's settings in its pane, without a preview. Deprecated: `AddonPanel.familyCard` and `PanelPicture`, since pages are laid out by their outlines and no card is drawn; `familyCard` only offers the header now.

Experimental: `StyledFeature.cardContext` is gone with the card. `Menus.openSettings`: opens the menu directly on a feature's settings, over the screen now open; going back returns to it.

## 1.6.0 (with Lumio 1.0.0 Beta)

`LocationProvider.zoneName` and `knownArea`: the smaller area, and which names are areas.

## 1.5.0 (with Lumio 1.0.0 Beta)

`AddonFeature.hasPreview`, `drawPreview` and `previewNote`: a live preview beside a feature's own page, which then gets the full-page layout.

Experimental: `SpeedStatusBar`, the value of the Speed status bar, for an add-on that knows it; `BlockPreview`, a block with a highlight as a picture; `SlotLayer`, drawing on a menu's slots under its tooltip.

## 1.4.0 (with Lumio 1.0.0 Beta)

`SettingFactory.derivedChoice`: a choice that saves nothing itself, read from and written to other settings. A mod's or add-on's `assets/<id>/page_outlines.txt` lays out its features' pages: groups, what is under Advanced, and the names of the rows; the saved keys stay.

## 1.3.0 (first public version, with Lumio 1.0.0 Beta)

Experimental: `TabSections`, which sections of a player list list names; `ShortNumber`, big numbers written short (100M, 12.3M, 1.25B); `HudTheme.line`, the color of a thin line on a panel; `ScoreLines.LINE`, a line among a scoreboard's lines; `ExtraStatusBar`, one more status bar from an add-on; `ScoreLines.locationStart`, `nameStart`, `padding` and `describe`, for a line's location symbol.

The API's first public state: mod id `lumio-api`, package `dev.tim1337.lumio.api`, `LumioAddon` and `LumioApi`, the entrypoint key `lumio`, and the `custom` key `lumio:api`.

### Experimental

- `util.CommandHints`: quiet text beside an entry of the game's command suggestions, and after the cursor while there is nothing to suggest
- `util.InventoryEffects`: asks the game's list of potion effects to step aside; `hud.HudEditor.shownBoxes`: where the HUD elements are, for what has to stay clear of them
- `draw.PanelLook`, `HudTheme.withLook` and `HudTheme.preview`: a theme of its own and a live preview for what is not a HUD panel, such as a label in the world
- `hud.StyledFeature`: gives such a feature the panels' settings card and a part in "Copy style to other panels"
- `util.ServerText.clean`: a dark color with a hue keeps it (dark red stays as it is sent, dark blue is lightened with its hue); only black and dark gray take the secondary color
- `util.WorldLabels`: what stands at a place in the world but is drawn with the HUD, under all of the HUD's elements
- `util.CameraTurn`: how much of the mouse's movement turns the camera, for a feature that locks or slows it while the player wants that.

### Stable

- `ChatTabProvider` and `AddonContext.registerChatTab`: a tab of the chat that picks which messages it shows
- `TooltipLineProvider`, `TooltipLine` and `AddonContext.registerTooltipLines`: lines for the tooltips of items, in the one separate block Lumio adds to what the game sends
- `TabCard.Row`: a bar can have a color of its own (`barRgb`); the constructor without it stays
- `AddonPanel.inEditorWhenHidden`: no signature change, but the HUD editor no longer shows such a panel by itself, only when asked for in its list.
- `Slider`: `logarithmic()` for a range over several orders of size, `snapTo(values)` for values the knob rests on, and `coins()` to show
  and type amounts of coins ("750k", "2.5M")
- The entrypoint (`LumioAddon`, `AddonInfo`, `LumioApi` with the API version) and `AddonContext` with every provider:
  locations, chat, outlines, suggestions, screens, info bar segments (`InfoSegment`) and values, status values, tab cards, Simulate, feature
  sets, the setup, the Home card, the scoreboard, the inventory column, block tints and diagnostics
- Features: `AddonFeature`, `AddonPanel` (with `frameSeconds()` for its animations), `AddonPage`, `FeatureView`, `SettingGroup`,
  `PanelPicture`, `KeyPlace`
- Settings: the setting types (`Toggle`, `Choice`, `Slider`, `ColorChoice`, `TextInput`, `Action`, `MultiToggle`, `OrderedChoice`,
  `InfoLine`) and their `SettingFactory`
- `MainSettings` (read-only main settings) and `Canvas` (the basic drawing). `MainSettings.celebrations()` is deprecated and always true: that
  setting now belongs to the add-on that has such moments

### Experimental

- `util/HudCover`: screens under which the HUD is not drawn at all.
- `util/ScreenInput`: `wantText()`, for a text field drawn by an add-on, so that typing reaches it on every version.
- `draw/Radius.WINDOW` added; `TextScale` reduced to `SMALL`, `BODY`, `HEADING`, `TITLE`; `Spring` presets reduced to `SNAPPY`, `DEFAULT`, `GENTLE` and `SMOOTH`.
- `PanelKit.stat`: a label that does not fit is set a little smaller instead of being cut.
- `PanelKit.tag`: a dark backing under the tint, so a dark rarity color stays readable over any panel.
- `util/ScreenInput`: mouse buttons, modifier keys and the letters of shortcuts in one meaning on every Minecraft version, since the game's numbers for them changed in 26.3
- The look, motion and helpers Lumio shares with its add-ons, in `api.experimental`: `draw` (`PanelKit`, `HudTheme`, `Draw`,
  `WorldDraw`, `BlockStyle`, `SystemColors`, `Radius`, `TextScale`, `SlideText`, `TextSelection`), `motion` (`Spring`, `Easing`,
  `AnimClock`), `util` (`Logs`, `Debug`, `ModFiles`, `HttpLimits`, `Guard`, `Sight`, `CommandText`, `TextColors`,
  `ServerText`), `ui` (`Toasts`, `UiSounds`) and `hud` (`HudEditor`)
- `Spring.follow(target, seconds)`: follows a target by a panel's frame time, and snaps there while the menu's animations are off
- `ModFiles`: without `migrate()`, as there are no older files to move
