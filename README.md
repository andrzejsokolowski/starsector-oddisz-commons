# OddiszCommons

A Starsector 0.98.5a library mod by Oddisz: parts that Oddisz's mods share.
Forum topic: https://fractalsoftworks.com/forum/index.php?topic=36282

Needed by Omega Core Everywhere 1.2.3, Colonial Hypergrowth 1.0.2, Toolbox Economy Curves 1.0.3
(and newer) and Landlordsector.

## The Manage button

A **Manage (Y)** button on the campaign bottom bar, after Command. It also shows on that bar while
docked. Clicking it (or pressing Y) opens a full screen like Intel: one tab per mod along the top, and
that mod's page below. Tabs 1 to 9 also open with the number keys. The button only appears when at
least one installed mod has a page, and it pulses while a page has news.

Project Arondight, Captain's Quarters and Liminal carry their own Manage button. OddiszCommons shares
that button with them, so with any of them installed there is still one Manage button, with their
tabs and the tabs of Oddisz's mods side by side.

### Adding a page from another mod

Add `oddisz_commons` to the mod's `dependencies` in `mod_info.json`, put `OddiszCommons.jar` on the
compile path, and add the page once when the game starts:

```java
@Override
public void onApplicationLoad() {
    Manage.addPage("missions_renewed", "Missions", new MissionsPage());
}
```

A page builds its own panel each time its tab opens:

```java
public class MissionsPage implements ManagePage {
    @Override
    public CustomPanelAPI createPanel(float width, float height) {
        CustomPanelAPI panel = Global.getSettings().createCustom(width, height, new MyPlugin());
        TooltipMakerAPI text = panel.createUIElement(width, height, true);
        text.addPara("...", 0f);
        panel.addUIElement(text).inTL(0f, 0f);
        return panel;
    }

    @Override
    public boolean hasNews() {   // optional: the button and the tab pulse while true
        return false;
    }

    @Override
    public void panelClosed() {  // optional: the tab closed
    }
}
```

A small mod that needs only a little room can join the shared **Others** tab instead of taking a tab of
its own. The Others tab lists those mods down its left side and shows the picked mod's page beside the
list. The page is an ordinary `ManagePage`, built at the size left of the list:

```java
Manage.addOtherPage("starterpack", "StarterPack", new SnapshotPage());
```

The Others tab appears with the first page added this way and goes away with the last.
`Manage.openOtherPage(modId)` opens the screen on the Others tab with that mod picked. The tab blinks
while any of its pages has news.

`Manage.addPage(modId, tabName, tabColor, page)` gives the tab a colour. `Manage.openPage(modId)` opens
the screen on that page. Up to 12 pages fit. A page removed with `Manage.removePage` stays on another
mod's button until the next load.

## The colony ledger

`oddiszcommons.ledger.Ledger` keeps every change a mod makes to the game, with the way to undo it.
The mod puts every change that should exist right now through the ledger on each pass (usually each
frame), then calls `sweep()`. Whatever was not put through since the last sweep is undone: the core
was removed, the building was lost, a setting was switched off.

```java
private final Ledger ledger = new Ledger("My Mod");

@Override
public void advance(float amount) {
    for (MarketAPI market : Global.getSector().getEconomy().getMarketsCopy()) {
        if (wanted(market)) ledger.mult(market.getIncomeMult(), "mymod_income", 2f, "My Mod", market);
    }
    ledger.sweep();
}
```

- `mult` and `flat` work on `MutableStat` and `StatBonus`. `hold(target, id, undo)` keeps any other
  change, already made by the caller.
- A change that names its colony marks it when its value moves or is undone. By default the sweep
  then applies that colony's buildings again. `new Ledger(name, false)` only collects the colonies
  for `takeChangedColonies()`. `setChangeThreshold(0.001f)` ignores tiny moves.
- Call `releaseForSave()` from `beforeGameSave` so a save holds nothing of the mod. The next pass puts
  everything back. It does not apply colonies again, because that crashes during a save.
