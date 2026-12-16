# OddiszCommons

These instructions apply to this repository, including when it is opened without the parent mod workspace.
The workspace `AGENTS.md` one folder up still governs releases, packaging, Git identity and communication.

## Venolio

Tasks, history and test lists: the **OddiszCommons board** in the author's Venolio app (space Local
files, page Starsector mods), database `23e7ab46-bdf1-4f57-902f-bad87a019fbb`. Ticket ids start with
ODC. Working rules and game API notes: **Claude Information** (database
`403b0ef6-5c01-4432-a3d3-5e6384ec98c2`), starting with "Start here: working on Starsector mods
through Venolio". The page "Shared Manage button" there describes the agreement with the other
Manage button mods. Update the board during the work. Venolio shows no ticket numbers yet, so find a
ticket by its title. Read the board with `query_database` on the database id above, and open a
ticket with `fetch` or `get_page`. Notion is no longer used (since 2026-12-08). The Venolio tools
(`mcp__venolio__*`) are deferred: load them with ToolSearch first.

## What it is

A library mod (id `oddisz_commons`, package `oddiszcommons`, staging folder `OddiszCommons`) for parts
Oddisz's mods share. Plain Java 17, no Kotlin. LunaLib is optional (since 1.2.0, one setting): only
`savedelete.LunaBridge` names it, and only when LunaLib is enabled. The author chose the name on 2026-11-09 (ODC-1).
Other mods depend on it, so keep the public API (`oddiszcommons.manage.Manage`, `ManagePage`) stable.

## Build

`./gradlew releaseZip` compiles against the game, runs the checks and writes `OddiszCommons.zip`.
`./gradlew testPageZip` writes `OddiszCommonsTestPage.zip`, a test-only mod with one page (never released).
`checkContract` runs `contract/src/.../ContractCheck` on the game's own Java with bytecode checks off
(the game's scrambled class names need that). It plays the other mods' side of the agreement.

## The colony ledger

- `oddiszcommons.ledger.Ledger` (ODC-2, 0.2.0) replaced the copies in Omega Core Everywhere,
  Colonial Hypergrowth and Toolbox Economy Curves. Those three mods require OddiszCommons and
  compile against `../OddiszCommons/jars/OddiszCommons.jar`, so build this project first.
- Changes are keyed by target object (identity) and by kind plus id (`mult:`, `flat:`, `hold:`), so a
  mult and a flat under one id on one stat are separate.
- A modifier is rewritten only when its value or text differs: Theory of Toolbox reads stats from
  worker threads, and an equal rewrite gains nothing.
- `releaseForSave` never applies colonies again (that crashes inside a save). `sweep` and `releaseAll`
  apply changed colonies again unless the ledger was made with `reapplyColonies` false.
- `checkLedger` runs `contract/src/oddiszcommons/ledger/LedgerCheck` on the game's real stat classes.
  Changing the ledger's behaviour changes three released mods: check each of them.

## Loading screen tips

- `oddiszcommons.tips.Tips` (ODC-6, 0.3.0) reads `data/config/oddisz_commons/tips.json` (merged
  across mods) in `onApplicationLoad` and adds each tip whose `mod` is enabled to the game's
  `com.fs.starfarer.title.O0OO.picker` (`title.D` in RC4 to RC6, `title.String` in 0.98a) (public static `WeightedRandomPicker<String>`, filled once by
  `loadTips()` from `data/strings/tips.json`). Any failure is logged and the tips are skipped.
- Andrzej picked the tips one by one: one or two per mod, mechanics only, each starting with a
  `[Mod name] - ` tag. No ads, no "Oddisz's". Ask before adding new ones.
- `checkTips` runs `contract/src/oddiszcommons/tips/TipsCheck`: real mod ids from the workspace,
  the tag, plain ASCII, the filter, and that the picker field still exists.

## Save deletion setting

- 1.2.0 (ODC ticket "LunaLib setting: skip the "type DELETE" save deletion confirmation"). LunaLib setting
  `odc_skipSaveDeleteConfirm` "Disable save deletion confirmation", off by default (`data/config/LunaSettings.csv`,
  icon `graphics/icons/oddisz_commons_icon.png` in `LunaSettingsConfig.json`). The author's request (2026-12-13): it
  removes only the "type DELETE" popup. Other confirmations (overwrite a save, exit without saving) stay.
- The game: the save list `campaign.save.LoadGameDialog` (real name) sits straight on the screen panel of
  `TitleScreenState` and `CampaignState`. Its Delete button opens `campaign.save.K` as the list's child. The same class
  K also asks before an overwrite and saves to a new slot, so `DeletePopup` recognises delete mode by its title label
  "Delete saved game". K's Delete button stays off until DELETE is typed (game setting
  `requireTypingDeleteToDeleteSave`): `DeletePopup` switches it on, calls `makeOptionInstant(0)` (never drawn) and
  `actionPerformed(null, button)`. The list then deletes the save as after a typed DELETE.
