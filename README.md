# Movie Recommendation System

**COMPSCI 2ME3 Group Project · Group 6 · Fall 2026**

A command-line Java program that recommends movies. It loads a movie catalog, your own ratings and other users' ratings from three text files, lets you rate movies (every rating is saved straight away), and recommends movies you haven't seen using **collaborative filtering**: it finds users whose ratings are similar to yours and suggests the movies they rated highly. New users, who don't have enough ratings yet, get the most popular movies instead (**cold start**).

The project has two milestones:

- **Milestone 1** (`milestone1/`) followed the waterfall process: requirements and design document, then the first version, which recommended movies by matching genres.
- **Milestone 2** (`milestone2/`) follows an agile process (one Scrum sprint, Dec 1 to Dec 8, 2026). It replaces genre matching with collaborative filtering, adds cold-start handling, fixes bugs found while re-testing Milestone 1, and adds formal testing. **Milestone 2 is the current version.**

| Member | Main responsibility |
| :---- | :---- |
| Elizabeth Canta Ortega | Repository maintainer, `Main`, `ConsoleUI`, integration, README, testing log, reviews and merges pull requests |
| Aryan Gandhi | Data layer: `Movie`, `MovieCatalog`, `Rating`, `RatingManager`, `PeerRating`, `PeerRatings`; FR-02 tests |
| Zhijun (Bernice) Zhang | Recommendations: `RecommendationEngine`, `Recommendation`; collaborative filtering, cold start and their unit tests |

## What you need

- **Java 17 or newer**, as a full JDK (you need `javac`, not just `java`). Check with `javac -version`.
- Nothing else. The program and its tests only use the Java standard library.

## How to compile and run

Run every command from the **`milestone2`** folder, so the program can find the `data/` folder:

```bash
cd milestone2

# Compile (creates the .class files in milestone2/out/)
javac -d out src/*.java

# Run with the default data files: data/movies.txt, data/my_ratings.txt and data/ratings.txt
java -cp out Main

# Or run with your own data files (each argument is optional, in this order)
java -cp out Main path/to/movies.txt path/to/my_ratings.txt path/to/ratings.txt
```

These commands work the same in a macOS/Linux terminal and in Windows PowerShell or Command Prompt.

> **Tip for testing:** rating a movie changes `data/my_ratings.txt`. To try things out without touching the real file, give a different ratings path, e.g. `java -cp out Main data/movies.txt test_ratings.txt`. The file is created when you rate your first movie.

The Milestone 1 version still runs the same way from the `milestone1` folder (`javac -d out src/*.java`, then `java -cp out Main`), but it uses the old genre-based recommendations.

## Using the program

The program shows a menu and waits for a number:

```
Menu:
1. List all movies
2. Rate a movie
3. View my ratings
4. Get recommendations
0. Exit
Enter your choice: 4
Recommendations:
The Shawshank Redemption: 5.0 (2 similar users rated it 4+)
The Lord of the Rings: The Return of the King: 5.0 (4 similar users rated it 4+)
...
```

| Option | What it does |
| :---- | :---- |
| **1. List all movies** | Shows every movie as `ID: title`, so you can find the ID of the one you want to rate. |
| **2. Rate a movie** | Asks for a movie ID and a rating from 1 to 5. Rating a movie again replaces the old rating. |
| **3. View my ratings** | Shows the movies you have rated and your rating for each. |
| **4. Get recommendations** | Shows up to 10 movies you haven't rated, best first. The score (one decimal) is the rating that similar users gave the movie, weighted by how similar they are to you, followed by how many of those similar users rated it 4 or 5. If personal recommendations aren't possible yet, it shows the most popular movies instead, under the note `Popular picks, not personal recommendations (scores are average ratings):`. |
| **0. Exit** | Closes the program. Your ratings are already saved. |

If you type something that isn't a number, or a movie ID that doesn't exist, or a rating outside 1 to 5, the program tells you what was wrong and nothing is changed.

## How recommendations work

