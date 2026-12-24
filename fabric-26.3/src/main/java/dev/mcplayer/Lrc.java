package dev.mcplayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parser for synced lyrics in LRC format. */
public final class Lrc {
    public record Line(long timeMs, String text) {}

    private static final Pattern TAG = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");

    public static List<Line> parse(String lrc) {
        List<Line> out = new ArrayList<>();
        for (String raw : lrc.split("\r?\n")) {
            Matcher m = TAG.matcher(raw);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                String frac = m.group(3) == null ? "0" : m.group(3);
                long ms = Long.parseLong((frac + "00").substring(0, 3));
                times.add(Long.parseLong(m.group(1)) * 60_000 + Long.parseLong(m.group(2)) * 1000 + ms);
                end = m.end();
            }
            String text = raw.substring(end).trim();
            for (long t : times) out.add(new Line(t, text));
        }
        out.sort(Comparator.comparingLong(Line::timeMs));
        return out;
    }

    /** Index of the line being sung, or -1 before the first one. */
    public static int indexAt(List<Line> lines, long positionMs) {
        int i = -1;
        while (i + 1 < lines.size() && lines.get(i + 1).timeMs() <= positionMs) i++;
        return i;
    }
}
