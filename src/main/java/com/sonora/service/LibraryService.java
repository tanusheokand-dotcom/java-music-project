package com.sonora.service;

import com.sonora.dao.FeatureDao;
import com.sonora.dao.PlaylistDao;
import com.sonora.dao.SongDao;
import com.sonora.exception.NotFoundException;
import com.sonora.exception.UnauthorizedException;
import com.sonora.model.Playlist;
import com.sonora.model.Song;
import com.sonora.model.User;
import com.sonora.util.JsonUtil;
import com.sonora.util.ValidationUtil;

import java.util.*;
import java.util.stream.Collectors;

public class LibraryService {
    private final SongDao songDao;
    private final PlaylistDao playlistDao;
    private final FeatureDao featureDao;
    private final MusicApiService musicApi;

    public LibraryService(SongDao songDao, PlaylistDao playlistDao, FeatureDao featureDao, MusicApiService musicApi) {
        this.songDao = songDao;
        this.playlistDao = playlistDao;
        this.featureDao = featureDao;
        this.musicApi = musicApi;
    }

    public Song ensurePersistedSong(Map<String, Object> payload) {
        Song s = new Song();
        s.setExternalTrackId(JsonUtil.str(payload, "externalTrackId"));
        s.setTitle(ValidationUtil.requireNonBlank(JsonUtil.str(payload, "title"), "Song title"));
        s.setArtistName(ValidationUtil.requireNonBlank(JsonUtil.str(payload, "artistName"), "Artist name"));
        s.setAlbumName(JsonUtil.str(payload, "albumName"));
        s.setArtworkUrl(JsonUtil.str(payload, "artworkUrl"));
        s.setPreviewUrl(JsonUtil.str(payload, "previewUrl"));
        s.setDurationMs(JsonUtil.intVal(payload, "durationMs", 0));
        String g = JsonUtil.str(payload, "genre");
        s.setGenre(g.isEmpty() ? "Pop" : g);
        String c = JsonUtil.str(payload, "country");
        s.setCountry(c.isEmpty() ? "USA" : c);
        s.setReleaseYear(JsonUtil.intVal(payload, "releaseYear", 2024));
        return songDao.save(s);
    }

    public List<Song> getFavourites(long userId) {
        return featureDao.getFavourites(userId);
    }

    public List<Song> addFavourite(long userId, Map<String, Object> payload) {
        Song saved = ensurePersistedSong(payload);
        featureDao.addFavourite(userId, saved.getId(), JsonUtil.str(payload, "category"));
        return featureDao.getFavourites(userId);
    }

    public List<Song> removeFavourite(long userId, long songId) {
        featureDao.removeFavourite(userId, songId);
        return featureDao.getFavourites(userId);
    }

    public void recordPlay(long userId, Map<String, Object> payload) {
        Song saved = ensurePersistedSong(payload);
        featureDao.recordPlay(userId, saved.getId(), JsonUtil.str(payload, "sourceModule"), JsonUtil.intVal(payload, "playedSeconds", 30));
    }

    public List<Song> getRecentlyPlayed(long userId) {
        return featureDao.getRecentlyPlayed(userId, 20);
    }

    public List<Playlist> getUserPlaylists(long userId) {
        return playlistDao.findByUserId(userId);
    }

    public Playlist createPlaylist(long userId, Map<String, Object> payload) {
        Playlist p = new Playlist();
        p.setUserId(userId);
        p.setName(ValidationUtil.requireNonBlank(JsonUtil.str(payload, "name"), "Playlist name"));
        p.setDescription(JsonUtil.str(payload, "description"));
        String cat = JsonUtil.str(payload, "category");
        p.setCategory(cat.isEmpty() ? "Personal" : cat);
        p.setCoverUrl(JsonUtil.str(payload, "coverUrl"));
        p.setPublic(JsonUtil.boolVal(payload, "isPublic", true));
        playlistDao.save(p);

        if (payload.get("songs") instanceof List<?> songsList) {
            for (Object item : songsList) {
                if (item instanceof Map<?, ?> rawMap) {
                    @SuppressWarnings("unchecked")
                    Song saved = ensurePersistedSong((Map<String, Object>) rawMap);
                    playlistDao.addSong(p.getId(), saved.getId());
                }
            }
        }
        return playlistDao.findById(p.getId()).orElse(p);
    }

