ES234317-Algorithm and Data Structures
Semester Ganjil, 2026/2027
Group Capstone Project
Group #1
1 - 5026251156 - Bintang Alfa Pramudya
2 - 5026251098 - Muhammad Lutfi Aqil Hibatullah
3 - 5026241169 - Muhammad Fairuz Ahnaf

# Maze Escape - ES234317

Three-week Swing game for teams of two or three (Java 17+, Swing, standard collections).
The player walks from the entrance S to the exit E. **Hint** marks the next square on a shortest
route, found with breadth-first search. See `docs/Maze_Escape_Guide.pdf` for the assignment and
`DESIGN_NOTE.md` for the design note.

## Build, run, test

From this directory (the one containing `sources.txt`), using a JDK 17+ on a graphical desktop:

    javac --release 17 -d out "@sources.txt"
    java -cp out maze.Checks              # all 50 checks
    java -cp out maze.Checks milestones   # supplied checks + TODO A, B and the first search case
    java -cp out maze.MazeApp             # play the fixed level

Manual-test fixtures from the guide (no need to edit DEMO):

    java -cp out maze.MazeApp detour        # S#E / ...   four-move detour
    java -cp out maze.MazeApp cycle         # S. / .E     two equally short routes
    java -cp out maze.MazeApp unreachable   # S#E         Hint reports "unreachable"
    java -cp out maze.MazeApp tiny          # SE          one-move win

In an IDE, mark `src` and `test` as source and test roots and run `maze.MazeApp`.
New Java files must be appended to `sources.txt`.

## Controls

| Action  | Key                   | Button                   |
| ------- | --------------------- | ------------------------ |
| Move    | arrow keys or W A S D | Up / Down / Left / Right |
| Hint    | H                     | Hint (H)                 |
| Restart | R                     | Restart (R)              |
| Sound   | M                     | Sound: On / Off          |

Keys and buttons trigger the same `Action` objects, so they always agree.

## What was implemented

- **A. `Maze.neighbours`** - legal edges in the fixed order Up, Down, Left, Right (a second constructor
  accepts another order for the tie-break demonstration). Empty for a wall or out-of-bounds cell.
- **B. `GameState.move`** - one legal orthogonal step while the game is active; the move count increases
  exactly once. Walls, borders, diagonals, jumps and any move after victory change nothing.
- **C. `BfsFinder.path`** - FIFO queue, parent map as discovery record (start is its own parent), route
  rebuilt from the exit back to the start. Empty list if unreachable, singleton if both endpoints are equal.
- **D. Feature** - the hint tile turns yellow and shows an arrow, and the message names the direction and
  distance ("Hint: go Down, 4 moves to the exit. Follow the arrow tile."), for first-time players who
  overlook a small marker.

## Look, motion and sound

- `BoardView` draws the board and runs the animations: walls rise in, the ball glides and squashes,
  a bumped wall flashes red and shakes, visited squares leave a trail, the exit pulses, the hint tile
  pulses with a bobbing arrow, and winning throws confetti. Animation time is a simulated clock
  (`step(dt)`), so the checks can verify it without opening a window.
- `SoundPlayer` plays WAV files from `assets/sounds/` (names and format in `assets/sounds/README.md`).
  Missing files fall back to built-in tones, and a machine without audio output simply stays silent.
  `music.wav` provides the looping background track and can be muted with M or the Sound button.
