package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Quem acabou de morrer ainda se vê: tomba, fica no chão e some devagar. */
final class Corpses {

    private static final int MOST = 256;
    private static final float FALL_SECONDS = 0.35f;
    private static final float SECONDS = 14f;
    private static final float FADE_SECONDS = 5f;

    private final Figure[] figures = new Figure[MOST];
    private final Color[] cloths = new Color[MOST];
    private final float[] xs = new float[MOST];
    private final float[] ys = new float[MOST];
    private final float[] since = new float[MOST];
    private final boolean[] lefts = new boolean[MOST];
    private final Color tint = new Color();
    private final Color faded = new Color();
    private int next;

    void add(Figure figure, Color cloth, float x, float y, boolean left, float now) {
        figures[next] = figure;
        cloths[next] = cloth;
        xs[next] = x;
        ys[next] = y;
        lefts[next] = left;
        since[next] = now;
        next = (next + 1) % MOST;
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
                faded.set(cloths[i].r, cloths[i].g, cloths[i].b, alpha);
                figures[i].draw(batch, Figure.Gesture.DIE, age < FALL_SECONDS ? 0 : 1, xs[i], ys[i], scale,
                        lefts[i], tint, faded);
            }
        }
    }
}
