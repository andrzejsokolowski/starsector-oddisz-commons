package oddiszcommons.manage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.CutStyle;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

/** The Manage screen: a row of tabs, one per page, and the chosen page below them. */
final class ManageScreen {

    static final float TAB_WIDTH = 130f;
    static final float TAB_HEIGHT = 18f;
    static final float TAB_GAP = 6f;
    static final float CONTENT_TOP = TAB_HEIGHT + 8f;
    private static final float FLASH_EVERY = 0.6f;
    private static final String TAB_PREFIX = "oddisz_commons_tab:";
    private static final String CLOSE_ID = "oddisz_commons_close";
    /** 1.4.0: the Music button and the list it opens; a pick of the game's own music. */
    private static final String MUSIC_ID = "oddisz_commons_music";
    private static final String GAME_MUSIC = "oddisz_commons_music_game";
    private static final float MUSIC_W = 260f;
    private static final float LIST_W = 300f;
    private static final float ROW_H = 24f;
    /** 1.5.0: the player. Previous and Next beside the Music button, the modes at the top of the list. */
    private static final String PREV_ID = "oddisz_commons_music_prev";
    private static final String NEXT_ID = "oddisz_commons_music_next";
    private static final String SHUFFLE_ID = "oddisz_commons_music_shuffle";
    private static final String AUTOPLAY_ID = "oddisz_commons_music_autoplay";
    private static final String ONE_ID = "oddisz_commons_music_one";
    private static final float NAV_W = 28f;
    private static final float NAV_GAP = 4f;
    private static final float HEADER_H = ROW_H + 6f;
    private ButtonAPI prevButton;
    private ButtonAPI nextButton;
    private ButtonAPI shuffleBox;
    private ButtonAPI autoplayBox;
    private ButtonAPI oneBox;
    private final Map<String, ButtonAPI> rowButtons = new LinkedHashMap<>();
    /** A click on Previous or Next, or on a mode toggle, handled on the next frame. */
    private Object musicNav;
    private Object musicControl;
    private ButtonAPI musicButton;
    private CustomPanelAPI musicList;
    /** 1.4.1: under the open list, over the page area: takes the mouse there, and a click outside the list closes it. */
    private CustomPanelAPI musicBlocker;
    /**
     * 1.4.1: the page, taken off the screen while the music list is open and drawn as it was by the screen itself. Off the
     * screen it gets no updates and no mouse, so nothing on it can open a tooltip, rise over the list or take a click.
     */
    private CustomPanelAPI frozen;
    /** 1.4.1: the list closed; the page goes back once no mouse button is held. */
    private boolean thawWanted;
    /** A pick from the list, handled on the next frame (not while the list's own click is running). */
    private Object musicPick;
    private boolean musicToggle;
    /** 1.4.1: a click on the page outside the open list, handled on the next frame. */
    private boolean musicClose;

    /** The tab the player last looked at, so the screen reopens on it. */
    private static String lastTab;

    private final List<Tenant> tenants;
    private final Map<String, ButtonAPI> tabButtons = new LinkedHashMap<>();
    private final float width;
    private final float height;
    private final CustomPanelAPI root;
    private CustomPanelAPI content;
    private Tenant selected;
    private float flashTimer;
    /** 1.0.2: closes the dialog the screen sits in (the intel fallback); null on the bottom bar's tab. */
    private final Runnable onClose;

    ManageScreen(List<Tenant> tenants, float width, float height) {
        this(tenants, width, height, null);
    }

    ManageScreen(List<Tenant> tenants, float width, float height, Runnable onClose) {
        this.onClose = onClose;
        this.tenants = tenants;
        this.width = width;
        this.height = height;
        this.root = Global.getSettings().createCustom(width, height, new Plugin());
        buildTabs();
        // 1.4.0: the picked music plays while the screen is open.
        ManageMusic.opened();
    }

    static void forgetLastTab() {
        lastTab = null;
    }

