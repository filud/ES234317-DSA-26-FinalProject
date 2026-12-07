# Maze Escape: Design Note

Team: `[names / NIM]`   Repo: `[GitHub URL]`   Commit: `[hash]`

## Page 1: Design

### Final UML (matches the code)

```mermaid
classDiagram
    class MazeApp {
        -game : GameState
        -hint : Cell
        -actions : Map~String, Action~
        -showHint() void
        -refresh(feedback, tone) void
    }
    class BoardView {
        -visited : Set~Cell~
        +onMoved(from, dr, dc) void
        +onBump(dr, dc) void
        +onWin() void
        +step(dt) void
    }
    class SoundPlayer {
        +play(cue) void
        +setMuted(muted) void
    }
    class GameState {
        -player : Cell
        -moves : int
        +move(dr, dc) boolean
        +reset() void
        +route() List~Cell~
        +won() boolean
    }
    class Maze {
        -rows : List~String~
        -order : int[][]
        +open(p) boolean
        +neighbours(p) List~Cell~
        +start() Cell
        +exit() Cell
    }
    class PathFinder {
        <<interface>>
        +path(maze, from, to) List~Cell~
    }
    class Cell {
        <<record>>
        +row() int
        +col() int
        +offset(dr, dc) Cell
    }
    class BfsFinder {
        +path(maze, from, to) List~Cell~
    }
    MazeApp --> GameState
    MazeApp --> BoardView
    MazeApp --> SoundPlayer
    BoardView ..> GameState : reads
    GameState --> Maze
    GameState --> PathFinder
    PathFinder <|.. BfsFinder
    BfsFinder ..> Maze : traverses
    Maze --> Cell : start, exit
```

Changes to the starter: `Maze` gained a second constructor with the neighbour order (the first one
delegates to it with Up, Down, Left, Right); `MazeApp` keeps its role as controller but registers all controls as
`Action`s (so keys and buttons share them), adds the direction label and hands drawing to the new
`BoardView` (animated custom painting instead of a grid of labels) and sound to `SoundPlayer`. `GameState` has no Swing code, so
every rule and route is checked without a window.

### BFS trace: map `S#E / ...` (order Up, Down, Left, Right)

Graph: 5 vertices, 4 edges, a path (0,2)-(1,2)-(1,1)-(1,0)-(0,0).

| Removed | Queue after expansion | Parent recorded |
|---------|-----------------------|-----------------|
| (0,0)   | [(1,0)]               | (1,0) from (0,0) |
| (1,0)   | [(1,1)]               | (1,1) from (1,0) |
| (1,1)   | [(1,2)]               | (1,2) from (1,1) |
| (1,2)   | [(0,2)]               | (0,2) from (1,2) |
| (0,2)   | exit removed, stop    |                 |

Parent chain from the exit: (0,2) -> (1,2) -> (1,1) -> (1,0) -> (0,0); reversed, that is the route with
4 moves. The start is its own parent, so a cycle can never rediscover it.

**Why mark on discovery and keep the first parent.** In a loop two cells can discover the same
neighbour v. The first discoverer is at the smallest possible distance. If a later discoverer overwrote the
parent, v could point to a cell one layer deeper (a longer route) or even back to a cell that was discovered
*from* v, which makes the parent chain a cycle and the reconstruction would never end. Marking only at
removal would enqueue v several times and break the one-visit-per-cell argument. (Mutation test: removing
the "already discovered" check makes checks C1, C6-C10, D1, E1 and E3 fail.)

## Page 2: Verification

### Tie-break result (map `S. / .E`, two routes of 2 moves)

| Neighbour order | Queue / parents | First suggestion | Moves |
|---|---|---|---|
| Up, Down, Left, Right | expand (0,0): (1,0), (0,1); expand (1,0): (1,1) from (1,0) | **Down** to (1,0) | 2 |
| Right, Down, Left, Up | expand (0,0): (0,1), (1,0); expand (0,1): (1,1) from (0,1) | **Right** to (0,1) | 2 |

