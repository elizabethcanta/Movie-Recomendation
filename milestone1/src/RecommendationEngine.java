import java.util.ArrayList;
import java.util.List;

// Recommends movies based on their genres (content-based filtering).
//
// How it works (same steps as the pseudocode in Section 11.1 of the design document):
//   1. Collect every genre of every movie the user rated 4 or 5.
//   2. Score each movie the user hasn't rated by how many of its genres are in that set.
//   3. Drop movies that score 0.
//   4. Sort by score, then average rating, then number of ratings (highest first).
//   5. Return the top results.
//
// This class doesn't print anything; ConsoleUI shows the results.
//
// Requirements: FR-03 (cold start, FR-OPT-01, comes in M2). Owner: Bernice
public class RecommendationEngine {

    // A rating of 4 or more means the user liked the movie.
    public static final int HIGH_RATING_THRESHOLD = 4;

    private final MovieCatalog catalog;
    private final RatingManager ratingManager;

    // Uses the catalog for movie details and the rating manager for the user's ratings.
    public RecommendationEngine(MovieCatalog catalog, RatingManager ratingManager) {
        this.catalog = catalog;
        this.ratingManager = ratingManager;
    }

    // Returns up to limit recommendations, best match first. The list is empty if
    // the user hasn't rated anything 4 or higher. limit must be greater than 0.
    public List<Recommendation> getRecommendations(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be greater than 0 but was " + limit);
        }

        List<Recommendation> result = new ArrayList<>();
        List<String> preferredGenres = getPreferredGenres();
        if (preferredGenres.isEmpty()) {
            return result;
        }

        for (Movie movie : catalog.getAllMovies()) {
            if (ratingManager.hasRated(movie.getId())) {
                continue;
            }
            int score = calculateScore(movie, preferredGenres);
            if (score > 0) {
                result.add(new Recommendation(movie, score));
            }
        }

        // Insertion sort: put each candidate just before the first one it beats.
        List<Recommendation> sorted = new ArrayList<>();
        for (Recommendation candidate : result) {
            int position = sorted.size();
            for (int i = 0; i < sorted.size(); i++) {
                if (comesBefore(candidate, sorted.get(i))) {
                    position = i;
                    break;
                }
            }
            sorted.add(position, candidate);
        }

        // Keep only the first limit results.
        List<Recommendation> top = new ArrayList<>();
        for (int i = 0; i < sorted.size() && i < limit; i++) {
            top.add(sorted.get(i));
        }
        return top;
    }

    // Returns every genre of every movie the user rated 4 or higher (empty if none).
    List<String> getPreferredGenres() {
        List<String> preferred = new ArrayList<>();
        for (Rating rating : ratingManager.getAllRatings()) {
            if (rating.getValue() >= HIGH_RATING_THRESHOLD) {
                Movie movie = catalog.getMovie(rating.getMovieId());
                if (movie != null) {
                    // Only add genres we don't have yet, so each genre appears once.
                    for (String genre : movie.getGenres()) {
                        if (!preferred.contains(genre)) {
                            preferred.add(genre);
                        }
                    }
                }
            }
        }
        return preferred;
    }

    // Counts how many of the movie's genres the user likes.
    int calculateScore(Movie movie, List<String> preferredGenres) {
        int score = 0;
        for (String genre : movie.getGenres()) {
            if (preferredGenres.contains(genre)) {
                score++;
            }
        }
        return score;
    }

    // True if a should be listed before b: higher score first, then higher
    // average rating, then more ratings.
    private boolean comesBefore(Recommendation a, Recommendation b) {
        if (a.getScore() > b.getScore()) {
            return true;
        }
        if (a.getScore() < b.getScore()) {
            return false;
        }
        if (a.getMovie().getAvgRating() > b.getMovie().getAvgRating()) {
            return true;
        }
        if (a.getMovie().getAvgRating() < b.getMovie().getAvgRating()) {
            return false;
        }
        if (a.getMovie().getNumRatings() > b.getMovie().getNumRatings()) {
            return true;
        }
        return false;
    }

    // Coming in Milestone 2 (FR-OPT-01, cold start): getPopularMovies(int limit) will
    // return the highest-rated movies (by avg_rating, then num_ratings) for users who
    // haven't rated anything 4 or higher yet.
}