package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

import java.util.ArrayList;
import java.util.List;

/**
 * Uma folha só com casas, gente e plantas. Elas se alternam a cada linha do
 * mapa, e cada troca de folha seria uma ida a mais à placa de vídeo.
 */
final class Sheet implements Disposable {

    private static final int WIDTH = 1024;

    /** Um desenho já no lugar dele na folha. */
    static final class Piece {

        private final Drawing drawing;
        private TextureRegion region;

        private Piece(Drawing drawing) {
            this.drawing = drawing;
        }

        TextureRegion region() {
            return region;
        }

        /** Desenha com o pé em (x, y), em unidades de mundo. */
        void draw(SpriteBatch batch, float x, float y, float scale) {
            batch.draw(region, x - (drawing.footX + 0.5f) * scale,
                    y - (drawing.height - drawing.footY - 0.5f) * scale,
                    drawing.width * scale, drawing.height * scale);
        }

        /** O mesmo, virado para a esquerda. */
        void drawMirrored(SpriteBatch batch, float x, float y, float scale) {
            batch.draw(region, x + (drawing.footX + 0.5f) * scale,
                    y - (drawing.height - drawing.footY - 0.5f) * scale,
                    -drawing.width * scale, drawing.height * scale);
        }

        /** Sem as {@code sunk} linhas de baixo: o que a água ou a terra esconde. */
        void drawSunk(SpriteBatch batch, float x, float y, float scale, boolean left, int sunk) {
            int shown = drawing.footY + 1 - sunk;
            if (shown <= 0) {
                return;
            }
            shown = Math.min(shown, drawing.height);
            float side = left ? -scale : scale;
            batch.draw(region.getTexture(), x - (drawing.footX + 0.5f) * side, y, drawing.width * side, shown * scale,
                    region.getU(), region.getV() + shown / (float) region.getTexture().getHeight(), region.getU2(), region.getV());
        }

        private static final int BRICK = 3;

        /** Só a parte de baixo, do chão até {@code part} da altura: a obra que sobe. */
        void drawRising(SpriteBatch batch, float x, float y, float scale, float part) {
            // Em colunas desencontradas: um corte reto parecia defeito, e não parede por fazer.
            float left = x - (drawing.footX + 0.5f) * scale;
            float bottom = y - (drawing.height - drawing.footY - 0.5f) * scale;
            float texel = 1f / region.getTexture().getWidth();
            for (int column = 0; column < drawing.width; column += BRICK) {
                int wide = Math.min(BRICK, drawing.width - column);
                int uneven = part >= 1f ? 0 : (column / BRICK * 5 + 2) % 7 - 3;
                int shown = Math.min(drawing.height, Math.round(drawing.height * part) + uneven);
                if (shown > 0) {
                    batch.draw(region.getTexture(), left + column * scale, bottom, wide * scale, shown * scale,
                            region.getU() + column * texel, region.getV2(), region.getU() + (column + wide) * texel,
                            region.getV2() - shown / (float) region.getTexture().getHeight());
                }
            }
        }

        int height() {
            return drawing.height;
        }
    }

    private final List<Piece> pieces = new ArrayList<>();
    private Texture texture;

    Piece add(Drawing drawing) {
        Piece piece = new Piece(drawing);
        pieces.add(piece);
        return piece;
    }

    /** Arruma os desenhos em prateleiras e envia a folha. Depois disto não cabe mais nada. */
    void build() {
        int[] lefts = new int[pieces.size()];
        int[] tops = new int[pieces.size()];
        int x = 1;
        int y = 1;
        int shelf = 0;
        for (int i = 0; i < lefts.length; i++) {
            Drawing d = pieces.get(i).drawing;
            if (x + d.width + 1 > WIDTH) {
                x = 1;
                y += shelf + 2;
                shelf = 0;
            }
            lefts[i] = x;
            tops[i] = y;
            x += d.width + 2;
            shelf = Math.max(shelf, d.height);
        }
        Pixmap pixmap = new Pixmap(WIDTH, MathUtils.nextPowerOfTwo(y + shelf + 1), Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);
        for (int i = 0; i < lefts.length; i++) {
            Drawing d = pieces.get(i).drawing;
            for (int p = 0; p < d.pixels.length; p++) {
                pixmap.drawPixel(lefts[i] + p % d.width, tops[i] + p / d.width, d.pixels[p]);
            }
        }
        // De longe, a média das cores, como o terreno; de perto, pixels quadrados.
        texture = new Texture(pixmap, true);
        texture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Nearest);
        pixmap.dispose();
        for (int i = 0; i < lefts.length; i++) {
            Drawing d = pieces.get(i).drawing;
            pieces.get(i).region = new TextureRegion(texture, lefts[i], tops[i], d.width, d.height);
        }
    }

    @Override
    public void dispose() {
        texture.dispose();
    }
}
