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
import maze.Navigator;
import maze.Maze;
import maze.SoundPlayer;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BoxLayout;
import javax.swing.ButtonModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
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
 * Run: java -cp out maze.CoopApp [demo|detour|cycle|unreachable|tiny]
 */
@SuppressWarnings("serial")
public final class CoopApp extends JPanel {
    static final Maze EASY = new Maze(
            "S..#.C.",
            ".#.#.#.",
            ".B.#.#.",
            ".#.D.#1",
            "P..#..2");

    static final Maze MEDIUM = new Maze(
            "S.###########.1",
            "#.....#..C....#",
            "#####.#.###.###",
            "#.#...#...#...#",
            "#.#.#.#.#####.#",
            "#.#.#.D.......#",
            "#.#.#####.###.#",
            "#.#.....#.#.#.#",
            "#.#####.#.#.#.#",
            "#..B.....##...#",
            "P.###########.2");

    static final Maze DEMO = new Maze(
            "S.#################.1",
            "#...#...#.#...#.....#",
            "###.#.###.#.#.#.###.#",
            "#.#.#.#...#.#...#.#.#",
            "#.#.#.#.###.#####.#.#",
            "#B..#...#.#.#...#.#.#",
            "#.#####.#.###.#.#.#.#",
            "#.....#.#.D...#.#.#.#",
            "#.###.###.#####.#.#.#",
            "#...#.#...#.......#.#",
            "#.#.#.#.#########.#.#",
            "#.#.#...#.#.#.....#.#",
            "#.#.#####.#.#.###.#.#",
            "#.#.......#.....#..C#",
            "P.#################.2");

    /** Fixtures from the guide for manual tests; launch one instead of editing DEMO. */
    private static final Map<String, Maze> FIXTURES = Map.of(
            "demo", DEMO,
            "easy", EASY,
            "medium", MEDIUM,
            "hard", DEMO,
            "detour", new Maze("S#1", "..2"),
            "cycle", new Maze("S2", ".1"),
            "unreachable", new Maze("S#1", "2##"),
            "tiny", new Maze("S12"));

    private static final Color BG_TOP = new Color(0x161B3D);
    private static final Color BG_BOTTOM = new Color(0x090C1E);
    private static final Color TEXT = new Color(0xF1F5F9);
    private static final Color MUTED = new Color(0x94A3B8);

    /** Colour of the feedback line. */
    private enum Tone {
        INFO(0x2B3563), HINT(0x946A12), WARN(0xA3273F), GOOD(0x0F7B57);

        final Color color;

        Tone(int rgb) { color = new Color(rgb); }
    }

    private GameState game;
    private BoardView board;
    private final SoundPlayer sound;
    private final Navigator nav;
    private final JLabel movesLabel = new JLabel("Moves 0");
    private final JComboBox<String> levelSelector = new JComboBox<>(new String[] {"Easy", "Medium", "Hard"});
    private final Chip chip = new Chip();
    private final Map<String, Action> actions = new LinkedHashMap<>();
    private final Map<String, JButton> buttons = new LinkedHashMap<>();
    private Cell hint;
    private int hintPlayer = GameState.PLAYER_ONE;
    private String currentLevel = "Hard";
    private String status = "";

    public CoopApp(GameState game) {
        this(game, SoundPlayer.create());
    }

    CoopApp(GameState game, SoundPlayer sound) {
        this(game, sound, "Hard", null);
    }

