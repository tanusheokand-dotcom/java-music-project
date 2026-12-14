package com.sonora.service;

import com.sonora.dao.FeatureDao;
import com.sonora.dao.UserDao;
import com.sonora.exception.NotFoundException;
import com.sonora.model.Song;
import com.sonora.model.User;
import com.sonora.util.JsonUtil;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Orchestrates SONORA's ecosystem modules: MoodSync, LearnBeats, LanguageBeat,
 * QuizTune, StoryTune, Friendship Frequency, MysteryTrack, Music Passport,
 * Personality Test, Song Battle, LifeSound, and Wheel Discovery.
 */
public class EcosystemService {
    private final MusicApiService musicApi;
    private final FeatureDao featureDao;
    private final UserDao userDao;

    public EcosystemService(MusicApiService musicApi, FeatureDao featureDao, UserDao userDao) {
        this.musicApi = musicApi;
        this.featureDao = featureDao;
        this.userDao = userDao;
    }

    // =========================================================================
    // 1. MOODSYNC
    // =========================================================================
    private static final Map<String, String[]> MOOD_CONFIG = Map.ofEntries(
            Map.entry("Happy", new String[]{"happy upbeat pop", "Feel-Good Sunshine", "#f59e0b", "Bright pop, indie dance, and radiant grooves."}),
            Map.entry("Sad", new String[]{"melancholy acoustic ballad", "Midnight Rain Reflections", "#3b82f6", "Soulful piano, acoustic confessions, and gentle release."}),
            Map.entry("Romantic", new String[]{"romantic r&b soul", "Velvet Starlight", "#ec4899", "Warm R&B, dreamy duets, and slow-dance classics."}),
            Map.entry("Energetic", new String[]{"energetic electronic workout", "Electric Velocity", "#ef4444", "High-BPM anthems, synth drops, and adrenaline rushes."}),
            Map.entry("Relaxed", new String[]{"chill ambient lofi", "Lavender Horizon", "#10b981", "Soft downtempo, ambient pads, and weightless calm."}),
            Map.entry("Angry", new String[]{"intense rock metal", "Thunder & Catharsis", "#dc2626", "Fierce guitars, driving percussion, and raw energy."}),
            Map.entry("Motivated", new String[]{"inspirational hip hop anthem", "Unstoppable Rise", "#8b5cf6", "Victorious hooks and cinematic momentum."}),
            Map.entry("Focused", new String[]{"instrumental study piano", "Deep Flow State", "#06b6d4", "Distraction-free instrumentals engineered for clarity."}),
            Map.entry("Nostalgic", new String[]{"retro 90s 2000s classics", "Golden Cassette Tape", "#a855f7", "Timeless throwback melodies and warm memories."})
    );

    public List<Map<String, Object>> getMoodCatalog() {
        List<Map<String, Object>> list = new ArrayList<>();
        List<String> order = List.of("Happy", "Sad", "Romantic", "Energetic", "Relaxed", "Angry", "Motivated", "Focused", "Nostalgic");
        for (String name : order) {
            String[] cfg = MOOD_CONFIG.get(name);
            list.add(Map.of("name", name, "playlistTitle", cfg[1], "accent", cfg[2], "description", cfg[3]));
        }
        return list;
    }

    public Map<String, Object> getMoodRecommendations(String mood) {
        String key = MOOD_CONFIG.keySet().stream()
                .filter(k -> k.equalsIgnoreCase(mood))
                .findFirst().orElse("Focused");
        String[] cfg = MOOD_CONFIG.get(key);
        List<Song> songs = musicApi.searchSongs(cfg[0], "US", 18);
        List<String> artists = songs.stream().map(Song::getArtistName).distinct().limit(6).collect(Collectors.toList());
        return Map.of(
                "mood", key,
                "playlistTitle", cfg[1],
                "accent", cfg[2],
                "description", cfg[3],
                "artists", artists,
                "songs", songs
        );
    }

