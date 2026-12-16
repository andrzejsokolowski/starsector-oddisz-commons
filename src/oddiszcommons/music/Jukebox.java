package oddiszcommons.music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.apache.log4j.Logger;

import com.fs.starfarer.api.Global;

/**
 * 1.6.0 (the author: "change the music in more screens ... Make it possible to make playlists and apply them for each
 * screen"): plays each screen's playlist, with the 1.5.0 player (Previous, Next, Shuffle, Autoplay, Repeat one).
 *
 * <p>{@link #tick} runs every frame from {@link MusicTicker}. It finds the screen ({@link MusicScreen#current}) and its
 * playlist. The game's own music plays where a screen has none. A track goes on when the next screen's playlist has it
 * too; otherwise that playlist starts where it was left (or with its next track).
 *
 * <p>Tracks play without the game's looping ({@code playCustomMusic(1, 1, id, false)}). The game reports a playing track
 * by its file ({@code getCurrentMusicId}, "nothing" when none plays). Once our file has been seen, a different one means
 * the track ended or the game's own music took over (a market, a jump): Repeat one plays it again, Autoplay the next one.
 * A track never seen playing (music off, the muted test game) is never skipped past. Stopping fades our track out only
 * while it is the one playing, so it never cuts the game's own music (a market's) that already took over.
 */
public final class Jukebox {

    /** Previous starts the track again once it has played this long, as music players do. */
    public static final float RESTART_AFTER = 3f;
    private static final float GIVE_UP_AFTER = 10f;
    private static final Logger LOG = Global.getLogger(Jukebox.class);
    private static final Random RANDOM = new Random();

    /** The screen as of the last frame, for the Music tab. */
    private static MusicScreen screen;
    /** The playlist whose track plays; 0 for none. */
    private static int playlist;
    /** Our track that plays, or null. */
    private static String track;
    private static boolean playing;
    /** A track picked on the Music tab: it plays while the Manage screen is open, then the screen's playlist again. */
    private static boolean preview;
    /** The tracks the Music tab showed when one was picked: Next and Previous step through them. */
    private static List<String> previewList;
    private static String playingFile;
    private static long startedAt;
    private static boolean gaveUp;
    private static final Map<Integer, List<String>> shuffleOrders = new HashMap<>();
    private static final Map<Integer, String> lastOf = new HashMap<>();
    /** Bumped whenever what plays changes, so open pages can follow. */
    private static int changes;

    private Jukebox() {
    }

    /** A game loaded: nothing of ours plays any more. */
    public static synchronized void reset() {
        playing = false;
        track = null;
        playlist = 0;
        preview = false;
        previewList = null;
        playingFile = null;
        changes++;
    }

    // ---- What the Music tab and the Manage screen show ------------------------------------------------------------

    /** The name of our track that plays, or null while the game's own music plays. */
    public static synchronized String nowPlaying() {
        return playing && track != null ? Library.nameOf(track) : null;
    }

    public static synchronized String trackId() {
        return playing ? track : null;
    }

    public static synchronized MusicScreen screen() {
        return screen;
    }

    /** The playlist whose track plays, or 0. */
    public static synchronized int playlist() {
        return playing && !preview ? Math.max(playlist, 0) : 0;
    }

    public static synchronized boolean isPreview() {
        return playing && preview;
    }

    public static synchronized int changes() {
        return changes;
    }

    // ---- The player -----------------------------------------------------------------------------------------------

    /** Plays a track now, from the Music tab, until the Manage screen closes or the track ends. */
    public static synchronized void preview(String id, List<String> shown) {
        preview = true;
        previewList = shown == null ? null : new ArrayList<>(shown);
        start(id);
    }

    /** Ends a preview: the screen's own playlist (or the game's music) takes over on the next frame. */
    public static synchronized void stopPreview() {
        if (!preview) return;
        preview = false;
        previewList = null;
        playlist = -1;
        changes++;
    }

    /** Next track of the playlist that plays, or of the tracks a preview was picked from. */
    public static synchronized void next() {
        String id = step(1);
        if (id != null) start(id);
    }

    /** Previous track; once a track has played {@link #RESTART_AFTER} seconds, it starts again instead. */
    public static synchronized void previous() {
        if (playing && track != null && secondsPlayed() > RESTART_AFTER) {
            start(track);
            return;
        }
        String id = step(-1);
        if (id != null) start(id);
    }

    /** True when Next and Previous have something to step through. */
    public static synchronized boolean canStep() {
        if (preview) return previewList != null && !previewList.isEmpty();
        return playlist > 0 && !MusicPrefs.members(playlist).isEmpty();
    }

    /** Shuffle was switched: the next step deals a new order. */
    public static synchronized void shuffleChanged() {
        shuffleOrders.clear();
    }

    // ---- Every frame ----------------------------------------------------------------------------------------------

