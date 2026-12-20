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
import maze.race.RaceApp;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.Locale;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * Entry point and window. Shows the main menu and hosts whichever game is chosen. All three games
 * share one {@link SoundPlayer}, so the mute setting survives every trip through the menu.
 *
 * Run: java -cp out maze.MazeApp                    main menu
 *      java -cp out maze.MazeApp race [map]         Party Race (map: demo|detour|cycle|unreachable|tiny)
 *      java -cp out maze.MazeApp coop [map]         Co-op Gate (map: easy|medium|hard|detour|cycle|unreachable|tiny)
 *      java -cp out maze.MazeApp boss [stage]       Boss Run (stage: super-easy, hard-3, merciless, ...)
 */
public final class MazeApp implements Navigator, MenuPanel.Starter {
    private final JFrame frame = new JFrame("Maze Escape | ES234317");
    private final SoundPlayer sound;
    private final MenuPanel menu;

    MazeApp(SoundPlayer sound) {
        this.sound = sound;
        this.menu = new MenuPanel(this);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    // ---- Navigator ------------------------------------------------------------------------------------

    @Override
    public void showMenu() {
        show(menu);
        frame.getRootPane().setDefaultButton(null);
    }

    @Override
    public void show(JComponent screen) {
        boolean first = !frame.isVisible();
        frame.setMinimumSize(null); // let the window follow the size of the next screen
        frame.setContentPane(screen);
        frame.pack();
        frame.setMinimumSize(new Dimension(Math.min(frame.getWidth(), 760), Math.min(frame.getHeight(), 560)));
        if (first) {
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        }
        keepOnScreen();
        frame.revalidate();
        frame.repaint();
        screen.requestFocusInWindow();
    }

    /** A bigger maze makes a bigger window: slide it back inside the usable screen area. */
    private void keepOnScreen() {
        Rectangle area = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int x = Math.max(area.x, Math.min(frame.getX(), area.x + area.width - frame.getWidth()));
        int y = Math.max(area.y, Math.min(frame.getY(), area.y + area.height - frame.getHeight()));
        frame.setLocation(x, y);
    }

    // ---- MenuPanel.Starter ----------------------------------------------------------------------------

    @Override
    public void race(int players, Difficulty difficulty, boolean dice) {
        show(RaceApp.create(players, difficulty, dice, sound, this));
    }

    @Override
    public void coop(String level) {
        show(CoopApp.open(level, sound, this));
    }

    @Override
    public void boss(String difficulty) {
        show(BossApp.start(difficulty, sound, this));
    }

    @Override
    public void quit() {
        frame.dispose();
    }

    // ---- command line -----------------------------------------------------------------------------------

    public static void main(String[] args) {
        String game = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        String map = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : null;
        if (!game.isEmpty() && !game.equals("race") && !game.equals("coop") && !game.equals("boss")) {
            System.err.println("Unknown game '" + args[0] + "'. Use: race, coop or boss, or no argument for the menu.");
            System.exit(2);
            return;
        }
        if (map != null && !knownMap(game, map)) {
            System.err.println("Unknown map '" + map + "' for " + game + ". Choose one of: " + mapsOf(game));
            System.exit(2);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            MazeApp app = new MazeApp(SoundPlayer.create());
            switch (game) {
                case "race" -> app.show(map == null ? RaceApp.create(1, Difficulty.DEFAULT, true, app.sound, app)
                        : RaceApp.open(map, app.sound, app));
                case "coop" -> app.show(CoopApp.open(map == null ? "hard" : map, app.sound, app));
                case "boss" -> app.show(BossApp.open(map == null ? "super-easy" : map, app.sound, app));
                default -> app.showMenu();
            }
        });
    }

    static boolean knownMap(String game, String map) {
        return switch (game) {
            case "race" -> RaceApp.mapNames().contains(map);
            case "coop" -> CoopApp.mapNames().contains(map);
            case "boss" -> BossApp.mapNames().contains(map);
            default -> false;
        };
    }

    static java.util.Set<String> mapsOf(String game) {
        return switch (game) {
            case "race" -> RaceApp.mapNames();
            case "coop" -> CoopApp.mapNames();
            default -> BossApp.mapNames();
        };
    }
}
