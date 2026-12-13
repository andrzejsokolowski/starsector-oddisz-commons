package oddiszcommons.savedelete;

import java.lang.ref.WeakReference;

import org.apache.log4j.Logger;

import com.fs.starfarer.api.Global;

/**
 * The LunaLib setting "Disable save deletion confirmation" (off by default): when on, the game's "Delete saved
 * game" popup, which asks the player to type DELETE, is confirmed the frame it opens, so Delete in the save list
 * deletes at once.
 *
 * <p>{@link TitleHook} (the title screen) and {@link CampaignHook} (the campaign, while paused) call
 * {@link #tick()} every frame. Without LunaLib the setting reads as off and nothing happens. This class names no
 * hidden game class: only {@link DeletePopup} does, so a game hotfix that renames them turns the setting off for
 * the session (logged) instead of breaking the game.
 */
public final class SaveDelete {

    static final String MOD_ID = "oddisz_commons";
    static final String SETTING = "odc_skipSaveDeleteConfirm";

    private static final Logger LOG = Global.getLogger(SaveDelete.class);

    /** Null until read, and again after LunaLib reports a change. */
    private static Boolean on;
    private static boolean listening;
    private static boolean broken;
    /** The popup confirmed last: it stays on screen for a frame while it closes, and is not confirmed twice. */
    private static WeakReference<Object> confirmed = new WeakReference<>(null);

    private SaveDelete() {
    }

    /** Every frame on the title screen and in the campaign. Cheap when the setting is off. */
    public static void tick() {
        if (broken || !isOn()) return;
        try {
            Object popup = DeletePopup.confirmOpen(confirmed.get());
            if (popup != null) {
                confirmed = new WeakReference<>(popup);
                LOG.info("OddiszCommons: deleted a save without the type DELETE popup (setting "
                        + "\"Disable save deletion confirmation\" is on)");
            }
        } catch (Throwable t) {
            broken = true;
            LOG.warn("OddiszCommons: \"Disable save deletion confirmation\" does not fit this game version and is"
                    + " off until the game restarts. Saves are deleted the vanilla way.", t);
        }
    }

    static boolean isOn() {
        if (on == null) on = read();
        return on;
    }

    /** LunaLib saved new values for this mod. */
    static void settingsChanged() {
        on = null;
    }

    private static boolean read() {
        if (!Global.getSettings().getModManager().isModEnabled("lunalib")) return false;
        try {
            if (!listening) {
                LunaBridge.listen();
                listening = true;
            }
            return Boolean.TRUE.equals(LunaBridge.bool(SETTING));
        } catch (Throwable t) {
            LOG.warn("OddiszCommons: could not read the LunaLib setting " + SETTING + ", treating it as off", t);
            return false;
        }
    }
}
