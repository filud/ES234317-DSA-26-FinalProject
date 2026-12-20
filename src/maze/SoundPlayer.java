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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.DoubleUnaryOperator;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;

/**
 * Sound effects for the game.
 *
 * Each cue is read from assets/sounds/&lt;name&gt;.wav (16-bit PCM WAV is safest). When a file is
 * missing or unreadable, a short built-in tone is synthesised instead, so the game always has
 * sound. An optional assets/sounds/music.wav is looped quietly in the background.
 * If the machine has no audio output, every call quietly does nothing.
 */
public class SoundPlayer {

    /** The game events that make a sound. */
    public enum Cue {
        STEP("step"), BUMP("bump"), HINT("hint"), WIN("win"), RESTART("restart"), ERROR("error");

        private final String fileName;

        Cue(String fileName) { this.fileName = fileName; }

        public String fileName() { return fileName; }
    }

    public static final float RATE = 44100f;
    private static final int MAX_OVERLAP = 8;

    private static final class Sample {
        final AudioFormat format;
        final byte[] data;
        final boolean fromFile;

        Sample(AudioFormat format, byte[] data, boolean fromFile) {
            this.format = format;
            this.data = data;
            this.fromFile = fromFile;
        }
    }

    private final Map<Cue, Sample> samples = new EnumMap<>(Cue.class);
    private final List<String> warnings = new ArrayList<>();
    private final ExecutorService worker;
    private final AtomicInteger playing = new AtomicInteger();
    private final AtomicInteger failures = new AtomicInteger();
    private Sample music;
    private Clip musicClip;
    private boolean musicWanted;
    private volatile boolean audio;
    private volatile boolean muted;

    /** Player for the real game: files from assets/sounds, silent if there is no audio device. */
    public static SoundPlayer create() {
        SoundPlayer player = new SoundPlayer(Paths.get("assets", "sounds"), hasMixer());
        for (String warning : player.warnings) System.err.println("[sound] " + warning);
        return player;
    }

    /** A player that never produces sound (used by the checks and headless runs). */
    public static SoundPlayer silent() {
        return new SoundPlayer(null, false);
    }

