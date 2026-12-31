package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;

/**
 * Escreve textos curtos na tela, sempre sobre uma placa escura.
 *
 * <p>A placa não é enfeite: o texto cai em cima de neve, mar ou floresta, e
 * só com fundo próprio ele se lê em qualquer bioma.
 *
 * <p>Usa a fonte que já vem no libGDX, que tem os acentos do português.
 * Trabalha em pixels de tela, não em unidades de mundo: quem chama põe a
 * projeção de tela no batch antes.
 */
public final class LabelRenderer implements Disposable {

    private static final Color PLATE = new Color(0.05f, 0.06f, 0.09f, 0.85f);

    /** Uma tábua de madeira: contorno, borda na luz, borda na sombra e miolo; a acesa tem borda de ouro. */
    private static final Color INK = new Color(Palette.INK);
    private static final Color[] WOOD = {new Color(Palette.SAND_1), new Color(Palette.EARTH_2), new Color(Palette.EARTH_1)};
    private static final Color[] GOLD = {new Color(Palette.FIRE_3), new Color(Palette.FIRE_1), new Color(Palette.EARTH_2)};

    /** Metade da maior placa, com folga, na tela de referência. */
    private static final float WIDEST_LABEL = 320f;

    /** O lado de um pixel de bandeira ao lado de um nome, na tela de referência. */
    private static final float FLAG_PIXEL = 1.6f;

    /** Altura de tela que corresponde à fonte no tamanho original. */
    private static final float REFERENCE_HEIGHT = 480f;

    private final BitmapFont font = new BitmapFont();
    private final GlyphLayout layout = new GlyphLayout();
    private final Texture pixel;
    private float scale = 1f;

