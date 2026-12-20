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

import java.util.List;

public interface PathFinder {
    /** Both endpoints are open. Include both endpoints; empty means unreachable. */
    List<Cell> path(Maze maze, Cell from, Cell to);

    /** Same search with the given pressure-door state. */
    default List<Cell> path(Maze maze, Cell from, Cell to, boolean pressureDoorOpen) {
        if (maze.hasPressureGate()) {
            throw new UnsupportedOperationException("This path finder does not support pressure gates.");
        }
        return path(maze, from, to);
    }
}
