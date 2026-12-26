import java.io.IOException;
import java.util.List;
import java.util.Scanner;

// The console menu. This is the only class that reads user input: it makes sure
// the input is a number, calls the other components and prints the results.
//
// Requirements: FR-02 (input validation), FR-03 (showing recommendations). Owner: Elizabeth
public class ConsoleUI {

    // Maximum number of recommendations shown at once.
    private static final int RECOMMENDATION_LIMIT = 10;

    private final MovieCatalog catalog;
    private final RatingManager ratingManager;
    private final RecommendationEngine engine;
    private final Scanner scanner = new Scanner(System.in);

    // Takes the components that Main has already created and loaded.
    public ConsoleUI(MovieCatalog catalog, RatingManager ratingManager, RecommendationEngine engine) {
        this.catalog = catalog;
        this.ratingManager = ratingManager;
        this.engine = engine;
    }

    // Shows the menu and handles choices until the user picks 0.
    public void run() {
        while (true) {
            printMenu();
            int choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    handleListMovies();
                    break;
                case 2:
                    handleRateMovie();
                    break;
                case 3:
                    handleViewRatings();
                    break;
                case 4:
                    handleRecommendations();
                    break;
                case 0:
                    System.out.println("Exiting...");
                    return;
                default:
                    System.out.println("Invalid choice. Please try again.");
            }
        }
    }

    private void printMenu() {
        System.out.println("Menu:");
        System.out.println("1. List all movies");
        System.out.println("2. Rate a movie");
        System.out.println("3. View my ratings");
        System.out.println("4. Get recommendations");
        System.out.println("0. Exit");
    }

    // Lists every movie as "id: title" so the user can find the ID to rate.
    private void handleListMovies() {
        System.out.println("Movies in the catalog:");
        for (Movie movie : catalog.getAllMovies()) {
            System.out.println(movie.getId() + ": " + movie.getTitle());
        }
    }

    // Asks for a movie ID and a rating and saves it. RatingManager rejects unknown
    // IDs and ratings outside 1-5; here we just show its error message.
    private void handleRateMovie() {
        int movieId = readInt("Enter the movie ID to rate: ");
        if (!catalog.contains(movieId)) {
            System.out.println("Error: No movie with id " + movieId + ". Choose option 1 to see the movie IDs.");
            return;
        }

        int rating = readInt("Enter your rating (1-5): ");

        try {
            boolean wasUpdated = ratingManager.rateMovie(movieId, rating);
            if (wasUpdated) {
                System.out.println("Rating updated.");
            }
            else {
                System.out.println("Rating added.");
            }
        }
        catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        } 
        catch (IOException e) {
            System.out.println("Error: could not save ratings (" + e.getMessage() + ")");
        }
    }

    // Shows each rated movie's title next to the user's rating.
    private void handleViewRatings() {
        System.out.println("Your ratings:");
        if (ratingManager.isEmpty()) {
            System.out.println("You have not rated any movies yet.");
        }
        else {
            for (Rating r : ratingManager.getAllRatings()) {
                int movieId = r.getMovieId();
                int rating = r.getValue();
                Movie movie = catalog.getMovie(movieId);
                if (movie != null) {
                    System.out.println(movie.getTitle() + ": " + rating);
                }
                else {
                    System.out.println("Unknown movie ID " + movieId + ": " + rating);
                }
            }
        }
    }

    // Shows the top recommendations with their scores (number of matching genres).
    private void handleRecommendations() {
        System.out.println("Recommendations:");
        List<Recommendation> recommendations = engine.getRecommendations(RECOMMENDATION_LIMIT);
        if (recommendations.isEmpty()) {
            System.out.println("No recommendations available.");
        }
        else {
            for (Recommendation r : recommendations) {
                System.out.println(r.getMovie().getTitle() + ": " + r.getScore());
            }
        }
    }

    // Keeps asking with the given prompt until the user types a whole number, then returns it.
    // If the input has ended (for example the user pressed Ctrl-D), there is nothing left to
    // read, so the program exits cleanly instead of crashing (NFR-02).
    private int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!scanner.hasNextLine()) {
                System.out.println();
                System.out.println("No more input. Exiting...");
                System.exit(0);
            }
            String line = scanner.nextLine();
            try {
                return Integer.parseInt(line.trim());
            }
            catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a valid integer.");
            }
        }
    }
}
