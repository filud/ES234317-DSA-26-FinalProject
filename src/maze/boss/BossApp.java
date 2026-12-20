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
import maze.Navigator;
import maze.Maze;
import maze.SoundPlayer;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BoxLayout;
import javax.swing.ButtonModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Swing view and controller. Keys and buttons share the same Action objects, so the two input
 * paths cannot disagree. The board and its animations live in {@link BoardView}; sound effects
 * come from {@link SoundPlayer}.
 *
 * Run: java -cp out maze.BossApp [demo|detour|cycle|unreachable|tiny|super-easy[-stage]|easy[-stage]|medium[-stage]|hard[-stage]|merciless]
 */
@SuppressWarnings("serial")
public final class BossApp extends JPanel {
    static final Maze DEMO = new Maze("S..#...", ".#.#.#.", "...#.#.", ".#...#E", ".......");

    enum SkinMotion { BOUNCE, FLOAT, DRIFT, ORBIT }

    enum Skin {
        CLASSIC("Classic", new Color(0x9CC9FF), new Color(0x2457E6),
                "assets/player/skins/00_default_persona.png", 0, SkinMotion.BOUNCE),
        HIEROPHANT("Hierophant", new Color(0xFDE68A), new Color(0x15803D),
                "assets/player/skins/22_hierophant_and_hermit_persona.png", -Math.PI / 2, SkinMotion.FLOAT),
        HERMIT("Hermit", new Color(0xD8B4FE), new Color(0x6D28D9),
                "assets/player/skins/22_hierophant_and_hermit_persona.png", -Math.PI / 2, SkinMotion.DRIFT),
        FORTUNE("Fortune", new Color(0xFBCFE8), new Color(0xDB2777),
                "assets/player/skins/21_fortune_persona.png", -Math.PI / 2, SkinMotion.ORBIT),
        TEMPERANCE("Temperance", new Color(0xC4F1F4), new Color(0x167E91),
                "assets/player/skins/20_temperance_persona.png", -Math.PI / 2, SkinMotion.FLOAT),
        HANGED_MAN("Hanged Man", new Color(0xC4B5FD), new Color(0x5B21B6),
                "assets/player/skins/19_hanged_man_persona.png", -Math.PI / 2, SkinMotion.DRIFT),
        MOON("Moon", new Color(0xBFDBFE), new Color(0x3730A3),
                "assets/player/skins/18_moon_persona.png", -Math.PI / 2, SkinMotion.ORBIT),
        THE_FOOL("The Fool", new Color(0xFDE68A), new Color(0xB45309),
                "assets/player/skins/03_fool_persona.png", -Math.PI / 2, SkinMotion.BOUNCE),
        DEATH("Death", new Color(0xD1D5DB), new Color(0x374151),
                "assets/player/skins/07_death_persona.png", -Math.PI / 2, SkinMotion.DRIFT),
        THE_WORLD("The World", new Color(0xA7F3D0), new Color(0x047857),
                "assets/player/skins/01_world_persona.png", -Math.PI / 2, SkinMotion.ORBIT);

        final String label;
        final Color light;
        final Color dark;
        final BufferedImage sprite;
        final double defaultFacing;
        final SkinMotion motion;

        Skin(String label, Color light, Color dark, String assetPath,
                double defaultFacing, SkinMotion motion) {
            this.label = label;
            this.light = light;
            this.dark = dark;
            this.sprite = loadSprite(assetPath);
            this.defaultFacing = defaultFacing;
            this.motion = motion;
        }

        @Override
        public String toString() { return label; }
    }

    enum Boss {
        HIEROPHANT("Hierophant", "I", new Color(0xFBBF24), Skin.HIEROPHANT,
                "assets/bosses/22_hierophant_and_hermit_boss.png"),
        HERMIT("Hermit", "II", new Color(0xA78BFA), Skin.HERMIT,
                "assets/bosses/22_hierophant_and_hermit_boss.png"),
        FORTUNE("Fortune", "F", new Color(0xF472B6), Skin.FORTUNE,
                "assets/bosses/21_fortune_boss.png"),
        TEMPERANCE("Temperance", "T", new Color(0x67E8D0), Skin.TEMPERANCE,
                "assets/bosses/20_temperance_boss.png"),
        HANGED_MAN("Hanged Man", "H", new Color(0xA78BFA), Skin.HANGED_MAN,
                "assets/bosses/19_hanged_man_boss.png"),
        MOON("Moon", "M", new Color(0x93C5FD), Skin.MOON,
                "assets/bosses/18_moon_boss.png"),
        THE_FOOL("The Fool", "F", new Color(0xFBBF24), Skin.THE_FOOL,
                "assets/bosses/03_fool_boss.png", "the first step of a new journey"),
        DEATH("Death", "D", new Color(0x9CA3AF), Skin.DEATH,
                "assets/bosses/07_death_boss.png", "the end that makes way for change"),
        THE_WORLD("The World", "W", new Color(0x34D399), Skin.THE_WORLD,
                "assets/bosses/01_world_boss.png", "the achievement at the journey's peak");

        final String name;
        final String marker;
        final Color color;
        final Skin skin;
        final BufferedImage sprite;
        final String theme;

        Boss(String name, String marker, Color color, Skin skin, String assetPath) {
            this(name, marker, color, skin, assetPath, null);
        }

        Boss(String name, String marker, Color color, Skin skin, String assetPath, String theme) {
            this.name = name;
            this.marker = marker;
            this.color = color;
            this.skin = skin;
            this.sprite = loadSprite(assetPath);
            this.theme = theme;
        }
    }

    static final class BossAttack {
        enum Pattern { LINE, AREA, COLUMN, CROSS, DIAGONAL, MOON, FOOL, DEATH, WORLD }

