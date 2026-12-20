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

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import javax.swing.JComponent;
import javax.swing.JOptionPane;

/**
 * What a game screen may ask of the window that hosts it. The three games (race, co-op, boss) only
 * know this interface, so each one can be started from the menu or on its own, and every game
 * leaves for the main menu in the same way.
 */
public interface Navigator {
    /** Back to the main menu. */
    void showMenu();

    /** Replace the current screen, for example with the next boss stage. */
    void show(JComponent screen);

    /**
     * Shared "Main Menu" behaviour of every game: with a game in progress the player is asked first.
     * Without a window (checks run headless) the answer is simply yes.
     */
    static boolean confirmLeave(Component parent, boolean inProgress) {
        if (!inProgress || GraphicsEnvironment.isHeadless()) return true;
        int choice = JOptionPane.showConfirmDialog(parent,
                "Leave this game and return to the main menu? Current progress will be lost.",
                "Return to Main Menu", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        return choice == JOptionPane.YES_OPTION;
    }
}