- An undo or a colony that throws is logged once in starsector.log and skipped.

## Loading screen tips

The game reads every mod's `data/strings/tips.json` before any mod code runs, so a tip there shows
even when its mod is not installed. OddiszCommons keeps its tips in
`data/config/oddisz_commons/tips.json` instead, each naming its mod, and adds a tip to the game's
tip list only when that mod is enabled:

```
{
	"tips":[
		{"mod":"missions_renewed", "tip":"[Missions - Renewed] - Check the deadline before you sign."},
		{"mod":"my_mod", "tip":"[My Mod] - A rarer tip.", "freq":0.5},
	],
}
```

Another mod can add its own tips by shipping a file at the same path. `freq` is optional (default 1,
the same as every base game tip). The very first loading screen of a launch comes before mod code
runs, so these tips show from the main menu on.

## Deleting saves without typing DELETE

With LunaLib installed, OddiszCommons has one setting in LunaLib's Mod Settings: **Disable save
deletion confirmation** (off by default). When it is on, Delete in the save list (Load Game on the
main menu, Load Game and Save As in the campaign) deletes the save at once. The game's popup that asks
you to type DELETE no longer appears. Other popups, such as the one before overwriting a save, still
appear. LunaLib is optional: without it the setting is off.

## Music on every campaign screen

The Manage screen has a **Music** page, on its Others tab. Every music track of the game and your enabled mods is in its library, with the
mod it comes from.

- **Playlists**: ten, on the keys 1 to 9 and 0. Hover a track and press a number to put it in that playlist or take it
  out. The Playlists column shows each playlist a track is in by its digit, every digit in its own place. Show one
  playlist, give it a name, search by track or mod name. Click a track to play it now.
- **Screens**: In space, Character, Fleet, Refit, Crew & Cargo, Map, Intel, Command, Manage, Market (docked) and Fleet
  encounter each play the game's own music or one playlist. Click a screen's button for the next playlist, right-click
  for the one before.
- **Markets and fleets keep their music** (on): while docked at a market or talking to a fleet, those settings play, also
  in screens opened from there. Off, those screens play their own playlists.
- **Player**: Previous, Next, Shuffle, Autoplay and Repeat one, within the playlist of the screen you are on. Each mode
  switches on and off with a click. Repeat one comes before Autoplay; with both off a track plays once, then the game's
  own music until you press Next or go to a screen with another playlist. The tab row of the Manage screen shows what
  plays, with Previous and Next beside it.
- **Keys**: with LunaLib, Next track and Previous track keys work on any screen (none set at first).

Everything is kept in `saves/common/oddisz_commons/music`, so it holds for every game.

## Shared furniture

One furniture storage for every mod that has furniture (since 1.3.0; From Zero's captain's cabin is the
first). Right-clicking a piece in the cargo puts it in the storage; a mod's own screen places it from
there. The piece's tooltip lists what it does in each place a mod has.

A piece is a special item with the plugin `oddiszcommons.furniture.FurnitureItemPlugin`, listed in the
mod's own `data/config/oddisz_commons/furniture.csv` (merged across mods):

```
id,kind,picture
mymod_lamp,light,
```

`kind` groups pieces (bed, wall, light...); `picture` is the sprite a place draws, the item's icon when
blank. A mod with a place for furniture registers it once, so tooltips say what pieces do there, and
moves pieces with `Furniture.take(id)` and `Furniture.store(id, 1)`:

```java
Furniture.addPlace("mymod_home", (id, tooltip, pad) -> {
    // write what the piece does in this place; return false when it does nothing here
    return false;
});
```

## Build

`./gradlew releaseZip` compiles against the game (`gradle.properties` names the game folder), runs the
checks and writes `OddiszCommons.zip` in this folder. `./gradlew testPageZip` writes
`OddiszCommonsTestPage.zip`, a separate test mod that adds one page. It is for testing only and is
never released.