1. **Find similar users.** For every user in `ratings.txt` who rated **at least 2** of the same movies as you, the program computes the cosine similarity between your ratings and theirs on those shared movies (1.0 means identical taste).
2. **Keep the 10 most similar users.**
3. **Score each movie you haven't rated** that those users rated: the average of their ratings, weighted by how similar each user is to you.
4. **Keep only movies scoring 4 or more** (movies similar users rated highly), sorted by score, then by average rating, then by number of ratings.
5. **Cold start:** the program shows the most popular movies you haven't rated (highest average rating, then most ratings) when you have **fewer than 3 ratings**, when there is **no peer data**, when **no user is similar** enough, or when **no movie scores 4 or more**.

## Running the tests

The automated tests are plain Java programs (no extra libraries). Each one creates its own data files in a temporary folder, so the real files in `data/` are never changed. Run them from the `milestone2` folder:

```bash
# Collaborative filtering and cold start (unit tests)
javac -d out src/*.java testing/RecommendationEngineTest.java
java -cp out RecommendationEngineTest

# Rating with persistence (system tests through the menu, and RatingManager unit tests)
javac -d out src/*.java testing/RatingSystemTest.java
java -cp out RatingSystemTest
```

Each test prints `PASS` or `FAIL`, followed by a summary line such as `Result -> Passed: 24 | Failed: 0`. The read-only-file tests in `RatingSystemTest` must be run as a normal user (an administrator account can write to read-only files).

The `Warning: skipping line ...` messages in the output come from the malformed test files and are expected. The tests start from their own copy of the provided ratings (`testing/data/my_ratings_provided.txt`), so they pass even if you have rated movies in the program. Rating movies does change `data/my_ratings.txt`; to get the original ratings back, run `git checkout -- data/my_ratings.txt`.

The manual system tests, with their steps, expected and actual results, are recorded in `milestone2/testing/testing_log.pdf`. The data files they use (malformed, empty and specially designed files) are in `milestone2/testing/data/`.

## Folder structure

