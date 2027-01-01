package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;

/**
 * Câmera navegável por toque: arrastar move; com dois dedos, move e
 * aproxima. Com um poder de arrastar na mão ({@link #onDrag}), um dedo
 * trabalha no mapa e só os dois dedos movem a câmera.
 *
 * <p>Implementa dois contratos de entrada de uma vez. {@code GestureListener}
 * cobre o celular (arraste, pinça, toque longo); {@code InputAdapter} cobre
 * a roda do mouse no desktop, que o detector de gestos não enxerga. O jogo
 * registra a mesma instância nos dois lugares através de um
 * {@code InputMultiplexer}.
 *
 * <p>O zoom máximo não é uma constante: ele é recalculado a cada
 * {@link #resize(int, int)} para caber exatamente o mundo inteiro na tela,
 * o que evita o mapa "flutuando" cercado de vazio em telas largas.
 */
public final class CameraController extends InputAdapter implements GestureDetector.GestureListener {

    /** Zoom mínimo: quanto menor, mais perto. Aqui um pixel do desenho tem 8 da tela. */
    private static final float MIN_ZOOM = 0.125f;

    /** Quanto do caminho até a escala inteira se anda por quadro. */
    private static final float SETTLE = 0.3f;

    /** Folga além do mundo: deixa ver o mar em volta dele. */
    private static final float MAX_ZOOM_MARGIN = 1.1f;

    private static final float SCROLL_STEP = 0.12f;

    private final OrthographicCamera camera;
    private final float worldWidth;
    private final float worldHeight;

    /** Chamado no toque longo. Opcional — pode ser {@code null}. */
    private Runnable onLongPress;

    /** Chamado no toque simples, com a coordenada tocada. Opcional. */
    private TapListener onTap;

    /** Fica com o arraste de um dedo quando quer. Opcional. */
    private DragListener onDrag;

    /** Onde o dedo desceu, para saber de onde o arraste começou. */
    private float downX;
    private float downY;

    /**
     * Houve pinça neste toque. Ao levantar um dos dois dedos, o que sobra
     * vira arraste: ele não pode pintar o mapa sem querer.
     */
    private boolean pinched;
    private float middleX;
    private float middleY;

    private float maxZoom = 1f;
    private float zoomAtGestureStart = 1f;

    public CameraController(OrthographicCamera camera, float worldWidth, float worldHeight) {
        this.camera = camera;
        this.worldWidth = worldWidth;
        this.worldHeight = worldHeight;
        this.camera.position.set(worldWidth / 2f, worldHeight / 2f, 0f);
    }

    public void onLongPress(Runnable action) {
        this.onLongPress = action;
    }

    /**
     * Registra quem recebe o toque simples.
     *
     * <p>A coordenada sai daqui como veio do detector de gestos, em
     * pixels de tela. Esta classe move câmera e não sabe o que existe no
     * mundo — traduzir toque em alvo é trabalho de quem tem a câmera e a
     * simulação na mão, não dela.
     */
    public void onTap(TapListener action) {
        this.onTap = action;
    }

    /** Quem recebe o arraste de um dedo antes da câmera. */
    public interface DragListener {
        /**
         * @param startX onde o dedo tocou a tela, em pixels
         * @return {@code true} se ficou com o arraste: a câmera não anda
         */
        boolean onDrag(float startX, float startY, float fromX, float fromY, float toX, float toY);
    }

    public void onDrag(DragListener action) {
        this.onDrag = action;
    }

    public OrthographicCamera camera() {
        return camera;
    }

    /** Reajusta o enquadramento. Chamar de {@code ApplicationListener.resize}. */
    public void resize(int screenWidth, int screenHeight) {
        camera.viewportWidth = screenWidth;
        camera.viewportHeight = screenHeight;

        maxZoom = Math.max(worldWidth / screenWidth, worldHeight / screenHeight) * MAX_ZOOM_MARGIN;
        if (maxZoom < MIN_ZOOM) {
            maxZoom = MIN_ZOOM;
        }
        camera.zoom = MathUtils.clamp(camera.zoom, MIN_ZOOM, maxZoom);

        clampPosition();
        camera.update();
    }

    private float lifted;

    /**
     * A barra de baixo abriu: o mundo sobe o que ela tapa, e desce quando ela
     * fecha. Chamar a cada quadro, antes de {@link #update}.
     *
     * @param pixels quanto do pé da tela está coberto, ou 0
     */
    public void makeRoom(float pixels) {
        float step = (pixels - lifted) * SETTLE;
        if (Math.abs(pixels - lifted) < 1f) {
            step = pixels - lifted;
        }
        lifted += step;
        camera.position.y -= step * camera.zoom * camera.viewportHeight / Gdx.graphics.getHeight();
    }

    /** Aplica os limites e atualiza a matriz. Chamar uma vez por frame. */
    public void update() {
        if (settledZoom > 0f) {
            float left = settledZoom - camera.zoom;
            camera.zoom = Math.abs(left) < 0.002f * settledZoom ? settledZoom : camera.zoom + left * SETTLE;
            settledZoom = camera.zoom == settledZoom ? 0f : settledZoom;
        }
        clampPosition();
        camera.update();
    }