    // =========================================================================
    // 2. LEARNBEATS
    // =========================================================================
    public List<Map<String, Object>> getLearnCatalog() {
        return List.of(
                learnItem("math-pythagoras", "Mathematics", "Pythagorean & Trig Rhythms", "a² + b² = c² Beat Mnemonic",
                        "Square the legs and add them tight, equals hypotenuse squared in sight! Sine = Opp/Hyp, Cosine = Adj/Hyp.", "lo-fi beats study", "110 BPM"),
                learnItem("math-calculus", "Mathematics", "Derivatives & Integrals", "Power Rule Groove",
                        "Bring the exponent down to the front, subtract one from the power — derivative done!", "ambient synth focus", "100 BPM"),
                learnItem("phys-newton", "Physics", "Laws of Motion", "F = m·a Momentum Anthem",
                        "Objects at rest stay at rest until net force arrives; Force equals mass times acceleration!", "electronic instrumental", "120 BPM"),
                learnItem("phys-thermo", "Physics", "Energy & Waves", "v = f·λ Wave Pulse",
                        "Wave speed equals frequency times wavelength; energy transforms, never destroyed.", "synthwave instrumental", "116 BPM"),
                learnItem("chem-periodic", "Chemistry", "Periodic Table & Bonding", "Valence Shell Harmony",
                        "Covalent shares electrons side by side; ionic transfers across the divide.", "acoustic guitar study", "95 BPM"),
                learnItem("bio-cell", "Biology", "Cell Biology & DNA", "Mitochondria & ATP Flow",
                        "A pairs with T, C pairs with G — double helix instructions for you and me!", "chillhop instrumental", "90 BPM"),
                learnItem("cs-algo", "Computer Science", "Big-O & Data Structures", "O(log n) Binary Search Beat",
                        "Cut the sorted array right in half each step — binary search finds targets in O(log n)!", "cyberpunk instrumental", "124 BPM"),
                learnItem("eng-vocab", "English", "SAT & Academic Vocabulary", "Ephemeral & Ubiquitous Verse",
                        "Ephemeral fades like morning dew; ubiquitous means everywhere you view.", "jazz piano instrumental", "88 BPM"),
                learnItem("hist-renaissance", "History", "World History Timelines", "1450 Printing Press Cadence",
                        "Gutenberg sparked ideas across the land; Renaissance art and science took a stand.", "orchestral classical", "105 BPM"),
                learnItem("gk-planets", "General Knowledge", "Solar System & Capitals", "Eight Planets Orbit Rap",
                        "Mercury, Venus, Earth, and Mars — Jupiter, Saturn, Uranus, Neptune under stars.", "upbeat kids instrumental", "112 BPM"),
                learnItem("nursery-twinkle", "Nursery Rhymes", "Classic Rhymes", "Twinkle Twinkle Starlight",
                        "Twinkle, twinkle, little star, how I wonder what you are — gentle rhythm for young learners.", "twinkle twinkle little star", "80 BPM"),
                learnItem("kids-abc", "Kids Learning", "Phonics & Counting", "Alphabet & Numbers Melody",
                        "A through Z and 1 to 20 — joyful rhythm builds early reading & counting confidence.", "abc song kids", "108 BPM")
        );
    }

