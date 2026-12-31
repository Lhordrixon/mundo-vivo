package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.Vector2;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Entrada da câmera, sem abrir janela.
 *
 * <p><b>O que este teste evita de propósito:</b> {@code resize()} e
 * qualquer caminho que chame {@code camera.update()}. A multiplicação e a
 * inversão de matriz do libGDX são métodos nativos, e a biblioteca nativa
 * não é carregada em um teste sem backend — chamá-los aqui derrubaria a
 * suíte por motivo de ambiente, não de lógica. Arraste, pinça e toque não
 * passam por matriz nenhuma: mexem em posição e zoom, que são campos.
 */
class CameraControllerTest {

    private static final float WORLD_WIDTH = 2048f;
    private static final float WORLD_HEIGHT = 1536f;

    private static CameraController controller(OrthographicCamera camera) {
        return new CameraController(camera, WORLD_WIDTH, WORLD_HEIGHT);
    }

    @Test
    @DisplayName("sem ouvinte registrado, o toque continua não fazendo nada")
    void tapWithoutListenerIsIgnored() {
        CameraController controller = controller(new OrthographicCamera());

        assertFalse(controller.tap(10f, 20f, 1, 0),
                "toque sem ouvinte deveria devolver false, como antes");
    }

    @Test
    @DisplayName("o toque entrega as coordenadas de tela ao ouvinte e se dá por tratado")
    void tapDeliversScreenCoordinates() {
        CameraController controller = controller(new OrthographicCamera());
        float[] received = {Float.NaN, Float.NaN};
        int[] calls = {0};

        controller.onTap((x, y) -> {
            received[0] = x;
            received[1] = y;
            calls[0]++;
        });

        boolean handled = controller.tap(123.5f, 456.25f, 1, 0);

        assertAll(
                () -> assertTrue(handled, "toque tratado deveria devolver true"),
                () -> assertEquals(1, calls[0], "ouvinte chamado o número errado de vezes"),
                () -> assertEquals(123.5f, received[0], 0f),
                () -> assertEquals(456.25f, received[1], 0f)
        );
    }

    @Test
    @DisplayName("o toque longo continua funcionando junto do toque simples")
    void longPressStillWorksAlongsideTap() {
        CameraController controller = controller(new OrthographicCamera());
        int[] longPresses = {0};
        int[] taps = {0};

        controller.onLongPress(() -> longPresses[0]++);
        controller.onTap((x, y) -> taps[0]++);

        assertAll(
                () -> assertTrue(controller.longPress(1f, 1f)),
                () -> assertEquals(1, longPresses[0]),
                () -> assertEquals(0, taps[0], "toque longo não pode disparar o toque simples")
        );
    }

    @Test
    @DisplayName("arrastar continua movendo a câmera no sentido contrário ao dedo")
    void panStillMovesTheCamera() {
        OrthographicCamera camera = new OrthographicCamera();
        camera.viewportWidth = 800f;
        camera.viewportHeight = 600f;
        CameraController controller = controller(camera);

        float startX = camera.position.x;
        float startY = camera.position.y;

        boolean handled = controller.pan(0f, 0f, 100f, 50f);

        assertAll(
                () -> assertTrue(handled),
                // O dedo empurra o mundo: arrastar para a direita revela o
                // que está à esquerda.
                () -> assertEquals(startX - 100f, camera.position.x, 1e-4f),
                () -> assertEquals(startY + 50f, camera.position.y, 1e-4f)
        );
    }

    @Test
    @DisplayName("chegar perto põe o ponto no meio da tela e, na beira do mundo, não mostra o vazio")
    void closeUpCentersOnThePoint() {
        OrthographicCamera camera = new OrthographicCamera();
        camera.viewportWidth = 800f;
        camera.viewportHeight = 600f;
        CameraController controller = controller(camera);
        float middleX = camera.position.x;
        float middleY = camera.position.y;

        controller.closeUp(middleX + 10f, middleY - 10f, 216f);
        assertAll(
                () -> assertEquals(1f / 3f, camera.zoom, 1e-4f, "a escala inteira mais perto de 216 / 600"),
                () -> assertEquals(middleX + 10f, camera.position.x, 1e-3f),
                () -> assertEquals(middleY - 10f, camera.position.y, 1e-3f)
        );

        controller.closeUp(0f, 0f, 216f);
        assertEquals(800f * camera.zoom / 2f, camera.position.x, 1e-3f);
        assertEquals(100f, camera.position.y, 1e-3f);
    }

