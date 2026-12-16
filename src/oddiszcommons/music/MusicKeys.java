package oddiszcommons.music;

import org.lwjgl.input.Keyboard;

import com.fs.starfarer.api.Global;

/**
 * 1.6.0: the Next and Previous track keys, LunaLib keybinds ({@link LunaKeys}); none until set there. The game's LWJGL
 * has no media keys (its Windows keyboard code maps none of them), and any other key may already be taken by the game or
 * a mod.
 */
public final class MusicKeys {

    static final String NEXT_SETTING = "odc_musicNextKey";
    static final String PREV_SETTING = "odc_musicPrevKey";
    static final int DEFAULT_NEXT = Keyboard.KEY_NONE;
    static final int DEFAULT_PREV = Keyboard.KEY_NONE;

    private static Integer next;
    private static Integer prev;
    private static boolean listening;

    private MusicKeys() {
    }

    static synchronized int next() {
        if (next == null) read();
        return next;
    }

    static synchronized int previous() {
        if (prev == null) read();
        return prev;
    }

    /** LunaLib saved new values. */
    static synchronized void changed() {
        next = null;
        prev = null;
    }

    static boolean isDown(int code) {
        return MusicTicker.keyDown(code);
    }

    private static void read() {
        next = DEFAULT_NEXT;
        prev = DEFAULT_PREV;
        if (!Global.getSettings().getModManager().isModEnabled("lunalib")) return;
        try {
            if (!listening) {
                LunaKeys.listen();
                listening = true;
            }
            Integer n = LunaKeys.key(NEXT_SETTING);
            Integer p = LunaKeys.key(PREV_SETTING);
            if (n != null) next = n;
            if (p != null) prev = p;
        } catch (Throwable t) {
            Global.getLogger(MusicKeys.class).warn("OddiszCommons: the music keys could not be read from LunaLib", t);
        }
    }
}
