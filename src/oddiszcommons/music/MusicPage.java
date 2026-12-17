package oddiszcommons.music;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.CutStyle;
import com.fs.starfarer.api.ui.Fonts;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TextFieldAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import oddiszcommons.manage.ManagePage;

/**
 * 1.6.0: the Music tab of the Manage screen. Now playing with the player's controls, the screens and their playlists,
 * and the library: every track, ten playlists set with the number keys (hover a track and press 1 to 9 or 0, as the
 * groups of Hullmods - Renewed), one playlist shown at a time, renamed, searched; a click plays a track now.
 *
 * <p>Built from the game's own parts in the player's colours (Claude Information, "UI: Kaysaar's guide"): section
 * headings, buttons, area checkboxes, text fields, the game's hover tooltips, a dark backing under the page.
 */
public final class MusicPage implements ManagePage {

    /** The Manage tab's id and name. */
    public static final String PAGE_ID = "oddisz_commons";
    public static final String TAB_NAME = "Music";

    private static final String FONT = "graphics/fonts/insignia15LTaa.fnt";
    private static final float LEFT_W = 330f;
    private static final float GAP = 20f;
    private static final float ROW_H = 22f;
    private static final float BTN_H = 24f;
    private static final float CYCLE_W = 170f;
    private static final String PREV = "odc_music_prev";
    private static final String NEXT = "odc_music_next";
    private static final String SHUFFLE = "odc_music_shuffle";
    private static final String AUTOPLAY = "odc_music_autoplay";
    private static final String ONE = "odc_music_one";
    private static final String FIRST = "odc_music_first";
    private static final String RENAME = "odc_music_rename";
    private static final String SCREEN = "odc_music_screen:";
    private static final String FILTER = "odc_music_filter:";
    /** The Playlists column: each playlist's key digit in its own place. */
    private static final String ALL_DIGITS = "1 2 3 4 5 6 7 8 9 0";
    /** The game's own font for group numbers (its zero is written with a stroke). */
    private static final String DIGIT_FONT = Fonts.GROUP_NUM_FONT;
    private static final int[] PLAYLIST_KEYS = {Keyboard.KEY_1, Keyboard.KEY_2, Keyboard.KEY_3, Keyboard.KEY_4,
            Keyboard.KEY_5, Keyboard.KEY_6, Keyboard.KEY_7, Keyboard.KEY_8, Keyboard.KEY_9, Keyboard.KEY_0};

    private CustomPanelAPI root;
    private float width;
    private float height;

    private LabelAPI nowName;
    private LabelAPI nowInfo;
    private ButtonAPI prev;
    private ButtonAPI next;
    private ButtonAPI shuffle;
    private ButtonAPI autoplay;
    private ButtonAPI one;
    private ButtonAPI first;
    private final Map<MusicScreen, ButtonAPI> screenButtons = new EnumMap<>(MusicScreen.class);

    private TooltipMakerAPI right;
    private float headerH;
    private final ButtonAPI[] filters = new ButtonAPI[MusicPrefs.PLAYLISTS + 1];
    private TextFieldAPI search;
    private TextFieldAPI nameField;
    private LabelAPI countLabel;
    /** One small label per playlist digit, drawn by the list on every row whose track is in that playlist. */
    private final LabelAPI[] digitLabels = new LabelAPI[MusicPrefs.PLAYLISTS + 1];
    /** Each digit's place in the column: where it stands in "1 2 3 4 5 6 7 8 9 0". */
    private final float[] digitOffsets = new float[MusicPrefs.PLAYLISTS + 1];
    private float digitsW;
    private float digitH;
    private CustomPanelAPI listBox;
    private final Map<String, ButtonAPI> rows = new LinkedHashMap<>();
    /** The playlists each listed track is in, kept current with the settings. */
    private final Map<String, int[]> rowPlaylists = new HashMap<>();
    private final List<String> shown = new ArrayList<>();
    /** 0 shows every track, 1 to 10 one playlist. Kept while the game runs. */
    private static int filter;
    private static String searchText = "";
    private float searchWait = -1f;

