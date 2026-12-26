import java.time.LocalDate;

// One rating the user gave (one line of my_ratings.txt).
// A rating never changes; updating one means RatingManager replaces it with a new Rating.
//
// Requirements: FR-02 (rating with persistence). Owner: Aryan
public class Rating {

    private final int movieId;
    private final int value;
    private final LocalDate date;

    // RatingManager checks the ID and the 1-5 range before creating a Rating.
    public Rating(int movieId, int value, LocalDate date) {
        this.movieId = movieId;
        this.value = value;
        this.date = date;
    }

    // Returns the ID of the rated movie.
    public int getMovieId() {
        return movieId;
    }

    // Returns the rating (1-5).
    public int getValue() {
        return value;
    }

    // Returns the date the rating was given.
    public LocalDate getDate() {
        return date;
    }

    // Returns this rating as a line of my_ratings.txt, e.g. "3,5,2024-10-15".
    public String toCsvLine() {
        // LocalDate.toString() already uses the YYYY-MM-DD format.
        return movieId + "," + value + "," + date.toString();
    }
}
