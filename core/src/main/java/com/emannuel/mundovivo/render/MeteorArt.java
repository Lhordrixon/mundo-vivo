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
    private static final float FIREBALL = 2.1f;
    private static final float WAVE = 1.3f;
    private static final float FLYING = 1.1f;

    /** A cratera fica isto, no tempo do mundo, e some enquanto o chão volta. */
    private static final float CRATER_STAYS = 30f;
    private static final float CRATER_FADES = 110f;
    private static final float CRATER_SMOKES = 45f;

    private static final int MOST = 6;
    private static final int DISCS = 20;
    private static final int TURNS = 4;
    private static final int DEBRIS = 30;

    /** De onde ele vem, em unidades de mundo, e como: devagar no céu, depressa no fim. */
    private static final float FROM_X = 190f;
    private static final float FROM_Y = 265f;

    private final Sheet.Piece[] discs = new Sheet.Piece[DISCS];
    /** Os mesmos discos, sem luz nem sombra: as camadas da explosão. */
    private final Sheet.Piece[] flats = new Sheet.Piece[DISCS];
    private final Sheet.Piece ring;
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
            flats[r] = sheet.add(flatDrawing(r + 1));
        }
        for (int i = 0; i < rocks.length; i++) {
            rocks[i] = sheet.add(rock(4 + 2 * (i / TURNS), i % TURNS));
        }
        glow = sheet.add(glowDrawing(52, 34));
        shadow = sheet.add(ovalDrawing(13, 6));
        ring = sheet.add(ringDrawing(40, 28));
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
        batch.setColor(1f, 1f, 1f, 0.45f + 0.40f * near);
        shadow.draw(batch, x, y, near < 0.25f ? 0.5f : near < 0.6f ? 1f : 1.5f);
    }

    /** O anel diz onde, inteiro e por cima das casas, desde o primeiro instante; fecha um pouco a cada batida do relógio. */
    void renderTarget(SpriteBatch batch, float x, float y, float secondsLeft) {
        float near = 1f - Math.max(0f, secondsLeft) / Forces.FALL_SECONDS;
        boolean late = secondsLeft < 1.2f;
        batch.setColor(1f, late ? 0.50f : 0.84f, late ? 0.30f : 0.42f, Math.min(1f, 6f * near));
        ring.draw(batch, x, y, 1f);
        batch.setColor(1f, 1f, 1f, 1f);
    }

    /** A luz que o meteoro faz no escuro. Chamar depois da noite, somando luz. */
    void renderLight(SpriteBatch batch, View view, float now, float darkness) {
        for (int i = 0; i < MOST; i++) {
            if (!view.shows(hitX[i], hitY[i], 90f)) {
                continue;
            }
            float hot = Math.max(0f, 1f - (now - hitAt[i]) / 30f);
            float flash = Math.max(0f, 1f - age[i] / FIREBALL);
            if (now >= hitAt[i] && Math.max(hot, flash) > 0f) {
                batch.setColor(1f, 0.60f, 0.26f, darkness * Math.min(0.9f, 0.45f * hot + 0.7f * flash));
                glow.draw(batch, hitX[i], hitY[i] + 4f, flash > 0.3f ? 2f : 1f);
            }
        }
    }

    void renderFallLight(SpriteBatch batch, float x, float y, float secondsLeft, float scale, float darkness) {
        float far = Math.max(0f, secondsLeft) / Forces.FALL_SECONDS;
        batch.setColor(1f, 0.70f, 0.34f, darkness * (0.35f + 0.45f * (1f - far)));
        glow.draw(batch, x, y, 1f);
        glow.draw(batch, x + FROM_X * path(far) * scale, y + FROM_Y * path(far) * scale, scale);
    }

    // ------------------------------------------------------------------- céu

    /** Onde a pedra está quando falta esta parte da queda. */
    private static float path(float far) {
        return far * (0.72f + 0.28f * far);
    }

    void renderFall(SpriteBatch batch, float x, float y, float secondsLeft, float scale, float seconds) {
        float far = Math.max(0f, secondsLeft) / Forces.FALL_SECONDS;
        for (int layer = 0; layer < 3; layer++) {
            for (int i = 26; i >= 1; i--) {
                float then = far + i * 0.016f;
                float old = i / 26f;
                float shake = (FloraArt.unit(i, (int) (seconds * 12f), 3) - 0.5f) * (1f + 5f * old);
                float atX = x + (FROM_X * path(then) + shake) * scale;
                float atY = y + (FROM_Y * path(then) + shake) * scale;
                float size = i > 9 ? 7f * (1f - old) + 1f : 8f - 0.3f * i;
                if (layer == 0) {
                    flat(batch, 0x1E1A26, atX, atY, size + 1f, scale);
                } else if (layer == 1) {
                    flat(batch, i > 16 ? 0x4A3F48 : i > 9 ? 0x6B5A60 : i > 5 ? 0xC9471F : 0xF27A26, atX, atY, size, scale);
                } else if (i <= 9) {
                    flat(batch, i > 5 ? 0xF27A26 : i > 2 ? 0xFFC94A : 0xFFF3C2, atX, atY, 0.6f * size, scale);
                }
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
        if (t < WAVE) { // o pó que corre rente ao chão: bolinhas que encolhem, e não um véu
            float part = t / WAVE;
            float reach = (12f + 74f * (1f - (1f - part) * (1f - part))) * scale;
            for (int layer = 0; layer < 2; layer++) {
                for (int i = 0; i < 30; i++) {
                    double angle = i * Math.PI / 15d;
                    float uneven = 0.88f + 0.24f * FloraArt.unit(i, 5, 5);
                    float size = (2f + 4f * FloraArt.unit(i, 6, 6)) * (1f - part);
                    flat(batch, layer == 0 ? 0x7D6650 : i % 3 == 0 ? 0xE6D2AC : 0xCDB48A,
                            x + (float) Math.cos(angle) * reach * uneven, y + (float) Math.sin(angle) * reach * 0.62f * uneven + 2f,
                            layer == 0 ? size + 1f : size, scale);
                }
            }
        }
        for (int layer = 0; layer < 3; layer++) {
            for (int i = 0; i < 24; i++) { // a fumaça que sobe da cratera: grossa no começo, um fio só no fim
                float part = (t - 0.35f - i * 0.24f) / (3f + 1.2f * FloraArt.unit(i, 8, 1));
                if (part <= 0f || part >= 1f) {
                    continue;
                }
                float side = (FloraArt.unit(i, 1, 1) - 0.5f) * (18f - 0.7f * i) + part * part * 22f;
                float high = 6f + 66f * (1f - (1f - part) * (1f - part));
                float size = (11f - 0.26f * i) * Math.min(1f, 4f * part) * (1f - part * part);
                cloud(batch, layer, part < 0.25f ? 0x5A3A38 : 0x4E4650, part < 0.25f ? 0x8A4A36 : 0x6F6570, x + side * scale, y + high * scale, size, scale);
            }
        }
        if (t < FIREBALL) { // o fogo, em camadas: fio escuro, laranja, amarelo, branco; depois esfria e vira fumaça
            float part = t / FIREBALL;
            // Já nasce grande: pequena, deixava ver as ruínas antes do golpe que as fez.
            float open = 1f - 0.45f * (float) Math.pow(1f - Math.min(1f, t / 0.45f), 3);
            for (int layer = 0; layer < 4; layer++) {
                for (int i = 0; i < 17; i++) {
                    double angle = i * 2.39996d;
                    float away = (3f + 27f * (float) Math.sqrt(i / 17f)) * open;
                    float born = Math.min(1f, 0.85f + t / 0.16f);
                    float dies = part < 0.5f ? 1f : Math.max(0f, 1f - (part - 0.5f) * 2f * (0.85f + 1.3f * i / 17f));
                    float size = (13f - 6f * i / 17f + 3f * FloraArt.unit(i, 4, 9)) * born * dies;
                    float heat = 1f - 1.15f * part - 0.28f * FloraArt.unit(i, 2, 9);
                    float atX = x + (float) Math.cos(angle) * away * scale;
                    float atY = y + ((float) Math.sin(angle) * away * 0.72f + 6f + 22f * part) * scale;
                    if (layer == 0) {
                        flat(batch, 0x1E1A26, atX, atY, size + 1f, scale);
                    } else if (layer == 1) {
                        flat(batch, heat > 0.5f ? 0xF27A26 : heat > 0.22f ? 0xB8381C : 0x4A3A42, atX, atY, size, scale);
                    } else {
                        // Por dentro, uma massa só: o amarelo no meio do laranja, e o branco no meio do amarelo.
                        float core = 1f - 1.25f * part;
                        float inner = layer == 2 ? 0.74f : 0.46f;
                        if (i < (layer == 2 ? 14 : 9) && core > (layer == 2 ? 0.05f : 0.34f)) {
                            flat(batch, layer == 3 ? 0xFFF8DC : core > 0.28f ? 0xFFC94A : 0xFF9A3A,
                                    x + (atX - x) * inner, y + (atY - y) * (inner + 0.16f), (layer == 2 ? 0.78f : 0.60f) * size, scale);
                        }
                    }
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

    /** Um disco liso de uma cor: camada sobre camada, o que se sobrepõe vira uma forma só, com um fio em volta. */
    private void flat(SpriteBatch batch, int rgb, float x, float y, float radius, float scale) {
        if (radius < 0.8f) {
            return;
        }
        batch.setColor((rgb >> 16) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1f);
        flats[Math.max(0, Math.min(DISCS - 1, Math.round(radius) - 1))].draw(batch, (float) Math.floor(x), (float) Math.floor(y), scale);
    }

    /** Uma bola de fumaça, numa das três camadas: o fio, o corpo e a luz do alto. */
    private void cloud(SpriteBatch batch, int layer, int body, int light, float x, float y, float size, float scale) {
        if (size < 4f) { // fiapo redondo sozinho no céu parece bala de canhão
            return;
        }
        if (layer == 0) {
            flat(batch, 0x241E28, x, y, size + 1f, scale);
        } else if (layer == 1) {
            flat(batch, body, x, y, size, scale);
        } else {
            flat(batch, light, x - 0.2f * size * scale, y + 0.25f * size * scale, 0.6f * size, scale);
        }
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

    static Drawing disc(int radius) {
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

    private static Drawing flatDrawing(int radius) {
        int size = 2 * radius - 1;
        Drawing d = new Drawing(size, size, radius - 1, radius - 1);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (Math.hypot(x - radius + 1, y - radius + 1) < radius - 0.4f) {
                    d.set(x, y, 0xFFFFFFFF);
                }
            }
        }
        return d;
    }

    /** O alvo: um anel em oito pedaços, com um fio escuro por fora para se ver em qualquer chão. */
    private static Drawing ringDrawing(int halfWide, int halfTall) {
        Drawing d = new Drawing(2 * halfWide + 3, 2 * halfTall + 3, halfWide + 1, halfTall + 1);
        for (int y = 0; y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                float dx = x - halfWide - 1f;
                float dy = y - halfTall - 1f;
                double angle = Math.atan2(dy / halfTall, dx / halfWide) / Math.PI * 4d + 8.5d;
                float off = ((float) Math.hypot(dx / halfWide, dy / halfTall) - 1f) * halfTall;
                if (angle - Math.floor(angle) < 0.22d || Math.abs(off) > 1.5f) {
                    continue;
                }
                d.set(x, y, off > 0.6f ? 0x2A1E26FF : 0xFFFFFFFF);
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
                if (away < 0.50f || away < reach) { // a fuligem clareia em degraus, sem xadrez
                    d.set(x, y, away < 0.56f ? 0x3A2C2CF0 : away < reach - 0.18f ? 0x4A3834A0 : 0x4A383458);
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
                    // A luz vira aos poucos, do fundo sombreado à beira da frente, sem corte no meio.
                    float front = Math.round((dy * 0.9f + 0.5f + (FloraArt.unit(x / 2, y, 46) - 0.5f) * 0.16f) * 4f) / 4f;
                    d.set(x, y, away > 0.86f ? between(0x8C7664, 0xA98F76, front)
                            : away > 0.74f ? between(0x6E5A50, 0xC4AB8C, front)
                            : deep > 0.52f ? between(0x3E3034, 0x5E4A46, front)
                            : deep > 0.30f ? 0x46363AFF : 0x3A2C30FF);
                }
            }
        }
        return d;
    }

    private static int between(int from, int to, float part) {
        float t = Math.max(0f, Math.min(1f, part));
        int mixed = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 255;
            mixed |= Math.round(a + ((to >> shift & 255) - a) * t) << shift;
        }
        return mixed << 8 | 0xFF;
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
