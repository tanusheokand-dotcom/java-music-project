package com.sonora.service;

import com.sonora.exception.ExternalApiException;
import com.sonora.model.Song;
import com.sonora.util.JsonUtil;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Integrates Apple iTunes Search API with concurrent lookups and in-memory TTL caching.
 */
public class MusicApiService {
    private static final String ITUNES_SEARCH_URL = "https://itunes.apple.com/search";
    private final HttpClient httpClient;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    private record CacheEntry(List<Map<String, Object>> results, Instant expiresAt) {}

    public MusicApiService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    public List<Song> searchSongs(String term, String country, int limit) {
        String cleanTerm = (term == null || term.isBlank()) ? "top hits" : term.trim();
        String cleanCountry = (country == null || country.isBlank()) ? "US" : country.trim().toUpperCase();
        int safeLimit = Math.max(1, Math.min(limit, 50));

        List<Map<String, Object>> raw = fetchItunes(cleanTerm, "song", cleanCountry, safeLimit);
        return raw.stream()
                .filter(m -> "track".equals(JsonUtil.str(m, "wrapperType")) || m.containsKey("trackId"))
                .map(m -> toSong(m, cleanCountry))
                .collect(Collectors.toList());
    }

    public List<Map<String, Object>> searchArtists(String term, int limit) {
        String cleanTerm = (term == null || term.isBlank()) ? "pop" : term.trim();
        List<Map<String, Object>> raw = fetchItunes(cleanTerm, "musicArtist", "US", Math.min(limit, 25));
        List<Map<String, Object>> artists = new ArrayList<>();
        for (Map<String, Object> m : raw) {
            Map<String, Object> artist = new LinkedHashMap<>();
            artist.put("artistId", String.valueOf(m.getOrDefault("artistId", "")));
            artist.put("artistName", JsonUtil.str(m, "artistName"));
            artist.put("primaryGenreName", JsonUtil.str(m, "primaryGenreName"));
            artist.put("artistLinkUrl", JsonUtil.str(m, "artistLinkUrl"));
            artists.add(artist);
        }
        return artists;
    }

    public List<Map<String, Object>> searchAlbums(String term, int limit) {
        String cleanTerm = (term == null || term.isBlank()) ? "indie" : term.trim();
        List<Map<String, Object>> raw = fetchItunes(cleanTerm, "album", "US", Math.min(limit, 25));
        List<Map<String, Object>> albums = new ArrayList<>();
        for (Map<String, Object> m : raw) {
            Map<String, Object> album = new LinkedHashMap<>();
            album.put("collectionId", String.valueOf(m.getOrDefault("collectionId", "")));
            album.put("collectionName", JsonUtil.str(m, "collectionName"));
            album.put("artistName", JsonUtil.str(m, "artistName"));
            album.put("artworkUrl", upscaleArtwork(JsonUtil.str(m, "artworkUrl100")));
            album.put("primaryGenreName", JsonUtil.str(m, "primaryGenreName"));
            album.put("trackCount", JsonUtil.intVal(m, "trackCount", 0));
            album.put("releaseDate", JsonUtil.str(m, "releaseDate"));
            albums.add(album);
        }
        return albums;
    }

    public Map<String, Object> searchAll(String term) {
        CompletableFuture<List<Song>> songsF = CompletableFuture.supplyAsync(() -> searchSongs(term, "US", 24));
        CompletableFuture<List<Map<String, Object>>> artistsF = CompletableFuture.supplyAsync(() -> searchArtists(term, 10));
        CompletableFuture<List<Map<String, Object>>> albumsF = CompletableFuture.supplyAsync(() -> searchAlbums(term, 12));
        CompletableFuture.allOf(songsF, artistsF, albumsF).join();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("songs", songsF.join());
        result.put("artists", artistsF.join());
        result.put("albums", albumsF.join());
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> fetchItunes(String term, String entity, String country, int limit) {
        String cacheKey = term.toLowerCase() + "|" + entity + "|" + country + "|" + limit;
        CacheEntry cached = cache.get(cacheKey);
        if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
            return cached.results();
        }
        try {
            String url = ITUNES_SEARCH_URL
                    + "?term=" + URLEncoder.encode(term, StandardCharsets.UTF_8)
                    + "&media=music"
                    + "&entity=" + URLEncoder.encode(entity, StandardCharsets.UTF_8)
                    + "&country=" + URLEncoder.encode(country, StandardCharsets.UTF_8)
                    + "&limit=" + limit;
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json")
                    .header("User-Agent", "SONORA-MusicPlatform/1.0")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ExternalApiException("iTunes API returned status " + response.statusCode(), null);
            }
            Map<String, Object> parsed = JsonUtil.parseObject(response.body());
            Object rawResults = parsed.get("results");
            List<Map<String, Object>> list = new ArrayList<>();
            if (rawResults instanceof List<?> items) {
                for (Object item : items) {
                    if (item instanceof Map<?, ?> m) {
                        list.add((Map<String, Object>) m);
                    }
                }
            }
            cache.put(cacheKey, new CacheEntry(list, Instant.now().plusSeconds(900)));
            return list;
        } catch (ExternalApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalApiException("Failed to fetch music data from iTunes Search API: " + e.getMessage(), e);
        }
    }

    private static Song toSong(Map<String, Object> m, String country) {
        Song s = new Song();
        s.setExternalTrackId(String.valueOf(m.getOrDefault("trackId", "")));
        s.setTitle(JsonUtil.str(m, "trackName"));
        s.setArtistName(JsonUtil.str(m, "artistName"));
        s.setAlbumName(JsonUtil.str(m, "collectionName"));
        s.setArtworkUrl(upscaleArtwork(JsonUtil.str(m, "artworkUrl100")));
        s.setPreviewUrl(JsonUtil.str(m, "previewUrl"));
        s.setDurationMs(JsonUtil.intVal(m, "trackTimeMillis", 0));
        String g = JsonUtil.str(m, "primaryGenreName");
        s.setGenre(g.isEmpty() ? "Music" : g);
        String c = JsonUtil.str(m, "country");
        s.setCountry(c.isEmpty() ? country : c);
        String rel = JsonUtil.str(m, "releaseDate");
        if (rel.length() >= 4) {
            try { s.setReleaseYear(Integer.parseInt(rel.substring(0, 4))); } catch (NumberFormatException ignored) {}
        }
        return s;
    }

    private static String upscaleArtwork(String url) {
        if (url == null || url.isBlank()) return "";
        return url.replace("100x100bb", "600x600bb").replace("100x100", "600x600");
    }
}
