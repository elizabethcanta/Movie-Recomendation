import java.util.ArrayList;
import java.util.List;

// Recommends unrated movies using collaborative filtering (PBI_3): finds top peers via cosine similarity on shared ratings and scores their movies using a similarity-weighted average.
// Falls back to top popular movies on cold start (FR-OPT-01) when user/peer data is too small or scores are low.
// Requirements: FR-03 (collaborative filtering), FR-OPT-01 (cold start). Owner: Bernice
public class RecommendationEngine {

    // The user needs at least this many ratings before we compare them with peers.
    public static final int MIN_RATINGS = 3;

    // A peer is only compared if they rated at least this many of the same movies as the user.
    public static final int MIN_OVERLAP = 2;

    // K: only the K most similar peers are used to score movies.
    public static final int NUM_SIMILAR_PEERS = 10;

    // Only movies that similar peers rated highly (score of at least 4) are recommended.
    public static final int HIGH_RATING_THRESHOLD = 4;

    // Scores closer than this are treated as equal (avoids tiny decimal rounding differences).
    private static final double EPSILON = 1e-9;

    private final MovieCatalog catalog;
    private final RatingManager ratingManager;
    private final PeerRatings peerRatings; // null means "no peer data"

    // A peer and how similar they are to the user.
    private static class SimilarPeer {
        final int userId;
        final double similarity;

        SimilarPeer(int userId, double similarity) {
            this.userId = userId;
            this.similarity = similarity;
        }
    }

    // Without peer data every user gets the popular movies (same as a missing ratings.txt).
    public RecommendationEngine(MovieCatalog catalog, RatingManager ratingManager) {
        this(catalog, ratingManager, null);
    }

    // Uses the catalog for movie details, the rating manager for the user's ratings and peerRatings for the other users' ratings (null if there is no peer data).
    public RecommendationEngine(MovieCatalog catalog, RatingManager ratingManager, PeerRatings peerRatings) {
        this.catalog = catalog;
        this.ratingManager = ratingManager;
        this.peerRatings = peerRatings;
    }

    // Returns up to limit unrated recommendations (best first, limit > 0), falling back to popular movies on cold start.
    public List<Recommendation> getRecommendations(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be greater than 0 but was " + limit);
        }

