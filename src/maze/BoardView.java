/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1
 * 1 - 5026251156 - Bintang Alfa Pramudya
 * 2 - 5026251098 - Muhammad Lutfi Aqil Hibatullah
 * 3 - 5026241169 - Muhammad Fairuz Ahnaf
 */

package maze;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * Draws the board and animates it: walls rise in, the player glides and squashes, bumping a wall
 * shakes it, visited squares leave a trail, the hint pulses and a win throws confetti.
 *
 * All animation runs on a simulated clock advanced by {@link #step(double)}, so it can be checked
 * without a window. The view only reads the game; it never changes it.
 */
@SuppressWarnings("serial")
final class BoardView extends JPanel {
    private static final Color VOID = new Color(0x0A0D1F);
    private static final Color FLOOR_A = new Color(0x1C2247);
    private static final Color FLOOR_B = new Color(0x232B58);
    private static final Color WALL_TOP = new Color(0x8173F8);
    private static final Color WALL_BOTTOM = new Color(0x3B3194);
    private static final Color FLASH = new Color(0xFF5470);
    private static final Color TRAIL = new Color(0x2DD4BF);
    private static final Color HINT = new Color(0xFBBF24);
    private static final Color EXIT = new Color(0x34D399);
    private static final Color PLAYER_LIGHT = new Color(0x9CC9FF);
    private static final Color PLAYER_DARK = new Color(0x2457E6);
    private static final Color[] CONFETTI = {
        new Color(0xFBBF24), new Color(0x34D399), new Color(0x60A5FA), new Color(0xF472B6), new Color(0xA78BFA)};

    private static final class Particle {
        double x, y, vx, vy, rot, vr, age, life, size;
        Color color;
        boolean dust; // dust and sparks: round, no gravity. Otherwise a falling confetti strip.
    }

    private final GameState game;
    private final Timer timer;
    private final Random random = new Random(7);
    private final Set<Cell> visited = new LinkedHashSet<>();
    private final List<Particle> particles = new ArrayList<>();

    private Cell hint;
    private double time;           // simulated seconds
    private double introStart;
    private double px, py;         // displayed player position in cell units (row, col of its top-left)
    private int faceDr, faceDc = 1;
    private double bumpStart = -10;
    private int bumpDr, bumpDc;
    private Cell flashCell;
    private double flashStart = -10;
    private double shakeStart = -10;
    private double winStart = -1;
    private int bumpEvents;
    private long lastTick;

    // layout of the last paint
    private double cs, ox, oy;

    BoardView(GameState game) {
        this.game = game;
        setOpaque(false);
        Maze maze = game.maze();
        setPreferredSize(new Dimension(Math.max(560, maze.width() * 64 + 24), Math.max(300, maze.height() * 64 + 24)));
        timer = new Timer(16, event -> tick());
        onReset();
    }

    // ---- events from the controller -------------------------------------------------------------

    void setHint(Cell hint) {
        this.hint = hint;
    }

    /** The player has just moved from {@code from} to the current position by (dr, dc). */
    void onMoved(Cell from, int dr, int dc) {
        faceDr = dr;
        faceDc = dc;
        visited.add(game.player());
        for (int i = 0; i < 4; i++) {
            spawn(from.col() + 0.5, from.row() + 0.5, rnd(-0.8, 0.8), rnd(-0.8, 0.8), 0.35, 0.07, Color.LIGHT_GRAY, true);
        }
    }

    /** The player tried to move by (dr, dc) and was blocked. */
    void onBump(int dr, int dc) {
        bumpEvents++;
        bumpStart = time;
        bumpDr = dr;
        bumpDc = dc;
        faceDr = dr;
        faceDc = dc;
        Cell p = game.player();
        Cell target = p.offset(dr, dc);
        Maze maze = game.maze();
        boolean inside = target.row() >= 0 && target.row() < maze.height()
                && target.col() >= 0 && target.col() < maze.width();
        if (inside && !maze.open(target)) {
            flashCell = target;
            flashStart = time;
        } else {
            shakeStart = time;
        }
        for (int i = 0; i < 7; i++) {
            spawn(p.col() + 0.5 + dc * 0.5, p.row() + 0.5 + dr * 0.5,
                    dc * 1.5 + rnd(-1.5, 1.5), dr * 1.5 + rnd(-1.5, 1.5), 0.3, 0.05, FLASH, true);
        }
    }

    void onWin() {
        winStart = time;
        Cell exit = game.maze().exit();
        for (int i = 0; i < 120; i++) {
            Particle q = spawn(exit.col() + 0.5, exit.row() + 0.5, rnd(-3.5, 3.5), rnd(-7, -2),
                    rnd(1.8, 2.8), rnd(0.07, 0.14), CONFETTI[random.nextInt(CONFETTI.length)], false);
            q.rot = rnd(0, Math.PI * 2);
            q.vr = rnd(-9, 9);
        }
    }

    void onReset() {
        Cell start = game.player();
        px = start.col();
        py = start.row();
        faceDr = 0;
        faceDc = 1;
        visited.clear();
        visited.add(start);
        particles.clear();
        hint = null;
        flashCell = null;
        bumpStart = -10;
        shakeStart = -10;
        winStart = -1;
        introStart = time;
    }

    // ---- animation clock --------------------------------------------------------------------------

    @Override
    public void addNotify() {
        super.addNotify();
        lastTick = 0;
        timer.start();
    }

    @Override
    public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = lastTick == 0 ? 0.016 : (now - lastTick) / 1e9;
        lastTick = now;
        step(Math.min(dt, 0.05));
    }

    /** Advances every animation by dt seconds. */
    void step(double dt) {
        time += dt;
        Cell p = game.player();
        double follow = 1 - Math.exp(-dt * 22); // time-based smoothing: frame-rate independent glide
        px += (p.col() - px) * follow;
        py += (p.row() - py) * follow;
        for (Iterator<Particle> it = particles.iterator(); it.hasNext();) {
            Particle q = it.next();
            q.age += dt;
            if (q.age >= q.life) {
                it.remove();
                continue;
            }
            q.x += q.vx * dt;
            q.y += q.vy * dt;
            if (!q.dust) q.vy += 9.0 * dt;
            q.rot += q.vr * dt;
        }
        repaint();
    }

    private double rnd(double lo, double hi) {
        return lo + random.nextDouble() * (hi - lo);
    }

    private Particle spawn(double x, double y, double vx, double vy, double life, double size, Color color, boolean dust) {
        Particle q = new Particle();
        q.x = x;
        q.y = y;
        q.vx = vx;
        q.vy = vy;
        q.life = life;
        q.size = size;
        q.color = color;
        q.dust = dust;
        particles.add(q);
        return q;
    }

    // ---- accessors for maze.Checks ------------------------------------------------------------------

    int trailSize() { return visited.size(); }
    int bumpEvents() { return bumpEvents; }
    int particleCount() { return particles.size(); }
    double displayX() { return px; }
    double displayY() { return py; }
    boolean flashing(Cell cell) { return cell.equals(flashCell) && time - flashStart < 0.35; }

    // ---- painting ----------------------------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        try {
            render(g);
        } finally {
            g.dispose();
        }
    }

    private void render(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Maze maze = game.maze();
        int rows = maze.height();
        int cols = maze.width();
        cs = Math.max(8, Math.min(96, Math.min((getWidth() - 24.0) / cols, (getHeight() - 24.0) / rows)));
        double bw = cs * cols;
        double bh = cs * rows;
        ox = (getWidth() - bw) / 2;
        oy = (getHeight() - bh) / 2;

        double shake = time - shakeStart; // bumping the outer border shakes the whole board
        if (shake >= 0 && shake < 0.4) {
            double f = 1 - shake / 0.4;
            ox += Math.sin(shake * 80) * cs * 0.05 * f;
            oy += Math.cos(shake * 95) * cs * 0.03 * f;
        }

        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(ox - 8, oy - 4, bw + 16, bh + 16, 26, 26));
        g.setPaint(new GradientPaint(0f, (float) oy, new Color(0x151A3A), 0f, (float) (oy + bh), VOID));
        g.fill(new RoundRectangle2D.Double(ox - 8, oy - 8, bw + 16, bh + 16, 26, 26));

        paintFloor(g, maze);
        paintTrail(g);
        paintStart(g, maze.start());
        paintExit(g, maze.exit());
        paintHint(g);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!maze.open(new Cell(r, c))) paintWall(g, r, c);
            }
        }
        paintPlayer(g);
        paintParticles(g);
        if (winStart >= 0) paintVictory(g, bw, bh);
    }

    private void paintFloor(Graphics2D g, Maze maze) {
        for (int r = 0; r < maze.height(); r++) {
            for (int c = 0; c < maze.width(); c++) {
                if (!maze.open(new Cell(r, c))) continue;
                g.setColor(((r + c) & 1) == 0 ? FLOOR_A : FLOOR_B);
                g.fill(tile(r, c, 0.04, 0.2));
            }
        }
    }

    private void paintTrail(Graphics2D g) {
        int n = visited.size();
        int i = 0;
        for (Cell cell : visited) {
            i++;
            g.setColor(alpha(TRAIL, 26));
            g.fill(tile(cell.row(), cell.col(), 0.04, 0.2));
            if (cell.equals(game.player())) continue;
            double r = cs * 0.07;
            g.setColor(alpha(TRAIL, 60 + 120 * i / n)); // older footprints are fainter
            g.fill(new Ellipse2D.Double(cx(cell.col()) - r, cy(cell.row()) - r, 2 * r, 2 * r));
        }
    }

    private void paintStart(Graphics2D g, Cell start) {
        double r = cs * 0.27;
        g.setColor(alpha(PLAYER_LIGHT, 110));
        g.setStroke(new BasicStroke((float) (cs * 0.035), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                new float[] {(float) (cs * 0.07), (float) (cs * 0.07)}, 0f));
        g.draw(new Ellipse2D.Double(cx(start.col()) - r, cy(start.row()) - r, 2 * r, 2 * r));
        g.setStroke(new BasicStroke(1f));
    }

    private void paintExit(Graphics2D g, Cell exit) {
        double x = cx(exit.col());
        double y = cy(exit.row());
        double pulse = 0.5 + 0.5 * Math.sin(time * 3);
        double glow = cs * (0.62 + 0.10 * pulse);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) glow, new float[] {0f, 1f},
                new Color[] {alpha(EXIT, 190), alpha(EXIT, 0)}));
        g.fill(new Ellipse2D.Double(x - glow, y - glow, glow * 2, glow * 2));
        double ring = cs * 0.27;
        g.setColor(EXIT);
        g.setStroke(new BasicStroke((float) (cs * 0.06), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                new float[] {(float) (cs * 0.12), (float) (cs * 0.09)}, (float) (time * cs * 0.3)));
        g.draw(new Ellipse2D.Double(x - ring, y - ring, ring * 2, ring * 2));
        g.setStroke(new BasicStroke(1f));
        double core = cs * 0.15 * (0.9 + 0.2 * pulse);
        g.setColor(new Color(0xD1FAE5));
        g.fill(new Ellipse2D.Double(x - core, y - core, core * 2, core * 2));
    }

    private void paintHint(Graphics2D g) {
        if (hint == null) return;
        Cell p = game.player();
        double pulse = 0.5 + 0.5 * Math.sin(time * 5);
        RoundRectangle2D tile = tile(hint.row(), hint.col(), 0.04, 0.2);
        g.setColor(alpha(HINT, (int) (60 + 70 * pulse)));
        g.fill(tile);
        g.setColor(alpha(HINT, 210));
        g.setStroke(new BasicStroke((float) (cs * 0.05)));
        g.draw(tile);
        g.setStroke(new BasicStroke(1f));

        int dx = hint.col() - p.col();
        int dy = hint.row() - p.row();
        if (Math.abs(dx) + Math.abs(dy) != 1) return;
        double bob = Math.sin(time * 6) * cs * 0.04; // the arrow nudges in the suggested direction
        double x = cx(hint.col()) + dx * bob;
        double y = cy(hint.row()) + dy * bob;
        double s = cs * 0.2;
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(x + dx * s * 1.2, y + dy * s * 1.2);
        arrow.lineTo(x - dx * s * 0.6 - dy * s, y - dy * s * 0.6 + dx * s);
        arrow.lineTo(x - dx * s * 0.6 + dy * s, y - dy * s * 0.6 - dx * s);
        arrow.closePath();
        g.setColor(HINT);
        g.fill(arrow);
    }

    private void paintWall(Graphics2D g, int r, int c) {
        double k = clamp((time - introStart - (r + c) * 0.035) / 0.35, 0, 1);
        double scale = easeOutBack(k); // walls rise in, staggered from the top-left corner
        if (scale <= 0.001) return;

        double flash = 0;
        double jx = 0;
        double jy = 0;
        if (flashCell != null && flashCell.row() == r && flashCell.col() == c) {
            double ft = time - flashStart;
            if (ft >= 0 && ft < 0.35) {
                flash = 1 - ft / 0.35;
                jx = Math.sin(ft * 70) * flash * cs * 0.05; // a bumped wall shakes and flashes
                jy = Math.cos(ft * 90) * flash * cs * 0.03;
            }
        }
        double near = clamp(1.7 - Math.hypot(px - c, py - r), 0, 1); // walls glow when the player is close
        double size = (cs * 0.92) * scale * (1 + 0.04 * near);
        double x = cx(c) + jx;
        double y = cy(r) + jy;
        double arc = cs * 0.22 * scale;
        RoundRectangle2D body = new RoundRectangle2D.Double(x - size / 2, y - size / 2, size, size, arc, arc);

        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new RoundRectangle2D.Double(x - size / 2, y - size / 2 + cs * 0.05, size, size, arc, arc));
        Color top = mix(mix(WALL_TOP, Color.WHITE, 0.25 * near), FLASH, flash);
        Color bottom = mix(WALL_BOTTOM, FLASH, flash * 0.7);
        g.setPaint(new GradientPaint((float) x, (float) (y - size / 2), top, (float) x, (float) (y + size / 2), bottom));
        g.fill(body);
        g.setColor(alpha(Color.WHITE, (int) (45 + 90 * near)));
        g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.025)));
        g.draw(body);
        g.setColor(alpha(Color.BLACK, 40)); // a seam makes each square read as a block
        g.drawLine((int) (x - size * 0.38), (int) y, (int) (x + size * 0.38), (int) y);
        g.setStroke(new BasicStroke(1f));
    }

    private void paintPlayer(Graphics2D g) {
        double bt = (time - bumpStart) / 0.22;
        double bump = (bt >= 0 && bt < 1) ? Math.sin(bt * Math.PI) * 0.2 : 0;
        double x = ox + (px + 0.5 + bumpDc * bump) * cs;
        double y = oy + (py + 0.5 + bumpDr * bump) * cs;
        Cell p = game.player();
        double remaining = Math.hypot(p.col() - px, p.row() - py);
        double stretch = 1 + Math.min(0.3, remaining * 0.45); // stretches while gliding
        double breathe = 1 + 0.035 * Math.sin(time * 3.2);
        double r = cs * 0.3 * breathe;
        boolean horizontal = Math.abs(p.col() - px) >= Math.abs(p.row() - py);
        double w = horizontal ? r * stretch : r / Math.sqrt(stretch);
        double h = horizontal ? r / Math.sqrt(stretch) : r * stretch;

        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new Ellipse2D.Double(x - r * 0.9, y + r * 0.55, r * 1.8, r * 0.6));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - w * 0.35, y - h * 0.4),
                (float) (Math.max(w, h) * 1.8), new float[] {0f, 1f}, new Color[] {PLAYER_LIGHT, PLAYER_DARK}));
        Ellipse2D body = new Ellipse2D.Double(x - w, y - h, w * 2, h * 2);
        g.fill(body);
        g.setColor(alpha(Color.WHITE, 120));
        g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.025)));
        g.draw(body);
        g.setStroke(new BasicStroke(1f));

        double fx = faceDc;
        double fy = faceDr;
        double ex = x + fx * r * 0.28;
        double ey = y + fy * r * 0.28;
        double sep = r * 0.38;
        double er = r * 0.24;
        double pr = er * 0.52;
        for (int side = -1; side <= 1; side += 2) { // two eyes, looking where the player last moved
            double ax = ex - fy * sep * side;
            double ay = ey + fx * sep * side;
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(ax - er, ay - er, er * 2, er * 2));
            g.setColor(new Color(0x0B1020));
            g.fill(new Ellipse2D.Double(ax + fx * er * 0.35 - pr, ay + fy * er * 0.35 - pr, pr * 2, pr * 2));
        }
    }

    private void paintParticles(Graphics2D g) {
        for (Particle q : particles) {
            double life = 1 - q.age / q.life;
            int a = (int) Math.round(255 * Math.min(1, life * 1.6));
            double x = ox + q.x * cs;
            double y = oy + q.y * cs;
            double s = q.size * cs;
            g.setColor(alpha(q.color, a));
            if (q.dust) {
                s *= 0.5 + 0.5 * life;
                g.fill(new Ellipse2D.Double(x - s, y - s, 2 * s, 2 * s));
            } else {
                AffineTransform saved = g.getTransform();
                g.rotate(q.rot, x, y);
                g.fill(new Rectangle2D.Double(x - s, y - s * 0.55, 2 * s, 1.1 * s));
                g.setTransform(saved);
            }
        }
    }

    private void paintVictory(Graphics2D g, double bw, double bh) {
        double f = clamp((time - winStart) / 0.45, 0, 1);
        g.setColor(alpha(Color.BLACK, (int) (120 * f)));
        g.fill(new RoundRectangle2D.Double(ox - 8, oy - 8, bw + 16, bh + 16, 26, 26));

        double scale = easeOutBack(f);
        double pw = Math.min(bw * 0.86, cs * 7) * scale;
        double ph = Math.min(bh * 0.7, cs * 2.1) * scale;
        double x = getWidth() / 2.0 - pw / 2;
        double y = getHeight() / 2.0 - ph / 2;
        RoundRectangle2D panel = new RoundRectangle2D.Double(x, y, pw, ph, 24, 24);
        g.setColor(alpha(new Color(0x10153A), 238));
        g.fill(panel);
        g.setColor(EXIT);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(panel);
        g.setStroke(new BasicStroke(1f));
        if (f < 1) return;

        int moves = game.moves();
        String title = "You escaped!";
        String sub = "in " + moves + (moves == 1 ? " move" : " moves") + "   -   press R to play again";
        int titleSize = (int) clamp(cs * 0.5, 16, 38);
        int subSize = (int) clamp(cs * 0.2, 11, 16);
        g.setFont(new Font("Segoe UI", Font.BOLD, titleSize));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Color.WHITE);
        g.drawString(title, (int) (getWidth() / 2.0 - fm.stringWidth(title) / 2.0), (int) (y + ph * 0.48));
        g.setFont(new Font("Segoe UI", Font.PLAIN, subSize));
        fm = g.getFontMetrics();
        g.setColor(new Color(0xA7F3D0));
        g.drawString(sub, (int) (getWidth() / 2.0 - fm.stringWidth(sub) / 2.0), (int) (y + ph * 0.78));
    }

    // ---- small helpers ------------------------------------------------------------------------------------

    private double cx(int col) { return ox + (col + 0.5) * cs; }

    private double cy(int row) { return oy + (row + 0.5) * cs; }

    private RoundRectangle2D tile(int row, int col, double inset, double arc) {
        return new RoundRectangle2D.Double(ox + (col + inset) * cs, oy + (row + inset) * cs,
                cs * (1 - 2 * inset), cs * (1 - 2 * inset), cs * arc, cs * arc);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double easeOutBack(double k) {
        double c1 = 1.70158;
        double c3 = c1 + 1;
        return 1 + c3 * Math.pow(k - 1, 3) + c1 * Math.pow(k - 1, 2);
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) clamp(a, 0, 255));
    }

    private static Color mix(Color a, Color b, double t) {
        t = clamp(t, 0, 1);
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}
