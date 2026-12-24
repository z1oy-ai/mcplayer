package dev.mcplayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class Screens {
    static void open(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }
}
