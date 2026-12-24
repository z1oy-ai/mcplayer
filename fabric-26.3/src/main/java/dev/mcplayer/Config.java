package dev.mcplayer;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/mcplayer.properties */
public final class Config {
    /** 0 top-left, 1 top-right, 2 bottom-right, 3 bottom-left */
    public int corner = 1;
    public boolean visible = true;
    public boolean lyrics = true;
    public int width = 170;
    public int margin = 6;
    /** Shift lyrics if they run ahead (negative) or lag (positive). */
    public int lyricsOffsetMs = 0;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("mcplayer.properties");
    }

    public static Config load() {
        Config c = new Config();
        Properties p = new Properties();
        if (Files.exists(file())) {
            try (Reader r = Files.newBufferedReader(file())) {
                p.load(r);
                c.corner = Math.floorMod(Integer.parseInt(p.getProperty("corner", "1")), 4);
                c.visible = Boolean.parseBoolean(p.getProperty("visible", "true"));
                c.lyrics = Boolean.parseBoolean(p.getProperty("lyrics", "true"));
                c.width = Math.clamp(Integer.parseInt(p.getProperty("width", "170")), 100, 400);
                c.margin = Integer.parseInt(p.getProperty("margin", "6"));
                c.lyricsOffsetMs = Integer.parseInt(p.getProperty("lyricsOffsetMs", "0"));
            } catch (IOException | IllegalArgumentException e) {
                MusicPlayerMod.LOGGER.warn("Bad config, using defaults", e);
            }
        }
        return c;
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("corner", Integer.toString(corner));
        p.setProperty("visible", Boolean.toString(visible));
        p.setProperty("lyrics", Boolean.toString(lyrics));
        p.setProperty("width", Integer.toString(width));
        p.setProperty("margin", Integer.toString(margin));
        p.setProperty("lyricsOffsetMs", Integer.toString(lyricsOffsetMs));
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "MC Player");
        } catch (IOException e) {
            MusicPlayerMod.LOGGER.warn("Cannot save config", e);
        }
    }
}
