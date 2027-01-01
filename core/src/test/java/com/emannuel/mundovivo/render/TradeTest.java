package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.Labour;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

class TradeTest {

    private static final float FRAME = 1f / 60f;

    @Test
    @DisplayName("a batida que se ouve é a que se vê: uma por volta do compasso em cada golpe, em qualquer quadro por segundo")
    void soundFollowsTheTool() {
        for (Labour.Job job : Labour.Job.values()) {
            if (!Trade.hasBeat(job)) {
                assertFalse(Trade.strikes(job, 3, 0f, 10f), job + "");
                continue;
            }
            int seen = 0;
            int heard = 0;
            int heardSlow = 0;
            int before = -1;
            int frames = Math.round(20f * Trade.lengthOf(job) / FRAME);
            int contact = contactOf(job);
            for (int i = 0; i < frames; i++) {
                float now = i * FRAME;
                int frame = Trade.frameAt(job, 3, now);
                seen += frame == contact && before != contact && before >= 0 ? 1 : 0;
                before = frame;
                heard += Trade.strikes(job, 3, now, now + FRAME) ? 1 : 0;
                if (i % 3 == 0) {
                    heardSlow += Trade.strikes(job, 3, now, now + 3 * FRAME) ? 1 : 0;
                }
            }
            assertTrue(seen >= 20, job + " bateu " + seen);
            assertEquals(seen, heard, 1, job + "");
            assertEquals(seen, heardSlow, 1, job + " a 20 quadros por segundo");
        }
    }

    /** O quadro que aparece no instante em que se ouve a batida. */
    private static int contactOf(Labour.Job job) {
        for (float now = 0f; ; now += 0.001f) {
            if (Trade.strikes(job, 3, now, now + 0.001f)) {
                return Trade.frameAt(job, 3, now + 0.003f);
            }
        }
    }

    @Test
    @DisplayName("a vila não trabalha em uníssono")
    void neighboursAreOutOfStep() {
        Set<Integer> frames = new HashSet<>();
        for (int slot = 0; slot < 12; slot++) {
            frames.add(Trade.frameAt(Labour.Job.BUILD, slot, 5f));
        }
        assertTrue(frames.size() > 1);
    }
}
