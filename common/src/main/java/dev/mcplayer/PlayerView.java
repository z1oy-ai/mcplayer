package dev.mcplayer;

import java.util.ArrayList;
import java.util.List;

/** Layout and drawing of the player card, in its own unscaled coordinates. */
public final class PlayerView {
    public static final int WIDTH = 250;
    private static final int PAD = 8;
    private static final int ROW = 11;
    private static final int BUTTONS_Y = PAD + 39;

    public final Config config;
    public final MediaBridge bridge;
    private final LyricsService lyrics;

    public PlayerView(Config config, MediaBridge bridge, LyricsService lyrics) {
        this.config = config;
        this.bridge = bridge;
        this.lyrics = lyrics;
    }

    public int height() {
        return config.lyrics ? 112 : 72;
    }

    /** Scale that still fits the screen. */
    public float scale(int screenW, int screenH) {
        return Math.min(config.scale, Math.min((float) screenW / WIDTH, (float) screenH / height()));
    }

    public int left(int screenW, int screenH) {
        return Math.round(config.posX * Math.max(0, screenW - WIDTH * scale(screenW, screenH)));
    }

    public int top(int screenW, int screenH) {
        return Math.round(config.posY * Math.max(0, screenH - height() * scale(screenW, screenH)));
    }

    /** Stores a new top-left corner given in screen coordinates. */
    public void moveTo(double x, double y, int screenW, int screenH) {
        float scale = scale(screenW, screenH);
        double freeW = screenW - WIDTH * scale;
        double freeH = screenH - height() * scale;
        config.posX = freeW <= 0 ? 0 : (float) Math.clamp(x / freeW, 0, 1);
        config.posY = freeH <= 0 ? 0 : (float) Math.clamp(y / freeH, 0, 1);
    }

    private int column() {
        return PAD + (height() - PAD * 2) + 10;
    }

    /** "prev", "play", "next" or null for a point in card coordinates. */
    public String buttonAt(double x, double y) {
        if (y < BUTTONS_Y - 2 || y > BUTTONS_Y + 15) return null;
        int middle = (column() + WIDTH - PAD) / 2;
        if (Math.abs(x - middle) <= 9) return "play";
        if (Math.abs(x - (middle - 32)) <= 9) return "prev";
        if (Math.abs(x - (middle + 32)) <= 9) return "next";
        return null;
    }

