package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.faction.Aid.Answer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A conta do aliado, sem mundo nenhum em volta. */
class AidTest {

    private static Answer judge(boolean busy, boolean threatened, boolean atPeace, int steps, int spare, int fed) {
        return Aid.judge(busy, threatened, atPeace, steps, 30f, spare, fed);
    }

    @Test
    @DisplayName("ele pensa primeiro na própria casa, depois no tempo, e por fim na gente e na comida")
    void homeComesFirst() {
        assertEquals(Answer.BUSY, judge(true, true, true, 500, 0, 0));
        assertEquals(Answer.THREATENED, judge(false, true, true, 500, 0, 0));
        assertEquals(Answer.AT_PEACE, judge(false, false, true, 500, 0, 0));
        assertEquals(Answer.TOO_FAR, judge(false, false, false, 500, 0, 0));
        assertEquals(Answer.TOO_FAR, judge(false, false, false, Wars.UNREACHABLE, 9, 9));
        assertEquals(Answer.FEW, judge(false, false, false, 40, Aid.MIN_HELP - 1, 0));
        assertEquals(Answer.NO_FOOD, judge(false, false, false, 40, 9, Aid.MIN_HELP - 1));
        assertEquals(Answer.COMES, judge(false, false, false, 40, Aid.MIN_HELP, Aid.MIN_HELP));
    }

    @Test
    @DisplayName("quanto mais longe, mais comida cada um leva, e a vila nunca fica sem nada")
    void farAwayTakesMoreFood() {
        assertTrue(Aid.fedBy(20, 12, 30) > Aid.fedBy(20, 12, 100));
        assertEquals(17, Aid.fedBy(20, 12, 30), "três refeições ficam para doze moradores");
        assertEquals(0, Aid.fedBy(2, 12, 30));
    }
}
