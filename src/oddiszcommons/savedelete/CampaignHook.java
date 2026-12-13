package oddiszcommons.savedelete;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;

/** Runs {@link SaveDelete} in the campaign, where the save list opens from the menu with the game paused. */
public final class CampaignHook implements EveryFrameScript {

    /** Adds the hook to a freshly loaded campaign. Transient: never written to the save. */
    public static void onGameLoad() {
        Global.getSector().addTransientScript(new CampaignHook());
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    @Override
    public void advance(float amount) {
        SaveDelete.tick();
    }
}
