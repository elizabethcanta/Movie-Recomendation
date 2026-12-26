import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;

// Unit tests for the collaborative filtering engine (PBI_12) and the popular-movies
// fallback (PBI_4). Plain Java, no libraries: every test builds its own small data
// files in a temp folder, runs the engine and prints PASS/FAIL.
//
// Run from the milestone2 folder:
//   javac -d out src/*.java testing/RecommendationEngineTest.java
//   java -cp out RecommendationEngineTest
//
// Requirements: FR-03, FR-OPT-01. Owner: Bernice
public class RecommendationEngineTest {

    private static int passed = 0;
    private static int failed = 0;
    private static File tempDir;

    // Test catalog: movies 4 and 5 have the same avg_rating, so num_ratings breaks the tie.
    private static final String[] MOVIE_LINES = {
        "1,Alpha,Dir A,2000,Drama,4.5,1000",
        "2,Bravo,Dir B,2001,Drama,4.0,800",
        "3,Charlie,Dir C,2002,Action,3.5,600",
        "4,Delta,Dir D,2003,Action,4.8,900",
        "5,Echo,Dir E,2004,Comedy,4.8,1200",
        "6,Foxtrot,Dir F,2005,Comedy,3.0,300",
        "7,Golf,Dir G,2006,Drama,4.2,500",
        "8,Hotel,Dir H,2007,Drama,2.0,100"
    };

    public static void main(String[] args) throws IOException {
        tempDir = new File(System.getProperty("java.io.tmpdir"), "recengine_test_" + System.nanoTime());
        tempDir.mkdirs();

        System.out.println("--- TESTING RecommendationEngine ---");
        testSimilarity();
        testPeerSelection();
        testMainScenario();
        testWeightedScore();
        testSortingAndLimit();
        testRatingThreshold();
        testColdStart();
        testNoSimilarPeers();
        testInvalidLimit();
        deleteTempFiles();

        System.out.println();
        System.out.println("Result -> Passed: " + passed + " | Failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ---------- PBI_12: similarity calculation ----------

    private static void testSimilarity() throws IOException {
        // User rated 1:5, 2:4, 3:3.
        RecommendationEngine engine = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "201,1,5,2024-01-01", "201,2,4,2024-01-01", "201,3,3,2024-01-01",   // identical to the user
            "204,1,5,2024-01-01", "204,2,3,2024-01-01",                           // shares 2 movies: (5,4) vs (5,3)
            "202,1,5,2024-01-01", "202,5,5,2024-01-01",                           // shares only 1 movie
            "203,7,5,2024-01-01", "203,8,1,2024-01-01"                            // shares none
        });

        check("TC-S1 identical ratings give similarity 1.0", near(engine.calculateSimilarity(201), 1.0));
        // 37 / sqrt(41 * 34) = 0.99099 (hand calculation)
        check("TC-S2 known ratings give the hand-calculated similarity", near(engine.calculateSimilarity(204), 0.99099, 1e-4));
        check("TC-S3 peer with only 1 shared movie is skipped (similarity 0)", engine.calculateSimilarity(202) == 0);
        check("TC-S4 peer with no shared movies gives 0, no divide by zero", engine.calculateSimilarity(203) == 0);
        check("TC-S5 unknown peer id gives 0", engine.calculateSimilarity(999) == 0);
        check("TC-S6 shared movies are counted correctly", engine.countSharedMovies(201) == 3
                && engine.countSharedMovies(202) == 1 && engine.countSharedMovies(203) == 0);
    }

    // ---------- PBI_12: peer selection (FR-03.5) ----------

