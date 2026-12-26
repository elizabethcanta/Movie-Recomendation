import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// Loads the movie catalog from movies.txt and keeps it in memory.
// Bad lines are reported with their line number and skipped, so one broken
// line never stops the rest of the file from loading.
//
// Requirements: FR-01. Owner: Aryan
public class MovieCatalog {

    // A valid line has exactly this many comma-separated fields.
    public static final int EXPECTED_FIELDS = 7;

    // Allowed range for avg_rating.
    public static final double MIN_AVG_RATING = 0.0;
    public static final double MAX_AVG_RATING = 5.0;

    // Every valid movie, in the same order as the file.
    private final ArrayList<Movie> movies = new ArrayList<>();

    // How many bad lines the last load skipped (handy for testing in M2).
    private int skippedLines = 0;

    // Reads movies.txt and keeps every valid movie.
    // If the file doesn't exist, new FileReader throws FileNotFoundException
    // before the try block, and Main shows the error.
    public void loadFromFile(String path) throws IOException {
        movies.clear();
        skippedLines = 0;

        BufferedReader reader = new BufferedReader(new FileReader(path));
        try {
            // The first line is the header, so skip it.
            reader.readLine();
            String line;
            int lineNumber = 1;

            while ((line = reader.readLine()) != null) {
                lineNumber++;

                if (line.trim().isEmpty()) {
                    continue;
                }

                // NumberFormatException is a kind of IllegalArgumentException,
                // so this one catch covers bad numbers too.
                try {
                    Movie m = parseLine(line);
                    movies.add(m);
                } catch (IllegalArgumentException e) {
                    System.out.println("Warning: skipping line " + lineNumber + " of movies.txt: " + e.getMessage());
                    skippedLines++;
                }
            }
        } finally {
            reader.close();
        }
    }

    // Turns one line of movies.txt into a Movie, or throws IllegalArgumentException
    // explaining what is wrong with the line.
    private Movie parseLine(String line) {
        String[] fields = line.split(",", -1);

        if (fields.length != EXPECTED_FIELDS) {
            throw new IllegalArgumentException("Expected " + EXPECTED_FIELDS + " fields, but found " + fields.length);
        }

        String idStr = fields[0].trim();
        String title = fields[1].trim();
        String director = fields[2].trim();
        String yearStr = fields[3].trim();
        String genresStr = fields[4].trim();
        String ratingStr = fields[5].trim();
        String countStr = fields[6].trim();

        if (title.isEmpty()) {
            throw new IllegalArgumentException("Title cannot be empty");
        }

        if (director.isEmpty()) {
            throw new IllegalArgumentException("Director cannot be empty");
        }

        int id;
        try {
            id = Integer.parseInt(idStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid movie id: " + idStr);
        }

        if (id <= 0) {
            throw new IllegalArgumentException("Movie id must be positive: " + id);
        }

        if (contains(id)) {
            throw new IllegalArgumentException("Duplicate movie id: " + id);
        }

        int year;
        try {
            year = Integer.parseInt(yearStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid year: " + yearStr);
        }

        double avgRating;
        try {
            avgRating = Double.parseDouble(ratingStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid average rating: " + ratingStr);
        }

        if (avgRating < MIN_AVG_RATING || avgRating > MAX_AVG_RATING) {
            throw new IllegalArgumentException("Average rating must be between " + MIN_AVG_RATING
                    + " and " + MAX_AVG_RATING + ": " + avgRating);
        }

        int numRatings;
        try {
            numRatings = Integer.parseInt(countStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number of ratings: " + countStr);
        }

        if (numRatings < 0) {
            throw new IllegalArgumentException("Number of ratings cannot be negative: " + numRatings);
        }

        // Genres are separated by ";". Empty pieces (e.g. from "Drama;") are ignored,
        // but every movie needs at least one genre.
        String[] rawGenres = genresStr.split(";");
        List<String> genreList = new ArrayList<>();
        for (int i = 0; i < rawGenres.length; ++i) {
            String genre = rawGenres[i].trim();
            if (!genre.isEmpty()) {
                genreList.add(genre);
            }
        }

        if (genreList.isEmpty()) {
            throw new IllegalArgumentException("Movie must have at least one genre");
        }

        return new Movie(id, title, director, year, genreList, avgRating, numRatings);
    }

    // Returns the movie with this ID, or null if there isn't one.
    public Movie getMovie(int id) {
        for (Movie m : movies) {
            if (m.getId() == id) {
                return m;
            }
        }
        return null;
    }

    // Returns true if a movie with this ID is in the catalog.
    public boolean contains(int id) {
        return getMovie(id) != null;
    }

    // Returns a copy of every movie in file order, so callers can't change the catalog.
    public List<Movie> getAllMovies() {
        return new ArrayList<>(movies);
    }

    // Returns how many movies were loaded.
    public int size() {
        return movies.size();
    }

    // Returns how many bad lines the last load skipped.
    public int getSkippedLines() {
        return skippedLines;
    }
}