    public Playlist updatePlaylist(long userId, long playlistId, Map<String, Object> payload) {
        Playlist existing = playlistDao.findById(playlistId)
                .orElseThrow(() -> new NotFoundException("Playlist not found."));
        if (existing.getUserId() != userId) {
            throw new UnauthorizedException("You can only edit your own playlists.");
        }
        String name = JsonUtil.str(payload, "name");
        if (!name.isEmpty()) existing.setName(name);
        if (payload.containsKey("description")) existing.setDescription(JsonUtil.str(payload, "description"));
        if (payload.containsKey("category")) existing.setCategory(JsonUtil.str(payload, "category"));
        playlistDao.save(existing);
        return playlistDao.findById(playlistId).orElse(existing);
    }

    public Playlist addSongToPlaylist(long userId, long playlistId, Map<String, Object> songPayload) {
        Playlist existing = playlistDao.findById(playlistId)
                .orElseThrow(() -> new NotFoundException("Playlist not found."));
        if (existing.getUserId() != userId) {
            throw new UnauthorizedException("You can only modify your own playlists.");
        }
        Song saved = ensurePersistedSong(songPayload);
        playlistDao.addSong(playlistId, saved.getId());
        if ((existing.getCoverUrl() == null || existing.getCoverUrl().isBlank()) && !saved.getArtworkUrl().isBlank()) {
            existing.setCoverUrl(saved.getArtworkUrl());
            playlistDao.save(existing);
        }
        return playlistDao.findById(playlistId).orElse(existing);
    }

    public Playlist removeSongFromPlaylist(long userId, long playlistId, long songId) {
        Playlist existing = playlistDao.findById(playlistId)
                .orElseThrow(() -> new NotFoundException("Playlist not found."));
        if (existing.getUserId() != userId) {
            throw new UnauthorizedException("You can only modify your own playlists.");
        }
        playlistDao.removeSong(playlistId, songId);
        return playlistDao.findById(playlistId).orElse(existing);
    }

    public void deletePlaylist(long userId, long playlistId) {
        Playlist existing = playlistDao.findById(playlistId)
                .orElseThrow(() -> new NotFoundException("Playlist not found."));
        if (existing.getUserId() != userId) {
            throw new UnauthorizedException("You can only delete your own playlists.");
        }
        playlistDao.deleteById(playlistId);
    }

    public Map<String, Object> generateSmartPlaylist(User user, String mood, String preferredGenre) {
        List<Song> favs = featureDao.getFavourites(user.getId());
        List<Song> recent = featureDao.getRecentlyPlayed(user.getId(), 15);

        Set<String> seenIds = new LinkedHashSet<>();
        List<Song> curated = new ArrayList<>();

        // Blend user favourites & history using Streams
        List<Song> seedPool = new ArrayList<>();
        seedPool.addAll(favs);
        seedPool.addAll(recent);
        for (Song s : seedPool) {
            if (seenIds.add(s.getExternalTrackId()) && curated.size() < 6) {
                curated.add(s);
            }
        }

        // Derive query terms from user profile, favourites, mood, and explicit genre
        String artistSeed = seedPool.stream()
                .map(Song::getArtistName)
                .filter(a -> !a.isBlank())
                .findFirst()
                .orElse(user.getFavouriteArtists().split(",")[0].trim());

        String genreSeed = (preferredGenre != null && !preferredGenre.isBlank())
                ? preferredGenre
                : Arrays.stream(user.getFavouriteGenres().split(",")).map(String::trim).filter(s -> !s.isEmpty()).findFirst().orElse("Indie");

        String moodTerm = (mood == null || mood.isBlank()) ? "chill" : mood.trim().toLowerCase();

        List<Song> discovered = new ArrayList<>();
        try {
            discovered.addAll(musicApi.searchSongs(moodTerm + " " + genreSeed, "US", 10));
            if (!artistSeed.isBlank()) {
                discovered.addAll(musicApi.searchSongs(artistSeed, "US", 8));
            }
        } catch (Exception ignored) {}

        for (Song s : discovered) {
            if (s.hasPlayablePreview() && seenIds.add(s.getExternalTrackId()) && curated.size() < 16) {
                curated.add(s);
            }
        }

        String suggestedName = "SONORA Mix: " + capitalize(moodTerm) + " " + genreSeed;
        return Map.of(
                "suggestedName", suggestedName,
                "mood", capitalize(moodTerm),
                "genre", genreSeed,
                "basedOn", Map.of(
                        "favouritesUsed", favs.size(),
                        "historyUsed", recent.size(),
                        "seedArtist", artistSeed.isBlank() ? "Discovery" : artistSeed
                ),
                "songs", curated
        );
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "Custom";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
