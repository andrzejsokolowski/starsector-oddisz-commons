package oddiszcommons.manage;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.apache.log4j.Logger;
import org.json.JSONObject;

import com.fs.starfarer.api.Global;

/**
 * 1.4.0 (the author: "let me pick from the music we have available"): the music that plays while the Manage screen is
 * open. Every music set the game and the enabled mods list in data/config/sounds.json can be picked, or the game's own
 * (nothing changes). The pick is kept in saves/common, so it holds for every game.
 */
public final class ManageMusic {

    private static final Logger LOG = Global.getLogger(ManageMusic.class);
    private static final String FILE = "oddisz_commons/manage_music";

    /** One music set: its id and a name to show. */
    public static final class Track {
        public final String id;
        public final String name;

        Track(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static List<Track> tracks;
    private static String chosen;
    private static boolean read;
    /** True while our pick plays over the game's own music. */
    private static boolean playing;

    private ManageMusic() {
    }

    /** Every music set, by name. */
    public static synchronized List<Track> tracks() {
        if (tracks == null) {
            List<Track> out = new ArrayList<>();
            try {
                JSONObject music = Global.getSettings().getMergedJSON("data/config/sounds.json").getJSONObject("music");
                for (Iterator<?> it = music.keys(); it.hasNext(); ) {
                    String id = (String) it.next();
                    if ("music_none".equals(id)) continue;
                    out.add(new Track(id, nameOf(id)));
                }
            } catch (Exception e) {
                LOG.warn("OddiszCommons: the music list could not be read", e);
            }
            out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
            tracks = out;
        }
        return tracks;
    }

    /** "music_campaign_hyperspace" reads "Campaign hyperspace". */
    static String nameOf(String id) {
        String s = id.startsWith("music_") ? id.substring(6) : id;
        s = s.replace('_', ' ').trim();
        if (s.isEmpty()) return id;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** The picked music set's id, or null for the game's own. */
    public static synchronized String chosen() {
        if (!read) {
            read = true;
            try {
                String s = Global.getSettings().readTextFileFromCommon(FILE);
                chosen = s == null || s.trim().isEmpty() ? null : s.trim();
            } catch (Exception e) {
                chosen = null;
            }
        }
        return chosen;
    }

    /** The name of the pick, or "Game's own". */
    public static String chosenName() {
        String id = chosen();
        if (id == null) return "Game's own";
        for (Track t : tracks()) if (t.id.equals(id)) return t.name;
        return nameOf(id);
    }

    /** Picks a music set (null for the game's own), keeps it, and plays it now if the screen is open. */
    public static synchronized void choose(String id, boolean screenOpen) {
        chosen = id;
        read = true;
        try {
            Global.getSettings().writeTextFileToCommon(FILE, id == null ? "" : id);
        } catch (Exception e) {
            LOG.warn("OddiszCommons: the music pick could not be saved", e);
        }
        if (!screenOpen) return;
        if (id != null) {
            Global.getSoundPlayer().playCustomMusic(1, 1, id, true);
            playing = true;
        } else if (playing) {
            Global.getSoundPlayer().playCustomMusic(1, 1, null);
            playing = false;
        }
    }

    /** The Manage screen opened: play the pick, if any. */
    static synchronized void opened() {
        String id = chosen();
        if (id == null) return;
        try {
            Global.getSoundPlayer().playCustomMusic(1, 1, id, true);
            playing = true;
        } catch (RuntimeException e) {
            LOG.warn("OddiszCommons: music " + id + " could not play", e);
        }
    }

    /** The Manage screen closed: stop the pick, so the game's own music comes back. */
    static synchronized void closed() {
        if (!playing) return;
        playing = false;
        try {
            Global.getSoundPlayer().playCustomMusic(1, 1, null);
        } catch (RuntimeException e) {
            LOG.warn("OddiszCommons: the Manage music could not stop", e);
        }
    }
}
