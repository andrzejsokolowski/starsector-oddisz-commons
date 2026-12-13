package oddiszcommons.savedelete;

import java.util.List;

import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.campaign.CampaignState;
import com.fs.starfarer.campaign.save.K;
import com.fs.starfarer.campaign.save.LoadGameDialog;
import com.fs.starfarer.title.TitleScreenState;
import com.fs.state.AppDriver;

/**
 * Finds the game's "Delete saved game" popup and presses its Delete button.
 *
 * <p>The title screen and the campaign (Load, Save as) both add the save list, {@code LoadGameDialog}, straight to
 * their screen panel. Its Delete button opens the popup {@code campaign.save.K} as the list's child. The same class
 * also asks before overwriting a save and saves a new game, so the popup is recognised by its title label. Its
 * Delete button stays off until DELETE is typed (game setting {@code requireTypingDeleteToDeleteSave}): it is
 * switched on and pressed, the option made instant so the popup is never drawn. The popup then tells the save list,
 * which deletes the save exactly as after a typed DELETE.
 *
 * <p>Hidden game classes named here: {@code campaign.save.K} (the popup, a hotfix may rename it: then
 * {@code checkSaveDelete} fails and the source must change). {@code TitleScreenState}, {@code CampaignState} and
 * {@code LoadGameDialog} keep their real names. The panel class comes through the screen panel's return type, so its
 * rename needs only a rebuild.
 */
final class DeletePopup {

    /** The popup's title in delete mode. */
    static final String TITLE = "Delete saved game";
    /** Its confirm button in delete mode. */
    static final String DELETE = "Delete";

    private DeletePopup() {
    }

    /** Confirms an open delete popup other than {@code skip}; returns the popup confirmed, or null. */
    static Object confirmOpen(Object skip) {
        Object state = AppDriver.getInstance().getCurrentState();
        List<?> screen;
        if (state instanceof TitleScreenState title) {
            screen = title.getScreenPanel().getChildrenCopy();
        } else if (state instanceof CampaignState campaign) {
            screen = campaign.getScreenPanel().getChildrenCopy();
        } else {
            return null;
        }
        for (Object child : screen) {
            if (!(child instanceof LoadGameDialog saves)) continue;
            for (Object inner : saves.getChildrenCopy()) {
                if (inner != skip && inner instanceof K popup && confirm(popup)) return popup;
            }
        }
        return null;
    }

    private static boolean confirm(K popup) {
        boolean deleting = false;
        ButtonAPI delete = null;
        for (Object part : popup.getInnerPanel().getChildrenCopy()) {
            if (part instanceof LabelAPI label && TITLE.equals(label.getText())) {
                deleting = true;
            } else if (part instanceof ButtonAPI button && DELETE.equals(button.getText())) {
                delete = button;
            }
        }
        if (!deleting || delete == null) return false;
        delete.setEnabled(true);
        popup.makeOptionInstant(0);
        popup.actionPerformed(null, delete);
        return true;
    }
}
