package dev.mcplayer;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class PlayerHud {
    private final PlayerView view;

    public PlayerHud(PlayerView view) {
        this.view = view;
    }

    public void render(GuiGraphics graphics, DeltaTracker delta) {
        if (view.config.visible && !EditorScreen.open && !Minecraft.getInstance().options.hideGui) {
            GuiCanvas.drawPlayer(graphics, view);
        }
    }
}
