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
import java.util.Random;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BoxLayout;
import javax.swing.ButtonModel;
import javax.swing.JButton;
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
 * Run: java -cp out maze.RaceApp                              (start menu: players and difficulty)
 *      java -cp out maze.RaceApp [demo|detour|cycle|unreachable|tiny]   (one player, fixed map)
 */
@SuppressWarnings("serial")
public final class RaceApp extends JPanel {
    static final Maze DEMO = new Maze(Difficulty.DEFAULT_LAYOUT);

    /** Fixtures from the guide for manual tests; launch one instead of editing DEMO. */
    private static final Map<String, Maze> FIXTURES = Map.of(
            "demo", DEMO,
            "detour", new Maze("S#E", "..."),
            "cycle", new Maze("S.", ".E"),
            "unreachable", new Maze("S#E"),
            "tiny", new Maze("SE"));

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

    private final GameState game;
    private final BoardView board;
    private final SoundPlayer sound;
    private final JLabel movesLabel = new JLabel("Moves 0");
    private final PlayerStrip strip;
    private final DiceView diceView;
    private final Navigator nav;
    private Random random = new Random();
    private final Chip chip = new Chip();
    private final Map<String, Action> actions = new LinkedHashMap<>();
    private final Map<String, JButton> buttons = new LinkedHashMap<>();
    private Cell hint;
    private String status = "";

    public RaceApp(GameState game) {
        this(game, SoundPlayer.create());
    }

    RaceApp(GameState game, SoundPlayer sound) {
        this(game, sound, null);
    }

