package com.sonora.dao;

import com.sonora.config.DatabaseConfig;
import com.sonora.model.Song;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

/**
 * Handles relational persistence for all SONORA interactive modules.
 */
public class FeatureDao extends BaseJdbcDao {

    public FeatureDao(DatabaseConfig db) {
        super(db);
    }

    // --- Favourites ---
    public void addFavourite(long userId, long songId, String category) {
        executeUpdate("INSERT IGNORE INTO favourites (user_id, song_id, category) VALUES (?, ?, ?)",
                userId, songId, category == null || category.isBlank() ? "music" : category);
    }

    public void removeFavourite(long userId, long songId) {
        executeUpdate("DELETE FROM favourites WHERE user_id = ? AND song_id = ?", userId, songId);
    }

    public List<Song> getFavourites(long userId) {
        return queryList(
                "SELECT s.* FROM songs s JOIN favourites f ON s.id = f.song_id WHERE f.user_id = ? ORDER BY f.created_at DESC",
                SongDao::mapSong, userId);
    }

    // --- Listening History & Timeline ---
    public void recordPlay(long userId, long songId, String module, int playedSeconds) {
        executeUpdate("INSERT INTO listening_history (user_id, song_id, source_module, played_seconds) VALUES (?, ?, ?, ?)",
                userId, songId, module == null || module.isBlank() ? "home" : module, Math.max(0, playedSeconds));
    }

    public List<Song> getRecentlyPlayed(long userId, int limit) {
        return queryList(
                "SELECT s.* FROM songs s JOIN (" +
                "  SELECT song_id, MAX(id) AS last_id FROM listening_history WHERE user_id = ? GROUP BY song_id" +
                ") h ON s.id = h.song_id ORDER BY h.last_id DESC LIMIT ?",
                SongDao::mapSong, userId, limit);
    }

    public Map<String, Object> getTimelineStats(long userId) {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("recentTracks", getRecentlyPlayed(userId, 16));
        stats.put("topSongs", queryList(
                "SELECT s.id, s.external_track_id, s.title, s.artist_name, s.artwork_url, s.preview_url, s.genre, COUNT(*) AS plays " +
                "FROM listening_history lh JOIN songs s ON lh.song_id = s.id WHERE lh.user_id = ? " +
                "GROUP BY s.id ORDER BY plays DESC LIMIT 8",
                rs -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("externalTrackId", rs.getString("external_track_id"));
                    m.put("title", rs.getString("title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("artworkUrl", rs.getString("artwork_url"));
                    m.put("previewUrl", rs.getString("preview_url"));
                    m.put("genre", rs.getString("genre"));
                    m.put("plays", rs.getInt("plays"));
                    return m;
                }, userId));
        stats.put("topArtists", queryList(
                "SELECT s.artist_name, COUNT(*) AS plays FROM listening_history lh JOIN songs s ON lh.song_id = s.id " +
                "WHERE lh.user_id = ? GROUP BY s.artist_name ORDER BY plays DESC LIMIT 6",
                rs -> Map.<String, Object>of("artistName", rs.getString("artist_name"), "plays", rs.getInt("plays")),
                userId));
        stats.put("topGenres", queryList(
                "SELECT s.genre, COUNT(*) AS plays FROM listening_history lh JOIN songs s ON lh.song_id = s.id " +
                "WHERE lh.user_id = ? GROUP BY s.genre ORDER BY plays DESC LIMIT 6",
                rs -> Map.<String, Object>of("genre", rs.getString("genre"), "plays", rs.getInt("plays")),
                userId));
        stats.put("monthlyActivity", queryList(
                "SELECT DATE_FORMAT(played_at, '%Y-%m') AS month, COUNT(*) AS plays, COALESCE(SUM(played_seconds),0) AS seconds " +
                "FROM listening_history WHERE user_id = ? GROUP BY month ORDER BY month ASC LIMIT 12",
                rs -> Map.<String, Object>of("month", rs.getString("month"), "plays", rs.getInt("plays"), "seconds", rs.getInt("seconds")),
                userId));
        stats.put("totalPlays", queryOne("SELECT COUNT(*) AS c FROM listening_history WHERE user_id = ?", rs -> rs.getInt("c"), userId).orElse(0));
        stats.put("uniqueArtists", queryOne("SELECT COUNT(DISTINCT s.artist_name) AS c FROM listening_history lh JOIN songs s ON lh.song_id = s.id WHERE lh.user_id = ?", rs -> rs.getInt("c"), userId).orElse(0));
        return stats;
    }

    // --- Study Sessions ---
    public long saveStudySession(long userId, String mode, String subject, int plannedMinutes, int completedMinutes, String ambientPreset) {
        return insertAndGetId(
                "INSERT INTO study_sessions (user_id, mode, subject, planned_minutes, completed_minutes, ambient_preset) VALUES (?, ?, ?, ?, ?, ?)",
                userId, mode, subject, plannedMinutes, completedMinutes, ambientPreset);
    }

    public Map<String, Object> getStudyStats(long userId) {
        List<Map<String, Object>> history = queryList(
                "SELECT id, mode, subject, planned_minutes, completed_minutes, ambient_preset, completed_at FROM study_sessions WHERE user_id = ? ORDER BY completed_at DESC LIMIT 20",
                rs -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("mode", rs.getString("mode"));
                    m.put("subject", rs.getString("subject"));
                    m.put("plannedMinutes", rs.getInt("planned_minutes"));
                    m.put("completedMinutes", rs.getInt("completed_minutes"));
                    m.put("ambientPreset", rs.getString("ambient_preset"));
                    m.put("completedAt", rs.getTimestamp("completed_at").toString());
                    return m;
                }, userId);
        int totalMinutes = queryOne("SELECT COALESCE(SUM(completed_minutes),0) AS m FROM study_sessions WHERE user_id = ?",
                rs -> rs.getInt("m"), userId).orElse(0);
        int totalSessions = queryOne("SELECT COUNT(*) AS c FROM study_sessions WHERE user_id = ?",
                rs -> rs.getInt("c"), userId).orElse(0);
        return Map.of("totalMinutes", totalMinutes, "totalSessions", totalSessions, "history", history);
    }

