package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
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

    /** Opaca: a borda é desenhada embaixo e apareceria através dela. */
    private static final Color BUTTON_FACE = new Color(0.10f, 0.12f, 0.17f, 1f);

    private static final Color BUTTON_EDGE = new Color(0.62f, 0.67f, 0.76f, 1f);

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

    float widthOf(String text) {
        layout.setText(font, text);
        return layout.width;
    }

    /** Placa com borda clara, do tamanho pedido, e o texto no meio. */
    void drawButton(SpriteBatch batch, String text, float left, float bottom,
                    float width, float height) {
        float edge = Math.max(1f, scale);
        batch.setColor(BUTTON_EDGE);
        batch.draw(pixel, left, bottom, width, height);
        batch.setColor(BUTTON_FACE);
        batch.draw(pixel, left + edge, bottom + edge, width - 2f * edge, height - 2f * edge);
        batch.setColor(Color.WHITE);
        layout.setText(font, text);
        font.draw(batch, layout, left + (width - layout.width) / 2f,
                bottom + (height + layout.height) / 2f);
    }

    /** Escreve o texto centralizado no ponto dado, em pixels, com Y para cima. */
    public void draw(SpriteBatch batch, String text, float centerX, float centerY) {
        draw(batch, text, null, centerX, centerY);
    }

    /** O mesmo, com uma faixa da cor dada embaixo da placa; nula, sem faixa. */
    public void draw(SpriteBatch batch, String text, Color stripe, float centerX, float centerY) {
        layout.setText(font, text);
        float padding = 6f * scale;
        float left = centerX - layout.width / 2f;

        batch.setColor(PLATE);
        batch.draw(pixel, left - padding, centerY - layout.height / 2f - padding,
                layout.width + 2f * padding, layout.height + 2f * padding);
        if (stripe != null) {
            batch.setColor(stripe);
            batch.draw(pixel, left - padding, centerY - layout.height / 2f - padding - 3f * scale,
                    layout.width + 2f * padding, 3f * scale);
        }
        batch.setColor(Color.WHITE);
        font.draw(batch, layout, left, centerY + layout.height / 2f);
    }

    @Override
    public void dispose() {
        font.dispose();
        pixel.dispose();
    }
}