- Per frame: `TitleHook` (an EveryFrameCombatPlugin under "plugins" in `data/config/settings.json`, ticked by the
  battle behind the main menu, after the menus update) and `CampaignHook` (transient script, runs while paused: the
  campaign engine advances while the save list is open). `SaveDelete` reads the setting once and again when LunaLib
  reports a change. Any error turns it off for the session (logged).
- Hidden name: `campaign.save.K` (RC10). `checkSaveDelete` (contract/src/oddiszcommons/savedelete/SaveDeleteCheck)
  fails when a hotfix renames it or gives the name to another class: then change the import in `DeletePopup`.
- Tested in the test game on 2026-12-13 (RC10): campaign Load Game, main menu Load Game, Save As to a new slot (still
  asks), without LunaLib (vanilla popup).

## Shared furniture

- 1.3.0 (ODC ticket "Shared furniture: one storage and item type for every mod", From Zero FZ-47 / FZ-48, the
  author 2026-12-13: "my own unified furniture stuff ... the art to be like extendable with all of my other mods").
  `oddiszcommons.furniture.Furniture`: the piece list from `data/config/oddisz_commons/furniture.csv` (merged across
  mods, columns id, kind, picture; this mod ships only the header), the storage (sector persistent data
  `oddisz_furniture`, a plain HashMap id to count so the save holds no class of this mod), and places
  (`addPlace(key, Place)`: each mod writes what a piece does there into the item tooltip).
  `FurnitureItemPlugin` is every piece's item plugin: right-click stores it, the tooltip lists every place.
- Each mod owns its pieces (items, icons, rows in furniture.csv) and keeps its own record of what is placed:
  placing calls `take`, taking out calls `store`. From Zero 0.9.0 is the first user (30 cabin pieces).
  Landlordsector 2.9.0 moved its 21 pieces onto it (its own item plugin is gone; `HomeFurniture` registers
  "In a home"), so one storage serves homes and the captain's cabin.
- `checkFurniture` (contract/src/oddiszcommons/furniture/FurnitureCheck) reads rows as the game gives them,
  JSON nulls included.

## The Manage button

- `ManageBar` is the script and the agreement's entry point. Sector memory `$mgmt_bar` holds
  `{host, version 2, seam}`. Every mod in the agreement unsets it on load. The first to find the bottom bar
  adds the button and writes its seam class there. The others call that class's
  `registerTenant(modId, label, factoryClass, attentionKey, r, g, b)`.
- A tab is only a class name with static `buildMgmtConsole(float, float)` and `releaseMgmtConsole()`, with no
  page id passed. So each page owns one of the 12 classes in `Slots` (`Slots$S0` to `Slots$S11`).
- Game classes called directly (compiled against 0.98.5a-RC9 since 1.1.1): `CampaignState.getCore()`,
  `getEncounterDialog().getCoreUI()` when docked, the core screen (`getButtons`, `showPanelAsDialog`,
  `computePanelWidth`, `MAX_INTEL_WIDTH`, `getCurrentTab`, `dismiss`), the bar (`addButton(label, id, null, listener)`,
  `getButton`, `getButtons`, `BUTTON_WIDTH`, `BUTTON_PAD`), the button, the listener `ui.U`, the tab panel and the
  tab-closed hook `ui.newui.b.tabClosed`. Since 1.1.1 ManageBar names none of them: `activeCore(CampaignState::getCore)`
  infers the core screen's class, everything else is `var`, `ButtonAPI` or `UIPanelAPI`, and the static size limits
  are read through the instance. So a hotfix that renames them needs only a rebuild. Only `ManageShell` names hidden
  classes (its superclass, the tab panel, and the hook), and `Tips` names the tip picker `title.O0OO.picker` (same
  name in RC7 to RC9). `checkContract` finds the core, bar and button from `getCore()`, not by name.
  RC9 names: core `ui.newui.S`, bar `ui.newui.returnsuper`, button `ui.classnew`, panel `ui.z`, hook `ui.newui.b`,
  encounter dialog `ui.newui.Oo0O`; the addButton callback type is `title.new.super$oo` (Java keywords, so source
  cannot name it; passing null compiles).
  RC8 names: core `ui.newui.oOOo` + 252 `O` (a 256-letter name), bar `ui.newui.returnsuper`, button `ui.o0O0`,
  panel `ui.interfacenew`, hook `ui.newui.b`, encounter dialog `ui.newui.N`.
  RC7 names: core `ui.newui.oOOo`, bar `ui.newui.Y`, button `ui.classnew`, panel `ui.o000`, hook
  `ui.newui.floatsuper`.
  RC6 names: core `ui.newui.S`, bar `ui.newui.voidsuper`, panel `ui.z`, hook `ui.newui.b`, tips `title.D`.
  In 0.98a these were `ui.newui.L`, `ui.newui.thissuper`, `ui.n`, `ui.interfacenew` and `ui.newui.Y`.
  0.98.5a-RC4 had the bar as `ui.newui.X` and the button as `ui.classnew`; the RC6, RC7, RC8 and RC9 hotfixes renamed them again.
  The 0.98.5a bar still has the same 7 game buttons and the same backing image.
  A game update can rename these: `checkContract` then fails. Any error at run time turns the button off
  for the session.
