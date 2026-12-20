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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Moves walls while the game is running ("Re Build"). One swap opens a wall that touches the
 * floor and closes a different floor cell, so the number of walls stays the same but the routes
 * change. A floor cell is only closed when no cell that could reach the exit loses that ability,
 * therefore a maze that was solvable from every floor cell stays solvable from every floor cell.
 * Entrance, exit and the squares players stand on are never changed.
 */
public final class MazeRebuilder {
    private MazeRebuilder() { }

    /**
     * @param occupied squares that must stay floor (the players' positions)
     * @param swaps    how many open/close pairs to try
     * @return the cells whose state differs from before the call (possibly empty)
     */
    public static Set<Cell> rebuild(Maze maze, Collection<Cell> occupied, int swaps, Random random) {
        Set<Cell> changed = new HashSet<>();
        boolean solidBorder = hasSolidBorder(maze);
        for (int i = 0; i < swaps; i++) {
            Cell opened = pickWallToOpen(maze, solidBorder, changed, random);
            if (opened == null) break;
            maze.setWall(opened, false);

            Set<Cell> reach = reachable(maze);
            Cell closed = null;
            for (Cell candidate : closeOrder(maze, occupied, opened, changed, random)) {
                if (!maze.setWall(candidate, true)) continue;
                boolean fine = !reach.contains(candidate)
                        || reachable(maze).size() == reach.size() - 1;
                if (fine) {
                    closed = candidate;
                    break;
                }
                maze.setWall(candidate, false); // it would cut something off: undo
            }
            if (closed == null) {
                maze.setWall(opened, true); // nothing could be closed: keep the wall count
            } else {
                flip(changed, opened);
                flip(changed, closed);
            }
        }
        return changed;
    }

    private static void flip(Set<Cell> set, Cell cell) {
        if (!set.add(cell)) set.remove(cell);
    }

    /** All floor cells that can walk to the exit (flood fill from the exit). */
    static Set<Cell> reachable(Maze maze) {
        Set<Cell> seen = new HashSet<>();
        Deque<Cell> queue = new ArrayDeque<>();
        seen.add(maze.exit());
        queue.add(maze.exit());
        while (!queue.isEmpty()) {
            for (Cell next : maze.neighbours(queue.removeFirst())) {
                if (seen.add(next)) queue.addLast(next);
            }
        }
        return seen;
    }

    private static boolean hasSolidBorder(Maze maze) {
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                boolean border = r == 0 || c == 0 || r == maze.height() - 1 || c == maze.width() - 1;
                Cell cell = new Cell(r, c);
                if (border && maze.open(cell) && !cell.equals(maze.start()) && !cell.equals(maze.exit())) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean onBorder(Maze maze, Cell p) {
        return p.row() == 0 || p.col() == 0 || p.row() == maze.height() - 1 || p.col() == maze.width() - 1;
    }

    private static int openNeighbours(Maze maze, Cell p) {
        int n = 0;
        for (int[] d : Maze.DEFAULT_ORDER) if (maze.open(p.offset(d[0], d[1]))) n++;
        return n;
    }

    /** A wall that touches at least one floor cell, preferring walls between two floor cells. */
    private static Cell pickWallToOpen(Maze maze, boolean solidBorder, Set<Cell> changed, Random random) {
        List<Cell> shortcuts = new ArrayList<>();
        List<Cell> nubs = new ArrayList<>();
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                Cell p = new Cell(r, c);
                if (maze.open(p) || changed.contains(p) || (solidBorder && onBorder(maze, p))) continue;
                int n = openNeighbours(maze, p);
                if (n >= 2) shortcuts.add(p);
                else if (n == 1) nubs.add(p);
            }
        }
        List<Cell> pool = shortcuts.isEmpty() ? nubs : shortcuts;
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    /** Floor cells that may be closed, corridor cells first (closing them changes the routes most). */
    private static List<Cell> closeOrder(Maze maze, Collection<Cell> occupied, Cell opened,
                                         Set<Cell> changed, Random random) {
        List<Cell> list = new ArrayList<>();
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                Cell p = new Cell(r, c);
                if (maze.open(p) && !p.equals(opened) && !changed.contains(p) && !occupied.contains(p)
                        && !p.equals(maze.start()) && !p.equals(maze.exit())) {
                    list.add(p);
                }
            }
        }
        java.util.Collections.shuffle(list, random);
        list.sort(java.util.Comparator.comparingInt(p -> {
            int n = openNeighbours(maze, p);
            return n == 2 ? 0 : n >= 3 ? 1 : n == 1 ? 2 : 3;
        }));
        return list;
    }
}