    /** @param nav the window that hosts this screen (null: the Main Menu button does nothing) */
    RaceApp(GameState game, SoundPlayer sound, Navigator nav) {
        super(new BorderLayout(0, 12));
        this.game = game;
        this.sound = sound;
        this.nav = nav;
        strip = new PlayerStrip(game);
        diceView = new DiceView(game);
        diceView.setVisible(game.dice());
        strip.setVisible(game.playerCount() > 1);
        setBorder(new EmptyBorder(16, 20, 18, 20));
        board = new BoardView(game);

        JLabel title = new JLabel("MAZE ESCAPE");
        title.setFont(font(Font.BOLD, 22));
        title.setForeground(TEXT);
        JLabel subtitle = new JLabel("Reach the glowing exit   |   " + game.difficulty().label() + "   |   "
                + game.playerCount() + (game.playerCount() == 1 ? " player" : " players"));
        subtitle.setFont(font(Font.PLAIN, 13));
        subtitle.setForeground(MUTED);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(title);
        titles.add(subtitle);
        movesLabel.setFont(font(Font.BOLD, 22));
        movesLabel.setForeground(new Color(0xFBBF24));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(titles, BorderLayout.WEST);
        top.add(movesLabel, BorderLayout.EAST);
        top.add(diceView, BorderLayout.CENTER);
        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        header.add(top, BorderLayout.NORTH);
        header.add(strip, BorderLayout.SOUTH);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        bar.setOpaque(false);
        JPanel bar2 = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        bar2.setOpaque(false);
        Color move = new Color(0x3B4380);
        direction(bar, "Up", "\u2191 Up", move, -1, 0, "UP", "W");
        direction(bar, "Down", "\u2193 Down", move, 1, 0, "DOWN", "S");
        direction(bar, "Left", "\u2190 Left", move, 0, -1, "LEFT", "A");
        direction(bar, "Right", "\u2192 Right", move, 0, 1, "RIGHT", "D");
        if (game.dice()) {
            register(bar, "roll", new Color(0x15803D), "SPACE", new AbstractAction("Roll (Space)") {
                public void actionPerformed(ActionEvent event) { roll(); }
            });
        }
        register(bar2, "hint", new Color(0xB7791F), "H", new AbstractAction("Hint (H)") {
            public void actionPerformed(ActionEvent event) { showHint(); }
        });
        register(bar2, "rebuild", new Color(0x0E7490), "B", new AbstractAction("Re Build (B)") {
            public void actionPerformed(ActionEvent event) { rebuild(); }
        });
        register(bar2, "restart", new Color(0xBE3455), "R", new AbstractAction("Restart (R)") {
            public void actionPerformed(ActionEvent event) { restart(); }
        });
        register(bar2, "mute", new Color(0x2F3A5F), "M",
                new AbstractAction("Sound: " + (sound.isMuted() ? "Off" : "On")) {
            public void actionPerformed(ActionEvent event) { toggleSound(this); }
        });
        register(bar2, "menu", new Color(0x46577D), "ESCAPE", new AbstractAction("Main Menu (Esc)") {
            public void actionPerformed(ActionEvent event) { returnToMenu(); }
        });

        JPanel bars = new JPanel();
        bars.setOpaque(false);
        bars.setLayout(new BoxLayout(bars, BoxLayout.Y_AXIS));
        bars.add(bar);
        bars.add(javax.swing.Box.createVerticalStrut(8));
        bars.add(bar2);
        JPanel bottom = new JPanel(new BorderLayout(0, 12));
        bottom.setOpaque(false);
        bottom.add(chip, BorderLayout.CENTER);
        bottom.add(bars, BorderLayout.SOUTH);

        add(header, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        refresh(game.dice() ? "Dice mode: roll with Space, then walk exactly that many steps."
                : game.playerCount() == 1
                ? "Guide the blue ball to the glowing exit. Arrow keys or WASD to move."
                : "Take turns: each legal move passes the turn. P1 starts - arrow keys or WASD.", Tone.INFO);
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

    private boolean multi() { return game.playerCount() > 1; }

    private static String who(int index) { return "P" + (index + 1); }

    private void tryMove(int dr, int dc) {
        if (game.won()) {
            refresh(multi() ? "Everyone is home. Restart to play again." : "Exit reached. Restart to play again.", Tone.GOOD);
            return;
        }
        if (game.awaitingRoll()) {
            sound.play(SoundPlayer.Cue.ERROR);
            refresh("Roll the dice first (Space).", Tone.WARN);
            return;
        }
        int mover = game.current();
        Cell before = game.player(mover);
        if (game.move(dr, dc)) {
            hint = null; // the old marker no longer matches the player's position
            board.onMoved(mover, before, dr, dc);
            if (game.finished(mover)) {
                sound.play(SoundPlayer.Cue.WIN);
                if (game.won()) {
                    board.onWin();
                } else {
                    board.onFinish(mover);
                }
                String message = game.dice() && !multi()
                        ? "Exit reached! Score " + game.score(mover) + "."
                        : multi()
                        ? who(mover) + " reached the exit! " + Scoring.ordinal(game.place(mover)) + " place, "
                                + game.score(mover) + " pts." + (game.won() ? "" : " " + who(game.current()) + "'s turn."
                                + (game.dice() ? " Roll the dice." : ""))
                        : "Exit reached! Score " + game.score(mover) + ".";
                refresh(message, Tone.GOOD);
            } else {
                sound.play(SoundPlayer.Cue.STEP);
                refresh(stepMessage(mover), Tone.INFO);
            }
            if (game.autoShiftDue()) shiftByItself();
        } else {
            board.onBump(mover, dr, dc);
            sound.play(SoundPlayer.Cue.BUMP);
            refresh("Blocked - try another way.", Tone.WARN);
        }
    }

    /** Same behaviour in all three games: ask first when a game is under way. */
    private void returnToMenu() {
        if (nav == null) return;
        boolean underway = !game.won() && (game.totalMoves() > 0 || game.remaining() > 0);
        if (!Navigator.confirmLeave(this, underway)) return;
        sound.stopMusic();
        nav.showMenu();
    }

    /** Feedback after a normal step. */
    private String stepMessage(int mover) {
        if (!game.dice()) return multi() ? who(game.current()) + "'s turn." : "Keep exploring.";
        if (game.remaining() > 0) {
            return game.remaining() + (game.remaining() == 1 ? " step left." : " steps left.");
        }
        return game.current() == mover
                ? "Double six! " + who(mover) + " gets an extra turn - roll again."
                : who(game.current()) + "'s turn - roll the dice.";
    }

    /** Dice mode: roll for the current player. */
    private void roll() {
        if (game.won()) {
            refresh("The game is over. Restart to play again.", Tone.GOOD);
            return;
        }
        if (!game.awaitingRoll()) {
            refresh("Walk your steps first - " + game.remaining() + " left.", Tone.WARN);
            return;
        }
        int[] dice = game.roll(random);
        diceView.rolled();
        sound.play(SoundPlayer.Cue.HINT);
        StringBuilder sum = new StringBuilder();
        int total = 0;
        for (int d : dice) {
            if (sum.length() > 0) sum.append(" + ");
            sum.append(d);
            total += d;
        }
        refresh((multi() ? who(game.current()) + " rolled " : "You rolled ") + sum
                + (dice.length > 1 ? " = " + total : "") + ": walk " + total + (total == 1 ? " step." : " steps.")
                + (game.bonusRoll() ? " Double six - extra turn afterwards!" : ""), Tone.HINT);
    }

    private void showHint() {
        if (game.won()) {
            refresh("Already at the exit.", Tone.GOOD);
            return;
        }
        List<Cell> route = game.route(); // does not change position or move count
        if (route.size() > 1) {
            hint = route.get(1); // index 1 is the next square on a shortest route
            game.useHint();
            int left = route.size() - 1;
            sound.play(SoundPlayer.Cue.HINT);
            refresh("Hint: go " + directionName(game.player(), hint) + ", " + left
                    + (left == 1 ? " move" : " moves") + " to the exit. Follow the arrow tile. (-"
                    + Scoring.HINT_PENALTY + " pts)", Tone.HINT);
        } else {
            hint = null;
            sound.play(SoundPlayer.Cue.ERROR);
            refresh("The exit is unreachable from here.", Tone.WARN);
        }
    }

    /** Re Build: some walls move. Costs the current player their turn and a few points. */
    private void rebuild() {
        if (game.won()) {
            refresh("The game is over. Restart to play again.", Tone.GOOD);
            return;
        }
        if (!game.canRebuild()) {
            sound.play(SoundPlayer.Cue.ERROR);
            refresh("Re Build only works at the start of a turn, before you roll.", Tone.WARN);
            return;
        }
        Set<Cell> changed = game.rebuild(random);
        hint = null;
        board.onRebuild(changed);
        sound.play(changed.isEmpty() ? SoundPlayer.Cue.ERROR : SoundPlayer.Cue.RESTART);
        String turn = multi() ? " " + who(game.current()) + "'s turn." : "";
        if (game.dice()) turn += " Roll the dice.";
        refresh(changed.isEmpty()
                ? "The walls could not move here." + turn
                : "Walls rebuilt! " + changed.size() + " squares changed. (-" + Scoring.REBUILD_PENALTY + " pts)" + turn,
                changed.isEmpty() ? Tone.WARN : Tone.INFO);
    }

    /** Hard level: the maze shifts by itself every few moves, at no cost to anyone. */
    private void shiftByItself() {
        Set<Cell> changed = game.shiftWalls(random);
        if (changed.isEmpty()) return;
        hint = null;
        board.onRebuild(changed);
        refresh("The walls shifted by themselves! " + changed.size() + " squares changed.", Tone.INFO);
    }

    private void restart() {
        game.reset();
        hint = null;
        board.onReset();
        diceView.clear();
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
        status = (multi() ? who(game.current()) + " | " : "") + "Moves " + game.moves() + "   |   " + feedback;
        if (!multi()) {
            movesLabel.setText("Moves " + game.moves() + (game.won() ? "   Score " + game.score(0) : ""));
        } else if (game.won()) {
            movesLabel.setText("Game over");
            movesLabel.setForeground(new Color(0xFBBF24));
        } else {
            movesLabel.setText(who(game.current()) + "'s turn");
            movesLabel.setForeground(BoardView.PLAYER_COLORS[game.current()][0]);
        }
        strip.repaint();
        diceView.repaint();
        chip.show(feedback, tone.color);
        board.setHint(hint);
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
    String status() { return status; }
    Action action(String name) { return actions.get(name); }
    JButton button(String name) { return buttons.get(name); }
    BoardView board() { return board; }
    GameState game() { return game; }
    /** Lets the checks make Rebuild repeatable. */
    void useRandom(Random random) { this.random = random; }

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

    // ---- entry point ------------------------------------------------------------------------------------

    /** Names accepted by {@link #open}: the fixed maps from the guide. */
    public static java.util.Set<String> mapNames() { return new java.util.TreeSet<>(FIXTURES.keySet()); }

    /** One-player game on a fixed map (free steps, no dice), or null for an unknown name. */
    public static RaceApp open(String name, SoundPlayer sound, Navigator nav) {
        Maze maze = FIXTURES.get(name.toLowerCase(Locale.ROOT));
        if (maze == null) return null;
        return new RaceApp(new GameState(maze.copy(), new BfsFinder()), sound, nav);
    }

    /** One game for the chosen players, difficulty and movement style (what the menu starts). */
    public static RaceApp create(int players, Difficulty difficulty, boolean dice, SoundPlayer sound, Navigator nav) {
        Maze maze = difficulty.createMaze(new Random());
        GameState game = new GameState(maze, new BfsFinder(), players, difficulty, dice);
        return new RaceApp(game, sound, nav);
    }
}
