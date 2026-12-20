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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * Builds a random maze with the recursive-backtracker (iterative depth-first search). The result
 * is a "perfect" maze: exactly one route between any two floor cells. A share of the inner walls
 * is then removed on purpose to create loops, so a level can offer shortcuts and tie-breaks.
 * S is the top-left floor cell and E the bottom-right one.
 */
public final class MazeGenerator {
    private MazeGenerator() { }

    /**
     * @param rows  odd and at least 5 (walls included)
     * @param cols  odd and at least 5 (walls included)
     * @param loops share (0..1) of the removable inner walls that are opened after carving
     */
    public static Maze generate(int rows, int cols, double loops, Random random) {
        if (rows < 5 || cols < 5 || rows % 2 == 0 || cols % 2 == 0) {
            throw new IllegalArgumentException("Rows and columns must be odd and at least 5.");
        }
        char[][] grid = new char[rows][cols];
        for (char[] line : grid) java.util.Arrays.fill(line, '#');

        // depth-first carving over the odd-numbered cells
        Deque<int[]> stack = new ArrayDeque<>();
        grid[1][1] = '.';
        stack.push(new int[] {1, 1});
        int[][] dirs = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}};
        while (!stack.isEmpty()) {
            int[] at = stack.peek();
            List<int[]> options = new ArrayList<>(4);
            for (int[] d : dirs) {
                int r = at[0] + d[0];
                int c = at[1] + d[1];
                if (r > 0 && r < rows - 1 && c > 0 && c < cols - 1 && grid[r][c] == '#') {
                    options.add(d);
                }
            }
            if (options.isEmpty()) {
                stack.pop();
                continue;
            }
            int[] d = options.get(random.nextInt(options.size()));
            grid[at[0] + d[0] / 2][at[1] + d[1] / 2] = '.'; // knock down the wall between
            grid[at[0] + d[0]][at[1] + d[1]] = '.';
            stack.push(new int[] {at[0] + d[0], at[1] + d[1]});
        }

        // loops: inner walls that separate two floor cells
        List<int[]> candidates = new ArrayList<>();
        for (int r = 1; r < rows - 1; r++) {
            for (int c = 1; c < cols - 1; c++) {
                if (grid[r][c] != '#' || (r % 2 == 1) == (c % 2 == 1)) continue;
                boolean vertical = r % 2 == 0; // wall between the cells above and below
                boolean joins = vertical
                        ? grid[r - 1][c] == '.' && grid[r + 1][c] == '.'
                        : grid[r][c - 1] == '.' && grid[r][c + 1] == '.';
                if (joins) candidates.add(new int[] {r, c});
            }
        }
        Collections.shuffle(candidates, random);
        int extra = (int) Math.round(candidates.size() * Math.max(0, Math.min(1, loops)));
        for (int i = 0; i < extra; i++) grid[candidates.get(i)[0]][candidates.get(i)[1]] = '.';

        grid[1][1] = 'S';
        grid[rows - 2][cols - 2] = 'E';
        String[] lines = new String[rows];
        for (int r = 0; r < rows; r++) lines[r] = new String(grid[r]);
        return new Maze(lines);
    }
}