    @Test
    @DisplayName("pinçar continua aproximando, a partir do zoom em que o gesto começou")
    void pinchStillZoomsFromTheGestureBaseline() {
        OrthographicCamera camera = new OrthographicCamera();
        camera.viewportWidth = 800f;
        camera.viewportHeight = 600f;
        CameraController controller = controller(camera);

        // O gesto guarda o zoom de partida no touchDown; sem isso a pinça
        // se acumularia a cada quadro em vez de ser proporcional.
        controller.touchDown(0f, 0f, 0, 0);
        pinch(controller, 100f, 200f);

        assertEquals(0.5f, camera.zoom, 1e-4f, "afastar os dedos deveria aproximar a câmera");
    }

    @Test
    @DisplayName("o zoom respeita o limite mínimo")
    void zoomIsClampedAtTheMinimum() {
        OrthographicCamera camera = new OrthographicCamera();
        CameraController controller = controller(camera);

        controller.touchDown(0f, 0f, 0, 0);
        pinch(controller, 1f, 1000f);

        assertTrue(camera.zoom >= 0.125f, "zoom passou do mínimo: " + camera.zoom);
    }

    /** Dois dedos em volta do meio da tela, que mudam de distância. */
    private static void pinch(CameraController controller, float from, float to) {
        controller.pinch(new Vector2(400f - from / 2f, 300f), new Vector2(400f + from / 2f, 300f),
                new Vector2(400f - to / 2f, 300f), new Vector2(400f + to / 2f, 300f));
    }

    @Test
    @DisplayName("com um poder de arrastar, um dedo não move a câmera, e o que sobra da pinça não pinta")
    void draggingPowerTakesOneFingerButNotTheLeftoverOfAPinch() {
        OrthographicCamera camera = new OrthographicCamera();
        camera.viewportWidth = 800f;
        camera.viewportHeight = 600f;
        CameraController controller = controller(camera);
        int[] drags = {0};
        controller.onDrag((startX, startY, fromX, fromY, toX, toY) -> {
            drags[0]++;
            return true;
        });

        float before = camera.position.x;
        controller.touchDown(10f, 10f, 0, 0);
        controller.pan(60f, 10f, 50f, 0f);
        assertEquals(1, drags[0], "um dedo deveria pintar");
        assertEquals(before, camera.position.x, 0f, "a câmera andou junto com o pincel");

        controller.touchDown(100f, 10f, 1, 0);
        pinch(controller, 100f, 100f);
        controller.pan(70f, 10f, 10f, 0f);
        assertEquals(1, drags[0], "o dedo que sobrou da pinça pintou o mapa");

        controller.touchDown(10f, 10f, 0, 0);
        controller.pan(60f, 10f, 50f, 0f);
        assertEquals(2, drags[0], "o toque seguinte deveria voltar a pintar");
    }

    @Test
    @DisplayName("dois dedos que andam juntos carregam o mapa, sem mudar o zoom")
    void twoFingersMoveTheMap() {
        OrthographicCamera camera = new OrthographicCamera();
        camera.viewportWidth = 800f;
        camera.viewportHeight = 600f;
        CameraController controller = controller(camera);
        float before = camera.position.x;
        Vector2 a = new Vector2(300f, 300f);
        Vector2 b = new Vector2(500f, 300f);

        controller.touchDown(300f, 300f, 0, 0);
        controller.touchDown(500f, 300f, 1, 0);
        controller.pinch(a, b, a, b);
        controller.pinch(a, b, new Vector2(340f, 300f), new Vector2(540f, 300f));

        assertEquals(before - 40f, camera.position.x, 1e-3f);
        assertEquals(1f, camera.zoom, 1e-4f);
    }

    @Test
    @DisplayName("de perto o zoom assenta numa escala inteira; de longe fica como está")
    void nearZoomSettlesOnWholePixels() {
        for (float zoom = 0.13f; zoom < 0.75f; zoom += 0.01f) {
            float pixels = 1f / CameraController.whole(zoom);
            assertEquals(Math.round(pixels), pixels, 0.001f);
        }
        assertEquals(1.3f, CameraController.whole(1.3f));
    }
}
