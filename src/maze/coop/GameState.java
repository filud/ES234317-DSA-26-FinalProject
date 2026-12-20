/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1
 * 1 - 5026251156 - Bintang Alfa Pramudya (ZOAL7)
 * 2 - 5026251098 - Muhammad Lutfi Aqil Hibatullah (filud)
 * 3 - 5026241169 - Muhammad Fairuz Ahnaf (fairuz-ahnaf)
 */

package maze.coop;

import maze.Cell;
import maze.Maze;
import maze.PathFinder;

import java.util.List;

public final class GameState {
    public static final int PLAYER_ONE = 1;
    public static final int PLAYER_TWO = 2;

    private final Maze maze;
    private final PathFinder finder;
    private final Cell[] players = new Cell[2];
    private final int[] playerMoves = new int[2];
    private final Cell[] doorEntryFrom = new Cell[2];
    private final boolean[] crossedDoor = new boolean[2];

    public GameState(Maze maze, PathFinder finder) {
        this.maze = maze;
        this.finder = finder;
        reset();
    }

    public Maze maze() { return maze; }
    public Cell player() { return player(PLAYER_ONE); }
    public Cell player(int playerNumber) { return players[playerIndex(playerNumber)]; }
    public int moves() { return playerMoves[0] + playerMoves[1]; }
    public int moves(int playerNumber) { return playerMoves[playerIndex(playerNumber)]; }
    public boolean pressureDoorOpen() {
        if (!maze.hasPressureGate()) return true;
        return pressureButtonPressed()
                || player(GameState.PLAYER_ONE).equals(maze.pressureDoor())
                || player(GameState.PLAYER_TWO).equals(maze.pressureDoor());
    }
    public boolean pressureButtonPressed() {
        for (Cell button : maze.pressureButtons()) {
            if (player(GameState.PLAYER_ONE).equals(button) || player(GameState.PLAYER_TWO).equals(button)) {
                return true;
            }
        }
        return false;
    }
    public boolean pressureButtonPressed(Cell button) {
        return maze.isPressureButton(button)
                && (player(GameState.PLAYER_ONE).equals(button) || player(GameState.PLAYER_TWO).equals(button));
    }
    public boolean crossedDoor(int playerNumber) { return crossedDoor[playerIndex(playerNumber)]; }
    public boolean mustHoldRelay(int playerNumber) {
        int index = playerIndex(playerNumber);
        int other = 1 - index;
        return maze.companionButton() != null
                && player(playerNumber).equals(maze.companionButton())
                && !crossedDoor[other];
    }
    public boolean atFinish(int playerNumber) {
        return player(playerNumber).equals(maze.finish(playerNumber));
    }
    public boolean won() { return atFinish(PLAYER_ONE) && atFinish(PLAYER_TWO); }

    public void reset() {
        players[0] = maze.start(PLAYER_ONE);
        players[1] = maze.start(PLAYER_TWO);
        playerMoves[0] = 0;
        playerMoves[1] = 0;
        doorEntryFrom[0] = null;
        doorEntryFrom[1] = null;
        crossedDoor[0] = false;
        crossedDoor[1] = false;
    }

    /**
     * Return true only when the move is applied. A move is applied when the game
     * is still active and the destination is a legal neighbour of the player;
     * it updates the position and adds exactly one move. Walls, boundaries,
     * diagonal or longer jumps and any attempt after victory leave the state
     * unchanged.
     */
    public boolean move(int dr, int dc) {
        return move(PLAYER_ONE, dr, dc);
    }

    /** Move one player by a single legal orthogonal step. Both must reach their own finish to win. */
    public boolean move(int playerNumber, int dr, int dc) {
        if (won()) return false;
        int index = playerIndex(playerNumber);
        Cell player = players[index];
        Cell target = player.offset(dr, dc);
        if (!maze.neighbours(player, pressureDoorOpen()).contains(target)) return false;
        if (mustHoldRelay(playerNumber)) return false;
        if (maze.isPressureDoor(player)) {
            if (doorEntryFrom[index] != null && !target.equals(doorEntryFrom[index])) {
                crossedDoor[index] = true;
            }
            doorEntryFrom[index] = null;
        } else if (maze.isPressureDoor(target)) {
            doorEntryFrom[index] = player;
        }
        players[index] = target;
        playerMoves[index]++;
        return true;
    }

    /** Shortest route from the current position; does not change position or moves. */
    public List<Cell> route() { return route(PLAYER_ONE); }
    public List<Cell> route(int playerNumber) {
        Cell current = player(playerNumber);
        Cell destination;
        if (maze.hasPressureGate() && !pressureDoorOpen()) {
            destination = maze.pressureButton();
        } else if (maze.companionButton() != null && !pressureButtonPressed(maze.companionButton())) {
            destination = current.equals(maze.pressureButton()) ? current : maze.companionButton();
        } else if (maze.companionButton() != null && current.equals(maze.companionButton())
                && mustHoldRelay(playerNumber)) {
            destination = current;
        } else {
            destination = maze.finish(playerNumber);
        }
        return finder.path(maze, player(playerNumber), destination, pressureDoorOpen());
    }

    public int playerToGuide() {
        if (maze.hasPressureGate() && !pressureDoorOpen()) {
            return player(PLAYER_ONE).equals(maze.pressureButton()) ? PLAYER_TWO : PLAYER_ONE;
        }
        if (maze.companionButton() != null && !pressureButtonPressed(maze.companionButton())) {
            if (player(PLAYER_ONE).equals(maze.pressureButton())) return PLAYER_TWO;
            if (player(PLAYER_TWO).equals(maze.pressureButton())) return PLAYER_ONE;
            if (maze.isPressureDoor(player(PLAYER_ONE))) return PLAYER_ONE;
            if (maze.isPressureDoor(player(PLAYER_TWO))) return PLAYER_TWO;
            return PLAYER_ONE;
        }
        if (maze.companionButton() != null) {
            if (player(PLAYER_ONE).equals(maze.companionButton())) {
                return mustHoldRelay(PLAYER_ONE) ? PLAYER_TWO : PLAYER_ONE;
            }
            if (player(PLAYER_TWO).equals(maze.companionButton())) {
                return mustHoldRelay(PLAYER_TWO) ? PLAYER_ONE : PLAYER_TWO;
            }
        }
        return atFinish(PLAYER_ONE) ? PLAYER_TWO : PLAYER_ONE;
    }

    private static int playerIndex(int playerNumber) {
        if (playerNumber != PLAYER_ONE && playerNumber != PLAYER_TWO) {
            throw new IllegalArgumentException("Player number must be 1 or 2.");
        }
        return playerNumber - 1;
    }
}