    // --- LearnBeats & LanguageBeat Progress ---
    public void upsertLearnProgress(long userId, String subject, String topic, String trackKey, boolean completed, boolean favourite) {
        executeUpdate(
                "INSERT INTO learn_progress (user_id, subject, topic, track_key, is_completed, is_favourite) VALUES (?, ?, ?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE is_completed = VALUES(is_completed), is_favourite = VALUES(is_favourite)",
                userId, subject, topic, trackKey, completed, favourite);
    }

    public List<Map<String, Object>> getLearnProgress(long userId) {
        return queryList("SELECT subject, topic, track_key, is_completed, is_favourite FROM learn_progress WHERE user_id = ?",
                rs -> Map.of("subject", rs.getString("subject"), "topic", rs.getString("topic"),
                        "trackKey", rs.getString("track_key"), "completed", rs.getBoolean("is_completed"),
                        "favourite", rs.getBoolean("is_favourite")),
                userId);
    }

    public void upsertLanguageProgress(long userId, String language, String wordKey, int score) {
        executeUpdate(
                "INSERT INTO language_progress (user_id, language_name, word_key, mastery_score) VALUES (?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE mastery_score = GREATEST(mastery_score, VALUES(mastery_score))",
                userId, language, wordKey, score);
    }

    public List<Map<String, Object>> getLanguageProgress(long userId) {
        return queryList("SELECT language_name, word_key, mastery_score FROM language_progress WHERE user_id = ?",
                rs -> Map.of("language", rs.getString("language_name"), "wordKey", rs.getString("word_key"),
                        "masteryScore", rs.getInt("mastery_score")),
                userId);
    }

    // --- QuizTune & MysteryTrack ---
    public void saveQuizResult(long userId, String gameType, String difficulty, int score, int total, boolean daily) {
        insertAndGetId(
                "INSERT INTO quiz_results (user_id, game_type, difficulty, score, total_questions, is_daily_challenge) VALUES (?, ?, ?, ?, ?, ?)",
                userId, gameType, difficulty, score, total, daily);
    }

