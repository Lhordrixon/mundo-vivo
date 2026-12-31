package com.emannuel.mundovivo;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    @DisplayName("escolher uma velocidade tira da pausa")
    void choosingASpeedResumes() {
        GameSpeed speed = new GameSpeed();
        speed.togglePause();
        speed.run(10);
        assertEquals(10, speed.stepsPerFrame());
    }
}
