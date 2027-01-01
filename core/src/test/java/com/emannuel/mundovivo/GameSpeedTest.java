package com.emannuel.mundovivo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameSpeedTest {

    @Test
    @DisplayName("cada botão dá tantos passos por quadro")
    void speedsAreStepsPerFrame() {
        GameSpeed speed = new GameSpeed();
        assertEquals(1, speed.stepsPerFrame());
        for (int times : new int[] {3, 10, 1}) {
            speed.run(times);
            assertEquals(times, speed.stepsPerFrame());
        }
    }

    @Test
    @DisplayName("pausado, nenhum passo; ao continuar, a velocidade é a mesma")
    void pauseKeepsTheSpeed() {
        GameSpeed speed = new GameSpeed();
        speed.run(3);

        speed.togglePause();
        assertEquals(0, speed.stepsPerFrame());

        speed.togglePause();
        assertEquals(3, speed.stepsPerFrame());
    }

    @Test
    @DisplayName("quadro lento vira vários passos: o mundo anda o tempo todo que passou")
    void slowFramesAreCaughtUp() {
        assertEquals(1, GameSpeed.slices(0.016f, 0.1f));
        assertEquals(1, GameSpeed.slices(0.1f, 0.1f));
        for (float delta : new float[] {0.016f, 0.11f, 0.25f, 0.4f}) {
            int slices = GameSpeed.slices(delta, 0.1f);
            float slice = GameSpeed.slice(delta, 0.1f);
            assertTrue(slice <= 0.1001f);
            assertEquals(delta, slices * slice, 1e-4f);
        }
        assertEquals(0.4f, GameSpeed.slices(5f, 0.1f) * GameSpeed.slice(5f, 0.1f), 1e-4f, "voltar ao jogo não é atraso");
    }

    @Test
    @DisplayName("escolher uma velocidade tira da pausa")
    void choosingASpeedResumes() {
        GameSpeed speed = new GameSpeed();
        speed.togglePause();
        speed.run(10);
        assertEquals(10, speed.stepsPerFrame());
    }
}
