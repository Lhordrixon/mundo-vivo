package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.Forces;

/**
 * O meteoro, do primeiro brilho à última fumaça: o clarão que cresce no chão,
 * a pedra que desce, a batida, o que voa e a cratera que esfria.
 *
 * <p>O pixel tem sempre o mesmo tamanho: nada é esticado, cada fumaça escolhe
 * um disco pronto. A queda e a cratera seguem o tempo do mundo; a batida corre
 * no tempo de quem olha, para se ver inteira mesmo com o jogo acelerado.
 * O clarão é um só, e do tamanho da cratera: nada pisca na tela.
 */
final class MeteorArt {

    /** Quanto dura a batida, e dentro dela o fogo, a onda de pó e o que voa. */
    private static final float SECONDS = 7f;
    private static final float FIREBALL = 0.9f;
    private static final float WAVE = 1.1f;
    private static final float FLYING = 1.1f;

    /** A cratera fica isto, no tempo do mundo, e some enquanto o chão volta. */
    private static final float CRATER_STAYS = 105f;
    private static final float CRATER_FADES = 35f;
    private static final float CRATER_SMOKES = 45f;

    private static final int MOST = 6;
    private static final int DISCS = 15;
    private static final int TURNS = 4;
    private static final int DEBRIS = 30;

    /** De onde ele vem, em unidades de mundo, e como: devagar no céu, depressa no fim. */
    private static final float FROM_X = 190f;
    private static final float FROM_Y = 265f;

    private final Sheet.Piece[] discs = new Sheet.Piece[DISCS];
    private final Sheet.Piece[] rocks = new Sheet.Piece[TURNS * 3];
    private final Sheet.Piece glow;
    private final Sheet.Piece shadow;
    private final Sheet.Piece scorch;
    private final Sheet.Piece crater;
    private final Sheet.Piece embers;
    private final Sheet.Piece[] bits = new Sheet.Piece[4];

    private final float[] hitX = new float[MOST];
    private final float[] hitY = new float[MOST];
    private final float[] hitAt = new float[MOST];
    private final float[] age = new float[MOST];
    private int next;

    MeteorArt(Sheet sheet) {
        for (int r = 0; r < DISCS; r++) {
            discs[r] = sheet.add(disc(r + 1));
        }
        for (int i = 0; i < rocks.length; i++) {
            rocks[i] = sheet.add(rock(4 + 2 * (i / TURNS), i % TURNS));
        }
        glow = sheet.add(glowDrawing(52, 34));
        shadow = sheet.add(ovalDrawing(13, 6));
        scorch = sheet.add(scorchDrawing());
        crater = sheet.add(craterDrawing(false));
        embers = sheet.add(craterDrawing(true));
        bits[0] = sheet.add(bit(4, 2, 0x6B4429FF, 0x9A673CFF)); // tábua
        bits[1] = sheet.add(bit(2, 2, 0x4A4248FF, 0x857C86FF)); // pedra
        bits[2] = sheet.add(bit(3, 3, 0x332B33FF, 0x6B625CFF));
        bits[3] = sheet.add(bit(2, 3, 0x6B4429FF, 0x9A673CFF));
        java.util.Arrays.fill(age, SECONDS);
        java.util.Arrays.fill(hitAt, -1000f);
    }

    void hit(float x, float y, float now) {
        hitX[next] = x;
        hitY[next] = y;
        hitAt[next] = now;
        age[next] = 0f;
        next = (next + 1) % MOST;
    }

    /**
     * Quanto a batida mais recente ergue do chão quem está a esta distância,
     * em pixels: a onda passa, e cada um pula quando ela chega nele.
     */
    float jolt(float x, float y) {
        float lift = 0f;
        for (int i = 0; i < MOST; i++) {
            if (age[i] < WAVE) {
                float away = (float) Math.hypot(x - hitX[i], (y - hitY[i]) * 1.4f);
                float since = (age[i] - away / 150f) / 0.34f;
                if (away < 96f && since > 0f && since < 1f) {
                    lift = Math.max(lift, 9f * (1f - away / 110f) * (float) Math.sin(since * Math.PI));
                }
            }
        }
        return Math.round(lift);
    }

