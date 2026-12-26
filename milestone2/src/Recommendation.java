// Stores an unrated movie recommendation and its score (similarity-weighted peer average, or average rating for popular fallbacks).
// Requirements: FR-03. Owner: Bernice
public class Recommendation {

    private final Movie movie;
    private final double score;

    // score is the predicted rating (1-5); a higher score means a better match.
    public Recommendation(Movie movie, double score) {
        this.movie = movie;
        this.score = score;
    }

    // Returns the recommended movie.
    public Movie getMovie() {
        return movie;
    }

    // Returns the score; a higher score means a better match.
    public double getScore() {
        return score;
    }
}