        final Boss boss;
        final Pattern pattern;
        final Cell origin;
        final Cell target;
        final List<Cell> dangerCells;

        private BossAttack(Boss boss, Pattern pattern, Cell origin, Cell target, List<Cell> dangerCells) {
            this.boss = boss;
            this.pattern = pattern;
            this.origin = origin;
            this.target = target;
            this.dangerCells = List.copyOf(dangerCells);
        }

        static BossAttack create(Boss boss, Maze maze, Cell player, Cell bossCell) {
            List<Cell> danger = new ArrayList<>();
            Pattern pattern;
            Cell target = player;
            if (boss == Boss.HIEROPHANT) {
                pattern = Pattern.LINE;
                int range = scaledRange(maze, 5, 4, 8);
                int dr = player.row() - bossCell.row();
                int dc = player.col() - bossCell.col();
                if (Math.abs(dr) > Math.abs(dc)) {
                    addRay(maze, danger, bossCell, Integer.signum(dr), 0, range);
                } else {
                    addRay(maze, danger, bossCell, 0, dc == 0 ? 1 : Integer.signum(dc), range);
                }
            } else if (boss == Boss.HERMIT) {
                pattern = Pattern.AREA;
                addLocalArea(maze, danger, bossCell, scaledRange(maze, 2, 7, 4), null);
            } else if (boss == Boss.FORTUNE) {
                pattern = Pattern.COLUMN;
                int range = scaledRange(maze, 4, 5, 7);
                addRay(maze, danger, bossCell, -1, 0, range);
                addRay(maze, danger, bossCell, 1, 0, range);
                int side = player.col() < bossCell.col() ? -1 : 1;
                Cell sideColumn = bossCell.offset(0, side * 2);
                if (maze.open(sideColumn)) {
                    addRay(maze, danger, sideColumn, -1, 0, range);
                    addRay(maze, danger, sideColumn, 1, 0, range);
                }
            } else if (boss == Boss.TEMPERANCE) {
                pattern = Pattern.CROSS;
                int range = scaledRange(maze, 3, 6, 6);
                addRay(maze, danger, bossCell, -1, 0, range);
                addRay(maze, danger, bossCell, 1, 0, range);
                addRay(maze, danger, bossCell, 0, -1, range);
                addRay(maze, danger, bossCell, 0, 1, range);
            } else if (boss == Boss.HANGED_MAN) {
                pattern = Pattern.DIAGONAL;
                int range = scaledRange(maze, 3, 5, 6);
                addDiagonalRay(maze, danger, bossCell, -1, -1, range);
                addDiagonalRay(maze, danger, bossCell, -1, 1, range);
                addDiagonalRay(maze, danger, bossCell, 1, -1, range);
                addDiagonalRay(maze, danger, bossCell, 1, 1, range);
            } else if (boss == Boss.MOON) {
                pattern = Pattern.MOON;
                int forwardRow = Integer.signum(player.row() - bossCell.row());
                int forwardCol = Integer.signum(player.col() - bossCell.col());
                addLocalArea(maze, danger, bossCell, scaledRange(maze, 3, 6, 6),
                        new int[] {forwardRow, forwardCol});
            } else if (boss == Boss.THE_FOOL) {
                pattern = Pattern.FOOL;
                int range = scaledRange(maze, 5, 3, 12);
                addDiagonalRay(maze, danger, bossCell, -1, -1, range);
                addDiagonalRay(maze, danger, bossCell, -1, 1, range);
                addDiagonalRay(maze, danger, bossCell, 1, -1, range);
                addDiagonalRay(maze, danger, bossCell, 1, 1, range);
            } else if (boss == Boss.DEATH) {
                pattern = Pattern.DEATH;
                int forwardRow = Integer.signum(player.row() - bossCell.row());
                int forwardCol = Integer.signum(player.col() - bossCell.col());
                addLocalArea(maze, danger, bossCell, scaledRange(maze, 6, 3, 12),
                        new int[] {forwardRow, forwardCol});
            } else if (boss == Boss.THE_WORLD) {
                pattern = Pattern.WORLD;
                addLocalRing(maze, danger, bossCell, scaledRange(maze, 7, 3, 12));
            } else {
                throw new IllegalArgumentException("Unsupported boss: " + boss);
            }
            if (danger.contains(player)) keepSafeStep(maze, player, bossCell, danger);
            return new BossAttack(boss, pattern, bossCell, target, danger);
        }

        private static int scaledRange(Maze maze, int base, int growthEvery, int maximum) {
            int mapGrowth = Math.max(maze.width(), maze.height()) - 11;
            return Math.min(maximum, base + Math.max(0, mapGrowth) / growthEvery);
        }

        private static void addRay(Maze maze, List<Cell> danger, Cell origin, int dr, int dc, int range) {
            for (int step = 1; step <= range; step++) {
                Cell cell = origin.offset(dr * step, dc * step);
                if (!maze.open(cell)) break;
                danger.add(cell);
            }
        }

        private static void addDiagonalRay(Maze maze, List<Cell> danger, Cell origin,
                int dr, int dc, int range) {
            for (int step = 1; step <= range; step++) {
                Cell cell = origin.offset(dr * step, dc * step);
                Cell cornerA = origin.offset(dr * step, dc * (step - 1));
                Cell cornerB = origin.offset(dr * (step - 1), dc * step);
                if (!maze.open(cell) || !maze.open(cornerA) || !maze.open(cornerB)) break;
                danger.add(cell);
            }
        }

