package dev.mcplayer;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.IOException;

final class GuiCanvas implements Canvas {
    private static final Identifier COVER = Identifier.fromNamespaceAndPath("mcplayer", "cover");
    private static int loaded = -1;
    private static boolean hasCover;

    private final GuiGraphicsExtractor graphics;
    private final MediaBridge bridge;
    private final Font font = Minecraft.getInstance().font;

    private GuiCanvas(GuiGraphicsExtractor graphics, MediaBridge bridge) {
        this.graphics = graphics;
        this.bridge = bridge;
    }

    static void drawPlayer(GuiGraphicsExtractor graphics, PlayerView view) {
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        float scale = view.scale(w, h);
        graphics.pose().pushMatrix();
        graphics.pose().translate(view.left(w, h), view.top(w, h));
        graphics.pose().scale(scale, scale);
        view.draw(new GuiCanvas(graphics, view.bridge));
        graphics.pose().popMatrix();
    }

    @Override public void fill(int x1, int y1, int x2, int y2, int argb) { graphics.fill(x1, y1, x2, y2, argb); }
    @Override public void text(String text, int x, int y, int argb, boolean shadow) { graphics.text(font, text, x, y, argb, shadow); }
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
                    DynamicTexture texture = new DynamicTexture(() -> "mcplayer cover", NativeImage.read(png));
                    Minecraft.getInstance().getTextureManager().register(COVER, texture);
                    hasCover = true;
                } catch (IOException e) {
                    Log.LOGGER.warn("Bad cover image", e);
                }
            }
        }
        if (!hasCover) return false;
        int tint = (Math.round(alpha * 255) << 24) | 0xFFFFFF;
        graphics.blit(RenderPipelines.GUI_TEXTURED, COVER, x, y, 0f, 0f, size, size, 128, 128, 128, 128, tint);
        return true;
    }
}
