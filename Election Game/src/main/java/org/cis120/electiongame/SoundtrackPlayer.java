package org.cis120.electiongame;

import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.player.advanced.AdvancedPlayer;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * Plays the shuffled Campaign Clash soundtrack and short UI sound effects.
 *
 * v15.1 keeps the existing public API, but fixes previous/next-track behavior,
 * prevents duplicate playback threads, and handles missing sound-effect
 * resources safely. GameAudioManager now owns the single shared instance.
 */
public class SoundtrackPlayer {

    private final List<String> tracks;
    private SoundtrackOutput output;
    final PackMusicVolume packVolume = new PackMusicVolume();
    private int currentTrackIndex = 0;
    private volatile boolean shouldPlay = true;
    private volatile boolean isPlaying = false;
    private long playbackGeneration = 0L;

    public SoundtrackPlayer(List<String> tracks) {
        this.tracks = tracks == null
                ? new ArrayList<String>()
                : new ArrayList<String>(tracks);
        Collections.shuffle(this.tracks);
    }

    /**
     * Starts the current track unless muted or already playing. Natural track
     * completion advances to the next track automatically.
     */
    public synchronized void play() {
        if (!shouldPlay || isPlaying || tracks.isEmpty()) {
            return;
        }

        final long generation = ++playbackGeneration;
        final String trackPath = tracks.get(currentTrackIndex);
        isPlaying = true;

        Thread playbackThread = new Thread(new Runnable() {
            @Override
            public void run() {
                AdvancedPlayer localPlayer = null;
                try (InputStream audioStream = getClass().getClassLoader()
                        .getResourceAsStream(trackPath)) {
                    if (audioStream == null) {
                        System.err.println("Could not find file: " + trackPath);
                        return;
                    }

                    final SoundtrackOutput localOutput = new SoundtrackOutput(packVolume);
                    localPlayer = new AdvancedPlayer(audioStream, localOutput) {
                        @Override
                        protected boolean decodeFrame() throws JavaLayerException {
                            return localOutput.isOpen() && super.decodeFrame();
                        }
                    };
                    synchronized (SoundtrackPlayer.this) {
                        if (generation != playbackGeneration) {
                            return;
                        }
                        output = localOutput;
                    }
                    localPlayer.play();
                } catch (JavaLayerException | IOException e) {
                    System.err.println("Could not play soundtrack track: " + trackPath);
                    e.printStackTrace();
                } finally {
                    if (localPlayer != null) localPlayer.close();
                    finishPlaybackGeneration(generation);
                }
            }
        }, "CampaignClash-Soundtrack");
        playbackThread.setDaemon(true);
        playbackThread.start();
    }

    private synchronized void finishPlaybackGeneration(long generation) {
        if (generation != playbackGeneration) {
            return;
        }

        output = null;
        isPlaying = false;

        if (shouldPlay && !tracks.isEmpty()) {
            currentTrackIndex = (currentTrackIndex + 1) % tracks.size();
            play();
        }
    }

    /**
     * Stops the current track without muting. Playback can be resumed with
     * play().
     */
    public synchronized void stop() {
        invalidateAndCloseCurrentPlayback();
    }

    private void invalidateAndCloseCurrentPlayback() {
        playbackGeneration++;

        isPlaying = false;

        // Silence the track and release a blocked write. Only the playback thread
        // closes the decoder's input, after its current MP3 frame has finished.
        if (output != null) {
            output.close();
            output = null;
        }
    }

    /**
     * Plays a short UI effect. Muting the soundtrack also mutes effects, which
     * preserves the game's existing one-toggle audio behavior.
     */
    public void playSoundEffect(final String soundFile) {
        if (!shouldPlay || soundFile == null || soundFile.trim().isEmpty()) {
            return;
        }

        Thread effectThread = new Thread(new Runnable() {
            @Override
            public void run() {
                InputStream audioSource = getClass().getClassLoader()
                        .getResourceAsStream(soundFile);
                if (audioSource == null) {
                    System.err.println("Could not find sound effect: " + soundFile);
                    return;
                }

                try (BufferedInputStream bufferedIn = new BufferedInputStream(audioSource);
                        AudioInputStream audioStream = AudioSystem.getAudioInputStream(bufferedIn)) {
                    final Clip clip = AudioSystem.getClip();
                    clip.addLineListener(new LineListener() {
                        @Override
                        public void update(LineEvent event) {
                            if (event.getType() == LineEvent.Type.STOP) {
                                clip.close();
                            }
                        }
                    });
                    clip.open(audioStream);
                    clip.start();
                } catch (UnsupportedAudioFileException | IOException
                        | LineUnavailableException e) {
                    e.printStackTrace();
                }
            }
        }, "CampaignClash-SoundEffect");
        effectThread.setDaemon(true);
        effectThread.start();
    }

    public synchronized void toggleMute() {
        shouldPlay = !shouldPlay;
        if (!shouldPlay) {
            invalidateAndCloseCurrentPlayback();
        } else {
            play();
        }
    }

    public boolean isMuted() {
        return !shouldPlay;
    }

    public synchronized String getCurrentTrackName() {
        if (tracks.isEmpty()) {
            return "No tracks available";
        }
        return tracks.get(currentTrackIndex);
    }

    public synchronized void playNextTrack() {
        if (tracks.isEmpty()) {
            return;
        }
        invalidateAndCloseCurrentPlayback();
        currentTrackIndex = (currentTrackIndex + 1) % tracks.size();
        if (shouldPlay) {
            play();
        }
    }

    public synchronized void playPreviousTrack() {
        if (tracks.isEmpty()) {
            return;
        }
        invalidateAndCloseCurrentPlayback();
        currentTrackIndex = (currentTrackIndex - 1 + tracks.size()) % tracks.size();
        if (shouldPlay) {
            play();
        }
    }
}