        private static void addLocalArea(Maze maze, List<Cell> danger, Cell origin,
                int range, int[] forward) {
            Map<Cell, Integer> distance = new java.util.HashMap<>();
            java.util.ArrayDeque<Cell> queue = new java.util.ArrayDeque<>();
            distance.put(origin, 0);
            queue.add(origin);
            while (!queue.isEmpty()) {
                Cell current = queue.removeFirst();
                int steps = distance.get(current);
                if (steps == range) continue;
                for (Cell next : maze.neighbours(current)) {
                    if (distance.containsKey(next)) continue;
                    distance.put(next, steps + 1);
                    queue.addLast(next);
                }
            }
            for (Map.Entry<Cell, Integer> entry : distance.entrySet()) {
                Cell cell = entry.getKey();
                if (cell.equals(origin)) continue;
                if (forward != null) {
                    int dr = cell.row() - origin.row();
                    int dc = cell.col() - origin.col();
                    if (dr * forward[0] + dc * forward[1] <= 0) continue;
                }
                danger.add(cell);
            }
        }

        private static void addLocalRing(Maze maze, List<Cell> danger, Cell origin, int range) {
            Map<Cell, Integer> distance = new java.util.HashMap<>();
            java.util.ArrayDeque<Cell> queue = new java.util.ArrayDeque<>();
            distance.put(origin, 0);
            queue.add(origin);
            while (!queue.isEmpty()) {
                Cell current = queue.removeFirst();
                int steps = distance.get(current);
                if (steps == range) continue;
                for (Cell next : maze.neighbours(current)) {
                    if (distance.containsKey(next)) continue;
                    distance.put(next, steps + 1);
                    queue.addLast(next);
                }
            }
            for (Map.Entry<Cell, Integer> entry : distance.entrySet()) {
                int steps = entry.getValue();
                if (steps >= Math.max(1, range - 3)) danger.add(entry.getKey());
            }
        }

        private static void keepSafeStep(Maze maze, Cell player, Cell bossCell, List<Cell> danger) {
            List<Cell> exitRoute = new BfsFinder().path(maze, player, maze.exit());
            Cell escape = null;
            int shortest = Integer.MAX_VALUE;
            for (Cell neighbour : maze.neighbours(player)) {
                if (neighbour.equals(bossCell)) continue;
                int distance = new BfsFinder().path(maze, neighbour, maze.exit()).size();
                if (distance > 0 && distance < shortest) {
                    escape = neighbour;
                    shortest = distance;
                }
            }
            if (escape != null) danger.remove(escape);
        }

        boolean hits(Cell cell) {
            return dangerCells.contains(cell);
        }

        String warning() {
            String patternName = boss == Boss.FORTUNE ? "forked two-column"
                    : pattern == Pattern.CROSS ? "cross-shaped"
                    : pattern == Pattern.DIAGONAL ? "diagonal"
                    : pattern == Pattern.MOON ? "crescent"
                    : pattern == Pattern.FOOL ? "chaotic diagonal"
                    : pattern == Pattern.DEATH ? "deathly wave"
                    : pattern == Pattern.WORLD ? "world-ring"
                    : pattern == Pattern.LINE ? "line" : "area";
            String escapeHint = " Move off the red tiles before the next turn.";
            return boss.name + " is charging a " + patternName + " attack"
                    + (boss.theme == null ? "!" : " themed around " + boss.theme + "!") + escapeHint;
        }
    }

    private static final EnumSet<Skin> UNLOCKED_SKINS = EnumSet.of(Skin.CLASSIC);
    private static Skin selectedSkin = Skin.CLASSIC;

    enum Level {
        SUPER_EASY_1("Super Easy", "super-easy", 1, 3, DEMO),
        SUPER_EASY_2("Super Easy", "super-easy", 2, 3,
                new Maze("S..#...", ".#...#.", "...#.#.", ".#....E", ".......")),
        SUPER_EASY_3("Super Easy", "super-easy", 3, 3,
                new Maze("S...#..", ".##....", "...#.#.", ".#...#E", "......."),
                Boss.HIEROPHANT, Boss.HERMIT),
        EASY_1("Easy", "easy", 1, 4,
                new Maze("S..#....", ".#.#.##.", "...#....", ".###.#..", "...#....", ".#.##.#E", "........")),
        EASY_2("Easy", "easy", 2, 4,
                new Maze("S.#....#", "...#....", "##...##.", "....#...", ".##...#.", "...#.##.", ".#.....E", "........")),
        EASY_3("Easy", "easy", 3, 4, new Maze("S...#.", ".###.#", "...#..", "##.#.#", "...#..", ".##...", "....E.")),
        EASY_4("Easy", "easy", 4, 4, new Maze("S....#.", ".###.#.", "...#...", ".#.#.#.", ".#.....", "###.#..", "...#...", "....E.."),
                Boss.FORTUNE),
        MEDIUM_1("Medium", "medium", 1, 5, wideMaze(11)),
        MEDIUM_2("Medium", "medium", 2, 5, wideMaze(11, 2)),
        MEDIUM_3("Medium", "medium", 3, 5, wideMaze(13, 3)),
        MEDIUM_4("Medium", "medium", 4, 5, wideMaze(13, 4)),
        MEDIUM_5("Medium", "medium", 5, 5, wideMaze(15, 5), 3, Boss.TEMPERANCE),
        HARD_1("Hard", "hard", 1, 6, wideMaze(15)),
        HARD_2("Hard", "hard", 2, 6, wideMaze(15, 2)),
        HARD_3("Hard", "hard", 3, 6, wideMaze(17, 3), 2, Boss.HANGED_MAN),
        HARD_4("Hard", "hard", 4, 6, wideMaze(17, 4)),
        HARD_5("Hard", "hard", 5, 6, wideMaze(19, 5)),
        HARD_6("Hard", "hard", 6, 6, wideMaze(19, 6), 2, Boss.MOON),
        MERCILESS_1("Merciless", "merciless", 1, 10, wideMaze(25, 68)),
        MERCILESS_2("Merciless", "merciless", 2, 10, wideMaze(27, 69)),
        MERCILESS_3("Merciless", "merciless", 3, 10, wideMaze(29, 70)),
        MERCILESS_4("Merciless", "merciless", 4, 10, wideMaze(31, 71), 1, Boss.THE_FOOL),
        MERCILESS_5("Merciless", "merciless", 5, 10, wideMaze(33, 72)),
        MERCILESS_6("Merciless", "merciless", 6, 10, wideMaze(35, 73)),
        MERCILESS_7("Merciless", "merciless", 7, 10, wideMaze(37, 74)),
        MERCILESS_8("Merciless", "merciless", 8, 10, wideMaze(39, 75), 1, Boss.DEATH),
        MERCILESS_9("Merciless", "merciless", 9, 10, wideMaze(41, 76)),
        MERCILESS_10("Merciless", "merciless", 10, 10, wideMaze(43, 77), 1, Boss.THE_WORLD);

