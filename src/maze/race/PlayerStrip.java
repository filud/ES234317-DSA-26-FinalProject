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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;

/**
 * One pill per player under the title: colour, move count and, after finishing, place and score.
 * The pill of the player whose turn it is gets a bright outline. Only reads the game.
 */
@SuppressWarnings("serial")
final class PlayerStrip extends JPanel {
    private final GameState game;

    PlayerStrip(GameState game) {
        this.game = game;
        setOpaque(false);
        setPreferredSize(new Dimension(300, 34));
    }

    /** Text shown in the pill of one player (also used by the checks). */
    static String label(GameState game, int who) {
        String name = "P" + (who + 1);
        if (game.finished(who)) {
            return name + "  " + Scoring.ordinal(game.place(who)) + "  " + game.score(who) + " pts";
        }
        int moves = game.moves(who);
        return name + "  " + moves + (moves == 1 ? " move" : " moves");
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int n = game.playerCount();
        double gap = 8;
        double w = (getWidth() - gap * (n - 1)) / n;
        g.setFont(new Font("Segoe UI", Font.BOLD, 13));
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < n; i++) {
            double x = i * (w + gap);
            boolean turn = !game.won() && game.current() == i;
            Color dark = BoardView.PLAYER_COLORS[i][1];
            Color light = BoardView.PLAYER_COLORS[i][0];
            RoundRectangle2D pill = new RoundRectangle2D.Double(x, 2, w, getHeight() - 4, getHeight(), getHeight());
            g.setColor(new Color(dark.getRed(), dark.getGreen(), dark.getBlue(), turn ? 235 : game.finished(i) ? 150 : 90));
            g.fill(pill);
            if (turn) {
                g.setColor(light);
                g.setStroke(new java.awt.BasicStroke(2.5f));
                g.draw(pill);
            }
            g.setColor(Color.WHITE);
            String text = label(game, i);
            g.drawString(text, (int) (x + (w - fm.stringWidth(text)) / 2), (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
        }
        g.dispose();
    }
}
