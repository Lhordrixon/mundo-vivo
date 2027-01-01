package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Quem acabou de morrer ainda se vê: tomba, fica no chão e some devagar. */
final class Corpses {

    private static final int MOST = 256;
    private static final float FALL_SECONDS = 0.35f;
    private static final float SECONDS = 3.5f; // logo some: coberto no chão por muito tempo, parecia uma tábua largada
    private static final float FADE_SECONDS = 1.5f;

    private final Figure[] figures = new Figure[MOST];
    private final Color[] cloths = new Color[MOST];
    private final float[] xs = new float[MOST];
    private final float[] ys = new float[MOST];
    private final float[] since = new float[MOST];
    private final boolean[] lefts = new boolean[MOST];
    private final Color tint = new Color();
    private final Color faded = new Color();
    private int next;

    private static final float SIGN_SECONDS = 3f;
    private final Sheet.Piece[] signs = new Sheet.Piece[MOST];

    /** @param sign o balão que diz de que morreu, ou nulo se já se viu */
    void add(Figure figure, Color cloth, float x, float y, boolean left, float now, Sheet.Piece sign) {
        signs[next] = sign;
        figures[next] = figure;
        cloths[next] = cloth;
        xs[next] = x;
        ys[next] = y;
        lefts[next] = left;
        since[next] = now;
        next = (next + 1) % MOST;
    }

    /** Por cima de todos: quem tomba sem golpe à vista deixa a pergunta, e o balão responde. */
    void renderSigns(SpriteBatch batch, View view, float now, float scale) {
        batch.setColor(Color.WHITE);
        int told = 0;
        for (int i = 0; i < MOST && told < 2; i++) {
            float age = now - since[i];
            if (figures[i] == null || signs[i] == null || age < FALL_SECONDS || age > SIGN_SECONDS || !view.shows(xs[i], ys[i], 16f * scale)) {
                continue;
            }
            signs[i].draw(batch, xs[i], ys[i] + 8f * scale, scale);
            told++;
        }
    }

    void render(SpriteBatch batch, View view, float now, float scale) {
        for (int k = 0; k < MOST; k++) {
            int i = (next + k) % MOST;
            float age = now - since[i];
            if (figures[i] == null || age < 0f || age > SECONDS) {
                figures[i] = null;
                continue;
            }
            if (view.shows(xs[i], ys[i], figures[i].wide * scale)) {
                float alpha = Math.min(1f, (SECONDS - age) / FADE_SECONDS);
                tint.set(1f, 1f, 1f, alpha);
                // A roupa perde a cor: quem morreu não se confunde com quem dorme debaixo da manta.
                float pale = Math.min(0.35f, age * 0.5f);
                faded.set(cloths[i].r + (0.88f - cloths[i].r) * pale, cloths[i].g + (0.88f - cloths[i].g) * pale,
                        cloths[i].b + (0.90f - cloths[i].b) * pale, alpha);
                figures[i].draw(batch, Figure.Gesture.DIE, age < FALL_SECONDS ? 0 : 1, xs[i], ys[i], scale,
                        lefts[i], tint, faded);
            }
        }
    }
}