        final String difficulty;
        final String slug;
        final int stage;
        final int stageCount;
        final Maze maze;
        final int bossAttackInterval;
        final Boss[] bosses;

        Level(String difficulty, String slug, int stage, int stageCount, Maze maze, Boss... bosses) {
            this(difficulty, slug, stage, stageCount, maze, 4, bosses);
        }

        Level(String difficulty, String slug, int stage, int stageCount, Maze maze,
                int bossAttackInterval, Boss... bosses) {
            this.difficulty = difficulty;
            this.slug = slug;
            this.stage = stage;
            this.stageCount = stageCount;
            this.maze = maze;
            if (bossAttackInterval < 1) throw new IllegalArgumentException("Boss attack interval must be positive.");
            this.bossAttackInterval = bossAttackInterval;
            this.bosses = bosses.clone();
        }

        String displayName() {
            return difficulty + " - Stage " + stage + "/" + stageCount;
        }

        String bossNames() {
            String[] names = Arrays.stream(bosses).map(boss -> boss.name).toArray(String[]::new);
            return String.join(" & ", names);
        }

        String bossThemes() {
            return Arrays.stream(bosses).map(boss -> boss.theme)
                    .filter(theme -> theme != null)
                    .collect(java.util.stream.Collectors.joining("; "));
        }

        String bossMarker() {
            return bosses.length == 1 ? bosses[0].marker : Integer.toString(bosses.length);
        }

        Color bossColor() {
            return bosses[0].color;
        }

        BufferedImage bossSprite() {
            return bosses[0].sprite;
        }

        static Level forMaze(Maze maze) {
            for (Level level : values()) {
                if (level.maze == maze) return level;
            }
            return SUPER_EASY_1;
        }

        static Level forArgument(String name) {
            for (Level level : values()) {
                if (level.slug.equals(name) && level.stage == 1) return level;
                if ((level.slug + "-" + level.stage).equals(name)) return level;
            }
            return null;
        }

        static String[] difficulties() {
            return Arrays.stream(values())
                    .filter(level -> level.stage == 1)
                    .map(level -> level.difficulty)
                    .toArray(String[]::new);
        }

        static Level firstForDifficulty(String difficulty) {
            for (Level level : values()) {
                if (level.stage == 1 && level.difficulty.equals(difficulty)) return level;
            }
            return null;
        }

        static Level[] stagesForDifficulty(String difficulty) {
            return Arrays.stream(values())
                    .filter(level -> level.difficulty.equals(difficulty))
                    .toArray(Level[]::new);
        }

        Level next() {
            Level[] levels = values();
            int index = ordinal();
            return index + 1 < levels.length ? levels[index + 1] : null;
        }
    }

    /** Fixtures from the guide for manual tests; launch one instead of editing DEMO. */
    private static final Map<String, Maze> FIXTURES = Map.of(
            "demo", DEMO,
            "detour", new Maze("S#E", "..."),
            "cycle", new Maze("S.", ".E"),
            "unreachable", new Maze("S#E"),
            "tiny", new Maze("SE"));

    private static Maze wideMaze(int size) {
        return wideMaze(size, 0);
    }

    private static Maze wideMaze(int size, long variation) {
        if (size < 5 || size % 2 == 0) throw new IllegalArgumentException("Maze size must be odd and at least 5.");
        char[][] cells = new char[size][size];
        for (char[] row : cells) Arrays.fill(row, '#');
        carveMaze(cells, new boolean[size][size], 1, 1,
                new Random(0x5EEDL + size * 97L + variation * 7919L));
        cells[0][0] = 'S';
        cells[0][1] = '.';
        cells[size - 2][size - 1] = '.';
        cells[size - 1][size - 1] = 'E';
        String[] initialRows = new String[size];
        for (int r = 0; r < size; r++) initialRows[r] = new String(cells[r]);
        Maze maze = new Maze(initialRows);
        addAlternateRoutes(cells, maze, new Random(0xB4A1D5L + size * 131L + variation * 3571L));
        String[] rows = new String[size];
        for (int r = 0; r < size; r++) rows[r] = new String(cells[r]);
        return new Maze(rows);
    }

