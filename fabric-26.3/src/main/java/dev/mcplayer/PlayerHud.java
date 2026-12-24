package dev.mcplayer;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class PlayerHud {
    private final PlayerView view;

    public PlayerHud(PlayerView view) {
        this.view = view;
    }

    public void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (view.config.visible && !EditorScreen.open) GuiCanvas.drawPlayer(graphics, view);
    }
}
