package oddiszcommons.manage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.input.Keyboard;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.CutStyle;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import oddiszcommons.music.Jukebox;
import oddiszcommons.music.MusicIcons;
import oddiszcommons.music.MusicPage;

/** The Manage screen: a row of tabs, one per page, and the chosen page below them. */
final class ManageScreen {

    static final float TAB_WIDTH = 130f;
    static final float TAB_HEIGHT = 18f;
    static final float TAB_GAP = 6f;
    static final float CONTENT_TOP = TAB_HEIGHT + 8f;
    private static final float FLASH_EVERY = 0.6f;
    private static final String TAB_PREFIX = "oddisz_commons_tab:";
    private static final String CLOSE_ID = "oddisz_commons_close";
    /**
     * 1.4.0 the Music button, 1.5.0 Previous and Next beside it. Since 1.6.0 the button shows what plays and opens the
     * Music page under Others (the playlists, the screens, the player); the drop-down list of 1.4.0 is gone.
     */
    private static final String MUSIC_ID = "oddisz_commons_music";
    private static final String PREV_ID = "oddisz_commons_music_prev";
    private static final String NEXT_ID = "oddisz_commons_music_next";
    private static final float MUSIC_W = 260f;
    private static final float NAV_W = 28f;
    private static final float NAV_GAP = 4f;

    /** 1.6.0: how many Manage screens are open (one at most), for {@link Manage#isScreenOpen}. */
    private static int open;

    private ButtonAPI musicButton;
    private ButtonAPI prevButton;
    private ButtonAPI nextButton;
    /** A click on Previous or Next, handled on the next frame. */
    private Object musicNav;
    private int seenMusic = -1;
    private boolean counted;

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
        open++;
        counted = true;
    }

    static boolean isOpen() {
        return open > 0;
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
        musicButton = row.addButton(musicText(), MUSIC_ID, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                Alignment.MID, CutStyle.TOP, MUSIC_W, TAB_HEIGHT, 0f);
        musicButton.getPosition().inTL(musicX(), 2f);
        row.addTooltipToPrevious(textTip("What plays here. Click for the Music page: your playlists, the music of each"
                + " screen, Shuffle, Autoplay and Repeat one."), TooltipMakerAPI.TooltipLocation.BELOW);
        prevButton = row.addButton("", PREV_ID, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Alignment.MID,
                CutStyle.TOP, NAV_W, TAB_HEIGHT, 0f);
        prevButton.getPosition().inTL(musicX() - NAV_GAP - NAV_W, 2f);
        row.addTooltipToPrevious(textTip("Previous track. After the first " + (int) Jukebox.RESTART_AFTER
                + " seconds of a track, it starts that track again."), TooltipMakerAPI.TooltipLocation.BELOW);
        nextButton = row.addButton("", NEXT_ID, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Alignment.MID,
                CutStyle.TOP, NAV_W, TAB_HEIGHT, 0f);
        nextButton.getPosition().inTL(musicX() + MUSIC_W + NAV_GAP, 2f);
        row.addTooltipToPrevious(textTip("Next track."), TooltipMakerAPI.TooltipLocation.BELOW);
        root.addUIElement(row).inTL(0f, 0f);
    }

    private static String musicText() {
        String name = Jukebox.nowPlaying();
        return "Music: " + (name != null ? name : "Game's own");
    }

    /** The Music button's left edge: Next and the dialog's Close button sit right of it, Previous left of it. */
    private float musicX() {
        return width - MUSIC_W - NAV_GAP - NAV_W - (onClose != null ? 106f : 0f);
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
        if (counted) {
            counted = false;
            open = Math.max(0, open - 1);
        }
    }

    private void dropContent() {
        if (content != null) {
            root.removeComponent(content);
            content = null;
        }
        if (selected != null) {
            selected.release();
        }
    }

    private final class Plugin extends BaseCustomUIPanelPlugin {

        /** The Previous and Next icons on their buttons. */
        @Override
        public void render(float alphaMult) {
            MusicIcons.draw(prevButton, nextButton, alphaMult);
        }

        @Override
        public void buttonPressed(Object buttonId) {
            if (CLOSE_ID.equals(buttonId) && onClose != null) {
                onClose.run();
                return;
            }
            if (MUSIC_ID.equals(buttonId)) {
                musicButton.setChecked(false);
                // 1.7.0: Music is a page of the Others tab. Already on it: only the pick in its list changes.
                if (selected != null && Manage.OTHERS_ID.equals(selected.modId)) {
                    OthersPage.INSTANCE.show(MusicPage.PAGE_ID);
                } else {
                    OthersPage.INSTANCE.select(MusicPage.PAGE_ID);
                    select(Manage.OTHERS_ID);
                }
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
            if (musicNav != null) {
                Object nav = musicNav;
                musicNav = null;
                if (PREV_ID.equals(nav)) {
                    Jukebox.previous();
                } else {
                    Jukebox.next();
                }
            }
            // The Music button follows what plays; Previous and Next work where a playlist plays.
            int changes = Jukebox.changes();
            if (changes != seenMusic) {
                seenMusic = changes;
                musicButton.setText(musicText());
                boolean step = Jukebox.canStep();
                prevButton.setEnabled(step);
                nextButton.setEnabled(step);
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
