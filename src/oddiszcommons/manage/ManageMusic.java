package oddiszcommons.manage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

import com.fs.starfarer.api.Global;

/**
 * 1.4.0 (the author: "let me pick from the music we have available"): the music that plays while the Manage screen is
 * open. Every music set the game and the enabled mods list in data/config/sounds.json can be picked, or the game's own
 * (nothing changes). The pick is kept in saves/common, so it holds for every game.
 *
 * <p>1.5.0 (the author: "shuffle, next/previous track, autoplay or repeat playing only this one. Kinda like spotify"): a
 * small player. A track is one music set of the list. Tracks play without the game's looping; {@link #advance} sees a
 * track end and starts the next one (Autoplay) or the same one again (Repeat one), so switching the mode never restarts
 * the track. The game names a playing track by its file (`getCurrentMusicId`, "nothing" when none plays), so each track
 * keeps its set's file names. A track that never shows up as playing (music off, or muted) is never skipped past.
 */
public final class ManageMusic {

    private static final Logger LOG = Global.getLogger(ManageMusic.class);
    private static final String FILE = "oddisz_commons/manage_music";
    private static final String MODES_FILE = "oddisz_commons/manage_music_player";
    /** Previous starts the track again once it has played this long, as music players do. */
    static final float RESTART_AFTER = 3f;
    /** A track not seen playing by then (music off, a broken file) is left alone. */
    private static final float GIVE_UP_AFTER = 10f;

    /** One music set: its id, a name to show, and the names of its files. */
    public static final class Track {
        public final String id;
        public final String name;
        final List<String> files;

        Track(String id, String name, List<String> files) {
            this.id = id;
            this.name = name;
            this.files = files;
        }
    }

    private static List<Track> tracks;
    private static String chosen;
    private static boolean read;
    /** True while our pick plays over the game's own music. */
    private static boolean playing;

    private static boolean shuffle;
    private static boolean repeatOne = true;
    private static boolean modesRead;
    /** Shuffle order of track ids and where the current track is in it. */
    private static List<String> order;
    private static int pos;
    private static final Random RANDOM = new Random();