    /** @param nav the window that hosts this screen (null: the Main Menu button does nothing) */
    CoopApp(GameState game, SoundPlayer sound, String initialLevel, Navigator nav) {
        super(new BorderLayout(0, 12));
        this.game = game;
        this.sound = sound;
        this.nav = nav;
        currentLevel = initialLevel;
        levelSelector.setFocusable(false);
        levelSelector.setSelectedItem(initialLevel);
        levelSelector.addActionListener(event -> changeLevel((String) levelSelector.getSelectedItem()));
        setBorder(new EmptyBorder(16, 20, 18, 20));
        board = new BoardView(game);

        JLabel title = new JLabel("MAZE ESCAPE");
        title.setFont(font(Font.BOLD, 22));
        title.setForeground(TEXT);
        JLabel subtitle = new JLabel("P1: WASD to Finish 1 (blue)    |    P2: Arrows to Finish 2 (orange)");
        subtitle.setFont(font(Font.PLAIN, 13));
        subtitle.setForeground(MUTED);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(title);
        titles.add(subtitle);
        movesLabel.setFont(font(Font.BOLD, 22));
        movesLabel.setForeground(new Color(0xFBBF24));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(titles, BorderLayout.WEST);
        JPanel headerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        headerRight.setOpaque(false);
        headerRight.add(levelSelector);
        headerRight.add(movesLabel);
        header.add(headerRight, BorderLayout.EAST);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        bar.setOpaque(false);
        Color move = new Color(0x3B4380);
        direction(bar, "Up", "\u2191 Up", move, -1, 0, "W", "UP");
        direction(bar, "Down", "\u2193 Down", move, 1, 0, "S", "DOWN");
        direction(bar, "Left", "\u2190 Left", move, 0, -1, "A", "LEFT");
        direction(bar, "Right", "\u2192 Right", move, 0, 1, "D", "RIGHT");
        register(bar, "hint", new Color(0xB7791F), "H", new AbstractAction("Hint (H)") {
            public void actionPerformed(ActionEvent event) { showHint(); }
        });
        register(bar, "hint-p2", new Color(0xC2410C), "J", new AbstractAction("Hint P2 (J)") {
            public void actionPerformed(ActionEvent event) { showHint(GameState.PLAYER_TWO); }
        });
        register(bar, "restart", new Color(0xBE3455), "R", new AbstractAction("Restart (R)") {
            public void actionPerformed(ActionEvent event) { restart(); }
        });
        register(bar, "mute", new Color(0x2F3A5F), "M",
                new AbstractAction("Sound: " + (sound.isMuted() ? "Off" : "On")) {
            public void actionPerformed(ActionEvent event) { toggleSound(this); }
        });
        register(bar, "menu", new Color(0x46577D), "ESCAPE", new AbstractAction("Main Menu (Esc)") {
            public void actionPerformed(ActionEvent event) { returnToMenu(); }
        });

        JPanel bottom = new JPanel(new BorderLayout(0, 12));
        bottom.setOpaque(false);
        bottom.add(chip, BorderLayout.CENTER);
        bottom.add(bar, BorderLayout.SOUTH);

        add(header, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        refresh("Guide each player to their matching finish. Both must arrive!", Tone.INFO);
    }

    private void changeLevel(String levelName) {
        Maze maze = FIXTURES.get(levelName.toLowerCase(Locale.ROOT));
        if (maze == null || levelName.equals(currentLevel)) return;
        currentLevel = levelName;
        game = new GameState(maze, new BfsFinder());
        BoardView previousBoard = board;
        board = new BoardView(game);
        remove(previousBoard);
        add(board, BorderLayout.CENTER);
        hint = null;
        hintPlayer = GameState.PLAYER_ONE;
        refresh(levelName + " level selected. Guide both players to their finishes.", Tone.INFO);
        revalidate();
        repaint();
    }

    private void selectLevel(String levelName) {
        levelSelector.setSelectedItem(levelName);
    }

    /** The three levels offered by the menu. */
    public static java.util.List<String> levelNames() { return java.util.List.of("Easy", "Medium", "Hard"); }

    /** Names accepted by {@link #open}: the three levels and the small fixture maps from the guide. */
    public static java.util.Set<String> mapNames() { return new java.util.TreeSet<>(FIXTURES.keySet()); }

    /** A co-op game on a named map ("easy", "medium", "hard", "detour", ...), or null if unknown. */
    public static CoopApp open(String name, SoundPlayer sound, Navigator nav) {
        String key = name.toLowerCase(Locale.ROOT);
        Maze maze = FIXTURES.get(key);
        if (maze == null) return null;
        boolean level = key.equals("easy") || key.equals("medium") || key.equals("hard");
        String label = level ? key.substring(0, 1).toUpperCase(Locale.ROOT) + key.substring(1) : "Hard";
        return new CoopApp(new GameState(maze, new BfsFinder()), sound, label, nav);
    }

    // ---- actions ---------------------------------------------------------------------------------

    private void direction(JPanel bar, String name, String label, Color color,
            int dr, int dc, String playerOneKey, String playerTwoKey) {
        Action action = new AbstractAction(label) {
            public void actionPerformed(ActionEvent event) {
                tryMove(GameState.PLAYER_ONE, dr, dc);
            }
        };
        String actionName = name.toLowerCase(Locale.ROOT);
        register(bar, actionName, color, playerOneKey, action, playerOneKey);
        Action playerTwoAction = new AbstractAction(label + " (P2)") {
            public void actionPerformed(ActionEvent event) {
                tryMove(GameState.PLAYER_TWO, dr, dc);
            }
        };
        registerKey(actionName + "-p2", playerTwoKey, playerTwoAction);
    }

    private void register(JPanel bar, String name, Color color, String key, Action action, String... keys) {
        actions.put(name, action);
        JButton button = new PillButton(action, color);
        buttons.put(name, button);
        bar.add(button);
        for (String k : keys) getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(k), name);
        getActionMap().put(name, action);
    }

