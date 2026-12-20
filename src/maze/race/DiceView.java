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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Random;
import javax.swing.JPanel;
import javax.swing.Timer;

/** Shows the dice of the latest roll (they tumble for a moment) and how many steps are left. */
@SuppressWarnings("serial")
final class DiceView extends JPanel {
    private static final int TUMBLE_TICKS = 8;
    private static final int[][] PIPS = { // grid positions 0..8 (row * 3 + col) per face
        {}, {4}, {0, 8}, {0, 4, 8}, {0, 2, 6, 8}, {0, 2, 4, 6, 8}, {0, 2, 3, 5, 6, 8}};

    private final GameState game;
    private final Random random = new Random();
    private final Timer timer;
    private int[] shown = new int[0];
    private int ticks = TUMBLE_TICKS;

    DiceView(GameState game) {
        this.game = game;
        setOpaque(false);
        setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 24, 0, 0));
        setPreferredSize(new Dimension(game.diceCount() * 46 + 170, 46));
        timer = new Timer(70, e -> {
            ticks++;
            if (ticks >= TUMBLE_TICKS) {
                shown = game.lastRoll();
                ((Timer) e.getSource()).stop();
            } else {
                for (int i = 0; i < shown.length; i++) shown[i] = 1 + random.nextInt(6);
            }
            repaint();
        });
        timer.setRepeats(true);
    }

    /** A new roll: tumble, then settle on the real values. */
    void rolled() {
        shown = new int[game.diceCount()];
        for (int i = 0; i < shown.length; i++) shown[i] = 1 + random.nextInt(6);
        ticks = 0;
        timer.restart();
        repaint();
    }

    void clear() {
        timer.stop();
        ticks = TUMBLE_TICKS;
        shown = new int[0];
        repaint();
    }

    /** Text beside the dice (also used by the checks). */
    static String caption(GameState game) {
        if (game.won()) return "";
        if (game.remaining() > 0) {
            return game.remaining() + (game.remaining() == 1 ? " step left" : " steps left")
                    + (game.bonusRoll() ? "  + extra turn" : "");
        }
        return "Roll! (Space)";
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color accent = BoardView.PLAYER_COLORS[game.current()][1];
        int size = getHeight() - 6;
        int x = getInsets().left;
        int n = game.diceCount();
        for (int i = 0; i < n; i++) {
            int face = i < shown.length ? shown[i] : 0;
            RoundRectangle2D die = new RoundRectangle2D.Double(x, 3, size, size, 12, 12);
            g.setColor(face == 0 ? new Color(255, 255, 255, 40) : new Color(0xF8FAFC));
            g.fill(die);
            g.setColor(accent);
            g.setStroke(new BasicStroke(2.5f));
            g.draw(die);
            double pip = size * 0.11;
            for (int cell : PIPS[face]) {
                double cx = x + size * (0.25 + 0.25 * (cell % 3));
                double cy = 3 + size * (0.25 + 0.25 * (cell / 3));
                g.setColor(new Color(0x111827));
                g.fill(new Ellipse2D.Double(cx - pip, cy - pip, 2 * pip, 2 * pip));
            }
            x += size + 6;
        }
        g.setFont(new Font("Segoe UI", Font.BOLD, 14));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(game.remaining() > 0 ? new Color(0xFBBF24) : Color.WHITE);
        g.drawString(caption(game), x + 8, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
    }
}
