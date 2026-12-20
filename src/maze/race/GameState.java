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

import maze.Cell;
import maze.Maze;
import maze.PathFinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Rules of the game, no Swing. One to four players share one maze and move in turns: a legal move
 * uses the turn and passes it to the next player who has not finished yet; a blocked move changes
 * nothing, so the same player tries again. With one player the class behaves exactly like the
 * original single-player game.
 */
public final class GameState {
    public static final int MAX_PLAYERS = 4;

    private final Maze maze;
    private final PathFinder finder;
    private final Difficulty difficulty;
    private final int count;
    private final Cell[] position;
    private final int[] moves;
    private final int[] hints;
    private final int[] rebuilds;
    private final int[] place;        // 0 = still playing, 1 = first home, ...
    private int finished;
    private int current;
    private int lastMover;
    private int totalMoves;
    private int par;
    private final boolean dice;       // dice mode: roll first, then walk exactly that many steps
    private int remaining;            // steps left of the current roll
    private int[] lastRoll = new int[0];
    private boolean bonus;            // the current roll was a double six (hard level): roll again afterwards

    public GameState(Maze maze, PathFinder finder) {
        this(maze, finder, 1, Difficulty.DEFAULT);
    }

    public GameState(Maze maze, PathFinder finder, int players, Difficulty difficulty) {
        this(maze, finder, players, difficulty, false);
    }

    /** @param dice true: every turn starts with a roll and the roll decides how many steps to walk */
    public GameState(Maze maze, PathFinder finder, int players, Difficulty difficulty, boolean dice) {
        this.dice = dice;
        if (players < 1 || players > MAX_PLAYERS) {
            throw new IllegalArgumentException("Players must be between 1 and " + MAX_PLAYERS + ".");
        }
        this.maze = maze;
        this.finder = finder;
        this.difficulty = difficulty;
        this.count = players;
        position = new Cell[players];
        moves = new int[players];
        hints = new int[players];
        rebuilds = new int[players];
        place = new int[players];
        reset();
    }

    public Maze maze() { return maze; }
    public boolean dice() { return dice; }
    /** Dice used per roll: two on the hard level, otherwise one. */
    public int diceCount() { return difficulty == Difficulty.HARD ? 2 : 1; }
    /** Steps the current player still has to walk from the latest roll. */
    public int remaining() { return remaining; }
    /** Dice of the latest roll (empty before the first roll). */
    public int[] lastRoll() { return lastRoll.clone(); }
    /** True when the current roll is a double six that earns another turn. */
    public boolean bonusRoll() { return bonus; }
    /** Dice mode only: the current player has to roll before moving. */
    public boolean awaitingRoll() { return dice && !won() && remaining == 0; }
    /** Re Build is a whole-turn action: in dice mode only before rolling. */
    public boolean canRebuild() { return !won() && (!dice || remaining == 0); }
    public Difficulty difficulty() { return difficulty; }
    public int playerCount() { return count; }

    /** Index (0-based) of the player whose turn it is; after the last finish, the last player home. */
    public int current() { return current; }
    /** Index of the player who made the latest legal move. */
    public int lastMover() { return lastMover; }

    /** Position and move count of the player whose turn it is. */
    public Cell player() { return position[current]; }
    public int moves() { return moves[current]; }

    public Cell player(int i) { return position[i]; }
    public int moves(int i) { return moves[i]; }
    public int hints(int i) { return hints[i]; }
    public int rebuilds(int i) { return rebuilds[i]; }
    public int totalMoves() { return totalMoves; }
    /** Length of the shortest route when the game (re)started. */
    public int par() { return par; }

    public boolean finished(int i) { return place[i] > 0; }
    /** 1 for the first player home, 2 for the second ...; 0 while still playing. */
    public int place(int i) { return place[i]; }
    /** True when every player has reached the exit (for one player: that player has). */
    public boolean won() { return finished == count; }

    /** Score of a finished player, 0 while still playing. */
    public int score(int i) {
        if (place[i] == 0) return 0;
        return Scoring.score(difficulty, moves[i], par, hints[i], rebuilds[i], place[i], count);
    }

