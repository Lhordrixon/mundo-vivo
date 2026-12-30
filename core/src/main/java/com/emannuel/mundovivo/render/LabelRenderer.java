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
