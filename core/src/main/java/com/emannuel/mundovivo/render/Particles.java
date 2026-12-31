package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Pedacinhos que voam: folha, lasca, gota, faísca, fumaça. Cada um é um
 * quadrado da paleta com altura própria sobre o chão. Nada se cria por quadro:
 * o mais velho dá lugar ao novo.
 */
final class Particles {

    static final int MOST = 3000;

    private final float[] xs = new float[MOST];
    private final float[] ys = new float[MOST];
    private final float[] heights = new float[MOST];
    private final float[] speedXs = new float[MOST];
    private final float[] speedYs = new float[MOST];
    private final float[] rises = new float[MOST];
    private final float[] weights = new float[MOST];
    private final float[] sizes = new float[MOST];
    private final float[] ages = new float[MOST];
    private final float[] lives = new float[MOST];
    private final int[] colors = new int[MOST];
    private final Color tint = new Color();
    private int next;
    private int seed = 77;

    /** Um número qualquer de 0 a 1; é só enfeite, não muda o mundo. */
    float any() {
        seed = seed * 1103515245 + 12345;
        return (seed >>> 16 & 0x7FFF) / 32768f;
    }

    /** De -1 a 1. */
    float around() {
        return any() * 2f - 1f;
    }

    /**
     * @param color da {@link Palette}
     * @param height a que altura do chão nasce, em pixels de mundo
     * @param rise velocidade para cima
     * @param weight quanto cai por segundo ao quadrado; negativo, sobe
     */
    void add(int color, float x, float y, float height, float speedX, float speedY, float rise, float weight,
             float size, float seconds) {
        int i = next;
        next = (next + 1) % MOST;
        colors[i] = color;
        xs[i] = x;
        ys[i] = y;
        heights[i] = height;
        speedXs[i] = speedX;
        speedYs[i] = speedY;
        rises[i] = rise;
        weights[i] = weight;
        sizes[i] = size;
        ages[i] = 0f;
        lives[i] = seconds;
    }

    /** Um punhado que salta de um ponto, em duas cores. */
    void burst(int color, int other, float x, float y, float height, int count, float force, float seconds) {
        for (int i = 0; i < count; i++) {
            double angle = any() * Math.PI * 2d;
            float out = force * (0.4f + 0.6f * any());
            add(any() < 0.6f ? color : other, x, y, height, (float) Math.cos(angle) * out,
                    (float) Math.sin(angle) * out * 0.5f, force * (0.7f + any()), 90f, any() < 0.35f ? 2f : 1f,
                    seconds * (0.6f + 0.4f * any()));
        }
    }

    void render(SpriteBatch batch, View view, Sheet.Piece dot, float delta) {
        for (int i = 0; i < MOST; i++) {
            if (lives[i] <= 0f) {
                continue;
            }
            ages[i] += delta;
            if (ages[i] >= lives[i]) {
                lives[i] = 0f;
                continue;
            }
            xs[i] += speedXs[i] * delta;
            ys[i] += speedYs[i] * delta;
            rises[i] -= weights[i] * delta;
            heights[i] += rises[i] * delta;
            if (heights[i] < 0f) { // chegou ao chão: para
                heights[i] = 0f;
                rises[i] = 0f;
                speedXs[i] *= 0.6f;
                speedYs[i] *= 0.6f;
            }
            if (!view.shows(xs[i], ys[i] + heights[i], 8f)) {
                continue;
            }
            Color.rgba8888ToColor(tint, colors[i]);
            tint.a *= Math.min(1f, 3f * (1f - ages[i] / lives[i]));
            batch.setColor(tint);
            float size = sizes[i];
            batch.draw(dot.region(), (float) Math.floor(xs[i] - size / 2f), (float) Math.floor(ys[i] + heights[i]),
                    size, size);
        }
        batch.setColor(Color.WHITE);
    }
}
