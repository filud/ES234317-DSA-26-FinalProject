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

import maze.Cell;
import maze.Maze;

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
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
    private static final Color REBUILD = new Color(0x22D3EE);
    /** Ball colours of players 1 to 4: {light, dark}. */
    static final Color[][] PLAYER_COLORS = {
        {new Color(0x9CC9FF), new Color(0x2457E6)},
        {new Color(0xF9A8D4), new Color(0xDB2777)},
        {new Color(0xD9F99D), new Color(0x65A30D)},
        {new Color(0xFDBA74), new Color(0xEA580C)}};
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
    private final int players;
    private final List<Set<Cell>> trails = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final Map<Cell, Double> wallStart = new HashMap<>();    // walls that rose after a rebuild
    private final Map<Cell, Double> wallGone = new HashMap<>();     // walls that sank after a rebuild

    private Cell hint;
    private double time;           // simulated seconds
    private double introStart;
    private final double[] px, py;     // displayed positions in cell units (row, col of the top-left)
    private final double[] ax, ay;     // displayed offset inside the cell when players share a square
    private final double[] radius;     // displayed ball size factor (smaller when sharing)
    private final int[] faceDr, faceDc;
    private final double[] bumpStart;
    private final int[] bumpDr, bumpDc;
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
        players = game.playerCount();
        px = new double[players];
        py = new double[players];
        ax = new double[players];
        ay = new double[players];
        radius = new double[players];
        faceDr = new int[players];
        faceDc = new int[players];
        bumpStart = new double[players];
        bumpDr = new int[players];
        bumpDc = new int[players];
        for (int i = 0; i < players; i++) trails.add(new LinkedHashSet<>());
        setOpaque(false);
        Maze maze = game.maze();
        // 64 px per square on small boards; bigger mazes get smaller squares so the window stays on screen
        int square = (int) Math.max(24, Math.min(64, Math.min(920.0 / maze.width(), 600.0 / maze.height())));
        setPreferredSize(new Dimension(Math.max(560, maze.width() * square + 24), Math.max(300, maze.height() * square + 24)));
        timer = new Timer(16, event -> tick());
        onReset();
    }

    // ---- events from the controller -------------------------------------------------------------

    void setHint(Cell hint) {
        this.hint = hint;
    }

    /** Player 1 has just moved (single-player shortcut). */
    void onMoved(Cell from, int dr, int dc) { onMoved(0, from, dr, dc); }

    /** Player {@code who} has just moved from {@code from} to its current position by (dr, dc). */
    void onMoved(int who, Cell from, int dr, int dc) {
        faceDr[who] = dr;
        faceDc[who] = dc;
        trails.get(who).add(game.player(who));
        for (int i = 0; i < 4; i++) {
            spawn(from.col() + 0.5, from.row() + 0.5, rnd(-0.8, 0.8), rnd(-0.8, 0.8), 0.35, 0.07, Color.LIGHT_GRAY, true);
        }
    }

    void onBump(int dr, int dc) { onBump(0, dr, dc); }

    /** Player {@code who} tried to move by (dr, dc) and was blocked. */
    void onBump(int who, int dr, int dc) {
        bumpEvents++;
        bumpStart[who] = time;
        bumpDr[who] = dr;
        bumpDc[who] = dc;
        faceDr[who] = dr;
        faceDc[who] = dc;
        Cell p = game.player(who);
        Cell target = p.offset(dr, dc);
        Maze maze = game.maze();
        if (maze.inside(target) && !maze.open(target)) {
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

    /** One player (not the last) reached the exit: a small burst of confetti. */
    void onFinish(int who) {
        Cell exit = game.maze().exit();
        for (int i = 0; i < 40; i++) {
            Particle q = spawn(exit.col() + 0.5, exit.row() + 0.5, rnd(-2.5, 2.5), rnd(-5, -1.5),
                    rnd(1.2, 2.0), rnd(0.06, 0.1), PLAYER_COLORS[who][i % 2], false);
            q.rot = rnd(0, Math.PI * 2);
            q.vr = rnd(-9, 9);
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

    /** Walls were moved by a rebuild: new walls rise with a cyan glow, removed walls sink away. */
    void onRebuild(Set<Cell> changed) {
        Maze maze = game.maze();
        for (Cell cell : changed) {
            if (maze.open(cell)) {
                wallStart.remove(cell);
                wallGone.put(cell, time);
                for (int i = 0; i < 5; i++) {
                    spawn(cell.col() + 0.5, cell.row() + 0.5, rnd(-1.2, 1.2), rnd(-1.2, 1.2), 0.5, 0.06, REBUILD, true);
                }
            } else {
                wallGone.remove(cell);
                wallStart.put(cell, time);
            }
        }
    }

    void onReset() {
        Cell start = game.maze().start();
        for (int i = 0; i < players; i++) {
            px[i] = start.col();
            py[i] = start.row();
            ax[i] = 0;
            ay[i] = 0;
            radius[i] = 1;
            faceDr[i] = 0;
            faceDc[i] = 1;
            bumpStart[i] = -10;
            Set<Cell> trail = trails.get(i);
            trail.clear();
            trail.add(start);
        }
        particles.clear();
        wallStart.clear();
        wallGone.clear();
        hint = null;
        flashCell = null;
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
        double follow = 1 - Math.exp(-dt * 22); // time-based smoothing: frame-rate independent glide
        for (int i = 0; i < players; i++) {
            Cell p = game.player(i);
            px[i] += (p.col() - px[i]) * follow;
            py[i] += (p.row() - py[i]) * follow;
            // players on the same square share it: smaller balls, spread around the centre
            int sharing = 0;
            int rank = 0;
            for (int j = 0; j < players; j++) {
                if (!game.player(j).equals(p)) continue;
                if (j < i) rank++;
                sharing++;
            }
            double[] spot = spot(sharing, rank);
            ax[i] += (spot[0] - ax[i]) * follow;
            ay[i] += (spot[1] - ay[i]) * follow;
            double size = sharing == 1 ? 1 : sharing == 2 ? 0.72 : 0.6;
            radius[i] += (size - radius[i]) * follow;
        }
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

    /** Offset (in squares) of the rank-th of n balls sharing one square. */
    private static double[] spot(int n, int rank) {
        if (n <= 1) return new double[] {0, 0};
        if (n == 2) return new double[] {rank == 0 ? -0.2 : 0.2, 0};
        if (n == 3) return new double[][] {{0, -0.2}, {-0.2, 0.17}, {0.2, 0.17}}[rank];
        return new double[] {rank % 2 == 0 ? -0.2 : 0.2, rank < 2 ? -0.2 : 0.2};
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

    int trailSize() {
        Set<Cell> all = new LinkedHashSet<>();
        for (Set<Cell> trail : trails) all.addAll(trail);
        return all.size();
    }
    int bumpEvents() { return bumpEvents; }
    int particleCount() { return particles.size(); }
    double displayX() { return px[0]; }
    double displayY() { return py[0]; }
    double displayX(int who) { return px[who]; }
    double displayY(int who) { return py[who]; }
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
        for (int i = 0; i < players; i++) paintTrail(g, i);
        paintStart(g, maze.start());
        paintExit(g, maze.exit());
        paintHint(g);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!maze.open(new Cell(r, c))) paintWall(g, r, c);
            }
        }
        paintGhosts(g);
        if (!game.won()) paintTurnRing(g);
        for (int i = 0; i < players; i++) paintPlayer(g, i);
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

    private void paintTrail(Graphics2D g, int who) {
        Set<Cell> visited = trails.get(who);
        Color color = players == 1 ? TRAIL : PLAYER_COLORS[who][0];
        int n = visited.size();
        int i = 0;
        for (Cell cell : visited) {
            i++;
            g.setColor(alpha(color, 26));
            g.fill(tile(cell.row(), cell.col(), 0.04, 0.2));
            if (cell.equals(game.player(who))) continue;
            double r = cs * 0.07;
            double dx = players == 1 ? 0 : (who % 2 - 0.5) * cs * 0.25; // footprints of different players do not overlap
            double dy = players == 1 ? 0 : (who / 2 - 0.5) * cs * 0.25;
            g.setColor(alpha(color, 60 + 120 * i / n)); // older footprints are fainter
            g.fill(new Ellipse2D.Double(cx(cell.col()) + dx - r, cy(cell.row()) + dy - r, 2 * r, 2 * r));
        }
    }

    private void paintStart(Graphics2D g, Cell start) {
        double r = cs * 0.27;
        g.setColor(alpha(PLAYER_COLORS[0][0], 110));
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
        Double rebuilt = wallStart.get(new Cell(r, c));
        double k = rebuilt != null ? clamp((time - rebuilt) / 0.35, 0, 1)
                : clamp((time - introStart - (r + c) * 0.035) / 0.35, 0, 1);
        double scale = easeOutBack(k); // walls rise in, staggered from the top-left corner
        if (scale <= 0.001) return;
        double glow = rebuilt != null ? clamp(1 - (time - rebuilt) / 0.9, 0, 1) : 0; // freshly moved wall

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
        double near = 0; // walls glow when a player is close
        for (int i = 0; i < players; i++) near = Math.max(near, clamp(1.7 - Math.hypot(px[i] - c, py[i] - r), 0, 1));
        double size = (cs * 0.92) * scale * (1 + 0.04 * near);
        double x = cx(c) + jx;
        double y = cy(r) + jy;
        double arc = cs * 0.22 * scale;
        RoundRectangle2D body = new RoundRectangle2D.Double(x - size / 2, y - size / 2, size, size, arc, arc);

        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new RoundRectangle2D.Double(x - size / 2, y - size / 2 + cs * 0.05, size, size, arc, arc));
        Color top = mix(mix(mix(WALL_TOP, Color.WHITE, 0.25 * near), REBUILD, glow), FLASH, flash);
        Color bottom = mix(mix(WALL_BOTTOM, REBUILD, glow * 0.6), FLASH, flash * 0.7);
        g.setPaint(new GradientPaint((float) x, (float) (y - size / 2), top, (float) x, (float) (y + size / 2), bottom));
        g.fill(body);
        g.setColor(alpha(Color.WHITE, (int) (45 + 90 * near)));
        g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.025)));
        g.draw(body);
        g.setColor(alpha(Color.BLACK, 40)); // a seam makes each square read as a block
        g.drawLine((int) (x - size * 0.38), (int) y, (int) (x + size * 0.38), (int) y);
        g.setStroke(new BasicStroke(1f));
    }

    /** Walls that were just removed shrink away instead of vanishing. */
    private void paintGhosts(Graphics2D g) {
        for (Iterator<Map.Entry<Cell, Double>> it = wallGone.entrySet().iterator(); it.hasNext();) {
            Map.Entry<Cell, Double> e = it.next();
            double k = (time - e.getValue()) / 0.3;
            if (k >= 1) {
                it.remove();
                continue;
            }
            double size = cs * 0.92 * (1 - k);
            double x = cx(e.getKey().col());
            double y = cy(e.getKey().row());
            g.setColor(alpha(REBUILD, (int) (170 * (1 - k))));
            g.fill(new RoundRectangle2D.Double(x - size / 2, y - size / 2, size, size, cs * 0.2, cs * 0.2));
        }
    }

    /** With several players, a pulsing ring shows whose turn it is. */
    private void paintTurnRing(Graphics2D g) {
        if (players < 2) return;
        int who = game.current();
        double x = ox + (px[who] + 0.5 + ax[who]) * cs;
        double y = oy + (py[who] + 0.5 + ay[who]) * cs;
        double pulse = 0.5 + 0.5 * Math.sin(time * 6);
        double r = cs * (0.30 + 0.05 * pulse) * Math.max(0.75, radius[who]) + cs * 0.1;
        g.setColor(alpha(PLAYER_COLORS[who][0], (int) (120 + 110 * pulse)));
        g.setStroke(new BasicStroke((float) Math.max(1.5, cs * 0.05)));
        g.draw(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
        g.setStroke(new BasicStroke(1f));
    }

    private void paintPlayer(Graphics2D g, int who) {
        double bt = (time - bumpStart[who]) / 0.22;
        double bump = (bt >= 0 && bt < 1) ? Math.sin(bt * Math.PI) * 0.2 : 0;
        double x = ox + (px[who] + 0.5 + ax[who] + bumpDc[who] * bump) * cs;
        double y = oy + (py[who] + 0.5 + ay[who] + bumpDr[who] * bump) * cs;
        Cell p = game.player(who);
        double remaining = Math.hypot(p.col() - px[who], p.row() - py[who]);
        double stretch = 1 + Math.min(0.3, remaining * 0.45); // stretches while gliding
        double breathe = 1 + 0.035 * Math.sin(time * 3.2);
        double r = cs * 0.3 * breathe * radius[who];
        boolean horizontal = Math.abs(p.col() - px[who]) >= Math.abs(p.row() - py[who]);
        double w = horizontal ? r * stretch : r / Math.sqrt(stretch);
        double h = horizontal ? r / Math.sqrt(stretch) : r * stretch;
        Color light = PLAYER_COLORS[who][0];
        Color dark = PLAYER_COLORS[who][1];

        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new Ellipse2D.Double(x - r * 0.9, y + r * 0.55, r * 1.8, r * 0.6));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - w * 0.35, y - h * 0.4),
                (float) (Math.max(w, h) * 1.8), new float[] {0f, 1f}, new Color[] {light, dark}));
        Ellipse2D body = new Ellipse2D.Double(x - w, y - h, w * 2, h * 2);
        g.fill(body);
        g.setColor(alpha(Color.WHITE, 120));
        g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.025)));
        g.draw(body);
        g.setStroke(new BasicStroke(1f));

        double fx = faceDc[who];
        double fy = faceDr[who];
        double ex = x + fx * r * 0.28;
        double ey = y + fy * r * 0.28;
        double sep = r * 0.38;
        double er = r * 0.24;
        double pr = er * 0.52;
        for (int side = -1; side <= 1; side += 2) { // two eyes, looking where the player last moved
            double eyeX = ex - fy * sep * side;
            double eyeY = ey + fx * sep * side;
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(eyeX - er, eyeY - er, er * 2, er * 2));
            g.setColor(new Color(0x0B1020));
            g.fill(new Ellipse2D.Double(eyeX + fx * er * 0.35 - pr, eyeY + fy * er * 0.35 - pr, pr * 2, pr * 2));
        }
        if (players > 1 && cs >= 28 && radius[who] > 0.9) { // number tag above a ball that has its square to itself
            g.setFont(new Font("Segoe UI", Font.BOLD, (int) Math.max(9, cs * 0.2)));
            FontMetrics fm = g.getFontMetrics();
            String tag = "P" + (who + 1);
            g.setColor(Color.WHITE);
            g.drawString(tag, (int) (x - fm.stringWidth(tag) / 2.0), (int) (y - h - cs * 0.05));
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

        List<Integer> ranking = game.ranking();
        boolean solo = players == 1;
        double scale = easeOutBack(f);
        double fullW = Math.min(Math.max(bw * 0.86, 300), 520);
        double fullH = solo ? Math.min(Math.max(bh * 0.7, 140), cs * 2.6 + 60)
                : 96 + 30 * ranking.size();
        fullH = Math.min(fullH, Math.max(120, getHeight() - 24.0));
        double pw = fullW * scale;
        double ph = fullH * scale;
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

        double cx = getWidth() / 2.0;
        if (solo) {
            int moves = game.moves(0);
            String title = "You escaped!";
            String sub = "in " + moves + (moves == 1 ? " move" : " moves") + "   -   press R to play again";
            String points = "Score " + game.score(0);
            int titleSize = (int) clamp(fullH * 0.26, 16, 38);
            int subSize = (int) clamp(fullH * 0.1, 11, 16);
            center(g, title, new Font("Segoe UI", Font.BOLD, titleSize), Color.WHITE, cx, y + fullH * 0.36);
            center(g, points, new Font("Segoe UI", Font.BOLD, (int) clamp(titleSize * 0.8, 14, 30)),
                    new Color(0xFBBF24), cx, y + fullH * 0.62);
            center(g, sub, new Font("Segoe UI", Font.PLAIN, subSize), new Color(0xA7F3D0), cx, y + fullH * 0.85);
            return;
        }

        int winner = ranking.get(0);
        center(g, "Player " + (winner + 1) + " wins!", new Font("Segoe UI", Font.BOLD, 26),
                PLAYER_COLORS[winner][0], cx, y + 40);
        g.setFont(new Font("Segoe UI", Font.BOLD, 15));
        FontMetrics fm = g.getFontMetrics();
        double rowY = y + 78;
        double left = x + 28;
        double right = x + fullW - 28;
        int rank = 0;
        for (int who : ranking) {
            rank++;
            g.setColor(PLAYER_COLORS[who][1]);
            g.fill(new Ellipse2D.Double(left, rowY - 12, 14, 14));
            g.setColor(Color.WHITE);
            String left1 = Scoring.ordinal(rank) + "   P" + (who + 1) + "   " + game.moves(who) + " moves";
            g.drawString(left1, (int) (left + 24), (int) rowY);
            String pts = game.score(who) + " pts";
            g.setColor(new Color(0xFBBF24));
            g.drawString(pts, (int) (right - fm.stringWidth(pts)), (int) rowY);
            rowY += 30;
        }
        center(g, "press R to play again", new Font("Segoe UI", Font.PLAIN, 12), new Color(0xA7F3D0),
                cx, y + fullH - 12);
    }

    private void center(Graphics2D g, String text, Font font, Color color, double cx, double baseline) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, (int) (cx - fm.stringWidth(text) / 2.0), (int) baseline);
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