Both hints are correct: the exit is first discovered by whichever middle cell leaves the queue first, and
the neighbour order decides that. The game fixes Up, Down, Left, Right, so on a tie it suggests the
vertical step first. Check C6 verifies both orders. The 7 x 5 DEMO has many ties: its shortest route is
11 moves, down the left column and along the bottom row, but also via (2,2) and (3,2) or (3,4).

### Why the route is shortest, and why the parents form a tree

All edges cost one move. FIFO order removes cells layer by layer: every cell at distance d is removed
before any cell at distance d+1, and a cell is first discovered from a cell of layer d-1, so its recorded
depth equals its true distance. Each discovered cell except the start gets exactly one parent, always
discovered earlier, so the parent links have no cycle and form a tree rooted at the start. Two valid hints
can differ because the tree depends on the neighbour order, but never in length.

### Complexity

V = walkable cells, E = legal undirected edges (E <= 2V on a grid).
Each cell is enqueued at most once (marked on discovery), so there are at most V removals. `neighbours`
tests 4 candidates in O(1) each, and over all removals every undirected edge is looked at twice (once from
each end), so 2E checks. Hash-map operations are O(1) expected. Total **O(V + E)** expected, O(V) on a grid.
Extra storage: parent map O(V), queue at most V, returned route at most V, so **O(V)**. Wall cells get no
entry. A rectangular parent array would cost O(R x C), including walls.

### Test outcomes

`java -cp out maze.Checks`: **50 passed, 0 failed** (JDK 21, compiled with `--release 17`).

| Group | What is verified |
|---|---|
| S1 | the starter's own model checks |
| A1-A10 | neighbours at a corner, wall, out of bounds, corridor and junction; fixed order; alternate order; symmetric edges; 5 vertices / 4 edges; invalid maps and orders rejected; DEMO dimensions |
| B1-B7 | wall, boundary, diagonal and jump moves change nothing; legal move counts once; `SE` win and ignored moves; restart |
| C1-C10 | detour route; `S./.E` terminates; unreachable gives empty; equal endpoints give singleton; tie-break under two orders; DEMO = 11 moves; every open cell vs. an independent oracle; 400 seeded random mazes vs. the oracle; one finder reused |
| D1-D3 | `route()` starts at the current position and preserves position and count |
| E1-E7 | hint lifecycle (marker clears after a step and on restart); direction/distance message; unreachable and at-exit messages; keys (arrows, WASD, H, R, M) and buttons share the same Actions |
| F1-F4 | built-in sounds are audible 16-bit PCM; a WAV file replaces the built-in tone and a corrupt file falls back; mute; every shipped WAV loads without warnings |
| G1-G3 | the right sound cue for step, wall, border, hint, unreachable, win and restart; mute action relabels the button |
| H1-H5 | trail grows and resets; the displayed player glides and stops on the new square; a bump flashes only the wall hit; confetti on victory settles and is cleared by restart; painting works at several sizes mid-animation |

Sanity check of the checks: eleven deliberately injected bugs (parent overwritten, move counted twice, moves
allowed after victory, neighbours not filtered, marker not cleared, hint pointing at the current cell, wrong
sound cue on a bump, trail not reset, no confetti on victory, and others) were each caught by at least one check.

Manual checks with the fixtures: `[tick when done: detour, cycle, unreachable, tiny]`.

### Feature and playtest

**Player need:** a first-time player may overlook a small hint marker.
**Treatment chosen:** the marked tile pulses amber with a bobbing arrow, a chime plays, and the message names
the direction and distance. The alternative considered was a victory summary comparing the player's moves with the shortest
route; it helps after the game, not at the moment of confusion.
**Pass condition:** a classmate who has not seen the game presses Hint and takes the suggested first step
within 15 seconds without asking what the marker means.

| Field | Result (fill in after the real test) |
|---|---|
| Classmate | `[name]` |
| Task given | "You are stuck. Get a suggestion and follow it." |
| First action | `[...]` |
| What happened | `[...]` |
| Pass condition met? | `[yes / no]` |
| Revision or reason to keep | `[...]` |
| Second trial after a change | `[...]` |

### Member contributions

| Member | Contribution |
|---|---|
| `[name]` | `[...]` |
| `[name]` | `[...]` |