    private static Map<String, Object> learnItem(String key, String subject, String topic, String title,
                                                 String lyrics, String searchTerm, String tempo) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("trackKey", key);
        m.put("subject", subject);
        m.put("topic", topic);
        m.put("title", title);
        m.put("lyrics", lyrics);
        m.put("searchTerm", searchTerm);
        m.put("tempo", tempo);
        return m;
    }

    public Map<String, Object> getLearnSubjectDetails(String subject) {
        List<Map<String, Object>> items = getLearnCatalog().stream()
                .filter(i -> subject == null || subject.isBlank() || subject.equalsIgnoreCase("All")
                        || String.valueOf(i.get("subject")).equalsIgnoreCase(subject))
                .collect(Collectors.toList());
        String query = items.isEmpty() ? "study instrumental" : String.valueOf(items.get(0).get("searchTerm"));
        List<Song> backingTracks = musicApi.searchSongs(query, "US", 8);
        return Map.of("subject", subject == null || subject.isBlank() ? "All" : subject, "lessons", items, "tracks", backingTracks);
    }

    // =========================================================================
    // 3. LANGUAGEBEAT
    // =========================================================================
    public Map<String, Object> getLanguageData(String language) {
        String lang = (language == null || language.isBlank()) ? "Spanish" : language;
        Map<String, List<Map<String, Object>>> vocabByLang = Map.of(
                "English", List.of(
                        word("eng-1", "Serendipity", "/ˌser.ənˈdɪp.ə.ti/", "Finding something wonderful by chance", "Discovering a favourite song on shuffle was pure serendipity."),
                        word("eng-2", "Resilience", "/rɪˈzɪl.i.əns/", "Capacity to recover quickly from difficulties", "Every chorus celebrates resilience and strength."),
                        word("eng-3", "Euphoria", "/juːˈfɔː.ri.ə/", "A feeling of intense excitement and happiness", "The stadium erupted in euphoria when the beat dropped."),
                        word("eng-4", "Melancholy", "/ˈmel.ən.kɒl.i/", "A gentle, thoughtful sadness", "Rainy nights pair well with melancholy piano.")
                ),
                "French", List.of(
                        word("fr-1", "Lumière", "/ly.mjɛʁ/", "Light", "La musique apporte de la lumière."),
                        word("fr-2", "Rêver", "/ʁɛ.ve/", "To dream", "J'aime rêver en écoutant du jazz."),
                        word("fr-3", "Étoile", "/e.twal/", "Star", "Une chanson sous les étoiles."),
                        word("fr-4", "Bonheur", "/bɔ.nœʁ/", "Happiness", "Cette mélodie me donne du bonheur.")
                ),
                "Spanish", List.of(
                        word("es-1", "Corazón", "/ko.ɾaˈson/", "Heart", "Canta con todo el corazón."),
                        word("es-2", "Amanecer", "/a.ma.neˈseɾ/", "Sunrise / Dawn", "Escucho música al amanecer."),
                        word("es-3", "Esperanza", "/es.peˈɾan.sa/", "Hope", "La letra está llena de esperanza."),
                        word("es-4", "Viaje", "/ˈbja.xe/", "Journey", "Cada álbum es un nuevo viaje.")
                ),
                "Korean", List.of(
                        word("ko-1", "노래 (Norae)", "/no.ɾɛ/", "Song", "이 노래 정말 좋아요 (I really like this song)."),
                        word("ko-2", "별 (Byeol)", "/pjʌl/", "Star", "밤하늘의 별처럼 빛나요 (Shining like stars in the night sky)."),
                        word("ko-3", "꿈 (Kkum)", "/k͈um/", "Dream", "우리의 꿈을 노래해요 (Singing our dreams)."),
                        word("ko-4", "사랑 (Sarang)", "/sa.ɾaŋ/", "Love", "음악은 사랑의 언어예요 (Music is the language of love).")
                ),
                "Japanese", List.of(
                        word("ja-1", "音楽 (Ongaku)", "/oŋ.ɡa.kɯ/", "Music", "毎日音楽を聴きます (I listen to music every day)."),
                        word("ja-2", "光 (Hikari)", "/çi.ka.ɾi/", "Light", "希望の光が見える (I see the light of hope)."),
                        word("ja-3", "空 (Sora)", "/so.ɾa/", "Sky", "青い空を見上げて歌う (Sing looking up at the blue sky)."),
                        word("ja-4", "思い出 (Omoide)", "/o.mo.i.de/", "Memory", "この曲は大切な思い出です (This song is a precious memory).")
                )
        );
        String matchedKey = vocabByLang.keySet().stream().filter(k -> k.equalsIgnoreCase(lang)).findFirst().orElse("Spanish");
        String musicQuery = switch (matchedKey) {
            case "French" -> "french chanson pop";
            case "Spanish" -> "spanish latin acoustic";
            case "Korean" -> "korean kpop acoustic";
            case "Japanese" -> "japanese jpop city pop";
            default -> "english acoustic singer songwriter";
        };
        List<Song> songs = musicApi.searchSongs(musicQuery, "US", 10);
        return Map.of("language", matchedKey, "vocabulary", vocabByLang.get(matchedKey), "songs", songs);
    }

    private static Map<String, Object> word(String key, String term, String phonetic, String meaning, String example) {
        return Map.of("wordKey", key, "term", term, "phonetic", phonetic, "meaning", meaning, "example", example);
    }

    // =========================================================================
    // 4. QUIZTUNE & MYSTERYTRACK
    // =========================================================================
    public List<Map<String, Object>> getQuizQuestions(String category, String difficulty) {
        List<Map<String, Object>> pool = new ArrayList<>();
        pool.add(q("missing_word", "easy", "Complete the famous lyric hook: 'Twinkle, twinkle, little ____, how I wonder what you are.'",
                List.of("star", "moon", "cloud", "sun"), 0, "Nursery rhyme classic rhythm."));
        pool.add(q("formula", "easy", "Complete the Physics formula from LearnBeats: Force = mass × ____",
                List.of("velocity", "acceleration", "gravity", "momentum"), 1, "Newton's Second Law: F = m·a."));
        pool.add(q("formula", "medium", "In Wave Physics, wave speed v equals frequency f multiplied by ____",
                List.of("amplitude", "period", "wavelength (λ)", "mass"), 2, "v = f·λ governs sound waves and pitch."));
        pool.add(q("formula", "hard", "What is the time complexity of Binary Search taught in CS LearnBeats?",
                List.of("O(n)", "O(n²)", "O(log n)", "O(1)"), 2, "Halving the search space each beat yields O(log n)."));
        pool.add(q("genre", "easy", "Which genre blends Japanese 1980s synth funk, jazz chords, and urban nostalgia?",
                List.of("Bluegrass", "City Pop", "Grunge", "Opera"), 1, "City Pop surged globally via streaming discovery."));
        pool.add(q("genre", "medium", "Which instrument family dominates Lo-Fi Study Beats alongside vinyl crackle?",
                List.of("Electric Rhodes piano & muted drums", "Bagpipes", "Pipe organ", "Heavy brass"), 0, "Warm Rhodes chords help reduce distraction."));
        pool.add(q("singer", "easy", "Which global icon is known for 'Blinding Lights' and 'After Hours'?",
                List.of("The Weeknd", "Ed Sheeran", "Bruno Mars", "Coldplay"), 0, "Synthwave-inspired pop hit."));
        pool.add(q("singer", "medium", "Which South Korean group released 'Dynamite' and 'Spring Day'?",
                List.of("EXO", "BTS", "TWICE", "SEVENTEEN"), 1, "Global K-Pop pioneers."));
        pool.add(q("gk", "easy", "How many beats are in a standard 4/4 time signature measure?",
                List.of("3", "4", "6", "8"), 1, "Common time has 4 quarter-note beats per bar."));
        pool.add(q("gk", "medium", "In Spanish LanguageBeat, what does 'Corazón' mean?",
                List.of("Moon", "Heart", "Ocean", "Dream"), 1, "A frequent word in Latin ballads."));
        pool.add(q("missing_word", "medium", "Complete the CS rhyme: 'Every node points left or right, ____ keeps the lookup tight.'",
                List.of("Binary Tree", "Linked Stack", "Bubble Loop", "Hash Collision"), 0, "Balanced binary trees support fast search."));
        pool.add(q("gk", "hard", "Which frequency (Hz) is standard concert pitch for the note A4?",
                List.of("432 Hz", "440 Hz", "528 Hz", "392 Hz"), 1, "ISO 16 defines A4 = 440 Hz."));

        List<Map<String, Object>> filtered = pool.stream()
                .filter(item -> (category == null || category.isBlank() || category.equalsIgnoreCase("all")
                        || String.valueOf(item.get("category")).equalsIgnoreCase(category)))
                .filter(item -> (difficulty == null || difficulty.isBlank() || difficulty.equalsIgnoreCase("all")
                        || String.valueOf(item.get("difficulty")).equalsIgnoreCase(difficulty)))
                .collect(Collectors.toList());
        if (filtered.isEmpty()) filtered = pool;
        Collections.shuffle(filtered);
        return filtered.stream().limit(8).collect(Collectors.toList());
    }

    private static Map<String, Object> q(String cat, String diff, String prompt, List<String> opts, int ansIdx, String exp) {
        return Map.of("category", cat, "difficulty", diff, "prompt", prompt, "options", opts, "answerIndex", ansIdx, "explanation", exp);
    }

    public List<Map<String, Object>> getMysteryTrackChallenge(String difficulty) {
        String term = switch (difficulty == null ? "medium" : difficulty.toLowerCase()) {
            case "easy" -> "greatest pop hits";
            case "hard" -> "world indie jazz";
            default -> "top hits 2023";
        };
        List<Song> pool = musicApi.searchSongs(term, "US", 25).stream()
                .filter(Song::hasPlayablePreview)
                .filter(s -> !s.getTitle().isBlank() && !s.getArtistName().isBlank())
                .collect(Collectors.toList());
        Collections.shuffle(pool);
        List<Map<String, Object>> rounds = new ArrayList<>();
        int count = Math.min(5, pool.size());
        for (int i = 0; i < count; i++) {
            Song target = pool.get(i);
            List<Song> distractors = pool.stream().filter(s -> !s.getExternalTrackId().equals(target.getExternalTrackId())).limit(12).collect(Collectors.toList());
            Collections.shuffle(distractors);
            List<String> titleOpts = new ArrayList<>();
            titleOpts.add(target.getTitle());
            distractors.stream().map(Song::getTitle).distinct().filter(t -> !t.equals(target.getTitle())).limit(3).forEach(titleOpts::add);
            Collections.shuffle(titleOpts);

            List<String> artistOpts = new ArrayList<>();
            artistOpts.add(target.getArtistName());
            distractors.stream().map(Song::getArtistName).distinct().filter(a -> !a.equals(target.getArtistName())).limit(3).forEach(artistOpts::add);
            Collections.shuffle(artistOpts);

            Map<String, Object> r = new LinkedHashMap<>();
            r.put("round", i + 1);
            r.put("previewUrl", target.getPreviewUrl());
            r.put("artworkUrl", target.getArtworkUrl());
            r.put("correctTitle", target.getTitle());
            r.put("correctArtist", target.getArtistName());
            r.put("correctGenre", target.getGenre());
            r.put("country", target.getCountry());
            r.put("titleOptions", titleOpts);
            r.put("artistOptions", artistOpts);
            rounds.add(r);
        }
        return rounds;
    }

    // =========================================================================
    // 5. STORYTUNE
    // =========================================================================
    public List<Map<String, Object>> getStoryCatalog() {
        return List.of(
                story("mystery-train", "Mystery", "Midnight Express at Platform 9", "Fog rolls across antique cobblestones as a locked violin case ticks softly in Carriage 4.",
                        "cinematic mystery suspense soundtrack", List.of("rain", "thunder", "fireplace")),
                story("space-voyager", "Space exploration", "Signal Beyond Saturn", "Drifting past icy rings, your ship's receiver decodes a harmonic pulse from deep orbit.",
                        "ambient space cinematic soundtrack", List.of("space")),
                story("fantasy-realm", "Fantasy", "The Glass Forest of Eldoria", "Lantern-lit paths wind beneath crystalline oaks where ancient flutes awaken.",
                        "fantasy celtic orchestral", List.of("forest", "birds")),
                story("adventure-peaks", "Adventure", "Summit of the Golden Horizon", "Boots crunch over alpine ridges as dawn breaks across a sea of clouds.",
                        "epic adventure orchestral", List.of("forest", "ocean")),
                story("childhood-summer", "Childhood memories", "Fireflies & Bicycle Bells", "Warm July evenings, lemonade on the porch, and distant laughter echoing down the lane.",
                        "nostalgic acoustic indie", List.of("birds", "rain")),
                story("nature-fjord", "Nature", "Dawn Over Emerald Fjords", "Glacial streams meet pine valleys while mist rises gently from mirror-still water.",
                        "peaceful nature piano", List.of("ocean", "birds", "forest")),
                story("relax-sanctuary", "Relaxation", "Velvet Cloud Sanctuary", "Unwind beside warm cedar embers as soft rain traces rhythmic patterns on glass.",
                        "deep relaxation ambient", List.of("rain", "fireplace"))
        );
    }

    private static Map<String, Object> story(String key, String theme, String title, String narration, String searchTerm, List<String> ambientLayers) {
        return Map.of("storyKey", key, "theme", theme, "title", title, "narration", narration, "searchTerm", searchTerm, "ambientLayers", ambientLayers);
    }

    // =========================================================================
    // 6. MUSIC PASSPORT
    // =========================================================================
    private static final List<Map<String, String>> PASSPORT_COUNTRIES = List.of(
            Map.of("code", "IN", "name", "India", "query", "bollywood indie classical", "genres", "Bollywood, Indie, Classical Raga"),
            Map.of("code", "KR", "name", "Korea", "query", "kpop korean indie", "genres", "K-Pop, K-R&B, Korean Indie"),
            Map.of("code", "JP", "name", "Japan", "query", "jpop city pop anime", "genres", "J-Pop, City Pop, Shibuya-kei"),
            Map.of("code", "ES", "name", "Spain", "query", "spanish flamenco pop", "genres", "Flamenco, Latin Pop, Indie Español"),
            Map.of("code", "FR", "name", "France", "query", "french electro chanson", "genres", "French Touch, Chanson, Synth"),
            Map.of("code", "US", "name", "United States", "query", "american jazz hip hop pop", "genres", "Jazz, Hip-Hop, R&B, Pop"),
            Map.of("code", "GB", "name", "United Kingdom", "query", "british indie rock soul", "genres", "Britpop, UK Soul, Electronic")
    );

    public List<Map<String, String>> getPassportCountries() {
        return PASSPORT_COUNTRIES;
    }

    public Map<String, Object> exploreCountry(User user, String countryCode) {
        Map<String, String> country = PASSPORT_COUNTRIES.stream()
                .filter(c -> c.get("code").equalsIgnoreCase(countryCode))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Country not found in Music Passport."));
        List<Song> songs = musicApi.searchSongs(country.get("query"), country.get("code"), 14);
        List<String> artists = songs.stream().map(Song::getArtistName).distinct().limit(6).collect(Collectors.toList());
        if (user != null) {
            featureDao.recordPassportExplore(user.getId(), country.get("code"), country.get("name"));
        }
        return Map.of("country", country, "artists", artists, "songs", songs,
                "stamps", user != null ? featureDao.getPassportStamps(user.getId()) : List.of());
    }

    // =========================================================================
    // 7. FRIENDSHIP FREQUENCY
    // =========================================================================
    public Map<String, Object> computeFriendshipCompatibility(User currentUser, long friendUserId) {
        User friend = userDao.findById(friendUserId).orElseThrow(() -> new NotFoundException("User not found."));
        List<Song> myFavs = featureDao.getFavourites(currentUser.getId());
        List<Song> theirFavs = featureDao.getFavourites(friendUserId);

        Set<String> myGenres = parseCsvSet(currentUser.getFavouriteGenres());
        Set<String> theirGenres = parseCsvSet(friend.getFavouriteGenres());
        myFavs.forEach(s -> myGenres.add(s.getGenre().toLowerCase()));
        theirFavs.forEach(s -> theirGenres.add(s.getGenre().toLowerCase()));

        Set<String> sharedGenres = myGenres.stream().filter(theirGenres::contains).collect(Collectors.toCollection(LinkedHashSet::new));

        Set<String> myArtists = parseCsvSet(currentUser.getFavouriteArtists());
        Set<String> theirArtists = parseCsvSet(friend.getFavouriteArtists());
        myFavs.forEach(s -> myArtists.add(s.getArtistName().toLowerCase()));
        theirFavs.forEach(s -> theirArtists.add(s.getArtistName().toLowerCase()));

        Set<String> sharedArtists = myArtists.stream().filter(theirArtists::contains).collect(Collectors.toCollection(LinkedHashSet::new));

        Set<String> myTrackIds = myFavs.stream().map(Song::getExternalTrackId).collect(Collectors.toSet());
        List<Song> sharedSongs = theirFavs.stream().filter(s -> myTrackIds.contains(s.getExternalTrackId())).collect(Collectors.toList());

        int genreScore = myGenres.isEmpty() || theirGenres.isEmpty() ? 25 : (int) Math.round(45.0 * sharedGenres.size() / Math.max(1, Math.min(myGenres.size(), theirGenres.size())));
        int artistScore = sharedArtists.isEmpty() ? 15 : Math.min(35, sharedArtists.size() * 12);
        int songScore = Math.min(20, sharedSongs.size() * 10);
        int totalScore = Math.max(32, Math.min(99, genreScore + artistScore + songScore + 15));

        List<Song> combined = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Song s : myFavs) if (seen.add(s.getExternalTrackId()) && combined.size() < 6) combined.add(s);
        for (Song s : theirFavs) if (seen.add(s.getExternalTrackId()) && combined.size() < 12) combined.add(s);
        if (combined.size() < 8) {
            String blendQuery = sharedGenres.isEmpty() ? "indie pop blend" : String.join(" ", sharedGenres.stream().limit(2).toList());
            try {
                for (Song s : musicApi.searchSongs(blendQuery, "US", 8)) {
                    if (seen.add(s.getExternalTrackId()) && combined.size() < 12) combined.add(s);
                }
            } catch (Exception ignored) {}
        }

        String genresStr = String.join(", ", sharedGenres);
        String artistsStr = String.join(", ", sharedArtists);
        featureDao.saveFriendConnection(currentUser.getId(), friendUserId, totalScore, genresStr, artistsStr);

        return Map.of(
                "friend", friend,
                "compatibilityScore", totalScore,
                "sharedGenres", sharedGenres,
                "sharedArtists", sharedArtists,
                "sharedSongs", sharedSongs,
                "combinedPlaylist", combined
        );
    }

    private static Set<String> parseCsvSet(String csv) {
        Set<String> set = new LinkedHashSet<>();
        if (csv != null) {
            for (String part : csv.split(",")) {
                String t = part.trim().toLowerCase();
                if (!t.isEmpty()) set.add(t);
            }
        }
        return set;
    }

    // =========================================================================
    // 8. PERSONALITY TEST
    // =========================================================================
    public Map<String, Object> evaluatePersonality(User user, List<String> answers) {
        Map<String, Integer> scores = new HashMap<>(Map.of("dreamer", 0, "kinetic", 0, "scholar", 0, "curator", 0));
        for (String ans : answers) {
            String a = ans.toLowerCase();
            if (scores.containsKey(a)) scores.put(a, scores.get(a) + 1);
        }
        String winner = scores.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("dreamer");
        record ArchetypeInfo(String title, String summary, String searchQuery) {}
        ArchetypeInfo info = switch (winner) {
            case "kinetic" -> new ArchetypeInfo("Electric Kinetic", "You thrive on rhythm, kinetic energy, and euphoric hooks that turn every room into a stage.", "electronic dance pop");
            case "scholar" -> new ArchetypeInfo("Midnight Architect", "Music is your cognitive sanctuary — you gravitate toward focus instrumentals, layers, and precision.", "ambient piano instrumental");
            case "curator" -> new ArchetypeInfo("Sonic Cartographer", "You chase rare B-sides, global genres, and cultural storytelling across decades.", "indie world jazz");
            default -> new ArchetypeInfo("Nebula Dreamer", "Emotion and atmosphere guide your ears — you connect deeply with lyrics, nostalgia, and cinematic warmth.", "dream pop indie");
        };
        String traitsJson = JsonUtil.stringify(scores);
        featureDao.savePersonalityResult(user.getId(), info.title(), info.summary(), traitsJson);
        List<Song> recs = musicApi.searchSongs(info.searchQuery(), "US", 8);
        return Map.of("archetype", info.title(), "summary", info.summary(), "scores", scores, "recommendations", recs);
    }

    // =========================================================================
    // 9. SONG BATTLE, LIFESOUND, WHEEL DISCOVERY
    // =========================================================================
    public Map<String, Object> getDailyBattle() {
        String battleKey = "daily-" + java.time.LocalDate.now();
        List<Song> pool = musicApi.searchSongs("top pop hits", "US", 15).stream()
                .filter(Song::hasPlayablePreview).collect(Collectors.toList());
        Song songA = pool.size() > 0 ? pool.get(0) : null;
        Song songB = pool.size() > 1 ? pool.get(1) : null;
        return Map.of(
                "battleKey", battleKey,
                "songA", songA != null ? songA : Map.of(),
                "songB", songB != null ? songB : Map.of(),
                "results", featureDao.getBattleResults(battleKey),
                "rankings", featureDao.getBattleRankings()
        );
    }

    public Map<String, Object> getLifeSound(String activity) {
        Map<String, String> activityQueries = Map.of(
                "Travelling", "road trip indie pop",
                "Walking", "feel good walking groove",
                "Reading", "soft classical acoustic piano",
                "Cooking", "italian jazz bossa nova",
                "Cleaning", "upbeat funk disco pop",
                "Relaxing", "chill ambient acoustic",
                "Exercising", "high energy workout electronic",
                "Getting ready", "confident pop dance hits"
        );
        String matched = activityQueries.keySet().stream().filter(k -> k.equalsIgnoreCase(activity)).findFirst().orElse("Walking");
        return Map.of("activity", matched, "activities", activityQueries.keySet(), "songs", musicApi.searchSongs(activityQueries.get(matched), "US", 12));
    }

    public Map<String, Object> spinDiscoveryWheel(String genre, String decade) {
        String g = (genre == null || genre.isBlank() || genre.equalsIgnoreCase("Surprise")) ? pickRandom(List.of("Jazz", "Synthwave", "Bossa Nova", "Afrobeats", "City Pop", "Indie Folk", "Soul")) : genre;
        String d = (decade == null || decade.isBlank() || decade.equalsIgnoreCase("Any")) ? pickRandom(List.of("1980s", "1990s", "2000s", "2010s", "2020s")) : decade;
        List<Song> songs = musicApi.searchSongs(g + " " + d, "US", 14).stream().filter(Song::hasPlayablePreview).collect(Collectors.toList());
        Song featured = songs.isEmpty() ? null : songs.get(new Random().nextInt(songs.size()));
        return Map.of("genre", g, "decade", d, "featured", featured != null ? featured : Map.of(), "songs", songs);
    }

    private static String pickRandom(List<String> list) {
        return list.get(new Random().nextInt(list.size()));
    }
}