    /** Para que lado está a cratera quente que se vê daqui: -1, 1, ou 0 se não há. */
    float talkedAt(float x, float y, float now) {
        for (int i = 0; i < MOST; i++) {
            float since = now - hitAt[i];
            float away = (float) Math.hypot(x - hitX[i], y - hitY[i]);
            if (since > 1.5f && since < 9f && away < 88f) {
                return x > hitX[i] ? -1f : 1f;
            }
        }
        return 0f;
    }

    // ------------------------------------------------------------------ chão

    /** A cratera, por baixo de todo mundo. */
    void renderGround(SpriteBatch batch, View view, float now) {
        for (int i = 0; i < MOST; i++) {
            float since = now - hitAt[i];
            if (since < 0f || since > CRATER_STAYS + CRATER_FADES || !view.shows(hitX[i], hitY[i], 60f)) {
                continue;
            }
            float there = Math.min(1f, (CRATER_STAYS + CRATER_FADES - since) / CRATER_FADES);
            batch.setColor(1f, 1f, 1f, 0.8f * there);
            scorch.draw(batch, hitX[i], hitY[i], 1f);
            batch.setColor(1f, 1f, 1f, there);
            crater.draw(batch, hitX[i], hitY[i], 1f);
            float hot = Math.max(0f, 1f - since / 30f);
            if (hot > 0f) {
                batch.setColor(1f, 1f, 1f, hot * (0.85f + 0.15f * (float) Math.sin(now * 3f)));
                embers.draw(batch, hitX[i], hitY[i], 1f);
            }
        }
    }

    /** O aviso no chão: um clarão que abre e a sombra da pedra, que cresce no lugar da batida. */
    void renderWarning(SpriteBatch batch, float x, float y, float secondsLeft) {
        float near = 1f - Math.max(0f, secondsLeft) / Forces.FALL_SECONDS;
        batch.setColor(1f, 0.62f, 0.26f, 0.12f + 0.55f * near * near);
        glow.draw(batch, x, y, 1f);
        batch.setColor(1f, 1f, 1f, 0.25f + 0.45f * near);
        shadow.draw(batch, x, y, near < 0.35f ? 0.5f : near < 0.75f ? 1f : 1.5f);
    }

    // ------------------------------------------------------------------- céu

    /** Onde a pedra está quando falta esta parte da queda. */
    private static float path(float far) {
        return far * (0.72f + 0.28f * far);
    }

    void renderFall(SpriteBatch batch, float x, float y, float secondsLeft, float scale, float seconds) {
        float far = Math.max(0f, secondsLeft) / Forces.FALL_SECONDS;
        for (int i = 30; i >= 1; i--) {
            float then = far + i * 0.016f;
            float atX = x + FROM_X * path(then) * scale;
            float atY = y + FROM_Y * path(then) * scale;
            float old = i / 30f;
            float shake = (FloraArt.unit(i, (int) (seconds * 14f), 3) - 0.5f) * (1f + 5f * old) * scale;
            if (i > 12) { // fumaça: abre e some
                float tone = 0.36f + 0.22f * old;
                paint(batch, tone, tone * 0.94f, tone * 0.95f, 0.62f * (1f - old), atX + shake, atY + shake, 3f + 5f * old, scale);
            } else {
                paint(batch, 1f, i < 3 ? 0.93f : i < 6 ? 0.72f : 0.42f, i < 3 ? 0.62f : 0.20f,
                        0.95f - 0.04f * i, atX + shake, atY + shake, 7.5f - 0.42f * i, scale);
            }
        }
        float atX = x + FROM_X * path(far) * scale;
        float atY = y + FROM_Y * path(far) * scale;
        int size = far > 0.62f ? 0 : far > 0.28f ? 1 : 2;
        paint(batch, 1f, 0.78f, 0.34f, 0.95f, atX - 1f, atY - 1f, 6f + 2f * size, scale);
        batch.setColor(1f, 1f, 1f, 1f);
        rocks[size * TURNS + Math.floorMod((int) (seconds * 9f), TURNS)].draw(batch, atX, atY, scale);
    }

