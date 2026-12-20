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

import maze.boss.BossApp;
import maze.coop.CoopApp;
import maze.race.Difficulty;
import maze.race.GameState;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

/**
 * The main menu. Step 1: pick one of the three games. Step 2: set that game's options (the card
 * under the tabs changes with the game). The panel only reports the choice to a {@link Starter};
 * it does not know how a game is built.
 */
@SuppressWarnings("serial")
final class MenuPanel extends JPanel {
    /** The three games. */
    enum Mode {
        RACE("Party Race", "1-4 players, one keyboard",
                "Race to the exit in turns. Roll the dice, earn points, and rebuild the walls to catch up."),
        COOP("Co-op Gate", "2 players, one team",
                "Player 1 holds a switch so player 2 can cross the door - then swap. Both must reach their own finish."),
        BOSS("Boss Run", "1 player, campaign",
                "Escape through stages while guardians chase you. Dodge the red warning tiles and unlock skins.");

        final String title;
        final String tag;
        final String blurb;

        Mode(String title, String tag, String blurb) {
            this.title = title;
            this.tag = tag;
            this.blurb = blurb;
        }
    }

    /** What the window does when a game is chosen. */
    interface Starter {
        void race(int players, Difficulty difficulty, boolean dice);
        void coop(String level);
        void boss(String difficulty);
        void quit();
    }

    private static final Color BG_TOP = new Color(0x10264B);
    private static final Color BG_BOTTOM = new Color(0x070C1B);
    private static final Color TEXT = new Color(0xF1F5F9);
    private static final Color MUTED = new Color(0x9FB4D0);
    private static final Color ACCENT = new Color(0x45D9F5);
    private static final Color CARD = new Color(0x101A32);
    private static final Color PILL = new Color(0x22335C);
    private static final Color PILL_ON = new Color(0x1B7F9E);

    private static final String[] COOP_LEVELS = {"Easy", "Medium", "Hard"};
    private static final String[] COOP_INFO = {
        "Compact 7 x 5 maze with one pressure door.",
        "Longer 15 x 11 maze with a relay switch.",
        "Large 21 x 15 maze with a relay switch."};

    private final Starter starter;
    private Mode mode = Mode.RACE;
    private int players = 1;
    private Difficulty difficulty = Difficulty.DEFAULT;
    private boolean dice = true;
    private int coopLevel = 2;
    private int bossLevel = 0;

    private final PillGroup modeTabs;
    private final PillGroup playerGroup;
    private final PillGroup difficultyGroup;
    private final PillGroup moveGroup;
    private final PillGroup coopGroup;
    private final PillGroup bossGroup;
    private final JLabel modeBlurb = label("", 13, Font.PLAIN, MUTED);
    private final JLabel raceInfo = label(" ", 12, Font.PLAIN, MUTED);
    private final JLabel coopInfo = label(" ", 12, Font.PLAIN, MUTED);
    private final JLabel bossInfo = label(" ", 12, Font.PLAIN, MUTED);
    private final CardLayout optionCards = new CardLayout();
    private final JPanel options = new JPanel(optionCards);
    private final JButton startButton;