    private static void addAlternateRoutes(char[][] cells, Maze maze, Random random) {
        List<Cell> route = new BfsFinder().path(maze, maze.start(), maze.exit());
        List<Cell> routeShortcuts = new ArrayList<>();
        for (int i = 0; i < route.size(); i++) {
            for (int j = i + 3; j < route.size(); j++) {
                Cell first = route.get(i);
                Cell second = route.get(j);
                if (Math.abs(first.row() - second.row()) + Math.abs(first.col() - second.col()) != 2) continue;
                Cell middle = new Cell((first.row() + second.row()) / 2, (first.col() + second.col()) / 2);
                if (cells[middle.row()][middle.col()] == '#' && !routeShortcuts.contains(middle)) {
                    routeShortcuts.add(middle);
                }
            }
        }
        if (!routeShortcuts.isEmpty()) {
            Cell shortcut = routeShortcuts.get(random.nextInt(routeShortcuts.size()));
            cells[shortcut.row()][shortcut.col()] = '.';
        }

        int opened = 1;
        int target = Math.max(4, cells.length);
        while (opened < target) {
            List<Cell> connectors = new ArrayList<>();
            for (int row = 1; row < cells.length - 1; row++) {
                for (int col = 1; col < cells.length - 1; col++) {
                    if (cells[row][col] != '#') continue;
                    boolean horizontal = cells[row][col - 1] != '#' && cells[row][col + 1] != '#';
                    boolean vertical = cells[row - 1][col] != '#' && cells[row + 1][col] != '#';
                    if (horizontal || vertical) connectors.add(new Cell(row, col));
                }
            }
            if (connectors.isEmpty()) break;
            Cell connector = connectors.get(random.nextInt(connectors.size()));
            cells[connector.row()][connector.col()] = '.';
            opened++;
        }
    }

