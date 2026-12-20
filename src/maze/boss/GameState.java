/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1
 * 1 - 5026251156 - Bintang Alfa Pramudya (ZOAL7)
 * 2 - 5026251098 - Muhammad Lutfi Aqil Hibatullah (filud)
 * 3 - 5026241169 - Muhammad Fairuz Ahnaf (fairuz-ahnaf)
 */

package maze.boss;

import maze.Cell;
import maze.Maze;
import maze.PathFinder;

import java.util.List;

public final class GameState {
    private final Maze maze;
    private final PathFinder finder;
    private Cell player;
    private int moves;
    private boolean lost;

    public GameState(Maze maze, PathFinder finder) {
        this.maze = maze;
        this.finder = finder;
        reset();
    }

    public Maze maze() { return maze; }
    public Cell player() { return player; }
    public int moves() { return moves; }
    public boolean won() { return player.equals(maze.exit()); }
    public boolean lost() { return lost; }
    public boolean active() { return !won() && !lost; }

    public void lose() {
        if (!won()) lost = true;
    }

    public void reset() {
        player = maze.start();
        moves = 0;
        lost = false;
    }

    /**
     * Return true only when the move is applied. A move is applied when the game
     * is still active and the destination is a legal neighbour of the player;
     * it updates the position and adds exactly one move. Walls, boundaries,
     * diagonal or longer jumps and any attempt after victory leave the state
     * unchanged.
     */
    public boolean move(int dr, int dc) {
        if (!active()) return false;
        Cell target = player.offset(dr, dc);
        if (!maze.neighbours(player).contains(target)) return false;
        player = target;
        moves++;
        return true;
    }

    /** Shortest route from the current position; does not change position or moves. */
    public List<Cell> route() { return finder.path(maze, player, maze.exit()); }
}
