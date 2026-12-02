package org.cis120.electiongame;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.player.JavaSoundAudioDevice;

/** Applies pack fades to decoded music samples without changing the sound effects mix. */
final class SoundtrackOutput extends JavaSoundAudioDevice {
    private final PackMusicVolume volume;
    private SourceDataLine line;
    private short[] mixed = new short[0];
    private double previousGain;

    SoundtrackOutput(PackMusicVolume volume) {
        this.volume = volume;
        previousGain = volume.gain();
    }

    private synchronized SourceDataLine musicLine() throws JavaLayerException {
        if (!isOpen()) return null;
        if (line == null) {
            AudioFormat format = getAudioFormat();
            try {
                line = AudioSystem.getSourceDataLine(format);
                // Bound the queued audio so a screen change is audible promptly.
                int frames = Math.max(1, Math.round(format.getFrameRate() * .08f));
                line.open(format, frames * format.getFrameSize());
                line.start();
            } catch (LineUnavailableException | IllegalArgumentException e) {
                throw new JavaLayerException("Could not open the soundtrack audio line", e);
            }
        }
        return line;
    }

    @Override protected void writeImpl(short[] samples, int offset, int length) throws JavaLayerException {
        SourceDataLine target = musicLine();
        if (target == null || length == 0) return;
        double gain = volume.gain();
        if (gain != 1 || previousGain != 1) {
            if (mixed.length < length) mixed = new short[length];
            double step = (gain - previousGain) / length;
            for (int i = 0; i < length; i++) {
                mixed[i] = (short) Math.round(samples[offset + i] * (previousGain + step * (i + 1)));
            }
            samples = mixed;
            offset = 0;
        }
        previousGain = gain;
        byte[] bytes = toByteArray(samples, offset, length);
        for (int written = 0; written < length * 2;) {
            int count = target.write(bytes, written, length * 2 - written);
            if (count <= 0) break;
            written += count;
        }
    }

    @Override protected void flushImpl() {
        SourceDataLine target;
        synchronized (this) { target = line; }
        if (target != null) target.drain();
    }

    @Override protected synchronized void closeImpl() {
        if (line != null) {
            line.close();
            line = null;
        }
    }

    @Override public synchronized int getPosition() {
        return line == null ? 0 : (int) (line.getMicrosecondPosition() / 1000);
    }
}