    /** As batidas, mais novas ou mais velhas, e a fumaça que sobra delas. */
    void renderBlasts(SpriteBatch batch, View view, float scale, float now, float delta) {
        for (int i = 0; i < MOST; i++) {
            boolean seen = view.shows(hitX[i], hitY[i], 130f * scale);
            if (seen && now >= hitAt[i] && now - hitAt[i] < CRATER_SMOKES) {
                drawWisps(batch, hitX[i], hitY[i], scale, now, 1f - (now - hitAt[i]) / CRATER_SMOKES);
            }
            if (age[i] < SECONDS) {
                if (seen) {
                    drawBlast(batch, hitX[i], hitY[i], scale, age[i]);
                }
                age[i] += delta;
            }
        }
    }

    private void drawBlast(SpriteBatch batch, float x, float y, float scale, float t) {
        if (t < WAVE) { // o pó que corre rente ao chão
            float part = t / WAVE;
            float reach = (12f + 74f * (1f - (1f - part) * (1f - part))) * scale;
            for (int i = 0; i < 40; i++) {
                double angle = i * Math.PI / 20d;
                float uneven = 0.9f + 0.2f * FloraArt.unit(i, 5, 5);
                float tone = 0.9f + 0.1f * (i % 3);
                paint(batch, 0.84f * tone, 0.75f * tone, 0.60f * tone, 0.8f * (1f - part),
                        x + (float) Math.cos(angle) * reach * uneven, y + (float) Math.sin(angle) * reach * 0.62f * uneven + 2f,
                        2f + 4f * (1f - part) * (0.6f + FloraArt.unit(i, 6, 6)), scale);
            }
        }
        for (int i = 0; i < 16; i++) { // a fumaça que sobe da cratera
            float start = 0.12f + i * 0.11f;
            float life = 3.2f + 1.2f * FloraArt.unit(i, 8, 1);
            float part = (t - start) / life;
            if (part <= 0f || part >= 1f) {
                continue;
            }
            float tone = 0.20f + 0.05f * (i % 3) + 0.16f * part;
            float side = (FloraArt.unit(i, 1, 1) - 0.5f) * 18f + part * part * 22f;
            paint(batch, tone, tone * 0.95f, tone, 0.85f * (1f - part),
                    x + side * scale, y + (4f + 74f * (1f - (1f - part) * (1f - part))) * scale, 5f + 8f * part, scale);
        }
        if (t < FIREBALL) { // o fogo: branco, amarelo, laranja, e vira fumaça
            float part = t / FIREBALL;
            float open = 1f - (1f - part) * (1f - part) * (1f - part);
            for (int i = 0; i < 18; i++) {
                double angle = FloraArt.unit(i, 2, 9) * Math.PI * 2d;
                float away = (6f + 24f * FloraArt.unit(i, 3, 9)) * open;
                float heat = part * 0.85f + 0.42f * (FloraArt.unit(i, 4, 9) - 0.35f);
                float fade = Math.min(1f, 3f * (1f - part));
                if (heat < 0.22f) {
                    fire(batch, 1f, 0.97f, 0.82f, fade, x, y, angle, away, part, i, scale);
                } else if (heat < 0.48f) {
                    fire(batch, 1f, 0.80f, 0.30f, fade, x, y, angle, away, part, i, scale);
                } else if (heat < 0.78f) {
                    fire(batch, 0.96f, 0.47f, 0.14f, fade, x, y, angle, away, part, i, scale);
                } else {
                    fire(batch, 0.40f, 0.24f, 0.22f, fade, x, y, angle, away, part, i, scale);
                }
            }
        }
        for (int i = 0; i < DEBRIS; i++) { // tábua, pedra e brasa: voam, batem e ficam
            double angle = FloraArt.unit(i, 7, 2) * Math.PI * 2d;
            float flight = FLYING * (0.55f + 0.45f * FloraArt.unit(i, 9, 2));
            float part = Math.min(1f, t / flight);
            float reach = (22f + 48f * FloraArt.unit(i, 3, 4)) * part;
            float high = (38f + 52f * FloraArt.unit(i, 4, 4)) * 4f * part * (1f - part);
            float atX = x + (float) Math.cos(angle) * reach * scale;
            float atY = y + ((float) Math.sin(angle) * reach * 0.62f + high) * scale;
            float fade = Math.min(1f, (SECONDS - t) / 1.5f);
            if (i % 5 == 4) {
                for (int back = 0; back < 4; back++) { // a brasa deixa um fio
                    float was = Math.max(0f, part - back * 0.05f);
                    float lift = (38f + 52f * FloraArt.unit(i, 4, 4)) * 4f * was * (1f - was);
                    paint(batch, 1f, 0.75f - 0.13f * back, 0.25f, fade * (part < 1f ? 1f - 0.22f * back : Math.max(0f, 1f - (t - flight))),
                            x + (float) Math.cos(angle) * reach / Math.max(0.01f, part) * was * scale,
                            y + ((float) Math.sin(angle) * reach / Math.max(0.01f, part) * was * 0.62f + lift) * scale, 1f, scale);
                }
            } else {
                batch.setColor(1f, 1f, 1f, fade);
                Sheet.Piece piece = bits[i % 4];
                if (part < 1f && (int) (t * 12f + i) % 2 == 0) {
                    piece = bits[(i % 4) ^ 3]; // tomba no ar
                }
                piece.draw(batch, (float) Math.floor(atX), (float) Math.floor(atY), scale);
            }
        }
    }

