package dev.mcplayer;

/** Snapshot of what the external player reports. receivedAt is System.nanoTime(). */
public record Track(boolean playing, String title, String artist, long positionMs, long durationMs, long receivedAt) {
    public static Track parse(String line, long now) {
        String[] f = line.split("\t", -1);
        if (f.length != 6 || !f[0].equals("TRACK") || f[2].isBlank()) return null;
        try {
            return new Track(f[1].equals("1"), f[2], f[3], Long.parseLong(f[4]), Long.parseLong(f[5]), now);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public long currentPositionMs(long now) {
        long pos = positionMs + (playing ? (now - receivedAt) / 1_000_000 : 0);
        return durationMs > 0 ? Math.min(pos, durationMs) : pos;
    }

    public String key() {
        return artist + "\n" + title;
    }
}
