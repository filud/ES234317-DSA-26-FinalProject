/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1
 * 1 - 5026251156 - Bintang Alfa Pramudya (ZOAL7)
 * 2 - 5026251098 - Muhammad Lutfi Aqil Hibatullah (filud)
 * 3 - 5026241169 - Muhammad Fairuz Ahnaf (fairuz-ahnaf)
 */

package maze.coop;

import maze.BfsFinder;
import maze.Cell;
import maze.Maze;
import maze.SoundPlayer;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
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
 *   java -cp out maze.CoopChecks              every check
 *   java -cp out maze.CoopChecks milestones   supplied model checks + TODO A, B and the first search case
 */
public final class CoopChecks {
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

    private static List<Cell> openCells(Maze maze) {
        List<Cell> cells = new ArrayList<>();
        for (int r = 0; r < maze.height(); r++) {
            for (int col = 0; col < maze.width(); col++) {
                if (maze.open(c(r, col))) cells.add(c(r, col));
            }
        }
        return cells;
    }

    /** Both endpoints, every consecutive edge legal, no repeated cell, expected move count. */
    private static void validRoute(Maze maze, List<Cell> route, Cell from, Cell to, int moves) {
        validRoute(maze, route, from, to, moves, false);
    }

    private static void validRoute(Maze maze, List<Cell> route, Cell from, Cell to, int moves,
            boolean pressureDoorOpen) {
        require(!route.isEmpty(), "route must not be empty");
        same(from, route.get(0), "first cell");
        same(to, route.get(route.size() - 1), "last cell");
        same(moves, route.size() - 1, "move count");
        for (int i = 0; i + 1 < route.size(); i++) {
            require(maze.neighbours(route.get(i), pressureDoorOpen).contains(route.get(i + 1)),
                    "step " + i + " is not a legal edge");
        }
        require(new HashSet<>(route).size() == route.size(), "route repeats a cell");
    }

    /**
     * Independent oracle: repeated relaxation of distances until nothing changes.
     * No queue, no parent links. Returns -1 when unreachable.
     */
    private static int reference(Maze maze, Cell from, Cell to) {
        return reference(maze, from, to, false);
    }

