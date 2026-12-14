package com.sonora.controller;

import com.sonora.dao.FeatureDao;
import com.sonora.dao.UserDao;
import com.sonora.exception.ValidationException;
import com.sonora.http.HttpContext;
import com.sonora.http.Router;
import com.sonora.model.Song;
import com.sonora.model.User;
import com.sonora.service.AuthService;
import com.sonora.service.EcosystemService;
import com.sonora.service.LibraryService;
import com.sonora.service.MusicApiService;
import com.sonora.util.JsonUtil;
import com.sonora.util.ValidationUtil;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Registers all REST API endpoints for SONORA modules.
 */
public class SonoraController {
    private final AuthService authService;
    private final MusicApiService musicApi;
    private final LibraryService libraryService;
    private final EcosystemService ecosystem;
    private final FeatureDao featureDao;
    private final UserDao userDao;

    public SonoraController(AuthService authService, MusicApiService musicApi,
                            LibraryService libraryService, EcosystemService ecosystem,
                            FeatureDao featureDao, UserDao userDao) {
        this.authService = authService;
        this.musicApi = musicApi;
        this.libraryService = libraryService;
        this.ecosystem = ecosystem;
        this.featureDao = featureDao;
        this.userDao = userDao;
    }

    public void registerRoutes(Router r) {
        r.get("/api/health", ctx -> ctx.sendJson(200, Map.of("ok", true, "service", "SONORA", "version", "1.0.0")));

        // --- Authentication & Profile ---
        r.post("/api/auth/register", this::register);
        r.post("/api/auth/login", this::login);
        r.post("/api/auth/logout", ctx -> {
            authService.logout(ctx.getBearerToken());
            ctx.sendJson(200, Map.of("ok", true));
        });
        r.getAuth("/api/auth/me", ctx -> ctx.sendJson(200, Map.of("ok", true, "user", ctx.getCurrentUser())));
        r.putAuth("/api/profile", ctx -> {
            User updated = authService.updateProfile(ctx.getCurrentUser(), ctx.readJson());
            ctx.sendJson(200, Map.of("ok", true, "user", updated));
        });

        // --- Home Dashboard & Music Search (iTunes API) ---
        r.get("/api/home", this::getHomeDashboard);
        r.get("/api/music/search", ctx -> {
            String term = ctx.queryParam("q", "top hits");
            String type = ctx.queryParam("type", "all");
            if ("songs".equalsIgnoreCase(type)) {
                ctx.sendJson(200, Map.of("ok", true, "songs", musicApi.searchSongs(term, ctx.queryParam("country", "US"), 25)));
            } else if ("artists".equalsIgnoreCase(type)) {
                ctx.sendJson(200, Map.of("ok", true, "artists", musicApi.searchArtists(term, 15)));
            } else if ("albums".equalsIgnoreCase(type)) {
                ctx.sendJson(200, Map.of("ok", true, "albums", musicApi.searchAlbums(term, 15)));
            } else {
                Map<String, Object> all = new LinkedHashMap<>(musicApi.searchAll(term));
                all.put("ok", true);
                ctx.sendJson(200, all);
            }
        });

        // --- Favourites, History, Playlists & Smart Playlist ---
        r.getAuth("/api/library/favourites", ctx -> ctx.sendJson(200, Map.of("ok", true, "songs", libraryService.getFavourites(ctx.getCurrentUser().getId()))));
        r.postAuth("/api/library/favourites", ctx -> ctx.sendJson(200, Map.of("ok", true, "songs", libraryService.addFavourite(ctx.getCurrentUser().getId(), ctx.readJson()))));
        r.deleteAuth("/api/library/favourites/:songId", ctx -> {
            long songId = Long.parseLong(ctx.pathParam("songId"));
            ctx.sendJson(200, Map.of("ok", true, "songs", libraryService.removeFavourite(ctx.getCurrentUser().getId(), songId)));
        });

        r.postAuth("/api/library/history", ctx -> {
            libraryService.recordPlay(ctx.getCurrentUser().getId(), ctx.readJson());
            ctx.sendJson(200, Map.of("ok", true));
        });
        r.getAuth("/api/library/history", ctx -> ctx.sendJson(200, Map.of("ok", true, "songs", libraryService.getRecentlyPlayed(ctx.getCurrentUser().getId()))));

        r.getAuth("/api/playlists", ctx -> ctx.sendJson(200, Map.of("ok", true, "playlists", libraryService.getUserPlaylists(ctx.getCurrentUser().getId()))));
        r.postAuth("/api/playlists", ctx -> ctx.sendJson(201, Map.of("ok", true, "playlist", libraryService.createPlaylist(ctx.getCurrentUser().getId(), ctx.readJson()))));
        r.putAuth("/api/playlists/:id", ctx -> {
            long id = Long.parseLong(ctx.pathParam("id"));
            ctx.sendJson(200, Map.of("ok", true, "playlist", libraryService.updatePlaylist(ctx.getCurrentUser().getId(), id, ctx.readJson())));
        });
        r.deleteAuth("/api/playlists/:id", ctx -> {
            libraryService.deletePlaylist(ctx.getCurrentUser().getId(), Long.parseLong(ctx.pathParam("id")));
            ctx.sendJson(200, Map.of("ok", true));
        });
        r.postAuth("/api/playlists/:id/songs", ctx -> {
            long id = Long.parseLong(ctx.pathParam("id"));
            ctx.sendJson(200, Map.of("ok", true, "playlist", libraryService.addSongToPlaylist(ctx.getCurrentUser().getId(), id, ctx.readJson())));
        });
        r.deleteAuth("/api/playlists/:id/songs/:songId", ctx -> {
            long pid = Long.parseLong(ctx.pathParam("id"));
            long sid = Long.parseLong(ctx.pathParam("songId"));
            ctx.sendJson(200, Map.of("ok", true, "playlist", libraryService.removeSongFromPlaylist(ctx.getCurrentUser().getId(), pid, sid)));
        });
        r.postAuth("/api/playlists/smart", ctx -> {
            Map<String, Object> body = ctx.readJson();
            Map<String, Object> res = new LinkedHashMap<>(libraryService.generateSmartPlaylist(
                    ctx.getCurrentUser(), JsonUtil.str(body, "mood"), JsonUtil.str(body, "genre")));
            res.put("ok", true);
            ctx.sendJson(200, res);
        });

        // --- MoodSync ---
        r.get("/api/moods", ctx -> ctx.sendJson(200, Map.of("ok", true, "moods", ecosystem.getMoodCatalog())));
        r.get("/api/moods/:mood", ctx -> {
            Map<String, Object> res = new LinkedHashMap<>(ecosystem.getMoodRecommendations(ctx.pathParam("mood")));
            res.put("ok", true);
            ctx.sendJson(200, res);
        });

        // --- LearnBeats ---
        r.get("/api/learn", ctx -> {
            Map<String, Object> res = new LinkedHashMap<>(ecosystem.getLearnSubjectDetails(ctx.queryParam("subject", "All")));
            if (ctx.getCurrentUser() != null) {
                res.put("progress", featureDao.getLearnProgress(ctx.getCurrentUser().getId()));
            } else {
                res.put("progress", List.of());
            }
            res.put("ok", true);
            ctx.sendJson(200, res);
        });
        r.postAuth("/api/learn/progress", ctx -> {
            Map<String, Object> b = ctx.readJson();
            featureDao.upsertLearnProgress(ctx.getCurrentUser().getId(),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "subject"), "Subject"),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "topic"), "Topic"),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "trackKey"), "Track key"),
                    JsonUtil.boolVal(b, "completed", true),
                    JsonUtil.boolVal(b, "favourite", false));
            ctx.sendJson(200, Map.of("ok", true, "progress", featureDao.getLearnProgress(ctx.getCurrentUser().getId())));
        });

        // --- StudyBeat & Deep Focus ---
        r.getAuth("/api/study/stats", ctx -> {
            Map<String, Object> stats = new LinkedHashMap<>(featureDao.getStudyStats(ctx.getCurrentUser().getId()));
            stats.put("ok", true);
            ctx.sendJson(200, stats);
        });
        r.postAuth("/api/study/sessions", ctx -> {
            Map<String, Object> b = ctx.readJson();
            long id = featureDao.saveStudySession(ctx.getCurrentUser().getId(),
                    JsonUtil.str(b, "mode").isEmpty() ? "pomodoro" : JsonUtil.str(b, "mode"),
                    JsonUtil.str(b, "subject").isEmpty() ? "Focused Study" : JsonUtil.str(b, "subject"),
                    JsonUtil.intVal(b, "plannedMinutes", 25),
                    JsonUtil.intVal(b, "completedMinutes", 25),
                    JsonUtil.str(b, "ambientPreset").isEmpty() ? "None" : JsonUtil.str(b, "ambientPreset"));
            Map<String, Object> stats = new LinkedHashMap<>(featureDao.getStudyStats(ctx.getCurrentUser().getId()));
            stats.put("ok", true);
            stats.put("sessionId", id);
            ctx.sendJson(201, stats);
        });

        // --- LanguageBeat ---
        r.get("/api/language/:lang", ctx -> {
            Map<String, Object> res = new LinkedHashMap<>(ecosystem.getLanguageData(ctx.pathParam("lang")));
            res.put("progress", ctx.getCurrentUser() != null ? featureDao.getLanguageProgress(ctx.getCurrentUser().getId()) : List.of());
            res.put("ok", true);
            ctx.sendJson(200, res);
        });
        r.postAuth("/api/language/progress", ctx -> {
            Map<String, Object> b = ctx.readJson();
            featureDao.upsertLanguageProgress(ctx.getCurrentUser().getId(),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "language"), "Language"),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "wordKey"), "Word key"),
                    JsonUtil.intVal(b, "masteryScore", 100));
            ctx.sendJson(200, Map.of("ok", true, "progress", featureDao.getLanguageProgress(ctx.getCurrentUser().getId())));
        });

        // --- QuizTune & MysteryTrack ---
        r.get("/api/quiz/questions", ctx -> {
            List<Map<String, Object>> qs = ecosystem.getQuizQuestions(ctx.queryParam("category", "all"), ctx.queryParam("difficulty", "all"));
            ctx.sendJson(200, Map.of("ok", true, "questions", qs, "leaderboard", featureDao.getLeaderboard("quiztune")));
        });
        r.get("/api/mystery/challenge", ctx -> {
            List<Map<String, Object>> rounds = ecosystem.getMysteryTrackChallenge(ctx.queryParam("difficulty", "medium"));
            ctx.sendJson(200, Map.of("ok", true, "rounds", rounds, "leaderboard", featureDao.getLeaderboard("mysterytrack")));
        });
        r.postAuth("/api/games/score", ctx -> {
            Map<String, Object> b = ctx.readJson();
            String gameType = ValidationUtil.requireNonBlank(JsonUtil.str(b, "gameType"), "Game type");
            featureDao.saveQuizResult(ctx.getCurrentUser().getId(), gameType,
                    JsonUtil.str(b, "difficulty").isEmpty() ? "medium" : JsonUtil.str(b, "difficulty"),
                    JsonUtil.intVal(b, "score", 0),
                    Math.max(1, JsonUtil.intVal(b, "totalQuestions", 5)),
                    JsonUtil.boolVal(b, "daily", false));
            ctx.sendJson(201, Map.of("ok", true, "leaderboard", featureDao.getLeaderboard(gameType)));
        });

        // --- StoryTune ---
        r.get("/api/stories", ctx -> {
            List<String> favKeys = ctx.getCurrentUser() != null ? featureDao.getFavouriteStoryKeys(ctx.getCurrentUser().getId()) : List.of();
            ctx.sendJson(200, Map.of("ok", true, "stories", ecosystem.getStoryCatalog(), "favouriteKeys", favKeys));
        });
        r.postAuth("/api/stories/favourite", ctx -> {
            Map<String, Object> b = ctx.readJson();
            featureDao.toggleStoryFavourite(ctx.getCurrentUser().getId(),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "storyKey"), "Story key"),
                    JsonUtil.str(b, "storyTitle"), JsonUtil.str(b, "theme"));
            ctx.sendJson(200, Map.of("ok", true, "favouriteKeys", featureDao.getFavouriteStoryKeys(ctx.getCurrentUser().getId())));
        });

        // --- Friendship Frequency ---
        r.getAuth("/api/friends/discover", ctx -> {
            List<User> candidates = userDao.searchDiscoverable(ctx.getCurrentUser().getId(), ctx.queryParam("q", ""));
            List<Map<String, Object>> friends = featureDao.getFriends(ctx.getCurrentUser().getId());
            ctx.sendJson(200, Map.of("ok", true, "candidates", candidates, "friends", friends));
        });
        r.postAuth("/api/friends/compare", ctx -> {
            long friendId = JsonUtil.longVal(ctx.readJson(), "friendId", 0);
            if (friendId <= 0 || friendId == ctx.getCurrentUser().getId()) {
                throw new ValidationException("Select another SONORA user to compare compatibility.");
            }
            Map<String, Object> report = new LinkedHashMap<>(ecosystem.computeFriendshipCompatibility(ctx.getCurrentUser(), friendId));
            report.put("ok", true);
            ctx.sendJson(200, report);
        });

        // --- Music Passport ---
        r.get("/api/passport/countries", ctx -> {
            List<Map<String, Object>> stamps = ctx.getCurrentUser() != null ? featureDao.getPassportStamps(ctx.getCurrentUser().getId()) : List.of();
            ctx.sendJson(200, Map.of("ok", true, "countries", ecosystem.getPassportCountries(), "stamps", stamps));
        });
        r.get("/api/passport/explore/:code", ctx -> {
            Map<String, Object> res = new LinkedHashMap<>(ecosystem.exploreCountry(ctx.getCurrentUser(), ctx.pathParam("code")));
            res.put("ok", true);
            ctx.sendJson(200, res);
        });

        // --- SoundWorld ---
        r.getAuth("/api/soundworld", ctx -> ctx.sendJson(200, Map.of("ok", true, "presets", featureDao.getSoundEnvironments(ctx.getCurrentUser().getId()))));
        r.postAuth("/api/soundworld", ctx -> {
            Map<String, Object> b = ctx.readJson();
            String name = ValidationUtil.requireNonBlank(JsonUtil.str(b, "name"), "Environment name");
            String mixJson = JsonUtil.stringify(b.get("mix"));
            featureDao.saveSoundEnvironment(ctx.getCurrentUser().getId(), name, mixJson);
            ctx.sendJson(201, Map.of("ok", true, "presets", featureDao.getSoundEnvironments(ctx.getCurrentUser().getId())));
        });
        r.deleteAuth("/api/soundworld/:id", ctx -> {
            featureDao.deleteSoundEnvironment(ctx.getCurrentUser().getId(), Long.parseLong(ctx.pathParam("id")));
            ctx.sendJson(200, Map.of("ok", true, "presets", featureDao.getSoundEnvironments(ctx.getCurrentUser().getId())));
        });

        // --- SongDiary ---
        r.getAuth("/api/diary", ctx -> ctx.sendJson(200, Map.of("ok", true, "entries", featureDao.getDiaryEntries(ctx.getCurrentUser().getId()))));
        r.postAuth("/api/diary", ctx -> {
            Map<String, Object> b = ctx.readJson();
            String title = ValidationUtil.requireNonBlank(JsonUtil.str(b, "songTitle"), "Song title");
            String artist = ValidationUtil.requireNonBlank(JsonUtil.str(b, "artistName"), "Artist name");
            String note = ValidationUtil.requireNonBlank(JsonUtil.str(b, "note"), "Diary note");
            String date = JsonUtil.str(b, "entryDate").isEmpty() ? java.time.LocalDate.now().toString() : JsonUtil.str(b, "entryDate");
            String mood = JsonUtil.str(b, "moodTag").isEmpty() ? "Nostalgic" : JsonUtil.str(b, "moodTag");
            featureDao.addDiaryEntry(ctx.getCurrentUser().getId(), null, title, artist, JsonUtil.str(b, "artworkUrl"),
                    mood, date, note, JsonUtil.boolVal(b, "favourite", false));
            ctx.sendJson(201, Map.of("ok", true, "entries", featureDao.getDiaryEntries(ctx.getCurrentUser().getId())));
        });
        r.postAuth("/api/diary/:id/favourite", ctx -> {
            featureDao.toggleDiaryFavourite(ctx.getCurrentUser().getId(), Long.parseLong(ctx.pathParam("id")));
            ctx.sendJson(200, Map.of("ok", true, "entries", featureDao.getDiaryEntries(ctx.getCurrentUser().getId())));
        });
        r.deleteAuth("/api/diary/:id", ctx -> {
            featureDao.deleteDiaryEntry(ctx.getCurrentUser().getId(), Long.parseLong(ctx.pathParam("id")));
            ctx.sendJson(200, Map.of("ok", true, "entries", featureDao.getDiaryEntries(ctx.getCurrentUser().getId())));
        });

        // --- FutureBeats Time Capsule ---
        r.getAuth("/api/futurebeats", ctx -> ctx.sendJson(200, Map.of("ok", true, "capsules", featureDao.getFutureMemories(ctx.getCurrentUser().getId()))));
        r.postAuth("/api/futurebeats", ctx -> {
            Map<String, Object> b = ctx.readJson();
            String title = ValidationUtil.requireNonBlank(JsonUtil.str(b, "songTitle"), "Song title");
            String artist = ValidationUtil.requireNonBlank(JsonUtil.str(b, "artistName"), "Artist name");
            String message = ValidationUtil.requireNonBlank(JsonUtil.str(b, "message"), "Capsule message");
            String unlockDate = ValidationUtil.requireNonBlank(JsonUtil.str(b, "unlockDate"), "Future date");
            featureDao.addFutureMemory(ctx.getCurrentUser().getId(), null, title, artist,
                    JsonUtil.str(b, "artworkUrl"), JsonUtil.str(b, "previewUrl"), message, unlockDate);
            ctx.sendJson(201, Map.of("ok", true, "capsules", featureDao.getFutureMemories(ctx.getCurrentUser().getId())));
        });

        // --- Personality Test & Memory Timeline ---
        r.getAuth("/api/personality/history", ctx -> ctx.sendJson(200, Map.of("ok", true, "history", featureDao.getPersonalityHistory(ctx.getCurrentUser().getId()))));
        r.postAuth("/api/personality/evaluate", ctx -> {
            Map<String, Object> b = ctx.readJson();
            List<String> answers = new ArrayList<>();
            if (b.get("answers") instanceof List<?> raw) {
                for (Object o : raw) answers.add(String.valueOf(o));
            }
            if (answers.isEmpty()) throw new ValidationException("Please answer all quiz questions.");
            Map<String, Object> res = new LinkedHashMap<>(ecosystem.evaluatePersonality(ctx.getCurrentUser(), answers));
            res.put("ok", true);
            res.put("history", featureDao.getPersonalityHistory(ctx.getCurrentUser().getId()));
            ctx.sendJson(200, res);
        });
        r.getAuth("/api/timeline", ctx -> {
            Map<String, Object> stats = new LinkedHashMap<>(featureDao.getTimelineStats(ctx.getCurrentUser().getId()));
            stats.put("ok", true);
            ctx.sendJson(200, stats);
        });

        // --- Song Battle, LifeSound, Discovery Wheel ---
        r.get("/api/battle", ctx -> {
            Map<String, Object> res = new LinkedHashMap<>(ecosystem.getDailyBattle());
            res.put("ok", true);
            ctx.sendJson(200, res);
        });
        r.postAuth("/api/battle/vote", ctx -> {
            Map<String, Object> b = ctx.readJson();
            String battleKey = ValidationUtil.requireNonBlank(JsonUtil.str(b, "battleKey"), "Battle key");
            featureDao.castVote(battleKey, ctx.getCurrentUser().getId(),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "trackId"), "Track ID"),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "title"), "Song title"),
                    ValidationUtil.requireNonBlank(JsonUtil.str(b, "artist"), "Artist"));
            ctx.sendJson(200, Map.of("ok", true, "results", featureDao.getBattleResults(battleKey), "rankings", featureDao.getBattleRankings()));
        });
        r.get("/api/lifesound", ctx -> {
            Map<String, Object> res = new LinkedHashMap<>(ecosystem.getLifeSound(ctx.queryParam("activity", "Walking")));
            res.put("ok", true);
            ctx.sendJson(200, res);
        });
        r.get("/api/discover/wheel", ctx -> {
            Map<String, Object> res = new LinkedHashMap<>(ecosystem.spinDiscoveryWheel(ctx.queryParam("genre", "Surprise"), ctx.queryParam("decade", "Any")));
            res.put("ok", true);
            ctx.sendJson(200, res);
        });
    }

    private void register(HttpContext ctx) throws Exception {
        Map<String, Object> b = ctx.readJson();
        Map<String, Object> res = new LinkedHashMap<>(authService.register(
                JsonUtil.str(b, "username"), JsonUtil.str(b, "email"),
                JsonUtil.str(b, "displayName"), JsonUtil.str(b, "password")));
        res.put("ok", true);
        ctx.sendJson(201, res);
    }

    private void login(HttpContext ctx) throws Exception {
        Map<String, Object> b = ctx.readJson();
        Map<String, Object> res = new LinkedHashMap<>(authService.login(
                JsonUtil.str(b, "identifier"), JsonUtil.str(b, "password")));
        res.put("ok", true);
        ctx.sendJson(200, res);
    }

    private void getHomeDashboard(HttpContext ctx) throws Exception {
        CompletableFuture<List<Song>> featuredF = CompletableFuture.supplyAsync(() -> safeSearch("billboard hot hits", 10));
        CompletableFuture<List<Song>> trendingF = CompletableFuture.supplyAsync(() -> safeSearch("global pop 2024", 12));
        CompletableFuture<List<Map<String, Object>>> albumsF = CompletableFuture.supplyAsync(() -> safeAlbums("electronic indie album", 8));
        CompletableFuture<List<Map<String, Object>>> artistsF = CompletableFuture.supplyAsync(() -> safeArtists("singer songwriter", 8));
        CompletableFuture.allOf(featuredF, trendingF, albumsF, artistsF).join();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ok", true);
        data.put("featured", featuredF.join());
        data.put("trending", trendingF.join());
        data.put("popularAlbums", albumsF.join());
        data.put("recommendedArtists", artistsF.join());
        data.put("moods", ecosystem.getMoodCatalog());
        data.put("learnSpotlight", ecosystem.getLearnCatalog().subList(0, 4));
        if (ctx.getCurrentUser() != null) {
            data.put("recentlyPlayed", libraryService.getRecentlyPlayed(ctx.getCurrentUser().getId()));
        } else {
            data.put("recentlyPlayed", List.of());
        }
        ctx.sendJson(200, data);
    }

    private List<Song> safeSearch(String q, int limit) {
        try { return musicApi.searchSongs(q, "US", limit); } catch (Exception e) { return List.of(); }
    }

    private List<Map<String, Object>> safeAlbums(String q, int limit) {
        try { return musicApi.searchAlbums(q, limit); } catch (Exception e) { return List.of(); }
    }

    private List<Map<String, Object>> safeArtists(String q, int limit) {
        try { return musicApi.searchArtists(q, limit); } catch (Exception e) { return List.of(); }
    }
}
