package dev.mcplayer;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

public final class PlayerHud {
    private static final int BACKGROUND = 0x99000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int ACCENT = 0xFFFFD84A;
    private static final int PAD = 5;
    private static final int ROW = 10;

    private final Config config;
    private final MediaBridge bridge;
    private final LyricsService lyrics;

    public PlayerHud(Config config, MediaBridge bridge, LyricsService lyrics) {
        this.config = config;
        this.bridge = bridge;
        this.lyrics = lyrics;
    }

    public void render(GuiGraphics graphics, DeltaTracker delta) {
        if (!config.visible || Minecraft.getInstance().options.hideGui) return;
        Font font = Minecraft.getInstance().font;
        Track track = bridge.track();
        int width = config.width;
        int inner = width - PAD * 2;
        boolean showLyrics = config.lyrics && track != null;
        int height = PAD * 2 + ROW * 2 + (track == null ? 0 : ROW + 4) + (showLyrics ? ROW * 3 + 3 : 0);

        boolean right = config.corner == 1 || config.corner == 2;
        boolean bottom = config.corner >= 2;
        int x = right ? graphics.guiWidth() - width - config.margin : config.margin;
        int y = bottom ? graphics.guiHeight() - height - config.margin : config.margin;

        graphics.fill(x, y, x + width, y + height, BACKGROUND);
        int tx = x + PAD;
        int ty = y + PAD;

        if (track == null) {
            String message = bridge.error() != null ? bridge.error() : "Включи музыку в Spotify / Яндексе";
            graphics.drawString(font, "♪ Плеер", tx, ty, ACCENT, true);
            graphics.drawString(font, fit(font, message, inner), tx, ty + ROW, GRAY, true);
            return;
        }

        graphics.drawString(font, fit(font, (track.playing() ? "▶ " : "⏸ ") + track.title(), inner), tx, ty, WHITE, true);
        ty += ROW;
        graphics.drawString(font, fit(font, track.artist(), inner), tx, ty, GRAY, true);
        ty += ROW + 1;

        long position = track.currentPositionMs(System.nanoTime());
        int done = track.durationMs() > 0 ? (int) (inner * position / track.durationMs()) : 0;
        graphics.fill(tx, ty, tx + inner, ty + 2, 0xFF404040);
        graphics.fill(tx, ty, tx + Math.clamp(done, 0, inner), ty + 2, ACCENT);
        ty += 4;
        String time = time(position) + " / " + time(track.durationMs());
        graphics.drawString(font, time, x + width - PAD - font.width(time), ty, GRAY, true);
        ty += ROW;

        if (!showLyrics) return;
        ty += 3;
        List<Lrc.Line> lines = lyrics.lines();
        if (lines.isEmpty()) {
            graphics.drawString(font, fit(font, lyrics.status(), inner), tx, ty, GRAY, true);
            return;
        }
        int current = Lrc.indexAt(lines, position + config.lyricsOffsetMs);
        for (int i = current - 1; i <= current + 1; i++) {
            if (i >= 0 && i < lines.size()) {
                String text = lines.get(i).text().isEmpty() ? "♪" : lines.get(i).text();
                graphics.drawString(font, fit(font, text, inner), tx, ty, i == current ? ACCENT : GRAY, true);
            }
            ty += ROW;
        }
    }

    /** Cuts long strings with an ellipsis. */
    private static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, width - font.width("…")) + "…";
    }

    private static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return "%d:%02d".formatted(s / 60, s % 60);
    }
}