    private void fire(SpriteBatch batch, float r, float g, float b, float a, float x, float y,
                      double angle, float away, float part, int i, float scale) {
        paint(batch, r, g, b, a, x + (float) Math.cos(angle) * away * scale,
                y + ((float) Math.sin(angle) * away * 0.75f + 20f * part + 4f) * scale,
                6f + 8f * (1f - Math.abs(part - 0.35f)) * (0.6f + 0.4f * FloraArt.unit(i, 6, 3)) - 4f * part, scale);
    }

    /** Depois da batida, um fio de fumaça que afina com o tempo. */
    private void drawWisps(SpriteBatch batch, float x, float y, float scale, float now, float strength) {
        for (int i = 0; i < 7; i++) {
            float rise = (now * 0.22f + i / 7f) % 1f;
            float tone = 0.42f + 0.16f * rise;
            paint(batch, tone, tone, tone * 1.03f, 0.5f * strength * (1f - rise),
                    x + ((FloraArt.unit(i, 1, 6) - 0.5f) * 12f + rise * rise * 20f) * scale, y + rise * 46f * scale,
                    2f + 4f * rise, scale);
        }
    }

    /** Uma bola de fumaça ou fogo: o disco pronto mais perto do raio pedido, no pixel inteiro. */
    private void paint(SpriteBatch batch, float r, float g, float b, float a, float x, float y, float radius, float scale) {
        if (a <= 0.02f || radius < 0.5f) {
            return;
        }
        batch.setColor(r, g, b, Math.min(1f, a));
        discs[Math.max(0, Math.min(DISCS - 1, Math.round(radius) - 1))]
                .draw(batch, (float) Math.floor(x), (float) Math.floor(y), scale);
    }

    // ---------------------------------------------------------------- desenhos