    private Object click;
    private Object rowClick;
    private int seenPlayer = -1;
    private int seenPrefs = -1;
    private final Set<Integer> heldKeys = new HashSet<>();

    @Override
    public CustomPanelAPI createPanel(float width, float height) {
        this.width = width;
        this.height = height;
        root = Global.getSettings().createCustom(width, height, new Plugin());
        makeDigits();
        buildLeft();
        buildRight();
        buildList();
        refresh(true);
        return root;
    }

    @Override
    public void panelClosed() {
        root = null;
        listBox = null;
        right = null;
        rows.clear();
        rowPlaylists.clear();
        screenButtons.clear();
        heldKeys.clear();
    }

    // ---- Left: now playing, the screens ----------------------------------------------------------------------------

    private void buildLeft() {
        TooltipMakerAPI el = root.createUIElement(LEFT_W, height, false);
        float y = 0f;
        heading(el, "Now playing", y);
        y += 26f;
        el.setParaFontOrbitron();
        nowName = el.addPara(" ", Misc.getHighlightColor(), 0f);
        nowName.getPosition().inTL(4f, y);
        el.setParaFontDefault();
        y += 22f;
        nowInfo = el.addPara(" ", Misc.getGrayColor(), 0f);
        nowInfo.getPosition().inTL(4f, y);
        y += 24f;
        prev = el.addButton("", PREV, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Alignment.MID, CutStyle.ALL,
                60f, BTN_H, 0f);
        prev.getPosition().inTL(0f, y);
        el.addTooltipToPrevious(tip("Previous track. After the first " + (int) Jukebox.RESTART_AFTER
                + " seconds of a track, it starts that track again."), TooltipMakerAPI.TooltipLocation.BELOW);
        next = el.addButton("", NEXT, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Alignment.MID, CutStyle.ALL,
                60f, BTN_H, 0f);
        next.getPosition().inTL(66f, y);
        el.addTooltipToPrevious(tip("Next track."), TooltipMakerAPI.TooltipLocation.BELOW);
        y += BTN_H + 6f;
        float tw = (LEFT_W - 8f) / 3f;
        shuffle = box(el, "Shuffle", SHUFFLE, 0f, y, tw,
                "Next and Autoplay pick a playlist's tracks in a random order, each once before any comes again.");
        autoplay = box(el, "Autoplay", AUTOPLAY, tw + 4f, y, tw,
                "When a track ends, the next one plays. With Autoplay and Repeat one both off, a track plays once,"
                        + " then the game's own music until you press Next or go to a screen with another playlist.");
        one = box(el, "Repeat one", ONE, 2f * (tw + 4f), y, tw,
                "The track plays again each time it ends (this comes before Autoplay). Click again to turn it off.");
        y += BTN_H + 16f;
        heading(el, "Screens", y);
        y += 26f;
        for (MusicScreen s : MusicScreen.values()) {
            if (!s.settable()) continue;
            LabelAPI name = el.addPara(s.label, Misc.getTextColor(), 0f);
            name.getPosition().inTL(4f, y + 3f);
            ButtonAPI b = el.addButton(" ", SCREEN + s.name(), Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                    Alignment.MID, CutStyle.ALL, CYCLE_W, ROW_H, 0f);
            b.getPosition().inTL(LEFT_W - CYCLE_W, y);
            el.addTooltipToPrevious(tip(screenTip(s)), TooltipMakerAPI.TooltipLocation.RIGHT);
            screenButtons.put(s, b);
            y += ROW_H + 4f;
        }
        y += 8f;
        first = box(el, "Markets and fleets keep their music", FIRST, 0f, y, LEFT_W,
                "On: while you are docked at a market or talking to a fleet, the Market and Fleet encounter settings above"
                        + " play, also in the screens you open from there (Refit at a market keeps the market's music)."
                        + " Off: the screens you open there play their own playlists.");
        root.addUIElement(el).inTL(0f, 0f);
    }