    private void registerKey(String name, String key, Action action) {
        actions.put(name, action);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, action);
    }

    private void register(JPanel bar, String name, Color color, String key, Action action) {
        register(bar, name, color, key, action, key);
    }

    private void tryMove(int playerNumber, int dr, int dc) {
        if (game.won()) {
            refresh("Both players reached their own finishes. Restart to play again.", Tone.GOOD);
            return;
        }
        Cell before = game.player(playerNumber);
        if (game.mustHoldRelay(playerNumber)) {
            refresh("Stay on the relay switch until the other player passes through the door.", Tone.HINT);
            return;
        }
        boolean doorWasOpen = game.pressureDoorOpen();
        if (game.move(playerNumber, dr, dc)) {
            hint = null; // the old marker no longer matches the player's position
            board.onMoved(playerNumber, before, dr, dc);
            if (game.won()) {
                board.onWin();
                sound.play(SoundPlayer.Cue.WIN);
                refresh("Both players reached their own finishes!", Tone.GOOD);
            } else {
                sound.play(SoundPlayer.Cue.STEP);
                if (!doorWasOpen && game.pressureDoorOpen()) {
                    refresh("Player " + playerNumber + " is holding the switch. The door is open for the other player.",
                            Tone.GOOD);
                } else if (doorWasOpen && !game.pressureDoorOpen()) {
                    refresh("The door closed after the switch was released and the doorway cleared.", Tone.INFO);
                } else if (game.maze().companionButton() != null
                        && game.player(playerNumber).equals(game.maze().companionButton())) {
                    refresh("Player " + playerNumber + " is holding the far-side switch for the other player.",
                            Tone.GOOD);
                } else if (game.atFinish(playerNumber)) {
                    int otherPlayer = playerNumber == GameState.PLAYER_ONE
                            ? GameState.PLAYER_TWO : GameState.PLAYER_ONE;
                    refresh("Player " + playerNumber + " reached Finish " + playerNumber
                            + ". Player " + otherPlayer + " needs Finish " + otherPlayer + ".", Tone.HINT);
                } else {
                    refresh("Player " + playerNumber + " moved.", Tone.INFO);
                }
            }
        } else {
            board.onBump(playerNumber, dr, dc);
            sound.play(SoundPlayer.Cue.BUMP);
            if (game.maze().isPressureDoor(before.offset(dr, dc)) && !game.pressureDoorOpen()) {
                refresh("The door is closed. The other player must hold the switch.", Tone.WARN);
            } else {
                refresh("Player " + playerNumber + " is blocked - try another way.", Tone.WARN);
            }
        }
    }

    private void showHint() {
        showHint(game.playerToGuide());
    }

    private void showHint(int playerNumber) {
        if (game.won()) {
            refresh("Both players are already at their finishes.", Tone.GOOD);
            return;
        }
        if (game.atFinish(playerNumber)) {
            hint = null;
            hintPlayer = playerNumber;
            refresh("Player " + playerNumber + " is already at Finish " + playerNumber + ".", Tone.GOOD);
            return;
        }
        hintPlayer = playerNumber;
        List<Cell> route = game.route(playerNumber); // does not change position or move count
        if (route.size() > 1) {
            hint = route.get(1); // index 1 is the next square on a shortest route
            int left = route.size() - 1;
            sound.play(SoundPlayer.Cue.HINT);
            if (game.maze().hasPressureGate() && !game.pressureDoorOpen()) {
                refresh("Hint for Player " + playerNumber + ": go "
                        + directionName(game.player(playerNumber), hint) + ", " + left
                        + (left == 1 ? " move" : " moves")
                        + " to the switch; stay there so the other player can pass.", Tone.HINT);
            } else if (game.maze().companionButton() != null
                    && !game.pressureButtonPressed(game.maze().companionButton())) {
                refresh("Hint for Player " + playerNumber + ": go "
                        + directionName(game.player(playerNumber), hint) + ", " + left
                        + (left == 1 ? " move" : " moves")
                        + " to the far-side switch, then hold it so your partner can cross.", Tone.HINT);
            } else {
                refresh("Hint for Player " + playerNumber + ": go "
                        + directionName(game.player(playerNumber), hint) + ", " + left
                        + (left == 1 ? " move" : " moves") + " to Finish " + playerNumber
                        + ". Follow the arrow tile.", Tone.HINT);
            }
        } else {
            hint = null;
            if (game.maze().isPressureButton(game.player(playerNumber))) {
                refresh("Player " + playerNumber + " must hold the switch while the other player crosses.",
                        Tone.HINT);
                return;
            }
            sound.play(SoundPlayer.Cue.ERROR);
            refresh("Finish " + playerNumber + " is unreachable.", Tone.WARN);
        }
    }

    /** Same behaviour in all three games: ask first when a game is under way. */
    private void returnToMenu() {
        if (nav == null) return;
        boolean underway = !game.won() && game.moves() > 0;
        if (!Navigator.confirmLeave(this, underway)) return;
        sound.stopMusic();
        nav.showMenu();
    }

    private void restart() {
        game.reset();
        hint = null;
        hintPlayer = GameState.PLAYER_ONE;
        board.onReset();
        sound.play(SoundPlayer.Cue.RESTART);
        refresh("Restarted.", Tone.INFO);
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
        movesLabel.setText("P1 " + game.moves(GameState.PLAYER_ONE)
                + "  |  P2 " + game.moves(GameState.PLAYER_TWO));
        chip.show(feedback, tone.color);
        board.setHint(hint, hintPlayer);
        repaint();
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
    int hintPlayer() { return hintPlayer; }
    String status() { return status; }
    Action action(String name) { return actions.get(name); }
    JButton button(String name) { return buttons.get(name); }
    BoardView board() { return board; }
    GameState gameState() { return game; }
    JComboBox<String> levelSelector() { return levelSelector; }
    String currentLevel() { return currentLevel; }

    // ---- look ---------------------------------------------------------------------------------------

    private static Font font(int style, int size) {
        return new Font("Segoe UI", style, size); // falls back to the default sans font elsewhere
    }

    @Override
    protected void paintComponent(Graphics g0) {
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
            g.fillRoundRect(0, 1, getWidth(), getHeight() - 2, getHeight(), getHeight());
            g.dispose();
            super.paintComponent(g0);
        }
    }
}
