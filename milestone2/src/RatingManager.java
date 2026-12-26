import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

// Loads, checks, updates, and immediately saves user ratings in my_ratings.txt (creating the file if new, skipping bad lines, and replacing repeat ratings).
// Requirements: FR-01 (reading my_ratings.txt), FR-02. Owner: Aryan
public class RatingManager {

    // Allowed rating range.
    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    // First line of my_ratings.txt.
    public static final String HEADER = "movie_id,rating,timestamp";

    // A valid line has exactly this many comma-separated fields.
    public static final int EXPECTED_FIELDS = 3;

    private final String filePath;
    private final MovieCatalog catalog;

    // The user's ratings, at most one per movie (rateMovie replaces instead of adding).
    private final ArrayList<Rating> ratings = new ArrayList<>();

    // How many bad lines the last load skipped (handy for testing in M2).
    private int skippedLines = 0;

    // The catalog is used to check that rated movie IDs actually exist.
    public RatingManager(String filePath, MovieCatalog catalog) {
        this.filePath = filePath;
        this.catalog = catalog;
    }

    // Reads my_ratings.txt if it exists. A missing file is not an error.
    public void load() throws IOException {
        ratings.clear();
        skippedLines = 0;

        BufferedReader reader;
        try {
            reader = new BufferedReader(new FileReader(filePath));
        } catch (FileNotFoundException e) {
            return;
        }

        try {
            reader.readLine();
            String line;
            int lineNumber = 1;

            while ((line = reader.readLine()) != null) {
                lineNumber++;

                if (line.trim().isEmpty()) {
                    continue;
                }

                // parseLine reports every problem (including a bad date) as an IllegalArgumentException with a clear reason.
                try {
                    Rating rating = parseLine(line);
                    int existing = indexOf(rating.getMovieId());
                    if (existing == -1) {
                        ratings.add(rating);
                    } else {
                        System.out.println("Warning: line " + lineNumber + " of " + filePath + " rates movie "
                                + rating.getMovieId() + " again; keeping this newer rating.");
                        ratings.set(existing, rating);
                    }
                } catch (IllegalArgumentException e) {
                    System.out.println("Warning: skipping line " + lineNumber + " of " + filePath + ": " + e.getMessage());
                    skippedLines++;
                }
            }
        } finally {
            reader.close();
        }
    }

    // Turns one line of my_ratings.txt into a Rating, or throws an exception explaining what is wrong with the line.
    private Rating parseLine(String line) {
        String[] fields = line.split(",", -1);

        if (fields.length != EXPECTED_FIELDS) {
            throw new IllegalArgumentException("Expected " + EXPECTED_FIELDS + " fields, but found " + fields.length);
        }

        String idStr = fields[0].trim();
        String ratingStr = fields[1].trim();

        int movieId;
        try {
            movieId = Integer.parseInt(idStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid movie id: " + idStr);
        }

        int value;
        try {
            value = Integer.parseInt(ratingStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid rating: " + ratingStr);
        }

        validate(movieId, value);

        String dateStr = fields[2].trim();
        LocalDate date;
        try {
            date = LocalDate.parse(dateStr);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date (expected YYYY-MM-DD): " + dateStr);
        }
        return new Rating(movieId, value, date);
    }

    // Throws IllegalArgumentException if the movie isn't in the catalog or the rating isn't 1-5 (used when loading or rating).
    private void validate(int movieId, int ratingValue) {
        if (!catalog.contains(movieId)) {
            throw new IllegalArgumentException("No movie with id " + movieId);
        }
        if (ratingValue < MIN_RATING || ratingValue > MAX_RATING) {
            throw new IllegalArgumentException("Rating must be between " + MIN_RATING + " and " + MAX_RATING
                    + ", but was " + ratingValue);
        }
    }

    // Adds or replaces today's rating and saves it (returning true if updated), keeping old ratings unchanged if saving fails (NFR-03).
    public boolean rateMovie(int movieId, int ratingValue) throws IOException {
        validate(movieId, ratingValue);

        Rating newRating = new Rating(movieId, ratingValue, LocalDate.now());
        int existing = indexOf(movieId);
        boolean updated = existing != -1;
        Rating oldRating = updated ? ratings.get(existing) : null;

        if (updated) {
            ratings.set(existing, newRating);
        } else {
            ratings.add(newRating);
        }

        try {
            save();
        } catch (IOException e) {
            if (updated) {
                ratings.set(existing, oldRating);
            } else {
                ratings.remove(ratings.size() - 1);
            }
            throw e;
        }
        return updated;
    }

    // Rewrites my_ratings.txt with a header and each rating, creating the file if missing.
    private void save() throws IOException {
        BufferedWriter writer = new BufferedWriter(new FileWriter(filePath));
        try {
            writer.write(HEADER);
            writer.newLine();
            for (Rating rating : ratings) {
                writer.write(rating.toCsvLine());
                writer.newLine();
            }
        } finally {
            writer.close();
        }
    }

    // Returns the position of this movie's rating in the list, or -1 if it isn't rated.
    private int indexOf(int movieId) {
        for (int i = 0; i < ratings.size(); i++) {
            if (ratings.get(i).getMovieId() == movieId) {
                return i;
            }
        }
        return -1;
    }

    // Returns the user's rating for this movie, or null if they haven't rated it.
    public Rating getRating(int movieId) {
        int i = indexOf(movieId);
        if (i == -1) {
            return null;
        }
        return ratings.get(i);
    }

    // Returns true if the user has rated this movie.
    public boolean hasRated(int movieId) {
        return indexOf(movieId) != -1;
    }

    // Returns a copy of all the user's ratings, so callers can't change the list.
    public List<Rating> getAllRatings() {
        return new ArrayList<>(ratings);
    }

    // Returns true if the user hasn't rated anything yet.
    public boolean isEmpty() {
        return ratings.isEmpty();
    }

    // Returns how many bad lines the last load skipped.
    public int getSkippedLines() {
        return skippedLines;
    }
}
