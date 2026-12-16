package oddiszcommons.music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModSpecAPI;

/**
 * Every music track the game and the enabled mods list in data/config/sounds.json ("music"), by name, with the mod it
 * comes from. A track is one music set: the game picks one of its files each time it plays.
 */
public final class Library {

    private static final Logger LOG = Global.getLogger(Library.class);
    private static final String SOUNDS = "data/config/sounds.json";

    /** One music set. */
    public static final class Track {
        public final String id;
        public final String name;
        /** "Starsector" or the name of the mod that adds it. */
        public final String source;
        /** Its files, as written and without their folder: the game reports a playing track by its file. */
        final List<String> files;

        Track(String id, String name, String source, List<String> files) {
            this.id = id;
            this.name = name;
            this.source = source;
            this.files = files;
        }
    }

    private static List<Track> tracks;
    private static Map<String, Track> byId;

    private Library() {
    }

    /** Every track, by name. */
    public static synchronized List<Track> tracks() {
        if (tracks == null) build();
        return tracks;
    }

    /** The track with this id, or null. */
    public static synchronized Track get(String id) {
        if (id == null) return null;
        if (tracks == null) build();
        return byId.get(id);
    }

    /** The name of a track id, also of one no longer in the game. */
    public static String nameOf(String id) {
        Track t = get(id);
        return t != null ? t.name : readable(id);
    }

    private static void build() {
        List<Track> out = new ArrayList<>();
        try {
            JSONObject music = Global.getSettings().getMergedJSON(SOUNDS).getJSONObject("music");
            Map<String, String> sources = sources();
            for (Iterator<?> it = music.keys(); it.hasNext(); ) {
                String id = (String) it.next();
                if ("music_none".equals(id)) continue;
                String source = sources.getOrDefault(id, "Starsector");
                out.add(new Track(id, readable(id), source, filesOf(music.optJSONArray(id))));
            }
        } catch (Exception e) {
            LOG.warn("OddiszCommons: the music list could not be read", e);
        }
        out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        tracks = Collections.unmodifiableList(out);
        byId = new HashMap<>();
        for (Track t : out) byId.put(t.id, t);
    }

    /**
     * Which mod adds each music set: the first enabled mod whose own sounds.json lists it, unless the game's own file
     * already has it (a mod that adds tracks to a vanilla set leaves it the game's).
     */
    private static Map<String, String> sources() {
        Map<String, String> out = new HashMap<>();
        Set<String> core = new HashSet<>();
        try {
            core.addAll(keys(Global.getSettings().loadJSON(SOUNDS, false)));
        } catch (Exception e) {
            LOG.info("OddiszCommons: the game's own sounds.json could not be read; tracks are named by mod only");
        }
        for (ModSpecAPI mod : Global.getSettings().getModManager().getEnabledModsCopy()) {
            Set<String> ids;
            try {
                ids = keys(Global.getSettings().loadJSON(SOUNDS, mod.getId()));
            } catch (Throwable notThere) {
                continue;
            }
            for (String id : ids) {
                if (!core.contains(id) && !out.containsKey(id)) out.put(id, mod.getName());
            }
        }
        return out;
    }

    private static Set<String> keys(JSONObject sounds) {
        Set<String> out = new HashSet<>();
        JSONObject music = sounds == null ? null : sounds.optJSONObject("music");
        if (music == null) return out;
        for (Iterator<?> it = music.keys(); it.hasNext(); ) out.add((String) it.next());
        return out;
    }

    /** The file names of one music set's entries ("file", or a "files" list), as written and without the folder. */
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
        int slash = Math.max(f.lastIndexOf('/'), f.lastIndexOf('\\'));
        if (slash >= 0) files.add(f.substring(slash + 1));
    }

    /** "music_campaign_hyperspace" reads "Campaign hyperspace". */
    static String readable(String id) {
        String s = id.startsWith("music_") ? id.substring(6) : id;
        s = s.replace('_', ' ').trim();
        if (s.isEmpty()) return id;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