    public List<Map<String, Object>> getLeaderboard(String gameType) {
        return queryList(
                "SELECT u.display_name, u.username, MAX(q.score) AS best_score, COUNT(*) AS games_played, MAX(q.played_at) AS last_played " +
                "FROM quiz_results q JOIN users u ON q.user_id = u.id WHERE q.game_type = ? " +
                "GROUP BY u.id ORDER BY best_score DESC LIMIT 15",
                rs -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("displayName", rs.getString("display_name"));
                    m.put("username", rs.getString("username"));
                    m.put("bestScore", rs.getInt("best_score"));
                    m.put("gamesPlayed", rs.getInt("games_played"));
                    return m;
                }, gameType);
    }

    // --- SongDiary ---
    public long addDiaryEntry(long userId, Long songId, String title, String artist, String artwork, String mood, String entryDate, String note, boolean fav) {
        return insertAndGetId(
                "INSERT INTO song_diary (user_id, song_id, song_title, artist_name, artwork_url, mood_tag, entry_date, note, is_favourite) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                userId, songId, title, artist, artwork, mood, java.sql.Date.valueOf(entryDate), note, fav);
    }

    public List<Map<String, Object>> getDiaryEntries(long userId) {
        return queryList("SELECT * FROM song_diary WHERE user_id = ? ORDER BY entry_date DESC, id DESC",
                rs -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("songTitle", rs.getString("song_title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("artworkUrl", rs.getString("artwork_url"));
                    m.put("moodTag", rs.getString("mood_tag"));
                    m.put("entryDate", rs.getDate("entry_date").toString());
                    m.put("note", rs.getString("note"));
                    m.put("favourite", rs.getBoolean("is_favourite"));
                    return m;
                }, userId);
    }

    public void toggleDiaryFavourite(long userId, long id) {
        executeUpdate("UPDATE song_diary SET is_favourite = NOT is_favourite WHERE id = ? AND user_id = ?", id, userId);
    }

    public void deleteDiaryEntry(long userId, long id) {
        executeUpdate("DELETE FROM song_diary WHERE id = ? AND user_id = ?", id, userId);
    }

    // --- FutureBeats Time Capsules ---
    public long addFutureMemory(long userId, Long songId, String title, String artist, String artwork, String previewUrl, String message, String unlockDate) {
        return insertAndGetId(
                "INSERT INTO music_memories (user_id, song_id, song_title, artist_name, artwork_url, preview_url, message, unlock_date) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                userId, songId, title, artist, artwork, previewUrl, message, java.sql.Date.valueOf(unlockDate));
    }

    public List<Map<String, Object>> getFutureMemories(long userId) {
        java.time.LocalDate today = java.time.LocalDate.now();
        return queryList("SELECT * FROM music_memories WHERE user_id = ? ORDER BY unlock_date ASC",
                rs -> {
                    java.time.LocalDate unlock = rs.getDate("unlock_date").toLocalDate();
                    boolean unlocked = !unlock.isAfter(today);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("songTitle", rs.getString("song_title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("artworkUrl", rs.getString("artwork_url"));
                    m.put("previewUrl", rs.getString("preview_url"));
                    m.put("unlockDate", unlock.toString());
                    m.put("unlocked", unlocked);
                    m.put("message", unlocked ? rs.getString("message") : "Locked until " + unlock);
                    return m;
                }, userId);
    }

    // --- SoundWorld ---
    public long saveSoundEnvironment(long userId, String name, String mixJson) {
        return insertAndGetId("INSERT INTO saved_sound_environments (user_id, name, mix_json) VALUES (?, ?, ?)", userId, name, mixJson);
    }

    public List<Map<String, Object>> getSoundEnvironments(long userId) {
        return queryList("SELECT id, name, mix_json, created_at FROM saved_sound_environments WHERE user_id = ? ORDER BY id DESC",
                rs -> Map.of("id", rs.getLong("id"), "name", rs.getString("name"),
                        "mixJson", rs.getString("mix_json"), "createdAt", rs.getTimestamp("created_at").toString()),
                userId);
    }

    public void deleteSoundEnvironment(long userId, long id) {
        executeUpdate("DELETE FROM saved_sound_environments WHERE id = ? AND user_id = ?", id, userId);
    }

    // --- StoryTune Favourites ---
    public void toggleStoryFavourite(long userId, String key, String title, String theme) {
        int deleted = executeUpdate("DELETE FROM story_favourites WHERE user_id = ? AND story_key = ?", userId, key);
        if (deleted == 0) {
            executeUpdate("INSERT INTO story_favourites (user_id, story_key, story_title, theme) VALUES (?, ?, ?, ?)",
                    userId, key, title, theme);
        }
    }

    public List<String> getFavouriteStoryKeys(long userId) {
        return queryList("SELECT story_key FROM story_favourites WHERE user_id = ?", rs -> rs.getString("story_key"), userId);
    }

    // --- Music Passport ---
    public void recordPassportExplore(long userId, String code, String name) {
        String badge = "Cultural Voyager";
        executeUpdate(
                "INSERT INTO passport_stamps (user_id, country_code, country_name, tracks_explored, badge_unlocked) VALUES (?, ?, ?, 1, ?) " +
                "ON DUPLICATE KEY UPDATE tracks_explored = tracks_explored + 1, " +
                "badge_unlocked = CASE WHEN tracks_explored + 1 >= 5 THEN 'Master Nomad' WHEN tracks_explored + 1 >= 2 THEN 'Sound Explorer' ELSE 'Cultural Voyager' END",
                userId, code, name, badge);
    }

    public List<Map<String, Object>> getPassportStamps(long userId) {
        return queryList("SELECT country_code, country_name, tracks_explored, badge_unlocked, unlocked_at FROM passport_stamps WHERE user_id = ?",
                rs -> Map.of("countryCode", rs.getString("country_code"), "countryName", rs.getString("country_name"),
                        "tracksExplored", rs.getInt("tracks_explored"), "badge", rs.getString("badge_unlocked"),
                        "unlockedAt", rs.getTimestamp("unlocked_at").toString()),
                userId);
    }

    // --- Song Battle ---
    public void castVote(String battleKey, long userId, String trackId, String title, String artist) {
        executeUpdate(
                "INSERT INTO song_votes (battle_key, user_id, chosen_track_id, chosen_title, chosen_artist) VALUES (?, ?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE chosen_track_id = VALUES(chosen_track_id), chosen_title = VALUES(chosen_title), chosen_artist = VALUES(chosen_artist)",
                battleKey, userId, trackId, title, artist);
    }

    public List<Map<String, Object>> getBattleResults(String battleKey) {
        return queryList(
                "SELECT chosen_track_id, chosen_title, chosen_artist, COUNT(*) AS votes FROM song_votes WHERE battle_key = ? GROUP BY chosen_track_id, chosen_title, chosen_artist ORDER BY votes DESC",
                rs -> Map.of("trackId", rs.getString("chosen_track_id"), "title", rs.getString("chosen_title"),
                        "artist", rs.getString("chosen_artist"), "votes", rs.getInt("votes")),
                battleKey);
    }

    public List<Map<String, Object>> getBattleRankings() {
        return queryList(
                "SELECT chosen_title, chosen_artist, COUNT(*) AS total_votes FROM song_votes GROUP BY chosen_title, chosen_artist ORDER BY total_votes DESC LIMIT 12",
                rs -> Map.of("title", rs.getString("chosen_title"), "artist", rs.getString("chosen_artist"), "votes", rs.getInt("total_votes")));
    }

    // --- Personality Test ---
    public void savePersonalityResult(long userId, String archetype, String summary, String traitsJson) {
        insertAndGetId("INSERT INTO personality_results (user_id, archetype, summary, traits_json) VALUES (?, ?, ?, ?)",
                userId, archetype, summary, traitsJson);
    }

    public List<Map<String, Object>> getPersonalityHistory(long userId) {
        return queryList("SELECT id, archetype, summary, traits_json, taken_at FROM personality_results WHERE user_id = ? ORDER BY taken_at DESC LIMIT 10",
                rs -> Map.of("id", rs.getLong("id"), "archetype", rs.getString("archetype"),
                        "summary", rs.getString("summary"), "traitsJson", rs.getString("traits_json"),
                        "takenAt", rs.getTimestamp("taken_at").toString()),
                userId);
    }

    // --- Friendship Frequency ---
    public void saveFriendConnection(long userId, long friendId, int score, String sharedGenres, String sharedArtists) {
        executeUpdate(
                "INSERT INTO friend_connections (user_id, friend_user_id, compatibility_score, shared_genres, shared_artists) VALUES (?, ?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE compatibility_score = VALUES(compatibility_score), shared_genres = VALUES(shared_genres), shared_artists = VALUES(shared_artists)",
                userId, friendId, score, sharedGenres, sharedArtists);
    }

    public List<Map<String, Object>> getFriends(long userId) {
        return queryList(
                "SELECT u.id, u.username, u.display_name, u.avatar_url, u.favourite_genres, f.compatibility_score, f.shared_genres, f.shared_artists " +
                "FROM friend_connections f JOIN users u ON f.friend_user_id = u.id WHERE f.user_id = ? ORDER BY f.compatibility_score DESC",
                rs -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("friendId", rs.getLong("id"));
                    m.put("username", rs.getString("username"));
                    m.put("displayName", rs.getString("display_name"));
                    m.put("avatarUrl", rs.getString("avatar_url"));
                    m.put("favouriteGenres", rs.getString("favourite_genres"));
                    m.put("compatibilityScore", rs.getInt("compatibility_score"));
                    m.put("sharedGenres", rs.getString("shared_genres"));
                    m.put("sharedArtists", rs.getString("shared_artists"));
                    return m;
                }, userId);
    }
}