    private static void carveMaze(char[][] cells, boolean[][] visited, int row, int col, Random random) {
        visited[row][col] = true;
        cells[row][col] = '.';
        int[][] directions = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}};
        for (int i = directions.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] direction = directions[i];
            directions[i] = directions[j];
            directions[j] = direction;
        }
        for (int[] direction : directions) {
            int nextRow = row + direction[0];
            int nextCol = col + direction[1];
            if (nextRow <= 0 || nextRow >= cells.length - 1 || nextCol <= 0 || nextCol >= cells.length - 1
                    || visited[nextRow][nextCol]) continue;
            cells[row + direction[0] / 2][col + direction[1] / 2] = '.';
            carveMaze(cells, visited, nextRow, nextCol, random);
        }
    }

    private static final Color BG_TOP = new Color(0x10264B);
    private static final Color BG_BOTTOM = new Color(0x070C1B);
    private static final Color TEXT = new Color(0xF1F5F9);
    private static final Color MUTED = new Color(0x9FB4D0);
    private static final Color ACCENT = new Color(0x45D9F5);

    /** Colour of the feedback line. */
    private enum Tone {
        INFO(0x2B3563), HINT(0x946A12), WARN(0xA3273F), GOOD(0x0F7B57);

        final Color color;

        Tone(int rgb) { color = new Color(rgb); }
    }

    private final GameState game;
    private final Level level;
    private final BoardView board;
    private final SoundPlayer sound;
    private final Navigator nav;
    private final JLabel movesLabel = new JLabel("Moves 0");
    private final Chip chip = new Chip();
    private final Map<String, Action> actions = new LinkedHashMap<>();
    private final Map<String, JButton> buttons = new LinkedHashMap<>();
    private Cell hint;
    private String status = "";
    private BossAttack pendingBossAttack;
    private int bossAttacksStarted;
    private String bossHitBy;

    public BossApp(GameState game) {
        this(game, SoundPlayer.create());
    }

    BossApp(GameState game, SoundPlayer sound) {
        this(game, sound, Level.forMaze(game.maze()), null);
    }

    BossApp(GameState game, SoundPlayer sound, Level level) {
        this(game, sound, level, null);
    }

    /** @param nav the window that hosts this screen (null: Main Menu and stage changes do nothing) */
    BossApp(GameState game, SoundPlayer sound, Level level, Navigator nav) {
        super(new BorderLayout(0, 12));
        this.game = game;
        this.level = level;
        this.sound = sound;
        this.nav = nav;
        setBorder(new EmptyBorder(16, 20, 18, 20));
        board = new BoardView(game);
        board.setPlayerSkin(selectedSkin);
        if (level.bosses.length > 0) {
            board.setGuardian(level.bosses);
        }

        JLabel title = new JLabel("MAZE ESCAPE");
        title.setFont(font(Font.BOLD, 22));
        title.setForeground(TEXT);
        JLabel subtitle = new JLabel("Reach the glowing exit");
        subtitle.setFont(font(Font.PLAIN, 13));
        subtitle.setForeground(MUTED);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(title);
        titles.add(subtitle);
        movesLabel.setFont(font(Font.BOLD, 22));
        movesLabel.setForeground(ACCENT);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controls.setOpaque(false);
        JLabel levelLabel = new JLabel("Difficulty");
        levelLabel.setFont(font(Font.BOLD, 12));
        levelLabel.setForeground(MUTED);
        controls.add(levelLabel);
        controls.add(new LevelBadge(level.displayName()));
        register(controls, "chooseStage", new Color(0x46577D), "", new AbstractAction("Choose Stage") {
            public void actionPerformed(ActionEvent event) { chooseStage(); }
        }, new String[0]);
        buttons.get("chooseStage").setEnabled(false);
        register(controls, "skin", new Color(0x6B4E9B), "", new AbstractAction("Skin: " + selectedSkin.label) {
            public void actionPerformed(ActionEvent event) { chooseSkin(); }
        }, new String[0]);
        controls.add(movesLabel);
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(titles, BorderLayout.WEST);
        header.add(controls, BorderLayout.EAST);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        bar.setOpaque(false);
        Color move = new Color(0x3B4380);
        direction(bar, "Up", "\u2191 Up", move, -1, 0, "UP", "W");
        direction(bar, "Down", "\u2193 Down", move, 1, 0, "DOWN", "S");
        direction(bar, "Left", "\u2190 Left", move, 0, -1, "LEFT", "A");
        direction(bar, "Right", "\u2192 Right", move, 0, 1, "RIGHT", "D");
        register(bar, "hint", new Color(0xB7791F), "H", new AbstractAction("Hint (H)") {
            public void actionPerformed(ActionEvent event) { showHint(); }
        });
        register(bar, "restart", new Color(0xBE3455), "R", new AbstractAction("Restart (R)") {
            public void actionPerformed(ActionEvent event) { restart(); }
        });
        register(bar, "next", new Color(0x0F766E), "N", new AbstractAction("Next Level") {
            public void actionPerformed(ActionEvent event) { advanceToNextLevel(); }
        }, new String[0]);
        buttons.get("next").setVisible(false);
        bar.remove(buttons.get("next"));
        board.setVictoryButton(buttons.get("next"));
        register(bar, "mute", new Color(0x2F3A5F), "M",
                new AbstractAction("Sound: " + (sound.isMuted() ? "Off" : "On")) {
            public void actionPerformed(ActionEvent event) { toggleSound(this); }
        });

        register(bar, "mainMenu", new Color(0x46577D), "ESCAPE",
                new AbstractAction("Main Menu (Esc)") {
            public void actionPerformed(ActionEvent event) { returnToMainMenu(); }
        });

        JPanel bottom = new JPanel(new BorderLayout(0, 12));
        bottom.setOpaque(false);
        bottom.add(chip, BorderLayout.CENTER);
        bottom.add(bar, BorderLayout.SOUTH);

        add(header, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        String intro = level.bosses.length == 0
                ? "Guide the player to the glowing exit. Arrow keys or WASD to move."
                : "Boss: " + level.bossNames()
                        + (level.bossThemes().isEmpty() ? "" : " — " + level.bossThemes() + ".")
                        + " guard the exit. Red tiles warn every 4 moves; dodge before the next move!";
        refresh(intro, Tone.INFO);
    }

    // ---- actions ---------------------------------------------------------------------------------

    private void direction(JPanel bar, String name, String label, Color color, int dr, int dc, String... keys) {
        Action action = new AbstractAction(label) {
            public void actionPerformed(ActionEvent event) { tryMove(dr, dc); }
        };
        register(bar, name.toLowerCase(Locale.ROOT), color, keys[0], action, keys);
    }

    private void register(JPanel bar, String name, Color color, String key, Action action, String... keys) {
        actions.put(name, action);
        JButton button = new PillButton(action, color);
        buttons.put(name, button);
        bar.add(button);
        for (String k : keys) getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(k), name);
        getActionMap().put(name, action);
    }

    private void register(JPanel bar, String name, Color color, String key, Action action) {
        register(bar, name, color, key, action, key);
    }

    private void tryMove(int dr, int dc) {
        if (game.won()) {
            refresh("Exit reached. Restart to play again.", Tone.GOOD);
            return;
        }
        if (game.lost()) {
            refresh(lossMessage(), Tone.WARN);
            return;
        }
        Cell destination = game.player().offset(dr, dc);
        Boss contact = board.guardianAt(destination);
        if (contact != null && !destination.equals(game.maze().exit())) {
            bossHitBy = contact.name;
            game.lose();
            board.onBossHit(contact.name);
            sound.play(SoundPlayer.Cue.ERROR);
            refresh(lossMessage(), Tone.WARN);
            return;
        }
        Cell before = game.player();
        if (game.move(dr, dc)) {
            hint = null; // the old marker no longer matches the player's position
            board.onMoved(before, dr, dc);
            if (game.won()) {
                board.onWin();
                sound.play(SoundPlayer.Cue.WIN);
                showNextLevelButton(unlockBossSkins());
            } else if (game.lost()) {
                sound.play(SoundPlayer.Cue.ERROR);
                refresh(lossMessage(), Tone.WARN);
            } else {
                takeBossTurn();
            }
        } else {
            board.onBump(dr, dc);
            sound.play(SoundPlayer.Cue.BUMP);
            refresh("Blocked - try another way.", Tone.WARN);
        }
    }

    private void showHint() {
        if (game.won()) {
            refresh("Already at the exit.", Tone.GOOD);
            return;
        }
        if (game.lost()) {
            refresh(lossMessage(), Tone.WARN);
            return;
        }
        List<Cell> route = game.route(); // does not change position or move count
        if (route.size() > 1) {
            hint = route.get(1); // index 1 is the next square on a shortest route
            int left = route.size() - 1;
            sound.play(SoundPlayer.Cue.HINT);
            refresh("Hint: go " + directionName(game.player(), hint) + ", " + left
                    + (left == 1 ? " move" : " moves") + " to the exit. Follow the arrow tile.", Tone.HINT);
        } else {
            hint = null;
            sound.play(SoundPlayer.Cue.ERROR);
            refresh("The exit is unreachable from here.", Tone.WARN);
        }
    }

    private void restart() {
        game.reset();
        pendingBossAttack = null;
        bossAttacksStarted = 0;
        bossHitBy = null;
        hint = null;
        board.onReset(false);

        buttons.get("next").setVisible(false);
        buttons.get("next").setText("Next Level");
        buttons.get("next").setEnabled(true);
        buttons.get("chooseStage").setEnabled(false);
        buttons.get("restart").setEnabled(true);
        buttons.get("restart").setVisible(true);
        board.revalidate();
        board.repaint();
        sound.play(SoundPlayer.Cue.RESTART);
        refresh("Restarted.", Tone.INFO);
        revalidate();
        repaint();
    }

    private void toggleSound(Action self) {
        sound.setMuted(!sound.isMuted());
        self.putValue(Action.NAME, "Sound: " + (sound.isMuted() ? "Off" : "On"));
    }

    /** Name of the single step from one cell to an adjacent one, or "?" if not adjacent. */
    static String directionName(Cell from, Cell to) {
        int dr = to.row() - from.row();
        int dc = to.col() - from.col();
        if (dr == -1 && dc == 0) return "Up";
        if (dr == 1 && dc == 0) return "Down";
        if (dr == 0 && dc == -1) return "Left";
        if (dr == 0 && dc == 1) return "Right";
        return "?";
    }

    private void refresh(String feedback, Tone tone) {
        status = "Moves " + game.moves() + "   |   " + feedback;
        movesLabel.setText("Moves " + game.moves());
        chip.show(feedback, tone.color);
        board.setHint(hint);
        repaint();
    }

    private String lossMessage() {
        return "Hit by " + bossHitBy + "! Game over - restart to try again.";
    }

    private void takeBossTurn() {
        if (pendingBossAttack != null) {
            BossAttack attack = pendingBossAttack;
            pendingBossAttack = null;
            board.setBossWarning(null);
            boolean hit = attack.hits(game.player());
            board.onBossAttack(attack, game.player(), hit);
            if (hit) {
                bossHitBy = attack.boss.name;
                game.lose();
                sound.play(SoundPlayer.Cue.ERROR);
                board.onBossHit(attack.boss.name);
                refresh(lossMessage(), Tone.WARN);
            } else {
                sound.play(SoundPlayer.Cue.STEP);
                if (level.bossAttackInterval == 1) {
                    Boss boss = level.bosses[bossAttacksStarted % level.bosses.length];
                    bossAttacksStarted++;
                    Cell bossCell = board.guardianTarget(boss);
                    pendingBossAttack = BossAttack.create(boss, game.maze(), game.player(),
                            bossCell == null ? game.maze().exit() : bossCell);
                    board.setBossWarning(pendingBossAttack);
                    refresh(pendingBossAttack.warning(), Tone.WARN);
                    return;
                }
                refresh("You dodged " + attack.boss.name + "'s attack. Keep moving.", Tone.GOOD);
            }
            return;
        }

        if (level.bosses.length > 0 && game.moves() % level.bossAttackInterval == 0) {
            Boss boss = level.bosses[bossAttacksStarted % level.bosses.length];
            bossAttacksStarted++;
            Cell bossCell = board.guardianTarget(boss);
            pendingBossAttack = BossAttack.create(boss, game.maze(), game.player(),
                    bossCell == null ? game.maze().exit() : bossCell);
            board.setBossWarning(pendingBossAttack);
            sound.play(SoundPlayer.Cue.STEP);
            refresh(pendingBossAttack.warning(), Tone.WARN);
            return;
        }

        sound.play(SoundPlayer.Cue.STEP);
        refresh("Keep exploring.", Tone.INFO);
    }

    private void showNextLevelButton(String bossResult) {
        JButton nextButton = buttons.get("next");
        nextButton.setVisible(true);
        buttons.get("chooseStage").setEnabled(true);
        board.revalidate();
        board.repaint();
        Level next = level.next();
        if (next == null) {
            nextButton.setText("All Levels Complete");
            nextButton.setEnabled(false);
            String message = bossResult == null ? "Campaign complete! You conquered every level."
                    : bossResult + " Campaign complete!";
            refresh(message, Tone.GOOD);
            return;
        }
        nextButton.setEnabled(true);
        String nextStage = next.difficulty.equals(level.difficulty)
                ? "Stage " + next.stage + "/" + next.stageCount
                : next.displayName();
        nextButton.setText("Next: " + nextStage);
        String message = bossResult == null ? "Stage complete! Press Next Level when you're ready."
                : bossResult + " Use Skin to equip it; press Next Level when ready.";
        refresh(message, Tone.GOOD);
    }

    private void advanceToNextLevel() {
        Level next = level.next();
        if (next == null) {
            refresh("Campaign complete! You conquered every level.", Tone.GOOD);
            return;
        }
        switchLevel(next);
    }

    private void chooseStage() {
        Level[] stages = Level.stagesForDifficulty(level.difficulty);
        String[] choices = Arrays.stream(stages)
                .map(stage -> "Stage " + stage.stage + "/" + stage.stageCount
                        + (stage.bosses.length == 0 ? "" : " - Boss: " + stage.bossNames()))
                .toArray(String[]::new);
        String current = choices[level.stage - 1];
        Object choice = JOptionPane.showInputDialog(this, "Choose a stage in " + level.difficulty + ":",
                "Choose Stage", JOptionPane.PLAIN_MESSAGE, null, choices, current);
        if (!(choice instanceof String)) return;
        int selectedIndex = Arrays.asList(choices).indexOf(choice);
        if (selectedIndex < 0 || selectedIndex >= stages.length) {
            throw new IllegalStateException("Selected stage is not in " + level.difficulty + ": " + choice);
        }
        Level selected = stages[selectedIndex];
        if (selected == level) {
            restart();
        } else {
            switchLevel(selected);
        }
    }

    private void chooseSkin() {
        Skin[] available = UNLOCKED_SKINS.toArray(new Skin[0]);
        Object choice = JOptionPane.showInputDialog(this, "Choose an unlocked player skin:",
                "Player Skin", JOptionPane.PLAIN_MESSAGE, null, available, selectedSkin);
        if (!(choice instanceof Skin)) return;
        selectedSkin = (Skin) choice;
        board.setPlayerSkin(selectedSkin);
        buttons.get("skin").setText("Skin: " + selectedSkin.label);
        refresh("Equipped " + selectedSkin.label + " skin.", Tone.INFO);
    }

    private String unlockBossSkins() {
        if (level.bosses.length == 0) return null;
        StringBuilder unlocked = new StringBuilder();
        for (Boss boss : level.bosses) {
            if (UNLOCKED_SKINS.add(boss.skin)) {
                if (unlocked.length() > 0) unlocked.append(", ");
                unlocked.append(boss.skin.label);
            }
        }
        if (unlocked.length() == 0) {
            return "Defeated " + level.bossNames() + "! Their skins were already unlocked.";
        }
        return "Defeated " + level.bossNames() + "! Skin unlocked: " + unlocked + ".";
    }

    private static BufferedImage loadSprite(String assetPath) {
        try {
            BufferedImage image = ImageIO.read(Paths.get(assetPath).toFile());
            if (image == null) {
                throw new IllegalStateException("Unsupported image asset: " + assetPath);
            }
            return image;
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load image asset: " + assetPath, e);
        }
    }

    private void switchLevel(Level next) {
        if (nav == null || next.maze == game.maze()) return;
        // the stage is rebuilt after the click has been handled; the shared SoundPlayer keeps the mute setting
        SwingUtilities.invokeLater(() -> nav.show(create(next, sound, nav)));
    }

    /** Same behaviour in all three games: ask first when a game is under way. */
    private void returnToMainMenu() {
        if (nav == null) return;
        boolean underway = game.active() && game.moves() > 0;
        if (!Navigator.confirmLeave(this, underway)) return;
        sound.stopMusic();
        nav.showMenu();
    }

    /** A fresh game of one campaign stage. */
    static BossApp create(Level level, SoundPlayer sound, Navigator nav) {
        return new BossApp(new GameState(level.maze, new BfsFinder()), sound, level, nav);
    }

    /** The campaign difficulties offered by the menu (Super Easy ... Merciless). */
    public static String[] difficulties() { return Level.difficulties(); }

    /** Starts the campaign of a difficulty at its first stage; null if the name is unknown. */
    public static BossApp start(String difficulty, SoundPlayer sound, Navigator nav) {
        Level first = Level.firstForDifficulty(difficulty);
        return first == null ? null : create(first, sound, nav);
    }

    /** Number of stages in a difficulty. */
    public static int stageCount(String difficulty) {
        Level first = Level.firstForDifficulty(difficulty);
        return first == null ? 0 : first.stageCount;
    }

    /** Names accepted by {@link #open}: every campaign stage name and the fixed maps from the guide. */
    public static java.util.Set<String> mapNames() {
        java.util.Set<String> names = new java.util.TreeSet<>(FIXTURES.keySet());
        for (Level level : Level.values()) {
            names.add(level.slug + "-" + level.stage);
            if (level.stage == 1) names.add(level.slug);
        }
        return names;
    }

    /** A game on a campaign stage ("hard-3", "merciless", ...) or a fixture ("tiny", ...), or null. */
    public static BossApp open(String name, SoundPlayer sound, Navigator nav) {
        String key = name.toLowerCase(Locale.ROOT);
        Level level = Level.forArgument(key);
        Maze maze = level == null ? FIXTURES.get(key) : level.maze;
        if (maze == null) return null;
        if (level == null) level = Level.forMaze(maze);
        return new BossApp(new GameState(maze, new BfsFinder()), sound, level, nav);
    }

    // ---- window lifecycle: background music follows visibility ------------------------------------

    @Override
    public void addNotify() {
        super.addNotify();
        sound.startMusic();
    }

    @Override
    public void removeNotify() {
        sound.stopMusic();
        super.removeNotify();
    }

    // Package-private accessors for maze.Checks (no window needed).
    Cell hint() { return hint; }
    BossAttack pendingBossAttack() { return pendingBossAttack; }
    String status() { return status; }
    Action action(String name) { return actions.get(name); }
    JButton button(String name) { return buttons.get(name); }
    BoardView board() { return board; }
    static boolean skinUnlocked(Skin skin) { return UNLOCKED_SKINS.contains(skin); }

    // ---- look ---------------------------------------------------------------------------------------

    private static Font font(int style, int size) {
        return new Font("Segoe UI", style, size); // falls back to the default sans font elsewhere
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setPaint(new GradientPaint(0, 0, BG_TOP, 0, getHeight(), BG_BOTTOM));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.dispose();
    }

    /** The coloured feedback line under the board. */
    @SuppressWarnings("serial")
    private static final class Chip extends JLabel {
        private Color fill = Tone.INFO.color;

        Chip() {
            super(" ", SwingConstants.CENTER);
            setFont(font(Font.BOLD, 14));
            setForeground(Color.WHITE);
            setBorder(new EmptyBorder(10, 16, 10, 16));
            setOpaque(false);
        }

        void show(String text, Color color) {
            fill = color;
            setText(text);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    @SuppressWarnings("serial")
    private static final class LevelBadge extends JLabel {
        LevelBadge(String level) {
            super(level);
            setFont(font(Font.BOLD, 13));
            setForeground(new Color(0xC4F1E2));
            setBorder(new EmptyBorder(5, 11, 5, 11));
            setOpaque(false);
            setToolTipText("Current difficulty level");
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(0x202B4A));
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g.setColor(new Color(0x3B5575));
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** Flat rounded button with hover and pressed colours. */
    @SuppressWarnings("serial")
    private static final class PillButton extends JButton {
        private final Color base;

        PillButton(Action action, Color base) {
            super(action);
            this.base = base;
            setFocusable(false); // keep keyboard focus on the window so the keys keep working
            setRolloverEnabled(true);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setForeground(Color.WHITE);
            setFont(font(Font.BOLD, 13));
            setMargin(new Insets(8, 14, 8, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            ButtonModel model = getModel();
            Color c = model.isPressed() ? base.darker() : model.isRollover() ? base.brighter() : base;
            g.setColor(c);
            int cut = Math.min(12, getHeight() / 3);
            java.awt.Polygon panel = new java.awt.Polygon(
                    new int[] {cut, getWidth(), getWidth() - cut, 0},
                    new int[] {0, 0, getHeight(), getHeight()}, 4);
            g.fillPolygon(panel);
            if (model.isRollover()) {
                g.setColor(new Color(255, 255, 255, 110));
                g.drawLine(cut + 2, 1, getWidth() - 2, 1);
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }
}