    private static int reference(Maze maze, Cell from, Cell to, boolean pressureDoorOpen) {
        if (!maze.open(from, pressureDoorOpen) || !maze.open(to, pressureDoorOpen)) return -1;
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
                        if (maze.open(n, pressureDoorOpen)
                                && dist[n.row()][n.col()] > dist[r][col] + 1) {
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
            for (Maze maze : List.of(m("S#E/..."), CoopApp.DEMO)) {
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
            String[][] bad = {{"S.."}, {"S.", "E"}, {"SSE"}, {"SEE"},
                    {"S1."}, {"S12E"}, {"S11"}, {"S22"}, {"SPP12"},
                    {"SBD1"}, {"SB12"}, {"SBCD1"}, {"SBC12"}};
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
            Maze splitFinishes = m("S12");
            same(c(0, 1), splitFinishes.finish(1), "player 1 finish");
            same(c(0, 2), splitFinishes.finish(2), "player 2 finish");
            require(m("SE").finish(1).equals(m("SE").finish(2)), "legacy E is a shared finish");
            Maze splitStarts = m("S.1/P.2");
            same(c(0, 0), splitStarts.start(1), "player 1 start");
            same(c(1, 0), splitStarts.start(2), "player 2 start");
            require(CoopApp.EASY.hasPressureGate(), "Easy has a pressure gate");
            require(CoopApp.EASY.companionButton() != null, "Easy has a far-side switch");
            require(CoopApp.MEDIUM.hasPressureGate(), "Medium has a pressure gate");
            require(CoopApp.MEDIUM.companionButton() != null, "Medium has a far-side switch");
            require(CoopApp.DEMO.hasPressureGate(), "Hard has a pressure gate");
            require(CoopApp.DEMO.companionButton() != null, "Hard has a far-side switch");
        });
        check("A10 DEMO: 21 x 15 with separate corner starts and finishes", () -> {
            same(21, CoopApp.DEMO.width(), "width");
            same(15, CoopApp.DEMO.height(), "height");
            same(c(0, 0), CoopApp.DEMO.start(GameState.PLAYER_ONE), "player 1 start");
            same(c(14, 0), CoopApp.DEMO.start(GameState.PLAYER_TWO), "player 2 start");
            same(c(0, 20), CoopApp.DEMO.finish(GameState.PLAYER_ONE), "player 1 finish");
            same(c(14, 20), CoopApp.DEMO.finish(GameState.PLAYER_TWO), "player 2 finish");
            require(!CoopApp.DEMO.finish(1).equals(CoopApp.DEMO.finish(2)), "finishes are separate");
            require(!new BfsFinder().path(CoopApp.DEMO, CoopApp.DEMO.start(),
                    CoopApp.DEMO.finish(GameState.PLAYER_TWO), true).isEmpty(), "player 2 finish is reachable");
            require(!new BfsFinder().path(CoopApp.DEMO, CoopApp.DEMO.start(GameState.PLAYER_TWO),
                    CoopApp.DEMO.finish(GameState.PLAYER_TWO), true).isEmpty(), "player 2 start reaches own finish");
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
        check("B5 both players must reach the shared legacy finish before moves stop", () -> {
            GameState g = game("SE");
            require(!g.move(0, -1), "left of start");
            require(!g.move(1, 1), "diagonal");
            same(0, g.moves(), "moves before");
            require(g.move(0, 1), "player 1 reaches the finish");
            require(!g.won(), "player 2 has not reached the finish");
            require(g.move(GameState.PLAYER_TWO, 0, 1), "player 2 reaches the finish");
            require(g.won(), "both players finished");
            same(2, g.moves(), "moves after completion");
            require(!g.move(0, -1), "leaving the exit after victory");
            require(!g.move(0, 1), "moving right after victory");
            require(!g.move(1, 0), "moving down after victory");
            same(c(0, 1), g.player(), "player stays on the exit");
            same(2, g.moves(), "moves still 2");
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
        check("B7 DEMO initializes each player in their own left corner", () -> {
            GameState g = new GameState(CoopApp.DEMO, new BfsFinder());
            same(c(0, 0), g.player(GameState.PLAYER_ONE), "player 1");
            same(c(14, 0), g.player(GameState.PLAYER_TWO), "player 2");
            require(!g.route(GameState.PLAYER_ONE).isEmpty(), "player 1 route");
            require(!g.route(GameState.PLAYER_TWO).isEmpty(), "player 2 route");
            same(0, g.moves(), "initial moves");
        });
        check("B9 Easy and Medium are no harder than the current Hard maze", () -> {
            for (int player : new int[] {GameState.PLAYER_ONE, GameState.PLAYER_TWO}) {
                GameState easy = new GameState(CoopApp.EASY, new BfsFinder());
                GameState medium = new GameState(CoopApp.MEDIUM, new BfsFinder());
                GameState hard = new GameState(CoopApp.DEMO, new BfsFinder());
                int easyMoves = new BfsFinder().path(CoopApp.EASY,
                        CoopApp.EASY.start(player), CoopApp.EASY.finish(player), true).size() - 1;
                int mediumMoves = new BfsFinder().path(CoopApp.MEDIUM,
                        CoopApp.MEDIUM.start(player), CoopApp.MEDIUM.finish(player), true).size() - 1;
                int hardMoves = new BfsFinder().path(CoopApp.DEMO,
                        CoopApp.DEMO.start(player), CoopApp.DEMO.finish(player), true).size() - 1;
                require(easyMoves >= 0 && mediumMoves >= 0 && hardMoves >= 0, "all levels are connected");
                require(easyMoves <= mediumMoves, "Easy should not exceed Medium for P" + player);
                require(mediumMoves <= hardMoves, "Medium should not exceed Hard for P" + player
                        + ": " + mediumMoves + " > " + hardMoves);
            }
        });
        check("B10 Medium relay switch lets both players pass and finish",
                () -> cooperativeGateChecks(CoopApp.MEDIUM));
        check("B11 Hard relay switch lets both players pass and finish",
                () -> cooperativeGateChecks(CoopApp.DEMO));
        check("B12 Easy relay switch lets both players pass and finish",
                () -> cooperativeGateChecks(CoopApp.EASY));
        check("B8 each player must occupy their own distinct finish to complete the game", () -> {
            GameState g = game("S..12");
            same(g.player(), g.player(GameState.PLAYER_TWO), "shared start");
            require(g.move(GameState.PLAYER_ONE, 0, 1), "player 1 step 1");
            require(g.move(GameState.PLAYER_ONE, 0, 1), "player 1 step 2");
            require(g.move(GameState.PLAYER_ONE, 0, 1), "player 1 reaches finish 1");
            require(g.atFinish(GameState.PLAYER_ONE), "player 1 is at finish 1");
            require(!g.won(), "player 2 has not reached finish 2");
            for (int i = 0; i < 3; i++) require(g.move(GameState.PLAYER_TWO, 0, 1), "player 2 step " + i);
            require(!g.atFinish(GameState.PLAYER_TWO), "player 2 is on player 1's finish");
            require(!g.won(), "wrong finish does not complete the game");
            require(g.move(GameState.PLAYER_TWO, 0, 1), "player 2 reaches finish 2");
            require(g.atFinish(GameState.PLAYER_TWO), "player 2 is at finish 2");
            require(g.won(), "both players are at their own finishes");
            same(3, g.moves(GameState.PLAYER_ONE), "player 1 move count");
            same(4, g.moves(GameState.PLAYER_TWO), "player 2 move count");
            same(7, g.moves(), "total moves");
            require(!g.move(GameState.PLAYER_ONE, 0, -1), "game stops after both finish");
            g.reset();
            same(c(0, 0), g.player(GameState.PLAYER_ONE), "player 1 reset");
            same(c(0, 0), g.player(GameState.PLAYER_TWO), "player 2 reset");
            same(0, g.moves(), "total moves reset");
            require(!g.won(), "completion reset");
        });
    }

    private static void cooperativeGateChecks(Maze maze) {
        GameState g = new GameState(maze, new BfsFinder());
        Cell button = maze.pressureButton();
        Cell relay = maze.companionButton();
        Cell door = maze.pressureDoor();
        BfsFinder bfs = new BfsFinder();
        require(Math.abs(button.row() - door.row()) + Math.abs(button.col() - door.col()) > 1,
                "first switch is away from the door");
        require(Math.abs(relay.row() - door.row()) + Math.abs(relay.col() - door.col()) > 1,
                "relay switch is away from the door");
        require(!g.pressureDoorOpen(), "door starts closed");
        require(bfs.path(maze, g.player(GameState.PLAYER_ONE),
                maze.finish(GameState.PLAYER_ONE), false).isEmpty(), "closed door blocks finish");
        require(bfs.path(maze, g.player(GameState.PLAYER_TWO),
                relay, false).isEmpty(), "player 2 cannot reach relay without help");

        List<Cell> toButton = g.route(GameState.PLAYER_ONE);
        same(button, toButton.get(toButton.size() - 1), "hint leads to first switch");
        for (int i = 1; i < toButton.size(); i++) {
            Cell from = toButton.get(i - 1);
            Cell to = toButton.get(i);
            require(g.move(GameState.PLAYER_ONE, to.row() - from.row(), to.col() - from.col()),
                    "player 1 reaches first switch");
        }
        require(g.pressureButtonPressed(button) && g.pressureDoorOpen(), "first switch opens door");

        List<Cell> toRelay = g.route(GameState.PLAYER_TWO);
        same(relay, toRelay.get(toRelay.size() - 1), "player 2 is guided to the far-side relay");
        require(toRelay.contains(door), "player 2 must pass through the door to reach relay");
        for (int i = 1; i < toRelay.size(); i++) {
            Cell from = toRelay.get(i - 1);
            Cell to = toRelay.get(i);
            require(g.move(GameState.PLAYER_TWO, to.row() - from.row(), to.col() - from.col()),
                    "player 2 crosses and reaches the relay");
            require(g.pressureDoorOpen(), "player 1 keeps the door open until the relay is held");
        }
        same(relay, g.player(GameState.PLAYER_TWO), "player 2 holds the far-side switch");
        require(g.pressureButtonPressed(relay), "relay switch is pressed");
        require(g.mustHoldRelay(GameState.PLAYER_TWO), "player 2 must hold relay until player 1 crosses");
        Cell blockedStep = maze.neighbours(relay, g.pressureDoorOpen()).get(0);
        require(!g.move(GameState.PLAYER_TWO, blockedStep.row() - relay.row(),
                blockedStep.col() - relay.col()), "relay cannot be released before partner passes");
        same(relay, g.player(GameState.PLAYER_TWO), "player 2 remains on relay");

        List<Cell> playerOneRoute = g.route(GameState.PLAYER_ONE);
        same(maze.finish(GameState.PLAYER_ONE), playerOneRoute.get(playerOneRoute.size() - 1),
                "player 1 can route to finish while player 2 holds relay");
        require(playerOneRoute.contains(door), "player 1 must pass through the door");
        for (int i = 1; i < playerOneRoute.size(); i++) {
            Cell from = playerOneRoute.get(i - 1);
            Cell to = playerOneRoute.get(i);
            require(g.move(GameState.PLAYER_ONE, to.row() - from.row(), to.col() - from.col()),
                    "player 1 crosses the door and reaches finish");
        }
        require(g.crossedDoor(GameState.PLAYER_ONE), "player 1 crossed the door");
        require(g.atFinish(GameState.PLAYER_ONE), "player 1 finished");
        require(!g.won(), "player 2 still needs to finish");

        require(!g.mustHoldRelay(GameState.PLAYER_TWO), "relay can now be released");
        List<Cell> playerTwoRoute = g.route(GameState.PLAYER_TWO);
        same(maze.finish(GameState.PLAYER_TWO), playerTwoRoute.get(playerTwoRoute.size() - 1),
                "player 2 is guided from relay to finish");
        for (int i = 1; i < playerTwoRoute.size(); i++) {
            Cell from = playerTwoRoute.get(i - 1);
            Cell to = playerTwoRoute.get(i);
            require(g.move(GameState.PLAYER_TWO, to.row() - from.row(), to.col() - from.col()),
                    "player 2 reaches finish");
        }
        require(g.atFinish(GameState.PLAYER_TWO), "player 2 finished");
        require(g.won(), "both players reach their matching finish");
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
        check("C7 Hard gate route matches the oracle", () -> {
            Maze maze = CoopApp.DEMO;
            List<Cell> route = bfs.path(maze, maze.start(1), maze.finish(1), true);
            int expected = reference(maze, maze.start(1), maze.finish(1), true);
            validRoute(maze, route, maze.start(1), maze.finish(1), expected, true);
            same(expected, route.size() - 1, "oracle");
        });
        check("C8 hint source: every open cell reaches the exit by a shortest route", () -> {
            for (Maze maze : List.of(m("S#E/..."), m("S./.E"), CoopApp.DEMO)) {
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

    private static CoopApp app(String slashRows) { return new CoopApp(game(slashRows), SoundPlayer.silent()); }

    private static CoopApp app(String slashRows, SoundPlayer sound) { return new CoopApp(game(slashRows), sound); }

    private static void press(CoopApp app, String name) { app.action(name).actionPerformed(null); }

    private static void uiChecks() {
        check("E1 hint lifecycle: hint, step clears the marker, hint again, restart clears", () -> {
            CoopApp a = app("S#E/...");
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
            CoopApp a = app("S#E/...");
            press(a, "down");
            press(a, "right");
            press(a, "hint");
            same(c(1, 2), a.hint(), "hint from (1,1)");
            press(a, "up"); // (0,1) is a wall
            same(c(1, 2), a.hint(), "marker stays after a rejected move");
            require(a.status().startsWith("Moves 2"), "count unchanged by the bump: " + a.status());
        });
        check("E3 feature: the hint message names the direction and distance in words", () -> {
            CoopApp a = app("S#E/...");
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
            CoopApp a = app("S#E");
            press(a, "hint");
            require(a.hint() == null, "no marker");
            require(a.status().contains("unreachable"), "message: " + a.status());
        });
        check("E5 hint switches to player 2 after player 1 reaches their finish", () -> {
            CoopApp a = app("SE");
            press(a, "right");
            press(a, "hint");
            same(c(0, 1), a.hint(), "hint points to player 2's finish");
            require(a.status().contains("Hint for Player 2"), "message: " + a.status());
            require(a.status().startsWith("Moves 1"), "count: " + a.status());
            press(a, "right-p2");
            require(a.gameState().won(), "both players at their finish");
        });
        check("E6 player 2 has a dedicated orange hint", () -> {
            CoopApp a = app("S.1/P.2");
            press(a, "hint");
            same(c(0, 1), a.hint(), "regular hint marks player 1's next step");
            same(GameState.PLAYER_ONE, a.hintPlayer(), "regular hint belongs to player 1");

            press(a, "hint-p2");
            same(c(1, 1), a.hint(), "player 2 hint marks player 2's next step");
            same(GameState.PLAYER_TWO, a.hintPlayer(), "dedicated hint belongs to player 2");
            require(a.status().contains("Hint for Player 2"), "message: " + a.status());
            require(a.button("hint-p2") != null, "dedicated hint button exists");
            same(new java.awt.Color(0x7DD3FC), BoardView.hintColor(GameState.PLAYER_ONE),
                    "player 1 hint is light blue");
            same(new java.awt.Color(0xFB923C), BoardView.hintColor(GameState.PLAYER_TWO),
                    "player 2 hint is orange");
        });
        check("E7 WASD controls player 1 and arrow keys control player 2", () -> {
            CoopApp a = app("S#E/...");
            String[][] pairs = {{"W", "up"}, {"A", "left"}, {"S", "down"}, {"D", "right"},
                    {"UP", "up-p2"}, {"LEFT", "left-p2"}, {"DOWN", "down-p2"}, {"RIGHT", "right-p2"},
                    {"H", "hint"}, {"J", "hint-p2"}, {"R", "restart"}, {"M", "mute"}};
            for (String[] pair : pairs) {
                Object bound = a.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                        .get(KeyStroke.getKeyStroke(pair[0]));
                same(pair[1], bound, "key binding for " + pair[0]);
                require(a.getActionMap().get(bound) == a.action(pair[1]), "action map for " + pair[1]);
                if (!pair[1].endsWith("-p2") && !List.of("hint", "restart", "mute").contains(pair[1])) {
                    require(a.button(pair[1]).getAction() == a.action(pair[1]), "button for " + pair[1]);
                }
            }
        });
        check("E8 each keyboard layout moves only its assigned player", () -> {
            CoopApp a = app("S#E/...");
            a.getActionMap().get("down").actionPerformed(null);
            a.getActionMap().get("down-p2").actionPerformed(null);
            same(c(1, 0), a.gameState().player(GameState.PLAYER_ONE), "player 1 position");
            same(c(1, 0), a.gameState().player(GameState.PLAYER_TWO), "player 2 position");
            same(1, a.gameState().moves(GameState.PLAYER_ONE), "player 1 moves");
            same(1, a.gameState().moves(GameState.PLAYER_TWO), "player 2 moves");
        });
        check("E9 pressing a key's action and a button's action give the same result", () -> {
            CoopApp viaKey = app("S#E/...");
            CoopApp viaButton = app("S#E/...");
            viaKey.getActionMap().get("down").actionPerformed(null);
            viaButton.button("down").doClick();
            same(viaKey.status(), viaButton.status(), "status after Down");
        });
        check("E10 level selector loads Easy, Medium, and Hard and resets players", () -> {
            CoopApp a = app("S#E/...");
            require(!a.levelSelector().isFocusable(), "level selector must not capture movement keys");
            a.levelSelector().setSelectedItem("Easy");
            same("Easy", a.currentLevel(), "selected level");
            require(a.gameState().maze() == CoopApp.EASY, "Easy maze loaded");
            same(c(0, 0), a.gameState().player(GameState.PLAYER_ONE), "Easy player 1 start");
            same(c(4, 0), a.gameState().player(GameState.PLAYER_TWO), "Easy player 2 start");
            a.getActionMap().get("right").actionPerformed(null);
            a.levelSelector().setSelectedItem("Medium");
            same("Medium", a.currentLevel(), "selected level");
            require(a.gameState().maze() == CoopApp.MEDIUM, "Medium maze loaded");
            same(0, a.gameState().moves(), "level change resets the move count");
            a.levelSelector().setSelectedItem("Hard");
            same("Hard", a.currentLevel(), "selected level");
            require(a.gameState().maze() == CoopApp.DEMO, "Hard reuses the current maze");
        });
        check("E11 player 2 can move up and down with arrow-key actions", () -> {
            CoopApp a = app("S.1/P.2");
            a.getActionMap().get("up-p2").actionPerformed(null);
            same(c(0, 0), a.gameState().player(GameState.PLAYER_TWO), "player 2 moves up");
            a.getActionMap().get("down-p2").actionPerformed(null);
            same(c(1, 0), a.gameState().player(GameState.PLAYER_TWO), "player 2 moves down");
            same(2, a.gameState().moves(GameState.PLAYER_TWO), "player 2 move count");
        });
    }


    // ---- sound -----------------------------------------------------------------------------------------
    // ---- animation state (simulated clock, no window) ---------------------------------------------

    private static void animationChecks() {
        check("H1 trail grows with each step and resets on restart", () -> {
            CoopApp a = app("S#E/...");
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
            CoopApp a = app("S#E/...");
            BoardView b = a.board();
            press(a, "down");
            require(b.displayY() < 0.01, "has not moved on screen yet: " + b.displayY());
            b.step(0.016);
            require(b.displayY() > 0.05 && b.displayY() < 0.95, "mid-glide: " + b.displayY());
            for (int i = 0; i < 20; i++) b.step(0.05);
            require(Math.abs(b.displayY() - 1) < 0.001 && Math.abs(b.displayX()) < 0.001, "arrived");
        });
        check("H3 a bump is counted and flashes only the wall that was hit", () -> {
            CoopApp a = app("S#E/...");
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
            CoopApp a = app("SE");
            BoardView b = a.board();
            same(0, b.particleCount(), "no particles at first");
            press(a, "right");
            same(4, b.particleCount(), "one player move only leaves movement particles");
            press(a, "right-p2");
            require(b.particleCount() > 50, "confetti on victory: " + b.particleCount());
            for (int i = 0; i < 100; i++) b.step(0.05);
            same(0, b.particleCount(), "confetti has settled");
            press(a, "restart");
            same(0, b.particleCount(), "clean after restart");
        });
        check("H5 the board paints without error at several sizes, including mid-animation", () -> {
            for (String fixture : List.of("S#E/...", "SE", "S#E", "S./.E", "S12", "S#1/..2")) {
                CoopApp a = app(fixture);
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
            CoopApp medium = new CoopApp(new GameState(CoopApp.MEDIUM, new BfsFinder()), SoundPlayer.silent());
            BoardView board = medium.board();
            board.setSize(900, 500);
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(
                    900, 500, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D graphics = image.createGraphics();
            board.paint(graphics);
            graphics.dispose();
            for (Cell cell : medium.gameState().route(GameState.PLAYER_ONE).subList(1,
                    medium.gameState().route(GameState.PLAYER_ONE).size())) {
                Cell current = medium.gameState().player(GameState.PLAYER_ONE);
                require(medium.gameState().move(GameState.PLAYER_ONE,
                        cell.row() - current.row(), cell.col() - current.col()), "reach the switch for painting");
            }
            require(medium.gameState().pressureDoorOpen(), "switch opens gate for the open-state paint");
            graphics = image.createGraphics();
            board.paint(graphics);
            graphics.dispose();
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
        System.out.println("== Co-op Gate ==");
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
