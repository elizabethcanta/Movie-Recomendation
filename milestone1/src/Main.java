import java.io.FileNotFoundException;
import java.io.IOException;

// Starts the program: loads both data files, creates the main components and
// hands control to the console menu.
//
// Run from the milestone1 folder:
//   java -cp out Main                              (uses the files in data/)
//   java -cp out Main <moviesFile> <ratingsFile>   (uses your own files)
//
// Owner: Elizabeth
public class Main {

    private static final String DEFAULT_MOVIES_FILE = "data/movies.txt";
    private static final String DEFAULT_RATINGS_FILE = "data/my_ratings.txt";

    // args[0] and args[1] are optional paths to movies.txt and my_ratings.txt.
    public static void main(String[] args) {
        String moviesFile = args.length > 0 ? args[0] : DEFAULT_MOVIES_FILE;
        String ratingsFile = args.length > 1 ? args[1] : DEFAULT_RATINGS_FILE;

        // Without movie data there is nothing to do, so report the problem and stop (FR-01).
        MovieCatalog catalog = new MovieCatalog();
        try {
            catalog.loadFromFile(moviesFile);
        } catch (FileNotFoundException e) {
            System.out.println("Error: movie file not found: " + moviesFile);
            System.out.println("Run the program from the milestone1 directory, or pass the path as an argument.");
            return;
        } catch (IOException e) {
            System.out.println("Error: could not read " + moviesFile + ": " + e.getMessage());
            return;
        }

        // A missing ratings file just means a new user; load() handles that (FR-02).
        RatingManager ratingManager = new RatingManager(ratingsFile, catalog);
        try {
            ratingManager.load();
        } catch (IOException e) {
            System.out.println("Warning: could not read " + ratingsFile + ": " + e.getMessage()
                    + " - starting with no ratings.");
        }

        RecommendationEngine engine = new RecommendationEngine(catalog, ratingManager);
        new ConsoleUI(catalog, ratingManager, engine).run();
    }
}
