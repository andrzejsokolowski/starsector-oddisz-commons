package oddiszcommons.savedelete;

import java.util.List;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.input.InputEventAPI;

/**
 * Runs {@link SaveDelete} on the title screen. Listed under "plugins" in data/config/settings.json, so the game adds
 * it to every combat engine, including the battle that plays behind the main menu. In real battles it does nothing.
 * The title screen updates its menus before that battle, so a popup opened this frame is confirmed before it is
 * drawn.
 */
public final class TitleHook extends BaseEveryFrameCombatPlugin {

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if (Global.getCurrentState() == GameState.TITLE) SaveDelete.tick();
    }
}