    public LabelRenderer() {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.drawPixel(0, 0, 0xFFFFFFFF);
        this.pixel = new Texture(pixmap);
        pixmap.dispose();

        font.setUseIntegerPositions(true);
        font.getRegion().getTexture().setFilter(
                Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
    }

    /** A letra acompanha a altura da tela, para ter o mesmo tamanho na mão. */
    public void resize(int screenHeight) {
        scale = Math.max(1f, screenHeight / REFERENCE_HEIGHT);
        font.getData().setScale(scale);
    }

    /** Uma medida pensada para a tela de referência, na escala desta tela. */
    float scaled(float size) {
        return size * scale;
    }

    /** Altura de uma linha de texto com a sua placa. */
    public float lineHeight() {
        return font.getLineHeight() + scaled(12f);
    }

    /** Largura do texto com a letra reduzida ou aumentada {@code size} vezes. */
    float widthOf(String text, float size) {
        font.getData().setScale(scale * size);
        layout.setText(font, text);
        font.getData().setScale(scale);
        return layout.width;
    }

    /** Altura de uma letra maiúscula nesse tamanho. */
    float capHeight(float size) {
        return font.getCapHeight() * size;
    }

    /** Fundo de um botão: tábua com os cantos cortados; a acesa tem moldura de ouro, e mais grossa. */
    void drawPlate(SpriteBatch batch, float left, float bottom, float width, float height, boolean on) {
        float p = Math.max(1f, Math.round(scale * 1.2f));
        float edge = on ? 2f * p : p;
        Color[] tones = on ? GOLD : WOOD;
        batch.setColor(INK);
        batch.draw(pixel, left + p, bottom, width - 2f * p, height);
        batch.draw(pixel, left, bottom + p, width, height - 2f * p);
        batch.setColor(tones[1]);
        batch.draw(pixel, left + p, bottom + p, width - 2f * p, height - 2f * p);
        batch.setColor(tones[0]);
        batch.draw(pixel, left + p, bottom + height - p - edge, width - 2f * p, edge);
        batch.draw(pixel, left + p, bottom + p + edge, edge, height - 2f * p - edge);
        batch.setColor(tones[2]);
        batch.draw(pixel, left + p + edge, bottom + p + edge, width - 2f * (p + edge), height - 2f * (p + edge));
        batch.setColor(Color.WHITE);
    }

    /** Texto centralizado, sem placa: só sobre um fundo que já é escuro. */
    void drawPlain(SpriteBatch batch, String text, float size, float centerX, float top) {
        font.getData().setScale(scale * size);
        layout.setText(font, text);
        font.draw(batch, layout, Math.round(centerX - layout.width / 2f), Math.round(top));
        font.getData().setScale(scale);
    }

    /** Texto centralizado, sem placa, numa cor e com a sombra dura de quem é talhado. */
    void drawTitle(SpriteBatch batch, String text, Color color, float size, float centerX, float top) {
        float width = widthOf(text, size);
        float drop = Math.max(1f, Math.round(scale * size));
        drawLeft(batch, text, INK, size, centerX - width / 2f + drop, top - drop);
        drawLeft(batch, text, color, size, centerX - width / 2f, top);
    }

    /** Uma linha a partir da esquerda, sem placa. */
    void drawLeft(SpriteBatch batch, String text, Color color, float size, float left, float top) {
        font.getData().setScale(scale * size);
        layout.setText(font, text, color, 0f, Align.left, false);
        font.draw(batch, layout, Math.round(left), Math.round(top));
        font.getData().setScale(scale);
    }

    /** Altura que o texto ocupa quebrado em linhas dessa largura. */
    float heightOf(String text, float size, float width) {
        font.getData().setScale(scale * size);
        layout.setText(font, text, Color.WHITE, width, Align.left, true);
        font.getData().setScale(scale);
        return layout.height;
    }

    /** Texto em várias linhas, da esquerda, sem placa. */
    void drawWrapped(SpriteBatch batch, String text, Color color, float size,
                     float left, float top, float width) {
        font.getData().setScale(scale * size);
        layout.setText(font, text, color, width, Align.left, true);
        font.draw(batch, layout, left, top);
        font.getData().setScale(scale);
    }

    /** Um retângulo de uma cor só. */
    void fill(SpriteBatch batch, Color color, float left, float bottom, float width, float height) {
        batch.setColor(color);
        batch.draw(pixel, left, bottom, width, height);
        batch.setColor(Color.WHITE);
    }

    /** Escreve o texto centralizado no ponto dado, em pixels, com Y para cima. */
    public void draw(SpriteBatch batch, String text, float centerX, float centerY) {
        draw(batch, text, null, centerX, centerY);
    }

    /** O mesmo, com uma faixa da cor dada embaixo da placa; nula, sem faixa. */
    public void draw(SpriteBatch batch, String text, Color stripe, float centerX, float centerY) {
        drawScaled(batch, text, stripe, null, 0, centerX, centerY, scale);
    }

    /** O nome de um reino, com a bandeira dele à esquerda. */
    void drawWithFlag(SpriteBatch batch, String text, Color stripe, Flags flags, int faction,
                      float centerX, float centerY) {
        drawScaled(batch, text, stripe, flags, faction, centerX, centerY, scale);
    }

    /** O mesmo, com letra menor: nome de vila não disputa com o do reino. */
    void drawSmall(SpriteBatch batch, String text, Color stripe, float centerX, float centerY) {
        font.getData().setScale(scale * 0.75f);
        drawScaled(batch, text, stripe, null, 0, centerX, centerY, scale * 0.6f);
        font.getData().setScale(scale);
    }

    private void drawScaled(SpriteBatch batch, String text, Color stripe, Flags flags, int faction,
                            float centerX, float centerY, float scale) {
        // Nome de lugar fora da tela: nem a placa mais larga chegaria até ela.
        float margin = scaled(WIDEST_LABEL);
        if (centerX < -margin || centerX > Gdx.graphics.getWidth() + margin
                || centerY < -margin || centerY > Gdx.graphics.getHeight() + margin) {
            return;
        }
        layout.setText(font, text);
        float padding = 6f * scale;
        float pixelSize = Math.max(1f, Math.round(FLAG_PIXEL * scale));
        float flagRoom = flags == null ? 0f : Flags.WIDTH * pixelSize + padding;
        float width = layout.width + flagRoom;
        float left = centerX - width / 2f;

        batch.setColor(PLATE);
        batch.draw(pixel, left - padding, centerY - layout.height / 2f - padding,
                width + 2f * padding, layout.height + 2f * padding);
        if (stripe != null) {
            batch.setColor(stripe);
            batch.draw(pixel, left - padding, centerY - layout.height / 2f - padding - 3f * scale,
                    width + 2f * padding, 3f * scale);
        }
        batch.setColor(Color.WHITE);
        if (flags != null) {
            flags.draw(batch, faction, Math.round(left), Math.round(centerY - Flags.HEIGHT * pixelSize / 2f), pixelSize);
        }
        font.draw(batch, layout, left + flagRoom, centerY + layout.height / 2f);
    }

    @Override
    public void dispose() {
        font.dispose();
        pixel.dispose();
    }
}
