package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Quem acabou de morrer ainda se vê: tomba e some. Onde era gente, e em terra, fica por um instante uma lápide com flor. */
final class Corpses {

    private static final int MOST = 256;
    private static final float FALL_SECONDS = 0.35f;
    private static final float SECONDS = 3.5f; // logo some: coberto no chão por muito tempo, parecia uma tábua largada
    private static final float FADE_SECONDS = 1.5f;
    /** Gente deitada de dia parecia dormir, ou defeito: some antes, e a lápide diz o que houve. */
    private static final float PERSON_SECONDS = 1.9f;
    private static final float PERSON_FADE_SECONDS = 0.6f;
    private static final float STONE_SECONDS = 6f;
    private static final float RISE_SECONDS = 0.25f;

    private final Figure[] figures = new Figure[MOST];
    private final Color[] cloths = new Color[MOST];
    private final float[] xs = new float[MOST];
    private final float[] ys = new float[MOST];
    private final float[] since = new float[MOST];
    private final boolean[] lefts = new boolean[MOST];
    private final boolean[] people = new boolean[MOST];
    private final Color tint = new Color();
    private final Color faded = new Color();
    private int next;

    private static final float SIGN_SECONDS = PERSON_SECONDS - PERSON_FADE_SECONDS; // em cima da lápide, o balão parecia ser dela
    private final Sheet.Piece[] signs = new Sheet.Piece[MOST];
    private final Sheet.Piece[] stones = new Sheet.Piece[MOST];

    /**
     * @param sign o balão que diz de que morreu, ou nulo se já se viu
     * @param stone a lápide que fica no lugar, ou nulo: bicho, ou gente na água, na roça ou numa porta
     */
    void add(boolean person, Figure figure, Color cloth, float x, float y, boolean left, float now, Sheet.Piece sign, Sheet.Piece stone) {
        people[next] = person;
        stones[next] = stone;
        signs[next] = sign;
        figures[next] = figure;
        cloths[next] = cloth;
        xs[next] = x;
        ys[next] = y;
        lefts[next] = left;
        since[next] = now;
        next = (next + 1) % MOST;
    }

    private static final float FELT_PIXELS = 5f * TileMapping.TILE_SIZE;

    /** De que lado daqui acaba de morrer alguém: -1, 1, ou 0 se não foi perto. */
    float feltFrom(float x, float y, float now) {
        for (int i = 0; i < MOST; i++) {
            float age = now - since[i];
            if (figures[i] != null && people[i] && stones[i] != null && age >= 0f && age < STONE_SECONDS
                    && Math.abs(xs[i] - x) < FELT_PIXELS && Math.abs(ys[i] - y) < FELT_PIXELS) {
                return xs[i] < x ? -1f : 1f;
            }
        }
        return 0f;
    }

    /** Por cima de todos: quem tomba sem golpe à vista deixa a pergunta, e o balão responde. */
    void renderSigns(SpriteBatch batch, View view, float now, float scale) {
        batch.setColor(Color.WHITE);
        int told = 0;
        for (int i = 0; i < MOST && told < 2; i++) {
            float age = now - since[i];
            if (figures[i] == null || signs[i] == null || age < 0f || age > SIGN_SECONDS || !view.shows(xs[i], ys[i], 16f * scale)) {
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
            float lasts = people[i] ? PERSON_SECONDS : SECONDS;
            if (figures[i] == null || age < 0f || age > (stones[i] == null ? lasts : STONE_SECONDS)) {
                figures[i] = null;
                continue;
            }
            if (view.shows(xs[i], ys[i], figures[i].wide * scale)) {
                if (age > lasts - PERSON_FADE_SECONDS && stones[i] != null) {
                    float risen = Math.min(1f, (age - lasts + PERSON_FADE_SECONDS) / RISE_SECONDS);
                    batch.setColor(1f, 1f, 1f, Math.min(1f, STONE_SECONDS - age));
                    stones[i].drawRising(batch, xs[i], ys[i], scale, risen);
                    batch.setColor(Color.WHITE);
                    if (age > lasts) {
                        continue;
                    }
                }
                float alpha = Math.min(1f, (lasts - age) / (people[i] ? PERSON_FADE_SECONDS : FADE_SECONDS));
                tint.set(1f, 1f, 1f, alpha);
                // A roupa perde a cor: quem morreu não se confunde com quem dorme debaixo da manta.
                float pale = Math.min(0.35f, age * 0.5f);
                faded.set(cloths[i].r + (0.88f - cloths[i].r) * pale, cloths[i].g + (0.88f - cloths[i].g) * pale,
                        cloths[i].b + (0.90f - cloths[i].b) * pale, alpha);
                // Gente baixa a cabeça e se apaga; o boneco girado de lado parecia defeito.
                boolean person = people[i];
                figures[i].draw(batch, person ? Figure.Gesture.MOURN : Figure.Gesture.DIE, person || age < FALL_SECONDS ? 0 : 1, xs[i], ys[i], scale,
                        lefts[i], tint, faded);
            }
        }
    }
}
