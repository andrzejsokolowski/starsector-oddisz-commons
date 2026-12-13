package oddiszcommons.furniture;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoTransferHandlerAPI;
import com.fs.starfarer.api.campaign.impl.items.BaseSpecialItemPlugin;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

/**
 * The item of every piece of furniture (1.3.0). Right-clicking it in the cargo moves it into the shared furniture
 * storage; its tooltip lists what it does in each place a mod has registered.
 */
public class FurnitureItemPlugin extends BaseSpecialItemPlugin {

    @Override
    public boolean hasRightClickAction() {
        return Furniture.isPiece(getId());
    }

    @Override
    public boolean shouldRemoveOnRightClickAction() {
        return Furniture.isPiece(getId()) && Global.getSector() != null;
    }

    @Override
    public void performRightClickAction() {
        if (!Furniture.isPiece(getId()) || Global.getSector() == null) return;
        Furniture.store(getId(), 1);
        try {
            Global.getSector().getCampaignUI().getMessageDisplay()
                    .addMessage(getName() + " is in your furniture storage.");
        } catch (Throwable ignored) {
            // No message display (the title screen): the piece is stored all the same.
        }
        Global.getSoundPlayer().playUISound("ui_cargo_special_industrial_drop", 1f, 1f);
    }

    @Override
    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, CargoTransferHandlerAPI transferHandler,
            Object stackSource, boolean useGray) {
        super.createTooltip(tooltip, expanded, transferHandler, stackSource, useGray);
        for (Furniture.Place place : Furniture.places()) {
            try {
                place.describe(getId(), tooltip, 10f);
            } catch (RuntimeException e) {
                Global.getLogger(FurnitureItemPlugin.class).warn("OddiszCommons: a furniture tooltip failed", e);
            }
        }
        addCostLabel(tooltip, 10f, transferHandler, stackSource);
        if (Furniture.isPiece(getId()) && Global.getSector() != null && !Global.CODEX_TOOLTIP_MODE) {
            tooltip.addPara("Right-click to put it in your furniture storage.", Misc.getPositiveHighlightColor(), 10f);
        }
    }
}
