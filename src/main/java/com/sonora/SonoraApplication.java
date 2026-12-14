package com.sonora;

import com.sonora.config.AppConfig;
import com.sonora.config.DatabaseConfig;
import com.sonora.controller.SonoraController;
import com.sonora.dao.FeatureDao;
import com.sonora.dao.PlaylistDao;
import com.sonora.dao.SongDao;
import com.sonora.dao.UserDao;
import com.sonora.http.Router;
import com.sonora.service.AuthService;
import com.sonora.service.EcosystemService;
import com.sonora.service.LibraryService;
import com.sonora.service.MusicApiService;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.Executors;

/**
 * Main entrypoint for SONORA ("Music That Understands You.").
 */
public final class SonoraApplication {

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.load();
        DatabaseConfig dbConfig = new DatabaseConfig(config);

        System.out.println("[SONORA] Initializing MySQL schema...");
        dbConfig.initializeSchemaIfEnabled();

        UserDao userDao = new UserDao(dbConfig);
        SongDao songDao = new SongDao(dbConfig);
        PlaylistDao playlistDao = new PlaylistDao(dbConfig);
        FeatureDao featureDao = new FeatureDao(dbConfig);

        AuthService authService = new AuthService(userDao);
        MusicApiService musicApi = new MusicApiService();
        LibraryService libraryService = new LibraryService(songDao, playlistDao, featureDao, musicApi);
        EcosystemService ecosystemService = new EcosystemService(musicApi, featureDao, userDao);

        Router router = new Router(authService, Path.of("web"));
        SonoraController controller = new SonoraController(authService, musicApi, libraryService, ecosystemService, featureDao, userDao);
        controller.registerRoutes(router);

        HttpServer server = HttpServer.create(new InetSocketAddress(config.getServerPort()), 0);
        server.createContext("/", router);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();

        System.out.println("====================================================");
        System.out.println("  SONORA is live at http://localhost:" + config.getServerPort());
        System.out.println("  Tagline: Music That Understands You.");
        System.out.println("====================================================");
    }
}