    private static Drawing disc(int radius) {
        int size = 2 * radius - 1;
        Drawing d = new Drawing(size, size, radius - 1, radius - 1);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x - radius + 1;
                float dy = y - radius + 1;
                if (dx * dx + dy * dy < (radius - 0.4f) * (radius - 0.4f)) {
                    float light = (dx + 1.3f * dy) / radius; // a luz vem do alto, à esquerda
                    d.set(x, y, radius < 3 || light < -0.35f ? 0xFFFFFFFF : light < 0.55f ? 0xE4E0E2FF : 0xBEB6BEFF);
                }
            }
        }
        return d;
    }

    private static Drawing rock(int radius, int turn) {
        int size = 2 * radius + 3;
        Drawing d = new Drawing(size, size, radius + 1, radius + 1);
        double angle = turn * Math.PI / 2d;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x - radius - 1;
                float dy = y - radius - 1;
                int turnedX = (int) Math.round(dx * Math.cos(angle) + dy * Math.sin(angle)) + 20;
                int turnedY = (int) Math.round(dy * Math.cos(angle) - dx * Math.sin(angle)) + 20;
                float away = (float) Math.hypot(dx, dy) + (FloraArt.unit(turnedX / 3, turnedY / 3, 41) - 0.5f) * 0.3f * radius;
                if (away > radius) {
                    continue;
                }
                boolean front = dy - dx > 0.5f * radius; // a cara que corta o ar arde
                int color = front ? 0xFFD873FF : dy - dx > -0.1f * radius ? 0xF27A26FF : 0x4A3A3EFF;
                if (!front && FloraArt.unit(turnedX / 2, turnedY / 2, 43) > 0.70f) {
                    color = 0xB8431FFF;
                }
                d.set(x, y, away > radius - 1f ? front ? 0xFFF3C2FF : 0x1E1A26FF : color);
            }
        }
        return d;
    }

    /** Luz no chão: três faixas, com a beira de cada uma quebrada em xadrez. */
    private static Drawing glowDrawing(int halfWide, int halfTall) {
        Drawing d = new Drawing(2 * halfWide, 2 * halfTall, halfWide, halfTall);
        for (int y = 0; y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                float away = (float) Math.hypot((x + 0.5f - halfWide) / halfWide, (y + 0.5f - halfTall) / halfTall)
                        + ((x + y) % 2 == 0 ? 0.05f : 0f);
                if (away < 1f) {
                    d.set(x, y, 0xFFFFFF00 | (away < 0.38f ? 0xD0 : away < 0.68f ? 0x80 : 0x3C));
                }
            }
        }
        return d;
    }

    private static Drawing ovalDrawing(int halfWide, int halfTall) {
        Drawing d = new Drawing(2 * halfWide + 1, 2 * halfTall + 1, halfWide, halfTall);
        for (int y = 0; y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                if (Math.hypot((x - halfWide) / (halfWide + 0.3f), (y - halfTall) / (halfTall + 0.3f)) <= 1f) {
                    d.set(x, y, 0x17131FFF);
                }
            }
        }
        return d;
    }

    /** O queimado em volta, em raios: diz de onde veio a força. */
    private static Drawing scorchDrawing() {
        int halfWide = 44;
        int halfTall = 30;
        Drawing d = new Drawing(2 * halfWide, 2 * halfTall, halfWide, halfTall);
        for (int y = 0; y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                float dx = (x + 0.5f - halfWide) / halfWide;
                float dy = (y + 0.5f - halfTall) / halfTall;
                float away = (float) Math.hypot(dx, dy);
                int ray = (int) ((Math.atan2(dy, dx) + Math.PI) / (2d * Math.PI) * 26d);
                float reach = 0.52f + 0.46f * FloraArt.unit(ray, 12, 7);
                if (away < 0.50f || away < reach && (away < reach - 0.18f || (x + y) % 2 == 0)) {
                    d.set(x, y, away < 0.56f ? 0x3A2C2CF0 : 0x4A3834B0);
                }
            }
        }
        return d;
    }

    /** Vista de cima e de frente: a beira erguida atrás, a parede, o fundo. */
    private static Drawing craterDrawing(boolean lit) {
        int halfWide = 21;
        int halfTall = 14;
        Drawing d = new Drawing(2 * halfWide + 1, 2 * halfTall + 1, halfWide, halfTall);
        for (int y = 0; y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                float dx = (x - halfWide) / (float) halfWide;
                float dy = (y - halfTall) / (float) halfTall;
                float away = (float) Math.hypot(dx, dy) + (FloraArt.unit(x / 3, y / 2, 45) - 0.5f) * 0.10f;
                float deep = (float) Math.hypot(dx, dy - 0.10f);
                if (lit) {
                    boolean vein = FloraArt.unit(x / 2, y / 2, 47) > 0.66f;
                    if (deep < 0.24f || deep < 0.52f && vein) {
                        d.set(x, y, deep < 0.13f ? 0xFFF0B0FF : deep < 0.26f ? 0xFFB23EFF : 0xE8602AFF);
                    }
                } else if (away <= 1f) {
                    boolean back = dy < 0f;
                    d.set(x, y, away > 0.86f ? back ? 0x8C7664FF : 0xA98F76FF
                            : away > 0.74f ? back ? 0x6E5A50FF : 0xC4AB8CFF
                            : deep > 0.52f ? back ? 0x3E3034FF : 0x5E4A46FF
                            : deep > 0.30f ? 0x332830FF : 0x241C26FF);
                }
            }
        }
        return d;
    }

    private static Drawing bit(int width, int height, int dark, int light) {
        Drawing d = new Drawing(width, height, width / 2, height - 1);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                d.set(x, y, y == height - 1 ? dark : light);
            }
        }
        return d;
    }
}
