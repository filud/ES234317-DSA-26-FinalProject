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

import maze.Cell;
import maze.Maze;

import java.awt.BasicStroke;
import java.awt.AlphaComposite;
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
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.JButton;
import javax.swing.Timer;

/**
 * Draws the board and animates it: walls rise in, the player and guardian move, bumping a wall
 * shakes it, visited squares leave a trail, the hint pulses and a win throws confetti.
 *
 * All animation runs on a simulated clock advanced by {@link #step(double)}, so it can be checked
 * without a window. The view only reads the game; it never changes it.
 */
@SuppressWarnings("serial")
final class BoardView extends JPanel {
    private static final SpriteSheet HIEROPHANT_HERMIT_ATTACK =
            new SpriteSheet("assets/anim/bosses/22_hierophant_and_hermit_attack.png", 8, 8, false);
    private static final SpriteSheet FORTUNE_ATTACK =
            new SpriteSheet("assets/anim/bosses/21_fortune_attack.png", 8, 8, false);
    private static final SpriteSheet HIEROPHANT_HERMIT_IMPACT =
            new SpriteSheet("assets/anim/effects/22_hierophant_and_hermit_impact.png", 6, 14, false);
    private static final SpriteSheet FORTUNE_IMPACT =
            new SpriteSheet("assets/anim/effects/21_fortune_impact.png", 6, 14, false);
    private static final SpriteSheet PLAYER_HIT =
            new SpriteSheet("assets/anim/effects/player_hit.png", 4, 12, false);
    private static final SpriteSheet TELEGRAPH =
            new SpriteSheet("assets/anim/effects/telegraph_tile.png", 4, 4, true);

    private static final class SpriteSheet {
        private final BufferedImage image;
        private final int frames;
        private final double fps;
        private final boolean loop;

        SpriteSheet(String path, int frames, double fps, boolean loop) {
            try {
                image = ImageIO.read(java.nio.file.Paths.get(path).toFile());
            } catch (IOException e) {
                throw new IllegalStateException("Unable to load animation asset: " + path, e);
            }

            if (image == null || image.getWidth() % frames != 0 || image.getWidth() / frames != image.getHeight()) {
                throw new IllegalStateException("Invalid animation sprite sheet: " + path);
            }
            this.frames = frames;
            this.fps = fps;
            this.loop = loop;
        }

        int frameAt(double elapsed) {
            if (elapsed <= 0) return 0;
            int frame = (int) (elapsed * fps);
            return loop ? frame % frames : Math.min(frame, frames - 1);
        }

        void draw(Graphics2D g, int frame, double x, double y, double width, double height) {
            int frameWidth = image.getWidth() / frames;
            int selected = Math.max(0, Math.min(frames - 1, frame));
            g.drawImage(image, (int) x, (int) y, (int) (x + width), (int) (y + height),
                    selected * frameWidth, 0, (selected + 1) * frameWidth, image.getHeight(), null);
        }
    }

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

    private static final class PathNode {
        final Cell cell;
        final double cost;

        PathNode(Cell cell, double cost) {
            this.cell = cell;
            this.cost = cost;
        }
    }

    private final GameState game;
    private final Timer timer;
    private final Random random = new Random(7);
    private final Set<Cell> visited = new LinkedHashSet<>();
    private final List<Particle> particles = new ArrayList<>();

    private Cell hint;
    private double time;           // simulated seconds
    private double introStart;
    private double moveStart = -10;
    private double px, py;         // displayed player position in cell units (row, col of its top-left)
    private int faceDr, faceDc = 1;
    private double bumpStart = -10;
    private int bumpDr, bumpDc;
    private Cell flashCell;
    private double flashStart = -10;
    private double shakeStart = -10;
    private double winStart = -1;
    private double bossAttackStart = -1;
    private double bossWarningStart = -1;
    private double bossHitStart = -1;
    private Cell attackImpactCell;
    private boolean bossAttackHit;
    private int bumpEvents;
    private long lastTick;
    private Color playerLight = PLAYER_LIGHT;
    private Color playerDark = PLAYER_DARK;
    private BufferedImage playerSprite;
    private double playerDefaultFacing;
    private BossApp.SkinMotion playerMotion = BossApp.SkinMotion.BOUNCE;
    private String guardianName;
    private String guardianMarker;
    private Color guardianColor;
    private BossApp.Boss[] guardians = new BossApp.Boss[0];
    private Cell[] guardianTargets = new Cell[0];
    private double[] guardianX = new double[0];
    private double[] guardianY = new double[0];
    private int guardianTurn;
    private BossApp.BossAttack bossWarning;
    private BossApp.BossAttack activeBossAttack;
    private String bossHitName;
    private JButton victoryButton;

    // layout of the last paint
    private double cs, ox, oy;

    BoardView(GameState game) {
        this.game = game;
        setOpaque(false);
        setLayout(null);
        Maze maze = game.maze();
        setPreferredSize(new Dimension(
                Math.max(560, Math.min(900, maze.width() * 64 + 24)),
                Math.max(300, Math.min(520, maze.height() * 64 + 24))));
        timer = new Timer(16, event -> tick());
        onReset();
    }

    // ---- events from the controller -------------------------------------------------------------

    void setHint(Cell hint) {
        this.hint = hint;
    }

    void setPlayerSkin(BossApp.Skin skin) {
        playerLight = skin.light;
        playerDark = skin.dark;
        playerSprite = skin.sprite;
        playerDefaultFacing = skin.defaultFacing;
        playerMotion = skin.motion;
        repaint();
    }

    void setGuardian(BossApp.Boss... guardians) {
        this.guardians = guardians.clone();
        StringBuilder names = new StringBuilder();
        for (BossApp.Boss boss : guardians) {
            if (names.length() > 0) names.append(" & ");
            names.append(boss.name);
        }
        guardianName = names.toString();
        guardianMarker = guardians.length == 1 ? guardians[0].marker : Integer.toString(guardians.length);
        guardianColor = guardians[0].color;
        resetGuardianPositions();
        repaint();
    }

    void setBossWarning(BossApp.BossAttack attack) {
        if (attack != null && bossWarning == null) bossWarningStart = time;
        bossWarning = attack;
        repaint();
    }

    void onBossAttack(BossApp.BossAttack attack, Cell target, boolean hit) {
        activeBossAttack = attack;
        bossAttackStart = time;
        attackImpactCell = hit ? target : attack.target;
        bossAttackHit = hit;
        bossWarning = null;
        if (hit) {
            for (int i = 0; i < 20; i++) {
                spawn(target.col() + 0.5, target.row() + 0.5, rnd(-2.2, 2.2), rnd(-2.2, 2.2),
                        0.55, 0.09, new Color(0xFF5470), true);
            }
        }
        repaint();
    }

    void onBossHit(String name) {
        bossHitName = name;
        bossHitStart = time;
        shakeStart = time;
        repaint();
    }

    void setVictoryButton(JButton button) {
        victoryButton = button;
        add(button);
        button.setVisible(false);
    }

