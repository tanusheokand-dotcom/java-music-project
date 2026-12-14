package com.sonora.dao;

import com.sonora.config.DatabaseConfig;
import com.sonora.model.Song;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class SongDao extends BaseJdbcDao implements Repository<Song, Long> {

    public SongDao(DatabaseConfig db) {
        super(db);
    }

    public static Song mapSong(ResultSet rs) throws SQLException {
        Song s = new Song();
        s.setId(rs.getLong("id"));
        s.setExternalTrackId(rs.getString("external_track_id"));
        s.setTitle(rs.getString("title"));
        s.setArtistName(rs.getString("artist_name"));
        s.setAlbumName(rs.getString("album_name"));
        s.setArtworkUrl(rs.getString("artwork_url"));
        s.setPreviewUrl(rs.getString("preview_url"));
        s.setDurationMs(rs.getInt("duration_ms"));
        s.setGenre(rs.getString("genre"));
        s.setCountry(rs.getString("country"));
        s.setReleaseYear(rs.getInt("release_year"));
        return s;
    }

    @Override
    public Optional<Song> findById(Long id) {
        return queryOne("SELECT * FROM songs WHERE id = ?", SongDao::mapSong, id);
    }

    public Optional<Song> findByExternalId(String externalTrackId) {
        return queryOne("SELECT * FROM songs WHERE external_track_id = ?", SongDao::mapSong, externalTrackId);
    }

    @Override
    public List<Song> findAll() {
        return queryList("SELECT * FROM songs ORDER BY id DESC LIMIT 100", SongDao::mapSong);
    }

    /**
     * Upserts a song (plus artist and album metadata) inside a transaction and returns the persisted Song with DB ID.
     */
    @Override
    public Song save(Song song) {
        if (song.getExternalTrackId() == null || song.getExternalTrackId().isBlank()) {
            song.setExternalTrackId("local-" + Math.abs((song.getTitle() + "|" + song.getArtistName()).hashCode()));
        }
        Optional<Song> existing = findByExternalId(song.getExternalTrackId());
        if (existing.isPresent()) {
            Song cur = existing.get();
            executeUpdate(
                    "UPDATE songs SET title = ?, artist_name = ?, album_name = ?, artwork_url = ?, preview_url = ?, duration_ms = ?, genre = ?, country = ?, release_year = ? WHERE id = ?",
                    song.getTitle(), song.getArtistName(), song.getAlbumName(), song.getArtworkUrl(),
                    song.getPreviewUrl(), song.getDurationMs(), song.getGenre(), song.getCountry(),
                    song.getReleaseYear(), cur.getId());
            song.setId(cur.getId());
            return song;
        }
        return db.withTransaction(conn -> {
            long artistId = upsertArtist(conn, song);
            long albumId = upsertAlbum(conn, song, artistId);
            long songId;
            try (var ps = conn.prepareStatement(
                    "INSERT INTO songs (external_track_id, title, artist_id, artist_name, album_id, album_name, artwork_url, preview_url, duration_ms, genre, country, release_year) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS)) {
                bind(ps, song.getExternalTrackId(), song.getTitle(), artistId, song.getArtistName(),
                        albumId, song.getAlbumName(), song.getArtworkUrl(), song.getPreviewUrl(),
                        song.getDurationMs(), song.getGenre(), song.getCountry(), song.getReleaseYear());
                ps.executeUpdate();
                try (var keys = ps.getGeneratedKeys()) {
                    keys.next();
                    songId = keys.getLong(1);
                }
            }
            song.setId(songId);
            return song;
        });
    }

    private long upsertArtist(java.sql.Connection conn, Song song) throws SQLException {
        String extArtist = "art-" + Math.abs(song.getArtistName().toLowerCase().hashCode());
        try (var sel = conn.prepareStatement("SELECT id FROM artists WHERE external_artist_id = ?")) {
            sel.setString(1, extArtist);
            try (var rs = sel.executeQuery()) {
                if (rs.next()) return rs.getLong(1);
            }
        }
        try (var ins = conn.prepareStatement(
                "INSERT INTO artists (external_artist_id, name, country, primary_genre, artwork_url) VALUES (?, ?, ?, ?, ?)",
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            bind(ins, extArtist, song.getArtistName(), song.getCountry(), song.getGenre(), song.getArtworkUrl());
            ins.executeUpdate();
            try (var keys = ins.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private long upsertAlbum(java.sql.Connection conn, Song song, long artistId) throws SQLException {
        String albumTitle = (song.getAlbumName() == null || song.getAlbumName().isBlank()) ? "Single" : song.getAlbumName();
        String extAlbum = "alb-" + Math.abs((albumTitle + "|" + song.getArtistName()).toLowerCase().hashCode());
        try (var sel = conn.prepareStatement("SELECT id FROM albums WHERE external_album_id = ?")) {
            sel.setString(1, extAlbum);
            try (var rs = sel.executeQuery()) {
                if (rs.next()) return rs.getLong(1);
            }
        }
        try (var ins = conn.prepareStatement(
                "INSERT INTO albums (external_album_id, title, artist_id, artist_name, artwork_url, release_year, genre) VALUES (?, ?, ?, ?, ?, ?, ?)",
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            bind(ins, extAlbum, albumTitle, artistId, song.getArtistName(), song.getArtworkUrl(), song.getReleaseYear(), song.getGenre());
            ins.executeUpdate();
            try (var keys = ins.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    @Override
    public boolean deleteById(Long id) {
        return executeUpdate("DELETE FROM songs WHERE id = ?", id) > 0;
    }
}
