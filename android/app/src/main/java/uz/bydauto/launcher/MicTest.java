package uz.bydauto.launcher;

import android.annotation.SuppressLint;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.SystemClock;
import android.util.Log;

import java.util.Locale;

/**
 * Records a few seconds from the car's microphone to learn whether a third-party app gets real
 * sound on this head unit, before any speech recognition is built on it.
 */
final class MicTest {
    private static final String TAG = "MicTest";
    static final int SAMPLE_RATE = 16_000;
    static final int SECONDS = 5;
    private static final int FULL_SCALE = 32_768;
    // Limits chosen by hand; a blocked microphone on Android 10 delivers exact or near zeros.
    private static final int SILENT_PEAK = 64;
    private static final double QUIET_DB = -45;
    private static final int CLIPPED = 32_000;
    private static final double CLIPPED_SHARE = 0.01;

    enum Verdict { SILENT, QUIET, CLIPPED, GOOD }

    record Level(int peak, double rmsDb, double clippedShare, Verdict verdict) {
        int peakPercent() {
            return (int) Math.round(peak * 100.0 / FULL_SCALE);
        }

        String rmsText() {
            return Double.isInfinite(rmsDb) ? "−∞" : String.format(Locale.ROOT, "%.0f", rmsDb);
        }
    }

    /** {@code samples} is null when nothing could be recorded; {@code source} names the input tried last. */
    record Recording(String source, short[] samples, Level level) {}

    private MicTest() {}

    static Level analyze(short[] samples, int count) {
        int peak = 0;
        double squares = 0;
        int clipped = 0;
        for (int i = 0; i < count; i++) {
            int value = Math.abs((int) samples[i]);
            if (value > peak) peak = value;
            if (value >= CLIPPED) clipped++;
            squares += (double) value * value;
        }
        double rms = count == 0 ? 0 : Math.sqrt(squares / count);
        double rmsDb = rms == 0 ? Double.NEGATIVE_INFINITY : 20 * Math.log10(rms / FULL_SCALE);
        double share = count == 0 ? 0 : (double) clipped / count;
        Verdict verdict = peak < SILENT_PEAK ? Verdict.SILENT
                : share >= CLIPPED_SHARE ? Verdict.CLIPPED
                : rmsDb < QUIET_DB ? Verdict.QUIET : Verdict.GOOD;
        return new Level(peak, rmsDb, share, verdict);
    }

    /** Blocks for about {@link #SECONDS}. The caller has checked the RECORD_AUDIO permission. */
    @SuppressLint("MissingPermission")
    static Recording record() {
        int[][] sources = {
                {MediaRecorder.AudioSource.VOICE_RECOGNITION}, {MediaRecorder.AudioSource.MIC}};
        String[] names = {"VOICE_RECOGNITION", "MIC"};
        Recording last = new Recording(names[0], null, null);
        for (int i = 0; i < sources.length; i++) {
            short[] samples = capture(sources[i][0]);
            if (samples == null) {
                last = new Recording(names[i], null, null);
                continue;
            }
            Level level = analyze(samples, samples.length);
            last = new Recording(names[i], samples, level);
            // A silent first input may only mean that this input is not wired on the head unit.
            if (level.verdict() != Verdict.SILENT) break;
        }
        return last;
    }

    @SuppressLint("MissingPermission")
    private static short[] capture(int source) {
        int minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        if (minimum <= 0) return null;
        AudioRecord recorder = null;
        try {
            recorder = new AudioRecord(source, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(minimum, SAMPLE_RATE));
            if (recorder.getState() != AudioRecord.STATE_INITIALIZED) return null;
            recorder.startRecording();
            if (recorder.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) return null;
            short[] samples = new short[SAMPLE_RATE * SECONDS];
            int filled = 0;
            long deadline = SystemClock.elapsedRealtime() + (SECONDS + 3) * 1000L;
            while (filled < samples.length && SystemClock.elapsedRealtime() < deadline) {
                int read = recorder.read(samples, filled, Math.min(1_600, samples.length - filled));
                if (read < 0) return null;
                filled += read;
            }
            return filled == samples.length ? samples : null;
        } catch (IllegalArgumentException | IllegalStateException | SecurityException failure) {
            Log.w(TAG, "capture failed, source " + source, failure);
            return null;
        } finally {
            if (recorder != null) recorder.release();
        }
    }

    /** Blocks until the recording was played back. */
    static boolean play(short[] samples) {
        AudioTrack track = null;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.length * 2)
                    .build();
            if (track.write(samples, 0, samples.length) != samples.length) return false;
            track.play();
            long deadline = SystemClock.elapsedRealtime() + samples.length * 1000L / SAMPLE_RATE + 1_500;
            while (track.getPlaybackHeadPosition() < samples.length
                    && SystemClock.elapsedRealtime() < deadline) {
                SystemClock.sleep(50);
            }
            return track.getPlaybackHeadPosition() > 0;
        } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException failure) {
            Log.w(TAG, "playback failed", failure);
            return false;
        } finally {
            if (track != null) track.release();
        }
    }
}
