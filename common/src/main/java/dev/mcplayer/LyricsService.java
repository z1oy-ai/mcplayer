package dev.mcplayer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Loads synced lyrics from lrclib.net (free, no key). */
public final class LyricsService {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private volatile String key = "";
    private volatile List<Lrc.Line> lines = List.of();
    private volatile String status = "";

    public List<Lrc.Line> lines() { return lines; }
    public String status() { return status; }

    public void request(Track track) {
        String wanted = track.key();
        if (wanted.equals(key)) return;
        key = wanted;
        lines = List.of();
        status = "Ищу слова…";
        CompletableFuture.supplyAsync(() -> fetch(track)).whenComplete((found, error) -> {
            if (!wanted.equals(key)) return; // the track has already changed
            if (error != null) {
                status = "Не удалось загрузить слова";
            } else {
                lines = found;
                status = found.isEmpty() ? "Слова не найдены" : "";
            }
        });
    }

    private List<Lrc.Line> fetch(Track t) {
        try {
            String url = "https://lrclib.net/api/search?track_name=" + enc(t.title()) + "&artist_name=" + enc(t.artist());
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "mcplayer/1.0 (Minecraft mod)")
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IllegalStateException("HTTP " + response.statusCode());

            // Pick the synced version whose length is closest to the playing track.
            String best = null;
            double bestDiff = Double.MAX_VALUE;
            for (JsonElement element : JsonParser.parseString(response.body()).getAsJsonArray()) {
                JsonObject o = element.getAsJsonObject();
                JsonElement synced = o.get("syncedLyrics");
                if (synced == null || synced.isJsonNull()) continue;
                JsonElement duration = o.get("duration");
                double diff = t.durationMs() <= 0 || duration == null || duration.isJsonNull()
                        ? 1000 : Math.abs(duration.getAsDouble() - t.durationMs() / 1000.0);
                if (diff < bestDiff) {
                    best = synced.getAsString();
                    bestDiff = diff;
                }
            }
            return best == null ? List.of() : Lrc.parse(best);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