    private static String screenTip(MusicScreen s) {
        String where;
        switch (s) {
            case SPACE: where = "while you fly, with no screen or dialog open"; break;
            case MANAGE: where = "on this Manage screen"; break;
            case MARKET: where = "while you are docked at a market"; break;
            case ENCOUNTER: where = "while you are talking to a fleet, or it is talking to you"; break;
            default: where = "on the " + s.label + " screen"; break;
        }
        return "The music " + where + ": the game's own, or one of your playlists. Click for the next playlist,"
                + " right-click for the one before.";
    }

    // ---- Right: the library ----------------------------------------------------------------------------------------

    private float rightX() {
        return LEFT_W + GAP;
    }

    private float rightW() {
        return width - rightX();
    }

    private void buildRight() {
        if (right != null) root.removeComponent(right);
        float rw = rightW();
        float y = 0f;
        right = root.createUIElement(rw, 4f * BTN_H + 40f, false);
        heading(right, "Library", y);
        y += 26f;
        float fw = (rw - MusicPrefs.PLAYLISTS * 4f) / (MusicPrefs.PLAYLISTS + 1f);
        filters[0] = box(right, "All", FILTER + 0, 0f, y, fw, "Every track of the game and your mods.");
        for (int i = 1; i <= MusicPrefs.PLAYLISTS; i++) {
            int d = MusicPrefs.digit(i);
            filters[i] = box(right, chip(i), FILTER + i, i * (fw + 4f), y, fw,
                    "Shows only " + MusicPrefs.label(i) + ". Hover a track and press " + d
                            + " to put it in this playlist or take it out.");
        }
        y += BTN_H + 6f;
        search = right.addTextField(240f, BTN_H, FONT, 0f);
        search.getPosition().inTL(0f, y);
        search.setText(searchText);
        search.setMaxChars(30);
        search.setHint("Search");
        right.addTooltipToPrevious(tip("Search by track or mod name."), TooltipMakerAPI.TooltipLocation.BELOW);
        nameField = null;
        if (filter > 0) {
            LabelAPI l = right.addPara("Name", Misc.getGrayColor(), 0f);
            l.getPosition().inTL(260f, y + 4f);
            nameField = right.addTextField(190f, BTN_H, FONT, 0f);
            nameField.getPosition().inTL(305f, y);
            nameField.setText(MusicPrefs.name(filter));
            nameField.setMaxChars(MusicPrefs.NAME_MAX);
            ButtonAPI rename = right.addButton("Rename", RENAME, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                    Alignment.MID, CutStyle.ALL, 90f, BTN_H, 0f);
            rename.getPosition().inTL(501f, y);
            right.addTooltipToPrevious(tip("Gives " + MusicPrefs.label(filter) + " the name typed to its left."),
                    TooltipMakerAPI.TooltipLocation.BELOW);
        }
        countLabel = right.addPara(" ", Misc.getGrayColor(), 0f);
        countLabel.getPosition().inTL(Math.max(610f, rw - 240f), y + 4f);
        y += BTN_H + 6f;
        LabelAPI hint = right.addPara("Hover a track and press 1 to 9 or 0 to put it in that playlist or take it out."
                + " Click a track to play it now, again to stop.", Misc.getGrayColor(), 0f);
        hint.getPosition().inTL(0f, y);
        y += 22f;
        // The list's columns: the track, its mod, and the playlists it is in.
        right.addPara("Track", Misc.getGrayColor(), 0f).getPosition().inTL(8f, y);
        right.addPara("Mod", Misc.getGrayColor(), 0f).getPosition().inTL(sourceX(), y);
        LabelAPI playlistsHead = right.addPara("Playlists", Misc.getGrayColor(), 0f);
        playlistsHead.getPosition().inTL(digitsX(), y);
        right.addTooltipToPrevious(tip("The playlists a track is in, by their keys: 1 to 9, and 0 for the tenth."),
                TooltipMakerAPI.TooltipLocation.BELOW);
        y += 20f;
        headerH = y;
        root.addUIElement(right).inTL(rightX(), 0f);
    }

