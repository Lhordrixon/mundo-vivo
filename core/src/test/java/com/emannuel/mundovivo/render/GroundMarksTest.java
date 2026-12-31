package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A marca que o poder deixa no chão: fica, some com o tempo do mundo, e não se empilha. */
class GroundMarksTest {

    @Test
    @DisplayName("a marca fica inteira na primeira metade da vida, some aos poucos na segunda e acaba")
    void fadesWithWorldTime() {
        GroundMarks marks = new GroundMarks();
        marks.add(GroundMarks.Mark.SCORCH, 10.5f, 10.5f, 2, 100f, 60f, 0xFFFFFFFF);
        assertEquals(1f, marks.strength(0, 100f), 1e-6f);
        assertEquals(1f, marks.strength(0, 129f), 1e-6f);
        assertEquals(0.5f, marks.strength(0, 145f), 1e-4f);
        assertTrue(marks.strength(0, 155f) < marks.strength(0, 145f));
        assertEquals(0f, marks.strength(0, 160f), 1e-6f);
        assertEquals(0, marks.count(161f));
    }

    @Test
    @DisplayName("com o mundo parado a marca não some: o relógio é o do mundo")
    void pausedWorldKeepsTheMark() {
        GroundMarks marks = new GroundMarks();
        marks.add(GroundMarks.Mark.CRACK, 4f, 4f, 3, 50f, 40f, 0xFFFFFFFF);
        for (int frame = 0; frame < 1000; frame++) {
            assertEquals(1f, marks.strength(0, 50f), 1e-6f);
        }
    }

    @Test
    @DisplayName("o dedo que arrasta renova a marca vizinha em vez de empilhar outra")
    void draggingDoesNotPile() {
        GroundMarks marks = new GroundMarks();
        for (int step = 0; step < 40; step++) {
            marks.add(GroundMarks.Mark.BRUSH, 20f + step * 0.25f, 8f, 2, 10f + step, 25f, 0xFFFFFFFF);
        }
        assertTrue(marks.count(50f) <= 8, "marcas demais para um arraste de 10 tiles: " + marks.count(50f));
        assertTrue(marks.count(50f) >= 3);
    }

    @Test
    @DisplayName("marcas de tipos diferentes no mesmo lugar ficam as duas")
    void differentMarksStack() {
        GroundMarks marks = new GroundMarks();
        marks.add(GroundMarks.Mark.ICE, 5f, 5f, 4, 0f, 60f, 0xFFFFFFFF);
        marks.add(GroundMarks.Mark.CURSE, 5f, 5f, 4, 0f, 60f, 0xFFFFFFFF);
        assertEquals(2, marks.count(1f));
    }

    @Test
    @DisplayName("passou do limite, a mais velha dá lugar à nova, sem estourar")
    void oldestGivesWay() {
        GroundMarks marks = new GroundMarks();
        for (int i = 0; i < GroundMarks.MOST * 2; i++) {
            marks.add(GroundMarks.Mark.SCORCH, i * 20f, 0f, 1, 0f, 100f, 0xFFFFFFFF);
        }
        assertEquals(GroundMarks.MOST, marks.count(1f));
    }

    @Test
    @DisplayName("o desenho cresce sempre um número inteiro de vezes, e mais para poder de alcance maior")
    void wholeScale() {
        assertEquals(1, GroundMarks.scaleFor(0));
        assertEquals(1, GroundMarks.scaleFor(2));
        assertEquals(2, GroundMarks.scaleFor(5));
        assertTrue(GroundMarks.scaleFor(9) >= 3);
        assertEquals(GroundMarks.BIGGEST, GroundMarks.scaleFor(40));
    }

    @Test
    @DisplayName("mundo novo começa sem marca nenhuma")
    void clearForgets() {
        GroundMarks marks = new GroundMarks();
        marks.add(GroundMarks.Mark.LIFE, 1f, 1f, 1, 0f, 60f, 0xFFFFFFFF);
        marks.clear();
        assertEquals(0, marks.count(1f));
    }
}
