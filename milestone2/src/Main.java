import java.io.FileNotFoundException;
import java.io.IOException;

// Loads data files, sets up the main parts, and starts the menu (run from milestone2: java -cp out Main [moviesFile myRatingsFile peerRatingsFile]).
// Requirements: FR-01 (loading the data files), FR-03 (peer data). Owner: Elizabeth
public class Main {

    private static final String DEFAULT_MOVIES_FILE = "data/movies.txt";
    private static final String DEFAULT_RATINGS_FILE = "data/my_ratings.txt";
    private static final String DEFAULT_PEER_RATINGS_FILE = "data/ratings.txt";

    // args[0], args[1] and args[2] are optional paths to movies.txt, my_ratings.txt and ratings.txt.
    public static void main(String[] args) {
        String moviesFile = args.length > 0 ? args[0] : DEFAULT_MOVIES_FILE;
        String ratingsFile = args.length > 1 ? args[1] : DEFAULT_RATINGS_FILE;
        String peerRatingsFile = args.length > 2 ? args[2] : DEFAULT_PEER_RATINGS_FILE;

        // Without movie data there is nothing to do, so report the problem and stop (FR-01).
        MovieCatalog catalog = new MovieCatalog();
        try {
            catalog.loadFromFile(moviesFile);
        } catch (FileNotFoundException e) {
            System.out.println("Error: movie file not found: " + moviesFile);
            System.out.println("Run the program from the milestone2 directory, or pass the path as an argument.");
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

        // Other users' ratings for collaborative filtering (FR-03). Without them, option 4 can only show popular movies (FR-OPT-01).
        PeerRatings peerRatings = new PeerRatings(peerRatingsFile, catalog);
        try {
            peerRatings.load();
        } catch (IOException e) {
            System.out.println("Warning: could not read " + peerRatingsFile + ": " + e.getMessage());
        }
        if (peerRatings.getUserIds().isEmpty()) {
            System.out.println("Warning: no peer ratings loaded from " + peerRatingsFile
                    + " - option 4 will show popular movies only.");
        }

        // Connect the components and start the menu.
        RecommendationEngine engine = new RecommendationEngine(catalog, ratingManager, peerRatings);
        new ConsoleUI(catalog, ratingManager, engine).run();
    }
}
