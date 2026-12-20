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
 *   java -cp out maze.RaceChecks              every check
 *   java -cp out maze.RaceChecks milestones   supplied model checks + TODO A, B and the first search case
 */
public final class RaceChecks {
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
            for (Maze maze : List.of(m("S#E/..."), RaceApp.DEMO)) {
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
            same(7, RaceApp.DEMO.width(), "width");
            same(5, RaceApp.DEMO.height(), "height");
            same(c(0, 0), RaceApp.DEMO.start(), "start");
            same(c(3, 6), RaceApp.DEMO.exit(), "exit");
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
            GameState g = new GameState(RaceApp.DEMO, new BfsFinder());
            for (int i = 0; i < 4; i++) require(g.move(1, 0), "step " + i);
            same(c(4, 0), g.player(), "player");
            same(4, g.moves(), "moves");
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
            Maze maze = RaceApp.DEMO;
            validRoute(maze, bfs.path(maze, maze.start(), maze.exit()), maze.start(), maze.exit(), 11);
            same(11, reference(maze, maze.start(), maze.exit()), "oracle");
        });
        check("C8 hint source: every open cell reaches the exit by a shortest route", () -> {
            for (Maze maze : List.of(m("S#E/..."), m("S./.E"), RaceApp.DEMO)) {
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

    private static RaceApp app(String slashRows) { return new RaceApp(game(slashRows), SoundPlayer.silent()); }

    private static RaceApp app(String slashRows, SoundPlayer sound) { return new RaceApp(game(slashRows), sound); }

    private static void press(RaceApp app, String name) { app.action(name).actionPerformed(null); }

    private static void uiChecks() {
        check("E1 hint lifecycle: hint, step clears the marker, hint again, restart clears", () -> {
            RaceApp a = app("S#E/...");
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
            RaceApp a = app("S#E/...");
            press(a, "down");
            press(a, "right");
            press(a, "hint");
            same(c(1, 2), a.hint(), "hint from (1,1)");
            press(a, "up"); // (0,1) is a wall
            same(c(1, 2), a.hint(), "marker stays after a rejected move");
            require(a.status().startsWith("Moves 2"), "count unchanged by the bump: " + a.status());
        });
        check("E3 feature: the hint message names the direction and distance in words", () -> {
            RaceApp a = app("S#E/...");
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
            RaceApp a = app("S#E");
            press(a, "hint");
            require(a.hint() == null, "no marker");
            require(a.status().contains("unreachable"), "message: " + a.status());
        });
        check("E5 hint at the exit says so and keeps the victory state", () -> {
            RaceApp a = app("SE");
            press(a, "right");
            press(a, "hint");
            require(a.hint() == null, "no marker");
            require(a.status().contains("Already at the exit"), "message: " + a.status());
            require(a.status().startsWith("Moves 1"), "count: " + a.status());
        });
        check("E6 keys and buttons agree: same Action behind every key and every button", () -> {
            RaceApp a = app("S#E/...");
            String[][] pairs = {{"UP", "up"}, {"DOWN", "down"}, {"LEFT", "left"}, {"RIGHT", "right"},
                    {"W", "up"}, {"A", "left"}, {"S", "down"}, {"D", "right"},
                    {"H", "hint"}, {"R", "restart"}, {"M", "mute"}};
            for (String[] pair : pairs) {
                Object bound = a.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                        .get(KeyStroke.getKeyStroke(pair[0]));
                same(pair[1], bound, "key binding for " + pair[0]);
                require(a.getActionMap().get(bound) == a.action(pair[1]), "action map for " + pair[1]);
                require(a.button(pair[1]).getAction() == a.action(pair[1]), "button for " + pair[1]);
            }
        });
        check("E7 pressing a key's action and a button's action give the same result", () -> {
            RaceApp viaKey = app("S#E/...");
            RaceApp viaButton = app("S#E/...");
            viaKey.getActionMap().get("down").actionPerformed(null);
            viaButton.button("down").doClick();
            same(viaKey.status(), viaButton.status(), "status after Down");
        });
    }


    // ---- sound -----------------------------------------------------------------------------------------

    private static void soundChecks() {
        check("F1 built-in sounds: every cue has audible 16-bit mono PCM under 1.5 s", () -> {
            SoundPlayer sound = SoundPlayer.silent();
            for (SoundPlayer.Cue cue : SoundPlayer.Cue.values()) {
                byte[] data = sound.sampleData(cue);
                AudioFormat f = sound.sampleFormat(cue);
                require(!sound.fromFile(cue), cue + " should be synthesised");
                same(16, f.getSampleSizeInBits(), cue + " bit depth");
                same(1, f.getChannels(), cue + " channels");
                require(data.length > 0 && data.length / 2 / f.getSampleRate() < 1.5, cue + " length");
                int peak = 0;
                for (int i = 0; i + 1 < data.length; i += 2) {
                    peak = Math.max(peak, Math.abs((short) ((data[i] & 0xFF) | (data[i + 1] << 8))));
                }
                require(peak > 0.05 * 32767 && peak <= 32767, cue + " peak level " + peak);
            }
        });
        check("F2 a WAV in the sounds folder replaces the built-in tone; a bad file falls back", () -> {
            Path dir = Files.createTempDirectory("maze-sounds");
            try {
                AudioFormat fmt = new AudioFormat(22050f, 16, 1, true, false);
                byte[] pcm = new byte[2205 * 2]; // 0.1 s of silence is still a valid file
                for (int i = 0; i < 2205; i++) { pcm[2 * i] = (byte) (i % 50); }
                File good = dir.resolve("step.wav").toFile();
                AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(pcm), fmt, 2205),
                        AudioFileFormat.Type.WAVE, good);
                Files.writeString(dir.resolve("bump.wav"), "this is not audio");
                SoundPlayer sound = new SoundPlayer(dir, false);
                require(sound.fromFile(SoundPlayer.Cue.STEP), "step.wav should be loaded");
                same(pcm.length, sound.sampleData(SoundPlayer.Cue.STEP).length, "loaded size");
                same(22050f, sound.sampleFormat(SoundPlayer.Cue.STEP).getSampleRate(), "sample rate kept");
                require(!sound.fromFile(SoundPlayer.Cue.BUMP), "a corrupt file must fall back");
                require(sound.sampleData(SoundPlayer.Cue.BUMP).length > 0, "fallback tone exists");
                require(sound.warnings().size() == 1, "one warning for the corrupt file: " + sound.warnings());
                require(!sound.fromFile(SoundPlayer.Cue.HINT), "missing file uses the built-in tone");
                require(!sound.hasMusic(), "no music.wav, no music");
            } finally {
                for (File f : dir.toFile().listFiles()) f.delete();
                dir.toFile().delete();
            }
        });
        check("F3 mute flag toggles", () -> {
            SoundPlayer sound = SoundPlayer.silent();
            require(!sound.isMuted(), "starts unmuted");
            sound.setMuted(true);
            require(sound.isMuted(), "muted");
            sound.setMuted(false);
            require(!sound.isMuted(), "unmuted");
        });
        check("F4 every WAV shipped in assets/sounds loads without warnings", () -> {
            Path dir = Path.of("assets", "sounds");
            SoundPlayer sound = new SoundPlayer(dir, false);
            same(List.of(), sound.warnings(), "warnings");
            for (SoundPlayer.Cue cue : SoundPlayer.Cue.values()) {
                boolean present = Files.isRegularFile(dir.resolve(cue.name().toLowerCase() + ".wav"));
                same(present, sound.fromFile(cue), cue + " is loaded exactly when its file exists");
            }
        });
        check("G1 the right cue plays for each game event", () -> {
            Recorder rec = new Recorder();
            RaceApp a = app("S#E/...", rec);
            press(a, "up");            // boundary
            press(a, "right");         // wall
            press(a, "hint");
            press(a, "down");
            press(a, "restart");
            List<SoundPlayer.Cue> expected = List.of(SoundPlayer.Cue.BUMP, SoundPlayer.Cue.BUMP,
                    SoundPlayer.Cue.HINT, SoundPlayer.Cue.STEP, SoundPlayer.Cue.RESTART);
            same(expected, rec.played, "cues");
        });
        check("G2 unreachable hint plays the error cue; the winning move plays only the win cue", () -> {
            Recorder rec = new Recorder();
            press(app("S#E", rec), "hint");
            same(List.of(SoundPlayer.Cue.ERROR), rec.played, "unreachable");
            Recorder rec2 = new Recorder();
            RaceApp a = app("SE", rec2);
            press(a, "right");
            press(a, "right"); // ignored after victory
            press(a, "hint");  // already at the exit
            same(List.of(SoundPlayer.Cue.WIN), rec2.played, "win");
        });
        check("G3 the mute action toggles the player and relabels the button", () -> {
            Recorder rec = new Recorder();
            RaceApp a = app("S#E/...", rec);
            same("Sound: On", a.button("mute").getText(), "label before");
            press(a, "mute");
            require(rec.isMuted(), "player muted");
            same("Sound: Off", a.button("mute").getText(), "label after");
            press(a, "mute");
            require(!rec.isMuted(), "player unmuted");
        });
    }

    // ---- animation state (simulated clock, no window) ---------------------------------------------

    private static void animationChecks() {
        check("H1 trail grows with each step and resets on restart", () -> {
            RaceApp a = app("S#E/...");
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
            RaceApp a = app("S#E/...");
            BoardView b = a.board();
            press(a, "down");
            require(b.displayY() < 0.01, "has not moved on screen yet: " + b.displayY());
            b.step(0.016);
            require(b.displayY() > 0.05 && b.displayY() < 0.95, "mid-glide: " + b.displayY());
            for (int i = 0; i < 20; i++) b.step(0.05);
            require(Math.abs(b.displayY() - 1) < 0.001 && Math.abs(b.displayX()) < 0.001, "arrived");
        });
        check("H3 a bump is counted and flashes only the wall that was hit", () -> {
            RaceApp a = app("S#E/...");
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
            RaceApp a = app("SE");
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
                RaceApp a = app(fixture);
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
    }

    public static void main(String[] args) {
        System.exit(run(args) == 0 ? 0 : 1);
    }

    public static int passed() { return passed; }

    /** Runs every check of this game and returns how many failed. */
    public static int run(String[] args) {
        passed = 0;
        failed = 0;
        System.out.println("== Party Race ==");
        System.setProperty("java.awt.headless", "true");
        boolean milestonesOnly = args.length > 0 && args[0].equals("milestones");

        suppliedChecks();
        modelChecks();
        movementChecks();
        if (!milestonesOnly) {
            searchChecks();
            gameRouteChecks();
            uiChecks();
            soundChecks();
            animationChecks();
        }

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        return failed;
    }
}
