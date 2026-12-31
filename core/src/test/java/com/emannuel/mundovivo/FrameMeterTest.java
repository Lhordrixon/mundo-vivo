package com.emannuel.mundovivo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrameMeterTest {

    @Test
    @DisplayName("a medida diz a média, o quadro mais lento e o custo do mundo")
    void measuresAWindow() {
        FrameMeter meter = new FrameMeter();
        assertNull(meter.sentence());
        assertFalse(meter.count(1f, 2_000_000L));
        assertFalse(meter.count(0.5f, 2_000_000L));
        assertFalse(meter.count(0.2f, 2_000_000L));
        int frames = 1;
        while (!meter.count(0.02f, 2_000_000L)) {
            frames++;
        }
        assertEquals(490, frames, 1);
        assertEquals("Neste aparelho: 49 quadros por segundo; o mais lento levou 200 ms", meter.sentence());
        assertTrue(meter.record().contains("simulacao 2.0 ms"), meter.record());
    }

    @Test
    @DisplayName("abrir ou voltar ao jogo não conta como engasgo")
    void restartForgetsTheWindow() {
        FrameMeter meter = new FrameMeter();
        meter.count(1f, 0L); // o tempo de montar o mundo
        meter.count(1f, 0L); // e o do primeiro desenho
        meter.count(5f, 0L);
        meter.restart();
        meter.count(1f, 0L);
        meter.count(1f, 0L);
        while (!meter.count(0.02f, 0L)) { }
        assertEquals("Neste aparelho: 50 quadros por segundo; o mais lento levou 20 ms", meter.sentence());
    }
}
