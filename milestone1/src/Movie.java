import java.util.ArrayList;
import java.util.List;

// One movie from the catalog (one valid line of movies.txt).
// A movie never changes after it is created.
//
// Requirements: FR-01 (file parsing). Owner: Aryan
public class Movie {

    private final int id;
    private final String title;
    private final String director;
    private final int year;
    private final List<String> genres;
    private final double avgRating;
    private final int numRatings;

    // MovieCatalog checks every value before creating a Movie.
    public Movie(int id, String title, String director, int year,
                 List<String> genres, double avgRating, int numRatings) {
        this.id = id;
        this.title = title;
        this.director = director;
        this.year = year;
        this.genres = new ArrayList<>(genres); // our own copy, so outside code can't change it
        this.avgRating = avgRating;
        this.numRatings = numRatings;
    }

    // Returns the movie's unique ID.
    public int getId() {
        return id;
    }

    // Returns the title.
    public String getTitle() {
        return title;
    }

    // Returns the director's name.
    public String getDirector() {
        return director;
    }

    // Returns the release year.
    public int getYear() {
        return year;
    }

    // Returns a copy of the genres, so callers can't change the movie's own list.
    public List<String> getGenres() {
        return new ArrayList<>(genres);
    }

    // Returns the average community rating.
    public double getAvgRating() {
        return avgRating;
    }

    // Returns how many community ratings the movie has.
    public int getNumRatings() {
        return numRatings;
    }

    // One-line summary, e.g. "[3] The Dark Knight (2008) - Christopher Nolan | Action, Crime, Drama | 4.7"
    @Override
    public String toString() {
        String genresJoined = String.join(", ", genres);
        return "[" + id + "] " + title + " (" + year + ") - " + director + " | " + genresJoined + " | " + avgRating;
    }
}