    MenuPanel(Starter starter) {
        super(new BorderLayout());
        this.starter = starter;
        setPreferredSize(new Dimension(900, 600));
        setBorder(new EmptyBorder(36, 48, 30, 48));

        JPanel columns = new JPanel(new GridLayout(1, 2, 44, 0));
        columns.setOpaque(false);
        columns.add(introColumn());

        // ---- right column: mode tabs, blurb, options card, start / quit
        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.add(left(label("SELECT YOUR GAME", 16, Font.BOLD, TEXT)));
        right.add(Box.createVerticalStrut(12));

        String[] modeNames = new String[Mode.values().length];
        for (Mode m : Mode.values()) modeNames[m.ordinal()] = m.title;
        modeTabs = new PillGroup(modeNames, 3, i -> { mode = Mode.values()[i]; sync(); });
        right.add(left(modeTabs));
        right.add(Box.createVerticalStrut(8));
        modeBlurb.setVerticalAlignment(SwingConstants.TOP);
        modeBlurb.setPreferredSize(new Dimension(400, 54));
        modeBlurb.setMaximumSize(new Dimension(420, 54));
        right.add(left(modeBlurb));
        right.add(Box.createVerticalStrut(10));

        playerGroup = new PillGroup(new String[] {"1 (solo)", "2", "3", "4"}, 4, i -> { players = i + 1; sync(); });
        String[] levels = new String[Difficulty.values().length];
        for (Difficulty d : Difficulty.values()) levels[d.ordinal()] = d.label();
        difficultyGroup = new PillGroup(levels, 4, i -> { difficulty = Difficulty.values()[i]; sync(); });
        moveGroup = new PillGroup(new String[] {"Dice", "Free steps"}, 2, i -> { dice = i == 0; sync(); });
        coopGroup = new PillGroup(COOP_LEVELS, 3, i -> { coopLevel = i; sync(); });
        bossGroup = new PillGroup(BossApp.difficulties(), 3, i -> { bossLevel = i; sync(); });

        options.setOpaque(false);
        options.add(card(section("PLAYERS", playerGroup), section("DIFFICULTY", difficultyGroup),
                section("MOVEMENT", moveGroup), raceInfo), Mode.RACE.name());
        options.add(card(section("PLAYERS", staticText("2 players - P1 uses WASD, P2 uses the arrow keys")),
                section("LEVEL", coopGroup), coopInfo), Mode.COOP.name());
        options.add(card(section("PLAYERS", staticText("1 player - arrow keys or WASD")),
                section("DIFFICULTY", bossGroup), bossInfo), Mode.BOSS.name());
        right.add(left(options));
        right.add(Box.createVerticalStrut(18));

        startButton = new RoundButton(new AbstractAction("Start Game") {
            @Override
            public void actionPerformed(ActionEvent event) { start(); }
        }, new Color(0x0F8A70));
        startButton.setFont(new Font("Segoe UI", Font.BOLD, 16));
        JButton quit = new RoundButton(new AbstractAction("Quit") {
            @Override
            public void actionPerformed(ActionEvent event) { starter.quit(); }
        }, new Color(0x46577D));
        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        buttons.add(startButton);
        buttons.add(quit);
        buttons.setMaximumSize(new Dimension(420, 46));
        buttons.setPreferredSize(new Dimension(400, 46));
        right.add(left(buttons));
        right.add(Box.createVerticalGlue());
        columns.add(right);
        add(columns, BorderLayout.CENTER);

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "start");
        getActionMap().put("start", startButton.getAction());
        sync();
    }

    // ---- what the checks and the window need ------------------------------------------------------

    Mode mode() { return mode; }
    int players() { return players; }
    Difficulty difficulty() { return difficulty; }
    boolean dice() { return dice; }
    JButton startButton() { return startButton; }

    void selectMode(Mode m) { modeTabs.select(m.ordinal()); }
    void selectPlayers(int count) { playerGroup.select(count - 1); }
    void selectDifficulty(Difficulty d) { difficultyGroup.select(d.ordinal()); }
    void selectDice(boolean on) { moveGroup.select(on ? 0 : 1); }
    void selectCoopLevel(int index) { coopGroup.select(index); }
    void selectBossDifficulty(int index) { bossGroup.select(index); }
    String info() {
        return switch (mode) {
            case RACE -> raceInfo.getText();
            case COOP -> coopInfo.getText();
            case BOSS -> bossInfo.getText();
        };
    }

    private void start() {
        switch (mode) {
            case RACE -> starter.race(players, difficulty, dice);
            case COOP -> starter.coop(COOP_LEVELS[coopLevel]);
            case BOSS -> starter.boss(BossApp.difficulties()[bossLevel]);
        }
    }

    /** Refresh the tabs, the blurb, the visible options card and the one-line explanations. */
    private void sync() {
        modeTabs.show(mode.ordinal());
        modeBlurb.setText("<html><b>" + mode.tag + ".</b> " + mode.blurb + "</html>");
        optionCards.show(options, mode.name());
        playerGroup.show(players - 1);
        difficultyGroup.show(difficulty.ordinal());
        moveGroup.show(dice ? 0 : 1);
        coopGroup.show(coopLevel);
        bossGroup.show(bossLevel);

        String extra = difficulty == Difficulty.DEFAULT ? "" : "  Score x" + difficulty.multiplier() + ".";
        String diceNote = !dice ? "  One step per turn."
                : difficulty == Difficulty.HARD ? "  Two dice - a total of 12 gives another turn."
                : "  One die per turn.";
        raceInfo.setText("<html>" + difficulty.description() + "." + extra + diceNote + "</html>");
        coopInfo.setText("<html>" + COOP_INFO[coopLevel] + " Hold the switches for each other.</html>");
        int stages = BossApp.stageCount(BossApp.difficulties()[bossLevel]);
        bossInfo.setText("<html>" + stages + (stages == 1 ? " stage." : " stages.")
                + " Bosses guard some stages; beat them to unlock skins.</html>");
        repaint();
    }

    // ---- building blocks ---------------------------------------------------------------------------

    private JPanel introColumn() {
        JPanel intro = new JPanel();
        intro.setOpaque(false);
        intro.setLayout(new BoxLayout(intro, BoxLayout.Y_AXIS));
        intro.add(left(label("ES234317  /  MAZE ESCAPE", 13, Font.BOLD, ACCENT)));
        intro.add(Box.createVerticalStrut(18));
        intro.add(left(label("MAZE", 62, Font.BOLD | Font.ITALIC, TEXT)));
        intro.add(left(label("ESCAPE", 62, Font.BOLD | Font.ITALIC, ACCENT)));
        intro.add(Box.createVerticalStrut(12));
        intro.add(left(label("<html>Three ways to play.<br>One way out.</html>", 17, Font.PLAIN, MUTED)));
        intro.add(Box.createVerticalStrut(24));
        intro.add(left(new MazeGraphic()));
        intro.add(Box.createVerticalGlue());
        intro.add(left(label("<html>MOVE  ARROWS / WASD &nbsp;&nbsp; HINT  H<br>RESTART  R &nbsp;&nbsp; SOUND  M &nbsp;&nbsp; MENU  ESC</html>",
                11, Font.BOLD, MUTED)));
        return intro;
    }

    private static JPanel card(JComponent... rows) {
        JPanel card = new JPanel();
        card.setOpaque(true);
        card.setBackground(CARD);
        card.setBorder(new EmptyBorder(16, 18, 14, 18));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        for (JComponent row : rows) {
            row.setAlignmentX(LEFT_ALIGNMENT);
            card.add(row);
            card.add(Box.createVerticalStrut(8));
        }
        card.add(Box.createVerticalGlue());
        card.setPreferredSize(new Dimension(400, 236));
        card.setMaximumSize(new Dimension(420, 236));
        return card;
    }

    private static JPanel section(String title, JComponent content) {
        JPanel section = new JPanel();
        section.setOpaque(false);
        section.setLayout(new BoxLayout(section, BoxLayout.Y_AXIS));
        section.add(left(label(title, 11, Font.BOLD, ACCENT)));
        section.add(Box.createVerticalStrut(5));
        section.add(left(content));
        return section;
    }

    private static JLabel staticText(String text) {
        JLabel l = label(text, 13, Font.PLAIN, TEXT);
        l.setBorder(new EmptyBorder(8, 0, 8, 0));
        return l;
    }

    private static <T extends JComponent> T left(T component) {
        component.setAlignmentX(LEFT_ALIGNMENT);
        return component;
    }

    private static JLabel label(String text, int size, int style, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Segoe UI", style, size));
        l.setForeground(color);
        return l;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, BG_TOP, 0, getHeight(), BG_BOTTOM));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(new Color(48, 154, 220, 22));
        g.fillPolygon(new int[] {0, getWidth() * 3 / 5, getWidth() / 3, 0}, new int[] {0, 0, getHeight(), getHeight()}, 4);
        g.setColor(new Color(69, 217, 245, 45));
        g.setStroke(new BasicStroke(2f));
        g.drawLine(getWidth() / 2, 0, getWidth() / 4, getHeight());
        g.drawLine(getWidth() / 2 + 12, 0, getWidth() / 4 + 12, getHeight());
        g.dispose();
    }

    /** A row (or grid) of choice buttons where exactly one is selected. */
    private static final class PillGroup extends JPanel {
        private final List<Pill> pills = new ArrayList<>();

        PillGroup(String[] labels, int columns, IntConsumer onChange) {
            super(new GridLayout(0, columns, 6, 6));
            setOpaque(false);
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                Pill pill = new Pill(labels[i]);
                pill.addActionListener(e -> onChange.accept(index));
                pills.add(pill);
                add(pill);
            }
            int rows = (labels.length + columns - 1) / columns;
            setPreferredSize(new Dimension(360, rows * 34 + (rows - 1) * 6));
            setMaximumSize(new Dimension(380, rows * 34 + (rows - 1) * 6));
        }

        /** Click the pill (also what the checks do). */
        void select(int index) { pills.get(index).doClick(0); }

        /** Mark the pill as chosen without firing anything. */
        void show(int index) {
            for (int i = 0; i < pills.size(); i++) pills.get(i).chosen(i == index);
        }
    }

    private static final class Pill extends JButton {
        private boolean chosen;

        Pill(String text) {
            super(text);
            setFocusable(false); // Enter and Esc stay with the window
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setForeground(Color.WHITE);
            setFont(new Font("Segoe UI", Font.BOLD, 13));
            setMargin(new java.awt.Insets(0, 4, 0, 4)); // short labels like "Medium" must not be cut
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void chosen(boolean on) {
            chosen = on;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color base = chosen ? PILL_ON : PILL;
            g.setColor(getModel().isPressed() ? base.darker() : getModel().isRollover() ? base.brighter() : base);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            if (chosen) {
                g.setColor(ACCENT);
                g.setStroke(new BasicStroke(2f));
                g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, getHeight(), getHeight());
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    private static final class RoundButton extends JButton {
        private final Color base;

        RoundButton(AbstractAction action, Color base) {
            super(action);
            this.base = base;
            setFocusable(false);
            setRolloverEnabled(true);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setForeground(Color.WHITE);
            setFont(new Font("Segoe UI", Font.BOLD, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(getModel().isPressed() ? base.darker() : getModel().isRollover() ? base.brighter() : base);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** Decorative maze line drawing on the left. */
    private static final class MazeGraphic extends JPanel {
        MazeGraphic() {
            setOpaque(false);
            setPreferredSize(new Dimension(300, 150));
            setMaximumSize(new Dimension(380, 150));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_BEVEL));
            g.setColor(new Color(100, 177, 225, 65));
            int left = 8;
            int top = 12;
            int cell = Math.min(34, Math.min((getWidth() - 20) / 8, (getHeight() - 20) / 4));
            for (int row = 0; row <= 4; row++) {
                for (int col = 0; col <= 7; col++) {
                    if ((row + col) % 3 != 1) {
                        int x = left + col * cell;
                        int y = top + row * cell;
                        g.drawLine(x, y, x + cell, y);
                        g.drawLine(x, y, x, y + cell);
                    }
                }
            }
            g.setColor(ACCENT);
            g.setStroke(new BasicStroke(3f));
            g.drawPolyline(new int[] {left + 10, left + cell, left + cell, left + cell * 3,
                    left + cell * 3, left + cell * 5, left + cell * 5, left + cell * 7},
                    new int[] {top + cell * 2, top + cell * 2, top + cell, top + cell,
                    top + cell * 3, top + cell * 3, top + cell * 2, top + cell * 2}, 8);
            g.setColor(new Color(0xF4FBFF));
            g.fillPolygon(new int[] {left + cell * 7, left + cell * 7 - 8, left + cell * 7 - 8},
                    new int[] {top + cell * 2, top + cell * 2 - 6, top + cell * 2 + 6}, 3);
            g.dispose();
        }
    }
}
