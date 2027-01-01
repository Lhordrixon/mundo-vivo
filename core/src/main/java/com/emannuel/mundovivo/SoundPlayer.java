package com.emannuel.mundovivo;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.Synth.Voice;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Locale;

/**
 * Toca o que o {@link Ear} ouve. Na primeira abertura, faz os sons e os
 * guarda em arquivos, porque o Android só sabe tocar de arquivo; nas outras,
 * só os lê. Tudo isso acontece com o jogo já andando.
 *
 * <p>Um aparelho em que o som falhe joga em silêncio: nada aqui pode
 * derrubar o jogo.
 */
final class SoundPlayer implements Ear.Stage, Disposable {

    /** A pasta diz a versão das receitas: mudou uma, os arquivos são outros. */
    private static final String FOLDER = "sons-" + Synth.VERSION;

    /** Um som contínuo mais fraco que isto não gasta uma vaga do aparelho. */
    private static final float SILENCE = 0.015f;
    private static final float NOTICEABLE = 0.01f;

    /** Quantos sons soltos cabem num instante, e quantos voltam por segundo. */
    private static final float BURST = 5f;
    private static final float PER_SECOND = 9f;

    /**
     * O que o dedo faz tem a sua conta, separada da do mundo: o pincel arrastado
     * gastava quase todo o limite e calava o machado, o pássaro e a trompa.
     */
    private static final float HAND_BURST = 3f;
    private static final float HAND_PER_SECOND = 7f;

    /** O pincel arrasta a muitas pinceladas por segundo; o som dele, a poucas, e nenhuma igual à de antes. */
    private static final float BETWEEN_STROKES = 0.17f;

    private static final long NOT_PLAYING = -1L;

    private final Sound[] sounds = new Sound[Voice.VALUES.length];
    private final long[] playing = new long[Voice.VALUES.length];
    private final float[] volume = new float[Voice.VALUES.length];

    /** Quantos arquivos já estão prontos, na ordem das vozes. A outra linha de execução escreve. */
    private volatile int ready;
    private int loaded;
    private float allowance = BURST;
    private float hand = HAND_BURST;
    private float untilStroke;
    private int strokes;
    private boolean on;
    private boolean heard;

    SoundPlayer(boolean on) {
        this.on = on;
        Arrays.fill(playing, NOT_PLAYING);
        Path folder = Gdx.files.local(FOLDER).file().toPath();
        Thread maker = new Thread(() -> makeAll(folder), "fazer os sons");
        maker.setDaemon(true);
        maker.setPriority(Thread.MIN_PRIORITY);
        maker.start();
    }

    private void makeAll(Path folder) {
        try {
            long start = System.nanoTime();
            int made = makeMissing(folder.toFile(), () -> ready++);
            Gdx.app.log("MundoVivo", "sons prontos: " + made + " feitos agora, em "
                    + (System.nanoTime() - start) / 1_000_000L + " ms");
        } catch (IOException | RuntimeException e) {
            Gdx.app.error("MundoVivo", "não consegui guardar os sons", e);
        }
    }

    /**
     * Faz os arquivos que faltam.
     *
     * @param each chamado a cada voz que fica pronta, na ordem delas
     * @return quantos foram feitos
     */
    static int makeMissing(File folder, Runnable each) throws IOException {
        Files.createDirectories(folder.toPath());
        int made = 0;
        for (Voice voice : Voice.VALUES) {
            Path file = folder.toPath().resolve(nameOf(voice));
            if (!Files.exists(file)) {
                // Pela metade, com o jogo fechado no meio, ele não pode ter o nome certo.
                Path half = folder.toPath().resolve(nameOf(voice) + ".tmp");
                Files.write(half, Synth.wav(Synth.make(voice)));
                Files.move(half, file, StandardCopyOption.REPLACE_EXISTING);
                made++;
            }
            each.run();
        }
        return made;
    }

    private static String nameOf(Voice voice) {
        return voice.name().toLowerCase(Locale.ROOT) + ".wav";
    }

    boolean isOn() {
        return on;
    }

    /** Desligar cala na hora. */
    void turn(boolean on) {
        this.on = on;
        if (!on) {
            for (int i = 0; i < loaded; i++) {
                if (sounds[i] != null) {
                    sounds[i].stop();
                }
                playing[i] = NOT_PLAYING;
            }
        }
    }

    /** Uma vez por quadro. */
    void update(float delta, Ear ear) {
        if (loaded < ready) {
            load(Voice.VALUES[loaded]); // um por quadro: ninguém nota
            loaded++;
        }
        untilStroke -= delta;
        allowance = Math.min(BURST, allowance + PER_SECOND * delta);
        hand = Math.min(HAND_BURST, hand + HAND_PER_SECOND * delta);
        if (!on) {
            return;
        }
        for (int i = 0; i < loaded && Voice.VALUES[i].loops; i++) {
            if (sounds[i] != null) {
                follow(i, ear.loudnessOf(Voice.VALUES[i]));
            }
        }
    }

    private void load(Voice voice) {
        try {
            sounds[voice.ordinal()] = Gdx.audio.newSound(Gdx.files.local(FOLDER + "/" + nameOf(voice)));
        } catch (RuntimeException e) {
            Gdx.app.error("MundoVivo", "não consegui abrir o som " + voice, e);
        }
    }

    private void follow(int i, float wanted) {
        if (playing[i] == NOT_PLAYING) {
            if (wanted > SILENCE) {
                // No Android o arquivo demora a abrir: enquanto isso, a resposta é -1 e se tenta de novo.
                playing[i] = sounds[i].loop(wanted);
                volume[i] = wanted;
                if (!heard && playing[i] != NOT_PLAYING) {
                    heard = true;
                    Gdx.app.log("MundoVivo", "som tocando: " + Voice.VALUES[i]);
                }
            }
        } else if (wanted < SILENCE * 0.5f) {
            sounds[i].stop(playing[i]);
            playing[i] = NOT_PLAYING;
        } else if (Math.abs(wanted - volume[i]) > NOTICEABLE) {
            sounds[i].setVolume(playing[i], wanted);
            volume[i] = wanted;
        }
    }

    @Override
    public void play(Voice voice, float loud, float pan, float pitch) {
        Sound sound = sounds[voice.ordinal()];
        if (on && sound != null && allowance >= 1f) {
            allowance -= 1f;
            sound.play(loud, pitch, pan);
        }
    }

    /** Um som que não vem de um lugar: o de um botão. */
    void play(Voice voice) {
        Sound sound = sounds[voice.ordinal()];
        if (!on || sound == null) {
            return;
        }
        if (voice == Voice.BRUSH) {
            if (untilStroke > 0f) {
                return;
            }
            untilStroke = BETWEEN_STROKES;
            strokes++;
            sound.play(0.7f + 0.1f * (strokes * 3 % 4), 0.88f + 0.06f * (strokes * 7 % 5), 0f);
            return;
        }
        if (hand >= 1f) {
            hand -= 1f;
            sound.play(1f, 1f, 0f);
        }
    }

    @Override
    public void dispose() {
        for (Sound sound : sounds) {
            if (sound != null) {
                sound.dispose();
            }
        }
    }
}