| Path | What it holds |
| :---- | :---- |
| `README.md` | This file |
| `milestone1/` | Milestone 1 (waterfall): source code, data, `docs/` with the team contract and the requirements and design document |
| `milestone2/` | **Milestone 2 (agile), the current version** |
| `milestone2/src/` | The Java source code (all classes in this folder, with no package) |
| `milestone2/data/` | The data files: `movies.txt` (the catalog), `my_ratings.txt` (your ratings) and `ratings.txt` (other users' ratings) |
| `milestone2/docs/` | Agile documents: initial and final product backlogs and sprint backlogs |
| `milestone2/testing/` | Automated test programs, `testing_log.pdf`, and `data/` with the test data files |
| `milestone2/out/` | Compiled `.class` files, created by `javac` (not committed to Git) |

### How the code is organized

The code follows the **layered architecture** from Section 8 of the design document. Each layer only uses the layer below it, so changing the user interface never affects the data or recommendation code.

| Layer | Class | What it does | Requirements |
| :---- | :---- | :---- | :---- |
| Start-up | `Main` | Reads the file paths, loads the three files and starts the menu | FR-01 |
| User interface | `ConsoleUI` | Shows the menu, checks that input is a number, and prints results and errors. The only class that reads input | FR-02, FR-03 |
| Logic | `RecommendationEngine` | Finds similar users, scores and ranks unrated movies, and falls back to popular movies (cold start). Prints nothing | FR-03, FR-OPT-01 |
| Data | `MovieCatalog` | Reads and checks `movies.txt`, skipping bad lines | FR-01 |
| Data | `RatingManager` | Reads, checks, adds, updates and saves your ratings | FR-01, FR-02 |
| Data | `PeerRatings` | Reads and checks `ratings.txt` (other users' ratings) and answers lookups for the engine | FR-01, FR-03 |
| Data | `Movie`, `Rating`, `PeerRating`, `Recommendation` | Each holds one movie, one of your ratings, one peer rating, or one recommendation | FR-01 to FR-03 |

## Data file formats

All three files are plain text with comma-separated values. The **first line is always a header**, and blank lines are ignored.

### `movies.txt`: the movie catalog

```
movie_id,title,director,year,genres,avg_rating,num_ratings
3,The Dark Knight,Christopher Nolan,2008,Action;Crime;Drama,4.7,3421
```

| Field | Type | Rule |
| :---- | :---- | :---- |
| `movie_id` | whole number | Positive and unique |
| `title` | text | Not empty, no commas |
| `director` | text | Not empty, no commas |
| `year` | whole number | Release year |
| `genres` | text | One or more genres separated by `;` |
| `avg_rating` | decimal | Average community rating, from 0.0 to 5.0 |
| `num_ratings` | whole number | Number of community ratings, 0 or more |

### `my_ratings.txt`: your ratings

```
movie_id,rating,timestamp
3,5,2024-10-15
```

| Field | Type | Rule |
| :---- | :---- | :---- |
| `movie_id` | whole number | Must be a movie in `movies.txt` |
| `rating` | whole number | From 1 to 5 |
| `timestamp` | date | `YYYY-MM-DD`, and a real date |

The program keeps at most one line per movie and rewrites the whole file after every change.

### `ratings.txt`: other users' ratings

```
user_id,movie_id,rating,timestamp
101,3,5,2024-04-04
```

| Field | Type | Rule |
| :---- | :---- | :---- |
| `user_id` | whole number | The other user's ID |
| `movie_id` | whole number | Must be a movie in `movies.txt` |
| `rating` | whole number | From 1 to 5 |
| `timestamp` | text | Date of the rating |

The provided file has 415 ratings from 21 users. The program only reads this file; it never changes it.

### What happens with problem files

| Situation | What the program does |
| :---- | :---- |
| `movies.txt` is missing | Prints `Error: movie file not found: <path>` and stops |
| `my_ratings.txt` is missing | Starts with no ratings (a new user) and creates the file when you rate your first movie |
| `ratings.txt` is missing or has no valid lines | Prints `Warning: no peer ratings loaded from <path> - option 4 will show popular movies only.` and keeps running |
| A line breaks one of the rules above | Prints `Warning: skipping line <n> of <file>: <reason>`, skips that line, and keeps loading the rest |
| The same movie is rated twice in `my_ratings.txt` | Keeps the later line and prints a warning |
| The same user rates the same movie twice in `ratings.txt` | Keeps the first line and prints a warning |
| `my_ratings.txt` can't be saved (e.g. it is read-only) | Prints `Error: could not save ratings (...)`, keeps running, and leaves your ratings unchanged |

## Known limitations

- **Similarity scores are almost always high.** Cosine similarity on ratings from 1 to 5 is always positive, so even users with opposite taste count as somewhat similar, and with the provided data most similar users score above 0.9. A better measure (Pearson correlation, which subtracts each user's average rating first) would fix this.
- **Many recommendations score 5.0.** Many movies were rated by only one of the similar users, so their score is just that user's rating. The ties are then ordered by average rating.

There are no known open bugs. The bugs found during Milestone 2 testing (BUG-01 to BUG-04) were fixed; the testing log shows each one with its retest.

## Team workflow

These steps follow our Team Contract (Rules 4 to 6).

1. **Never push directly to `main`.** Every change goes through a branch and a pull request.
2. **Start each task on a fresh branch named after its backlog item:**
   ```bash
   git checkout main
   git pull
   git checkout -b PBI-<number>      # e.g. PBI-6
   ```
3. **Commit and push at least once on every day you have an open coding task.** Start the commit message with the backlog item ID:
   ```bash
   git add <the files you changed>   # avoid "git add ." so test files don't sneak in
   git commit -m "PBI_6: undo rating change when saving fails"
   git push -u origin PBI-<number>
   ```
4. **Open a pull request into `main`** with the backlog item ID in the title. In the description, paste the console output of a run (including one error case), and confirm it meets the Definition of Done: it compiles with the commands above, keeps the agreed class and method names, comments every class and public method, handles the error cases in the design document, and has its tests written and run.
5. **Review:** Elizabeth reviews pull requests within 24 hours; her own pull requests are reviewed by another member. A pull request is merged only after approval.

Class names and public method signatures are agreed in the group chat before they change (Rule 6), since other people's code depends on them.