    /** @param dir folder with the optional WAV files, or null; @param audio false = never play */
    public SoundPlayer(Path dir, boolean audio) {
        this.audio = audio;
        for (Cue cue : Cue.values()) {
            Sample fromDisk = dir == null ? null : load(dir.resolve(cue.fileName() + ".wav"));
            samples.put(cue, fromDisk != null ? fromDisk : synthesize(cue));
        }
        if (dir != null) music = load(dir.resolve("music.wav"));
        worker = audio ? Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "maze-sound");
            thread.setDaemon(true);
            return thread;
        }) : null;
    }

    // ---- playing ------------------------------------------------------------------------

    public void play(Cue cue) {
        if (!audio || muted) return;
        Sample sample = samples.get(cue);
        worker.execute(() -> playOnce(sample));
    }

    public boolean isMuted() { return muted; }

    public synchronized void setMuted(boolean muted) {
        this.muted = muted;
        if (muted) closeMusicClip();
        else if (musicWanted) startMusic();
    }

    /** Starts the looping background music, if a music.wav was found. */
    public synchronized void startMusic() {
        musicWanted = true;
        if (!audio || muted || music == null || musicClip != null) return;
        try {
            Clip clip = (Clip) AudioSystem.getLine(new DataLine.Info(Clip.class, music.format));
            clip.open(music.format, music.data, 0, music.data.length);
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                gain.setValue(Math.max(gain.getMinimum(), -24f));
            }
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            musicClip = clip;
        } catch (Exception e) {
            music = null; // unusable: give up on music, keep the effects
        }
    }

    public synchronized void stopMusic() {
        musicWanted = false;
        closeMusicClip();
    }

    private void closeMusicClip() {
        if (musicClip != null) {
            musicClip.stop();
            musicClip.close();
            musicClip = null;
        }
    }

    private void playOnce(Sample sample) {
        if (!audio || playing.get() >= MAX_OVERLAP) return;
        try {
            Clip clip = (Clip) AudioSystem.getLine(new DataLine.Info(Clip.class, sample.format));
            clip.open(sample.format, sample.data, 0, sample.data.length);
            playing.incrementAndGet();
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                    playing.decrementAndGet();
                }
            });
            clip.start();
            failures.set(0);
        } catch (Exception e) {
            if (failures.incrementAndGet() >= 3) audio = false; // no usable output: stay silent
        }
    }

    private static boolean hasMixer() {
        try {
            return AudioSystem.getMixerInfo().length > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    // ---- loading ----------------------------------------------------------------------------

    /** Reads a WAV as 16-bit signed little-endian PCM; null (and a warning) if it cannot be used. */
    private Sample load(Path file) {
        if (!Files.isRegularFile(file)) return null;
        try (AudioInputStream in = AudioSystem.getAudioInputStream(file.toFile())) {
            AudioFormat src = in.getFormat();
            AudioInputStream pcm = in;
            if (src.getEncoding() != AudioFormat.Encoding.PCM_SIGNED
                    || src.getSampleSizeInBits() != 16 || src.isBigEndian()) {
                AudioFormat target = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, src.getSampleRate(),
                        16, src.getChannels(), src.getChannels() * 2, src.getSampleRate(), false);
                pcm = AudioSystem.getAudioInputStream(target, in);
            }
            byte[] data = pcm.readAllBytes();
            if (data.length == 0) throw new IOException("the file contains no audio");
            return new Sample(pcm.getFormat(), data, true);
        } catch (Exception e) {
            warnings.add(file.getFileName() + " could not be used (" + e.getMessage()
                    + "); using the built-in sound. Save it as a WAV file, not mp3.");
            return null;
        }
    }

    // ---- built-in sounds (used when no file is provided) -----------------------------------

    private static Sample synthesize(Cue cue) {
        byte[] data;
        switch (cue) {
            case STEP:
                data = render(0.09, t -> 0.6 * Math.sin(chirp(520, 320, 0.09, t)) * Math.exp(-t * 38));
                break;
            case BUMP: {
                Random noise = new Random(1);
                data = render(0.16, t -> 0.85 * Math.sin(chirp(160, 55, 0.16, t)) * Math.exp(-t * 20)
                        + 0.3 * (noise.nextDouble() * 2 - 1) * Math.exp(-t * 70));
                break;
            }
            case HINT:
                data = render(0.34, t -> 0.4 * (note(660, 0, 12, t) + 0.25 * note(1320, 0, 16, t)
                        + note(990, 0.11, 11, t) + 0.25 * note(1980, 0.11, 16, t)));
                break;
            case WIN:
                data = render(1.0, t -> 0.3 * (note(523.25, 0, 6, t) + note(659.25, 0.11, 6, t)
                        + note(783.99, 0.22, 6, t) + note(1046.5, 0.33, 5, t))
                        + 0.12 * (note(523.25, 0.45, 3, t) + note(659.25, 0.45, 3, t) + note(783.99, 0.45, 3, t)));
                break;
            case RESTART:
                data = render(0.24, t -> 0.5 * Math.sin(chirp(720, 260, 0.24, t)) * Math.exp(-t * 8));
                break;
            default: // ERROR
                data = render(0.3, t -> {
                    double gate = (t < 0.12 || (t >= 0.16 && t < 0.28)) ? 1 : 0;
                    double wave = Math.sin(2 * Math.PI * 190 * t);
                    return 0.22 * gate * (0.7 * Math.signum(wave) + 0.3 * wave);
                });
        }
        AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, RATE, 16, 1, 2, RATE, false);
        return new Sample(format, data, false);
    }

    private static double chirp(double f0, double f1, double length, double t) {
        return 2 * Math.PI * (f0 * t + (f1 - f0) * t * t / (2 * length));
    }

    private static double note(double frequency, double start, double decay, double t) {
        if (t < start) return 0;
        double u = t - start;
        return Math.sin(2 * Math.PI * frequency * u) * Math.exp(-u * decay);
    }

    /** 16-bit mono PCM with a tiny fade in and out so there are no clicks. */
    private static byte[] render(double seconds, DoubleUnaryOperator wave) {
        int frames = (int) (RATE * seconds);
        byte[] out = new byte[frames * 2];
        for (int i = 0; i < frames; i++) {
            double t = i / (double) RATE;
            double v = wave.applyAsDouble(t) * Math.min(1.0, t / 0.003) * Math.min(1.0, (seconds - t) / 0.01);
            int s = (int) Math.round(Math.max(-1, Math.min(1, v)) * 32767 * 0.9);
            out[2 * i] = (byte) s;
            out[2 * i + 1] = (byte) (s >> 8);
        }
        return out;
    }

    // ---- accessors for maze.Checks -----------------------------------------------------------

    public boolean fromFile(Cue cue) { return samples.get(cue).fromFile; }

    public byte[] sampleData(Cue cue) { return samples.get(cue).data; }

    public AudioFormat sampleFormat(Cue cue) { return samples.get(cue).format; }

    public boolean hasMusic() { return music != null; }

    public List<String> warnings() { return warnings; }
}