    CustomPanelAPI root() {
        return root;
    }

    private void buildTabs() {
        TooltipMakerAPI row = root.createUIElement(width, TAB_HEIGHT + 4f, false);
        int i = 0;
        for (Tenant t : tenants) {
            boolean numbered = i < 9;
            String label = numbered ? "[" + (i + 1) + "] " + t.label : t.label;
            ButtonAPI tab = row.addButton(label, TAB_PREFIX + t.modId,
                    t.color != null ? t.color : Misc.getBrightPlayerColor(), Misc.getDarkPlayerColor(),
                    Alignment.MID, CutStyle.TOP, TAB_WIDTH, TAB_HEIGHT, 0f);
            if (numbered) {
                tab.setShortcut(Keyboard.KEY_1 + i, false);
            }
            tab.getPosition().inTL(i * (TAB_WIDTH + TAB_GAP), 2f);
            tabButtons.put(t.modId, tab);
            i++;
        }
        if (onClose != null) {
            ButtonAPI close = row.addButton("Close", CLOSE_ID, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                    Alignment.MID, CutStyle.TOP, 100f, TAB_HEIGHT, 0f);
            close.getPosition().inTL(width - 100f, 2f);
        }
        // 1.4.0 (the author: "let me pick from the music we have available"): the Music button, right of the tabs.
        musicButton = row.addButton("Music: " + ManageMusic.chosenName(), MUSIC_ID, Misc.getBasePlayerColor(),
                Misc.getDarkPlayerColor(), Alignment.MID, CutStyle.TOP, MUSIC_W, TAB_HEIGHT, 0f);
        musicButton.getPosition().inTL(musicX(), 2f);
        row.addTooltipToPrevious(textTip("The music that plays while this screen is open. Click for the list, Shuffle,"
                + " Autoplay and Repeat one. The pick holds for every game."), TooltipMakerAPI.TooltipLocation.BELOW);
        // 1.5.0 (the author: "next/previous track ... Kinda like spotify"): the game's buttons, their icons drawn by
        // Plugin.render.
        prevButton = row.addButton("", PREV_ID, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Alignment.MID,
                CutStyle.TOP, NAV_W, TAB_HEIGHT, 0f);
        prevButton.getPosition().inTL(musicX() - NAV_GAP - NAV_W, 2f);
        row.addTooltipToPrevious(textTip("Previous track. After the first " + (int) ManageMusic.RESTART_AFTER
                + " seconds of a track, it starts that track again."), TooltipMakerAPI.TooltipLocation.BELOW);
        nextButton = row.addButton("", NEXT_ID, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Alignment.MID,
                CutStyle.TOP, NAV_W, TAB_HEIGHT, 0f);
        nextButton.getPosition().inTL(musicX() + MUSIC_W + NAV_GAP, 2f);
        row.addTooltipToPrevious(textTip("Next track."), TooltipMakerAPI.TooltipLocation.BELOW);
        root.addUIElement(row).inTL(0f, 0f);
    }

    /** The Music button's left edge: Next and the dialog's Close button sit right of it, Previous left of it. */
    private float musicX() {
        return width - MUSIC_W - NAV_GAP - NAV_W - (onClose != null ? 106f : 0f);
    }

    /** Closes the music list, if open. The page comes back from {@link Plugin#advance}. */
    private void closeMusicList() {
        if (musicList != null) {
            root.removeComponent(musicList);
            musicList = null;
        }
        if (musicBlocker != null) {
            root.removeComponent(musicBlocker);
            musicBlocker = null;
        }
        thawWanted = frozen != null;
    }

    /**
     * Puts the page back on the screen. Not while a mouse button is held: pages that read the mouse themselves (From Zero,
     * Landlordsector) would take the button still held from a pick in the list for a new click on whatever is under it.
     */
    private void thaw() {
        thawWanted = false;
        if (frozen == null) return;
        if (frozen == content) {
            root.addComponent(frozen).inTL(0f, CONTENT_TOP);
        }
        frozen = null;
    }

