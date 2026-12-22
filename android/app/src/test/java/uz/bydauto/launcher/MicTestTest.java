package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MicTestTest {
    private static short[] tone(int amplitude) {
        short[] samples = new short[MicTest.SAMPLE_RATE];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = (short) Math.round(amplitude * Math.sin(2 * Math.PI * 440 * i / MicTest.SAMPLE_RATE));
        }
        return samples;
    }

    private static MicTest.Verdict verdict(short[] samples) {
        return MicTest.analyze(samples, samples.length).verdict();
    }

    @Test
    public void blockedMicrophoneIsSilent() {
        MicTest.Level level = MicTest.analyze(new short[1_000], 1_000);
        assertEquals(MicTest.Verdict.SILENT, level.verdict());
        assertEquals("−∞", level.rmsText());
        assertEquals(MicTest.Verdict.SILENT, MicTest.analyze(new short[0], 0).verdict());
        assertEquals(MicTest.Verdict.SILENT, verdict(tone(20)));
    }

    @Test
    public void levelsAreJudged() {
        assertEquals(MicTest.Verdict.QUIET, verdict(tone(120)));
        assertEquals(MicTest.Verdict.GOOD, verdict(tone(6_000)));
        assertEquals(MicTest.Verdict.CLIPPED, verdict(tone(32_767)));
        MicTest.Level level = MicTest.analyze(tone(16_384), MicTest.SAMPLE_RATE);
        assertEquals(50, level.peakPercent());
        assertEquals("-9", level.rmsText());
    }

    @Test
    public void onlyTheRecordedPartCounts() {
        short[] samples = new short[2_000];
        for (int i = 1_000; i < samples.length; i++) samples[i] = 30_000;
        assertEquals(MicTest.Verdict.SILENT, MicTest.analyze(samples, 1_000).verdict());
    }
}