    /** The file the game reported for the current track, once seen; null while waiting for it. */
    private static String playingFile;
    /** When the current track was started, on the real clock: music plays in real time, frames can run slower. */
    private static long startedAt;
    private static boolean gaveUp;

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
                    out.add(new Track(id, nameOf(id), filesOf(music.optJSONArray(id))));
                }
            } catch (Exception e) {
                LOG.warn("OddiszCommons: the music list could not be read", e);
            }
            out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
            tracks = out;
        }
        return tracks;
    }

    /**
     * The file names of one music set's entries ("file", or a "files" list), each as written and without its folder:
     * the game reports a playing track by its file as the mod wrote it.
     */
    static List<String> filesOf(JSONArray entries) {
        List<String> files = new ArrayList<>();
        if (entries == null) return files;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.optJSONObject(i);
            if (e == null) continue;
            addFile(files, e.optString("file", null));
            JSONArray many = e.optJSONArray("files");
            if (many != null) {
                for (int k = 0; k < many.length(); k++) addFile(files, many.optString(k, null));
            }
        }
        return files;
    }

    private static void addFile(List<String> files, String f) {
        if (f == null || f.isEmpty() || "null".equals(f)) return;
        files.add(f);
        String base = baseName(f);
        if (!base.equals(f)) files.add(base);
    }

    private static String baseName(String path) {
        int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    /** "music_campaign_hyperspace" reads "Campaign hyperspace". */
    static String nameOf(String id) {
        String s = id.startsWith("music_") ? id.substring(6) : id;
        s = s.replace('_', ' ').trim();
        if (s.isEmpty()) return id;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static Track track(String id) {
        if (id == null) return null;
        for (Track t : tracks()) if (t.id.equals(id)) return t;
        return null;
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
        Track t = track(id);
        return t != null ? t.name : nameOf(id);
    }

    // ---- Modes ---------------------------------------------------------------------------------------------------

    private static void readModes() {
        if (modesRead) return;
        modesRead = true;
        try {
            String s = Global.getSettings().readTextFileFromCommon(MODES_FILE);
            if (s == null) return;
            for (String line : s.split("\n")) {
                String l = line.trim();
                if (l.equals("shuffle=true")) shuffle = true;
                if (l.equals("shuffle=false")) shuffle = false;
                if (l.equals("repeat=one")) repeatOne = true;
                if (l.equals("repeat=autoplay")) repeatOne = false;
            }
        } catch (Exception e) {
            // Defaults: shuffle off, repeat one.
        }
    }

    private static void saveModes() {
        try {
            Global.getSettings().writeTextFileToCommon(MODES_FILE,
                    "shuffle=" + shuffle + "\nrepeat=" + (repeatOne ? "one" : "autoplay") + "\n");
        } catch (Exception e) {
            LOG.warn("OddiszCommons: the music player modes could not be saved", e);
        }
    }

    public static synchronized boolean shuffle() {
        readModes();
        return shuffle;
    }

    public static synchronized boolean repeatOne() {
        readModes();
        return repeatOne;
    }

    /** Shuffle on or off. Turning it on deals a new order that starts with the track playing now. */
    public static synchronized void setShuffle(boolean on) {
        readModes();
        shuffle = on;
        order = null;
        saveModes();
    }

    /** Repeat one (true) or Autoplay (false). Takes effect when the track ends; the track goes on. */
    public static synchronized void setRepeatOne(boolean one) {
        readModes();
        repeatOne = one;
        saveModes();
    }

    // ---- Playing -------------------------------------------------------------------------------------------------

    /** Picks a music set (null for the game's own), keeps it, and plays it now if the screen is open. */
    public static synchronized void choose(String id, boolean screenOpen) {
        keep(id);
        order = null;
        if (!screenOpen) return;
        if (id != null) {
            start(id);
        } else if (playing) {
            stop();
        }
    }

    /** Next track: the next in the list, or in the shuffle order. From the game's own music, the first one. */
    public static synchronized void next(boolean screenOpen) {
        String id = step(1);
        if (id == null) return;
        keep(id);
        if (screenOpen) start(id);
    }

    /**
     * Previous track. Once the track has played {@link #RESTART_AFTER} seconds it starts again instead, as music
     * players do.
     */
    public static synchronized void previous(boolean screenOpen) {
        if (screenOpen && playing && chosen() != null && secondsPlayed() > RESTART_AFTER) {
            start(chosen());
            return;
        }
        String id = step(-1);
        if (id == null) return;
        keep(id);
        if (screenOpen) start(id);
    }

    /** The track `dir` steps from the current one, in list order or the shuffle order; null when there are none. */
    private static String step(int dir) {
        readModes();
        List<Track> all = tracks();
        if (all.isEmpty()) return null;
        String current = chosen();
        if (!shuffle) {
            int i = -1;
            for (int k = 0; k < all.size(); k++) if (all.get(k).id.equals(current)) i = k;
            if (i < 0) return all.get(dir > 0 ? 0 : all.size() - 1).id;
            return all.get(Math.floorMod(i + dir, all.size())).id;
        }
        if (order == null || (current != null && !order.contains(current))) deal(current);
        // -1 from the game's own music: Next starts at the first track of the order, Previous at the last.
        pos = order.indexOf(current);
        int next = pos + dir;
        if (next >= order.size()) {
            // Every track played once: a new order, not starting with the track just played.
            deal(null);
            if (order.size() > 1 && order.get(0).equals(current)) Collections.swap(order, 0, order.size() - 1);
            next = 0;
        } else if (next < 0) {
            next = order.size() - 1;
        }
        pos = next;
        return order.get(pos);
    }

    /** A new shuffle order of every track, with `first` (if any) at its start. */
    private static void deal(String first) {
        order = new ArrayList<>();
        for (Track t : tracks()) order.add(t.id);
        Collections.shuffle(order, RANDOM);
        if (first != null && order.remove(first)) order.add(0, first);
        pos = 0;
    }

    private static void keep(String id) {
        chosen = id;
        read = true;
        try {
            Global.getSettings().writeTextFileToCommon(FILE, id == null ? "" : id);
        } catch (Exception e) {
            LOG.warn("OddiszCommons: the music pick could not be saved", e);
        }
    }

    private static void start(String id) {
        try {
            Global.getSoundPlayer().playCustomMusic(1, 1, id, false);
            playing = true;
        } catch (RuntimeException e) {
            LOG.warn("OddiszCommons: music " + id + " could not play", e);
            playing = false;
        }
        playingFile = null;
        startedAt = System.nanoTime();
        gaveUp = false;
    }

    private static float secondsPlayed() {
        return (System.nanoTime() - startedAt) / 1e9f;
    }

    private static void stop() {
        playing = false;
        playingFile = null;
        try {
            Global.getSoundPlayer().playCustomMusic(1, 1, null);
        } catch (RuntimeException e) {
            LOG.warn("OddiszCommons: the Manage music could not stop", e);
        }
    }

    /**
     * Every frame while the screen is open: sees the current track end and starts the next one (Autoplay) or the same
     * one (Repeat one). Returns true when the track changed, so the screen can show the new name.
     */
    static synchronized boolean advance(float amount) {
        if (!playing || chosen() == null || gaveUp) return false;
        String now = Global.getSoundPlayer().getCurrentMusicId();
        if (playingFile == null) {
            Track t = track(chosen());
            if (now != null && t != null && t.files.contains(now)) {
                playingFile = now;
            } else if (secondsPlayed() > GIVE_UP_AFTER) {
                gaveUp = true;
            }
            return false;
        }
        if (playingFile.equals(now)) return false;
        // The track ended (the game reports "nothing", or its own music took over).
        readModes();
        if (repeatOne) {
            start(chosen());
            return false;
        }
        next(true);
        return true;
    }

    /** The Manage screen opened: play the pick, if any. */
    static synchronized void opened() {
        String id = chosen();
        if (id == null) return;
        start(id);
    }

    /** The Manage screen closed: stop the pick, so the game's own music comes back. */
    static synchronized void closed() {
        if (!playing) return;
        stop();
    }
}