    private float sourceX() {
        return rightW() * 0.5f;
    }

    /** Where the Playlists column starts: its digits end just short of the row's right edge. */
    private float digitsX() {
        return rightW() - 30f - digitsW;
    }

    /** The ten digit labels in the game's small group-number font, and where each digit stands in the column. */
    private void makeDigits() {
        for (int i = 1; i <= MusicPrefs.PLAYLISTS; i++) {
            digitLabels[i] = Global.getSettings().createLabel(String.valueOf(MusicPrefs.digit(i)), DIGIT_FONT);
            digitLabels[i].setColor(Misc.getBrightPlayerColor());
        }
        LabelAPI m = digitLabels[1];
        for (int i = 1; i <= MusicPrefs.PLAYLISTS; i++) {
            digitOffsets[i] = m.computeTextWidth(ALL_DIGITS.substring(0, 2 * (i - 1)));
        }
        digitsW = m.computeTextWidth(ALL_DIGITS);
        digitH = m.computeTextHeight(ALL_DIGITS);
    }

    /** The playlists a track is in, as playlist numbers. */
    private static int[] playlistsOf(String trackId) {
        int n = 0;
        int[] in = new int[MusicPrefs.PLAYLISTS];
        for (int i = 1; i <= MusicPrefs.PLAYLISTS; i++) {
            if (MusicPrefs.members(i).contains(trackId)) in[n++] = i;
        }
        return Arrays.copyOf(in, n);
    }

    /**
     * Draws the Playlists column of the rows in view: each playlist the track is in shows its digit in that playlist's
     * own place, so a 2 always stands under the 2 above it.
     */
    private void renderDigits(float alphaMult) {
        if (listBox == null) return;
        PositionAPI box = listBox.getPosition();
        float bottom = box.getY();
        float top = bottom + box.getHeight();
        float x0 = box.getX() + digitsX();
        for (Map.Entry<String, ButtonAPI> e : rows.entrySet()) {
            int[] in = rowPlaylists.get(e.getKey());
            if (in == null || in.length == 0) continue;
            PositionAPI p = e.getValue().getPosition();
            float y = p.getY() + (p.getHeight() - digitH) / 2f;
            if (y < bottom || y + digitH > top) continue;
            for (int i : in) {
                LabelAPI l = digitLabels[i];
                l.getPosition().setLocation(x0 + digitOffsets[i], y);
                l.render(alphaMult);
            }
        }
    }

    private static String chip(int playlist) {
        String n = MusicPrefs.name(playlist);
        int d = MusicPrefs.digit(playlist);
        return n.isEmpty() ? String.valueOf(d) : d + " " + n;
    }

