/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1
 * 1 - 5026251156 - Bintang Alfa Pramudya (ZOAL7)
 * 2 - 5026251098 - Muhammad Lutfi Aqil Hibatullah (filud)
 * 3 - 5026241169 - Muhammad Fairuz Ahnaf (fairuz-ahnaf)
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

    private final List<String> rows;      // layout as first supplied (restore and copy start from it)
    private final char[][] grid;          // current layout: walls can be moved while playing (race mode)
    private final int[][] order;
    private final Cell[] starts = new Cell[2];
    private final Cell[] finishes = new Cell[2];
    private Cell pressureButton;
    private Cell companionButton;
    private Cell pressureDoor;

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
        Cell p = null;
        Cell e = null;
        Cell finishOne = null;
        Cell finishTwo = null;
        Cell button = null;
        Cell companion = null;
        Cell door = null;
        for (int r = 0; r < height(); r++) {
            String line = rows.get(r);
            if (line.length() != width() || !line.matches("[.#SEP12BCD]+")) {
                throw new IllegalArgumentException("Check row widths and map symbols.");
            }
            for (int c = 0; c < width(); c++) {
                char symbol = line.charAt(c);
                if (symbol == 'S') {
                    if (s != null) throw new IllegalArgumentException("Multiple starts.");
                    s = new Cell(r, c);
                }
                if (symbol == 'P') {
                    if (p != null) throw new IllegalArgumentException("Multiple player 2 starts.");
                    p = new Cell(r, c);
                }
                if (symbol == 'E') {
                    if (e != null) throw new IllegalArgumentException("Multiple exits.");
                    e = new Cell(r, c);
                }
                if (symbol == '1') {
                    if (finishOne != null) throw new IllegalArgumentException("Multiple player 1 finishes.");
                    finishOne = new Cell(r, c);
                }
                if (symbol == '2') {
                    if (finishTwo != null) throw new IllegalArgumentException("Multiple player 2 finishes.");
                    finishTwo = new Cell(r, c);
                }
                if (symbol == 'B') {
                    if (button != null) throw new IllegalArgumentException("Multiple pressure buttons.");
                    button = new Cell(r, c);
                }
                if (symbol == 'C') {
                    if (companion != null) throw new IllegalArgumentException("Multiple companion buttons.");
                    companion = new Cell(r, c);
                }
                if (symbol == 'D') {
                    if (door != null) throw new IllegalArgumentException("Multiple pressure doors.");
                    door = new Cell(r, c);
                }
            }
        }
        if (s == null) throw new IllegalArgumentException("Require S.");
        starts[0] = s;
        starts[1] = p == null ? s : p;
        if (e != null) {
            if (finishOne != null || finishTwo != null) {
                throw new IllegalArgumentException("Use E or player-specific finishes 1 and 2, not both.");
            }
            finishOne = e;
            finishTwo = e;
        } else if (finishOne == null || finishTwo == null) {
            throw new IllegalArgumentException("Require E or both player finishes 1 and 2.");
        }
        if ((button == null) != (door == null) || (companion != null && button == null)) {
            throw new IllegalArgumentException("Pressure buttons and a door must be supplied together.");
        }
        finishes[0] = finishOne;
        finishes[1] = finishTwo;
        pressureButton = button;
        companionButton = companion;
        pressureDoor = door;
        grid = new char[height()][];
        restore();
    }

    public int height() { return rows.size(); }
    public int width() { return rows.get(0).length(); }
    public Cell start() { return start(1); }
    public Cell start(int playerNumber) {
        if (playerNumber != 1 && playerNumber != 2) {
            throw new IllegalArgumentException("Player number must be 1 or 2.");
        }
        return starts[playerNumber - 1];
    }
    /** Player 1's finish; retained as the destination for existing single-exit pathfinding. */
    public Cell exit() { return finish(1); }
    public Cell finish(int playerNumber) {
        if (playerNumber != 1 && playerNumber != 2) {
            throw new IllegalArgumentException("Player number must be 1 or 2.");
        }
        return finishes[playerNumber - 1];
    }
    public boolean hasPressureGate() { return pressureButton != null; }
    public Cell pressureButton() { return pressureButton; }
    public Cell companionButton() { return companionButton; }
    public Cell pressureDoor() { return pressureDoor; }
    public List<Cell> pressureButtons() {
        if (pressureButton == null) return List.of();
        return companionButton == null ? List.of(pressureButton) : List.of(pressureButton, companionButton);
    }
    public boolean isPressureButton(Cell p) { return p != null && pressureButtons().contains(p); }
    public boolean isPressureDoor(Cell p) { return pressureDoor != null && pressureDoor.equals(p); }

    public boolean open(Cell p) {
        return open(p, false);
    }

    public boolean open(Cell p, boolean pressureDoorOpen) {
        if (!inside(p)) return false;
        if (isPressureDoor(p)) return pressureDoorOpen;
        return grid[p.row()][p.col()] != '#';
    }

    /** True when p lies on the grid (wall or not). */
    public boolean inside(Cell p) {
        return p.row() >= 0 && p.row() < height() && p.col() >= 0 && p.col() < width();
    }

    /**
     * Turns a plain floor cell into a wall (wall = true) or a wall into floor (wall = false).
     * Cells with a special symbol (starts, finishes, switches, door) and cells outside the grid
     * never change. Returns true only if the cell changed.
     */
    public boolean setWall(Cell p, boolean wall) {
        if (!inside(p)) return false;
        char now = grid[p.row()][p.col()];
        if (now != '.' && now != '#') return false;
        char wanted = wall ? '#' : '.';
        if (now == wanted) return false;
        grid[p.row()][p.col()] = wanted;
        return true;
    }

    /** Puts every wall back where it was when the maze was created. */
    public void restore() {
        for (int r = 0; r < height(); r++) grid[r] = rows.get(r).toCharArray();
    }

    /** The current layout, one string per row. */
    public String[] layout() {
        String[] lines = new String[height()];
        for (int r = 0; r < height(); r++) lines[r] = new String(grid[r]);
        return lines;
    }

    /** An independent maze with the original layout and the same neighbour order. */
    public Maze copy() {
        return new Maze(order, rows.toArray(new String[0]));
    }

    public List<Cell> neighbours(Cell p) {
        return neighbours(p, false);
    }

    /**
     * Legal destinations one move from an open cell, in this maze's fixed
     * direction order. A pressure door is excluded unless it is currently open.
     */
    public List<Cell> neighbours(Cell p, boolean pressureDoorOpen) {
        List<Cell> result = new ArrayList<>(4);
        if (!open(p, pressureDoorOpen)) return result;
        for (int[] d : order) {
            Cell q = p.offset(d[0], d[1]);
            if (open(q, pressureDoorOpen)) result.add(q);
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
