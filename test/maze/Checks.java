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
import maze.boss.BossChecks;
import maze.coop.CoopApp;
import maze.coop.CoopChecks;
import maze.race.Difficulty;
import maze.race.RaceApp;
import maze.race.RaceChecks;
import maze.race.RaceFeatureChecks;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;

/**
 * Executable checks, no external library. One command runs everything: the checks of each game
 * (in its own package) and the checks of the shared main menu and window.
 *
 *   java -cp out maze.Checks              every check
 *   java -cp out maze.Checks milestones   the base checks only (supplied model checks + TODO A, B, first search case)
 *
 * Each game's checks can also be run alone, for example: java -cp out maze.race.RaceChecks
 */
public final class Checks {
    private static int passed;
    private static int failed;

    private interface Body { void run() throws Exception; }

    private static void require(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static void same(Object expected, Object actual, String label) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(label + ": expected " + expected + " but was " + actual);
        }
    }

    private static void check(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("PASS  " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("FAIL  " + name + "  ->  " + t);
        }
    }

    /** Records what a game asks of its window. */
    private static final class Recorder implements Navigator {
        int menuCalls;
        int shown;

        @Override public void showMenu() { menuCalls++; }
        @Override public void show(JComponent screen) { shown++; }
    }

    /** Starter that remembers the last choice. */
    private static final class Choice implements MenuPanel.Starter {
        String call = "";

        @Override public void race(int players, Difficulty difficulty, boolean dice) {
            call = "race " + players + " " + difficulty + " " + dice;
        }
        @Override public void coop(String level) { call = "coop " + level; }
        @Override public void boss(String difficulty) { call = "boss " + difficulty; }
        @Override public void quit() { call = "quit"; }
    }

    private static void paint(java.awt.Component comp, int w, int h) {
        comp.setSize(w, h);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        comp.paint(g);
        g.dispose();
    }

    // ---- main menu ---------------------------------------------------------------------------------------

    private static void menuChecks() {
        System.out.println("== Main menu and window ==");
        check("N1 the menu opens on Party Race, solo, default layout, dice on", () -> {
            MenuPanel menu = new MenuPanel(new Choice());
            same(MenuPanel.Mode.RACE, menu.mode(), "mode");
            same(1, menu.players(), "players");
            same(Difficulty.DEFAULT, menu.difficulty(), "difficulty");
            require(menu.dice(), "dice");
        });
        check("N2 Start passes the chosen options of each game to the window", () -> {
            Choice choice = new Choice();
            MenuPanel menu = new MenuPanel(choice);
            menu.selectPlayers(3);
            menu.selectDifficulty(Difficulty.HARD);
            menu.selectDice(false);
            menu.startButton().doClick(0);
            same("race 3 Hard false", choice.call, "race");

            menu.selectMode(MenuPanel.Mode.COOP);
            menu.selectCoopLevel(0);
            menu.startButton().doClick(0);
            same("coop Easy", choice.call, "coop");

            menu.selectMode(MenuPanel.Mode.BOSS);
            menu.selectBossDifficulty(4);
            menu.startButton().doClick(0);
            same("boss " + BossApp.difficulties()[4], choice.call, "boss");
        });
        check("N3 the boss menu lists every campaign difficulty with its stage count", () -> {
            String[] names = BossApp.difficulties();
            same(5, names.length, "five difficulties");
            int[] stages = {3, 4, 5, 6, 10};
            for (int i = 0; i < names.length; i++) same(stages[i], BossApp.stageCount(names[i]), names[i]);
            same(0, BossApp.stageCount("Nonsense"), "unknown difficulty");
        });
        check("N4 changing a choice updates the one-line explanation", () -> {
            MenuPanel menu = new MenuPanel(new Choice());
            menu.selectDifficulty(Difficulty.HARD);
            require(menu.info().contains("12"), menu.info());
            menu.selectDice(false);
            require(menu.info().contains("One step per turn"), menu.info());
            menu.selectMode(MenuPanel.Mode.BOSS);
            menu.selectBossDifficulty(2);
            require(menu.info().contains("5 stages"), menu.info());
            menu.selectMode(MenuPanel.Mode.COOP);
            menu.selectCoopLevel(1);
            require(menu.info().contains("15 x 11"), menu.info());
        });
        check("N5 the menu paints for each mode, with the Enter key bound to Start", () -> {
            MenuPanel menu = new MenuPanel(new Choice());
            for (MenuPanel.Mode mode : MenuPanel.Mode.values()) {
                menu.selectMode(mode);
                paint(menu, 900, 640);
                paint(menu, 760, 560);
            }
            Object name = menu.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("ENTER"));
            require(name != null, "Enter is bound");
        });
        check("N6 Quit asks the window to quit", () -> {
            Choice choice = new Choice();
            MenuPanel menu = new MenuPanel(choice);
            for (java.awt.Component c : allComponents(menu)) {
                if (c instanceof javax.swing.JButton b && "Quit".equals(b.getText())) b.doClick(0);
            }
            same("quit", choice.call, "quit");
        });
    }

    private static List<java.awt.Component> allComponents(java.awt.Container root) {
        List<java.awt.Component> all = new ArrayList<>();
        for (java.awt.Component c : root.getComponents()) {
            all.add(c);
            if (c instanceof java.awt.Container inner) all.addAll(allComponents(inner));
        }
        return all;
    }

    // ---- the three games behave alike ----------------------------------------------------------------------

    private static void uxChecks() {
        System.out.println("== Same controls in every game ==");
        check("U1 every game binds WASD, the arrows, H, R, M and Esc", () -> {
            SoundPlayer sound = SoundPlayer.silent();
            JPanel[] games = {
                RaceApp.create(2, Difficulty.EASY, true, sound, new Recorder()),
                CoopApp.open("easy", sound, new Recorder()),
                BossApp.start("Super Easy", sound, new Recorder())};
            for (JPanel game : games) {
                InputMap keys = game.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
                ActionMap actions = game.getActionMap();
                for (String key : new String[] {"W", "A", "S", "D", "UP", "DOWN", "LEFT", "RIGHT", "H", "R", "M", "ESCAPE"}) {
                    Object name = keys.get(KeyStroke.getKeyStroke(key));
                    require(name != null && actions.get(name) != null,
                            game.getClass().getSimpleName() + " has no action on " + key);
                }
            }
        });
        check("U2 Esc in every game goes back to the main menu through the window", () -> {
            SoundPlayer sound = SoundPlayer.silent();
            Recorder nav = new Recorder();
            JPanel[] games = {
                RaceApp.create(1, Difficulty.DEFAULT, false, sound, nav),
                CoopApp.open("hard", sound, nav),
                BossApp.start("Easy", sound, nav)};
            int expected = 0;
            for (JPanel game : games) {
                Object name = game.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("ESCAPE"));
                Action action = game.getActionMap().get(name);
                action.actionPerformed(null);
                same(++expected, nav.menuCalls, game.getClass().getSimpleName() + " returned to the menu");
            }
        });
        check("U3 the mute setting belongs to the window: one SoundPlayer for every game", () -> {
            SoundPlayer sound = SoundPlayer.silent();
            JPanel race = RaceApp.create(1, Difficulty.EASY, false, sound, null);
            Action mute = race.getActionMap().get(race.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .get(KeyStroke.getKeyStroke("M")));
            boolean before = sound.isMuted();
            mute.actionPerformed(null);
            same(!before, sound.isMuted(), "toggled in the race");
            JPanel coop = CoopApp.open("easy", sound, null);
            same(!before, sound.isMuted(), "still muted when the next game starts");
            require(coop != null, "coop created");
        });
        check("U4 command line: known and unknown maps per game", () -> {
            require(MazeApp.knownMap("race", "tiny") && MazeApp.knownMap("race", "demo"), "race maps");
            require(MazeApp.knownMap("coop", "medium") && MazeApp.knownMap("coop", "detour"), "coop maps");
            require(MazeApp.knownMap("boss", "merciless") && MazeApp.knownMap("boss", "hard-3")
                    && MazeApp.knownMap("boss", "super-easy"), "boss stages");
            require(!MazeApp.knownMap("race", "hard-3") && !MazeApp.knownMap("coop", "merciless")
                    && !MazeApp.knownMap("space", "tiny"), "unknown names");
            require(RaceApp.open("nope", SoundPlayer.silent(), null) == null, "race open unknown");
            require(CoopApp.open("nope", SoundPlayer.silent(), null) == null, "coop open unknown");
            require(BossApp.open("nope", SoundPlayer.silent(), null) == null, "boss open unknown");
        });
    }

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");
        boolean milestonesOnly = args.length > 0 && args[0].equals("milestones");
        int failures = RaceChecks.run(args);
        int total = RaceChecks.passed();
        if (!milestonesOnly) {
            failures += RaceFeatureChecks.run(args);
            total += RaceFeatureChecks.passed();
            failures += CoopChecks.run(args);
            total += CoopChecks.passed();
            failures += BossChecks.run(args);
            total += BossChecks.passed();
            menuChecks();
            uxChecks();
            failures += failed;
            total += passed;
        }
        System.out.println();
        System.out.println("TOTAL  " + total + " passed, " + failures + " failed");
        System.exit(failures == 0 ? 0 : 1);
    }
}
