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
 * the track ended or the game's own music took over (a market, a jump): Repeat one plays it again, else Autoplay the next
 * one; with both off (1.6.1) the playlist rests and the game's music plays until the screen's playlist changes or Next is
 * pressed. A track never seen playing (music off, the muted test game) is never skipped past. Stopping fades our track
 * out only while it is the one playing, so it never cuts the game's own music (a market's) that already took over.
 *
 * <p>1.6.1, pacing: the game's music player fades the old track out for a second and keeps the new one waiting
 * meanwhile. A second request in that second replaces the waiting track without ever closing it (decompiled
 * {@code sound.H}: the waiting {@code sound.O} keeps its sound source, its buffers and its open file). The author's log of
 * 2026-12-17 had 16 such tracks left open after quick clicks, before the game crashed. So the game hears from us at most
 * once per {@link #MIN_GAP}: a later request waits, and only the last one is sent.
 */
public final class Jukebox {

    /** Previous starts the track again once it has played this long, as music players do. */
    public static final float RESTART_AFTER = 3f;
    private static final float GIVE_UP_AFTER = 10f;
    /** Seconds between two requests to the game's music player: its one-second fade, and a little more. */
    static final float MIN_GAP = 1.25f;
    private static final Logger LOG = Global.getLogger(Jukebox.class);
    private static final Random RANDOM = new Random();

    /** The screen as of the last frame, for the Music tab. */
    private static MusicScreen screen;
    /** The playlist whose track plays; 0 for none. */
    private static int playlist;
    /** Our track that plays (or waits to be sent to the game), or null. */
    private static String track;
    private static boolean playing;
    /** A track picked on the Music tab: it plays while the Manage screen is open, then the screen's playlist again. */
    private static boolean preview;
    /** The tracks the Music tab showed when one was picked: Next and Previous step through them. */
    private static List<String> previewList;
    /** The track last sent to the game, or null once nothing of ours sounds (stopped, or it ended). */
    private static String sent;
    /** The file the game named for {@link #sent}, once seen. */
    private static String playingFile;
    private static long sentAt;
    private static boolean gaveUp;
    /** A request held back until {@link #MIN_GAP} has passed: a track id, or null to stop. */
    private static boolean held;
    private static String heldId;
    /** A playlist whose track ended with Autoplay and Repeat one off: the game's music plays until something changes. */
    private static int resting;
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
        sent = null;
        playingFile = null;
        held = false;
        heldId = null;
        resting = 0;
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

    /** The playlist that played a track once and rests (Autoplay and Repeat one off), or 0. */
    public static synchronized int resting() {
        return playing ? 0 : resting;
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
        if (!playing && resting > 0) playlist = resting;
        String id = step(1);
        if (id != null) start(id);
    }

    /** Previous track; once a track has played {@link #RESTART_AFTER} seconds, it starts again instead. */
    public static synchronized void previous() {
        if (playing && track != null && secondsPlayed() > RESTART_AFTER) {
            start(track);
            return;
        }
        if (!playing && resting > 0) playlist = resting;
        String id = step(-1);
        if (id != null) start(id);
    }

    /** True when Next and Previous have something to step through. */
    public static synchronized boolean canStep() {
        if (preview) return previewList != null && !previewList.isEmpty();
        int p = playlist > 0 ? playlist : resting;
        return p > 0 && !MusicPrefs.members(p).isEmpty();
    }

    /** Shuffle was switched: the next step deals a new order. */
    public static synchronized void shuffleChanged() {
        shuffleOrders.clear();
    }

    /** Autoplay or Repeat one was switched: a resting playlist plays on. */
    public static synchronized void modesChanged() {
        if (resting > 0) {
            resting = 0;
            changes++;
        }
    }

    // ---- Every frame ----------------------------------------------------------------------------------------------

    static synchronized void tick() {
        sendHeld();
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
        if (want != playlist) resting = 0;
        if (want == 0) {
            if (playing) stopIfOurs();
            playlist = 0;
            return;
        }
        if (!playing && resting == want) return;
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
        if (!playing || track == null || gaveUp || held) return;
        String now = Global.getSoundPlayer().getCurrentMusicId();
        if (playingFile == null) {
            Library.Track t = Library.get(track);
            if (now != null && t != null && t.files.contains(now)) {
                playingFile = now;
            } else if (secondsSinceSent() > GIVE_UP_AFTER) {
                gaveUp = true;
            }
            return;
        }
        if (playingFile.equals(now)) return;
        // Ours no longer sounds.
        sent = null;
        playingFile = null;
        if (preview) {
            // The picked track ended: back to the screen's playlist.
            preview = false;
            previewList = null;
            playing = false;
            playlist = -1;
            changes++;
            return;
        }
        if (MusicPrefs.repeatOne()) {
            start(track);
            return;
        }
        String id = MusicPrefs.autoplay() ? step(1) : null;
        if (id != null) {
            start(id);
            return;
        }
        // Played once: the game's own music until the playlist changes, Next is pressed, or a mode is switched on.
        playing = false;
        resting = playlist;
        changes++;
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
        track = id;
        playing = true;
        resting = 0;
        request(id);
        if (!preview && playlist > 0) lastOf.put(playlist, id);
        changes++;
    }

    /** Stops our track, but only while it is the one playing: the game's own music may already have taken over. */
    private static void stopIfOurs() {
        // A track still waiting to be sent never starts.
        held = false;
        heldId = null;
        if (sent != null) {
            String now = Global.getSoundPlayer().getCurrentMusicId();
            boolean ours = playingFile != null ? playingFile.equals(now) : !gaveUp && secondsSinceSent() < RESTART_AFTER;
            if (ours) request(null);
        }
        playing = false;
        track = null;
        changes++;
    }

    // ---- Talking to the game's music player, at most once per MIN_GAP ---------------------------------------------

    private static void request(String id) {
        if (sentAt != 0L && secondsSinceSent() < MIN_GAP) {
            held = true;
            heldId = id;
            return;
        }
        send(id);
    }

    private static void sendHeld() {
        if (held && secondsSinceSent() >= MIN_GAP) send(heldId);
    }

    private static void send(String id) {
        held = false;
        heldId = null;
        sentAt = System.nanoTime();
        sent = id;
        playingFile = null;
        gaveUp = false;
        try {
            if (id == null) {
                Global.getSoundPlayer().playCustomMusic(1, 1, null);
            } else {
                Global.getSoundPlayer().playCustomMusic(1, 1, id, false);
            }
        } catch (RuntimeException e) {
            LOG.warn("OddiszCommons: music " + (id == null ? "stop" : id) + " failed", e);
            sent = null;
            if (id != null && id.equals(track) && playing) {
                // Not tried again every second: the playlist rests until something changes.
                playing = false;
                if (!preview && playlist > 0) resting = playlist;
                changes++;
            }
        }
    }

    private static float secondsSinceSent() {
        return (System.nanoTime() - sentAt) / 1e9f;
    }

    /** How long the current track has played; 0 while it still waits to be sent. */
    private static float secondsPlayed() {
        return held ? 0f : secondsSinceSent();
    }
}