    /** The scrolling list of tracks, built again when the playlist shown or the search changes. */
    private void buildList() {
        if (listBox != null) root.removeComponent(listBox);
        float rw = rightW();
        List<Library.Track> tracks = visibleTracks();
        shown.clear();
        for (Library.Track t : tracks) shown.add(t.id);
        float step = ROW_H + 2f;
        float contentH = Math.max(1, tracks.size()) * step + 4f;
        float listH = Math.max(60f, height - headerH - 4f);
        listBox = root.createCustomPanel(rw, listH, null);
        TooltipMakerAPI scroller = listBox.createUIElement(rw, listH, true);
        CustomPanelAPI list = listBox.createCustomPanel(rw, contentH, new ListPlugin());
        TooltipMakerAPI el = list.createUIElement(rw, contentH, false);
        rows.clear();
        rowPlaylists.clear();
        float y = 2f;
        float sourceX = sourceX();
        for (Library.Track t : tracks) {
            ButtonAPI b = el.addAreaCheckbox(t.name, t.id, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                    Misc.getBrightPlayerColor(), rw - 16f, ROW_H, 0f, true);
            b.getPosition().inTL(2f, y);
            LabelAPI source = el.addPara(t.source, Misc.getGrayColor(), 0f);
            source.getPosition().inTL(sourceX, y + 3f);
            rows.put(t.id, b);
            rowPlaylists.put(t.id, playlistsOf(t.id));
            y += step;
        }
        if (tracks.isEmpty()) {
            String empty = filter > 0
                    ? "No tracks in " + MusicPrefs.label(filter) + " yet. Show All, hover a track and press "
                            + MusicPrefs.digit(filter) + "."
                    : "No track matches the search.";
            el.addPara(empty, Misc.getGrayColor(), 0f).getPosition().inTL(6f, 6f);
        }
        list.addUIElement(el).inTL(0f, 0f);
        scroller.addCustom(list, 0f);
        scroller.setHeightSoFar(contentH);
        listBox.addUIElement(scroller).inTL(0f, 0f);
        root.addComponent(listBox).inTL(rightX(), headerH);
        seenPlayer = -1;
    }

