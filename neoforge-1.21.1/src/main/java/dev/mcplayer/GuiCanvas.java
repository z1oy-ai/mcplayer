package dev.mcplayer;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.IOException;

final class GuiCanvas implements Canvas {
    private static final ResourceLocation COVER = ResourceLocation.fromNamespaceAndPath("mcplayer", "cover");
    private static int loaded = -1;
    private static boolean hasCover;

    private final GuiGraphics graphics;
    private final MediaBridge bridge;
    private final Font font = Minecraft.getInstance().font;

    private GuiCanvas(GuiGraphics graphics, MediaBridge bridge) {
        this.graphics = graphics;
        this.bridge = bridge;
    }

    static void drawPlayer(GuiGraphics graphics, PlayerView view) {
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        float scale = view.scale(w, h);
        graphics.pose().pushPose();
        graphics.pose().translate(view.left(w, h), view.top(w, h), 0);
        graphics.pose().scale(scale, scale, 1);
        view.draw(new GuiCanvas(graphics, view.bridge));
        graphics.pose().popPose();
    }

    @Override public void fill(int x1, int y1, int x2, int y2, int argb) { graphics.fill(x1, y1, x2, y2, argb); }
    @Override public void text(String text, int x, int y, int argb, boolean shadow) { graphics.drawString(font, text, x, y, argb, shadow); }
    @Override public int width(String text) { return font.width(text); }
    @Override public String cut(String text, int width) { return font.plainSubstrByWidth(text, width); }

    @Override
    public boolean cover(int x, int y, int size, float alpha) {
        if (loaded != bridge.artVersion()) {
            loaded = bridge.artVersion();
            hasCover = false;
            byte[] png = bridge.art();
            if (png != null) {
                try {
                    DynamicTexture texture = new DynamicTexture(NativeImage.read(new ByteArrayInputStream(png)));
                    Minecraft.getInstance().getTextureManager().register(COVER, texture);
                    hasCover = true;
                } catch (IOException e) {
                    Log.LOGGER.warn("Bad cover image", e);
                }
            }
        }
        if (!hasCover) return false;
        RenderSystem.enableBlend();
        graphics.setColor(1f, 1f, 1f, alpha);
        graphics.blit(COVER, x, y, size, size, 0f, 0f, 128, 128, 128, 128);
        graphics.setColor(1f, 1f, 1f, 1f);
        return true;
    }
}
