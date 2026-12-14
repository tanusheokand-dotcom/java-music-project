-- SONORA ("Music That Understands You.") Normalized MySQL 8.0 Schema
CREATE DATABASE IF NOT EXISTS sonora_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE sonora_db;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    display_name VARCHAR(80) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    password_salt VARCHAR(128) NOT NULL,
    avatar_url VARCHAR(500) DEFAULT '',
    bio VARCHAR(300) DEFAULT '',
    favourite_genres VARCHAR(255) DEFAULT 'Pop,Indie,Lo-Fi',
    favourite_artists VARCHAR(255) DEFAULT '',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_users_username (username),
    INDEX idx_users_email (email)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_sessions (
    token VARCHAR(128) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_sessions_user (user_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS artists (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    external_artist_id VARCHAR(64) UNIQUE,
    name VARCHAR(150) NOT NULL,
    country VARCHAR(80) DEFAULT 'Global',
    primary_genre VARCHAR(80) DEFAULT 'Pop',
    artwork_url VARCHAR(500) DEFAULT '',
    INDEX idx_artists_name (name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS albums (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    external_album_id VARCHAR(64) UNIQUE,
    title VARCHAR(200) NOT NULL,
    artist_id BIGINT NULL,
    artist_name VARCHAR(150) NOT NULL,
    artwork_url VARCHAR(500) DEFAULT '',
    release_year INT DEFAULT 2024,
    genre VARCHAR(80) DEFAULT 'Pop',
    FOREIGN KEY (artist_id) REFERENCES artists(id) ON DELETE SET NULL,
    INDEX idx_albums_title (title)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS songs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    external_track_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    artist_id BIGINT NULL,
    artist_name VARCHAR(150) NOT NULL,
    album_id BIGINT NULL,
    album_name VARCHAR(200) DEFAULT '',
    artwork_url VARCHAR(500) DEFAULT '',
    preview_url VARCHAR(600) DEFAULT '',
    duration_ms INT DEFAULT 0,
    genre VARCHAR(80) DEFAULT 'Pop',
    country VARCHAR(80) DEFAULT 'USA',
    release_year INT DEFAULT 2024,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (artist_id) REFERENCES artists(id) ON DELETE SET NULL,
    FOREIGN KEY (album_id) REFERENCES albums(id) ON DELETE SET NULL,
    INDEX idx_songs_ext (external_track_id),
    INDEX idx_songs_genre (genre)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS playlists (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(300) DEFAULT '',
    category VARCHAR(60) DEFAULT 'Personal',
    cover_url VARCHAR(500) DEFAULT '',
    is_public BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_playlists_user (user_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS playlist_songs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    playlist_id BIGINT NOT NULL,
    song_id BIGINT NOT NULL,
    position_order INT DEFAULT 0,
    added_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_playlist_song (playlist_id, song_id),
    FOREIGN KEY (playlist_id) REFERENCES playlists(id) ON DELETE CASCADE,
    FOREIGN KEY (song_id) REFERENCES songs(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS favourites (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    song_id BIGINT NOT NULL,
    category VARCHAR(40) DEFAULT 'music',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_fav (user_id, song_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (song_id) REFERENCES songs(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS listening_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    song_id BIGINT NOT NULL,
    source_module VARCHAR(60) DEFAULT 'home',
    played_seconds INT DEFAULT 0,
    played_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (song_id) REFERENCES songs(id) ON DELETE CASCADE,
    INDEX idx_history_user_time (user_id, played_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_preferences (
    user_id BIGINT PRIMARY KEY,
    preferred_mood VARCHAR(40) DEFAULT 'Focused',
    study_minutes_default INT DEFAULT 25,
    break_minutes_default INT DEFAULT 5,
    visualizer_mode VARCHAR(40) DEFAULT 'waves',
    preferred_language VARCHAR(40) DEFAULT 'English',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS study_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    mode VARCHAR(40) DEFAULT 'pomodoro',
    subject VARCHAR(100) DEFAULT 'General Study',
    planned_minutes INT NOT NULL,
    completed_minutes INT NOT NULL,
    ambient_preset VARCHAR(80) DEFAULT 'None',
    completed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_study_user (user_id, completed_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS learn_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    subject VARCHAR(60) NOT NULL,
    topic VARCHAR(120) NOT NULL,
    track_key VARCHAR(120) NOT NULL,
    is_completed BOOLEAN DEFAULT TRUE,
    is_favourite BOOLEAN DEFAULT FALSE,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_learn_user_track (user_id, track_key),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS language_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    language_name VARCHAR(40) NOT NULL,
    word_key VARCHAR(80) NOT NULL,
    mastery_score INT DEFAULT 0,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_lang_user_word (user_id, language_name, word_key),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS quiz_results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    game_type VARCHAR(50) NOT NULL,
    difficulty VARCHAR(30) DEFAULT 'medium',
    score INT NOT NULL,
    total_questions INT NOT NULL,
    is_daily_challenge BOOLEAN DEFAULT FALSE,
    played_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_quiz_board (game_type, score)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS song_diary (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    song_id BIGINT NULL,
    song_title VARCHAR(200) NOT NULL,
    artist_name VARCHAR(150) NOT NULL,
    artwork_url VARCHAR(500) DEFAULT '',
    mood_tag VARCHAR(40) DEFAULT 'Nostalgic',
    entry_date DATE NOT NULL,
    note TEXT NOT NULL,
    is_favourite BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (song_id) REFERENCES songs(id) ON DELETE SET NULL,
    INDEX idx_diary_user_date (user_id, entry_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS music_memories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    song_id BIGINT NULL,
    song_title VARCHAR(200) NOT NULL,
    artist_name VARCHAR(150) NOT NULL,
    artwork_url VARCHAR(500) DEFAULT '',
    preview_url VARCHAR(600) DEFAULT '',
    message TEXT NOT NULL,
    unlock_date DATE NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (song_id) REFERENCES songs(id) ON DELETE SET NULL,
    INDEX idx_memories_user_unlock (user_id, unlock_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS friend_connections (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    friend_user_id BIGINT NOT NULL,
    compatibility_score INT DEFAULT 0,
    shared_genres VARCHAR(255) DEFAULT '',
    shared_artists VARCHAR(255) DEFAULT '',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_friend_pair (user_id, friend_user_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (friend_user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS passport_stamps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    country_code VARCHAR(16) NOT NULL,
    country_name VARCHAR(80) NOT NULL,
    tracks_explored INT DEFAULT 1,
    badge_unlocked VARCHAR(80) DEFAULT 'Explorer',
    unlocked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_passport_user_country (user_id, country_code),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS song_votes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    battle_key VARCHAR(80) NOT NULL,
    user_id BIGINT NOT NULL,
    chosen_track_id VARCHAR(64) NOT NULL,
    chosen_title VARCHAR(200) NOT NULL,
    chosen_artist VARCHAR(150) NOT NULL,
    voted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_battle_user (battle_key, user_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS saved_sound_environments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    mix_json TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS story_favourites (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    story_key VARCHAR(80) NOT NULL,
    story_title VARCHAR(150) NOT NULL,
    theme VARCHAR(60) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_story_user (user_id, story_key),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS personality_results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    archetype VARCHAR(100) NOT NULL,
    summary TEXT NOT NULL,
    traits_json VARCHAR(500) NOT NULL,
    taken_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;
