package oddiszcommons.music;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

import com.fs.starfarer.api.Global;

/**
 * 1.6.0: the music settings, kept in saves/common so they hold for every game: ten playlists (keys 1 to 9 and 0, as the
 * groups of Hullmods - Renewed), each screen's playlist, Shuffle, Autoplay, Repeat one, and whether markets and fleets
 * keep their music.
 */
public final class MusicPrefs {

    /** Playlists 1 to 10; playlist 10 is on the 0 key. */
    public static final int PLAYLISTS = 10;
    public static final int NAME_MAX = 16;
    private static final String FILE = "oddisz_commons/music";
    /** The 1.4.0 pick and the 1.5.0 modes, carried over once. */
    private static final String OLD_PICK = "oddisz_commons/manage_music";
    private static final String OLD_MODES = "oddisz_commons/manage_music_player";
    private static final Logger LOG = Global.getLogger(MusicPrefs.class);

    private static boolean loaded;
    private static final String[] names = new String[PLAYLISTS + 1];
    private static final List<Set<String>> members = new ArrayList<>();
    private static final Map<MusicScreen, Integer> screens = new EnumMap<>(MusicScreen.class);
    private static boolean shuffle;
    private static boolean repeatOne = true;
    /** 1.6.1: Autoplay and Repeat one switch on and off on their own; with both off a track plays once. */
    private static boolean autoplay = true;
    private static boolean dialogsFirst = true;
    /** Bumped on every change, so open pages can see one. */
    private static int changes;

    private MusicPrefs() {
    }

    // ---- Reading --------------------------------------------------------------------------------------------------

    /** The key digit of a playlist: 1 to 9, and 0 for playlist 10. */
    public static int digit(int playlist) {
        return playlist % 10;
    }

    /** The playlist's own name, or "" when it has none. */
    public static synchronized String name(int playlist) {
        load();
        return names[playlist] == null ? "" : names[playlist];
    }

    /** "Playlist 3", or "3 Battle" once it has a name. */
    public static String label(int playlist) {
        String n = name(playlist);
        return n.isEmpty() ? "Playlist " + digit(playlist) : digit(playlist) + " " + n;
    }

    /** The track ids in a playlist, in the order they were added. */
    public static synchronized Set<String> members(int playlist) {
        load();
        return members.get(playlist);
    }

    /** The playlist a screen plays, or 0 for the game's own music. */
    public static synchronized int playlistOf(MusicScreen screen) {
        load();
        Integer p = screens.get(screen);
        return p == null ? 0 : p;
    }

    public static synchronized boolean shuffle() {
        load();
        return shuffle;
    }

    public static synchronized boolean repeatOne() {
        load();
        return repeatOne;
    }

    public static synchronized boolean autoplay() {
        load();
        return autoplay;
    }

    public static synchronized boolean dialogsFirst() {
        load();
        return dialogsFirst;
    }

    public static synchronized int changes() {
        return changes;
    }

    // ---- Changing -------------------------------------------------------------------------------------------------

    /** Puts a track in a playlist, or takes it out. Returns true when it is in the playlist afterwards. */
    public static synchronized boolean toggle(int playlist, String trackId) {
        load();
        Set<String> set = members.get(playlist);
        boolean in;
        if (set.remove(trackId)) {
            in = false;
        } else {
            set.add(trackId);
            in = true;
        }
        save();
        return in;
    }

    public static synchronized void rename(int playlist, String name) {
        load();
        String n = name == null ? "" : name.trim();
        if (n.length() > NAME_MAX) n = n.substring(0, NAME_MAX).trim();
        names[playlist] = n;
        save();
    }

    public static synchronized void setPlaylist(MusicScreen screen, int playlist) {
        load();
        if (playlist <= 0) {
            screens.remove(screen);
        } else {
            screens.put(screen, playlist);
        }
        save();
    }

    public static synchronized void setShuffle(boolean on) {
        load();
        shuffle = on;
        save();
    }