        if (hasTooFewRatings()) {
            return popularAsRecommendations(limit);
        }
        List<Recommendation> result = collaborativeRecommendations(limit);
        if (result.isEmpty()) {
            return popularAsRecommendations(limit);
        }
        return result;
    }

    // True if getRecommendations() would show popular movies instead of personal ones, so ConsoleUI knows when to print the "popular picks" note.
    public boolean isColdStart() {
        return hasTooFewRatings() || collaborativeRecommendations(1).isEmpty();
    }

    // // Cosine similarity (0 to 1, 1.0 if identical) on shared ratings, or 0 if fewer than MIN_OVERLAP movies match.
    double calculateSimilarity(int peerId) {
        if (peerRatings == null) {
            return 0;
        }

        if (countSharedMovies(peerId) < MIN_OVERLAP) {
            return 0;
        }

        double dot = 0;
        double userNorm = 0;
        double peerNorm = 0;
        for (Rating userRating : ratingManager.getAllRatings()) {
            int peerValue = peerRatings.getRating(peerId, userRating.getMovieId());
            if (peerValue > 0) { 
                dot += userRating.getValue() * peerValue;
                userNorm += userRating.getValue() * userRating.getValue();
                peerNorm += peerValue * peerValue;
            }
        }

        double denominator = Math.sqrt(userNorm) * Math.sqrt(peerNorm);
        if (denominator == 0) {
            return 0; 
        }
        return dot / denominator;
    }

    // Returns how many movies the user and this peer both rated.
    int countSharedMovies(int peerId) {
        if (peerRatings == null) {
            return 0;
        }
        int shared = 0;
        for (Rating userRating : ratingManager.getAllRatings()) {
            if (peerRatings.getRating(peerId, userRating.getMovieId()) > 0) {
                shared++;
            }
        }
        return shared;
    }

    // Returns the NUM_SIMILAR_PEERS peers with the highest similarity (> 0), best first.
    // Empty if there is no peer data or no peer is similar enough.
    private List<SimilarPeer> findSimilarPeers() {
        List<SimilarPeer> similar = new ArrayList<>();
        if (peerRatings == null) {
            return similar;
        }

        for (int peerId : peerRatings.getUserIds()) {
            double similarity = calculateSimilarity(peerId);
            if (similarity > 0) {
                similar.add(new SimilarPeer(peerId, similarity));
            }
        }
        List<SimilarPeer> sorted = sortPeers(similar);
        return new ArrayList<>(sorted.subList(0, Math.min(NUM_SIMILAR_PEERS, sorted.size())));
    }

    // Returns up to limit personal recommendations, best first. Empty if there are no similar peers or no movie scores at least HIGH_RATING_THRESHOLD.
    private List<Recommendation> collaborativeRecommendations(int limit) {
        List<SimilarPeer> topPeers = findSimilarPeers();
        if (topPeers.isEmpty()) {
            return new ArrayList<>();
        }
        List<Recommendation> candidates = scoreCandidates(topPeers);
        List<Recommendation> sorted = sortRecommendations(candidates);
        return new ArrayList<>(sorted.subList(0, Math.min(limit, sorted.size())));
    }

    // Scores every movie the user hasn't rated and keeps those scoring at least
    // HIGH_RATING_THRESHOLD (unsorted). Movies no similar peer rated score 0 and are dropped.
    private List<Recommendation> scoreCandidates(List<SimilarPeer> topPeers) {
        List<Recommendation> candidates = new ArrayList<>();
        for (Movie movie : unratedMovies()) {
            double score = calculateScore(movie.getId(), topPeers);

            if (score >= HIGH_RATING_THRESHOLD - EPSILON) {
                candidates.add(new Recommendation(movie, score));
            }
        }
        return candidates;
    }

    // Similarity-weighted average of the similar peers' ratings for this movie: sum(sim * rating) / sum(sim), over the peers who rated it. Returns 0 if none did.
    private double calculateScore(int movieId, List<SimilarPeer> topPeers) {
        double weightedSum = 0;
        double similaritySum = 0;
        for (SimilarPeer peer : topPeers) {
            int peerValue = peerRatings.getRating(peer.userId, movieId);
            if (peerValue > 0) {
                weightedSum += peer.similarity * peerValue;
                similaritySum += peer.similarity;
            }
        }
        if (similaritySum == 0) {
            return 0;
        }
        return weightedSum / similaritySum;
    }

    // PBI_16: how many of the similar peers (the ones used for the score) rated this movie at least HIGH_RATING_THRESHOLD. Used by ConsoleUI to explain a recommendation.
    public int countLikingPeers(int movieId) {
        if (peerRatings == null) {
            return 0;
        }
        int count = 0;
        for (SimilarPeer peer : findSimilarPeers()) {
            int peerValue = peerRatings.getRating(peer.userId, movieId);
            if (peerValue >= HIGH_RATING_THRESHOLD) {
                count++;
            }
        }
        return count;
    }

    // The popular movies as Recommendations (score = avg_rating), so both cases can be shown the same way.
    private List<Recommendation> popularAsRecommendations(int limit) {
        List<Recommendation> result = new ArrayList<>();
        for (Movie movie : getPopularMovies(limit)) {
            result.add(new Recommendation(movie, movie.getAvgRating()));
        }
        return result;
    }

    // True if the user hasn't rated enough movies to be compared with peers.
    private boolean hasTooFewRatings() {
        return ratingManager.getAllRatings().size() < MIN_RATINGS;
    }

    // True if a should be listed before b: higher score first, then higher average rating, then more ratings.
    private boolean comesBefore(Recommendation a, Recommendation b) {
        if (a.getScore() > b.getScore() + EPSILON) {
            return true;
        }
        if (a.getScore() < b.getScore() - EPSILON) {
            return false;
        }
        return isMorePopular(a.getMovie(), b.getMovie());
    }

    // Cold-start fallback (FR-OPT-01): returns up to limit unrated popular movies (highest avg_rating, then num_ratings) when ratings or similar peers are missing.
    public List<Movie> getPopularMovies(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be greater than 0 but was " + limit);
        }
        List<Movie> sorted = sortMovies(unratedMovies());
        return new ArrayList<>(sorted.subList(0, Math.min(limit, sorted.size())));
    }

    // Returns every catalog movie the user hasn't rated, in catalog order.
    private List<Movie> unratedMovies() {
        List<Movie> unrated = new ArrayList<>();
        for (Movie movie : catalog.getAllMovies()) {
            if (!ratingManager.hasRated(movie.getId())) {
                unrated.add(movie);
            }
        }
        return unrated;
    }

    // True if a should be listed before b: higher average rating first, then more ratings.
    private boolean isMorePopular(Movie a, Movie b) {
        if (a.getAvgRating() != b.getAvgRating()) {
            return a.getAvgRating() > b.getAvgRating();
        }
        return a.getNumRatings() > b.getNumRatings();
    }

    // True if peer a should be listed before peer b: clearly higher similarity first.
    private boolean isMoreSimilar(SimilarPeer a, SimilarPeer b) {
        return a.similarity > b.similarity + EPSILON;
    }

    // Returns a new list with the peers ordered most similar first (insertion sort: each peer goes just before the first one it beats, ties keep their original order).
    private List<SimilarPeer> sortPeers(List<SimilarPeer> peers) {
        List<SimilarPeer> sorted = new ArrayList<>();
        for (SimilarPeer peer : peers) {
            int position = sorted.size();
            for (int i = 0; i < sorted.size(); i++) {
                if (isMoreSimilar(peer, sorted.get(i))) {
                    position = i;
                    break;
                }
            }
            sorted.add(position, peer);
        }
        return sorted;
    }

    // Returns a new list with the recommendations ordered best first (same insertion sort, using comesBefore: score, then avg_rating, then num_ratings).
    private List<Recommendation> sortRecommendations(List<Recommendation> recommendations) {
        List<Recommendation> sorted = new ArrayList<>();
        for (Recommendation candidate : recommendations) {
            int position = sorted.size();
            for (int i = 0; i < sorted.size(); i++) {
                if (comesBefore(candidate, sorted.get(i))) {
                    position = i;
                    break;
                }
            }
            sorted.add(position, candidate);
        }
        return sorted;
    }

    // Returns a new list with the movies ordered most popular first (same insertion sort, using isMorePopular: avg_rating, then num_ratings).
    private List<Movie> sortMovies(List<Movie> movies) {
        List<Movie> sorted = new ArrayList<>();
        for (Movie movie : movies) {
            int position = sorted.size();
            for (int i = 0; i < sorted.size(); i++) {
                if (isMorePopular(movie, sorted.get(i))) {
                    position = i;
                    break;
                }
            }
            sorted.add(position, movie);
        }
        return sorted;
    }
}