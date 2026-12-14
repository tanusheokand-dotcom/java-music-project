package com.sonora.dao;

import com.sonora.config.DatabaseConfig;
import com.sonora.model.Playlist;
import com.sonora.model.Song;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

public class PlaylistDao extends BaseJdbcDao implements Repository<Playlist, Long> {

    public PlaylistDao(DatabaseConfig db) {
        super(db);
    }

    private Playlist mapPlaylist(ResultSet rs) throws SQLException {
        Playlist p = new Playlist();
        p.setId(rs.getLong("id"));
        p.setUserId(rs.getLong("user_id"));
        p.setName(rs.getString("name"));
        p.setDescription(rs.getString("description"));
        p.setCategory(rs.getString("category"));
        p.setCoverUrl(rs.getString("cover_url"));
        p.setPublic(rs.getBoolean("is_public"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) p.setCreatedAt(ts.toInstant());
        return p;
    }

    @Override
    public Optional<Playlist> findById(Long id) {
        Optional<Playlist> pl = queryOne("SELECT * FROM playlists WHERE id = ?", this::mapPlaylist, id);
        pl.ifPresent(p -> p.setSongs(findSongsInPlaylist(p.getId())));
        return pl;
    }

    @Override
    public List<Playlist> findAll() {
        List<Playlist> list = queryList("SELECT * FROM playlists WHERE is_public = TRUE ORDER BY id DESC LIMIT 50", this::mapPlaylist);
        list.forEach(p -> p.setSongs(findSongsInPlaylist(p.getId())));
        return list;
    }

    public List<Playlist> findByUserId(long userId) {
        List<Playlist> list = queryList("SELECT * FROM playlists WHERE user_id = ? ORDER BY id DESC", this::mapPlaylist, userId);
        list.forEach(p -> p.setSongs(findSongsInPlaylist(p.getId())));
        return list;
    }

    public List<Song> findSongsInPlaylist(long playlistId) {
        return queryList(
                "SELECT s.* FROM songs s JOIN playlist_songs ps ON s.id = ps.song_id WHERE ps.playlist_id = ? ORDER BY ps.position_order ASC, ps.id ASC",
                SongDao::mapSong, playlistId);
    }

    @Override
    public Playlist save(Playlist p) {
        if (p.getId() == 0) {
            long id = insertAndGetId(
                    "INSERT INTO playlists (user_id, name, description, category, cover_url, is_public) VALUES (?, ?, ?, ?, ?, ?)",
                    p.getUserId(), p.getName(), p.getDescription(), p.getCategory(), p.getCoverUrl(), p.isPublic());
            p.setId(id);
        } else {
            executeUpdate(
                    "UPDATE playlists SET name = ?, description = ?, category = ?, cover_url = ?, is_public = ? WHERE id = ? AND user_id = ?",
                    p.getName(), p.getDescription(), p.getCategory(), p.getCoverUrl(), p.isPublic(), p.getId(), p.getUserId());
        }
        return p;
    }

    public void addSong(long playlistId, long songId) {
        Integer maxOrder = queryOne("SELECT COALESCE(MAX(position_order), 0) AS m FROM playlist_songs WHERE playlist_id = ?",
                rs -> rs.getInt("m"), playlistId).orElse(0);
        executeUpdate("INSERT IGNORE INTO playlist_songs (playlist_id, song_id, position_order) VALUES (?, ?, ?)",
                playlistId, songId, maxOrder + 1);
    }

    public void removeSong(long playlistId, long songId) {
        executeUpdate("DELETE FROM playlist_songs WHERE playlist_id = ? AND song_id = ?", playlistId, songId);
    }

    @Override
    public boolean deleteById(Long id) {
        return executeUpdate("DELETE FROM playlists WHERE id = ?", id) > 0;
    }
}
