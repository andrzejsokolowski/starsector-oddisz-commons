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

## Music

History: 1.4.0 picked the Manage screen's music from a drop-down list, 1.4.1 kept the page behind that list off the screen
while it was open, 1.5.0 added the player (Previous, Next, Shuffle, Autoplay, Repeat one). 1.6.0 (ODC ticket "Music on
every campaign screen: playlists per screen, set with the number keys", the author 2026-12-16; first asked as a new mod,
then "You can put it inside the commons mod") replaced all of it with the `oddiszcommons.music` package:

- `Library`: every music set in the merged data/config/sounds.json (not music_none), by a readable name, with its mod:
  the first enabled mod whose own sounds.json (`loadJSON(path, modId)`) lists it, unless the game's own file
  (`loadJSON(path, false)`) has it. `Track.files` keeps each set's file names, as written and without the folder.
- `MusicScreen`: In space, Character, Fleet, Refit, Crew & Cargo, Map, Intel, Command, Manage, Market (docked), Fleet
  encounter, plus OTHER_DIALOG (always the game's music). `current()` reads `getCurrentCoreTab` (null while no tab is
  open), `Manage.isScreenOpen()` and the interaction dialog's target (a fleet = encounter, a real market = market).
  With `dialogsFirst` (on) a market or fleet dialog wins also over a screen opened from it; off, the open screen wins.
  null while the game's menu is open (nothing changes then).
- `MusicPrefs`: saves/common `oddisz_commons/music` (JSON): ten playlists (names, track ids; keys 1-9 and 0), each
  screen's playlist (0 = the game's own), shuffle, repeatOne (default), autoplay (default, since 1.6.1: the two switch
  on and off on their own), dialogsFirst (default). On the first start the
  1.5.0 pick (`oddisz_commons/manage_music`) becomes playlist 1 on the Manage screen and the 1.5.0 modes carry over.
- `Jukebox`: the player. `tick` every frame finds the screen and its playlist; the game's music where there is none.
  A track goes on when the next screen's playlist has it; else that playlist resumes (`lastOf`: the last track with
  Repeat one, the next one otherwise). Tracks play with `playCustomMusic(1, 1, id, false)` (no looping). The game
  reports a playing track by its file (`getCurrentMusicId`; "nothing" when none plays; decompiled `String.F`/`K`,
  `sound.H`): once our file has been seen, another id means it ended or the game's music took over (a market, a jump):
  Repeat one starts it again, Autoplay the next. Not seen within 10 s (music off, the muted harness) = never skipped.
  `stopIfOurs` fades our track out only while it is the one playing, so it never cuts a market's music that already
  took over. A track picked in the library (`preview`) plays while the Manage screen is open, then the playlist again.
  Shuffle: a dealt order per playlist, each track once per round. Previous after 3 s restarts the track. Timers use
  `System.nanoTime` (frames run slow in an unfocused window). Repeat one comes before Autoplay; with both off the
  playlist `resting` after its track: the game's music until the screen's playlist changes, Next, or a mode goes on.
  1.6.1 pacing (the author's crash report, 2026-12-17): the game's `sound.H` keeps one waiting track while the old one
  fades (1 s); a new request in that time replaces the waiting `sound.O` without closing it (its source, buffers and
  file stay open; the author's log had 16 after quick clicks). So every `playCustomMusic` call, stops too, goes through
  `request`: at most one per `MIN_GAP` (1.25 s), later ones wait and only the last is sent.
- `MusicTicker`: a transient `CampaignUIRenderingListener` (drawn every frame, also under screens and dialogs, where
  paused frame scripts can miss frames). Runs `Jukebox.tick` and the Next/Previous keys (`Keyboard.isKeyDown`, once
  per press). `MusicKeys`/`LunaKeys`: LunaLib Keycode settings `odc_musicNextKey`/`odc_musicPrevKey`, none by
  default: the game's LWJGL has no media keys. Any error turns the music off for the session (logged).
- `MusicPage` (since 1.7.0 a page of the Others tab, `Manage.addOtherPage`, page id `oddisz_commons`; the author: "I want to
  coalesce the "music" tab into "Others""): Now playing and the controls, the screens (click = next
  playlist, right-click = the one before), "Markets and fleets keep their music", the library (All or one playlist, search,
  rename, rows with the mod and the playlist digits). Hover a track and press 1-9 or 0 to toggle it in that playlist (as
  Hullmods - Renewed's groups): read the key and repeat flag before `consume()` (the game throws when a consumed event
  is read), consume only over a track so the Manage tab shortcuts (same keys) still work elsewhere. Area checkboxes keep
  the text they were made with: the playlist row is built again after a rename. The Playlists column (1.6.1) is drawn
  by the list's own plugin: ten `createLabel(digit, Fonts.GROUP_NUM_FONT)` labels, placed with
  `getPosition().setLocation` at each digit's place in "1 2 3 4 5 6 7 8 9 0" and `render`ed on the rows in view. A
  label's colour alpha is ignored (a see-through colour draws black, visible on a hovered or playing row), so hidden
  digits are never drawn instead.
- `ManageScreen`: Previous, "Music: <track>" (opens Others with Music picked, `OthersPage.show`) and Next in the tab row; `open` counts open screens
  for `Manage.isScreenOpen()`. The drop-down list, its blocker and the frozen page are gone.
- Tested in the harness (sound off, 2026-12-16): every screen and dialog kind, the market rule both ways, number keys,
  rename, search hint, a picked track, the keys. Real track ends need a game with sound.
