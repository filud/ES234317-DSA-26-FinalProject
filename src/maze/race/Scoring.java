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

/**
 * Score of one player who reached the exit. Pure arithmetic, no Swing.
 *
 *   points = max(100, 1000 - 10 x (moves beyond the starting shortest route)
 *                          - 50 x hints - 30 x rebuilds) x difficulty multiplier
 *            + a finishing-place bonus (only with two or more players: 200 / 100 / 50 / 0)
 */
public final class Scoring {
    public static final int BASE = 1000;
    public static final int MOVE_PENALTY = 10;
    public static final int HINT_PENALTY = 50;
    public static final int REBUILD_PENALTY = 30;
    public static final int FLOOR = 100;
    private static final int[] PLACE_BONUS = {200, 100, 50, 0};

    private Scoring() { }

    /**
     * @param par   length of the shortest route when the game started
     * @param place 1 for the first player home, 2 for the second, ... (0 = not finished)
     */
    public static int score(Difficulty difficulty, int moves, int par, int hints, int rebuilds,
                            int place, int players) {
        int raw = BASE - MOVE_PENALTY * Math.max(0, moves - par) - HINT_PENALTY * hints
                - REBUILD_PENALTY * rebuilds;
        int points = (int) Math.round(Math.max(FLOOR, raw) * difficulty.multiplier());
        return points + bonus(place, players);
    }

    public static int bonus(int place, int players) {
        if (players < 2 || place < 1 || place > PLACE_BONUS.length) return 0;
        return PLACE_BONUS[place - 1];
    }

    public static String ordinal(int place) {
        return switch (place) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> place + "th";
        };
    }
}
