package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;

/**
 * O que se vê quando um poder cai no mapa: raio, chuva e o brilho de quem
 * acaba de ser criado.
 *
 * <p>Corre no tempo da pessoa, não no do mundo: aparece mesmo com o jogo
 * pausado. O raio não pisca a tela inteira, porque clarão grande faz mal a
 * quem tem epilepsia fotossensível.
 */
public final class EffectRenderer implements Disposable {

    /** Cada poder e quanto tempo ele fica na tela. */
    public enum Effect {
        LIGHTNING(0.7f),
        RAIN(2.6f),
        CREATION(0.6f),
        BIRTH(1.4f),
        /** O contorno de onde o dedo agiu. */
        MARK(0.6f),
        /** Terra, água ou folha que salta do que a pincelada mudou. */
        DUST(0.7f),
        /** A fumaça de quem morre. */
        PUFF(1.3f),
        HEALING(1.1f);

        private final float seconds;

        Effect(float seconds) {
            this.seconds = seconds;
        }
    }

    /** Quantos cabem ao mesmo tempo; o mais velho dá lugar ao novo. */
    private static final int MAX = 64;

    private static final int DROPS = 26;
    private static final Color DROP = new Color(0.55f, 0.80f, 1f, 0.9f);
    private static final Color SPARK = new Color(1f, 0.93f, 0.55f, 1f);
    private static final Color CURE = new Color(0.55f, 1f, 0.60f, 1f);
    private static final Color EMBER = new Color(1f, 0.55f, 0.20f, 1f);

    private static final String[] BOLT = {
            "......wy..",
            ".....wwy..",
            ".....wy...",
            "....wwy...",
            "....wy....",
            "...wwy....",
            "...wwwwwy.",
            "....wwwy..",
            ".....wwy..",
            ".....wy...",
            "....wwy...",
            "....wy....",
            "...wwy....",
            "...wwwwy..",
            "....wwwy..",
            ".....wwy..",
            ".....wy...",
            "....wwy...",
            "....wy....",
            "....wy....",
            "...wy.....",
            "...wy.....",
            "...y......",
            "...y......",
    };

    private final Particles particles = new Particles();
    private final Sheet dots = new Sheet();
    private final Sheet.Piece dot;
    private final Texture bolt;
    private final Texture pixel;
    private final TextureRegion cloud;
    private final float worldPixelHeight;

    private final Effect[] effects = new Effect[MAX];
    private final float[] xs = new float[MAX];
    private final float[] ys = new float[MAX];
    private final float[] ages = new float[MAX];
    private final int[] reaches = new int[MAX];
    private final Color[] colors = new Color[MAX];
    private int next;

    public EffectRenderer(Icons icons, float worldPixelHeight) {
        this.cloud = icons.cloud();
        this.worldPixelHeight = worldPixelHeight;
        Drawing one = new Drawing(1, 1, 0, 0);
        one.set(0, 0, 0xFFFFFFFF);
        dot = dots.add(one);
        dots.build();

        Pixmap drawing = new Pixmap(BOLT[0].length(), BOLT.length, Pixmap.Format.RGBA8888);
        drawing.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < BOLT.length; y++) {
            for (int x = 0; x < BOLT[y].length(); x++) {
                char letter = BOLT[y].charAt(x);
                drawing.drawPixel(x, y, letter == 'w' ? 0xFFFFF0FF : letter == 'y' ? 0xFFD84AFF : 0);
            }
        }
        bolt = new Texture(drawing);
        drawing.dispose();