    public static synchronized void setRepeatOne(boolean one) {
        load();
        repeatOne = one;
        save();
    }

    public static synchronized void setAutoplay(boolean on) {
        load();
        autoplay = on;
        save();
    }

    public static synchronized void setDialogsFirst(boolean on) {
        load();
        dialogsFirst = on;
        save();
    }

    // ---- The file -------------------------------------------------------------------------------------------------

    private static void load() {
        if (loaded) return;
        loaded = true;
        members.clear();
        for (int i = 0; i <= PLAYLISTS; i++) members.add(new LinkedHashSet<>());
        String text = read(FILE);
        if (text == null || text.trim().isEmpty()) {
            carryOver();
            return;
        }
        try {
            JSONObject o = new JSONObject(text);
            JSONArray lists = o.optJSONArray("playlists");
            for (int i = 1; lists != null && i <= PLAYLISTS && i - 1 < lists.length(); i++) {
                JSONObject p = lists.optJSONObject(i - 1);
                if (p == null) continue;
                names[i] = p.isNull("name") ? "" : p.optString("name", "");
                JSONArray ids = p.optJSONArray("tracks");
                for (int k = 0; ids != null && k < ids.length(); k++) {
                    if (!ids.isNull(k)) members.get(i).add(ids.getString(k));
                }
            }
            JSONObject s = o.optJSONObject("screens");
            if (s != null) {
                for (Iterator<?> it = s.keys(); it.hasNext(); ) {
                    String key = (String) it.next();
                    try {
                        int p = s.getInt(key);
                        if (p >= 1 && p <= PLAYLISTS) screens.put(MusicScreen.valueOf(key), p);
                    } catch (Exception unknown) {
                        // A screen this version does not have.
                    }
                }
            }
            shuffle = o.optBoolean("shuffle", false);
            repeatOne = o.optBoolean("repeatOne", true);
            autoplay = o.optBoolean("autoplay", true);
            dialogsFirst = o.optBoolean("dialogsFirst", true);
        } catch (Exception e) {
            LOG.warn("OddiszCommons: the music settings could not be read; starting fresh", e);
        }
    }

    /** First start of 1.6.0: the 1.5.0 pick becomes playlist 1, played on the Manage screen; the modes stay. */
    private static void carryOver() {
        String pick = read(OLD_PICK);
        if (pick != null && !pick.trim().isEmpty()) {
            members.get(1).add(pick.trim());
            screens.put(MusicScreen.MANAGE, 1);
        }
        String modes = read(OLD_MODES);
        if (modes != null) {
            for (String line : modes.split("\n")) {
                String l = line.trim();
                if (l.equals("shuffle=true")) shuffle = true;
                if (l.equals("repeat=autoplay")) repeatOne = false;
            }
        }
        save();
    }

    private static String read(String file) {
        try {
            return Global.getSettings().readTextFileFromCommon(file);
        } catch (Exception e) {
            return null;
        }
    }

    private static void save() {
        changes++;
        try {
            JSONObject o = new JSONObject();
            JSONArray lists = new JSONArray();
            for (int i = 1; i <= PLAYLISTS; i++) {
                JSONObject p = new JSONObject();
                p.put("name", names[i] == null ? "" : names[i]);
                JSONArray ids = new JSONArray();
                for (String id : members.get(i)) ids.put(id);
                p.put("tracks", ids);
                lists.put(p);
            }
            o.put("playlists", lists);
            JSONObject s = new JSONObject();
            for (Map.Entry<MusicScreen, Integer> e : screens.entrySet()) s.put(e.getKey().name(), e.getValue().intValue());
            o.put("screens", s);
            o.put("shuffle", shuffle);
            o.put("repeatOne", repeatOne);
            o.put("autoplay", autoplay);
            o.put("dialogsFirst", dialogsFirst);
            Global.getSettings().writeTextFileToCommon(FILE, o.toString(2));
        } catch (Exception e) {
            LOG.warn("OddiszCommons: the music settings could not be saved", e);
        }
    }
}
