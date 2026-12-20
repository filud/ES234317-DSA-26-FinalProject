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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Breadth-first search. All search state (queue and parent map) is local to one
 * call, so one finder can be reused for any number of searches.
 */
public final class BfsFinder implements PathFinder {
    @Override
    public List<Cell> path(Maze maze, Cell from, Cell to) {
        return path(maze, from, to, false);
    }

    @Override
    public List<Cell> path(Maze maze, Cell from, Cell to, boolean pressureDoorOpen) {
        if (!maze.open(from, pressureDoorOpen) || !maze.open(to, pressureDoorOpen)) return List.of();
        if (from.equals(to)) return List.of(from);

        // A cell is discovered exactly when it has an entry in parent.
        // The start is its own parent, so a cycle can never rediscover it.
        Map<Cell, Cell> parent = new HashMap<>();
        Deque<Cell> queue = new ArrayDeque<>();
        parent.put(from, from);
        queue.addLast(from);

        while (!queue.isEmpty()) {
            Cell current = queue.removeFirst();
            if (current.equals(to)) return rebuild(parent, from, to);
            for (Cell next : maze.neighbours(current, pressureDoorOpen)) {
                if (parent.containsKey(next)) continue; // keep the first parent
                parent.put(next, current);              // mark on discovery, not on removal
                queue.addLast(next);
            }
        }
        return List.of(); // frontier exhausted: unreachable
    }

    /** Follows parent links from the target back to the start, then reverses. */
    private static List<Cell> rebuild(Map<Cell, Cell> parent, Cell from, Cell to) {
        List<Cell> route = new ArrayList<>();
        for (Cell at = to; !at.equals(from); at = parent.get(at)) {
            route.add(at);
        }
        route.add(from);
        Collections.reverse(route);
        return route;
    }
}
