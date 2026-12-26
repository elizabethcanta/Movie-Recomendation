// Represents a single peer rating entry
public class PeerRating {
    private int userId;
    private int movieId;
    private int rating;
    private String timestamp;

    // Constructor for PeerRating
    public PeerRating(int userId, int movieId, int rating, String timestamp) {
        this.userId = userId;
        this.movieId = movieId;
        this.rating = rating;
        this.timestamp = timestamp;
    }

    // Returns the user ID
    public int getUserId() {
        return userId;
    }

    // Returns the movie ID
    public int getMovieId() {
        return movieId;
    }

    // Returns the rating value
    public int getRating() {
        return rating;
    }

    // Returns the timestamp string
    public String getTimestamp() {
        return timestamp;
    }
}