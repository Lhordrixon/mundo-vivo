package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Labour;

/**
 * O compasso de cada ofício: que quadro se vê agora, e em que instante a
 * ferramenta bate. Quem desenha e quem faz o som perguntam aqui, e por isso a
 * batida que se vê é a que se ouve. Só conta; não desenha nem usa libGDX.
 *
 * <p>Golpe de verdade é lento para erguer e rápido para descer. Cada pessoa
 * está num ponto diferente do compasso: uma vila não trabalha em uníssono.
 */
public final class Trade {

    /** Os quadros do gesto, na ordem, e quantos segundos fica cada um. */
    private static final int[][] FRAMES = new int[Labour.Job.values().length][];
    private static final float[][] SECONDS = new float[Labour.Job.values().length][];
    /** O quadro em que a ferramenta encosta. */
    private static final int[] CONTACT = new int[Labour.Job.values().length];

    static {
        put(Labour.Job.CHOP, 2, new int[] {0, 1, 2, 3}, 0.42f, 0.06f, 0.16f, 0.30f);
        put(Labour.Job.MINE, 2, new int[] {0, 1, 2, 3}, 0.36f, 0.06f, 0.14f, 0.26f);
        // Três marteladas e um fôlego, para olhar a obra.
        put(Labour.Job.BUILD, 1, new int[] {0, 1, 2, 1, 2, 1, 2}, 0.24f, 0.12f, 0.16f, 0.12f, 0.16f, 0.12f, 0.62f);
        put(Labour.Job.FORGE, 1, new int[] {0, 1, 2, 1, 0}, 0.30f, 0.12f, 0.16f, 0.12f, 0.44f);
        // Uma enxadada, e a semente cai no sulco aos punhados: é ela que diz que ali se planta.
        put(Labour.Job.SOW, 1, new int[] {0, 1, 2, 3, 4, 3, 4}, 0.28f, 0.12f, 0.20f, 0.34f, 0.36f, 0.34f, 0.36f);
        // Três talhos de foice, e o feixe ao alto.
        put(Labour.Job.REAP, 1, new int[] {0, 1, 0, 1, 0, 1, 2, 3}, 0.30f, 0.20f, 0.26f, 0.20f, 0.26f, 0.20f, 0.45f, 0.35f);
    }

    private Trade() {
    }

    private static void put(Labour.Job job, int contact, int[] frames, float... seconds) {
        FRAMES[job.ordinal()] = frames;
        SECONDS[job.ordinal()] = seconds;
        CONTACT[job.ordinal()] = contact;
    }

    /** Este trabalho tem ferramenta que bate? */
    public static boolean hasBeat(Labour.Job job) {
        return FRAMES[job.ordinal()] != null;
    }

    /** O quadro do gesto neste instante, para a pessoa deste lugar. */
    static int frameAt(Labour.Job job, int slot, float now) {
        int j = job.ordinal();
        float left = clock(job, slot, now);
        int step = 0;
        while (step < SECONDS[j].length - 1 && left >= SECONDS[j][step]) {
            left -= SECONDS[j][step++];
        }
        return FRAMES[j][step];
    }

    /** A ferramenta desta pessoa encostou depois de {@code from} e até {@code to}? */
    public static boolean strikes(Labour.Job job, int slot, float from, float to) {
        if (!hasBeat(job) || to <= from) {
            return false;
        }
        int j = job.ordinal();
        float length = lengthOf(job);
        // As duas pontas pela mesma conta: o fim de um quadro é o começo do outro, e nenhuma batida cai no vão.
        float begin = clock(job, slot, from);
        float end = clock(job, slot, to);
        if (end < begin || to - from >= length) {
            end += length;
        }
        float at = 0f;
        for (int step = 0; step < SECONDS[j].length; step++) {
            if (FRAMES[j][step] == CONTACT[j] && (at > begin && at <= end || at + length > begin && at + length <= end)) {
                return true;
            }
            at += SECONDS[j][step];
        }
        return false;
    }

    static float lengthOf(Labour.Job job) {
        float sum = 0f;
        for (float seconds : SECONDS[job.ordinal()]) {
            sum += seconds;
        }
        return sum;
    }

    private static float clock(Labour.Job job, int slot, float now) {
        return (now + slot * 0.37f) % lengthOf(job);
    }
}
