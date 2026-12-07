# Sound files

Put WAV files here with exactly these names. Any file that is missing is replaced by a built-in
tone, so the game always has sound. Use **16-bit PCM WAV** (mono or stereo, 44.1 kHz). Java cannot
read mp3 without extra libraries, so convert mp3 files to WAV first.

| File          | Played when                              | Length     | Feel |
|---------------|------------------------------------------|------------|------|
| `step.wav`    | a successful move                        | 0.05-0.15 s | soft tick or pop; heard often, so keep it gentle |
| `bump.wav`    | walking into a wall or the border        | 0.1-0.25 s  | dull thud |
| `hint.wav`    | Hint finds a route                       | 0.2-0.5 s   | friendly chime |
| `win.wav`     | reaching the exit                        | 0.8-2 s     | short fanfare or jingle |
| `restart.wav` | Restart                                  | 0.15-0.4 s  | quick whoosh or rewind |
| `error.wav`   | Hint says the exit is unreachable        | 0.2-0.5 s   | low buzz |
| `music.wav`   | background loop (quiet, M mutes)         | 30-120 s    | calm, seamless loop |

Press **M** or the Sound button to mute everything.

## Included files

`step`, `bump`, `hint`, `win`, `restart` and `error` are included, made from the team's own mp3/wav
files: converted to 16-bit mono 44.1 kHz WAV, trimmed to the audible part (no leading silence, so
there is no delay), faded at the ends to avoid clicks, and levelled so no cue is much louder than
the others. `music.wav` is included as `1-03. This Mysterious Feeling (P3R ver.).wav`, so the game
starts a quiet looping background track.