        Pixmap dot = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        dot.setColor(Color.WHITE);
        dot.fill();
        pixel = new Texture(dot);
        dot.dispose();
    }

    Particles particles() {
        return particles;
    }

    /** O que voa: fica por cima de tudo. */
    public void renderParticles(SpriteBatch batch, View view, float delta) {
        particles.render(batch, view, dot, delta);
    }

    /** Começa um efeito no meio de um tile. */
    public void start(Effect effect, int tileX, int tileY) {
        start(effect, tileX, tileY, 0, SPARK);
    }

    /** @param reach quantos tiles do meio à beira de onde o poder pegou */
    public void start(Effect effect, int tileX, int tileY, int reach, Color color) {
        effects[next] = effect;
        reaches[next] = reach;
        colors[next] = color;
        xs[next] = (tileX + 0.5f) * TileMapping.TILE_SIZE;
        ys[next] = worldPixelHeight - (tileY + 0.5f) * TileMapping.TILE_SIZE;
        ages[next] = 0f;
        next = (next + 1) % MAX;
    }

    /**
     * @param minScale menor tamanho, em unidades de mundo, de um pixel do
     *                 desenho, como em {@link CreatureRenderer#render}
     */
    public void render(SpriteBatch batch, float minScale, float deltaSeconds) {
        float scale = Math.max(1f, minScale);
        for (int i = 0; i < MAX; i++) {
            if (effects[i] == null) {
                continue;
            }
            ages[i] += deltaSeconds;
            float progress = ages[i] / effects[i].seconds;
            if (progress >= 1f) {
                effects[i] = null;
                continue;
            }
            switch (effects[i]) {
                case LIGHTNING: drawLightning(batch, xs[i], ys[i], scale, progress); break;
                case RAIN:      drawRain(batch, xs[i], ys[i], progress); break;
                case HEALING:   drawCure(batch, xs[i], ys[i], scale, progress); break;
                case MARK:      drawMark(batch, xs[i], ys[i], scale, progress, reaches[i], colors[i]); break;
                case DUST:      drawDust(batch, xs[i], ys[i], scale, progress, reaches[i], colors[i]); break;
                case PUFF:      drawPuff(batch, xs[i], ys[i], scale, progress); break;
                case BIRTH:     drawBirth(batch, xs[i], ys[i], scale, progress); break;
                default:        drawSparks(batch, xs[i], ys[i], scale, progress, SPARK); break;
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void drawLightning(SpriteBatch batch, float x, float y, float scale, float progress) {
        // Aparece inteiro e apaga; não fica piscando.
        batch.setColor(1f, 1f, 1f, progress < 0.4f ? 1f : (1f - progress) / 0.6f);
        float size = 2f * scale;
        batch.draw(bolt, x - 3.5f * size, y, bolt.getWidth() * size, bolt.getHeight() * size);
        drawSparks(batch, x, y, scale, progress, EMBER);
    }

    /** Faíscas que saem do chão em volta e somem. */
    private void drawSparks(SpriteBatch batch, float x, float y, float scale, float progress, Color color) {
        batch.setColor(color.r, color.g, color.b, 1f - progress);
        float reach = (3f + 9f * progress) * scale;
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * i / 4d;
            float dx = Math.round(Math.cos(angle) * reach);
            float dy = Math.round(Math.sin(angle) * reach * 0.6f + progress * 6f * scale);
            batch.draw(pixel, x + dx - scale, y + dy - scale, 2f * scale, 2f * scale);
        }
    }

    /** Um anel que se abre até a beira de onde o poder pegou. */
    private void drawMark(SpriteBatch batch, float x, float y, float scale, float progress, int reach, Color color) {
        float radius = Math.max((reach + 0.5f) * TileMapping.TILE_SIZE, 6f * scale) * (0.7f + 0.3f * Math.min(1f, 2f * progress));
        int dots = Math.max(16, (int) (radius * 3f / scale));
        for (int pass = 0; pass < 2; pass++) {
            float dot = (pass == 0 ? 3f : 1.5f) * scale; // borda escura: o anel aparece na neve e no mar
            batch.setColor(pass == 0 ? 0f : color.r, pass == 0 ? 0f : color.g, pass == 0 ? 0f : color.b,
                    (pass == 0 ? 0.35f : 1f) * (1f - progress));
            for (int i = 0; i < dots; i++) {
                double angle = 2d * Math.PI * i / dots;
                batch.draw(pixel, x + (float) Math.cos(angle) * radius - dot / 2f,
                        y + (float) Math.sin(angle) * radius - dot / 2f, dot, dot);
            }
        }
    }

    /** Torrões que saltam da beira da pincelada e caem. */
    private void drawDust(SpriteBatch batch, float x, float y, float scale, float progress, int reach, Color color) {
        batch.setColor(color.r, color.g, color.b, Math.min(1f, 2f * (1f - progress)));
        float radius = (reach + 0.5f) * TileMapping.TILE_SIZE;
        int bits = 8 + 3 * reach;
        for (int i = 0; i < bits; i++) {
            double angle = 2d * Math.PI * i / bits;
            float out = radius * (0.6f + 0.5f * ((i * 0.618034f) % 1f)) + 6f * scale * progress;
            float jump = (10f + 8f * ((i * 0.414f) % 1f)) * scale * 4f * progress * (1f - progress);
            float bit = (1.5f + i % 2) * scale;
            batch.draw(pixel, x + (float) Math.cos(angle) * out - bit / 2f, y + (float) Math.sin(angle) * out + jump, bit, bit);
        }
    }

    /** Fumaça clara que sobe do lugar onde alguém morreu, sobre uma mancha escura no chão. */
    private void drawPuff(SpriteBatch batch, float x, float y, float scale, float progress) {
        float fade = Math.min(1f, 1.6f * (1f - progress));
        batch.setColor(0.10f, 0.05f, 0.08f, 0.55f * fade);
        batch.draw(pixel, x - 5f * scale, y - 1.5f * scale, 10f * scale, 3f * scale);
        for (int i = 0; i < 7; i++) {
            float side = ((i * 0.618034f) % 1f - 0.5f) * (8f + 8f * progress) * scale;
            float up = (3f + (i * 0.414f) % 1f * 7f + 20f * progress) * scale;
            float puff = (float) Math.ceil(4f - 3f * progress) * scale;
            float shade = i % 2 == 0 ? 0.95f : 0.78f;
            batch.setColor(shade, shade, shade, 0.7f * fade);
            float atX = (float) Math.floor(x + side - puff / 2f);
            float atY = (float) Math.floor(y + up);
            batch.draw(pixel, atX, atY, puff, puff); // em cruz, para a bolinha não ser um quadrado
            batch.draw(pixel, atX - scale, atY + scale, scale, Math.max(0f, puff - 2f * scale));
            batch.draw(pixel, atX + puff, atY + scale, scale, Math.max(0f, puff - 2f * scale));
        }
    }

    /** Um facho de luz desce onde alguém nasce e se fecha; as faíscas saem do pé dele. Não pisca. */
    private void drawBirth(SpriteBatch batch, float x, float y, float scale, float progress) {
        float light = Math.min(1f, 2f * (1f - progress));
        for (int i = 0; i < 3; i++) {
            float wide = (14f - 4f * i) * (1f - 0.7f * progress) * scale;
            batch.setColor(SPARK.r, SPARK.g, SPARK.b, 0.28f * light);
            batch.draw(pixel, x - wide / 2f, y - scale, wide, 70f * scale);
        }
        drawSparks(batch, x, y, 1.6f * scale, progress, SPARK);
    }

    /** Cruzes verdes que sobem de onde a cura alcança. */
    private void drawCure(SpriteBatch batch, float x, float y, float scale, float progress) {
        batch.setColor(CURE.r, CURE.g, CURE.b, Math.min(1f, 2f * (1f - progress)));
        for (int i = 0; i < 9; i++) {
            double angle = i * 2.4d;
            float away = (0.4f + (i * 0.618034f) % 1f * 2.4f) * TileMapping.TILE_SIZE;
            float cx = (float) Math.floor(x + Math.cos(angle) * away);
            float cy = (float) Math.floor(y + Math.sin(angle) * away + progress * 12f * scale);
            batch.draw(pixel, cx - 2f * scale, cy - scale / 2f, 5f * scale, 1.5f * scale);
            batch.draw(pixel, cx - scale / 4f, cy - 2.25f * scale, 1.5f * scale, 5f * scale);
        }
    }

    /** A nuvem e as gotas cobrem o mesmo tanto de chão que a chuva molha. */
    private void drawRain(SpriteBatch batch, float x, float y, float progress) {
        float fade = Math.min(1f, Math.min(progress, 1f - progress) * 6f);
        float wide = 9f * TileMapping.TILE_SIZE;
        float cloudBottom = y + 6f * TileMapping.TILE_SIZE;
        batch.setColor(DROP.r, DROP.g, DROP.b, DROP.a * fade);
        for (int i = 0; i < DROPS; i++) {
            float column = (i * 0.618034f) % 1f;
            float fall = (progress * 5f + i * 0.37f) % 1f;
            float ground = y - 4f * TileMapping.TILE_SIZE + ((i * 0.414f) % 1f) * 8f * TileMapping.TILE_SIZE;
            float dropY = cloudBottom + (ground - cloudBottom) * fall;
            batch.draw(pixel, (float) Math.floor(x + (column - 0.5f) * wide * 0.9f), dropY, 1f, 4f);
        }
        batch.setColor(1f, 1f, 1f, 0.92f * fade);
        batch.draw(cloud, x - wide / 2f, cloudBottom, wide, wide / 2f);
    }

    @Override
    public void dispose() {
        bolt.dispose();
        dots.dispose();
        pixel.dispose();
    }
}