    private List<Library.Track> visibleTracks() {
        String q = searchText.trim().toLowerCase(Locale.ROOT);
        List<Library.Track> out = new ArrayList<>();
        Set<String> in = filter > 0 ? MusicPrefs.members(filter) : null;
        for (Library.Track t : Library.tracks()) {
            if (in != null && !in.contains(t.id)) continue;
            if (!q.isEmpty() && !t.name.toLowerCase(Locale.ROOT).contains(q)
                    && !t.source.toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(t);
        }
        return out;
    }

    // ---- Keeping it current ----------------------------------------------------------------------------------------

    private void refresh(boolean all) {
        if (root == null) return;
        int player = Jukebox.changes();
        int prefs = MusicPrefs.changes();
        if (all || player != seenPlayer) {
            seenPlayer = player;
            String name = Jukebox.nowPlaying();
            nowName.setText(name != null ? name : "The game's own music");
            int p = Jukebox.playlist();
            String info;
            if (Jukebox.isPreview()) {
                info = "Picked in the library, until it ends or you leave";
            } else if (p > 0) {
                info = "From " + MusicPrefs.label(p);
            } else if (Jukebox.resting() > 0) {
                info = MusicPrefs.label(Jukebox.resting()) + " played once: Next for more";
            } else {
                info = "No playlist on the Manage screen";
            }
            nowInfo.setText(info);
            String id = Jukebox.trackId();
            for (Map.Entry<String, ButtonAPI> e : rows.entrySet()) e.getValue().setChecked(e.getKey().equals(id));
            boolean step = Jukebox.canStep();
            prev.setEnabled(step);
            next.setEnabled(step);
        }
        if (all || prefs != seenPrefs) {
            seenPrefs = prefs;
            shuffle.setChecked(MusicPrefs.shuffle());
            autoplay.setChecked(MusicPrefs.autoplay());
            one.setChecked(MusicPrefs.repeatOne());
            first.setChecked(MusicPrefs.dialogsFirst());
            for (Map.Entry<MusicScreen, ButtonAPI> e : screenButtons.entrySet()) {
                int p = MusicPrefs.playlistOf(e.getKey());
                String text = p == 0 ? "Game's own" : MusicPrefs.label(p);
                if (p > 0 && MusicPrefs.members(p).isEmpty()) text += " (empty)";
                e.getValue().setText(text);
            }
            for (int i = 0; i <= MusicPrefs.PLAYLISTS; i++) filters[i].setChecked(i == filter);
            for (Map.Entry<String, int[]> e : rowPlaylists.entrySet()) e.setValue(playlistsOf(e.getKey()));
            String count = shown.size() + (shown.size() == 1 ? " track" : " tracks");
            countLabel.setText(filter > 0 ? MusicPrefs.label(filter) + ": " + count : count + " in the game and your mods");
        }
    }

    private void act(Object c) {
        String s = String.valueOf(c);
        if (PREV.equals(s)) {
            Jukebox.previous();
        } else if (NEXT.equals(s)) {
            Jukebox.next();
        } else if (SHUFFLE.equals(s)) {
            MusicPrefs.setShuffle(!MusicPrefs.shuffle());
            Jukebox.shuffleChanged();
        } else if (AUTOPLAY.equals(s)) {
            MusicPrefs.setAutoplay(!MusicPrefs.autoplay());
            Jukebox.modesChanged();
        } else if (ONE.equals(s)) {
            MusicPrefs.setRepeatOne(!MusicPrefs.repeatOne());
            Jukebox.modesChanged();
        } else if (FIRST.equals(s)) {
            MusicPrefs.setDialogsFirst(!MusicPrefs.dialogsFirst());
        } else if (RENAME.equals(s)) {
            if (filter > 0 && nameField != null) {
                MusicPrefs.rename(filter, nameField.getText());
                // The game's area checkboxes keep the text they were made with: the row of playlists is made again.
                buildRight();
            }
        } else if (s.startsWith(SCREEN)) {
            cycle(MusicScreen.valueOf(s.substring(SCREEN.length())), 1);
        } else if (s.startsWith(FILTER)) {
            int f = Integer.parseInt(s.substring(FILTER.length()));
            filter = f == filter && f > 0 ? 0 : f;
            buildRight();
            buildList();
        }
        refresh(true);
    }

    /** The next (or previous) choice for a screen: the game's own music, then playlists 1 to 10. */
    private static void cycle(MusicScreen s, int dir) {
        int p = Math.floorMod(MusicPrefs.playlistOf(s) + dir, MusicPrefs.PLAYLISTS + 1);
        MusicPrefs.setPlaylist(s, p);
    }

    /** The track row under the mouse, inside the visible part of the list, or null. */
    private String hoveredTrack() {
        if (listBox == null) return null;
        float scale = Global.getSettings().getScreenScaleMult();
        float mx = Mouse.getX() / scale;
        float my = Mouse.getY() / scale;
        if (!inside(listBox.getPosition(), mx, my)) return null;
        for (Map.Entry<String, ButtonAPI> e : rows.entrySet()) {
            if (inside(e.getValue().getPosition(), mx, my)) return e.getKey();
        }
        return null;
    }

    private static boolean inside(PositionAPI p, float x, float y) {
        return x >= p.getX() && x <= p.getX() + p.getWidth() && y >= p.getY() && y <= p.getY() + p.getHeight();
    }

    private static int playlistOfKey(int key) {
        for (int i = 0; i < PLAYLIST_KEYS.length; i++) if (PLAYLIST_KEYS[i] == key) return i + 1;
        return 0;
    }

    private boolean typing() {
        return (search != null && search.hasFocus()) || (nameField != null && nameField.hasFocus());
    }

    // ---- Small builders --------------------------------------------------------------------------------------------

    private static void heading(TooltipMakerAPI el, String text, float y) {
        el.addSectionHeading(text, Alignment.MID, 0f).getPosition().inTL(0f, y);
    }

    private static ButtonAPI box(TooltipMakerAPI el, String text, String id, float x, float y, float w, String tip) {
        ButtonAPI b = el.addAreaCheckbox(text, id, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                Misc.getBrightPlayerColor(), w, BTN_H, 0f);
        b.getPosition().inTL(x, y);
        el.addTooltipToPrevious(tip(tip), TooltipMakerAPI.TooltipLocation.BELOW);
        return b;
    }

    private static TooltipMakerAPI.TooltipCreator tip(final String text) {
        return new TooltipMakerAPI.TooltipCreator() {
            @Override
            public boolean isTooltipExpandable(Object tooltipParam) {
                return false;
            }

            @Override
            public float getTooltipWidth(Object tooltipParam) {
                return 320f;
            }

            @Override
            public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
                tooltip.addPara(text, 0f);
            }
        };
    }

