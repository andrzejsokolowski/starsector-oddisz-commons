package oddiszcommons.music;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;

import oddiszcommons.manage.Manage;

/**
 * 1.6.0: the campaign screens that can have their own music. Each plays the game's own music or one playlist
 * ({@link MusicPrefs#playlistOf}).
 */
public enum MusicScreen {
    SPACE("In space"),
    CHARACTER("Character"),
    FLEET("Fleet"),
    REFIT("Refit"),
    CARGO("Crew & Cargo"),
    MAP("Map"),
    INTEL("Intel"),
    COMMAND("Command"),
    MANAGE("Manage"),
    MARKET("Market (docked)"),
    ENCOUNTER("Fleet encounter"),
    /** Any other dialog (exploring, salvage) with no screen open over it: always the game's own music. */
    OTHER_DIALOG(null);

    /** The name shown on the Music tab; null for a screen that cannot be set. */
    public final String label;

    MusicScreen(String label) {
        this.label = label;
    }

    public boolean settable() {
        return label != null;
    }

    /**
     * The screen the player is on, or null while the game's menu is open (nothing changes then).
     *
     * <p>A dialog with a market or a fleet comes first while {@link MusicPrefs#dialogsFirst} is on (the author: "docking
     * to a market or being in the middle of talking to a fleet ... should take precedent over our own music - But if you
     * want, you can make it toggleable"), also when a screen is opened from it (Refit at a market). Off, an open screen
     * uses its own playlist there too.
     */
    static MusicScreen current() {
        if (Global.getSector() == null) return null;
        CampaignUIAPI ui = Global.getSector().getCampaignUI();
        if (ui == null || ui.isShowingMenu()) return null;
        MusicScreen open = Manage.isScreenOpen() ? MANAGE : of(ui.getCurrentCoreTab());
        InteractionDialogAPI dialog = ui.getCurrentInteractionDialog();
        if (dialog == null) return open != null ? open : SPACE;
        MusicScreen kind = dialogKind(dialog.getInteractionTarget());
        if (kind == OTHER_DIALOG || !MusicPrefs.dialogsFirst()) return open != null ? open : kind;
        return kind;
    }

    private static MusicScreen dialogKind(SectorEntityToken target) {
        if (target instanceof CampaignFleetAPI) return ENCOUNTER;
        MarketAPI market = target == null ? null : target.getMarket();
        if (market != null && !market.isPlanetConditionMarketOnly()) return MARKET;
        return OTHER_DIALOG;
    }

    private static MusicScreen of(CoreUITabId tab) {
        if (tab == null) return null;
        switch (tab) {
            case CHARACTER: return CHARACTER;
            case FLEET: return FLEET;
            case REFIT: return REFIT;
            case CARGO: return CARGO;
            case MAP: return MAP;
            case INTEL: return INTEL;
            case OUTPOSTS: return COMMAND;
            default: return null;
        }
    }
}
