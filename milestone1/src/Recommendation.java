// One recommendation: a movie the user hasn't rated yet, plus how well it
// matches their taste.
//
// Requirements: FR-03. Owner: Bernice
public class Recommendation {

    private final Movie movie;
    private final int score;

    // score is the number of the movie's genres that the user likes.
    public Recommendation(Movie movie, int score) {
        this.movie = movie;
        this.score = score;
    }

    // Returns the recommended movie.
    public Movie getMovie() {
        return movie;
    }

    // Returns the score; a higher score means a better match.
    public int getScore() {
        return score;
    }
}
