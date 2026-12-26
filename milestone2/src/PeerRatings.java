import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class PeerRatings {

    private final String filePath;
    private final MovieCatalog catalog;
    private final List<PeerRating> ratings = new ArrayList<>();
    private int skippedLines = 0;

    // Constructor taking file path and movie catalog
    public PeerRatings(String filePath, MovieCatalog catalog) {
        this.filePath = filePath;
        this.catalog = catalog;
    }

    // Loads ratings from the file, skipping bad or invalid lines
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

                try {
                    String[] fields = line.split(",", -1);
                    if (fields.length != 4) {
                        throw new IllegalArgumentException("Expected 4 fields, but found " + fields.length);
                    }

                    int userId;
                    try {
                        userId = Integer.parseInt(fields[0].trim());
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Invalid user id: " + fields[0].trim());
                    }

                    int movieId;
                    try {
                        movieId = Integer.parseInt(fields[1].trim());
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Invalid movie id: " + fields[1].trim());
                    }

                    int ratingValue;
                    try {
                        ratingValue = Integer.parseInt(fields[2].trim());
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Invalid rating: " + fields[2].trim());
                    }

                    String timestamp = fields[3].trim();

                    if (ratingValue < 1 || ratingValue > 5) {
                        throw new IllegalArgumentException("Rating must be between 1 and 5, but was " + ratingValue);
                    }

                    // Check if movie exists in catalog using getMovie
                    if (catalog != null && catalog.getMovie(movieId) == null) {
                        throw new IllegalArgumentException("Movie id not found in catalog: " + movieId);
                    }

                    // Check for duplicate ratings from the same user for the same movie using a simple loop
                    boolean duplicate = false;
                    for (int i = 0; i < ratings.size(); i++) {
                        PeerRating pr = ratings.get(i);
                        if (pr.getUserId() == userId && pr.getMovieId() == movieId) {
                            duplicate = true;
                            break;
                        }
                    }
                    // A repeated user/movie pair is reported like any other bad line (the first one is kept).
                    if (duplicate) {
                        throw new IllegalArgumentException("Duplicate rating for user " + userId
                                + " and movie " + movieId);
                    }

                    ratings.add(new PeerRating(userId, movieId, ratingValue, timestamp));

                } catch (IllegalArgumentException e) {
                    System.out.println("Warning: skipping line " + lineNumber + " of " + filePath + ": " + e.getMessage());
                    skippedLines++;
                }
            }
        } finally {
            reader.close();
        }
    }

    // Returns all unique user IDs using a List and standard loops
    public List<Integer> getUserIds() {
        List<Integer> userIds = new ArrayList<>();
        for (int i = 0; i < ratings.size(); i++) {
            int id = ratings.get(i).getUserId();
            boolean exists = false;
            for (int j = 0; j < userIds.size(); j++) {
                if (userIds.get(j) == id) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                userIds.add(id);
            }
        }
        return userIds;
    }

    // Returns rating for a user and movie, or 0 if not rated
    public int getRating(int userId, int movieId) {
        for (int i = 0; i < ratings.size(); i++) {
            PeerRating pr = ratings.get(i);
            if (pr.getUserId() == userId && pr.getMovieId() == movieId) {
                return pr.getRating();
            }
        }
        return 0;
    }

    // Returns the number of skipped lines
    public int getSkippedLines() {
        return skippedLines;
    }

    // --- FOR TESTING PURPOSES ONLY ---
    // public static void main(String[] args) {
    //     System.out.println("--- TESTING PEER RATINGS ---");
    //     String path = "milestone2/data/ratings.txt";
    //     PeerRatings pr = new PeerRatings(path, null);
    //     try {
    //         pr.load();
    //         System.out.println("Result -> Loaded peer users: " + pr.getUserIds().size() + " | Skipped bad lines: " + pr.getSkippedLines());
    //     } catch (IOException e) {
    //         System.out.println("Handled missing file smoothly.");
    //     }
    // }
}