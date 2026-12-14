# SONORA — "Music That Understands You."

Full-stack Java 21 + MySQL 8.0 + Vanilla ES6 SPA Music Ecosystem combining Streaming, Education, Student Productivity, Interactive Games, Social Compatibility, Creative Soundscapes, and Personal Musical Memories.

## Architecture
- **Backend**: Modular Java 21 (`com.sun.net.httpserver.HttpServer`, `java.net.http.HttpClient`, JDBC `mysql-connector-j`, PBKDF2WithHmacSHA256 authentication, layered Models / DAO / Services / Controllers / Router / Exceptions).
- **Database**: Normalized MySQL 8.0 schema (`sql/schema.sql`) with 22 relational tables, foreign keys, indexes, and transactional persistence.
- **Music API**: Apple iTunes Search API (`https://itunes.apple.com/search`) with server-side caching, concurrent fan-out via `CompletableFuture`, and real 30-second AAC audio previews.
- **Frontend**: Responsive Midnight Black & Electric Violet glassmorphic SPA served from `web/`, featuring a persistent bottom 30s preview player, Web Audio procedural ambient mixer, and 60fps SoundCanvas visualizer.

## Quick Start
1. Ensure MySQL 8.0 is running and update `config/sonora.properties` if your MySQL user/password differs from `root` / empty.
2. Build & run:
   ```powershell
   .\scripts\build.ps1
   .\scripts\run.ps1
   ```
3. Open `http://localhost:8080` in your browser.
