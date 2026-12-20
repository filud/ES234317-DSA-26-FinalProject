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

import maze.BfsFinder;
import maze.Cell;
import maze.Maze;
import maze.SoundPlayer;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/**
 * Executable checks, no external library.
 *
 *   java -cp out maze.BossChecks              every check
 *   java -cp out maze.BossChecks milestones   supplied model checks + TODO A, B and the first search case
 */
public final class BossChecks {
    private static int passed;
    private static int failed;

    private interface Body { void run() throws Exception; }

    static void require(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static void same(Object expected, Object actual, String label) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(label + ": expected " + expected + " but was " + actual);
        }
    }

    private static void check(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("PASS  " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("FAIL  " + name + "  ->  " + t);
        }
    }

    // ---- helpers ------------------------------------------------------------------

    private static Cell c(int row, int col) { return new Cell(row, col); }

    /** "S#E/..." means two rows. */
    private static Maze m(String slashRows) { return new Maze(slashRows.split("/")); }

    private static Maze m(String slashRows, int[][] order) { return new Maze(order, slashRows.split("/")); }

    private static GameState game(String slashRows) { return new GameState(m(slashRows), new BfsFinder()); }

    private static Maze openMaze(int size) {
        String[] rows = new String[size];
        for (int row = 0; row < size; row++) {
            char[] cells = new char[size];
            Arrays.fill(cells, '.');
            rows[row] = new String(cells);
        }
        rows[0] = "S" + rows[0].substring(1);
        rows[size - 1] = rows[size - 1].substring(0, size - 1) + "E";
        return new Maze(rows);
    }

    private static List<Cell> openCells(Maze maze) {
        List<Cell> cells = new ArrayList<>();
        for (int r = 0; r < maze.height(); r++) {
            for (int col = 0; col < maze.width(); col++) {
                if (maze.open(c(r, col))) cells.add(c(r, col));
            }
        }
        return cells;
    }

    private static boolean hasAlternativeStartExitRoute(Maze maze) {
        List<Cell> route = new BfsFinder().path(maze, maze.start(), maze.exit());
        for (int i = 1; i < route.size(); i++) {
            Cell blockedFrom = route.get(i - 1);
            Cell blockedTo = route.get(i);
            Deque<Cell> queue = new ArrayDeque<>();
            Map<Cell, Cell> parent = new HashMap<>();
            queue.add(maze.start());
            parent.put(maze.start(), maze.start());
            while (!queue.isEmpty()) {
                Cell current = queue.removeFirst();
                if (current.equals(maze.exit())) return true;
                for (Cell next : maze.neighbours(current)) {
                    if ((current.equals(blockedFrom) && next.equals(blockedTo))
                            || (current.equals(blockedTo) && next.equals(blockedFrom))
                            || parent.containsKey(next)) continue;
                    parent.put(next, current);
                    queue.addLast(next);
                }
            }
        }
        return false;
    }

    /** Both endpoints, every consecutive edge legal, no repeated cell, expected move count. */
    private static void validRoute(Maze maze, List<Cell> route, Cell from, Cell to, int moves) {
        require(!route.isEmpty(), "route must not be empty");
        same(from, route.get(0), "first cell");
        same(to, route.get(route.size() - 1), "last cell");
        same(moves, route.size() - 1, "move count");
        for (int i = 0; i + 1 < route.size(); i++) {
            require(maze.neighbours(route.get(i)).contains(route.get(i + 1)), "step " + i + " is not a legal edge");
        }
        require(new HashSet<>(route).size() == route.size(), "route repeats a cell");
    }

    /**
     * Independent oracle: repeated relaxation of distances until nothing changes.
     * No queue, no parent links. Returns -1 when unreachable.
     */
    private static int reference(Maze maze, Cell from, Cell to) {
        if (!maze.open(from) || !maze.open(to)) return -1;
        final int inf = Integer.MAX_VALUE / 2;
        int[][] dist = new int[maze.height()][maze.width()];
        for (int[] row : dist) Arrays.fill(row, inf);
        dist[from.row()][from.col()] = 0;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int r = 0; r < dist.length; r++) {
                for (int col = 0; col < dist[r].length; col++) {
                    if (dist[r][col] >= inf) continue;
                    for (int[] d : dirs) {
                        Cell n = c(r + d[0], col + d[1]);
                        if (maze.open(n) && dist[n.row()][n.col()] > dist[r][col] + 1) {
                            dist[n.row()][n.col()] = dist[r][col] + 1;
                            changed = true;
                        }
                    }
                }
            }
        }
        int d = dist[to.row()][to.col()];
        return d >= inf ? -1 : d;
    }

    private static Maze randomMaze(Random rnd) {
        int rows = 2 + rnd.nextInt(7);
        int cols = 2 + rnd.nextInt(7);
        char[][] g = new char[rows][cols];
        for (char[] line : g) {
            for (int i = 0; i < line.length; i++) line[i] = rnd.nextDouble() < 0.35 ? '#' : '.';
        }
        int s = rnd.nextInt(rows * cols);
        int e;
        do { e = rnd.nextInt(rows * cols); } while (e == s);
        g[s / cols][s % cols] = 'S';
        g[e / cols][e % cols] = 'E';
        String[] lines = new String[rows];
        for (int r = 0; r < rows; r++) lines[r] = new String(g[r]);
        return new Maze(lines);
    }

    // ---- supplied model checks (from the starter) -------------------------------------

    private static void suppliedChecks() {
        check("S1 supplied model checks", () -> {
            Maze m = new Maze("S#E", "...");
            GameState g = new GameState(m, new BfsFinder());
            require(!m.open(new Cell(0, 1)), "wall");
            require(!m.open(new Cell(-1, 0)), "boundary");
            require(m.open(m.exit()), "exit is walkable");
            require(g.moves() == 0 && g.player().equals(m.start()), "initial state");
        });
    }

    // ---- TODO A: legal neighbours -----------------------------------------------------

    private static void modelChecks() {
        check("A1 corner has one neighbour", () -> {
            Maze m = m("S#E/...");
            same(List.of(c(1, 0)), m.neighbours(c(0, 0)), "neighbours of (0,0)");
            same(List.of(c(1, 2)), m.neighbours(c(0, 2)), "neighbours of (0,2)");
        });
        check("A2 wall origin gives an empty list", () ->
                same(List.of(), m("S#E/...").neighbours(c(0, 1)), "wall origin"));
        check("A3 out-of-bounds origin gives an empty list", () -> {
            Maze m = m("S#E/...");
            same(List.of(), m.neighbours(c(-1, 0)), "row -1");
            same(List.of(), m.neighbours(c(2, 0)), "row 2");
            same(List.of(), m.neighbours(c(0, 3)), "col 3");
        });
        check("A4 corridor cell has two neighbours", () ->
                same(List.of(c(0, 0), c(1, 1)), m("S#E/...").neighbours(c(1, 0)), "corridor"));
        check("A5 junction lists four neighbours in the fixed order Up, Down, Left, Right", () ->
                same(List.of(c(0, 1), c(2, 1), c(1, 0), c(1, 2)),
                        m(".S./.../.E.").neighbours(c(1, 1)), "junction"));
        check("A6 alternate order is respected: Right, Down, Left, Up", () ->
                same(List.of(c(1, 2), c(2, 1), c(1, 0), c(0, 1)),
                        m(".S./.../.E.", Maze.ALTERNATE_ORDER).neighbours(c(1, 1)), "junction"));
        check("A7 every edge works in both directions (small map and DEMO)", () -> {
            for (Maze maze : List.of(m("S#E/..."), BossApp.DEMO)) {
                for (Cell p : openCells(maze)) {
                    for (Cell q : maze.neighbours(p)) {
                        require(maze.neighbours(q).contains(p), p + " -> " + q + " has no way back");
                    }
                }
            }
        });
        check("A8 S#E/... has five vertices and four edges", () -> {
            Maze maze = m("S#E/...");
            int degreeSum = 0;
            for (Cell p : openCells(maze)) degreeSum += maze.neighbours(p).size();
            same(5, openCells(maze).size(), "vertices");
            same(4, degreeSum / 2, "edges");
        });
        check("A9 invalid maps and orders are rejected", () -> {
            String[][] bad = {{"S.."}, {"S.", "E"}, {"SPPE"}, {"SSE"}, {"SEE"}};
            for (String[] lines : bad) {
                try {
                    new Maze(lines);
                    throw new AssertionError("should reject " + Arrays.toString(lines));
                } catch (IllegalArgumentException expected) {
                    // ok
                }
            }
            try {
                new Maze(new int[][] {{0, 1}, {0, 1}, {1, 0}, {-1, 0}}, "SE");
                throw new AssertionError("duplicate direction must be rejected");
            } catch (IllegalArgumentException expected) {
                // ok
            }
        });
        check("A10 DEMO: 7 x 5, entrance (0,0), exit (3,6)", () -> {
            same(7, BossApp.DEMO.width(), "width");
            same(5, BossApp.DEMO.height(), "height");
            same(c(0, 0), BossApp.DEMO.start(), "start");
            same(c(3, 6), BossApp.DEMO.exit(), "exit");
        });
    }

    // ---- TODO B: movement ------------------------------------------------------------------

    private static void movementChecks() {
        check("B1 a wall leaves position and count unchanged", () -> {
            GameState g = game("S#E/...");
            require(!g.move(0, 1), "wall must be rejected");
            same(c(0, 0), g.player(), "player");
            same(0, g.moves(), "moves");
        });
        check("B2 the boundary leaves the state unchanged", () -> {
            GameState g = game("S#E/...");
            require(!g.move(-1, 0), "up out of the grid");
            require(!g.move(0, -1), "left out of the grid");
            same(c(0, 0), g.player(), "player");
            same(0, g.moves(), "moves");
        });
        check("B3 diagonal and two-square jumps are rejected even onto open squares", () -> {
            GameState g = game(".S./.../.E.");
            require(!g.move(1, 1), "diagonal must be rejected");
            require(!g.move(2, 0), "a two-square jump must be rejected");
            same(c(0, 1), g.player(), "player");
            same(0, g.moves(), "moves");
        });
        check("B4 a legal move updates position and adds exactly one move", () -> {
            GameState g = game("S#E/...");
            require(g.move(1, 0), "down is legal");
            same(c(1, 0), g.player(), "player");
            same(1, g.moves(), "moves");
        });
        check("B5 SE: left and diagonal do nothing, right wins in one move, later moves ignored", () -> {
            GameState g = game("SE");
            require(!g.move(0, -1), "left of start");
            require(!g.move(1, 1), "diagonal");
            same(0, g.moves(), "moves before");
            require(g.move(0, 1), "right reaches the exit");
            require(g.won(), "victory");
            same(1, g.moves(), "moves after win");
            require(!g.move(0, -1), "leaving the exit after victory");
            require(!g.move(0, 1), "moving right after victory");
            require(!g.move(1, 0), "moving down after victory");
            same(c(0, 1), g.player(), "player stays on the exit");
            same(1, g.moves(), "moves still 1");
        });
        check("B6 restart restores entrance, zero moves and an active game", () -> {
            GameState g = game("SE");
            g.move(0, 1);
            g.reset();
            same(c(0, 0), g.player(), "player");
            same(0, g.moves(), "moves");
            require(!g.won(), "game is active again");
            require(g.move(0, 1), "can play again");
        });
        check("B7 walking down the first DEMO corridor counts four moves", () -> {
            GameState g = new GameState(BossApp.DEMO, new BfsFinder());
            for (int i = 0; i < 4; i++) require(g.move(1, 0), "step " + i);
            same(c(4, 0), g.player(), "player");
            same(4, g.moves(), "moves");
        });
        check("B8 moves remain unlimited until the player reaches the exit", () -> {
            GameState g = new GameState(m("S./.E"), new BfsFinder());
            for (int i = 0; i < 20; i++) {
                if (i % 2 == 0) require(g.move(1, 0), "down step " + i);
                else require(g.move(-1, 0), "up step " + i);
            }
            same(20, g.moves(), "moves");
            require(g.active(), "game remains active despite long exploration");
            require(g.move(0, 1), "player can continue toward the exit");
            same(21, g.moves(), "the move count continues beyond the old default cap");
        });
    }

    // ---- TODO C: breadth-first search -----------------------------------------------------

    private static void searchChecks() {
        BfsFinder bfs = new BfsFinder();

        check("C1 detour map: four-move route, exactly as traced by hand", () -> {
            Maze maze = m("S#E/...");
            List<Cell> route = bfs.path(maze, maze.start(), maze.exit());
            validRoute(maze, route, c(0, 0), c(0, 2), 4);
            same(List.of(c(0, 0), c(1, 0), c(1, 1), c(1, 2), c(0, 2)), route, "route");
        });
        check("C2 S./.E: two moves, and the search terminates despite the cycle", () -> {
            Maze maze = m("S./.E");
            validRoute(maze, bfs.path(maze, maze.start(), maze.exit()), c(0, 0), c(1, 1), 2);
        });
        check("C3 unreachable exit gives an empty route", () -> {
            Maze maze = m("S#E");
            same(List.of(), bfs.path(maze, maze.start(), maze.exit()), "route");
        });
        check("C4 equal endpoints give a singleton with zero moves", () -> {
            Maze maze = m("S./.E");
            validRoute(maze, bfs.path(maze, c(0, 1), c(0, 1)), c(0, 1), c(0, 1), 0);
        });
        check("C5 wall or out-of-bounds endpoint gives an empty route", () -> {
            Maze maze = m("S#E/...");
            same(List.of(), bfs.path(maze, c(0, 1), maze.exit()), "from a wall");
            same(List.of(), bfs.path(maze, maze.start(), c(0, 1)), "to a wall");
            same(List.of(), bfs.path(maze, c(9, 9), maze.exit()), "out of bounds");
        });
        check("C6 tie-break: the neighbour order decides the first step, never the length", () -> {
            Maze upDown = m("S./.E", Maze.DEFAULT_ORDER);
            Maze rightFirst = m("S./.E", Maze.ALTERNATE_ORDER);
            List<Cell> a = bfs.path(upDown, c(0, 0), c(1, 1));
            List<Cell> b = bfs.path(rightFirst, c(0, 0), c(1, 1));
            same(c(1, 0), a.get(1), "first step with Up, Down, Left, Right");
            same(c(0, 1), b.get(1), "first step with Right, Down, Left, Up");
            same(a.size(), b.size(), "both routes are equally long");
        });
        check("C7 DEMO: shortest route is 11 moves (hand count) and matches the oracle", () -> {
            Maze maze = BossApp.DEMO;
            validRoute(maze, bfs.path(maze, maze.start(), maze.exit()), maze.start(), maze.exit(), 11);
            same(11, reference(maze, maze.start(), maze.exit()), "oracle");
        });
        check("C8 hint source: every open cell reaches the exit by a shortest route", () -> {
            for (Maze maze : List.of(m("S#E/..."), m("S./.E"), BossApp.DEMO)) {
                for (Cell from : openCells(maze)) {
                    int expected = reference(maze, from, maze.exit());
                    List<Cell> route = bfs.path(maze, from, maze.exit());
                    if (expected < 0) same(List.of(), route, "unreachable from " + from);
                    else validRoute(maze, route, from, maze.exit(), expected);
                }
            }
        });
        check("C9 400 random mazes: BFS length equals the oracle, or both report unreachable", () -> {
            Random rnd = new Random(2026);
            for (int i = 0; i < 400; i++) {
                Maze maze = randomMaze(rnd);
                List<Cell> cells = openCells(maze);
                Cell from = cells.get(rnd.nextInt(cells.size()));
                int expected = reference(maze, from, maze.exit());
                List<Cell> route = bfs.path(maze, from, maze.exit());
                if (expected < 0) same(List.of(), route, "maze #" + i + " should be unreachable");
                else validRoute(maze, route, from, maze.exit(), expected);
            }
        });
        check("C10 one finder can be reused: no search state leaks between calls", () -> {
            Maze a = m("S#E/...");
            Maze b = m("S#E");
            List<Cell> first = bfs.path(a, a.start(), a.exit());
            same(List.of(), bfs.path(b, b.start(), b.exit()), "unreachable in between");
            same(first, bfs.path(a, a.start(), a.exit()), "same answer afterwards");
        });
        check("C11 campaign stage counts, order and routes are valid", () -> {
            same(3, BossApp.Level.SUPER_EASY_1.stageCount, "Super Easy stages");
            same(4, BossApp.Level.EASY_1.stageCount, "Easy stages");
            same(5, BossApp.Level.MEDIUM_1.stageCount, "Medium stages");
            same(6, BossApp.Level.HARD_1.stageCount, "Hard stages");
            same(10, BossApp.Level.MERCILESS_1.stageCount, "Merciless stages");
            same(List.of("Super Easy", "Easy", "Medium", "Hard", "Merciless"),
                    List.of(BossApp.Level.difficulties()), "removed difficulty tiers are not selectable");
            same(null, BossApp.Level.forArgument("super-hard"), "Super Hard launch option is removed");
            same(null, BossApp.Level.forArgument("hardcore"), "Hardcore launch option is removed");
            same(5, BossApp.Level.stagesForDifficulty("Medium").length, "five selectable Medium stages");
            same(6, BossApp.Level.stagesForDifficulty("Hard").length, "six selectable Hard stages");
            same(BossApp.Level.MEDIUM_5,
                    BossApp.Level.stagesForDifficulty("Medium")[4], "Temperance is Medium Stage 5");
            same(BossApp.DEMO, BossApp.Level.SUPER_EASY_1.maze, "existing Hard map starts Super Easy");
            same(BossApp.Level.SUPER_EASY_2, BossApp.Level.SUPER_EASY_1.next(), "Super Easy stage order");
            same(BossApp.Level.SUPER_EASY_3, BossApp.Level.SUPER_EASY_2.next(), "Super Easy stage order");
            same(BossApp.Level.EASY_1, BossApp.Level.SUPER_EASY_3.next(), "Easy follows Super Easy");
            same(BossApp.Level.MEDIUM_1, BossApp.Level.EASY_4.next(), "Medium follows Easy");
            same(BossApp.Level.MEDIUM_2, BossApp.Level.MEDIUM_1.next(), "Medium stage order");
            same(BossApp.Level.MEDIUM_3, BossApp.Level.MEDIUM_2.next(), "Medium stage order");
            same(BossApp.Level.MEDIUM_4, BossApp.Level.MEDIUM_3.next(), "Medium stage order");
            same(BossApp.Level.MEDIUM_5, BossApp.Level.MEDIUM_4.next(), "Medium stage order");
            same(BossApp.Level.HARD_1, BossApp.Level.MEDIUM_5.next(), "Hard follows Medium campaign");
            same(BossApp.Level.HARD_2, BossApp.Level.HARD_1.next(), "Hard stage order");
            same(BossApp.Level.HARD_3, BossApp.Level.HARD_2.next(), "Hard stage order");
            same(BossApp.Level.HARD_4, BossApp.Level.HARD_3.next(), "Hard stage order");
            same(BossApp.Level.HARD_5, BossApp.Level.HARD_4.next(), "Hard stage order");
            same(BossApp.Level.HARD_6, BossApp.Level.HARD_5.next(), "Hard stage order");
            same(BossApp.Level.MERCILESS_1, BossApp.Level.HARD_6.next(),
                    "Merciless follows the Hard campaign");
            BossApp.Level[] mercilessStages = BossApp.Level.stagesForDifficulty("Merciless");
            same(10, mercilessStages.length, "all Merciless stages are selectable");
            for (int i = 0; i < mercilessStages.length; i++) {
                BossApp.Level stage = mercilessStages[i];
                same(i + 1, stage.stage, "Merciless stage ordering");
                same(10, stage.stageCount, "Merciless stage count metadata");
                same(25 + i * 2, stage.maze.width(), "Merciless mazes grow by stage");
                int expectedBossCount = i == 3 || i == 7 || i == 9 ? 1 : 0;
                same(expectedBossCount, stage.bosses.length,
                        "Merciless bosses appear only on Stages 4, 8, and 10");
                same(i + 1 < mercilessStages.length ? mercilessStages[i + 1] : null,
                        stage.next(), "Merciless stage progression");
            }
            same(BossApp.Boss.THE_FOOL, BossApp.Level.MERCILESS_4.bosses[0],
                    "The Fool guards Merciless Stage 4");
            same(BossApp.Boss.DEATH, BossApp.Level.MERCILESS_8.bosses[0],
                    "Death guards Merciless Stage 8");
            same(BossApp.Boss.THE_WORLD, BossApp.Level.MERCILESS_10.bosses[0],
                    "The World guards Merciless Stage 10");
            require(BossApp.Boss.THE_FOOL.theme.contains("first step")
                    && BossApp.Boss.DEATH.theme.contains("end")
                    && BossApp.Boss.THE_WORLD.theme.contains("peak"),
                    "Merciless bosses carry the journey, death, and achievement themes");
            same(1, BossApp.Level.MERCILESS_4.bossAttackInterval,
                    "The Fool attacks on every player turn");
            same(1, BossApp.Level.MERCILESS_8.bossAttackInterval,
                    "Death attacks on every player turn");
            same(1, BossApp.Level.MERCILESS_10.bossAttackInterval,
                    "The World attacks on every player turn");
            same(BossApp.Level.HARD_3, BossApp.Level.forArgument("hard-3"), "Hanged Man stage launch argument");
            same(BossApp.Level.HARD_6, BossApp.Level.forArgument("hard-6"), "Moon stage launch argument");
            same(BossApp.Boss.HANGED_MAN, BossApp.Level.HARD_3.bosses[0],
                    "Hanged Man guards Hard Stage 3");
            same(BossApp.Boss.MOON, BossApp.Level.HARD_6.bosses[0], "Moon guards Hard Stage 6");
            same(11, BossApp.Level.MEDIUM_1.maze.width(), "Medium starts with a larger maze");
            same(15, BossApp.Level.MEDIUM_5.maze.width(), "Medium finale maze size");
            same(15, BossApp.Level.HARD_1.maze.width(), "Hard starts at the Medium finale size");
            same(19, BossApp.Level.HARD_6.maze.width(), "Hard finale maze size");
            int previousMediumSize = 0;
            for (BossApp.Level level : BossApp.Level.stagesForDifficulty("Medium")) {
                require(level.maze.width() >= previousMediumSize,
                        level.displayName() + " maze size should not shrink within Medium");
                previousMediumSize = level.maze.width();
            }
            int previousHardSize = 0;
            for (BossApp.Level level : BossApp.Level.stagesForDifficulty("Hard")) {
                require(level.maze.width() >= previousHardSize,
                        level.displayName() + " maze size should not shrink within Hard");
                previousHardSize = level.maze.width();
            }
            same(2, BossApp.Level.HARD_3.bossAttackInterval,
                    "Hanged Man attacks more often than Medium's Temperance");
            same(2, BossApp.Level.HARD_6.bossAttackInterval,
                    "Moon attacks more often than Medium's Temperance");
            for (BossApp.Level level : new BossApp.Level[] {BossApp.Level.HARD_1, BossApp.Level.HARD_2,
                    BossApp.Level.HARD_4, BossApp.Level.HARD_5}) {
                same(0, level.bosses.length, level.displayName() + " has no boss");
            }
            same(1, BossApp.Level.MEDIUM_5.bosses.length, "Medium Stage 5 has exactly one boss");
            same(BossApp.Boss.TEMPERANCE, BossApp.Level.MEDIUM_5.bosses[0],
                    "Temperance guards the final Medium stage");
            same(3, BossApp.Level.MEDIUM_5.bossAttackInterval, "Temperance attacks every three moves");
            for (BossApp.Level mediumLevel : new BossApp.Level[] {BossApp.Level.MEDIUM_1,
                    BossApp.Level.MEDIUM_2, BossApp.Level.MEDIUM_3, BossApp.Level.MEDIUM_4}) {
                same(0, mediumLevel.bosses.length, mediumLevel.displayName() + " has no boss");
            }
            same(null, BossApp.Level.MERCILESS_10.next(), "Merciless finale ends the campaign");
            same(7, BossApp.Level.SUPER_EASY_2.maze.width(), "Super Easy Stage 2 maze width");
            same(5, BossApp.Level.SUPER_EASY_3.maze.height(), "Super Easy Stage 3 maze height");
            int hardestSuperEasy = 0;
            int easiestEasy = Integer.MAX_VALUE;
            int widestEasy = 0;
            int tallestEasy = 0;
            int previousWideRoute = 0;
            for (BossApp.Level level : BossApp.Level.values()) {
                List<Cell> route = bfs.path(level.maze, level.maze.start(), level.maze.exit());
                require(!route.isEmpty(), level.displayName() + " exit must be reachable");
                if (level.difficulty.equals("Super Easy")) {
                    hardestSuperEasy = Math.max(hardestSuperEasy, route.size() - 1);
                } else if (level.difficulty.equals("Easy")) {
                    easiestEasy = Math.min(easiestEasy, route.size() - 1);
                    widestEasy = Math.max(widestEasy, level.maze.width());
                    tallestEasy = Math.max(tallestEasy, level.maze.height());
                } else if (level.ordinal() >= BossApp.Level.MEDIUM_1.ordinal()) {
                    require(level.maze.width() > widestEasy || widestEasy == 0,
                            level.displayName() + " must be wider than Easy");
                    require(level.maze.height() > tallestEasy || tallestEasy == 0,
                            level.displayName() + " must be taller than Easy");
                    require(route.size() - 1 > easiestEasy,
                            level.displayName() + " shortest route must be longer than Easy");
                    if (level.stage == 1) {
                        require(route.size() - 1 > previousWideRoute,
                                level.displayName() + " first-stage route must increase with difficulty");
                        previousWideRoute = route.size() - 1;
                    }
                    int walls = 0;
                    int openTiles = 0;
                    int openEdges = 0;
                    for (int r = 0; r < level.maze.height(); r++) {
                        for (int c = 0; c < level.maze.width(); c++) {
                            Cell cell = new Cell(r, c);
                            if (!level.maze.open(cell)) {
                                walls++;
                            } else {
                                openTiles++;
                                openEdges += level.maze.neighbours(cell).size();
                            }
                        }
                    }
                    require(walls > level.maze.width() * level.maze.height() / 3,
                            level.displayName() + " must have substantial walls");
                    if (level.difficulty.equals("Medium") || level.difficulty.equals("Hard")
                            || level.difficulty.equals("Merciless")) {
                        require(openEdges / 2 >= openTiles,
                                level.displayName() + " must have alternate routes, not just a one-way tree");
                        require(hasAlternativeStartExitRoute(level.maze),
                                level.displayName() + " must have a second route from entrance to exit");
                    }
                }
            }
            require(easiestEasy > hardestSuperEasy, "Easy routes must be longer than Super Easy routes");
        });
    }

    // ---- route() through the game state -----------------------------------------------------

    private static void gameRouteChecks() {
        check("D1 route() starts at the player's current position and preserves state", () -> {
            GameState g = game("S#E/...");
            same(5, g.route().size(), "route from the entrance");
            g.move(1, 0);
            Cell before = g.player();
            int movesBefore = g.moves();
            List<Cell> route = g.route();
            g.route();
            same(before, route.get(0), "route starts at the player");
            same(4, route.size(), "three moves left");
            same(before, g.player(), "player unchanged");
            same(movesBefore, g.moves(), "moves unchanged");
        });
        check("D2 at the exit the route is a singleton", () -> {
            GameState g = game("SE");
            g.move(0, 1);
            same(List.of(c(0, 1)), g.route(), "route");
        });
        check("D3 unreachable exit gives an empty route from the game", () ->
                same(List.of(), game("S#E").route(), "route"));
    }

    // ---- the Swing controller, headless (no window is opened) ------------------------------

    /** Silent player that records which cues the game asked for. */
    private static final class Recorder extends SoundPlayer {
        final List<SoundPlayer.Cue> played = new ArrayList<>();

        Recorder() { super(null, false); }

        @Override
        public void play(SoundPlayer.Cue cue) { played.add(cue); }
    }

    private static BossApp app(String slashRows) { return new BossApp(game(slashRows), SoundPlayer.silent()); }

    private static BossApp app(String slashRows, SoundPlayer sound) { return new BossApp(game(slashRows), sound); }

    private static void press(BossApp app, String name) { app.action(name).actionPerformed(null); }

    private static void finishByShortestRoute(BossApp app, GameState game) {
        List<Cell> route = game.route();
        for (int i = 1; i < route.size(); i++) {
            String direction = BossApp.directionName(route.get(i - 1), route.get(i)).toLowerCase(Locale.ROOT);
            press(app, direction);
        }
    }

    private static void uiChecks() {
        check("E0 starting a difficulty from the main menu opens its Stage 1", () -> {
            same(BossApp.Level.SUPER_EASY_1, BossApp.Level.firstForDifficulty(BossApp.difficulties()[0]),
                    "Super Easy is the first difficulty");
            same(BossApp.Level.MERCILESS_1, BossApp.Level.firstForDifficulty("Merciless"),
                    "Merciless resolves to Stage 1");
            require(BossApp.start("Merciless", SoundPlayer.silent(), null) != null, "start builds the screen");
            require(BossApp.start("Nonsense", SoundPlayer.silent(), null) == null, "unknown difficulty");
        });
        check("E1 hint lifecycle: hint, step clears the marker, hint again, restart clears", () -> {
            BossApp a = app("S#E/...");
            require(a.hint() == null, "no marker at the start");
            press(a, "hint");
            same(c(1, 0), a.hint(), "first hint points down");
            press(a, "hint");
            same(c(1, 0), a.hint(), "repeating the hint changes nothing");
            require(a.status().startsWith("Moves 0"), "count after hints: " + a.status());
            press(a, "down");
            require(a.hint() == null, "a successful move clears the marker");
            press(a, "hint");
            same(c(1, 1), a.hint(), "from (1,0) the hint points right");
            press(a, "restart");
            require(a.hint() == null, "restart clears the marker");
            require(a.status().startsWith("Moves 0"), "restart zeroes the count: " + a.status());
        });
        check("E2 from (1,1) the hint points right; a bump into a wall keeps marker and count", () -> {
            BossApp a = app("S#E/...");
            press(a, "down");
            press(a, "right");
            press(a, "hint");
            same(c(1, 2), a.hint(), "hint from (1,1)");
            press(a, "up"); // (0,1) is a wall
            same(c(1, 2), a.hint(), "marker stays after a rejected move");
            require(a.status().startsWith("Moves 2"), "count unchanged by the bump: " + a.status());
        });
        check("E3 feature: the hint message names the direction and distance in words", () -> {
            BossApp a = app("S#E/...");
            press(a, "hint");
            require(a.status().contains("go Down"), "message should say go Down: " + a.status());
            require(a.status().contains("4 moves"), "message should say 4 moves: " + a.status());
            press(a, "down");
            press(a, "right");
            press(a, "right");
            press(a, "hint");
            require(a.status().contains("go Up"), "message should say go Up: " + a.status());
            require(a.status().contains("1 move "), "singular wording: " + a.status());
        });
        check("E4 unreachable exit is reported and no marker is drawn", () -> {
            BossApp a = app("S#E");
            press(a, "hint");
            require(a.hint() == null, "no marker");
            require(a.status().contains("unreachable"), "message: " + a.status());
        });
        check("E5 hint at the exit says so and keeps the victory state", () -> {
            BossApp a = app("SE");
            require(!a.button("next").isVisible(), "next level is hidden before victory");
            require(!a.button("chooseStage").isEnabled(), "stage chooser is locked while playing");
            press(a, "right");
            require(a.button("next").isVisible(), "next level appears after victory");
            require(a.button("chooseStage").isEnabled(), "stage chooser unlocks after victory");
            same("Choose Stage", a.button("chooseStage").getText(), "stage chooser label");
            same("Next: Stage 2/3", a.button("next").getText(), "next stage label");
            press(a, "hint");
            require(a.hint() == null, "no marker");
            require(a.status().contains("Already at the exit"), "message: " + a.status());
            require(a.status().startsWith("Moves 1"), "count: " + a.status());
            press(a, "restart");
            require(!a.button("chooseStage").isEnabled(), "restart locks stage chooser again");
        });
        check("E6 keys and buttons agree: same Action behind every key and every button", () -> {
            BossApp a = app("S#E/...");
            String[][] pairs = {{"UP", "up"}, {"DOWN", "down"}, {"LEFT", "left"}, {"RIGHT", "right"},
                    {"W", "up"}, {"A", "left"}, {"S", "down"}, {"D", "right"},
                    {"H", "hint"}, {"R", "restart"}, {"M", "mute"}, {"ESCAPE", "mainMenu"}};
            for (String[] pair : pairs) {
                Object bound = a.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                        .get(KeyStroke.getKeyStroke(pair[0]));
                same(pair[1], bound, "key binding for " + pair[0]);
                require(a.getActionMap().get(bound) == a.action(pair[1]), "action map for " + pair[1]);
                require(a.button(pair[1]).getAction() == a.action(pair[1]), "button for " + pair[1]);
            }
            require(a.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .get(KeyStroke.getKeyStroke("N")) == null, "N shortcut is disabled");
            require(a.button("next").getAction() == a.action("next"), "next level button remains clickable");
            require(a.button("chooseStage").getAction() == a.action("chooseStage"),
                    "stage chooser button is present");
            require(a.button("skin").getAction() == a.action("skin"), "skin picker button is present");
            require(a.button("mainMenu").getAction() == a.action("mainMenu"),
                    "main menu button is present");
            String statusBeforeMenuAction = a.status();
            a.button("mainMenu").doClick();
            same(statusBeforeMenuAction, a.status(), "detached UI safely ignores the window navigation action");
        });
        check("E7 pressing a key's action and a button's action give the same result", () -> {
            BossApp viaKey = app("S#E/...");
            BossApp viaButton = app("S#E/...");
            viaKey.getActionMap().get("down").actionPerformed(null);
            viaButton.button("down").doClick();
            same(viaKey.status(), viaButton.status(), "status after Down");
        });
        check("E8 boss victories unlock their skins for the session", () -> {
            for (BossApp.Skin skin : BossApp.Skin.values()) {
                require(skin.sprite.getWidth() > 0 && skin.sprite.getHeight() > 0,
                        skin.label + " artwork loads");
            }
            require(BossApp.Boss.FORTUNE.sprite.getWidth() > 0, "Fortune boss artwork loads");
            require(BossApp.Boss.TEMPERANCE.sprite.getWidth() > 0, "Temperance boss artwork loads");
            require(BossApp.Skin.TEMPERANCE.sprite.getWidth() > 0, "Temperance skin artwork loads");
            require(BossApp.Boss.HANGED_MAN.sprite.getWidth() > 0, "Hanged Man boss artwork loads");
            require(BossApp.Skin.HANGED_MAN.sprite.getWidth() > 0, "Hanged Man skin artwork loads");
            require(BossApp.Boss.MOON.sprite.getWidth() > 0, "Moon boss artwork loads");
            require(BossApp.Skin.MOON.sprite.getWidth() > 0, "Moon skin artwork loads");
            require(BossApp.Boss.THE_FOOL.sprite.getWidth() > 0, "The Fool boss artwork loads");
            require(BossApp.Skin.THE_FOOL.sprite.getWidth() > 0, "The Fool skin artwork loads");
            require(BossApp.Boss.DEATH.sprite.getWidth() > 0, "Death boss artwork loads");
            require(BossApp.Skin.DEATH.sprite.getWidth() > 0, "Death skin artwork loads");
            require(BossApp.Boss.THE_WORLD.sprite.getWidth() > 0, "The World boss artwork loads");
            require(BossApp.Skin.THE_WORLD.sprite.getWidth() > 0, "The World skin artwork loads");
            same(BossApp.Skin.HANGED_MAN, BossApp.Boss.HANGED_MAN.skin,
                    "Hanged Man awards its matching skin");
            same(BossApp.Skin.MOON, BossApp.Boss.MOON.skin, "Moon awards its matching skin");
            require(BossApp.Level.SUPER_EASY_3.bossSprite().getWidth() > 0,
                    "Hierophant and Hermit boss artwork loads");
            require(!BossApp.skinUnlocked(BossApp.Skin.HIEROPHANT), "Hierophant starts locked");
            require(!BossApp.skinUnlocked(BossApp.Skin.HERMIT), "Hermit starts locked");
            require(!BossApp.skinUnlocked(BossApp.Skin.FORTUNE), "Fortune starts locked");
            require(!BossApp.skinUnlocked(BossApp.Skin.HANGED_MAN), "Hanged Man starts locked");
            require(!BossApp.skinUnlocked(BossApp.Skin.MOON), "Moon starts locked");

            GameState pairGame = new GameState(new Maze("SE"), new BfsFinder());
            BossApp pairApp = new BossApp(pairGame, SoundPlayer.silent(), BossApp.Level.SUPER_EASY_3);
            press(pairApp, "right");
            require(pairGame.won(), "reaching the exit defeats both bosses");
            require(BossApp.skinUnlocked(BossApp.Skin.HIEROPHANT), "Hierophant skin unlocks");
            require(BossApp.skinUnlocked(BossApp.Skin.HERMIT), "Hermit skin unlocks");
            require(pairApp.status().contains("Skin unlocked: Hierophant, Hermit"),
                    "both rewards are announced: " + pairApp.status());

            GameState fortuneGame = new GameState(new Maze("SE"), new BfsFinder());
            BossApp fortuneApp = new BossApp(fortuneGame, SoundPlayer.silent(), BossApp.Level.EASY_4);
            press(fortuneApp, "right");
            require(fortuneGame.won(), "reaching the exit defeats Fortune");
            require(BossApp.skinUnlocked(BossApp.Skin.FORTUNE), "Fortune skin unlocks");
            require(fortuneApp.status().contains("Skin unlocked: Fortune"),
                    "Fortune reward is announced: " + fortuneApp.status());

            for (BossApp.Level level : new BossApp.Level[] {BossApp.Level.HARD_3, BossApp.Level.HARD_6}) {
                GameState bossGame = new GameState(new Maze("SE"), new BfsFinder());
                BossApp bossApp = new BossApp(bossGame, SoundPlayer.silent(), level);
                press(bossApp, "right");
                require(bossGame.won(), level.bosses[0].name + " can be defeated");
                require(BossApp.skinUnlocked(level.bosses[0].skin),
                        level.bosses[0].name + " victory unlocks its reward skin");
                require(bossApp.status().contains("Skin unlocked: " + level.bosses[0].skin.label),
                        level.bosses[0].name + " reward is announced");
            }
        });
        check("E9 boss patterns telegraph, animate, allow dodging and end the game on a hit", () -> {
            Maze maze = BossApp.Level.SUPER_EASY_3.maze;
            Maze openAttackMaze = m("S...../....../....../....../.....E");
            BossApp.BossAttack line = BossApp.BossAttack.create(
                    BossApp.Boss.HIEROPHANT, openAttackMaze, new Cell(1, 3), new Cell(1, 1));
            same(BossApp.BossAttack.Pattern.LINE, line.pattern, "Hierophant uses a row attack");
            require(line.hits(new Cell(1, 3)) && line.hits(new Cell(1, 2))
                    && !line.hits(new Cell(1, 6)) && !line.hits(new Cell(0, 3)),
                    "Hierophant beam is local and follows its row");

            BossApp.BossAttack area = BossApp.BossAttack.create(
                    BossApp.Boss.HERMIT, openAttackMaze, new Cell(3, 4), new Cell(3, 3));
            same(BossApp.BossAttack.Pattern.AREA, area.pattern, "Hermit uses a local area attack");
            require(area.hits(new Cell(3, 4)) && !area.hits(openAttackMaze.exit()),
                    "Hermit's area follows its position instead of the exit");

            BossApp.BossAttack column = BossApp.BossAttack.create(
                    BossApp.Boss.FORTUNE, openAttackMaze, new Cell(1, 4), new Cell(1, 2));
            same(BossApp.BossAttack.Pattern.COLUMN, column.pattern, "Fortune uses a targeted column attack");
            require(column.hits(new Cell(2, 4)) && column.hits(new Cell(2, 2))
                    && !column.hits(new Cell(6, 4)) && !column.hits(new Cell(2, 3)),
                    "Fortune strikes two local columns and leaves a narrow dodge lane");
            require(column.warning().contains("two-column"),
                    "Fortune's warning identifies the wider attack");
            Maze hardPatternMaze = m("S...../....../....../....../.....E");
            Cell center = new Cell(2, 2);
            BossApp.BossAttack hangedMan =
                    BossApp.BossAttack.create(BossApp.Boss.HANGED_MAN, hardPatternMaze,
                            new Cell(2, 4), center);
            same(BossApp.BossAttack.Pattern.DIAGONAL, hangedMan.pattern,
                    "Hanged Man uses diagonal rays");
            require(hangedMan.hits(new Cell(1, 1)) && hangedMan.hits(new Cell(3, 3))
                    && !hangedMan.hits(new Cell(2, 3)) && !hangedMan.hits(new Cell(1, 2))
                    && !hangedMan.hits(new Cell(2, 1)),
                    "Hanged Man stays near its position and threatens its diagonal rays only");
            require(!hangedMan.hits(new BfsFinder().path(hardPatternMaze, center, hardPatternMaze.exit()).get(1)),
                    "Hanged Man preserves the shortest safe escape step");
            require(hangedMan.warning().contains("diagonal")
                    && !hangedMan.warning().contains("cyan"),
                    "Hanged Man explains its pattern without revealing the escape tile");
            BossApp.BossAttack moon = BossApp.BossAttack.create(BossApp.Boss.MOON, hardPatternMaze,
                    new Cell(2, 4), center);
            same(BossApp.BossAttack.Pattern.MOON, moon.pattern, "Moon uses a crescent attack");
            require(moon.hits(new Cell(2, 4)) && moon.hits(new Cell(1, 3))
                    && moon.hits(new Cell(2, 3)) && !moon.hits(new Cell(2, 1))
                    && !moon.hits(new Cell(2, 0))
                    && !moon.hits(new Cell(4, 2)),
                    "Moon sweeps a local crescent toward the player");
            require(moon.warning().contains("crescent")
                    && !moon.warning().contains("cyan"),
                    "Moon explains its pattern without revealing the escape tile");
            require(hardPatternMaze.neighbours(center).stream().anyMatch(cell -> !hangedMan.hits(cell))
                    && hardPatternMaze.neighbours(center).stream().anyMatch(cell -> !moon.hits(cell)),
                    "both new boss attacks can be dodged in a legal move");
            for (BossApp.Level level : new BossApp.Level[] {BossApp.Level.HARD_3, BossApp.Level.HARD_6}) {
                GameState bossGame = new GameState(level.maze, new BfsFinder());
                BossApp bossApp = new BossApp(bossGame, SoundPlayer.silent(), level);
                BoardView board = bossApp.board();
                BossApp.BossAttack attack = BossApp.BossAttack.create(
                        level.bosses[0], level.maze, bossGame.player(), level.maze.exit());
                board.setSize(560, 300);
                board.setBossWarning(attack);
                java.awt.image.BufferedImage warningImage = new java.awt.image.BufferedImage(
                        560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D warningGraphics = warningImage.createGraphics();
                board.paint(warningGraphics);
                warningGraphics.dispose();
                board.onBossAttack(attack, bossGame.player(), false);
                board.step(0.2);
                java.awt.image.BufferedImage attackImage = new java.awt.image.BufferedImage(
                        560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D attackGraphics = attackImage.createGraphics();
                board.paint(attackGraphics);
                attackGraphics.dispose();
                require(board.bossAttackFrame() >= 0, level.bosses[0].name + " attack animation renders");

                GameState pursuitGame = new GameState(level.maze, new BfsFinder());
                BossApp pursuitApp = new BossApp(pursuitGame, SoundPlayer.silent(), level);
                BoardView pursuitBoard = pursuitApp.board();
                List<Cell> pursuitRoute = new BfsFinder().path(
                        level.maze, level.maze.start(), level.maze.exit());
                for (int step = 1; step <= 4; step++) {
                    Cell from = pursuitGame.player();
                    Cell to = pursuitRoute.get(step);
                    int dr = to.row() - from.row();
                    int dc = to.col() - from.col();
                    require(pursuitGame.move(dr, dc), level.bosses[0].name + " pursuit route is playable");
                    pursuitBoard.onMoved(from, dr, dc);
                }
                Cell pursuedBoss = pursuitBoard.guardianTarget(level.bosses[0]);
                require(new BfsFinder().path(level.maze, level.maze.exit(), pursuedBoss).size() - 1 > 2,
                        level.bosses[0].name + " pursues beyond the old exit leash");
            }
            BossApp.BossAttack cross = BossApp.BossAttack.create(
                    BossApp.Boss.TEMPERANCE, openAttackMaze, new Cell(2, 2), new Cell(2, 2));
            same(BossApp.BossAttack.Pattern.CROSS, cross.pattern, "Temperance uses a cross attack");
            require(cross.hits(new Cell(2, 5)) && cross.hits(new Cell(4, 2))
                    && !cross.hits(new Cell(2, 6)) && !cross.hits(new Cell(3, 3)),
                    "Temperance uses a wall-clipped local cross");
            Maze coverMaze = m("S.#../...../....E");
            BossApp.BossAttack behindWall = BossApp.BossAttack.create(
                    BossApp.Boss.TEMPERANCE, coverMaze, new Cell(0, 4), new Cell(0, 0));
            require(!behindWall.hits(new Cell(0, 3)) && !behindWall.hits(new Cell(0, 4)),
                    "a wall blocks the boss attack and gives the player cover");
            Maze smallMap = openMaze(11);
            Maze largeMap = openMaze(25);
            for (BossApp.Boss boss : BossApp.Boss.values()) {
                BossApp.BossAttack smallAttack = BossApp.BossAttack.create(
                        boss, smallMap, new Cell(5, 8), new Cell(5, 5));
                BossApp.BossAttack largeAttack = BossApp.BossAttack.create(
                        boss, largeMap, new Cell(12, 18), new Cell(12, 12));
                require(largeAttack.dangerCells.size() > smallAttack.dangerCells.size(),
                        boss.name + " attack range grows with map size");
                require(largeAttack.dangerCells.size() < largeMap.width() * largeMap.height() / 2,
                        boss.name + " remains local instead of covering the full map");
            }
            BossApp.BossAttack foolAttack = BossApp.BossAttack.create(
                    BossApp.Boss.THE_FOOL, openAttackMaze, new Cell(1, 3), new Cell(2, 2));
            same(BossApp.BossAttack.Pattern.FOOL, foolAttack.pattern, "The Fool uses chaotic diagonal strikes");
            require(foolAttack.warning().contains("first step of a new journey"),
                    "The Fool's warning carries the beginning-of-journey theme");
            BossApp.BossAttack deathAttack = BossApp.BossAttack.create(
                    BossApp.Boss.DEATH, openAttackMaze, new Cell(2, 4), new Cell(2, 2));
            same(BossApp.BossAttack.Pattern.DEATH, deathAttack.pattern, "Death sends a forward wave");
            require(deathAttack.hits(new Cell(2, 4))
                    && deathAttack.warning().contains("end that makes way for change"),
                    "Death's wave and warning carry its death-and-change theme");
            BossApp.BossAttack worldAttack = BossApp.BossAttack.create(
                    BossApp.Boss.THE_WORLD, openAttackMaze, new Cell(0, 0), new Cell(2, 2));
            same(BossApp.BossAttack.Pattern.WORLD, worldAttack.pattern, "The World closes in with a ring");
            require(worldAttack.warning().contains("journey's peak"),
                    "The World's warning celebrates the journey's achievement");
            Maze wallSeparatedMap = m("S...#...E/....#..../....#..../....#..../....#....");
            BossApp.BossAttack deathBehindWall = BossApp.BossAttack.create(
                    BossApp.Boss.DEATH, wallSeparatedMap, new Cell(1, 7), new Cell(1, 1));
            BossApp.BossAttack worldBehindWall = BossApp.BossAttack.create(
                    BossApp.Boss.THE_WORLD, wallSeparatedMap, new Cell(1, 7), new Cell(1, 1));
            require(!deathBehindWall.hits(new Cell(1, 7)) && !worldBehindWall.hits(new Cell(1, 7)),
                    "Death and The World attacks stop at an impassable wall");
            Maze veryLargeMap = openMaze(43);
            Cell largeBossCell = new Cell(21, 21);
            BossApp.BossAttack mercilessFool = BossApp.BossAttack.create(
                    BossApp.Boss.THE_FOOL, veryLargeMap, new Cell(21, 25), largeBossCell);
            BossApp.BossAttack hardHangedMan = BossApp.BossAttack.create(
                    BossApp.Boss.HANGED_MAN, veryLargeMap, new Cell(21, 25), largeBossCell);
            BossApp.BossAttack mercilessDeath = BossApp.BossAttack.create(
                    BossApp.Boss.DEATH, veryLargeMap, new Cell(21, 25), largeBossCell);
            BossApp.BossAttack hardMoon = BossApp.BossAttack.create(
                    BossApp.Boss.MOON, veryLargeMap, new Cell(21, 25), largeBossCell);
            BossApp.BossAttack mercilessWorld = BossApp.BossAttack.create(
                    BossApp.Boss.THE_WORLD, veryLargeMap, new Cell(21, 25), largeBossCell);
            require(mercilessFool.dangerCells.size() > hardHangedMan.dangerCells.size()
                    && mercilessDeath.dangerCells.size() > hardMoon.dangerCells.size()
                    && mercilessWorld.dangerCells.size() > hardMoon.dangerCells.size(),
                    "Merciless bosses have wider patterns than the Hard bosses");
            GameState mercilessGame = new GameState(BossApp.Level.MERCILESS_4.maze, new BfsFinder());
            BossApp mercilessApp = new BossApp(
                    mercilessGame, SoundPlayer.silent(), BossApp.Level.MERCILESS_4);
            List<Cell> mercilessRoute = new BfsFinder().path(
                    mercilessGame.maze(), mercilessGame.player(), mercilessGame.maze().exit());
            Cell mercilessStart = mercilessGame.player();
            Cell firstMercilessStep = mercilessRoute.get(1);
            press(mercilessApp,
                    BossApp.directionName(mercilessStart, firstMercilessStep).toLowerCase(Locale.ROOT));
            require(mercilessApp.pendingBossAttack() != null,
                    "Merciless boss telegraphs on the first player move");
            Cell safeMercilessStep = mercilessGame.maze().neighbours(mercilessGame.player()).stream()
                    .filter(cell -> !mercilessApp.pendingBossAttack().hits(cell))
                    .filter(cell -> mercilessApp.board().guardianAt(cell) == null)
                    .findFirst().orElseThrow(() -> new AssertionError("Merciless warning has no safe dodge"));
            press(mercilessApp, BossApp.directionName(
                    mercilessGame.player(), safeMercilessStep).toLowerCase(Locale.ROOT));
            require(mercilessApp.pendingBossAttack() != null && !mercilessGame.lost(),
                    "Merciless immediately telegraphs its next attack after a successful dodge");
            Maze chaseCorridor = new Maze("S........E");
            for (BossApp.Boss boss : new BossApp.Boss[] {
                    BossApp.Boss.THE_FOOL, BossApp.Boss.DEATH, BossApp.Boss.THE_WORLD}) {
                GameState chaseGame = new GameState(chaseCorridor, new BfsFinder());
                BoardView chaseBoard = new BoardView(chaseGame);
                chaseBoard.setGuardian(boss);
                Cell from = chaseGame.player();
                require(chaseGame.move(0, 1), boss.name + " chase test move succeeds");
                chaseBoard.onMoved(from, 0, 1);
                same(new Cell(0, 7), chaseBoard.guardianTarget(boss),
                        boss.name + " advances two corridor tiles per player move");
            }
            require(cross.warning().contains("cross-shaped"), "Temperance has its own warning");
            Cell trappedScreenshotPosition = BossApp.Level.MEDIUM_5.maze.start();
            BossApp.BossAttack screenshotCross = BossApp.BossAttack.create(
                    BossApp.Boss.TEMPERANCE, BossApp.Level.MEDIUM_5.maze, trappedScreenshotPosition,
                    new Cell(0, 1));
            require(screenshotCross.hits(trappedScreenshotPosition),
                    "Temperance still threatens the player in the trapped screenshot position");
            Cell shortestExitStep = new BfsFinder().path(BossApp.Level.MEDIUM_5.maze,
                    trappedScreenshotPosition, BossApp.Level.MEDIUM_5.maze.exit()).get(1);
            require(!screenshotCross.hits(shortestExitStep),
                    "the safe Temperance step follows a shortest route to the exit");
            require(!screenshotCross.warning().contains("cyan"),
                    "Temperance no longer reveals the safe dodge tile");

            Maze temperanceMaze = new Maze("S...E", ".....", ".....", ".....", ".....");
            GameState temperanceGame = new GameState(temperanceMaze, new BfsFinder());
            BossApp temperanceApp = new BossApp(
                    temperanceGame, SoundPlayer.silent(), BossApp.Level.MEDIUM_5);
            temperanceApp.board().setSize(560, 300);
            for (String move : new String[] {"down", "down", "right"}) press(temperanceApp, move);
            require(temperanceApp.pendingBossAttack() != null,
                    "nearby Temperance warns after three moves: " + temperanceApp.status());
            same(BossApp.Boss.TEMPERANCE, temperanceApp.pendingBossAttack().boss,
                    "nearby Temperance telegraphs a local attack");
            Cell fatalStep = temperanceGame.player().offset(0, -1);
            require(temperanceApp.pendingBossAttack().hits(fatalStep),
                    "the chosen follow-up enters the telegraphed Temperance zone: player="
                            + temperanceGame.player() + ", boss=" + temperanceApp.pendingBossAttack().origin
                            + ", danger=" + temperanceApp.pendingBossAttack().dangerCells);
            press(temperanceApp, "left");
            require(temperanceGame.lost(), "Temperance attack causes game over");
            require(temperanceApp.status().contains("Hit by Temperance"),
                    "the fatal hit belongs to Temperance");
            temperanceApp.board().step(0.2);
            require(temperanceApp.board().bossAttackFrame() >= 0, "fatal attack animation is active");
            require(temperanceApp.board().wallIntroProgress(
                    temperanceMaze.height() - 1, temperanceMaze.width() - 1) < 1,
                    "the last wall is still in its intro animation before restart");
            require(temperanceApp.button("restart").isEnabled()
                    && temperanceApp.button("restart").isVisible(),
                    "Restart remains available after the Temperance hit");
            temperanceApp.button("restart").doClick();
            require(temperanceGame.active(), "Restart button recovers from Temperance's fatal attack");
            require(!temperanceApp.board().bossDefeatActive(),
                    "restart removes the Temperance game-over overlay");
            require(temperanceApp.status().contains("Restarted"),
                    "restart refreshes the status message");
            same(temperanceMaze.start(), temperanceGame.player(), "restart returns to the Medium entrance");
            same(0, temperanceGame.moves(), "restart clears the move count");
            same(null, temperanceApp.pendingBossAttack(), "restart clears Temperance's pending attack");
            same(-1, temperanceApp.board().bossAttackFrame(), "restart clears the attack animation");
            same(temperanceMaze.exit(), temperanceApp.board().guardianTarget(BossApp.Boss.TEMPERANCE),
                    "restart restores Temperance to guarding the exit");
            same(1.0, temperanceApp.board().wallIntroProgress(
                    temperanceMaze.height() - 1, temperanceMaze.width() - 1),
                    "restart displays all maze walls immediately instead of replaying the long intro");
            java.awt.image.BufferedImage resetImage = new java.awt.image.BufferedImage(
                    560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D resetGraphics = resetImage.createGraphics();
            temperanceApp.board().paint(resetGraphics);
            resetGraphics.dispose();

            GameState dodgeGame = new GameState(maze, new BfsFinder());
            BossApp dodgeApp = new BossApp(dodgeGame, SoundPlayer.silent(), BossApp.Level.SUPER_EASY_3);
            BoardView pairedBossBoard = dodgeApp.board();
            java.awt.geom.Point2D.Double hierophantStart =
                    pairedBossBoard.guardianOffset(BossApp.Boss.HIEROPHANT, 0, 0);
            java.awt.geom.Point2D.Double hierophantLater =
                    pairedBossBoard.guardianOffset(BossApp.Boss.HIEROPHANT, 0, 0.6);
            java.awt.geom.Point2D.Double hermitStart =
                    pairedBossBoard.guardianOffset(BossApp.Boss.HERMIT, 1, 0);
            java.awt.geom.Point2D.Double hermitLater =
                    pairedBossBoard.guardianOffset(BossApp.Boss.HERMIT, 1, 0.6);
            require(hierophantStart.y != hierophantLater.y, "Hierophant moves with a measured bob");
            require(hermitStart.x != hermitLater.x && hermitStart.y != hermitLater.y,
                    "Hermit drifts in a different path");
            require(pairedBossBoard.guardianOpacity(BossApp.Boss.HERMIT, 0)
                    != pairedBossBoard.guardianOpacity(BossApp.Boss.HERMIT, 1),
                    "Hermit fades in and out");

            GameState mediumBossGame = new GameState(temperanceMaze, new BfsFinder());
            BossApp mediumBossApp = new BossApp(mediumBossGame, SoundPlayer.silent(), BossApp.Level.MEDIUM_5);
            BoardView mediumBossBoard = mediumBossApp.board();
            java.awt.geom.Point2D.Double temperanceOffset =
                    mediumBossBoard.guardianOffset(BossApp.Boss.TEMPERANCE, 0, 0);
            java.awt.geom.Point2D.Double temperanceLaterOffset =
                    mediumBossBoard.guardianOffset(BossApp.Boss.TEMPERANCE, 0, 0.6);
            require(temperanceOffset.distance(temperanceLaterOffset) > 0.01,
                    "Temperance uses its own subtle floating motion");
            for (String move : new String[] {"down", "down", "right"}) press(mediumBossApp, move);
            require(mediumBossApp.pendingBossAttack() != null,
                    "Medium finale schedules its attack: " + mediumBossApp.status());
            same(BossApp.Boss.TEMPERANCE, mediumBossApp.pendingBossAttack().boss,
                    "Medium finale telegraphs Temperance after three moves");
            mediumBossBoard.step(3.2);
            mediumBossBoard.setSize(560, 300);
            java.awt.image.BufferedImage temperanceImage = new java.awt.image.BufferedImage(
                    560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D temperanceGraphics = temperanceImage.createGraphics();
            mediumBossBoard.paint(temperanceGraphics);
            temperanceGraphics.dispose();

            GameState chaseGame = new GameState(maze, new BfsFinder());
            BossApp chaseApp = new BossApp(chaseGame, SoundPlayer.silent(), BossApp.Level.SUPER_EASY_3);
            BoardView chaseBoard = chaseApp.board();
            Cell exit = maze.exit();
            same(exit, chaseBoard.guardianTarget(BossApp.Boss.HIEROPHANT), "bosses start guarding the exit");
            java.awt.geom.Point2D.Double beforeChase = chaseBoard.guardianPosition(BossApp.Boss.HIEROPHANT);
            List<Cell> chaseRoute = new BfsFinder().path(maze, maze.start(), maze.exit());
            for (int step = 1; step <= 4; step++) {
                Cell previousPlayer = chaseGame.player();
                Cell nextPlayer = chaseRoute.get(step);
                int dr = nextPlayer.row() - previousPlayer.row();
                int dc = nextPlayer.col() - previousPlayer.col();
                require(chaseGame.move(dr, dc), "player follows the open pursuit test route");
                chaseBoard.onMoved(previousPlayer, dr, dc);
                if (step == 1) {
                    require(!exit.equals(chaseBoard.guardianTarget(BossApp.Boss.HIEROPHANT)),
                            "Hierophant starts pursuing after the first player move");
                    require(!exit.equals(chaseBoard.guardianTarget(BossApp.Boss.HERMIT)),
                            "Hermit also pursues instead of pausing");
                }
            }
            require(!exit.equals(chaseBoard.guardianTarget(BossApp.Boss.HIEROPHANT)),
                    "Hierophant follows the player");
            int hierophantDistanceFromExit = new BfsFinder().path(
                    maze, exit, chaseBoard.guardianTarget(BossApp.Boss.HIEROPHANT)).size() - 1;
            require(hierophantDistanceFromExit > 2, "pursuit is no longer leashed near the exit");
            chaseBoard.step(0.2);
            java.awt.geom.Point2D.Double duringChase = chaseBoard.guardianPosition(BossApp.Boss.HIEROPHANT);
            require(duringChase.distance(beforeChase) > 0, "boss sprite glides away from the exit");
            List<Cell> weightedRoute = chaseBoard.dijkstraPath(maze, exit, chaseGame.player(),
                    chaseGame.player(), BossApp.Boss.HIEROPHANT, exit, 1);
            same(exit, weightedRoute.get(0), "Dijkstra route starts at the exit");
            same(chaseGame.player(), weightedRoute.get(weightedRoute.size() - 1),
                    "Dijkstra route targets the player's current cell");
            for (int i = 1; i < weightedRoute.size(); i++) {
                require(maze.neighbours(weightedRoute.get(i - 1)).contains(weightedRoute.get(i)),
                        "Dijkstra route uses only open adjacent tiles");
            }
            Maze openMaze = new Maze("S..", "...", "..E");
            double fortuneColumnCost = chaseBoard.dynamicBossStepCost(BossApp.Boss.FORTUNE,
                    new Cell(0, 0), new Cell(0, 1), new Cell(1, 1), openMaze.exit(), 1);
            double fortuneOtherCost = chaseBoard.dynamicBossStepCost(BossApp.Boss.FORTUNE,
                    new Cell(0, 0), new Cell(0, 1), new Cell(1, 2), openMaze.exit(), 1);
            require(fortuneColumnCost != fortuneOtherCost,
                    "Fortune recalculates route costs based on the player's current position");
            Cell previousTarget = chaseBoard.guardianTarget(BossApp.Boss.HIEROPHANT);
            Cell previousPlayer = chaseGame.player();
            Cell nextPlayer = chaseRoute.get(5);
            int dr = nextPlayer.row() - previousPlayer.row();
            int dc = nextPlayer.col() - previousPlayer.col();
            require(chaseGame.move(dr, dc), "player advances one more tile");
            chaseBoard.onMoved(previousPlayer, dr, dc);
            Cell nextTarget = chaseBoard.guardianTarget(BossApp.Boss.HIEROPHANT);
            require(previousTarget.equals(nextTarget) || maze.neighbours(previousTarget).contains(nextTarget),
                    "boss pursues through open corridors without teleporting");

            dodgeApp.board().setSize(560, 300);
            dodgeApp.board().setBossWarning(area);
            int warningStartFrame = dodgeApp.board().warningFrame();
            dodgeApp.board().step(0.1);
            int warningLaterFrame = dodgeApp.board().warningFrame();
            dodgeApp.board().step(0.2);
            require(warningStartFrame != warningLaterFrame
                    || warningLaterFrame != dodgeApp.board().warningFrame(),
                    "telegraph sprite sheet advances through warning frames");
            java.awt.image.BufferedImage warningImage = new java.awt.image.BufferedImage(
                    560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D warningGraphics = warningImage.createGraphics();
            dodgeApp.board().paint(warningGraphics);
            warningGraphics.dispose();
            dodgeApp.board().onBossAttack(area, area.target, false);
            same(0, dodgeApp.board().bossAttackFrame(), "boss attack animation starts at its first frame");
            dodgeApp.board().step(0.2);
            require(dodgeApp.board().bossAttackFrame() > 0, "Hermit's attack sprite sheet advances");
            require(dodgeApp.board().impactFrame() > 0, "Hermit's impact sprite sheet advances");
            java.awt.image.BufferedImage attackImage = new java.awt.image.BufferedImage(
                    560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D attackGraphics = attackImage.createGraphics();
            dodgeApp.board().paint(attackGraphics);
            attackGraphics.dispose();

            GameState fortuneGame = new GameState(BossApp.Level.EASY_4.maze, new BfsFinder());
            BossApp fortuneApp = new BossApp(fortuneGame, SoundPlayer.silent(), BossApp.Level.EASY_4);
            java.awt.geom.Point2D.Double fortuneStart =
                    fortuneApp.board().guardianOffset(BossApp.Boss.FORTUNE, 0, 0);
            java.awt.geom.Point2D.Double fortuneLater =
                    fortuneApp.board().guardianOffset(BossApp.Boss.FORTUNE, 0, 0.6);
            require(fortuneStart.x != fortuneLater.x && fortuneStart.y != fortuneLater.y,
                    "Fortune orbits like a wheel");
            require(fortuneApp.board().guardianRotation(BossApp.Boss.FORTUNE, 0)
                    != fortuneApp.board().guardianRotation(BossApp.Boss.FORTUNE, 0.6),
                    "Fortune rotates as it moves");
            BossApp.BossAttack fortuneAttack = BossApp.BossAttack.create(
                    BossApp.Boss.FORTUNE, openAttackMaze, new Cell(1, 4), new Cell(1, 2));
            same(BossApp.BossAttack.Pattern.COLUMN, fortuneAttack.pattern,
                    "Fortune telegraphs a column");
            fortuneApp.board().setSize(560, 300);
            fortuneApp.board().onBossAttack(fortuneAttack, fortuneAttack.target, false);
            fortuneApp.board().setSize(560, 300);
            fortuneApp.board().step(0.2);
            require(fortuneApp.board().bossAttackFrame() > 0, "Fortune uses its own attack sprite sheet");
            require(fortuneApp.board().impactFrame() > 0, "Fortune uses its matching impact sprite sheet");
            java.awt.image.BufferedImage fortuneImage = new java.awt.image.BufferedImage(
                    560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D fortuneGraphics = fortuneImage.createGraphics();
            fortuneApp.board().paint(fortuneGraphics);
            fortuneGraphics.dispose();
        });
    }


    // ---- sound -----------------------------------------------------------------------------------------
    // ---- animation state (simulated clock, no window) ---------------------------------------------

    private static void animationChecks() {
        check("H1 trail grows with each step and resets on restart", () -> {
            BossApp a = app("S#E/...");
            same(1, a.board().trailSize(), "only the start at first");
            press(a, "down");
            press(a, "right");
            same(3, a.board().trailSize(), "start + two steps");
            press(a, "up"); // wall: no new trail
            same(3, a.board().trailSize(), "a bump adds no trail");
            press(a, "restart");
            same(1, a.board().trailSize(), "reset");
        });
        check("H2 the displayed player glides to the new square and stops there", () -> {
            BossApp a = app("S#E/...");
            BoardView b = a.board();
            press(a, "down");
            require(b.displayY() < 0.01, "has not moved on screen yet: " + b.displayY());
            b.step(0.016);
            require(b.displayY() > 0.05 && b.displayY() < 0.95, "mid-glide: " + b.displayY());
            for (int i = 0; i < 20; i++) b.step(0.05);
            require(Math.abs(b.displayY() - 1) < 0.001 && Math.abs(b.displayX()) < 0.001, "arrived");
        });
        check("H3 a bump is counted and flashes only the wall that was hit", () -> {
            BossApp a = app("S#E/...");
            BoardView b = a.board();
            press(a, "down");  // (1,0)
            press(a, "right"); // (1,1)
            same(0, b.bumpEvents(), "no bump yet");
            press(a, "up");    // (0,1) is a wall
            same(1, b.bumpEvents(), "bump events");
            require(b.flashing(new Cell(0, 1)), "the bumped wall flashes");
            require(!b.flashing(new Cell(0, 0)), "other cells do not");
            for (int i = 0; i < 10; i++) b.step(0.05);
            require(!b.flashing(new Cell(0, 1)), "the flash fades out");
        });
        check("H4 winning throws confetti that settles; restart clears everything", () -> {
            BossApp a = app("SE");
            BoardView b = a.board();
            same(0, b.particleCount(), "no particles at first");
            press(a, "right");
            require(b.particleCount() > 50, "confetti on victory: " + b.particleCount());
            for (int i = 0; i < 100; i++) b.step(0.05);
            same(0, b.particleCount(), "confetti has settled");
            press(a, "restart");
            same(0, b.particleCount(), "clean after restart");
        });
        check("H5 the board paints without error at several sizes, including mid-animation", () -> {
            for (String fixture : List.of("S#E/...", "SE", "S#E", "S./.E")) {
                BossApp a = app(fixture);
                BoardView b = a.board();
                press(a, "hint");
                press(a, "right");
                press(a, "up");
                for (int w : new int[] {120, 560, 900}) {
                    b.setSize(w, w / 2);
                    for (int i = 0; i < 3; i++) {
                        b.step(0.03);
                        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                                w, w / 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D g = img.createGraphics();
                        b.paint(g);
                        g.dispose();
                    }
                }
            }
        });
        check("H6 the equipped skin stays attached while the player glides", () -> {
            BossApp a = app("S.E/...");
            BoardView board = a.board();
            java.awt.image.BufferedImage skin = BossApp.Skin.CLASSIC.sprite;
            same(skin, board.playerSprite(), "board starts with the equipped sprite");
            require(BossApp.Boss.FORTUNE.sprite.getWidth() > 0
                    && BossApp.Boss.HERMIT.sprite.getHeight() > 0, "new boss sprite assets load");
            board.setSize(560, 300);
            same(0.0, board.playerFacingRotation(), "classic face points right initially");
            press(a, "right");
            board.step(0.03);
            same(skin, board.playerSprite(), "moving does not detach the skin");
            require(board.displayX() > 0 && board.displayX() < 1,
                    "the skinned player is between start and destination during the glide");
            press(a, "down");
            same(Math.PI / 2, board.playerFacingRotation(), "whole skin turns to face down");
            press(a, "left");
            same(Math.PI, board.playerFacingRotation(), "whole skin turns to face left");
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(
                    560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.util.Set<BossApp.SkinMotion> motions = new java.util.HashSet<>();
            for (BossApp.Skin equipped : BossApp.Skin.values()) {
                board.setPlayerSkin(equipped);
                motions.add(equipped.motion);
                java.awt.geom.Point2D.Double start = board.playerIdleOffset(0);
                java.awt.geom.Point2D.Double later = board.playerIdleOffset(0.5);
                require(start.distance(later) > 0.01, equipped.label + " has its own moving idle animation");
                java.awt.Graphics2D graphics = image.createGraphics();
                board.paint(graphics);
                graphics.dispose();
            }
            same(4, motions.size(), "each unlocked skin has a distinct animation style");
        });
    }

    public static void main(String[] args) {
        System.exit(run(args) == 0 ? 0 : 1);
    }

    public static int passed() { return passed; }

    /** Runs every check of this game and returns how many failed. */
    public static int run(String[] args) {
        passed = 0;
        failed = 0;
        System.out.println("== Boss Run ==");
        System.setProperty("java.awt.headless", "true");
        boolean milestonesOnly = args.length > 0 && args[0].equals("milestones");

        suppliedChecks();
        modelChecks();
        movementChecks();
        if (!milestonesOnly) {
            searchChecks();
            gameRouteChecks();
            uiChecks();
            animationChecks();
        }

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        return failed;
    }
}
