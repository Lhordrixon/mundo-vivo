package com.emannuel.mundovivo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.Synth.Voice;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

class SynthTest {

    /** O alto-falante de um celular quase não toca abaixo disto. */
    private static final double PHONE_HERTZ = 350;

    @ParameterizedTest
    @EnumSource(Voice.class)
    @DisplayName("cada som se ouve num celular, não estoura e sai sempre igual")
    void everyVoiceIsAudibleAndClean(Voice voice) {
        float[] samples = Synth.make(voice);
        double keep = Math.exp(-2 * Math.PI * PHONE_HERTZ / Synth.RATE);
        double once = 0;
        double twice = 0;
        double before = 0;
        double onceBefore = 0;
        double heard = 0;
        for (float sample : samples) {
            assertTrue(Math.abs(sample) <= 1f, "estoura, ou não é número: " + sample); // NaN também cai aqui
            once = keep * (once + sample - before);
            before = sample;
            twice = keep * (twice + once - onceBefore);
            onceBefore = once;
            heard += twice * twice;
        }
        double loudness = Math.sqrt(heard / samples.length);
        assertTrue(loudness > 0.02, "num celular quase não se ouve: " + loudness);
        assertArrayEquals(samples, Synth.make(voice));
    }

    @ParameterizedTest
    @EnumSource(Voice.class)
    @DisplayName("som solto começa e acaba no zero; o contínuo emenda sem degrau")
    void nothingClicks(Voice voice) {
        float[] samples = Synth.make(voice);
        float first = samples[0];
        float last = samples[samples.length - 1];
        if (!voice.loops) {
            assertEquals(0f, first, 1e-4f);
            assertEquals(0f, last, 1e-4f);
            return;
        }
        double steps = 0;
        for (int i = 1; i < samples.length; i++) {
            steps += Math.pow(samples[i] - samples[i - 1], 2);
        }
        double usual = Math.sqrt(steps / samples.length);
        assertTrue(Math.abs(first - last) < 5 * usual + 1e-3,
                "degrau de " + Math.abs(first - last) + " na emenda; o passo comum é " + usual);
    }

    @Test
    @DisplayName("o arquivo é um WAV que outro programa abre")
    void wavOpensElsewhere() throws Exception {
        float[] samples = {0f, 1f, -1f, 2f, 0.5f};
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(Synth.wav(samples)))) {
            assertEquals(Synth.RATE, in.getFormat().getSampleRate());
            assertEquals(1, in.getFormat().getChannels());
            assertEquals(16, in.getFormat().getSampleSizeInBits());
            assertEquals(samples.length, in.getFrameLength());
        }
    }

    @Test
    @DisplayName("os arquivos são feitos uma vez, e o que ficou pela metade é refeito")
    void filesAreMadeOnce(@TempDir File folder) throws IOException {
        int[] ready = {0};
        assertEquals(Voice.VALUES.length, SoundPlayer.makeMissing(folder, () -> ready[0]++));
        assertEquals(Voice.VALUES.length, ready[0]);
        assertEquals(0, SoundPlayer.makeMissing(folder, () -> { }));

        File sea = new File(folder, "sea.wav");
        byte[] whole = Files.readAllBytes(sea.toPath());
        Files.delete(sea.toPath());
        Files.write(new File(folder, "sea.wav.tmp").toPath(), new byte[] {1, 2, 3}); // o jogo fechou no meio
        assertEquals(1, SoundPlayer.makeMissing(folder, () -> { }));
        assertArrayEquals(whole, Files.readAllBytes(sea.toPath()));
        assertEquals(Voice.VALUES.length, folder.list().length);
    }
}
