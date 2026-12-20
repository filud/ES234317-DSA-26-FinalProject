/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1
 * 1 - 5026251156 - Bintang Alfa Pramudya (ZOAL7)
 * 2 - 5026251098 - Muhammad Lutfi Aqil Hibatullah (filud)
 * 3 - 5026241169 - Muhammad Fairuz Ahnaf (fairuz-ahnaf)
 */

package maze.race;

import maze.Maze;

import java.util.Random;

/**
 * Difficulty levels. DEFAULT is the original hand-made layout; the others generate a fresh maze
 * every game. A level also decides how many walls move when Rebuild is used, whether the walls
 * shift by themselves, and how much the final score is multiplied.
 */
public enum Difficulty {
    //      label      rows cols loops swaps auto multiplier description
    DEFAULT("Default", 0, 0, 0.00, 3, 0, 1.0, "Original layout"),
    EASY("Easy", 9, 15, 0.20, 2, 0, 1.0, "Small, many shortcuts"),
    MEDIUM("Medium", 13, 21, 0.08, 4, 0, 1.5, "Larger, fewer shortcuts"),
    HARD("Hard", 17, 29, 0.02, 6, 12, 2.0, "Big and twisty, walls shift on their own");

    /** The fixed starting layout used by {@link #DEFAULT}. */
    public static final String[] DEFAULT_LAYOUT = {
        "S..#...", ".#.#.#.", "...#.#.", ".#...#E", "......."};

    private final String label;
    private final int rows;
    private final int cols;
    private final double loops;
    private final int swaps;
    private final int autoEvery;
    private final double multiplier;
    private final String description;

    Difficulty(String label, int rows, int cols, double loops, int swaps, int autoEvery,
               double multiplier, String description) {
        this.label = label;
        this.rows = rows;
        this.cols = cols;
        this.loops = loops;
        this.swaps = swaps;
        this.autoEvery = autoEvery;
        this.multiplier = multiplier;
        this.description = description;
    }

    public String label() { return label; }
    public String description() { return description; }
    /** How many walls are moved by one Rebuild (each swap opens one wall and closes one floor cell). */
    public int rebuildSwaps() { return swaps; }
    /** The walls shift by themselves after every this many moves in total; 0 = never. */
    public int autoShiftEvery() { return autoEvery; }
    /** Score multiplier. */
    public double multiplier() { return multiplier; }

    /** A new maze for this level. DEFAULT ignores the random source and always gives the same layout. */
    public Maze createMaze(Random random) {
        if (this == DEFAULT) return new Maze(DEFAULT_LAYOUT);
        return MazeGenerator.generate(rows, cols, loops, random);
    }

    @Override
    public String toString() { return label; }
}