    public void draw(Canvas c) {
        int height = height();
        boolean light = config.light;
        int main = color(light ? 0x222222 : 0xFFFFFF, 1f);
        int dim = color(light ? 0x777777 : 0xA8A8A8, 1f);
        int accent = color(light ? 0x1D4ED8 : 0xFFD84A, 1f);
        int rail = color(light ? 0xCCCCCC : 0x4A4A4A, 1f);
        boolean shadow = !light;

        rounded(c, 0, 0, WIDTH, height, 8, color(light ? 0xFAFAFA : 0x14141A, config.background));

        Track track = bridge.track();
        int size = height - PAD * 2;
        if (track == null || !c.cover(PAD, PAD, size, config.opacity)) {
            rounded(c, PAD, PAD, size, size, 8, color(light ? 0xDDDDDD : 0x2C2C36, 1f));
            c.text("♪", PAD + size / 2 - c.width("♪") / 2, PAD + size / 2 - 4, dim, false);
        }

        int x = column();
        int w = WIDTH - PAD - x;
        String title = track == null ? "Плеер" : track.title();
        String artist = track != null ? track.artist()
                : bridge.error() != null ? bridge.error() : "Включи музыку";
        c.text(fit(c, title, w), x, PAD, main, shadow);
        c.text(fit(c, artist, w), x, PAD + ROW, dim, shadow);

        long position = track == null ? 0 : track.currentPositionMs(System.nanoTime());
        long duration = track == null ? 0 : track.durationMs();
        int done = duration > 0 ? (int) Math.clamp(w * position / duration, 0, w) : 0;
        int barY = PAD + 24;
        c.fill(x, barY, x + w, barY + 2, rail);
        c.fill(x, barY, x + done, barY + 2, accent);
        int knob = x + Math.clamp(done - 2, 0, w - 5);
        rounded(c, knob, barY - 2, 5, 6, 2, accent);

        c.text(time(position), x, PAD + 31, dim, shadow);
        String total = time(duration);
        c.text(total, x + w - c.width(total), PAD + 31, dim, shadow);

        int middle = (x + WIDTH - PAD) / 2;
        int by = BUTTONS_Y;
        skip(c, middle - 32, by + 3, -1, main);
        rounded(c, middle - 7, by, 14, 14, 6, main);
        int inside = color(light ? 0xFFFFFF : 0x14141A, 1f);
        if (track != null && track.playing()) {
            c.fill(middle - 3, by + 4, middle - 1, by + 10, inside);
            c.fill(middle + 1, by + 4, middle + 3, by + 10, inside);
        } else {
            triangle(c, middle - 2, by + 3, 4, 1, inside);
        }
        skip(c, middle + 32, by + 3, 1, main);

        if (!config.lyrics || track == null) return;
        int y = PAD + 63;
        List<Lrc.Line> lines = lyrics.lines();
        if (lines.isEmpty()) {
            c.text(fit(c, lyrics.status(), w), x, y + ROW, dim, shadow);
            return;
        }
        int current = Lrc.indexAt(lines, position + config.lyricsOffsetMs);
        List<String> now = wrap(c, lineText(lines, current), w);
        if (now.size() == 1) c.text(fit(c, lineText(lines, current - 1), w), x, y, dim, shadow);
        int row = now.size() == 1 ? 1 : 0;
        for (String part : now) c.text(part, x, y + ROW * row++, accent, shadow);
        c.text(fit(c, lineText(lines, current + 1), w), x, y + ROW * 2, dim, shadow);
    }

    private static String lineText(List<Lrc.Line> lines, int i) {
        if (i < 0 || i >= lines.size()) return "";
        return lines.get(i).text().isEmpty() ? "♪" : lines.get(i).text();
    }

    private int color(int rgb, float alpha) {
        int a = Math.clamp(Math.round(alpha * config.opacity * 255), 0, 255);
        // The game treats a near-zero text alpha as fully opaque.
        return (Math.max(a, 4) << 24) | rgb;
    }

    private static void rounded(Canvas c, int x, int y, int w, int h, int r, int color) {
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        c.fill(x, y + r, x + w, y + h - r, color);
    }

    /** Triangle pointing right (dir 1) or left (dir -1), 8 pixels tall. */
    private static void triangle(Canvas c, int x, int y, int half, int dir, int color) {
        for (int i = 0; i < half; i++) {
            int col = dir > 0 ? x + i : x + half - 1 - i;
            c.fill(col, y + i, col + 1, y + half * 2 - i, color);
        }
    }

    private static void skip(Canvas c, int middle, int y, int dir, int color) {
        triangle(c, middle - 5, y, 4, dir, color);
        triangle(c, middle + 1, y, 4, dir, color);
    }

    private static String fit(Canvas c, String text, int width) {
        if (c.width(text) <= width) return text;
        return c.cut(text, width - c.width("…")) + "…";
    }

    /** At most two rows, broken between words where possible. */
    private static List<String> wrap(Canvas c, String text, int width) {
        List<String> out = new ArrayList<>();
        if (c.width(text) <= width) {
            out.add(text);
            return out;
        }
        String head = c.cut(text, width);
        int space = head.lastIndexOf(' ');
        if (space > 0) head = head.substring(0, space);
        out.add(head);
        out.add(fit(c, text.substring(head.length()).trim(), width));
        return out;
    }

    private static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return "%d:%02d".formatted(s / 60, s % 60);
    }
}