    private static void testPeerSelection() throws IOException {
        RecommendationEngine engine = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "202,1,5,2024-01-01", "202,5,5,2024-01-01",   // 1 shared movie -> must be ignored
            "201,1,5,2024-01-01", "201,2,4,2024-01-01", "201,6,4,2024-01-01"
        });
        List<Recommendation> recs = engine.getRecommendations(10);
        // Only peer 201 counts, so only movie 6 (rated by 201) can appear; movie 5 (rated only by 202) must not.
        check("TC-P1 only peers with >= 2 shared movies are used (FR-03.5)",
                recs.size() == 1 && recs.get(0).getMovie().getId() == 6);
    }

    // ---------- FR-03.6, FR-03.7, FR-03.8 ----------

    private static void testMainScenario() throws IOException {
        RecommendationEngine engine = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "201,1,5,2024-01-01", "201,2,4,2024-01-01", "201,3,3,2024-01-01", "201,4,5,2024-01-01", "201,6,2,2024-01-01",
            "202,1,5,2024-01-01", "202,5,5,2024-01-01",
            "203,7,5,2024-01-01", "203,8,1,2024-01-01"
        });
        List<Recommendation> recs = engine.getRecommendations(10);

        check("TC-M1 personal recommendations, not the popular fallback", !engine.isColdStart());
        check("TC-M2 peer identical to the user rated Delta 5: Delta is first (FR-03.8)",
                recs.size() > 0 && recs.get(0).getMovie().getTitle().equals("Delta") && near(recs.get(0).getScore(), 5.0));
        boolean noRated = true;
        for (Recommendation r : recs) {
            int id = r.getMovie().getId();
            if (id == 1 || id == 2 || id == 3) {
                noRated = false;
            }
        }
        check("TC-M3 movies the user already rated never appear (FR-03.6)", noRated);
        check("TC-M4 expected list is only Delta (Foxtrot 2.0 is below the threshold)",
                recs.size() == 1 && recs.get(0).getMovie().getTitle().equals("Delta"));
    }

    // ---------- weighting by similarity ----------

    private static void testWeightedScore() throws IOException {
        RecommendationEngine engine = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "201,1,5,2024-01-01", "201,2,4,2024-01-01", "201,3,3,2024-01-01", "201,4,5,2024-01-01",  // sim 1.0, Delta = 5
            "204,1,5,2024-01-01", "204,2,3,2024-01-01", "204,4,3,2024-01-01"                         // sim 0.99099, Delta = 3
        });
        List<Recommendation> recs = engine.getRecommendations(10);
        // (1.0 * 5 + 0.99099 * 3) / (1.0 + 0.99099) = 4.0045
        check("TC-W1 score is the similarity-weighted average of the peers' ratings",
                recs.size() == 1 && near(recs.get(0).getScore(), 4.0045, 1e-3));
    }

    // ---------- FR-03.7: sorting and limit ----------

    private static void testSortingAndLimit() throws IOException {
        RecommendationEngine engine = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "201,1,5,2024-01-01", "201,2,4,2024-01-01", "201,3,3,2024-01-01",
            "201,4,5,2024-01-01", "201,5,5,2024-01-01", "201,6,5,2024-01-01", "201,7,4,2024-01-01"
        });
        List<Recommendation> recs = engine.getRecommendations(10);
        // Scores: Delta 5, Echo 5, Foxtrot 5, Golf 4. Equal scores -> higher avg_rating first
        // (Delta/Echo 4.8 before Foxtrot 3.0); equal avg_rating -> more ratings first (Echo 1200 before Delta 900).
        check("TC-O1 sorted by score, then avg_rating, then num_ratings (FR-03.7)",
                recs.size() == 4 && recs.get(0).getMovie().getTitle().equals("Echo")
                && recs.get(1).getMovie().getTitle().equals("Delta")
                && recs.get(2).getMovie().getTitle().equals("Foxtrot")
                && recs.get(3).getMovie().getTitle().equals("Golf"));
        check("TC-O2 limit is respected", engine.getRecommendations(2).size() == 2);
    }

    // ---------- only highly rated movies are recommended ----------

    private static void testRatingThreshold() throws IOException {
        RecommendationEngine mixed = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "201,1,5,2024-01-01", "201,2,4,2024-01-01", "201,4,4,2024-01-01", "201,6,3,2024-01-01"
        });
        List<Recommendation> recs = mixed.getRecommendations(10);
        check("TC-T1 a score of exactly 4 is kept, a score of 3 is dropped",
                recs.size() == 1 && recs.get(0).getMovie().getTitle().equals("Delta"));

        RecommendationEngine allLow = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "201,1,5,2024-01-01", "201,2,4,2024-01-01", "201,6,2,2024-01-01"
        });
        check("TC-T2 no movie scores 4 or more: popular movies are shown",
                allLow.isColdStart() && allLow.getRecommendations(1).get(0).getMovie().getTitle().equals("Echo"));
    }

    // ---------- FR-OPT-01 / cold start ----------

    private static void testColdStart() throws IOException {
        String[] peers = {"201,1,5,2024-01-01", "201,2,4,2024-01-01", "201,4,5,2024-01-01"};

        RecommendationEngine noRatings = engineWith(new int[][] {}, peers);
        List<Movie> popular = noRatings.getPopularMovies(10);
        check("TC-C1 no ratings: popular list has all 8 movies, highest avg_rating first",
                popular.size() == 8 && popular.get(0).getTitle().equals("Echo"));
        check("TC-C2 popular ties are ordered by num_ratings (Echo 1200 before Delta 900)",
                popular.get(1).getTitle().equals("Delta"));
        check("TC-C3 no ratings: isColdStart is true", noRatings.isColdStart());

        RecommendationEngine twoRatings = engineWith(new int[][] {{5, 5}, {1, 4}}, peers);
        List<Recommendation> recs = twoRatings.getRecommendations(10);
        boolean excluded = true;
        for (Recommendation r : recs) {
            if (r.getMovie().getId() == 5 || r.getMovie().getId() == 1) {
                excluded = false;
            }
        }
        check("TC-C4 only 2 ratings: popular list is shown and rated movies are excluded",
                twoRatings.isColdStart() && excluded && recs.size() == 6
                && recs.get(0).getMovie().getTitle().equals("Delta") && near(recs.get(0).getScore(), 4.8));

        RecommendationEngine noPeerData = new RecommendationEngine(loadCatalog(), loadRatings(new int[][] {{1, 5}, {2, 4}, {3, 3}}));
        check("TC-C5 no peer data (missing ratings.txt): popular list is shown",
                noPeerData.isColdStart() && noPeerData.getRecommendations(3).get(0).getMovie().getTitle().equals("Echo"));
    }

    private static void testNoSimilarPeers() throws IOException {
        // The only peer shares one movie with the user -> nobody is similar enough (FR-03.9).
        RecommendationEngine engine = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "202,1,5,2024-01-01", "202,5,5,2024-01-01"
        });
        List<Recommendation> recs = engine.getRecommendations(3);
        check("TC-N1 no similar peers: popular movies are shown (FR-03.9)",
                engine.isColdStart() && recs.size() == 3 && recs.get(0).getMovie().getTitle().equals("Echo")
                && recs.get(1).getMovie().getTitle().equals("Delta") && recs.get(2).getMovie().getTitle().equals("Golf"));
    }

    // ---------- error handling ----------

    private static void testInvalidLimit() throws IOException {
        RecommendationEngine engine = engineWith(new int[][] {{1, 5}, {2, 4}, {3, 3}}, new String[] {
            "201,1,5,2024-01-01", "201,2,4,2024-01-01"
        });
        try {
            engine.getPopularMovies(0);
            check("TC-E1 getPopularMovies(0) throws IllegalArgumentException", false);
        } catch (IllegalArgumentException e) {
            System.out.println("      getPopularMovies(0) -> IllegalArgumentException: " + e.getMessage());
            check("TC-E1 getPopularMovies(0) throws IllegalArgumentException", true);
        }
        try {
            engine.getRecommendations(-1);
            check("TC-E2 getRecommendations(-1) throws IllegalArgumentException", false);
        } catch (IllegalArgumentException e) {
            System.out.println("      getRecommendations(-1) -> IllegalArgumentException: " + e.getMessage());
            check("TC-E2 getRecommendations(-1) throws IllegalArgumentException", true);
        }
    }

    // ---------- helpers ----------

    // Deletes the temp data files and their folder once the tests are done.
    private static void deleteTempFiles() {
        File[] files = tempDir.listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
        tempDir.delete();
    }

    // Builds an engine for a user with the given {movieId, rating} pairs and the given ratings.txt lines.
    private static RecommendationEngine engineWith(int[][] userRatings, String[] peerLines) throws IOException {
        MovieCatalog catalog = loadCatalog();
        RatingManager manager = loadRatings(userRatings, catalog);
        PeerRatings peers = loadPeers(peerLines, catalog);
        return new RecommendationEngine(catalog, manager, peers);
    }

    private static MovieCatalog loadCatalog() throws IOException {
        File file = writeFile("movies", "id,title,director,year,genres,avg_rating,num_ratings", MOVIE_LINES);
        MovieCatalog catalog = new MovieCatalog();
        catalog.loadFromFile(file.getPath());
        return catalog;
    }

    private static RatingManager loadRatings(int[][] userRatings) throws IOException {
        return loadRatings(userRatings, loadCatalog());
    }

    private static RatingManager loadRatings(int[][] userRatings, MovieCatalog catalog) throws IOException {
        File file = new File(tempDir, "my_ratings_" + System.nanoTime() + ".txt"); // does not exist yet = new user
        RatingManager manager = new RatingManager(file.getPath(), catalog);
        manager.load();
        for (int[] pair : userRatings) {
            manager.rateMovie(pair[0], pair[1]);
        }
        return manager;
    }

    // Writes the given ratings.txt lines to a temp file and loads them with Aryan's PeerRatings.
    private static PeerRatings loadPeers(String[] lines, MovieCatalog catalog) throws IOException {
        File file = writeFile("peers", "user_id,movie_id,rating,timestamp", lines);
        PeerRatings peers = new PeerRatings(file.getPath(), catalog);
        peers.load();
        return peers;
    }

    private static File writeFile(String name, String header, String[] lines) throws IOException {
        File file = new File(tempDir, name + "_" + System.nanoTime() + ".txt");
        BufferedWriter writer = new BufferedWriter(new FileWriter(file));
        try {
            writer.write(header);
            writer.newLine();
            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
        } finally {
            writer.close();
        }
        return file;
    }

    private static boolean near(double actual, double expected) {
        return near(actual, expected, 1e-9);
    }

    private static boolean near(double actual, double expected, double tolerance) {
        return Math.abs(actual - expected) <= tolerance;
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }
}
