package com.sonora.dao;

import com.sonora.config.DatabaseConfig;
import com.sonora.model.User;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class UserDao extends BaseJdbcDao implements Repository<User, Long> {

    public UserDao(DatabaseConfig db) {
        super(db);
    }

    private User mapUser(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setUsername(rs.getString("username"));
        u.setEmail(rs.getString("email"));
        u.setDisplayName(rs.getString("display_name"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setPasswordSalt(rs.getString("password_salt"));
        u.setAvatarUrl(rs.getString("avatar_url"));
        u.setBio(rs.getString("bio"));
        u.setFavouriteGenres(rs.getString("favourite_genres"));
        u.setFavouriteArtists(rs.getString("favourite_artists"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) u.setCreatedAt(ts.toInstant());
        return u;
    }

    @Override
    public Optional<User> findById(Long id) {
        return queryOne("SELECT * FROM users WHERE id = ?", this::mapUser, id);
    }

    public Optional<User> findByUsernameOrEmail(String identifier) {
        return queryOne("SELECT * FROM users WHERE LOWER(username) = LOWER(?) OR LOWER(email) = LOWER(?)",
                this::mapUser, identifier, identifier);
    }

    public Optional<User> findByUsername(String username) {
        return queryOne("SELECT * FROM users WHERE LOWER(username) = LOWER(?)", this::mapUser, username);
    }

    public Optional<User> findByEmail(String email) {
        return queryOne("SELECT * FROM users WHERE LOWER(email) = LOWER(?)", this::mapUser, email);
    }

    @Override
    public List<User> findAll() {
        return queryList("SELECT * FROM users ORDER BY id DESC LIMIT 50", this::mapUser);
    }

    public List<User> searchDiscoverable(long excludeUserId, String query) {
        String like = "%" + (query == null ? "" : query.trim()) + "%";
        return queryList(
                "SELECT * FROM users WHERE id <> ? AND (LOWER(username) LIKE LOWER(?) OR LOWER(display_name) LIKE LOWER(?)) ORDER BY id DESC LIMIT 20",
                this::mapUser, excludeUserId, like, like);
    }

    @Override
    public User save(User user) {
        if (user.getId() == 0) {
            return db.withTransaction(conn -> {
                long newId;
                try (var ps = conn.prepareStatement(
                        "INSERT INTO users (username, email, display_name, password_hash, password_salt, avatar_url, bio, favourite_genres, favourite_artists) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        java.sql.Statement.RETURN_GENERATED_KEYS)) {
                    bind(ps, user.getUsername(), user.getEmail(), user.getDisplayName(),
                            user.getPasswordHash(), user.getPasswordSalt(), user.getAvatarUrl(),
                            user.getBio(), user.getFavouriteGenres(), user.getFavouriteArtists());
                    ps.executeUpdate();
                    try (var keys = ps.getGeneratedKeys()) {
                        keys.next();
                        newId = keys.getLong(1);
                    }
                }
                try (var psPref = conn.prepareStatement("INSERT IGNORE INTO user_preferences (user_id) VALUES (?)")) {
                    psPref.setLong(1, newId);
                    psPref.executeUpdate();
                }
                user.setId(newId);
                return user;
            });
        } else {
            executeUpdate(
                    "UPDATE users SET display_name = ?, avatar_url = ?, bio = ?, favourite_genres = ?, favourite_artists = ? WHERE id = ?",
                    user.getDisplayName(), user.getAvatarUrl(), user.getBio(),
                    user.getFavouriteGenres(), user.getFavouriteArtists(), user.getId());
            return user;
        }
    }

    @Override
    public boolean deleteById(Long id) {
        return executeUpdate("DELETE FROM users WHERE id = ?", id) > 0;
    }

    public void createSession(String token, long userId, Instant expiresAt) {
        executeUpdate("INSERT INTO user_sessions (token, user_id, expires_at) VALUES (?, ?, ?)",
                token, userId, Timestamp.from(expiresAt));
    }

    public Optional<User> findBySessionToken(String token) {
        return queryOne(
                "SELECT u.* FROM users u JOIN user_sessions s ON u.id = s.user_id WHERE s.token = ? AND s.expires_at > NOW()",
                this::mapUser, token);
    }

    public void deleteSession(String token) {
        executeUpdate("DELETE FROM user_sessions WHERE token = ?", token);
    }
}