    static synchronized void tick() {
        MusicScreen now = MusicScreen.current();
        if (now == null) return;
        if (now != screen) {
            screen = now;
            changes++;
        }
        if (preview && now != MusicScreen.MANAGE) {
            preview = false;
            previewList = null;
            playlist = -1;
        }
        if (preview) {
            watch();
            return;
        }
        int want = now.settable() ? MusicPrefs.playlistOf(now) : 0;
        if (want > 0 && MusicPrefs.members(want).isEmpty()) want = 0;
        if (want == 0) {
            if (playing) stopIfOurs();
            playlist = 0;
            return;
        }
        if (want != playlist || !playing) {
            playlist = want;
            changes++;
            if (playing && track != null && MusicPrefs.members(want).contains(track)) {
                lastOf.put(want, track);
                watch();
                return;
            }
            String first = resume(want);
            if (first != null) start(first);
            return;
        }
        watch();
    }

    /** Sees the track end (or the game's own music take over) and goes on. */
    private static void watch() {
        if (!playing || track == null || gaveUp) return;
        String now = Global.getSoundPlayer().getCurrentMusicId();
        if (playingFile == null) {
            Library.Track t = Library.get(track);
            if (now != null && t != null && t.files.contains(now)) {
                playingFile = now;
            } else if (secondsPlayed() > GIVE_UP_AFTER) {
                gaveUp = true;
            }
            return;
        }
        if (playingFile.equals(now)) return;
        if (preview) {
            // The picked track ended: back to the screen's playlist.
            preview = false;
            previewList = null;
            playing = false;
            playingFile = null;
            playlist = -1;
            changes++;
            return;
        }
        if (MusicPrefs.repeatOne()) {
            start(track);
            return;
        }
        String id = step(1);
        if (id != null) {
            start(id);
        } else {
            playing = false;
            changes++;
        }
    }

    /** Where a playlist goes on: its last track with Repeat one, else the track after it, else its first. */
    private static String resume(int p) {
        String last = lastOf.get(p);
        if (last != null && MusicPrefs.members(p).contains(last)) {
            if (MusicPrefs.repeatOne()) return last;
            String saved = track;
            track = last;
            String next = step(1);
            track = saved;
            return next;
        }
        List<String> list = ordered(p);
        if (list.isEmpty()) return null;
        if (MusicPrefs.shuffle()) return list.get(RANDOM.nextInt(list.size()));
        return list.get(0);
    }

    /** The track `dir` steps from the current one, in the playlist (by name), the shuffle order or the preview list. */
    private static String step(int dir) {
        List<String> list;
        int key;
        if (preview) {
            list = previewList;
            key = -1;
        } else {
            if (playlist <= 0) return null;
            list = ordered(playlist);
            key = playlist;
        }
        if (list == null || list.isEmpty()) return null;
        String current = track;
        if (!MusicPrefs.shuffle()) {
            int i = list.indexOf(current);
            if (i < 0) return list.get(dir > 0 ? 0 : list.size() - 1);
            return list.get(Math.floorMod(i + dir, list.size()));
        }
        List<String> order = shuffleOrders.get(key);
        if (order == null || order.size() != list.size() || !new HashSet<>(order).equals(new HashSet<>(list))) {
            order = deal(list, current);
            shuffleOrders.put(key, order);
        }
        int next = order.indexOf(current) + dir;
        if (next >= order.size()) {
            // Every track played once: a new order, not starting with the track just played.
            order = deal(list, null);
            if (order.size() > 1 && order.get(0).equals(current)) Collections.swap(order, 0, order.size() - 1);
            shuffleOrders.put(key, order);
            next = 0;
        } else if (next < 0) {
            next = order.size() - 1;
        }
        return order.get(next);
    }

    private static List<String> deal(List<String> list, String first) {
        List<String> order = new ArrayList<>(list);
        Collections.shuffle(order, RANDOM);
        if (first != null && order.remove(first)) order.add(0, first);
        return order;
    }

    /** A playlist's tracks by name, the ones still in the game first; tracks of mods no longer enabled are left out. */
    private static List<String> ordered(int p) {
        List<String> out = new ArrayList<>();
        for (Library.Track t : Library.tracks()) {
            if (MusicPrefs.members(p).contains(t.id)) out.add(t.id);
        }
        return out;
    }

    private static void start(String id) {
        try {
            Global.getSoundPlayer().playCustomMusic(1, 1, id, false);
            playing = true;
        } catch (RuntimeException e) {
            LOG.warn("OddiszCommons: music " + id + " could not play", e);
            playing = false;
        }
        track = id;
        playingFile = null;
        startedAt = System.nanoTime();
        gaveUp = false;
        if (!preview && playlist > 0) lastOf.put(playlist, id);
        changes++;
    }

    /** Stops our track, but only while it is the one playing: the game's own music may already have taken over. */
    private static void stopIfOurs() {
        String now = Global.getSoundPlayer().getCurrentMusicId();
        boolean ours = playingFile != null ? playingFile.equals(now) : !gaveUp && secondsPlayed() < RESTART_AFTER;
        if (ours) {
            try {
                Global.getSoundPlayer().playCustomMusic(1, 1, null);
            } catch (RuntimeException e) {
                LOG.warn("OddiszCommons: the music could not stop", e);
            }
        }
        playing = false;
        playingFile = null;
        track = null;
        changes++;
    }

    private static float secondsPlayed() {
        return (System.nanoTime() - startedAt) / 1e9f;
    }
}