    /** Enche a tela de mundo, sem sobra nas bordas. Dá para afastar mais. */
    public void fillScreen() {
        camera.zoom = MathUtils.clamp(
                Math.min(worldWidth / camera.viewportWidth, worldHeight / camera.viewportHeight),
                MIN_ZOOM, maxZoom);
        camera.position.set(worldWidth / 2f, worldHeight / 2f, 0f);
        update();
    }

    /** O zoom que a câmera está procurando, ou zero. */
    private float settledZoom;

    /**
     * O zoom mais perto deste em que cada pixel do desenho ocupa um número
     * inteiro de pixels da tela. De longe, onde um pixel do desenho é menor
     * que um da tela, não há escala inteira: fica como está.
     */
    static float whole(float zoom) {
        return zoom > 0.75f ? zoom : 1f / Math.round(1f / zoom);
    }

    /** Chega perto de um ponto do mundo, com tantos pixels dele de altura na tela. */
    public void closeUp(float x, float y, float height) {
        settledZoom = 0f;
        camera.zoom = MathUtils.clamp(whole(height / camera.viewportHeight), MIN_ZOOM, maxZoom);
        camera.position.set(x, y, 0f);
        clampPosition();
    }

    /**
     * Impede que a câmera saia do mundo. Quando o mundo é menor que a
     * viewport em um eixo, ele é centralizado nesse eixo em vez de grudar
     * em uma das bordas.
     */
    private void clampPosition() {
        float halfWidth = camera.viewportWidth * camera.zoom * 0.5f;
        float halfHeight = camera.viewportHeight * camera.zoom * 0.5f;

        if (halfWidth * 2f >= worldWidth) {
            camera.position.x = worldWidth / 2f;
        } else {
            camera.position.x = MathUtils.clamp(camera.position.x, halfWidth, worldWidth - halfWidth);
        }

        if (halfHeight * 2f >= worldHeight) {
            camera.position.y = worldHeight / 2f;
        } else {
            camera.position.y = MathUtils.clamp(camera.position.y, halfHeight, worldHeight - halfHeight);
        }
    }

    // ---------------------------------------------------------- GestureListener

    @Override
    public boolean touchDown(float x, float y, int pointer, int button) {
        zoomAtGestureStart = camera.zoom;
        settledZoom = 0f;
        if (pointer == 0) {
            downX = x;
            downY = y;
        }
        pinched = false;
        return false;
    }

    @Override
    public boolean pan(float x, float y, float deltaX, float deltaY) {
        if (!pinched && onDrag != null
                && onDrag.onDrag(downX, downY, x - deltaX, y - deltaY, x, y)) {
            return true;
        }
        moveBy(deltaX, deltaY);
        clampPosition();
        return true;
    }

    /** O dedo empurra o mundo: a câmera anda no sentido contrário a ele. */
    private void moveBy(float deltaX, float deltaY) {
        camera.position.x -= deltaX * camera.zoom;
        camera.position.y += deltaY * camera.zoom;
    }

    /** Já resolvido em {@link #pinch}, que sabe também onde os dedos estão. */
    @Override
    public boolean zoom(float initialDistance, float distance) {
        return false;
    }

    /** O ponto do mapa entre os dois dedos fica entre eles. */
    @Override
    public boolean pinch(Vector2 initialPointer1, Vector2 initialPointer2,
                         Vector2 pointer1, Vector2 pointer2) {
        float x = (pointer1.x + pointer2.x) / 2f;
        float y = (pointer1.y + pointer2.y) / 2f;
        if (pinched) {
            moveBy(x - middleX, y - middleY);
        }
        pinched = true;
        middleX = x;
        middleY = y;

        float distance = pointer1.dst(pointer2);
        if (distance > 0f) {
            float before = camera.zoom;
            camera.zoom = MathUtils.clamp(
                    zoomAtGestureStart * (initialPointer1.dst(initialPointer2) / distance),
                    MIN_ZOOM, maxZoom);
            camera.position.x += (x - camera.viewportWidth / 2f) * (before - camera.zoom);
            camera.position.y -= (y - camera.viewportHeight / 2f) * (before - camera.zoom);
        }
        clampPosition();
        return true;
    }

    @Override
    public boolean longPress(float x, float y) {
        if (onLongPress != null) {
            onLongPress.run();
            return true;
        }
        return false;
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (onTap != null) {
            onTap.onTap(x, y);
            return true;
        }
        return false;
    }

    @Override
    public boolean fling(float velocityX, float velocityY, int button) {
        return false;
    }

    @Override
    public boolean panStop(float x, float y, int pointer, int button) {
        return false;
    }

    @Override
    public void pinchStop() {
        settledZoom = whole(camera.zoom);
    }

    // ------------------------------------------------------------ InputAdapter

    @Override
    public boolean scrolled(float amountX, float amountY) {
        float next = camera.zoom * (1f + amountY * SCROLL_STEP);
        if (next < 0.75f) { // de perto a roda anda de escala inteira em escala inteira
            next = 1f / Math.max(1f, Math.round(1f / camera.zoom) - Math.signum(amountY));
        }
        camera.zoom = MathUtils.clamp(next, MIN_ZOOM, maxZoom);
        clampPosition();
        return true;
    }
}
