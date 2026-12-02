package org.cis120.electiongame;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Preloads the short Rally Lights cues so individual landings and flips can overlap. */
final class PackOpeningSound implements AutoCloseable {
    static final double ROLL_SECONDS = 3.020;
    private static final String ROLL = "drumroll";
    private final Map<String, ArrayDeque<Clip>> voices = new HashMap<>();
    private boolean closed;
    private boolean drumrollRequested;
    private double openedAt;

    PackOpeningSound(boolean playEntry) {
        Thread loader = new Thread(() -> {
            if (playEntry) {
                load("entry", "stage-whoosh.wav", 1);
                play("entry");
            }
            load(ROLL, "drumroll.wav", 1);
            load("rip", "rip.wav", 1);
            load("deal", "deal.wav", 1);
            load("tap", "deal.wav", 3);
            load("card", "card.wav", 3);
            load("silver", "silver-spotlight.wav", 2);
            load("gold", "gilded-harp.wav", 2);
        }, "CampaignClash-PackAudio");
        loader.setDaemon(true);
        loader.start();
    }

    private void load(String cue, String filename, int count) {
        String path = RunElectionGameCombined.prefix + "files/rally-lights/" + filename;
        URL resource = PackOpeningSound.class.getClassLoader().getResource(path);
        if (resource == null) return;
        for (int i = 0; i < count; i++) {
            synchronized (this) {
                if (closed) return;
            }
            Clip clip = null;
            try (AudioInputStream audio = AudioSystem.getAudioInputStream(resource)) {
                clip = AudioSystem.getClip();
                clip.open(audio);
                if ("tap".equals(cue) && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                    gain.setValue(Math.max(gain.getMinimum(), -10f));
                }
                synchronized (this) {
                    if (closed) {
                        clip.close();
                        return;
                    }
                    voices.computeIfAbsent(cue, key -> new ArrayDeque<>()).addLast(clip);
                    if (ROLL.equals(cue) && drumrollRequested) startAtCurrentFrame(clip, openedAt);
                }
            } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | IllegalArgumentException ex) {
                if (clip != null) clip.close();
                // A missing sound device still permits the complete visual sequence.
                return;
            }
        }
    }

    synchronized void startDrumroll(double openingStart) {
        if (closed) return;
        openedAt = openingStart;
        drumrollRequested = true;
        ArrayDeque<Clip> clips = voices.get(ROLL);
        if (clips != null) startAtCurrentFrame(clips.getFirst(), openedAt);
    }

    // A very early click can beat the loader. Join the animation at its current beat.
    private void startAtCurrentFrame(Clip clip, double startTime) {
        SoundtrackPlayer player = GameAudioManager.getSoundtrackPlayer();
        if (player == null || player.isMuted()) return;
        double elapsed = Math.max(0, System.nanoTime() / 1_000_000_000.0 - startTime);
        int frame = (int) (elapsed * clip.getFormat().getFrameRate());
        if (frame < clip.getFrameLength()) {
            clip.setFramePosition(frame);
            clip.start();
        }
    }

    synchronized void stopDrumroll() {
        drumrollRequested = false;
        ArrayDeque<Clip> clips = voices.get(ROLL);
        if (clips != null) clips.getFirst().stop();
    }

    synchronized void play(String cue) {
        SoundtrackPlayer player = GameAudioManager.getSoundtrackPlayer();
        ArrayDeque<Clip> available = voices.get(cue);
        if (closed || player == null || player.isMuted() || available == null) return;
        Clip clip = available.removeFirst();
        available.addLast(clip);
        clip.stop();
        clip.setFramePosition(0);
        clip.start();
    }

    @Override public synchronized void close() {
        closed = true;
        for (ArrayDeque<Clip> group : voices.values()) {
            for (Clip clip : group) clip.close();
        }
        voices.clear();
    }
}
