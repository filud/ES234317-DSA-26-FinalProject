/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1
 * 1 - 5026251156 - Bintang Alfa Pramudya
 * 2 - 5026251098 - Muhammad Lutfi Aqil Hibatullah
 * 3 - 5026241169 - Muhammad Fairuz Ahnaf
 */

package maze;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class Maze {
    /**
     * Direction order used by {@link #neighbours}: Up, Down, Left, Right
     * (row offset, column offset). The order is fixed per maze. It matters only
     * for ties: when two routes are equally short, the search reports the one
     * through the neighbour that comes first in this order.
     */
    public static final int[][] DEFAULT_ORDER = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    /** Right, Down, Left, Up. Used by the checks to demonstrate the tie-break. */
    public static final int[][] ALTERNATE_ORDER = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};

    private final List<String> rows;
    private final int[][] order;
    private final Cell start;
    private final Cell exit;

    public Maze(String... lines) {
        this(DEFAULT_ORDER, lines);
    }

    /** Same as {@link #Maze(String...)} with a custom neighbour order. */
    public Maze(int[][] order, String... lines) {
        this.order = checkedCopy(order);
        rows = List.of(lines);
        if (rows.isEmpty() || rows.get(0).isEmpty()) {
            throw new IllegalArgumentException("Supply a non-empty map.");
        }
        Cell s = null;
        Cell e = null;
        for (int r = 0; r < height(); r++) {
            String line = rows.get(r);
            if (line.length() != width() || !line.matches("[.#SE]+")) {
                throw new IllegalArgumentException("Check row widths and map symbols.");
            }
            for (int c = 0; c < width(); c++) {
                char symbol = line.charAt(c);
                if (symbol == 'S') {
                    if (s != null) throw new IllegalArgumentException("Multiple starts.");
                    s = new Cell(r, c);
                }
                if (symbol == 'E') {
                    if (e != null) throw new IllegalArgumentException("Multiple exits.");
                    e = new Cell(r, c);
                }
            }
        }
        if (s == null || e == null) throw new IllegalArgumentException("Require S and E.");
        start = s;
        exit = e;
    }

    public int height() { return rows.size(); }
    public int width() { return rows.get(0).length(); }
    public Cell start() { return start; }
    public Cell exit() { return exit; }

    public boolean open(Cell p) {
        return p.row() >= 0 && p.row() < height() && p.col() >= 0 && p.col() < width()
                && rows.get(p.row()).charAt(p.col()) != '#';
    }

    /**
     * Legal destinations one move from an open cell, in this maze's fixed
     * direction order (default: Up, Down, Left, Right). Empty when p is a wall
     * or lies outside the grid.
     */
    public List<Cell> neighbours(Cell p) {
        List<Cell> result = new ArrayList<>(4);
        if (!open(p)) return result;
        for (int[] d : order) {
            Cell q = p.offset(d[0], d[1]);
            if (open(q)) result.add(q);
        }
        return result;
    }

    private static int[][] checkedCopy(int[][] order) {
        if (order == null || order.length != 4) {
            throw new IllegalArgumentException("Order must list exactly four directions.");
        }
        Set<String> seen = new HashSet<>();
        int[][] copy = new int[4][];
        for (int i = 0; i < 4; i++) {
            int[] d = order[i];
            if (d == null || d.length != 2 || Math.abs(d[0]) + Math.abs(d[1]) != 1) {
                throw new IllegalArgumentException("Each direction must be one orthogonal step.");
            }
            if (!seen.add(d[0] + "," + d[1])) {
                throw new IllegalArgumentException("Duplicate direction.");
            }
            copy[i] = d.clone();
        }
        return copy;
    }
}