- 1.0.2 (ODC ticket "Landlordsector page missing when one of Mamick's mods runs the Manage button"): everything
  that must survive a game update lives in classes that name no hidden game class (`checkContract` verifies it):
  `ManageJoin` (transient script: news flags, clearing `$mgmt_bar` on load, handing our pages to another mod's
  button), `ManageIntel` + `ManageDialog` (when no button shows our pages for 3 s: a "Manage" intel entry whose
  buttons open `ManageScreen` in `showCustomVisualDialog`, Escape or Close leaves), `ManageQueue` (queued tab).
  `ManageBar` only runs our own button; the plugin calls `ManageJoin.onGameLoad` first and `ManageBar.onGameLoad`
  inside a try. `Manage.openPage` tries our button, then the other mod's, then the dialog.
- 1.1.0 (ODC ticket "Others tab on the Manage screen for small mods"): `Manage.addOtherPage(modId, name, page)` puts a
  small mod's `ManagePage` in the shared **Others** tab (`OthersPage`, page id `Manage.OTHERS_ID`), registered with the
  first such page and removed with the last. A list of the mods on the left (its element covers its own panel from
  0,0, so its buttons take clicks), the picked page beside it. Andrzej's rule (2026-11-20): misc mods go there, not into
  tabs of their own. StarterPack's snapshots are the first.
- `BarPlate` extends the bar's backing image (`ui/tripad_button_holder`, 914 px, game buttons end at 903)
  under the added button.
- Project Arondight, Captain's Quarters and Liminal (Mamick, GPL 3) carry the other side. This code is
  written from scratch to match the agreement. Their source is not in this repository and must not be.

## Manage screen music

- 1.4.0 (ODC ticket "Pick the music on the Manage screen", the author 2026-12-15: "let me pick from the music we have
  available"). `ManageMusic`: every music set in the merged data/config/sounds.json ("music" keys, not music_none) by a
  readable name, or the game's own; the pick in saves/common `oddisz_commons/manage_music`, so it holds for every game.
  `ManageScreen` plays it when it opens (`playCustomMusic(1, 1, id, true)`) and stops it when it closes
  (`playCustomMusic(1, 1, null)`), so the game's own music comes back. The Music button sits right of the tabs; its list
  is a scroller over a solid dark backing (drawn in `renderBelow`), and a pick is handled on the next frame.
- The test harness runs games with the sound off: the music itself is not heard there.
- 1.4.1 (same ticket, Changes 2026-12-16, the author: "putting your cursor on a tooltip makes the music picker behind"):
  pages kept working under the open list. From Zero's and Landlordsector's `Canvas` read the mouse themselves
  (`Mouse.getX`, `isButtonDown`) and raise their own tooltip panel with `bringComponentToTop`, which the game repeats
  for every parent, so the whole page rose over the list; a click on a row also reached the page's button under it.
  Blocking mouse events does not help such pages. Now `toggleMusicList` takes the page off the screen (`frozen`) while
  the list is open and the screen's plugin draws it in `renderBelow` (`UIComponentAPI.render`; a removed panel keeps
  its last position). Off the screen a page gets no `advance` and no input. `thaw` puts it back once no mouse button is
  held (else a held button reads as a new click there). `musicBlocker` covers the page area: a click outside the list
  closes it. A tab switch or the screen closing clears `frozen` with the page.
- 1.5.0 (ODC ticket "Music player controls on the Manage screen", the author 2026-12-16: "shuffle, next/previous track,
  autoplay or repeat playing only this one. Kinda like spotify"). `ManageMusic` is a small player; a track is one music
  set. Tracks play with `playCustomMusic(1, 1, id, false)` (no game looping), and `ManageMusic.advance` (every frame from
  the screen's plugin) sees the end: the game reports a playing track by its file as the mod wrote it
  (`getCurrentMusicId`, "nothing" when none plays; `F`/`K` in starfarer_obf `String` package, `sound.H`), so `Track.files`
  keeps each set's file names (as written and without folder). Once seen, a different id means the track ended: Repeat
  one starts it again, Autoplay plays `next`. Not seen within 10 s (music off, the harness) = no auto-skip. A track that
  ends without our help brings the game's own music back within 0.5 s (its music thread), so the next track crossfades it
  out. Timers use `System.nanoTime` (frame times run slow in an unfocused window). Shuffle: a dealt order of every track,
  each once per round, a new round never starts with the track just played. Previous after 3 s restarts the track.
  Modes in saves/common `oddisz_commons/manage_music_player` (`shuffle=`, `repeat=one|autoplay`; defaults off, one).
- UI: Previous and Next are the game's buttons (CutStyle.TOP) beside the Music button, icons drawn in `Plugin.render`;
  Shuffle, Autoplay, Repeat one are area checkboxes in a header row of the list container (its plugin's `buttonPressed`
  -> `musicControl`). `showMusic` keeps the button name, the checked row and the toggles in step; the list opens with
  `ensureVisible` on the playing row. Tested in the harness (sound off): order, shuffle round, modes saved, Previous
  restart, and a faked track end for Autoplay and Repeat one. Real track ends need a game with sound.
