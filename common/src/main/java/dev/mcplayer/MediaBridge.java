package dev.mcplayer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;

/** Runs the PowerShell helper that talks to Windows media controls. */
public final class MediaBridge {
    private volatile Track track;
    private volatile String error;
    private volatile byte[] art;
    private volatile int artVersion;
    private Process process;

    public Track track() { return track; }
    /** PNG of the current cover, or null. artVersion changes with every update. */
    public byte[] art() { return art; }
    public int artVersion() { return artVersion; }
    public String error() { return error; }

    public void start() {
        if (!System.getProperty("os.name").toLowerCase().contains("win")) {
            error = "Плеер работает только на Windows";
            return;
        }
        try {
            Path script = Files.createTempFile("mcplayer", ".ps1");
            script.toFile().deleteOnExit();
            try (InputStream in = MediaBridge.class.getResourceAsStream("/media_bridge.ps1")) {
                Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
            }
            process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-ExecutionPolicy", "Bypass", "-File", script.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            Thread reader = new Thread(this::readLoop, "mcplayer-media");
            reader.setDaemon(true);
            reader.start();
        } catch (IOException e) {
            error = "Не удалось запустить PowerShell";
            Log.LOGGER.error("Media bridge failed to start", e);
        }
    }

    private void readLoop() {
        try (BufferedReader out = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = out.readLine()) != null) {
                if (line.startsWith("ERROR")) {
                    Log.LOGGER.warn("Media bridge: {}", line);
                } else if (line.startsWith("ART\t")) {
                    setArt(line.substring(4));
                } else {
                    track = Track.parse(line, System.nanoTime());
                }
            }
        } catch (IOException e) {
            Log.LOGGER.warn("Media bridge stopped", e);
        }
        track = null;
        error = "Связь с плеером потеряна";
    }

    private void setArt(String base64) {
        try {
            art = base64.isEmpty() ? null : Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            art = null;
        }
        artVersion++;
    }

    public synchronized void send(String command) {
        if (process == null || !process.isAlive()) return;
        try {
            OutputStream in = process.getOutputStream();
            in.write((command + "\n").getBytes(StandardCharsets.UTF_8));
            in.flush();
        } catch (IOException e) {
            Log.LOGGER.warn("Cannot send command", e);
        }
    }

    public void stop() {
        if (process != null) process.destroy();
    }
}
