import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.time.LocalDate;

// Automated tests for FR-02, rating with persistence.
//
// Part 1, system tests (PBI_8): runs the whole program (Main) with scripted menu input,
// exactly as a user would type it, and checks what the program prints and what ends up
// in the ratings file.
// Part 2, unit tests (PBI_13): calls RatingManager directly.
//
// Every test uses its own ratings file in a temp folder, so the real data/my_ratings.txt
// is never changed. Tests that need the 8 provided ratings start from a copy of
// testing/data/my_ratings_provided.txt, so they pass even after you rate movies in the
// program. data/movies.txt and data/ratings.txt are only read.
//
// Run from the milestone2 folder:
//   javac -d out src/*.java testing/RatingSystemTest.java
//   java -cp out RatingSystemTest
//
// Requirements: FR-02.1 to FR-02.7, FR-01.6, FR-01.7, NFR-03. Owner: Aryan
public class RatingSystemTest {

    private static int passed = 0;
    private static int failed = 0;
    private static File tempDir;
    private static MovieCatalog catalog;
    private static final String TODAY = LocalDate.now().toString();

    public static void main(String[] args) throws IOException {
        tempDir = new File(System.getProperty("java.io.tmpdir"), "rating_test_" + System.nanoTime());
        tempDir.mkdirs();
        catalog = new MovieCatalog();
        catalog.loadFromFile("data/movies.txt");   // read only, never written

        System.out.println("--- PART 1: FR-02 SYSTEM TESTS THROUGH THE MENU (PBI_8) ---");
        testListMovies();
        testNonNumberInput();
        testUnknownMovieId();
        testInvalidRatings();
        testAddRating();
        testUpdateRating();
        testFailedSave();
        testViewRatings();
        testRestart();
        testNoRatingsFile();

        System.out.println();
        System.out.println("--- PART 2: RatingManager UNIT TESTS (PBI_13) ---");
        unitMissingFile();
        unitAddRating();
        unitUpdateRating();
        unitInvalidRatings();
        unitUnknownMovie();
        unitPersistenceAfterRestart();
        unitFileCreatedOnFirstRating();
        unitFailedSaveChangesNothing();
        unitMalformedLines();

        System.out.println();
        System.out.println("--- PART 3: MovieCatalog & PeerRatings UNIT TESTS (PBI_13) ---");
        unitMovieCatalogMalformed();
        unitMovieCatalogHeaderAndEmpty();
        unitMovieCatalogDefault();
        unitPeerRatingsDefault();
        unitPeerRatingsMalformed();
        unitPeerRatingsHeaderAndMissing();

        deleteTempFiles();
        System.out.println();
        System.out.println("Result -> Passed: " + passed + " | Failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ----------------- Part 1: system tests (PBI_8) -----------------

    // TC-FR02-01 (FR-02.1): option 1 lists every movie as <id>: <title>, in file order.
    private static void testListMovies() throws IOException {
        String out = runProgram(copyOfDefaultRatings(), "1", "0");
        check("TC-FR02-01 option 1 lists all 100 movies, from \"1: The Shawshank Redemption\" to \"100: Ratatouille\"",
                out.contains("1: The Shawshank Redemption") && out.contains("100: Ratatouille")
                && out.indexOf("1: The Shawshank Redemption") < out.indexOf("100: Ratatouille"));
    }

    // TC-FR02-02 (FR-02.2): typing something that isn't a whole number asks again.
    private static void testNonNumberInput() throws IOException {
        String path = copyOfDefaultRatings();
        String out = runProgram(path, "2", "abc", "1", "4", "0");
        check("TC-FR02-02 \"abc\" prints \"Invalid input. Please enter a valid integer.\" and asks again",
                out.contains("Invalid input. Please enter a valid integer.") && out.contains("Rating added."));
    }

    // TC-FR02-03a (FR-02.3): an unknown movie id is rejected before the rating prompt.
    private static void testUnknownMovieId() throws IOException {
        String path = copyOfDefaultRatings();
        String before = readFile(path);
        String out = runProgram(path, "2", "999", "0");
        check("TC-FR02-03a id 999: error, no rating prompt, file unchanged",
                out.contains("Error: No movie with id 999. Choose option 1 to see the movie IDs.")
                && !out.contains("Enter your rating") && before.equals(readFile(path)));
    }

    // TC-FR02-03b (FR-02.3): ratings 0 and 6 are rejected and the file is unchanged.
    private static void testInvalidRatings() throws IOException {
        String path = copyOfDefaultRatings();
        String before = readFile(path);
        String out = runProgram(path, "2", "1", "0", "2", "1", "6", "0");
        check("TC-FR02-03b ratings 0 and 6: error messages, file unchanged",
                out.contains("Error: Rating must be between 1 and 5, but was 0")
                && out.contains("Error: Rating must be between 1 and 5, but was 6")
                && before.equals(readFile(path)));
    }

    // TC-FR02-04 (FR-02.4): a new rating is saved with today's date.
    private static void testAddRating() throws IOException {
        String path = copyOfDefaultRatings();
        String out = runProgram(path, "2", "1", "4", "0");
        check("TC-FR02-04 rating movie 1 as 4: \"Rating added.\" and the file has 1,4,<today>",
                out.contains("Rating added.") && readFile(path).contains("1,4," + TODAY));
    }

    // TC-FR02-05 (FR-02.5): rating an already-rated movie replaces the old rating.
    private static void testUpdateRating() throws IOException {
        String path = copyOfDefaultRatings();
        String out = runProgram(path, "2", "3", "1", "0");
        check("TC-FR02-05 re-rating movie 3: \"Rating updated.\" and exactly one line for movie 3",
                out.contains("Rating updated.") && countLinesFor(path, 3) == 1
                && readFile(path).contains("3,1," + TODAY));
    }

    // TC-FR02-06 (FR-02.6, NFR-03, BUG-01): if saving fails, an error is shown, the program
    // keeps running and the rating is not kept.
    private static void testFailedSave() throws IOException {
        String path = copyOfDefaultRatings();
        File file = new File(path);
        file.setReadOnly();
        String out = runProgram(path, "2", "2", "5", "3", "0");
        file.setWritable(true);
        check("TC-FR02-06 read-only file: save error shown, menu continues, The Godfather not listed",
                out.contains("Error: could not save ratings") && out.contains("Your ratings:")
                && !out.contains("The Godfather: 5"));
    }

    // TC-FR02-07 (FR-02.7): option 3 lists the user's ratings, or a message if there are none.
    private static void testViewRatings() throws IOException {
        String out = runProgram(copyOfDefaultRatings(), "3", "0");
        String[] expected = {"The Dark Knight: 5", "Inception: 5", "The Matrix: 4", "Interstellar: 5",
                "The Prestige: 4", "Fight Club: 3", "Joker: 2", "Spider-Man: Into the Spider-Verse: 5"};
        boolean all = true;
        for (String line : expected) {
            if (!out.contains(line)) {
                all = false;
            }
        }
        String empty = runProgram(newTempPath(), "3", "0");
        check("TC-FR02-07 option 3 lists all 8 provided ratings; with no ratings it says so",
                all && empty.contains("You have not rated any movies yet."));
    }

    // TC-FR02-08 (FR-02.6): a rating saved in one run is still there after a restart.
    private static void testRestart() throws IOException {
        String path = copyOfDefaultRatings();
        runProgram(path, "2", "1", "4", "0");
        String out = runProgram(path, "3", "0");   // second run = restart
        check("TC-FR02-08 after a restart, option 3 still shows \"The Shawshank Redemption: 4\"",
                out.contains("The Shawshank Redemption: 4"));
    }

    // TC-FR02-09 (FR-02.6): with no ratings file, the first rating creates it.
    private static void testNoRatingsFile() throws IOException {
        String path = newTempPath();
        String out = runProgram(path, "2", "1", "5", "0");
        File file = new File(path);
        check("TC-FR02-09 no ratings file: \"Rating added.\" and the file is created with the header and 1,5,<today>",
                out.contains("Rating added.") && file.exists()
                && readFile(path).startsWith(RatingManager.HEADER) && readFile(path).contains("1,5," + TODAY));
    }

    // ================= Part 2: unit tests (PBI_13) =================

    // TC-RM-01 (FR-01.6): a missing ratings file means a new user with no ratings.
    private static void unitMissingFile() throws IOException {
        String path = newTempPath();
        RatingManager manager = new RatingManager(path, catalog);
        manager.load();
        check("TC-RM-01 missing ratings file: no ratings, no file created by load",
                manager.isEmpty() && manager.getRating(1) == null && !new File(path).exists());
    }

    // TC-RM-02 (FR-02.4): rating an unrated movie adds it with today's date and saves it.
    private static void unitAddRating() throws IOException {
        String path = newTempPath();
        RatingManager manager = new RatingManager(path, catalog);
        manager.load();
        boolean updated = manager.rateMovie(1, 4);
        Rating r = manager.getRating(1);
        check("TC-RM-02 new rating: returns false (added), value 4, dated today, saved to the file",
                !updated && r != null && r.getValue() == 4 && LocalDate.now().equals(r.getDate())
                && countLinesFor(path, 1) == 1);
    }

    // TC-RM-03 (FR-02.5): rating the same movie again replaces the old rating.
    private static void unitUpdateRating() throws IOException {
        String path = newTempPath();
        RatingManager manager = new RatingManager(path, catalog);
        manager.load();
        manager.rateMovie(1, 4);
        boolean updated = manager.rateMovie(1, 5);
        Rating r = manager.getRating(1);
        check("TC-RM-03 update: returns true, value 5, still one rating and one line in the file",
                updated && r != null && r.getValue() == 5
                && manager.getAllRatings().size() == 1 && countLinesFor(path, 1) == 1);
    }

    // TC-RM-04 (FR-02.3): ratings 0 and 6 are rejected and nothing changes.
    private static void unitInvalidRatings() throws IOException {
        RatingManager manager = new RatingManager(newTempPath(), catalog);
        manager.load();
        manager.rateMovie(1, 4);
        boolean caughtLow = false;
        try {
            manager.rateMovie(1, 0);
        } catch (IllegalArgumentException e) {
            caughtLow = true;
        }
        boolean caughtHigh = false;
        try {
            manager.rateMovie(2, 6);
        } catch (IllegalArgumentException e) {
            caughtHigh = true;
        }
        Rating r = manager.getRating(1);
        check("TC-RM-04 ratings 0 and 6 throw IllegalArgumentException and change nothing",
                caughtLow && caughtHigh && r != null && r.getValue() == 4
                && manager.getRating(2) == null && manager.getAllRatings().size() == 1);
    }

    // TC-RM-05 (FR-02.3): a movie id that isn't in the catalog is rejected and nothing changes.
    private static void unitUnknownMovie() throws IOException {
        String path = newTempPath();
        RatingManager manager = new RatingManager(path, catalog);
        manager.load();
        boolean caught = false;
        try {
            manager.rateMovie(999, 3);
        } catch (IllegalArgumentException e) {
            caught = true;
        }
        check("TC-RM-05 unknown movie id 999 throws IllegalArgumentException and changes nothing",
                caught && manager.isEmpty() && !new File(path).exists());
    }

    // TC-RM-06 (FR-02.6): ratings saved in one session are loaded in the next.
    private static void unitPersistenceAfterRestart() throws IOException {
        String path = newTempPath();
        RatingManager first = new RatingManager(path, catalog);
        first.load();
        first.rateMovie(2, 5);
        first.rateMovie(3, 2);
        RatingManager second = new RatingManager(path, catalog);   // simulates a restart
        second.load();
        Rating r2 = second.getRating(2);
        Rating r3 = second.getRating(3);
        check("TC-RM-06 ratings survive a restart (same values after reloading)",
                r2 != null && r2.getValue() == 5 && r3 != null && r3.getValue() == 2
                && second.getAllRatings().size() == 2 && second.getSkippedLines() == 0);
    }

    // TC-RM-07 (FR-02.6): the first rating creates the file, with the header line.
    private static void unitFileCreatedOnFirstRating() throws IOException {
        String path = newTempPath();
        RatingManager manager = new RatingManager(path, catalog);
        manager.load();
        manager.rateMovie(1, 5);
        check("TC-RM-07 first rating creates the file with the header",
                new File(path).exists() && readFile(path).startsWith(RatingManager.HEADER));
    }

    // TC-RM-08 (FR-02.6, NFR-03, regression test for BUG-01): if saving fails, the
    // ratings in memory stay exactly as they were.
    private static void unitFailedSaveChangesNothing() throws IOException {
        String path = newTempPath();
        RatingManager manager = new RatingManager(path, catalog);
        manager.load();
        manager.rateMovie(1, 4);
        File file = new File(path);
        file.setReadOnly();
        boolean caughtNew = false;
        try {
            manager.rateMovie(2, 5);   // new rating
        } catch (IOException e) {
            caughtNew = true;
        }
        boolean caughtUpdate = false;
        try {
            manager.rateMovie(1, 1);   // update of an existing rating
        } catch (IOException e) {
            caughtUpdate = true;
        }
        file.setWritable(true);
        Rating r1 = manager.getRating(1);
        check("TC-RM-08 failed save throws IOException and leaves the ratings unchanged (BUG-01)",
                caughtNew && caughtUpdate && manager.getRating(2) == null
                && r1 != null && r1.getValue() == 4 && manager.getAllRatings().size() == 1);
    }

    // TC-RM-09 (FR-01.7): bad lines are skipped and a repeated movie keeps the later line.
    // Uses testing/data/my_ratings_malformed.txt (read only, never saved to).
    private static void unitMalformedLines() throws IOException {
        RatingManager manager = new RatingManager("testing/data/my_ratings_malformed.txt", catalog);
        manager.load();
        Rating r = manager.getRating(3);
        check("TC-RM-09 malformed file: 5 bad lines skipped, movie 3 keeps the later rating (4)",
                manager.getSkippedLines() == 5 && manager.getAllRatings().size() == 1
                && r != null && r.getValue() == 4);
    }

    // ================= Part 3: MovieCatalog & PeerRatings Unit Tests =================

    private static void unitMovieCatalogMalformed() throws IOException {
        MovieCatalog malformedCatalog = new MovieCatalog();
        malformedCatalog.loadFromFile("testing/data/movies_malformed.txt");
        check("TC-MC-01 malformed movies file: size 2, 8 skipped lines, contains id 1 and 9",
                malformedCatalog.size() == 2 && malformedCatalog.getSkippedLines() == 8
                && malformedCatalog.contains(1) && malformedCatalog.contains(9));
    }

    private static void unitMovieCatalogHeaderAndEmpty() throws IOException {
        MovieCatalog headerCatalog = new MovieCatalog();
        headerCatalog.loadFromFile("testing/data/movies_header_only.txt");
        
        MovieCatalog emptyCatalog = new MovieCatalog();
        emptyCatalog.loadFromFile("testing/data/movies_empty.txt");

        check("TC-MC-02 header-only and empty movies files load with size 0 and no exceptions",
                headerCatalog.size() == 0 && emptyCatalog.size() == 0);
    }

    private static void unitMovieCatalogDefault() throws IOException {
        MovieCatalog defaultCatalog = new MovieCatalog();
        defaultCatalog.loadFromFile("data/movies.txt");
        check("TC-MC-03 default movies file: size 100, 0 skipped lines",
                defaultCatalog.size() == 100 && defaultCatalog.getSkippedLines() == 0);
    }

    private static void unitPeerRatingsDefault() throws IOException {
        PeerRatings pr = new PeerRatings("data/ratings.txt", catalog);
        pr.load();
        check("TC-PR-01 default peer ratings file: 21 users loaded, 0 skipped lines",
                pr.getUserIds().size() == 21 && pr.getSkippedLines() == 0);
    }

    private static void unitPeerRatingsMalformed() throws IOException {
        PeerRatings pr = new PeerRatings("testing/data/ratings_malformed.txt", catalog);
        pr.load();
        boolean usersOk = pr.getUserIds().contains(101) && pr.getUserIds().contains(103) && pr.getUserIds().size() == 2;
        boolean skippedOk = pr.getSkippedLines() == 7;
        check("TC-PR-02 malformed peer ratings: users 101 and 103, 7 skipped lines",
                usersOk && skippedOk);
    }

    private static void unitPeerRatingsHeaderAndMissing() throws IOException {
        PeerRatings prHeader = new PeerRatings("testing/data/ratings_header_only.txt", catalog);
        prHeader.load();

        PeerRatings prMissing = new PeerRatings("testing/data/ratings_missing_path_xyz.txt", catalog);
        prMissing.load();

        check("TC-PR-03 header-only and missing peer ratings files load 0 users with no exception",
                prHeader.getUserIds().size() == 0 && prMissing.getUserIds().size() == 0);
    }

    // ----------------- helpers -----------------

    // Runs the whole program with the given ratings file and menu input (one entry per line),
    // and returns everything it printed. The input must end with "0" so the menu exits.
    private static String runProgram(String ratingsPath, String... inputLines) {
        String input = "";
        for (String line : inputLines) {
            input += line + "\n";
        }
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        System.setIn(new ByteArrayInputStream(input.getBytes()));
        System.setOut(new PrintStream(captured));
        try {
            Main.main(new String[] {"data/movies.txt", ratingsPath, "data/ratings.txt"});
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return captured.toString();
    }

    // Copies testing/data/my_ratings_provided.txt (the 8 provided ratings) to a new temp file
    // and returns its path, so the tests don't depend on the current data/my_ratings.txt.
    private static String copyOfDefaultRatings() throws IOException {
        String path = newTempPath();
        BufferedWriter writer = new BufferedWriter(new FileWriter(path));
        try {
            writer.write(readFile("testing/data/my_ratings_provided.txt"));
        } finally {
            writer.close();
        }
        return path;
    }

    // Returns the path of a ratings file in the temp folder that doesn't exist yet.
    private static String newTempPath() {
        return new File(tempDir, "my_ratings_" + System.nanoTime() + ".txt").getPath();
    }

    // Returns the whole file as one string, one "\n" after each line.
    private static String readFile(String path) throws IOException {
        String text = "";
        BufferedReader reader = new BufferedReader(new FileReader(path));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                text += line + "\n";
            }
        } finally {
            reader.close();
        }
        return text;
    }

    // Counts the lines in the file that start with "<movieId>," (0 if the file doesn't exist).
    private static int countLinesFor(String path, int movieId) throws IOException {
        if (!new File(path).exists()) {
            return 0;
        }
        int count = 0;
        for (String line : readFile(path).split("\n")) {
            if (line.startsWith(movieId + ",")) {
                count++;
            }
        }
        return count;
    }

    // Deletes the temp ratings files and their folder once the tests are done.
    private static void deleteTempFiles() {
        File[] files = tempDir.listFiles();
        if (files != null) {
            for (File file : files) {
                file.setWritable(true);
                file.delete();
            }
        }
        tempDir.delete();
    }

    // Records one check and prints PASS or FAIL with its name.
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