package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.OrthographicCamera;

/** O pedaço do mundo que a câmera mostra: o que está fora não precisa ser desenhado. */
public final class View {

    private float left;
    private float right;
    private float bottom;
    private float top;

    /** Chamar uma vez por quadro, depois de mover a câmera. */
    public View look(OrthographicCamera camera) {
        float halfWidth = camera.viewportWidth * camera.zoom * 0.5f;
        float halfHeight = camera.viewportHeight * camera.zoom * 0.5f;
        left = camera.position.x - halfWidth;
        right = camera.position.x + halfWidth;
        bottom = camera.position.y - halfHeight;
        top = camera.position.y + halfHeight;
        return this;
    }

    float left() {
        return left;
    }

    float right() {
        return right;
    }

    float bottom() {
        return bottom;
    }

    float top() {
        return top;
    }

    /** A primeira e a última coluna de tiles à vista; podem cair fora do mapa. */
    int firstColumn() {
        return TileMapping.tileX(left) - 1;
    }

    int lastColumn() {
        return TileMapping.tileX(right) + 1;
    }

    /** Algum pedaço do retângulo está na tela? */
    /** Quantas unidades de mundo cabem na altura da tela. */
    float height() {
        return top - bottom;
    }

    boolean touches(float x, float y, float width, float height) {
        return x < right && x + width > left && y < top && y + height > bottom;
    }

    /** O ponto está na tela, ou a menos de {@code margin} dela? Tudo em unidades de mundo. */
    public boolean shows(float x, float y, float margin) {
        return x >= left - margin && x <= right + margin && y >= bottom - margin && y <= top + margin;
    }
}
