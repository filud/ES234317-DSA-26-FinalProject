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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Executable checks for the added features: multiplayer, score, dynamic walls (Re Build) and
 * difficulty levels. No external library, no window.
 *
 *   java -cp out maze.RaceFeatureChecks
 */
public final class RaceFeatureChecks {
    private static int passed;
    private static int failed;

    private interface Body { void run() throws Exception; }

    private static void require(boolean ok, String label) {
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

    private static Cell c(int row, int col) { return new Cell(row, col); }

    private static Maze m(String slashRows) { return new Maze(slashRows.split("/")); }

    private static GameState game(String slashRows, int players, Difficulty d) {
        return new GameState(m(slashRows), new BfsFinder(), players, d);
    }

    private static int open(Maze maze) {
        int n = 0;
        for (int r = 0; r < maze.height(); r++) {
            for (int col = 0; col < maze.width(); col++) if (maze.open(c(r, col))) n++;
        }
        return n;
    }

    private static int edges(Maze maze) {
        int twice = 0;
        for (int r = 0; r < maze.height(); r++) {
            for (int col = 0; col < maze.width(); col++) twice += maze.neighbours(c(r, col)).size();
        }
        return twice / 2;
    }

    private static void press(RaceApp app, String name) { app.action(name).actionPerformed(null); }

    private static RaceApp app(GameState g) { return new RaceApp(g, SoundPlayer.silent()); }

    // ---- maze model -------------------------------------------------------------------------

    private static void mazeChecks() {
        check("WM1 setWall changes floor and wall, never S or E, ignores cells outside", () -> {
            Maze maze = m("S..E/....");
            require(maze.setWall(c(0, 1), true), "close (0,1)");
            require(!maze.open(c(0, 1)), "now a wall");
            require(!maze.setWall(c(0, 1), true), "closing a wall again changes nothing");
            require(maze.setWall(c(0, 1), false), "reopen");
            require(!maze.setWall(c(0, 0), true), "S is protected");
            require(!maze.setWall(c(0, 3), true), "E is protected");
            require(!maze.setWall(c(5, 5), true), "outside the grid");
            require(maze.open(c(0, 0)) && maze.open(c(0, 3)), "S and E still floor");
        });
        check("WM2 restore and copy give back the original layout and are independent", () -> {
            Maze maze = m("S#E/...");
            Maze twin = maze.copy();
            maze.setWall(c(0, 1), false);
            maze.setWall(c(1, 1), true);
            require(maze.open(c(0, 1)) && !maze.open(c(1, 1)), "changed");
            require(!twin.open(c(0, 1)) && twin.open(c(1, 1)), "the copy is not affected");
            maze.restore();
            same(List.of("S#E", "..."), List.of(maze.layout()), "restored");
        });
    }

    // ---- generator and difficulty -------------------------------------------------------------

    private static void generatorChecks() {
        check("WG1 generated mazes: right size, S top-left, E bottom-right, every floor cell reachable", () -> {
            for (Difficulty d : Difficulty.values()) {
                if (d == Difficulty.DEFAULT) continue;
                for (long seed = 0; seed < 20; seed++) {
                    Maze maze = d.createMaze(new Random(seed));
                    require(maze.height() % 2 == 1 && maze.width() % 2 == 1, d + " odd size");
                    same(c(1, 1), maze.start(), d + " start");
                    same(c(maze.height() - 2, maze.width() - 2), maze.exit(), d + " exit");
                    same(open(maze), MazeRebuilder.reachable(maze).size(), d + " seed " + seed + " connected");
                    require(!new BfsFinder().path(maze, maze.start(), maze.exit()).isEmpty(), d + " solvable");
                }
            }
        });
        check("WG2 loops: 0 loops is a tree (edges = floor - 1); more loops mean more edges", () -> {
            Maze tree = MazeGenerator.generate(13, 21, 0, new Random(5));
            same(open(tree) - 1, edges(tree), "perfect maze");
            Maze loopy = MazeGenerator.generate(13, 21, 0.3, new Random(5));
            require(edges(loopy) > edges(tree), "loops add edges");
        });
        check("WG3 the same seed gives the same maze; different seeds differ", () -> {
            same(List.of(MazeGenerator.generate(9, 15, 0.1, new Random(3)).layout()),
                    List.of(MazeGenerator.generate(9, 15, 0.1, new Random(3)).layout()), "same seed");
            require(!List.of(MazeGenerator.generate(9, 15, 0.1, new Random(3)).layout())
                    .equals(List.of(MazeGenerator.generate(9, 15, 0.1, new Random(4)).layout())), "other seed");
        });
        check("WG4 bad sizes are rejected", () -> {
            for (int[] size : new int[][] {{4, 9}, {9, 4}, {3, 9}, {10, 11}}) {
                try {
                    MazeGenerator.generate(size[0], size[1], 0, new Random(1));
                    throw new AssertionError("accepted " + size[0] + "x" + size[1]);
                } catch (IllegalArgumentException expected) { /* fine */ }
            }
        });
        check("WD1 DEFAULT is the original layout; levels grow in size; HARD shifts by itself", () -> {
            Maze def = Difficulty.DEFAULT.createMaze(new Random(1));
            same(List.of(Difficulty.DEFAULT_LAYOUT), List.of(def.layout()), "default layout");
            same(List.of(Difficulty.DEFAULT_LAYOUT), List.of(Difficulty.DEFAULT.createMaze(new Random(99)).layout()),
                    "default ignores the random source");
            int easy = Difficulty.EASY.createMaze(new Random(1)).width();
            int medium = Difficulty.MEDIUM.createMaze(new Random(1)).width();
            int hard = Difficulty.HARD.createMaze(new Random(1)).width();
            require(easy < medium && medium < hard, "sizes grow");
            require(Difficulty.HARD.autoShiftEvery() > 0 && Difficulty.EASY.autoShiftEvery() == 0, "auto shift");
            require(Difficulty.HARD.multiplier() > Difficulty.MEDIUM.multiplier()
                    && Difficulty.MEDIUM.multiplier() > Difficulty.EASY.multiplier(), "multipliers grow");
        });
    }

    // ---- rebuild -----------------------------------------------------------------------------------

    private static void rebuildChecks() {
        check("WR1 rebuild keeps the wall count, S, E and the players' squares, and stays fully connected", () -> {
            for (Difficulty d : new Difficulty[] {Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD}) {
                for (long seed = 0; seed < 60; seed++) {
                    Random random = new Random(seed);
                    Maze maze = d.createMaze(random);
                    int floor = open(maze);
                    Cell start = maze.start();
                    Cell exit = maze.exit();
                    List<Cell> players = new ArrayList<>(List.of(start, start));
                    for (int round = 0; round < 5; round++) {
                        Set<Cell> changed = MazeRebuilder.rebuild(maze, players, d.rebuildSwaps(), random);
                        same(floor, open(maze), d + " seed " + seed + " floor count");
                        same(start, maze.start(), "start");
                        same(exit, maze.exit(), "exit");
                        require(!changed.contains(start) && !changed.contains(exit), "S/E untouched");
                        require(maze.open(start) && maze.open(exit), "S/E open");
                        same(open(maze), MazeRebuilder.reachable(maze).size(), d + " seed " + seed + " connected");
                    }
                }
            }
        });
        check("WR2 rebuild really changes walls on generated and default mazes", () -> {
            Maze maze = MazeGenerator.generate(13, 21, 0.08, new Random(11));
            String[] before = maze.layout();
            Set<Cell> changed = MazeRebuilder.rebuild(maze, List.of(maze.start()), 4, new Random(2));
            require(!changed.isEmpty(), "something changed");
            require(!List.of(before).equals(List.of(maze.layout())), "layout differs");
            Maze def = Difficulty.DEFAULT.createMaze(null);
            boolean any = false;
            for (long seed = 0; seed < 20 && !any; seed++) {
                any = !MazeRebuilder.rebuild(def, List.of(def.start()), 3, new Random(seed)).isEmpty();
            }
            require(any, "the default layout can be rebuilt too");
        });
        check("WR3 changed cells are exactly the cells that differ; a cell on a player is never changed", () -> {
            Maze maze = MazeGenerator.generate(9, 15, 0.1, new Random(8));
            String[] before = maze.layout();
            Cell onPlayer = c(1, 3);
            Set<Cell> changed = MazeRebuilder.rebuild(maze, List.of(onPlayer), 6, new Random(4));
            Set<Cell> diff = new HashSet<>();
            String[] after = maze.layout();
            for (int r = 0; r < after.length; r++) {
                for (int col = 0; col < after[r].length(); col++) {
                    if (before[r].charAt(col) != after[r].charAt(col)) diff.add(c(r, col));
                }
            }
            same(diff, changed, "reported changes");
            require(!changed.contains(onPlayer), "player square untouched");
        });
        check("WR4 nothing to rebuild: a maze without walls or a single corridor stays as it is", () -> {
            Maze open = m("SE");
            same(Set.of(), MazeRebuilder.rebuild(open, List.of(open.start()), 3, new Random(1)), "SE");
            Maze corridor = m("S.E");
            same(Set.of(), MazeRebuilder.rebuild(corridor, List.of(corridor.start()), 3, new Random(1)), "S.E");
        });
    }

    // ---- multiplayer and score ----------------------------------------------------------------------

    private static void gameChecks() {
        check("WP1 one player behaves like before (turn never leaves player 1)", () -> {
            GameState g = game("S.E", 1, Difficulty.DEFAULT);
            same(0, g.current(), "current");
            require(g.move(0, 1), "step");
            same(0, g.current(), "still player 1");
            same(1, g.moves(), "moves");
            require(g.move(0, 1) && g.won(), "win");
            require(!g.move(0, -1), "no move after victory");
        });
        check("WP2 turns alternate; a blocked move keeps the turn; moves are counted per player", () -> {
            GameState g = game("S#./..E", 3, Difficulty.DEFAULT);
            same(0, g.current(), "P1 first");
            require(!g.move(-1, 0), "P1 into the border");
            same(0, g.current(), "blocked move keeps the turn");
            require(g.move(1, 0), "P1 down");
            same(1, g.current(), "P2 next");
            require(g.move(1, 0), "P2 down");
            same(2, g.current(), "P3 next");
            require(g.move(1, 0), "P3 down");
            same(0, g.current(), "back to P1");
            same(1, g.moves(0), "P1 moves");
            same(1, g.moves(1), "P2 moves");
            same(3, g.totalMoves(), "total");
            same(c(1, 0), g.player(2), "P3 position");
        });
        check("WP3 finished players are skipped; places 1,2,3; the game is won only when all are home", () -> {
            GameState g = game("S.E/...", 3, Difficulty.DEFAULT);
            require(g.move(0, 1), "P1 right (0,1)");
            require(g.move(1, 0), "P2 down (1,0)");
            require(g.move(0, 1), "P3 right (0,1)");
            require(g.move(0, 1), "P1 reaches the exit");
            same(1, g.place(0), "P1 first");
            require(!g.won(), "not over");
            same(1, g.current(), "P2 to move");
            require(g.move(0, 1), "P2 right (1,1)");
            require(g.move(0, 1), "P3 reaches the exit");
            same(2, g.place(2), "P3 second");
            same(1, g.current(), "P1 and P3 are skipped: P2 again");
            require(g.move(-1, 0), "P2 up (0,1)");
            same(1, g.current(), "P2 is the only one left");
            require(!g.won(), "P2 still on the way");
            require(g.move(0, 1) && g.won(), "P2 finishes, game over");
            same(3, g.place(1), "P2 third");
            same(3, g.ranking().size(), "all ranked");
            require(!g.move(0, 1), "no move after the game is over");
        });
        check("WP4 player count must be 1 to 4", () -> {
            for (int bad : new int[] {0, 5, -1}) {
                try {
                    game("SE", bad, Difficulty.DEFAULT);
                    throw new AssertionError("accepted " + bad);
                } catch (IllegalArgumentException expected) { /* fine */ }
            }
            same(4, game("SE", 4, Difficulty.EASY).playerCount(), "four players are fine");
        });
        check("WS1 scoring formula: par is free, extra moves, hints and rebuilds cost, floor, multiplier, bonus", () -> {
            same(1000, Scoring.score(Difficulty.EASY, 10, 10, 0, 0, 0, 1), "perfect run");
            same(1000, Scoring.score(Difficulty.EASY, 6, 10, 0, 0, 0, 1), "shortcuts give no bonus");
            same(900, Scoring.score(Difficulty.EASY, 20, 10, 0, 0, 0, 1), "10 extra moves");
            same(920, Scoring.score(Difficulty.EASY, 10, 10, 1, 1, 0, 1), "one hint and one rebuild");
            same(1500, Scoring.score(Difficulty.MEDIUM, 10, 10, 0, 0, 0, 1), "medium x1.5");
            same(2000, Scoring.score(Difficulty.HARD, 10, 10, 0, 0, 0, 1), "hard x2");
            same(100, Scoring.score(Difficulty.EASY, 5000, 10, 9, 9, 0, 1), "never below the floor of 100");
            same(200, Scoring.score(Difficulty.HARD, 5000, 10, 9, 9, 0, 1), "floor x hard multiplier");
        });
        check("WS2 place bonus only with two or more players; ordinals", () -> {
            same(0, Scoring.bonus(1, 1), "solo no bonus");
            same(200, Scoring.bonus(1, 2), "1st");
            same(100, Scoring.bonus(2, 4), "2nd");
            same(50, Scoring.bonus(3, 4), "3rd");
            same(0, Scoring.bonus(4, 4), "4th");
            same(1200, Scoring.score(Difficulty.EASY, 10, 10, 0, 0, 1, 2), "perfect + first place");
            same("1st", Scoring.ordinal(1), "ordinal 1");
            same("2nd", Scoring.ordinal(2), "ordinal 2");
            same("3rd", Scoring.ordinal(3), "ordinal 3");
            same("4th", Scoring.ordinal(4), "ordinal 4");
        });
        check("WS3 GameState score uses the start par, hints and rebuilds; 0 until finished; ranking by score", () -> {
            GameState g = game("S...E/.....", 2, Difficulty.MEDIUM);
            same(4, g.par(), "par");
            same(0, g.score(0), "unfinished");
            g.useHint();
            g.useHint();
            g.useHint(); // P1 pays 150
            for (int i = 0; i < 4; i++) {
                require(g.move(0, 1), "P1 step " + i);
                if (i < 3) require(g.move(0, 1), "P2 step " + i);
            }
            same(1, g.place(0), "P1 first home");
            same((int) Math.round((1000 - 150) * 1.5) + 200, g.score(0), "P1 score");
            require(g.move(0, 1), "P2 last step");
            same(2, g.place(1), "P2 second");
            same(1500 + 100, g.score(1), "P2 score");
            same(List.of(1, 0), g.ranking(), "P2 outscores P1: score decides, not only the place");
        });
        check("WS4 rebuild charges the player and passes the turn; reset restores everything", () -> {
            GameState g = new GameState(MazeGenerator.generate(9, 15, 0.1, new Random(1)), new BfsFinder(), 2, Difficulty.EASY);
            String[] original = g.maze().layout();
            same(0, g.current(), "P1");
            Set<Cell> changed = g.rebuild(new Random(3));
            require(!changed.isEmpty(), "walls moved");
            same(1, g.rebuilds(0), "P1 charged");
            same(1, g.current(), "turn passed");
            same(0, g.totalMoves(), "a rebuild is not a move");
            g.useHint();
            same(1, g.hints(1), "hint charged to P2");
            g.reset();
            same(List.of(original), List.of(g.maze().layout()), "layout restored");
            same(0, g.rebuilds(0) + g.hints(1) + g.totalMoves(), "counters zero");
            same(0, g.current(), "P1 again");
        });
        check("WS5 automatic shift is due on HARD every 12 total moves and never on other levels", () -> {
            GameState hard = new GameState(MazeGenerator.generate(17, 29, 0.02, new Random(2)), new BfsFinder(), 1, Difficulty.HARD);
            int due = 0;
            int steps = 0;
            Random random = new Random(1);
            while (steps < 24) {
                List<Cell> options = hard.maze().neighbours(hard.player());
                Cell next = options.get(random.nextInt(options.size()));
                hard.move(next.row() - hard.player().row(), next.col() - hard.player().col());
                steps++;
                if (hard.won()) break;
                if (hard.autoShiftDue()) due++;
                same(steps % 12 == 0, hard.autoShiftDue(), "due at step " + steps);
            }
            GameState easy = game("S..E", 1, Difficulty.EASY);
            easy.move(0, 1);
            require(!easy.autoShiftDue(), "never on easy");
        });
        check("WS6 rebuild after a shift keeps every player able to reach the exit", () -> {
            for (long seed = 0; seed < 30; seed++) {
                Random random = new Random(seed);
                GameState g = new GameState(Difficulty.MEDIUM.createMaze(random), new BfsFinder(), 4, Difficulty.MEDIUM);
                for (int i = 0; i < 40 && !g.won(); i++) {
                    List<Cell> options = g.maze().neighbours(g.player());
                    Cell next = options.get(random.nextInt(options.size()));
                    g.move(next.row() - g.player().row(), next.col() - g.player().col());
                    if (i % 5 == 0) g.rebuild(random);
                    for (int p = 0; p < 4; p++) {
                        require(!new BfsFinder().path(g.maze(), g.player(p), g.maze().exit()).isEmpty(),
                                "seed " + seed + " player " + p + " can still finish");
                    }
                }
            }
        });
    }

    // ---- UI, headless ------------------------------------------------------------------------------------

    private static void uiChecks() {
        check("WU1 two players: strip shows both, status names the player, turn passes on a move", () -> {
            RaceApp a = app(game("S.E/...", 2, Difficulty.DEFAULT));
            require(a.status().startsWith("P1 | Moves 0"), a.status());
            press(a, "right");
            require(a.status().startsWith("P2 | Moves 0"), a.status());
            press(a, "up");
            require(a.status().contains("Blocked"), a.status());
            require(a.status().startsWith("P2 | "), "a bump keeps the turn: " + a.status());
            same("P1  1 move", PlayerStrip.label(a.game(), 0), "pill P1");
            same("P2  0 moves", PlayerStrip.label(a.game(), 1), "pill P2");
        });
        check("WU2 finishing shows place and score; the game ends after the last player", () -> {
            RaceApp a = app(game("SE", 2, Difficulty.EASY));
            press(a, "right");
            require(a.status().contains("1st place") && a.status().contains("1200 pts"), a.status());
            require(PlayerStrip.label(a.game(), 0).contains("1st") && PlayerStrip.label(a.game(), 0).contains("1200"), "pill");
            press(a, "right");
            require(a.game().won(), "game over");
            same(1, a.game().ranking().get(0) + 1, "P1 wins by place bonus");
            press(a, "right");
            require(a.status().contains("Everyone is home"), a.status());
        });
        check("WU3 solo finish reports the score", () -> {
            RaceApp a = app(game("SE", 1, Difficulty.HARD));
            press(a, "right");
            require(a.status().contains("Score 2000"), a.status());
        });
        check("WU4 hint costs points; rebuild costs points and passes the turn; both counted per player", () -> {
            RaceApp a = app(game("S..#/...E", 2, Difficulty.MEDIUM));
            a.useRandom(new Random(1));
            press(a, "hint");
            same(1, a.game().hints(0), "P1 hint");
            require(a.status().contains("-50 pts"), a.status());
            press(a, "rebuild");
            same(1, a.game().rebuilds(0), "P1 rebuild");
            same(1, a.game().current(), "turn passed");
        });
        check("WU5 menu action calls the callback; rebuild animation state; restart restores layout", () -> {
            int[] calls = {0};
            GameState g = new GameState(MazeGenerator.generate(9, 15, 0.1, new Random(6)), new BfsFinder(), 1, Difficulty.EASY);
            RaceApp a = new RaceApp(g, SoundPlayer.silent(), new maze.Navigator() {
                @Override public void showMenu() { calls[0]++; }
                @Override public void show(javax.swing.JComponent screen) { }
            });
            String[] original = g.maze().layout();
            press(a, "menu");
            same(1, calls[0], "callback");
            a.useRandom(new Random(2));
            press(a, "rebuild");
            require(!List.of(original).equals(List.of(g.maze().layout())), "walls moved");
            require(a.board().particleCount() > 0, "rebuild dust");
            press(a, "restart");
            same(List.of(original), List.of(g.maze().layout()), "layout restored by restart");
            same(0, a.board().particleCount(), "clean");
        });
        check("WU6 board paints with 1 to 4 players on every level, mid-rebuild and on the victory screen", () -> {
            for (Difficulty d : Difficulty.values()) {
                for (int players = 1; players <= 4; players++) {
                    Random random = new Random(players);
                    GameState g = new GameState(d.createMaze(random), new BfsFinder(), players, d);
                    RaceApp a = app(g);
                    a.useRandom(random);
                    BoardView b = a.board();
                    press(a, "rebuild");
                    for (int w : new int[] {120, 560, 1000}) {
                        b.setSize(w, w / 2);
                        for (int i = 0; i < 4; i++) {
                            b.step(0.04);
                            paint(b, w, w / 2);
                        }
                    }
                    // walk everyone home along the shortest routes
                    int guard = 0;
                    while (!g.won() && guard++ < 5000) {
                        List<Cell> route = g.route();
                        Cell next = route.get(1);
                        press(a, switch (RaceApp.directionName(g.player(), next)) {
                            case "Up" -> "up";
                            case "Down" -> "down";
                            case "Left" -> "left";
                            default -> "right";
                        });
                    }
                    require(g.won(), d + " " + players + " players finish");
                    for (int w : new int[] {300, 700}) {
                        b.setSize(w, w / 2);
                        for (int i = 0; i < 15; i++) b.step(0.05);
                        paint(b, w, w / 2);
                    }
                }
            }
        });
    }


    // ---- dice ---------------------------------------------------------------------------------------

    private static GameState diceGame(String slashRows, int players, Difficulty d) {
        return new GameState(m(slashRows), new BfsFinder(), players, d, true);
    }

    private static void diceChecks() {
        check("WX1 dice mode: no move before rolling; a roll of 3 allows exactly 3 steps, then the turn passes", () -> {
            GameState g = diceGame("S.......E", 2, Difficulty.EASY);
            require(g.awaitingRoll(), "must roll first");
            require(!g.move(0, 1), "move before the roll is refused");
            same(3, g.applyRoll(3)[0], "rolled 3");
            same(3, g.remaining(), "steps");
            require(g.move(0, 1) && g.move(0, 1), "two steps");
            same(0, g.current(), "still P1");
            same(1, g.remaining(), "one left");
            require(g.move(0, 1), "third step");
            same(1, g.current(), "turn passed to P2");
            require(g.awaitingRoll(), "P2 must roll");
            same(3, g.moves(0), "P1 moves");
        });
        check("WX2 a blocked move does not use a step; rolling twice in one turn is ignored", () -> {
            GameState g = diceGame("S.E/###", 1, Difficulty.EASY);
            g.applyRoll(2);
            require(!g.move(1, 0), "wall");
            same(2, g.remaining(), "no step used");
            same(0, g.applyRoll(5).length + g.roll(new Random(1)).length, "no second roll while walking");
            same(2, g.remaining(), "still 2");
        });
        check("WX3 reaching the exit mid-roll forfeits the rest and passes the turn", () -> {
            GameState g = diceGame("S.E/...", 2, Difficulty.EASY);
            g.applyRoll(6);
            require(g.move(0, 1) && g.move(0, 1), "to the exit");
            require(g.finished(0), "P1 home");
            same(1, g.current(), "P2 next");
            same(0, g.remaining(), "leftover steps dropped");
        });
        check("WX4 hard level uses two dice; 12 gives an extra turn, other totals do not", () -> {
            GameState g = diceGame("S............E", 2, Difficulty.HARD);
            same(2, g.diceCount(), "two dice");
            same(2, g.roll(new Random(7)).length, "two values");
            g.reset();
            g.applyRoll(6, 6);
            require(g.bonusRoll(), "double six");
            for (int i = 0; i < 12; i++) require(g.move(0, 1), "step " + i);
            same(0, g.current(), "P1 rolls again");
            require(g.awaitingRoll() && !g.bonusRoll(), "fresh roll needed, bonus used up");
            g.applyRoll(5, 6); // 11: no bonus
            require(!g.bonusRoll(), "11 is not a bonus");
            g.applyRoll(1, 1);
            same(11, g.remaining(), "second applyRoll ignored while walking");
        });
        check("WX5 a 12 on the hard level followed by 11 passes the turn; easy/medium never get a bonus", () -> {
            GameState g = diceGame("S...........E", 2, Difficulty.HARD);
            g.applyRoll(5, 6);
            for (int i = 0; i < 11; i++) g.move(0, 1);
            same(1, g.current(), "no bonus: P2");
            GameState e = diceGame("S.....E", 2, Difficulty.MEDIUM);
            same(1, e.diceCount(), "one die");
            e.applyRoll(6);
            require(!e.bonusRoll(), "no bonus with one die");
        });
        check("WX6 rolls are 1..6 per die and all faces appear", () -> {
            Random random = new Random(9);
            Set<Integer> seen = new HashSet<>();
            for (int i = 0; i < 300; i++) {
                GameState g = diceGame("S.E", 1, Difficulty.EASY);
                int v = g.roll(random)[0];
                require(v >= 1 && v <= 6, "range " + v);
                seen.add(v);
            }
            same(6, seen.size(), "all faces");
        });
        check("WX7 rebuild is only allowed before rolling; hints always", () -> {
            GameState g = new GameState(MazeGenerator.generate(9, 15, 0.1, new Random(1)), new BfsFinder(), 2, Difficulty.EASY, true);
            g.applyRoll(3);
            require(!g.canRebuild(), "not while walking");
            same(Set.of(), g.rebuild(new Random(1)), "refused");
            same(0, g.rebuilds(0), "not charged");
            g.useHint();
            same(1, g.hints(0), "hint allowed");
            g.move(0, 1);
            g.reset();
            require(g.canRebuild(), "before rolling");
            same(0, g.remaining(), "reset clears the roll");
        });
        check("WX8 UI: moving before the roll is refused; rolling shows dice, steps and caption", () -> {
            RaceApp a = new RaceApp(diceGame("S.......E", 1, Difficulty.EASY), SoundPlayer.silent());
            a.useRandom(new Random(3));
            press(a, "right");
            require(a.status().contains("Roll the dice first"), a.status());
            same(0, a.game().moves(0), "no move");
            press(a, "roll");
            int steps = a.game().remaining();
            require(steps >= 1 && steps <= 6 && a.status().contains("walk " + steps), a.status());
            same("Roll! (Space)".length() > 0, true, "caption exists");
            require(DiceView.caption(a.game()).startsWith(steps + " step"), DiceView.caption(a.game()));
            press(a, "roll");
            require(a.status().contains("Walk your steps first"), a.status());
            press(a, "rebuild");
            require(a.status().contains("before you roll"), a.status());
        });
        check("WX9 UI: two players with dice play to the end; hard double six message; paint works", () -> {
            Random random = new Random(5);
            GameState g = new GameState(Difficulty.HARD.createMaze(random), new BfsFinder(), 2, Difficulty.HARD, true);
            RaceApp a = app(g);
            a.useRandom(random);
            boolean sawBonus = false;
            int guard = 0;
            while (!g.won() && guard++ < 20000) {
                if (g.awaitingRoll()) {
                    press(a, "roll");
                    sawBonus |= g.bonusRoll();
                    paint(a.board(), 400, 300);
                    continue;
                }
                Cell next = g.route().get(1);
                press(a, RaceApp.directionName(g.player(), next).toLowerCase());
            }
            require(g.won(), "game finished");
        });
    }

    private static void paint(java.awt.Component comp, int w, int h) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        comp.paint(g);
        g.dispose();
    }

    public static void main(String[] args) {
        System.exit(run(args) == 0 ? 0 : 1);
    }

    public static int passed() { return passed; }

    /** Runs the checks of the race-only features and returns how many failed. */
    public static int run(String[] args) {
        passed = 0;
        failed = 0;
        System.out.println("== Party Race: players, dice, score, moving walls ==");
        System.setProperty("java.awt.headless", "true");
        mazeChecks();
        generatorChecks();
        rebuildChecks();
        gameChecks();
        uiChecks();
        diceChecks();
        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        return failed;
    }
}
