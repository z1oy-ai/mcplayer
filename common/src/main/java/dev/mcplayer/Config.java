package dev.mcplayer;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/mcplayer.properties */
public final class Config {
    /** Position as a share of the free screen space: 0 is left/top, 1 is right/bottom. */
    public float posX = 1f;
    public float posY = 0f;
    public float scale = 1f;
    public float opacity = 1f;
    public float background = 0.85f;
    public boolean light = false;
    public boolean locked = false;
    public boolean visible = true;
    public boolean lyrics = true;
    /** Shift lyrics if they run ahead (negative) or lag (positive). */
    public int lyricsOffsetMs = 0;

    private Path file;

    public static Config load(Path dir) {
        Config c = new Config();
        c.file = dir.resolve("mcplayer.properties");
        Properties p = new Properties();
        if (Files.exists(c.file)) {
            try (Reader r = Files.newBufferedReader(c.file)) {
                p.load(r);
                c.posX = number(p, "posX", c.posX, 0f, 1f);
                c.posY = number(p, "posY", c.posY, 0f, 1f);
                c.scale = number(p, "scale", c.scale, 0.5f, 2f);
                c.opacity = number(p, "opacity", c.opacity, 0.2f, 1f);
                c.background = number(p, "background", c.background, 0f, 1f);
                c.light = Boolean.parseBoolean(p.getProperty("light", "false"));
                c.locked = Boolean.parseBoolean(p.getProperty("locked", "false"));
                c.visible = Boolean.parseBoolean(p.getProperty("visible", "true"));
                c.lyrics = Boolean.parseBoolean(p.getProperty("lyrics", "true"));
                c.lyricsOffsetMs = Integer.parseInt(p.getProperty("lyricsOffsetMs", "0"));
            } catch (IOException | IllegalArgumentException e) {
                Log.LOGGER.warn("Bad config, using defaults", e);
            }
        }
        return c;
    }

    private static float number(Properties p, String key, float fallback, float min, float max) {
        float value = Float.parseFloat(p.getProperty(key, Float.toString(fallback)));
        return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    public void resetLook() {
        posX = 1f;
        posY = 0f;
        scale = 1f;
        opacity = 1f;
        background = 0.85f;
        light = false;
        locked = false;
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("posX", Float.toString(posX));
        p.setProperty("posY", Float.toString(posY));
        p.setProperty("scale", Float.toString(scale));
        p.setProperty("opacity", Float.toString(opacity));
        p.setProperty("background", Float.toString(background));
        p.setProperty("light", Boolean.toString(light));
        p.setProperty("locked", Boolean.toString(locked));
        p.setProperty("visible", Boolean.toString(visible));
        p.setProperty("lyrics", Boolean.toString(lyrics));
        p.setProperty("lyricsOffsetMs", Integer.toString(lyricsOffsetMs));
        try (Writer w = Files.newBufferedWriter(file)) {
            p.store(w, "MC Player");
        } catch (IOException e) {
            Log.LOGGER.warn("Cannot save config", e);
        }
    }
}