    // ---- The list's plugin -----------------------------------------------------------------------------------------

    /** Takes the clicks on the track rows and draws their Playlists column over them. */
    private final class ListPlugin extends BaseCustomUIPanelPlugin {

        @Override
        public void buttonPressed(Object buttonId) {
            rowClick = buttonId;
        }

        @Override
        public void render(float alphaMult) {
            renderDigits(alphaMult);
        }
    }

    // ---- The page's plugin -----------------------------------------------------------------------------------------

    private final class Plugin extends BaseCustomUIPanelPlugin {

        private PositionAPI pos;

        @Override
        public void positionChanged(PositionAPI position) {
            pos = position;
        }

        /** The page's own dark backing (a market's picture shows behind the Manage screen while docked). */
        @Override
        public void renderBelow(float alphaMult) {
            if (pos == null) return;
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(0f, 0f, 0f, 0.88f * alphaMult);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(pos.getX(), pos.getY());
            GL11.glVertex2f(pos.getX() + pos.getWidth(), pos.getY());
            GL11.glVertex2f(pos.getX() + pos.getWidth(), pos.getY() + pos.getHeight());
            GL11.glVertex2f(pos.getX(), pos.getY() + pos.getHeight());
            GL11.glEnd();
            GL11.glPopAttrib();
        }

        @Override
        public void render(float alphaMult) {
            MusicIcons.draw(prev, next, alphaMult);
        }

        @Override
        public void buttonPressed(Object buttonId) {
            click = buttonId;
        }

        @Override
        public void advance(float amount) {
            if (root == null) return;
            if (click != null) {
                Object c = click;
                click = null;
                act(c);
            }
            if (rowClick != null) {
                String id = String.valueOf(rowClick);
                rowClick = null;
                if (id.equals(Jukebox.trackId()) && Jukebox.isPreview()) {
                    Jukebox.stopPreview();
                } else {
                    Jukebox.preview(id, shown);
                }
            }
            // The search runs a moment after the last key, so a long list is not built again on every letter.
            if (search != null && !search.getText().equals(searchText)) {
                searchText = search.getText();
                searchWait = 0.3f;
            }
            if (searchWait >= 0f) {
                searchWait -= amount;
                if (searchWait < 0f) buildList();
            }
            refresh(false);
        }

        /**
         * The number keys put the hovered track in a playlist or take it out, once per press. The page sees them before
         * the Manage screen's tabs, whose shortcuts are the same keys: a key used on a track is consumed. Right-click on a
         * screen's button picks the playlist before.
         */
        @Override
        public void processInput(List<InputEventAPI> events) {
            if (root == null) return;
            for (InputEventAPI e : events) {
                if (e.isConsumed()) continue;
                if (e.isKeyUpEvent()) {
                    heldKeys.remove(e.getEventValue());
                    continue;
                }
                if (e.isKeyDownEvent()) {
                    // Read everything first: the game refuses to read an event once it is consumed.
                    int key = e.getEventValue();
                    boolean repeat = e.isRepeat();
                    int p = playlistOfKey(key);
                    if (p == 0 || typing()) continue;
                    String id = hoveredTrack();
                    if (id == null) continue;
                    e.consume();
                    if (repeat || !heldKeys.add(key)) continue;
                    MusicPrefs.toggle(p, id);
                    if (filter == p && !MusicPrefs.members(p).contains(id)) buildList();
                    refresh(true);
                    continue;
                }
                if (e.isRMBDownEvent()) {
                    for (Map.Entry<MusicScreen, ButtonAPI> b : screenButtons.entrySet()) {
                        if (b.getValue().getPosition().containsEvent(e)) {
                            cycle(b.getKey(), -1);
                            e.consume();
                            refresh(true);
                            break;
                        }
                    }
                }
            }
        }
    }
}
