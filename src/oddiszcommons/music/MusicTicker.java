package oddiszcommons.music;

import org.apache.log4j.Logger;
import org.lwjgl.input.Keyboard;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.listeners.CampaignUIRenderingListener;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.util.Misc;

/**
 * 1.6.0: runs the {@link Jukebox} every frame of the campaign, in every screen and dialog, and reads the Next and Previous
 * keys. A rendering listener, because the game draws the campaign's interface layer on every frame, also while a screen
 * or a dialog pauses the game; paused frame scripts can miss frames there. Any error turns the music off for the session.
 */
public final class MusicTicker implements CampaignUIRenderingListener {

    private static final Logger LOG = Global.getLogger(MusicTicker.class);
    private static boolean broken;
    private boolean nextHeld;
    private boolean prevHeld;

    /** A game loaded: our music starts again from the screen's playlist. Transient: never in the save. */
    public static void onGameLoad() {
        Jukebox.reset();
        Global.getSector().getListenerManager().addListener(new MusicTicker(), true);
    }

    @Override
    public void renderInUICoordsAboveUIBelowTooltips(ViewportAPI viewport) {
        if (broken) return;
        try {
            Jukebox.tick();
            keys();
        } catch (Throwable t) {
            broken = true;
            LOG.warn("OddiszCommons: the music player stopped after an error; the game's own music plays until the game"
                    + " restarts", t);
        }
    }

    /** Next and Previous on any screen, once per press. */
    private void keys() {
        boolean next = MusicKeys.isDown(MusicKeys.next());
        boolean prev = MusicKeys.isDown(MusicKeys.previous());
        if (next && !nextHeld) skip(true);
        if (prev && !prevHeld) skip(false);
        nextHeld = next;
        prevHeld = prev;
    }

    private static void skip(boolean forward) {
        if (!Jukebox.canStep()) {
            message("No playlist plays here: set one under Others, Music on the Manage screen.");
            return;
        }
        if (forward) {
            Jukebox.next();
        } else {
            Jukebox.previous();
        }
        String name = Jukebox.nowPlaying();
        if (name != null) message("Now playing: " + name);
    }

    private static void message(String text) {
        try {
            Global.getSector().getCampaignUI().addMessage(text, Misc.getBasePlayerColor());
        } catch (RuntimeException ignored) {
            // No message line in this screen.
        }
    }

    @Override
    public void renderInUICoordsBelowUI(ViewportAPI viewport) {
    }

    @Override
    public void renderInUICoordsAboveUIAndTooltips(ViewportAPI viewport) {
    }

    /** True while a key is held; 0 means no key. */
    static boolean keyDown(int code) {
        return code > 0 && code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
    }
}