    /** Opens the list of music under the button, or closes it. */
    private void toggleMusicList() {
        if (musicList != null) {
            closeMusicList();
            return;
        }
        // 1.4.1 (the author: "putting your cursor on a tooltip makes the music picker behind"): pages kept working under
        // the list. Pages that read the mouse themselves (From Zero, Landlordsector) opened their tooltips under the cursor
        // and raised them, and the game raises every parent with a raised panel, so the whole page went over the list; a
        // click on a row reached the page's button under it too. Now the page leaves the screen while the list is open and
        // the screen draws it as it was (Plugin.renderBelow): it gets no updates and no mouse until the list closes.
        thawWanted = false;
        if (frozen == null && content != null) {
            root.removeComponent(content);
            frozen = content;
        }
        // The blocker covers the page area: the mouse there goes nowhere, and a click outside the list closes it. A panel
        // hands every event to every child wherever it is, so only the page area's are taken: the tabs and the Music
        // button above it keep working. The list, added later, gets the mouse first.
        CustomPanelAPI blocker = root.createCustomPanel(width, height - CONTENT_TOP, new BaseCustomUIPanelPlugin() {
            private PositionAPI area;

            @Override
            public void positionChanged(PositionAPI position) {
                area = position;
            }

            @Override
            public void processInput(List<InputEventAPI> events) {
                if (area == null) return;
                for (InputEventAPI e : events) {
                    if (e.isConsumed() || !e.isMouseEvent() || !area.containsEvent(e)) continue;
                    if (e.isMouseDownEvent() && musicList != null && !musicList.getPosition().containsEvent(e)) {
                        musicClose = true;
                    }
                    e.consume();
                }
            }
        });
        root.addComponent(blocker).inTL(0f, CONTENT_TOP);
        musicBlocker = blocker;
        List<ManageMusic.Track> tracks = ManageMusic.tracks();
        float contentH = (tracks.size() + 1) * (ROW_H + 2f) + 2f;
        float listH = Math.min(contentH, height - CONTENT_TOP - 20f - HEADER_H);
        // A scrolling list as the game builds them: the scroller and the content both made from one container.
        // A solid dark backing with a thin frame, so the page under the list does not show through its rows.
        // 1.5.0: the player's modes (Shuffle, Autoplay, Repeat one) sit in a row at the top of the list.
        CustomPanelAPI container = root.createCustomPanel(LIST_W, HEADER_H + listH, new BaseCustomUIPanelPlugin() {
            private com.fs.starfarer.api.ui.PositionAPI pos;

            @Override
            public void positionChanged(com.fs.starfarer.api.ui.PositionAPI position) {
                pos = position;
            }

            @Override
            public void buttonPressed(Object buttonId) {
                musicControl = buttonId;
            }

            @Override
            public void renderBelow(float alphaMult) {
                if (pos == null) return;
                float x = pos.getX();
                float y = pos.getY();
                float w = pos.getWidth();
                float h = pos.getHeight();
                org.lwjgl.opengl.GL11.glPushAttrib(org.lwjgl.opengl.GL11.GL_ENABLE_BIT | org.lwjgl.opengl.GL11.GL_CURRENT_BIT);
                org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
                org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_BLEND);
                org.lwjgl.opengl.GL11.glBlendFunc(org.lwjgl.opengl.GL11.GL_SRC_ALPHA,
                        org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA);
                org.lwjgl.opengl.GL11.glColor4f(0f, 0f, 0f, 0.96f * alphaMult);
                org.lwjgl.opengl.GL11.glBegin(org.lwjgl.opengl.GL11.GL_QUADS);
                org.lwjgl.opengl.GL11.glVertex2f(x - 4f, y - 4f);
                org.lwjgl.opengl.GL11.glVertex2f(x + w + 4f, y - 4f);
                org.lwjgl.opengl.GL11.glVertex2f(x + w + 4f, y + h + 4f);
                org.lwjgl.opengl.GL11.glVertex2f(x - 4f, y + h + 4f);
                org.lwjgl.opengl.GL11.glEnd();
                java.awt.Color c = Misc.getDarkPlayerColor();
                org.lwjgl.opengl.GL11.glColor4f(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, alphaMult);
                org.lwjgl.opengl.GL11.glBegin(org.lwjgl.opengl.GL11.GL_LINE_LOOP);
                org.lwjgl.opengl.GL11.glVertex2f(x - 4f, y - 4f);
                org.lwjgl.opengl.GL11.glVertex2f(x + w + 4f, y - 4f);
                org.lwjgl.opengl.GL11.glVertex2f(x + w + 4f, y + h + 4f);
                org.lwjgl.opengl.GL11.glVertex2f(x - 4f, y + h + 4f);
                org.lwjgl.opengl.GL11.glEnd();
                org.lwjgl.opengl.GL11.glPopAttrib();
            }
        });
        TooltipMakerAPI header = container.createUIElement(LIST_W, HEADER_H, false);
        float boxW = (LIST_W - 4f - 2f * 4f) / 3f;
        shuffleBox = modeBox(header, "Shuffle", SHUFFLE_ID, 2f, boxW,
                "Next and Autoplay pick the tracks in a random order, each once before any comes again.");
        autoplayBox = modeBox(header, "Autoplay", AUTOPLAY_ID, 2f + boxW + 4f, boxW,
                "When a track ends, the next one plays.");
        oneBox = modeBox(header, "Repeat one", ONE_ID, 2f + 2f * (boxW + 4f), boxW,
                "The track plays again each time it ends.");
        container.addUIElement(header).inTL(0f, 0f);
        TooltipMakerAPI scroller = container.createUIElement(LIST_W, listH, true);
        CustomPanelAPI list = container.createCustomPanel(LIST_W, contentH, new BaseCustomUIPanelPlugin() {
            @Override
            public void buttonPressed(Object buttonId) {
                musicPick = buttonId;
            }
        });
        TooltipMakerAPI el = list.createUIElement(LIST_W, contentH, false);
        rowButtons.clear();
        ButtonAPI own = el.addAreaCheckbox("Game's own", GAME_MUSIC, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                Misc.getBrightPlayerColor(), LIST_W - 4f, ROW_H, 2f);
        rowButtons.put(GAME_MUSIC, own);
        for (ManageMusic.Track tr : tracks) {
            ButtonAPI b = el.addAreaCheckbox(tr.name, tr.id, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                    Misc.getBrightPlayerColor(), LIST_W - 4f, ROW_H, 2f);
            rowButtons.put(tr.id, b);
        }
        list.addUIElement(el).inTL(0f, 0f);
        scroller.addCustom(list, 0f);
        scroller.setHeightSoFar(contentH);
        container.addUIElement(scroller).inTL(0f, HEADER_H);
        root.addComponent(container).inTL(musicX() + MUSIC_W - LIST_W, CONTENT_TOP);
        musicList = container;
        showMusic();
        // 1.5.0: the list opens at the track that plays (the scroller works once it is placed).
        String chosen = ManageMusic.chosen();
        ButtonAPI current = rowButtons.get(chosen == null ? GAME_MUSIC : chosen);
        if (current != null && scroller.getExternalScroller() != null) {
            scroller.getExternalScroller().ensureVisible(current);
        }
    }

    /** One of the three mode toggles at the top of the music list, with the game's hover tooltip. */
    private ButtonAPI modeBox(TooltipMakerAPI header, String text, String id, float x, float w, final String tip) {
        ButtonAPI b = header.addAreaCheckbox(text, id, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                Misc.getBrightPlayerColor(), w, ROW_H, 0f);
        b.getPosition().inTL(x, 3f);
        header.addTooltipToPrevious(textTip(tip), TooltipMakerAPI.TooltipLocation.BELOW);
        return b;
    }

    private static TooltipMakerAPI.TooltipCreator textTip(final String text) {
        return new TooltipMakerAPI.TooltipCreator() {
            @Override
            public boolean isTooltipExpandable(Object tooltipParam) {
                return false;
            }

            @Override
            public float getTooltipWidth(Object tooltipParam) {
                return 300f;
            }

            @Override
            public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
                tooltip.addPara(text, 0f);
            }
        };
    }

    /** 1.5.0: the Music button's name, the list's checked row and the mode toggles follow the player. */
    private void showMusic() {
        musicButton.setText("Music: " + ManageMusic.chosenName());
        String chosen = ManageMusic.chosen();
        for (Map.Entry<String, ButtonAPI> e : rowButtons.entrySet()) {
            e.getValue().setChecked(chosen == null ? GAME_MUSIC.equals(e.getKey()) : chosen.equals(e.getKey()));
        }
        if (musicList != null) {
            shuffleBox.setChecked(ManageMusic.shuffle());
            autoplayBox.setChecked(!ManageMusic.repeatOne());
            oneBox.setChecked(ManageMusic.repeatOne());
        }
    }

    /** Opens the requested tab, or the last one the player used, or the first. */
    void selectFirst(String requested) {
        String pick = requested;
        if (pick == null || !tabButtons.containsKey(pick)) {
            pick = lastTab;
        }
        if ((pick == null || !tabButtons.containsKey(pick)) && !tenants.isEmpty()) {
            pick = tenants.get(0).modId;
        }
        select(pick);
    }

    void select(String modId) {
        if (modId == null || !tabButtons.containsKey(modId)
                || (selected != null && selected.modId.equals(modId))) {
            return;
        }
        Tenant next = null;
        for (Tenant t : tenants) {
            if (t.modId.equals(modId)) {
                next = t;
            }
        }
        if (next == null) {
            return;
        }
        // 1.4.1: a new page under an open music list would sit above the list's blocker; the list closes instead.
        closeMusicList();
        dropContent();
        try {
            content = next.build(width, height - CONTENT_TOP);
            if (content != null) {
                root.addComponent(content).inTL(0f, CONTENT_TOP);
            }
        } catch (Throwable t) {
            Global.getLogger(ManageScreen.class).warn("OddiszCommons: the Manage page of " + modId
                    + " could not be built", t);
            content = null;
        }
        selected = next;
        lastTab = modId;
        next.seen();
        for (Map.Entry<String, ButtonAPI> e : tabButtons.entrySet()) {
            boolean on = e.getKey().equals(modId);
            e.getValue().setChecked(on);
            if (on) {
                e.getValue().highlight();
            } else {
                e.getValue().unhighlight();
            }
        }
    }

    /** The screen closed: let the open page let go of its panel. */
    void closed() {
        dropContent();
        selected = null;
        closeMusicList();
        // 1.4.0: the game's own music comes back.
        ManageMusic.closed();
    }

    private void dropContent() {
        if (content != null) {
            root.removeComponent(content);
            content = null;
        }
        frozen = null;
        thawWanted = false;
        if (selected != null) {
            selected.release();
        }
    }

    private final class Plugin extends BaseCustomUIPanelPlugin {

        /** 1.4.1: the page while the music list is open, drawn under the tabs and the list. */
        @Override
        public void renderBelow(float alphaMult) {
            if (frozen != null) {
                frozen.render(alphaMult);
            }
        }

        /** 1.5.0: the Previous and Next icons on their buttons, in the button text's colour: |< and >|. */
        @Override
        public void render(float alphaMult) {
            if (prevButton == null || nextButton == null) return;
            java.awt.Color c = Misc.getBasePlayerColor();
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, alphaMult);
            skipIcon(prevButton.getPosition(), false);
            skipIcon(nextButton.getPosition(), true);
            GL11.glPopAttrib();
        }

        /** A bar and a triangle, centred on the button: the triangle points the way it skips. */
        private void skipIcon(PositionAPI p, boolean forward) {
            float cx = p.getCenterX();
            float cy = p.getCenterY();
            float h = 8f;
            float w = 7f;
            float bar = 2f;
            float left = cx - (w + bar + 1f) / 2f;
            float barX = forward ? left + w + 1f : left;
            float triX = forward ? left : left + bar + 1f;
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(barX, cy - h / 2f);
            GL11.glVertex2f(barX + bar, cy - h / 2f);
            GL11.glVertex2f(barX + bar, cy + h / 2f);
            GL11.glVertex2f(barX, cy + h / 2f);
            GL11.glEnd();
            GL11.glBegin(GL11.GL_TRIANGLES);
            if (forward) {
                GL11.glVertex2f(triX, cy - h / 2f);
                GL11.glVertex2f(triX, cy + h / 2f);
                GL11.glVertex2f(triX + w, cy);
            } else {
                GL11.glVertex2f(triX + w, cy - h / 2f);
                GL11.glVertex2f(triX + w, cy + h / 2f);
                GL11.glVertex2f(triX, cy);
            }
            GL11.glEnd();
        }

        @Override
        public void buttonPressed(Object buttonId) {
            if (CLOSE_ID.equals(buttonId) && onClose != null) {
                onClose.run();
                return;
            }
            if (MUSIC_ID.equals(buttonId)) {
                musicToggle = true;
                return;
            }
            if (PREV_ID.equals(buttonId) || NEXT_ID.equals(buttonId)) {
                musicNav = buttonId;
                return;
            }
            if (buttonId instanceof String && ((String) buttonId).startsWith(TAB_PREFIX)) {
                select(((String) buttonId).substring(TAB_PREFIX.length()));
            }
        }

        @Override
        public void advance(float amount) {
            // 1.4.0: the Music button and a pick from its list, one frame after the click.
            if (musicClose) {
                musicClose = false;
                closeMusicList();
            }
            if (thawWanted && !Mouse.isButtonDown(0) && !Mouse.isButtonDown(1)) {
                thaw();
            }
            if (musicToggle) {
                musicToggle = false;
                musicButton.setChecked(false);
                toggleMusicList();
            }
            if (musicPick != null) {
                Object pick = musicPick;
                musicPick = null;
                ManageMusic.choose(GAME_MUSIC.equals(pick) ? null : String.valueOf(pick), true);
                showMusic();
                closeMusicList();
            }
            // 1.5.0: the player. Previous and Next keep the list as it is (open or closed), a mode toggle too.
            if (musicNav != null) {
                Object nav = musicNav;
                musicNav = null;
                prevButton.setChecked(false);
                nextButton.setChecked(false);
                if (PREV_ID.equals(nav)) {
                    ManageMusic.previous(true);
                } else {
                    ManageMusic.next(true);
                }
                showMusic();
            }
            if (musicControl != null) {
                Object control = musicControl;
                musicControl = null;
                if (SHUFFLE_ID.equals(control)) {
                    ManageMusic.setShuffle(!ManageMusic.shuffle());
                } else if (AUTOPLAY_ID.equals(control)) {
                    ManageMusic.setRepeatOne(false);
                } else if (ONE_ID.equals(control)) {
                    ManageMusic.setRepeatOne(true);
                }
                showMusic();
            }
            if (ManageMusic.advance(amount)) {
                showMusic();
            }
            String queued = ManageQueue.take();
            if (queued != null) {
                select(queued);
            }
            flashTimer += amount;
            if (flashTimer < FLASH_EVERY) {
                return;
            }
            flashTimer = 0f;
            for (Tenant t : tenants) {
                ButtonAPI tab = tabButtons.get(t.modId);
                if (tab != null && t != selected && t.wantsAttention()) {
                    tab.flash(false, 0.25f, 0.25f);
                }
            }
        }
    }
}