    /** The player has just moved from {@code from} to the current position by (dr, dc). */
    void onMoved(Cell from, int dr, int dc) {
        faceDr = dr;
        faceDc = dc;
        moveStart = time;
        moveGuardiansTowardPlayer();
        visited.add(game.player());
        for (int i = 0; i < 4; i++) {
            spawn(from.col() + 0.5, from.row() + 0.5, rnd(-0.8, 0.8), rnd(-0.8, 0.8),
                    0.35, 0.07, playerLight, true);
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
        onReset(true);
    }

    void onReset(boolean animateIntro) {
        Cell start = game.player();
        px = start.col();
        py = start.row();
        faceDr = 0;
        faceDc = 1;
        moveStart = -10;
        resetGuardianPositions();
        visited.clear();
        visited.add(start);
        particles.clear();
        hint = null;
        flashCell = null;
        bumpStart = -10;
        shakeStart = -10;
        winStart = -1;
        bossAttackStart = -1;
        bossWarningStart = -1;
        bossHitStart = -1;
        attackImpactCell = null;
        bossAttackHit = false;
        bossWarning = null;
        activeBossAttack = null;
        bossHitName = null;
        introStart = animateIntro ? time : time - mazeIntroDuration();
        revalidate();
        repaint();
    }

    double wallIntroProgress(int row, int col) {
        return clamp((time - introStart - (row + col) * 0.035) / 0.35, 0, 1);
    }

    private double mazeIntroDuration() {
        return (game.maze().height() + game.maze().width() - 2) * 0.035 + 0.35;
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
        double guardianFollow = 1 - Math.exp(-dt * 7);
        for (int i = 0; i < guardians.length; i++) {
            guardianX[i] += (guardianTargets[i].col() - guardianX[i]) * guardianFollow;
            guardianY[i] += (guardianTargets[i].row() - guardianY[i]) * guardianFollow;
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
    BufferedImage playerSprite() { return playerSprite; }
    double playerFacingRotation() {
        return Math.atan2(faceDr, faceDc) - playerDefaultFacing;
    }

    Point2D.Double playerIdleOffset(double atTime) {
        switch (playerMotion) {
            case FLOAT:
                return new Point2D.Double(0.025 * Math.sin(atTime * 1.7),
                        0.055 * Math.sin(atTime * 2.4));
            case DRIFT:
                return new Point2D.Double(0.065 * Math.sin(atTime * 1.1),
                        0.025 * Math.sin(atTime * 1.8 + 0.8));
            case ORBIT:
                return new Point2D.Double(0.04 * Math.cos(atTime * 2.2),
                        0.04 * Math.sin(atTime * 2.2));
            case BOUNCE:
            default:
                return new Point2D.Double(0, 0.035 * Math.sin(atTime * 4.2));
        }
    }

    double playerIdleRotation(double atTime) {
        switch (playerMotion) {
            case FLOAT: return 0.025 * Math.sin(atTime * 1.3);
            case DRIFT: return 0.045 * Math.sin(atTime * 1.1);
            case ORBIT: return 0.09 * Math.sin(atTime * 2.2);
            case BOUNCE:
            default: return 0.025 * Math.sin(atTime * 4.2);
        }
    }

    double playerIdleOpacity(double atTime) {
        return playerMotion == BossApp.SkinMotion.DRIFT
                ? 0.84 + 0.16 * (0.5 + 0.5 * Math.sin(atTime * 1.8)) : 1;
    }
    Point2D.Double guardianOffset(BossApp.Boss boss, int index, double atTime) {
        double pairedOffset = guardians.length > 1
                ? (index - (guardians.length - 1) / 2.0) * 0.36 : 0;
        if (boss == BossApp.Boss.FORTUNE) {
            double orbit = atTime * 1.7;
            return new Point2D.Double(0.23 * Math.cos(orbit), 0.23 * Math.sin(orbit));
        }
        if (boss == BossApp.Boss.HANGED_MAN) {
            double sway = atTime * 1.15;
            return new Point2D.Double(pairedOffset + 0.055 * Math.sin(sway),
                    0.2 + 0.2 * Math.sin(sway * 0.8));
        }
        if (boss == BossApp.Boss.MOON) {
            double orbit = atTime * 0.72;
            return new Point2D.Double(pairedOffset + 0.16 * Math.cos(orbit),
                    0.08 + 0.1 * Math.sin(orbit));
        }
        if (boss == BossApp.Boss.TEMPERANCE) {
            double phase = atTime * 1.25;
            return new Point2D.Double(pairedOffset + 0.045 * Math.sin(phase),
                    0.12 + 0.035 * Math.sin(phase * 2));
        }
        if (boss == BossApp.Boss.HERMIT) {
            return new Point2D.Double(pairedOffset + 0.12 * Math.sin(atTime * 0.9),
                    0.1 + 0.13 * Math.cos(atTime * 0.75));
        }
        if (boss == BossApp.Boss.THE_FOOL) {
            double leap = Math.abs(Math.sin(atTime * 2.4));
            return new Point2D.Double(pairedOffset + 0.07 * Math.sin(atTime * 1.8),
                    0.04 + leap * 0.17);
        }
        if (boss == BossApp.Boss.DEATH) {
            return new Point2D.Double(pairedOffset + 0.045 * Math.sin(atTime * 0.65),
                    0.11 + 0.035 * Math.cos(atTime * 0.8));
        }
        if (boss == BossApp.Boss.THE_WORLD) {
            double orbit = atTime * 0.48;
            return new Point2D.Double(pairedOffset + 0.11 * Math.cos(orbit),
                    0.1 + 0.1 * Math.sin(orbit));
        }
        return new Point2D.Double(pairedOffset, 0.1 * Math.sin(atTime * 2.7));
    }

    double guardianRotation(BossApp.Boss boss, double atTime) {
        if (boss == BossApp.Boss.FORTUNE) return atTime * 1.7;
        if (boss == BossApp.Boss.HANGED_MAN) return 0.12 * Math.sin(atTime * 0.92);
        if (boss == BossApp.Boss.MOON) return -0.035 * atTime;
        if (boss == BossApp.Boss.HERMIT) return 0.06 * Math.sin(atTime * 0.75);
        if (boss == BossApp.Boss.THE_FOOL) return 0.08 * Math.sin(atTime * 2.4);
        if (boss == BossApp.Boss.DEATH) return -0.025 * Math.sin(atTime * 0.6);
        if (boss == BossApp.Boss.THE_WORLD) return 0.025 * Math.sin(atTime * 0.45);
        return 0.045 * Math.sin(atTime * 2.7);
    }

    double guardianOpacity(BossApp.Boss boss, double atTime) {
        return boss == BossApp.Boss.HERMIT ? 0.55 + 0.45 * (0.5 + 0.5 * Math.sin(atTime * 1.5)) : 1;
    }

    int warningFrame() { return TELEGRAPH.frameAt(time - bossWarningStart); }
    boolean bossDefeatActive() { return bossHitStart >= 0; }
    int bossAttackFrame() {
        if (activeBossAttack == null) return -1;
        return attackSheet(activeBossAttack.boss).frameAt(time - bossAttackStart);
    }
    int impactFrame() {
        if (activeBossAttack == null) return -1;
        return impactSheet(activeBossAttack.boss).frameAt(time - bossAttackStart);
    }

    private static SpriteSheet attackSheet(BossApp.Boss boss) {
        return boss == BossApp.Boss.FORTUNE ? FORTUNE_ATTACK : HIEROPHANT_HERMIT_ATTACK;
    }

    private static SpriteSheet impactSheet(BossApp.Boss boss) {
        return boss == BossApp.Boss.FORTUNE ? FORTUNE_IMPACT : HIEROPHANT_HERMIT_IMPACT;
    }

    Cell guardianTarget(BossApp.Boss boss) {
        int index = guardianIndex(boss);
        return index < 0 ? null : guardianTargets[index];
    }

    BossApp.Boss guardianAt(Cell cell) {
        for (int i = 0; i < guardians.length; i++) {
            if (guardianTargets[i].equals(cell)) return guardians[i];
        }
        return null;
    }

    Point2D.Double guardianPosition(BossApp.Boss boss) {
        int index = guardianIndex(boss);
        return index < 0 ? null : new Point2D.Double(guardianX[index], guardianY[index]);
    }

    private int guardianIndex(BossApp.Boss boss) {
        for (int i = 0; i < guardians.length; i++) {
            if (guardians[i] == boss) return i;
        }
        return -1;
    }

    private void resetGuardianPositions() {
        Cell exit = game.maze().exit();
        guardianTargets = new Cell[guardians.length];
        guardianX = new double[guardians.length];
        guardianY = new double[guardians.length];
        guardianTurn = 0;
        for (int i = 0; i < guardians.length; i++) {
            guardianTargets[i] = exit;
            guardianX[i] = exit.col();
            guardianY[i] = exit.row();
        }
    }

    private void moveGuardiansTowardPlayer() {
        if (guardians.length == 0) return;
        guardianTurn++;
        Maze maze = game.maze();
        Cell exit = maze.exit();
        Cell player = game.player();
        for (int i = 0; i < guardians.length; i++) {
            BossApp.Boss boss = guardians[i];
            List<Cell> pursuitPath = dijkstraPath(
                    maze, guardianTargets[i], player, player, boss, exit, guardianTurn);
            int safePathEnd = pursuitPath.size() - 2;
            int pursuitSteps = isMercilessBoss(boss) ? 2 : 1;
            int nextIndex = Math.min(pursuitSteps, safePathEnd);
            if (nextIndex > 0) guardianTargets[i] = pursuitPath.get(nextIndex);
        }
    }

    private static boolean isMercilessBoss(BossApp.Boss boss) {
        return boss == BossApp.Boss.THE_FOOL
                || boss == BossApp.Boss.DEATH || boss == BossApp.Boss.THE_WORLD;
    }

    List<Cell> dijkstraPath(
            Maze maze, Cell start, Cell goal, Cell player, BossApp.Boss boss, Cell exit, int turn) {
        if (!maze.open(start) || !maze.open(goal)) return List.of();

        Map<Cell, Double> distances = new HashMap<>();
        Map<Cell, Cell> previous = new HashMap<>();
        PriorityQueue<PathNode> queue = new PriorityQueue<>(
                Comparator.comparingDouble((PathNode node) -> node.cost)
                        .thenComparingInt(node -> node.cell.row())
                        .thenComparingInt(node -> node.cell.col()));
        distances.put(start, 0.0);
        queue.add(new PathNode(start, 0));

        while (!queue.isEmpty()) {
            PathNode current = queue.remove();
            if (current.cost > distances.getOrDefault(current.cell, Double.POSITIVE_INFINITY)) continue;
            if (current.cell.equals(goal)) break;
            for (Cell next : maze.neighbours(current.cell)) {
                double candidate = current.cost + dynamicBossStepCost(boss, current.cell, next, player, exit, turn);
                if (candidate >= distances.getOrDefault(next, Double.POSITIVE_INFINITY)) continue;
                distances.put(next, candidate);
                previous.put(next, current.cell);
                queue.add(new PathNode(next, candidate));
            }
        }

        if (!distances.containsKey(goal)) return List.of();
        List<Cell> path = new ArrayList<>();
        for (Cell at = goal; at != null; at = previous.get(at)) {
            path.add(at);
            if (at.equals(start)) break;
        }
        if (!path.get(path.size() - 1).equals(start)) return List.of();
        java.util.Collections.reverse(path);
        return path;
    }

    double dynamicBossStepCost(BossApp.Boss boss, Cell from, Cell to, Cell player, Cell exit, int turn) {
        int before = Math.abs(from.row() - player.row()) + Math.abs(from.col() - player.col());
        int after = Math.abs(to.row() - player.row()) + Math.abs(to.col() - player.col());
        double closingDistance = after < before ? -0.18 : after > before ? 0.16 : 0;
        double phase = ((turn + to.row() * 3 + to.col()) % 4) * 0.025;
        if (boss == BossApp.Boss.HIEROPHANT) {
            return 1.0 + (to.row() == player.row() ? -0.32 : 0.2) + closingDistance + phase;
        }
        if (boss == BossApp.Boss.HERMIT) {
            int exitDistance = Math.abs(to.row() - exit.row()) + Math.abs(to.col() - exit.col());
            return 1.0 + Math.max(0, exitDistance - 1) * 0.3 + closingDistance * 0.35 + phase;
        }
        if (boss == BossApp.Boss.TEMPERANCE) {
            double crossAlignment = to.row() == player.row() || to.col() == player.col() ? -0.24 : 0.12;
            return 1.0 + crossAlignment + closingDistance * 0.8 + phase;
        }
        if (boss == BossApp.Boss.THE_FOOL) {
            double approach = after < before ? -0.3 : after > before ? 0.28 : 0;
            return 1.0 + approach + phase * 1.8;
        }
        if (boss == BossApp.Boss.DEATH) {
            return 1.0 + closingDistance * 1.6 + phase;
        }
        if (boss == BossApp.Boss.THE_WORLD) {
            double closingIn = after <= 2 ? -0.18 : closingDistance * 1.25;
            return 1.0 + closingIn + phase;
        }
        return 1.0 + (to.col() == player.col() ? -0.34 : 0.12) + closingDistance + phase;
    }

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
        layoutVictoryButton(bw, bh);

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
        paintGuardianSprites(g);
        paintBossWarning(g);
        paintBossAttack(g);
        paintPlayer(g);
        paintParticles(g);
        if (winStart >= 0) paintVictory(g, bw, bh);
        if (bossHitStart >= 0) paintBossDefeat(g, bw, bh);
        paintBossImpact(g);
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
        g.setColor(alpha(playerLight, 110));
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
        if (guardianName != null && !game.won()) {
            if (guardians.length == 0) {
                double badge = cs * 0.25;
                g.setColor(new Color(0x10153A));
                g.fill(new Ellipse2D.Double(x - badge, y - badge, badge * 2, badge * 2));
                g.setColor(guardianColor);
                g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.035)));
                g.draw(new Ellipse2D.Double(x - badge, y - badge, badge * 2, badge * 2));
                g.setStroke(new BasicStroke(1f));
                g.setFont(new Font("Segoe UI", Font.BOLD, (int) clamp(cs * 0.18, 8, 16)));
                FontMetrics fm = g.getFontMetrics();
                g.drawString(guardianMarker, (float) (x - fm.stringWidth(guardianMarker) / 2.0),
                        (float) (y + fm.getAscent() * 0.35));
            }
        }
    }

    private void paintGuardianSprites(Graphics2D g) {
        if (guardians.length == 0 || game.won()) return;
        double charge = bossWarning == null ? 0 : 0.5 + 0.5 * Math.sin(time * 16);
        for (int i = 0; i < guardians.length; i++) {
            BossApp.Boss boss = guardians[i];
            Point2D.Double offset = guardianOffset(boss, i, time);
            double bossX = ox + (guardianX[i] + 0.5 + offset.x) * cs;
            double bossY = oy + (guardianY[i] + 0.5 + offset.y) * cs - cs * 0.035 * charge;
            double scale = 1 + 0.025 * Math.sin(time * 4.1 + i) + 0.04 * charge;
            double angle = guardianRotation(boss, time) + 0.025 * charge * Math.sin(time * 13);
            double width = cs * (guardians.length > 1 ? 0.52 : 0.72) * scale;
            double height = cs * (guardians.length > 1 ? 0.68 : 0.9) * scale;
            double opacity = guardianOpacity(boss, time);
            paintGuardianAura(g, boss, bossX, bossY, width, height, charge, i, opacity);
            AffineTransform saved = g.getTransform();
            java.awt.Composite savedComposite = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, (float) opacity));
            g.translate(bossX, bossY);
            g.rotate(angle);
            g.drawImage(boss.sprite, (int) (-width / 2), (int) (-height / 2),
                    (int) width, (int) height, null);
            g.setTransform(saved);
            g.setComposite(savedComposite);
            if (charge > 0.1) {
                paintGuardianEyes(g, boss, bossX, bossY, width, height, angle, charge, opacity);
            }
        }
    }

    private void paintGuardianAura(
            Graphics2D g, BossApp.Boss boss, double x, double y, double width, double height,
            double charge, int index, double opacity) {
        Graphics2D aura = (Graphics2D) g.create();
        aura.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) opacity));
        aura.translate(x, y);
        if (boss == BossApp.Boss.HIEROPHANT) {
            paintHierophantAura(aura, width, height, charge);
        } else if (boss == BossApp.Boss.HERMIT) {
            paintHermitAura(aura, width, height, charge, index);
        } else if (boss == BossApp.Boss.TEMPERANCE) {
            paintTemperanceAura(aura, width, height, charge);
        } else if (boss == BossApp.Boss.HANGED_MAN) {
            paintHangedManAura(aura, width, height, charge);
        } else if (boss == BossApp.Boss.MOON) {
            paintMoonAura(aura, width, height, charge);
        } else if (boss == BossApp.Boss.THE_FOOL
                || boss == BossApp.Boss.DEATH || boss == BossApp.Boss.THE_WORLD) {
            paintArcanaAura(aura, boss, width, height, charge);
        } else {
            paintFortuneAura(aura, width, height, charge, index);
        }
        aura.dispose();
    }

    private void paintArcanaAura(Graphics2D g, BossApp.Boss boss,
            double width, double height, double charge) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 1.8);
        double radius = Math.max(width, height) * (0.85 + charge * 0.25);
        Color theme = boss.color;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) radius,
                new float[] {0f, 0.62f, 1f}, new Color[] {
                    alpha(theme.darker(), 130), alpha(theme, 65 + (int) (pulse * 35)),
                    alpha(theme, 0)}));
        g.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));
        g.setColor(alpha(theme.brighter(), (int) (110 + pulse * 90 + charge * 35)));
        g.setStroke(new BasicStroke((float) Math.max(1.5, cs * 0.045),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (boss == BossApp.Boss.THE_FOOL) {
            g.rotate(time * 0.7);
            for (int point = 0; point < 4; point++) {
                double angle = point * Math.PI / 2;
                double x = Math.cos(angle) * width * 0.68;
                double y = Math.sin(angle) * height * 0.68;
                g.draw(new Ellipse2D.Double(x - cs * 0.07, y - cs * 0.07, cs * 0.14, cs * 0.14));
            }
        } else if (boss == BossApp.Boss.DEATH) {
            g.draw(new java.awt.geom.Arc2D.Double(-width * 0.9, -height * 0.9,
                    width * 1.8, height * 1.8, 205, 230, java.awt.geom.Arc2D.OPEN));
        } else {
            for (int ring = 1; ring <= 3; ring++) {
                double ringWidth = width * (0.42 + ring * 0.22);
                double ringHeight = height * (0.42 + ring * 0.22);
                g.draw(new Ellipse2D.Double(-ringWidth, -ringHeight, ringWidth * 2, ringHeight * 2));
            }
        }
    }

    private void paintHangedManAura(Graphics2D g, double width, double height, double charge) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 2.1);
        double radius = Math.max(width, height) * (0.9 + charge * 0.28);
        Color violet = new Color(0x7546A8);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) radius,
                new float[] {0f, 0.6f, 1f}, new Color[] {
                    alpha(new Color(0x100718), 165), alpha(violet, 70 + (int) (pulse * 40)),
                    alpha(violet, 0)}));
        g.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));
        g.setColor(alpha(new Color(0xC4A5FD), (int) (100 + pulse * 90 + charge * 40)));
        g.setStroke(new BasicStroke((float) Math.max(1.2, cs * 0.035)));
        for (int chain = -1; chain <= 1; chain++) {
            double x = chain * width * 0.32;
            g.draw(new java.awt.geom.Line2D.Double(x, -height * 0.82, x, -height * 0.38));
            double link = cs * 0.045;
            g.draw(new Ellipse2D.Double(x - link, -height * 0.48 - link, link * 2, link * 2));
        }
    }

    private void paintMoonAura(Graphics2D g, double width, double height, double charge) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 1.4);
        double radius = Math.max(width, height) * (0.95 + charge * 0.25);
        Color moonlight = new Color(0x93C5FD);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) radius,
                new float[] {0f, 0.58f, 1f}, new Color[] {
                    alpha(new Color(0x08112A), 150), alpha(moonlight, 80 + (int) (pulse * 40)),
                    alpha(moonlight, 0)}));
        g.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));
        g.setColor(alpha(new Color(0xDBEAFE), (int) (115 + pulse * 75 + charge * 45)));
        g.setStroke(new BasicStroke((float) Math.max(1.2, cs * 0.04), BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Arc2D.Double(-width * 0.9, -height * 0.9,
                width * 1.8, height * 1.8, 35, 285, java.awt.geom.Arc2D.OPEN));
        g.setColor(alpha(new Color(0xBFDBFE), (int) (75 + pulse * 75)));
        double starSize = cs * 0.055;
        for (int star = 0; star < 3; star++) {
            double angle = time * 0.4 + star * Math.PI * 2 / 3;
            double x = Math.cos(angle) * radius * 0.76;
            double y = Math.sin(angle) * radius * 0.76;
            g.fill(new Ellipse2D.Double(x - starSize, y - starSize, starSize * 2, starSize * 2));
        }
    }

    private void paintTemperanceAura(Graphics2D g, double width, double height, double charge) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 3.2);
        double radius = Math.max(width, height) * (0.95 + charge * 0.28);
        Color teal = new Color(0x35D6D0);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) radius,
                new float[] {0f, 0.62f, 1f}, new Color[] {
                    alpha(new Color(0x06161C), 150), alpha(teal, 65 + (int) (pulse * 45)),
                    alpha(teal, 0)}));
        g.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));

        for (int ring = 0; ring < 3; ring++) {
            double ringRadius = radius * (0.52 + ring * 0.2);
            double phase = time * (ring % 2 == 0 ? 0.55 : -0.4) + ring * Math.PI / 3;
            double dashCycle = cs * 0.28;
            double phasePixels = phase * cs;
            float dashPhase = (float) Math.max(0, phasePixels - Math.floor(phasePixels / dashCycle) * dashCycle);
            g.setColor(alpha(ring == 1 ? new Color(0xB9FCF1) : teal,
                    (int) (55 + pulse * 55 + charge * 50)));
            g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.028),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                    new float[] {(float) (cs * 0.18), (float) (cs * 0.1)}, dashPhase));
            g.draw(new Ellipse2D.Double(-ringRadius, -ringRadius, ringRadius * 2, ringRadius * 2));
        }
        g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.03),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int orbit = 0; orbit < 4; orbit++) {
            double angle = time * (orbit % 2 == 0 ? 0.8 : -0.65) + orbit * Math.PI / 2;
            double distance = radius * 0.88;
            double x = Math.cos(angle) * distance;
            double y = Math.sin(angle) * distance;
            double size = cs * (0.045 + charge * 0.025);
            g.setColor(alpha(new Color(0xC8FFF5), (int) (90 + pulse * 100)));
            g.fill(new Ellipse2D.Double(x - size, y - size, size * 2, size * 2));
        }
    }

    private void paintHierophantAura(Graphics2D g, double width, double height, double charge) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 5);
        double radius = Math.max(width, height) * (0.85 + charge * 0.3);
        Color crimson = new Color(0xE42E4D);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) radius,
                new float[] {0f, 0.55f, 1f}, new Color[] {
                    alpha(new Color(0x16020A), 150), alpha(crimson, 85), alpha(crimson, 0)}));
        g.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));

        Path2D crown = new Path2D.Double();
        crown.moveTo(-width * 0.62, -height * 0.18);
        crown.lineTo(-width * 0.49, -height * 0.73);
        crown.lineTo(-width * 0.19, -height * 0.35);
        crown.lineTo(0, -height * (0.92 + charge * 0.14));
        crown.lineTo(width * 0.19, -height * 0.35);
        crown.lineTo(width * 0.49, -height * 0.73);
        crown.lineTo(width * 0.62, -height * 0.18);
        crown.closePath();
        g.setColor(alpha(new Color(0x26030D), (int) (175 + charge * 55)));
        g.fill(crown);
        g.setColor(alpha(new Color(0xFF435D), (int) (110 + pulse * 80 + charge * 60)));
        g.setStroke(new BasicStroke((float) Math.max(1.5, cs * 0.045), BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER));
        g.draw(crown);

        g.setColor(alpha(new Color(0xFF5268), (int) (95 + pulse * 70 + charge * 70)));
        g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.035), BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER, 1f, new float[] {(float) (cs * 0.16), (float) (cs * 0.08)},
                (float) (time * cs * 0.1)));
        g.draw(new Ellipse2D.Double(-width * 0.85, -height * 0.9, width * 1.7, height * 1.7));
    }

    private void paintHermitAura(Graphics2D g, double width, double height, double charge, int index) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 2.2 + index);
        double radius = Math.max(width, height) * (1.0 + charge * 0.22);
        Color spectral = new Color(0x7955A6);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, height * 0.18), (float) radius,
                new float[] {0f, 0.65f, 1f}, new Color[] {
                    alpha(new Color(0x100817), 175), alpha(spectral, 70 + (int) (pulse * 40)),
                    alpha(spectral, 0)}));
        g.fill(new Ellipse2D.Double(-radius, -radius * 0.7, radius * 2, radius * 1.65));

        g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.045),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int tendril = 0; tendril < 5; tendril++) {
            double side = tendril - 2;
            double startX = side * width * 0.12;
            double sway = Math.sin(time * 1.3 + tendril * 1.7 + index) * width * 0.36;
            Path2D trail = new Path2D.Double();
            trail.moveTo(startX, height * 0.25);
            trail.curveTo(startX + sway, height * 0.65, sway - width * 0.2,
                    height * (1.0 + charge * 0.2), sway, height * 1.35);
            g.setColor(alpha(tendril % 2 == 0 ? spectral : new Color(0x3D294E),
                    (int) (60 + pulse * 70 + charge * 45)));
            g.draw(trail);
        }

        for (int wisp = 0; wisp < 3; wisp++) {
            double phase = time * (0.45 + wisp * 0.08) + wisp * Math.PI * 2 / 3 + index;
            double x = Math.cos(phase) * radius * 0.82;
            double y = Math.sin(phase * 0.7) * height * 0.62;
            double size = cs * (0.06 + pulse * 0.025);
            g.setColor(alpha(new Color(0xD5B8FF), (int) (50 + pulse * 65)));
            g.fill(new Ellipse2D.Double(x - size, y - size, size * 2, size * 2));
        }
    }

    private void paintFortuneAura(Graphics2D g, double width, double height, double charge, int index) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 9 + index);
        double radius = Math.max(width, height) * (0.95 + charge * 0.25);
        Color fuchsia = new Color(0xEF3D79);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) radius,
                new float[] {0f, 0.5f, 1f}, new Color[] {
                    alpha(new Color(0x19030F), 145), alpha(fuchsia, 85), alpha(fuchsia, 0)}));
        g.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));

        AffineTransform saved = g.getTransform();
        g.rotate(-time * 2.8);
        g.setColor(alpha(new Color(0xFF5C9A), (int) (125 + pulse * 80 + charge * 50)));
        g.setStroke(new BasicStroke((float) Math.max(1.2, cs * 0.04),
                BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f,
                new float[] {(float) (cs * 0.18), (float) (cs * 0.09)}, 0));
        g.draw(new Ellipse2D.Double(-width * 1.15, -height * 0.72, width * 2.3, height * 1.44));
        g.setTransform(saved);

        for (int shard = 0; shard < 4; shard++) {
            double angle = time * (1.8 + shard * 0.09) + shard * Math.PI / 2 + index;
            double shardRadius = radius * (0.88 + 0.1 * Math.sin(time * 4 + shard));
            double x = Math.cos(angle) * shardRadius;
            double y = Math.sin(angle) * shardRadius;
            double size = cs * (0.07 + charge * 0.025);
            Path2D diamond = new Path2D.Double();
            diamond.moveTo(x, y - size);
            diamond.lineTo(x + size * 0.48, y);
            diamond.lineTo(x, y + size);
            diamond.lineTo(x - size * 0.48, y);
            diamond.closePath();
            g.setColor(alpha(new Color(0xFF9BC0), (int) (145 + pulse * 90)));
            g.fill(diamond);
        }
    }

    private void paintGuardianEyes(
            Graphics2D g, BossApp.Boss boss, double x, double y, double width, double height,
            double angle, double charge, double opacity) {
        Graphics2D eyes = (Graphics2D) g.create();
        eyes.setComposite(AlphaComposite.getInstance(
                AlphaComposite.SRC_OVER, (float) (opacity * Math.min(1, charge * 1.5))));
        eyes.translate(x, y);
        eyes.rotate(angle);
        if (boss == BossApp.Boss.TEMPERANCE) {
            double centerY = -height * 0.08;
            double size = Math.max(2, width * 0.09);
            eyes.setColor(alpha(new Color(0x35E8DC), 160));
            eyes.setStroke(new BasicStroke((float) Math.max(3, cs * 0.1)));
            eyes.draw(new java.awt.geom.Line2D.Double(-size, centerY, size, centerY));
            eyes.setColor(new Color(0xE2FFFA));
            eyes.setStroke(new BasicStroke((float) Math.max(1.2, cs * 0.04)));
            eyes.draw(new java.awt.geom.Line2D.Double(-size, centerY, size, centerY));
            eyes.dispose();
            return;
        }
        if (boss == BossApp.Boss.HERMIT) {
            double eyeY = -height * 0.055;
            double eyeSize = Math.max(2, width * 0.065);
            eyes.setColor(alpha(new Color(0xD5A6FF), 170));
            eyes.fill(new Ellipse2D.Double(-eyeSize, eyeY - eyeSize * 1.7, eyeSize * 2, eyeSize * 3.4));
            eyes.setColor(new Color(0xFFF0FF));
            eyes.fill(new Ellipse2D.Double(-eyeSize * 0.35, eyeY - eyeSize, eyeSize * 0.7, eyeSize * 2));
            eyes.dispose();
            return;
        }

        double eyeY = boss == BossApp.Boss.FORTUNE ? -height * 0.23 : -height * 0.055;
        double spacing = width * 0.16;
        double eyeLength = Math.max(2, width * 0.105);
        Color glow = boss == BossApp.Boss.FORTUNE ? new Color(0xFF267E)
                : boss == BossApp.Boss.THE_FOOL || boss == BossApp.Boss.DEATH
                        || boss == BossApp.Boss.THE_WORLD ? boss.color : new Color(0xFF183C);
        eyes.setColor(alpha(glow, 150));
        eyes.setStroke(new BasicStroke((float) Math.max(3, cs * 0.11),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int side : new int[] {-1, 1}) {
            double eyeX = side * spacing;
            eyes.draw(new java.awt.geom.Line2D.Double(eyeX - eyeLength, eyeY - eyeLength * 0.35,
                    eyeX + eyeLength, eyeY + eyeLength * 0.35));
        }
        eyes.setColor(new Color(0xFFFFC4));
        eyes.setStroke(new BasicStroke((float) Math.max(1, cs * 0.035),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int side : new int[] {-1, 1}) {
            double eyeX = side * spacing;
            eyes.draw(new java.awt.geom.Line2D.Double(eyeX - eyeLength, eyeY - eyeLength * 0.35,
                    eyeX + eyeLength, eyeY + eyeLength * 0.35));
        }
        if (boss == BossApp.Boss.FORTUNE) {
            double mark = Math.max(2, width * 0.055);
            Path2D sigil = new Path2D.Double();
            sigil.moveTo(0, eyeY - height * 0.15 - mark);
            sigil.lineTo(mark, eyeY - height * 0.15);
            sigil.lineTo(0, eyeY - height * 0.15 + mark);
            sigil.lineTo(-mark, eyeY - height * 0.15);
            sigil.closePath();
            eyes.setColor(new Color(0xFFF0C8));
            eyes.fill(sigil);
        }
        eyes.dispose();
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

    private void paintBossWarning(Graphics2D g) {
        if (bossWarning == null) return;
        for (Cell cell : bossWarning.dangerCells) {
            double inset = cs * 0.04;
            TELEGRAPH.draw(g, warningFrame(), ox + cell.col() * cs + inset,
                    oy + cell.row() * cs + inset, cs - inset * 2, cs - inset * 2);
        }
    }

    private void paintBossAttack(Graphics2D g) {
        if (activeBossAttack == null) return;
        double elapsed = time - bossAttackStart;
        SpriteSheet sheet = attackSheet(activeBossAttack.boss);
        if (elapsed < 0 || elapsed >= 1.0) return;
        int bossIndex = guardianIndex(activeBossAttack.boss);
        double bossCol = bossIndex < 0 ? activeBossAttack.origin.col() : guardianX[bossIndex];
        double bossRow = bossIndex < 0 ? activeBossAttack.origin.row() : guardianY[bossIndex];
        double x = ox + (bossCol + 0.5) * cs;
        double y = oy + (bossRow + 0.5) * cs;
        double targetX = cx(activeBossAttack.target.col());
        double targetY = cy(activeBossAttack.target.row());
        AffineTransform saved = g.getTransform();
        g.translate(x, y);
        g.rotate(Math.atan2(targetY - y, targetX - x));
        sheet.draw(g, sheet.frameAt(elapsed), -cs * 0.65, -cs * 0.65, cs * 1.3, cs * 1.3);
        g.setTransform(saved);
        paintBossSignatureAttack(g, activeBossAttack, elapsed);
    }

    private void paintBossSignatureAttack(Graphics2D g, BossApp.BossAttack attack, double elapsed) {
        double fade = 1 - clamp(elapsed, 0, 1);
        Graphics2D effect = (Graphics2D) g.create();
        if (attack.boss == BossApp.Boss.HIEROPHANT) {
            paintLocalizedHazards(effect, attack, new Color(0xFF274B), new Color(0xFFF2D0), fade);
        } else if (attack.boss == BossApp.Boss.HERMIT) {
            double x = cx(attack.origin.col());
            double y = cy(attack.origin.row());
            double radius = cs * (0.25 + 1.45 * clamp(elapsed / 0.55, 0, 1));
            effect.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) radius,
                    new float[] {0f, 0.72f, 1f}, new Color[] {
                        alpha(new Color(0x17091F), (int) (190 * fade)),
                        alpha(new Color(0x7B4A9A), (int) (105 * fade)),
                        alpha(new Color(0x7B4A9A), 0)}));
            effect.fill(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
            effect.setColor(alpha(new Color(0xDDB4FF), (int) (200 * fade)));
            effect.setStroke(new BasicStroke((float) Math.max(2, cs * 0.07)));
            effect.draw(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
        } else if (attack.boss == BossApp.Boss.FORTUNE) {
            effect.setStroke(new BasicStroke((float) Math.max(3, cs * 0.18),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (Cell cell : attack.dangerCells) {
                double x = cx(cell.col());
                double y = cy(cell.row());
                double jitter = Math.sin(cell.row() * 8.3 + elapsed * 35 + cell.col() * 4.1) * cs * 0.15;
                effect.setColor(alpha(new Color(0xFF257B), (int) (190 * fade)));
                effect.draw(new java.awt.geom.Line2D.Double(x - jitter, y - cs * 0.35,
                        x + jitter, y + cs * 0.35));
                effect.setColor(alpha(new Color(0xFFF2FA), (int) (240 * fade)));
                effect.setStroke(new BasicStroke((float) Math.max(1.2, cs * 0.055),
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                effect.draw(new java.awt.geom.Line2D.Double(x - jitter * 0.4, y - cs * 0.28,
                        x + jitter * 0.4, y + cs * 0.28));
                effect.setStroke(new BasicStroke((float) Math.max(3, cs * 0.18),
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            }
        } else if (attack.boss == BossApp.Boss.HANGED_MAN) {
            effect.setStroke(new BasicStroke((float) Math.max(3, cs * 0.16),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            effect.setColor(alpha(new Color(0x8B5CF6), (int) (170 * fade)));
            for (Cell cell : attack.dangerCells) {
                double x = cx(cell.col());
                double y = cy(cell.row());
                double direction = cell.row() - attack.origin.row()
                        == cell.col() - attack.origin.col() ? 1 : -1;
                effect.draw(new java.awt.geom.Line2D.Double(
                        x - cs * 0.34, y - direction * cs * 0.34,
                        x + cs * 0.34, y + direction * cs * 0.34));
            }
            effect.setColor(alpha(new Color(0xEDE9FE), (int) (230 * fade)));
            effect.setStroke(new BasicStroke((float) Math.max(1.2, cs * 0.045),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (Cell cell : attack.dangerCells) {
                double x = cx(cell.col());
                double y = cy(cell.row());
                double direction = cell.row() - attack.origin.row()
                        == cell.col() - attack.origin.col() ? 1 : -1;
                effect.draw(new java.awt.geom.Line2D.Double(
                        x - cs * 0.28, y - direction * cs * 0.28,
                        x + cs * 0.28, y + direction * cs * 0.28));
            }
        } else if (attack.boss == BossApp.Boss.MOON) {
            double radius = cs * (1.1 + 1.2 * clamp(elapsed / 0.55, 0, 1));
            double x = cx(attack.origin.col());
            double y = cy(attack.origin.row());
            effect.setColor(alpha(new Color(0x60A5FA), (int) (125 * fade)));
            effect.setStroke(new BasicStroke((float) Math.max(4, cs * 0.16),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            effect.draw(new java.awt.geom.Arc2D.Double(x - radius, y - radius,
                    radius * 2, radius * 2, 15, 150, java.awt.geom.Arc2D.OPEN));
            effect.setColor(alpha(new Color(0xDBEAFE), (int) (230 * fade)));
            effect.setStroke(new BasicStroke((float) Math.max(1.5, cs * 0.05),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            effect.draw(new java.awt.geom.Arc2D.Double(x - radius, y - radius,
                    radius * 2, radius * 2, 15, 150, java.awt.geom.Arc2D.OPEN));
        } else if (attack.boss == BossApp.Boss.THE_FOOL) {
            paintLocalizedHazards(effect, attack, new Color(0xF59E0B), new Color(0xFFF7D6), fade);
            effect.setColor(alpha(new Color(0xFDE68A), (int) (220 * fade)));
            for (Cell cell : attack.dangerCells) {
                double x = cx(cell.col());
                double y = cy(cell.row());
                Path2D spark = new Path2D.Double();
                spark.moveTo(x, y - cs * 0.22);
                spark.lineTo(x + cs * 0.12, y);
                spark.lineTo(x, y + cs * 0.22);
                spark.lineTo(x - cs * 0.12, y);
                spark.closePath();
                effect.fill(spark);
            }
        } else if (attack.boss == BossApp.Boss.DEATH) {
            paintLocalizedHazards(effect, attack, new Color(0x4B5563), new Color(0xE5E7EB), fade);
            effect.setColor(alpha(new Color(0xD1D5DB), (int) (210 * fade)));
            effect.setStroke(new BasicStroke((float) Math.max(2.5, cs * 0.11),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double x = cx(attack.origin.col());
            double y = cy(attack.origin.row());
            double radius = cs * (0.8 + clamp(elapsed / 0.6, 0, 1));
            effect.draw(new java.awt.geom.Arc2D.Double(x - radius, y - radius,
                    radius * 2, radius * 2, 35, 155, java.awt.geom.Arc2D.OPEN));
        } else if (attack.boss == BossApp.Boss.THE_WORLD) {
            paintLocalizedHazards(effect, attack, new Color(0x059669), new Color(0xD1FAE5), fade);
            effect.setColor(alpha(new Color(0xA7F3D0), (int) (210 * fade)));
            effect.setStroke(new BasicStroke((float) Math.max(2, cs * 0.07)));
            double x = cx(attack.origin.col());
            double y = cy(attack.origin.row());
            double radius = cs * (0.8 + clamp(elapsed / 0.7, 0, 1) * 2.2);
            effect.draw(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
        } else {
            paintLocalizedHazards(effect, attack, new Color(0x28C9C7), new Color(0xE4FFFA), fade);
        }
        effect.dispose();
    }

    private void paintLocalizedHazards(
            Graphics2D g, BossApp.BossAttack attack, Color outer, Color inner, double fade) {
        g.setStroke(new BasicStroke((float) Math.max(3, cs * 0.18),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(alpha(outer, (int) (170 * fade)));
        for (Cell cell : attack.dangerCells) {
            double x = cx(cell.col());
            double y = cy(cell.row());
            g.draw(new java.awt.geom.Line2D.Double(x - cs * 0.32, y, x + cs * 0.32, y));
            g.draw(new java.awt.geom.Line2D.Double(x, y - cs * 0.32, x, y + cs * 0.32));
        }
        g.setStroke(new BasicStroke((float) Math.max(1.2, cs * 0.05),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(alpha(inner, (int) (230 * fade)));
        for (Cell cell : attack.dangerCells) {
            double x = cx(cell.col());
            double y = cy(cell.row());
            g.draw(new java.awt.geom.Line2D.Double(x - cs * 0.25, y, x + cs * 0.25, y));
            g.draw(new java.awt.geom.Line2D.Double(x, y - cs * 0.25, x, y + cs * 0.25));
        }
    }

    private void paintBossImpact(Graphics2D g) {
        if (activeBossAttack == null || attackImpactCell == null) return;
        double elapsed = time - bossAttackStart;
        if (elapsed < 0 || elapsed >= 6.0 / 14) return;
        double x = cx(attackImpactCell.col());
        double y = cy(attackImpactCell.row());
        SpriteSheet impact = impactSheet(activeBossAttack.boss);
        double size = cs * 1.45;
        impact.draw(g, impact.frameAt(elapsed), x - size / 2, y - size / 2, size, size);
        if (bossAttackHit && elapsed < 4.0 / 12) {
            double hitSize = cs * 0.9;
            PLAYER_HIT.draw(g, PLAYER_HIT.frameAt(elapsed), x - hitSize / 2, y - hitSize / 2,
                    hitSize, hitSize);
        }
    }

    private void paintWall(Graphics2D g, int r, int c) {
        double k = wallIntroProgress(r, c);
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
        if (playerSprite != null) {
            double motion = clamp(1 - (time - moveStart) / 0.3, 0, 1);
            Point2D.Double idleOffset = playerIdleOffset(time);
            double stepBounce = 0.07 * Math.sin(Math.PI * motion);
            if (playerMotion == BossApp.SkinMotion.DRIFT) stepBounce *= 0.55;
            if (playerMotion == BossApp.SkinMotion.ORBIT) stepBounce *= 1.2;
            double spriteX = x + idleOffset.x * cs;
            double spriteY = y - (idleOffset.y + stepBounce) * cs;
            double sizePulse = playerMotion == BossApp.SkinMotion.FLOAT
                    ? 1 + 0.025 * Math.sin(time * 2.4)
                    : playerMotion == BossApp.SkinMotion.ORBIT
                            ? 1 + 0.025 * Math.sin(time * 4.4) : breathe;
            double size = cs * 0.68 * sizePulse * (1 + 0.04 * motion);
            g.setColor(new Color(0, 0, 0, 80));
            g.fill(new Ellipse2D.Double(spriteX - size * 0.34, spriteY + size * 0.36, size * 0.68, size * 0.2));
            paintPlayerAura(g, spriteX, spriteY, size, motion);
            double tilt = (faceDc != 0 ? faceDc : -faceDr) * 0.11 * motion;
            AffineTransform saved = g.getTransform();
            java.awt.Composite savedComposite = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, (float) playerIdleOpacity(time)));
            g.rotate(playerFacingRotation() + tilt + playerIdleRotation(time), spriteX, spriteY);
            g.drawImage(playerSprite, (int) (spriteX - size / 2), (int) (spriteY - size / 2),
                    (int) size, (int) size, null);
            g.setTransform(saved);
            g.setComposite(savedComposite);
            return;
        }
        double r = cs * 0.3 * breathe;
        boolean horizontal = Math.abs(p.col() - px) >= Math.abs(p.row() - py);
        double w = horizontal ? r * stretch : r / Math.sqrt(stretch);
        double h = horizontal ? r / Math.sqrt(stretch) : r * stretch;

        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new Ellipse2D.Double(x - r * 0.9, y + r * 0.55, r * 1.8, r * 0.6));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - w * 0.35, y - h * 0.4),
                (float) (Math.max(w, h) * 1.8), new float[] {0f, 1f}, new Color[] {playerLight, playerDark}));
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

    private void paintPlayerAura(Graphics2D g, double x, double y, double size, double movement) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 3.5);
        if (playerMotion == BossApp.SkinMotion.FLOAT) {
            double radius = size * (0.42 + pulse * 0.05);
            Path2D diamond = new Path2D.Double();
            diamond.moveTo(x, y - radius);
            diamond.lineTo(x + radius, y);
            diamond.lineTo(x, y + radius);
            diamond.lineTo(x - radius, y);
            diamond.closePath();
            g.setColor(alpha(playerLight, (int) (35 + pulse * 40)));
            g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.025)));
            g.draw(diamond);
            g.setStroke(new BasicStroke(1f));
        } else if (playerMotion == BossApp.SkinMotion.DRIFT) {
            double radius = size * 0.43;
            g.setColor(alpha(playerLight, (int) (25 + pulse * 30)));
            g.setStroke(new BasicStroke((float) Math.max(1, cs * 0.035)));
            g.draw(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
            g.setStroke(new BasicStroke(1f));
        } else if (playerMotion == BossApp.SkinMotion.ORBIT) {
            double orbit = time * 2.2;
            double radius = size * (0.52 + movement * 0.08);
            for (int i = 0; i < 3; i++) {
                double angle = orbit + i * Math.PI * 2 / 3;
                double dot = Math.max(2, cs * 0.045);
                double dx = x + Math.cos(angle) * radius;
                double dy = y + Math.sin(angle) * radius;
                g.setColor(alpha(playerLight, (int) (100 + 100 * pulse)));
                g.fill(new Ellipse2D.Double(dx - dot, dy - dot, dot * 2, dot * 2));
            }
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
        String title = guardianName == null ? "You escaped!" : "Boss defeated!";
        String sub = "in " + moves + (moves == 1 ? " move" : " moves") + "   -   continue below";
        int titleSize = (int) clamp(cs * 0.5, 16, 38);
        int subSize = (int) clamp(cs * 0.2, 11, 16);
        g.setFont(new Font("Segoe UI", Font.BOLD, titleSize));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Color.WHITE);
        g.drawString(title, (int) (getWidth() / 2.0 - fm.stringWidth(title) / 2.0), (int) (y + ph * 0.36));
        g.setFont(new Font("Segoe UI", Font.PLAIN, subSize));
        fm = g.getFontMetrics();
        g.setColor(new Color(0xA7F3D0));
        g.drawString(sub, (int) (getWidth() / 2.0 - fm.stringWidth(sub) / 2.0), (int) (y + ph * 0.56));
    }

    private void paintBossDefeat(Graphics2D g, double bw, double bh) {
        double f = clamp((time - bossHitStart) / 0.35, 0, 1);
        g.setColor(alpha(new Color(0x230914), (int) (160 * f)));
        g.fill(new RoundRectangle2D.Double(ox - 8, oy - 8, bw + 16, bh + 16, 26, 26));

        double pw = Math.min(bw * 0.86, cs * 7);
        double ph = Math.min(bh * 0.7, cs * 2.1);
        double x = getWidth() / 2.0 - pw / 2;
        double y = getHeight() / 2.0 - ph / 2;
        RoundRectangle2D panel = new RoundRectangle2D.Double(x, y, pw, ph, 24, 24);
        g.setColor(alpha(new Color(0x250A18), 245));
        g.fill(panel);
        g.setColor(new Color(0xFF5470));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(panel);
        g.setStroke(new BasicStroke(1f));

        String title = "GAME OVER";
        String sub = "Hit by " + bossHitName + "   -   Press Restart to try again";
        int titleSize = (int) clamp(cs * 0.5, 16, 38);
        int subSize = (int) clamp(cs * 0.2, 11, 16);
        g.setFont(new Font("Segoe UI", Font.BOLD, titleSize));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Color.WHITE);
        g.drawString(title, (int) (getWidth() / 2.0 - fm.stringWidth(title) / 2.0), (int) (y + ph * 0.36));
        g.setFont(new Font("Segoe UI", Font.PLAIN, subSize));
        fm = g.getFontMetrics();
        g.setColor(new Color(0xFDA4AF));
        g.drawString(sub, (int) (getWidth() / 2.0 - fm.stringWidth(sub) / 2.0), (int) (y + ph * 0.56));
    }

    private void layoutVictoryButton(double bw, double bh) {
        if (victoryButton == null) return;
        double pw = Math.min(bw * 0.86, cs * 7);
        double ph = Math.min(bh * 0.7, cs * 2.1);
        int width = (int) Math.min(pw * 0.62, 220);
        int height = (int) Math.min(38, ph * 0.24);
        int x = (getWidth() - width) / 2;
        int y = (int) ((getHeight() + ph) / 2 - height - ph * 0.08);
        victoryButton.setBounds(x, y, width, height);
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