    /** Finished players, best score first (ties: whoever got home first). */
    public List<Integer> ranking() {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < count; i++) if (place[i] > 0) order.add(i);
        order.sort((a, b) -> score(a) != score(b) ? Integer.compare(score(b), score(a))
                : Integer.compare(place[a], place[b]));
        return order;
    }

    public void reset() {
        maze.restore();
        Arrays.fill(position, maze.start());
        Arrays.fill(moves, 0);
        Arrays.fill(hints, 0);
        Arrays.fill(rebuilds, 0);
        Arrays.fill(place, 0);
        finished = 0;
        current = 0;
        lastMover = 0;
        totalMoves = 0;
        remaining = 0;
        lastRoll = new int[0];
        bonus = false;
        List<Cell> route = finder.path(maze, maze.start(), maze.exit());
        par = route.isEmpty() ? 0 : route.size() - 1;
    }

    /**
     * Return true only when the move is applied. A move is applied when the game is still active
     * and the destination is a legal neighbour of the player whose turn it is; it updates that
     * player's position, adds exactly one move and passes the turn. Walls, boundaries, diagonal
     * or longer jumps and any attempt after the game is over leave the state unchanged.
     */
    public boolean move(int dr, int dc) {
        if (won() || awaitingRoll()) return false;
        Cell target = position[current].offset(dr, dc);
        if (!maze.neighbours(position[current]).contains(target)) return false;
        position[current] = target;
        moves[current]++;
        totalMoves++;
        lastMover = current;
        if (target.equals(maze.exit())) {
            place[current] = ++finished;
            advance(); // steps that are left over are forfeited
        } else if (!dice) {
            advance();
        } else if (--remaining == 0) {
            if (bonus) bonus = false; // double six: the same player rolls again
            else advance();
        }
        return true;
    }

    /** Rolls the dice for the current player (dice mode, before moving). Returns the dice, or empty if not allowed. */
    public int[] roll(Random random) {
        if (!awaitingRoll()) return new int[0];
        int[] values = new int[diceCount()];
        for (int i = 0; i < values.length; i++) values[i] = 1 + random.nextInt(6);
        return applyRoll(values);
    }

    /** Same as {@link #roll(Random)} with chosen dice (for the checks). */
    int[] applyRoll(int... values) {
        if (!awaitingRoll()) return new int[0];
        lastRoll = values.clone();
        int total = 0;
        for (int v : values) total += v;
        remaining = total;
        bonus = values.length == 2 && total == 12;
        return lastRoll.clone();
    }

    /** Shortest route from the current player's position; does not change position or moves. */
    public List<Cell> route() { return finder.path(maze, position[current], maze.exit()); }

    /** Charges the current player for a hint (the hint itself is {@link #route()}). */
    public void useHint() {
        if (!won()) hints[current]++;
    }

    /**
     * Player-triggered "Re Build": moves some walls, charges the current player and passes the
     * turn. Players stay on floor and can always still reach the exit. Returns the changed cells.
     */
    public Set<Cell> rebuild(Random random) {
        if (!canRebuild()) return Set.of();
        rebuilds[current]++;
        Set<Cell> changed = shiftWalls(random);
        advance();
        return changed;
    }

    /** Moves walls without charging anyone (used for the automatic shifts of the hard level). */
    public Set<Cell> shiftWalls(Random random) {
        return MazeRebuilder.rebuild(maze, Arrays.asList(position), difficulty.rebuildSwaps(), random);
    }

    /** True right after a move that makes the total move count reach the level's shift interval. */
    public boolean autoShiftDue() {
        int every = difficulty.autoShiftEvery();
        return every > 0 && !won() && totalMoves > 0 && totalMoves % every == 0;
    }

    /** Passes the turn to the next player who has not finished; stays put when nobody is left. */
    private void advance() {
        remaining = 0;
        bonus = false;
        for (int k = 1; k <= count; k++) {
            int next = (current + k) % count;
            if (place[next] == 0) {
                current = next;
                return;
            }
        }
    }
}
