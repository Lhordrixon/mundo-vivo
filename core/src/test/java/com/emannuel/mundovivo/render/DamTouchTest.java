package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.Waters;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DamTouchTest {

    private static final int WIDTH = 100;
    private static final int RIVER = 20 * WIDTH + 50;
    private static final long TAP = 50_000_000L;
    private static final long LONG = 600_000_000L;

    private final DamTouch touch = new DamTouch(WIDTH);

    @Test
    @DisplayName("um toque rápido só mostra; o segundo, no mesmo lugar, ergue onde estava mostrado")
    void tapShowsAndTapAgainRaises() {
        touch.press(RIVER, 0L);
        assertEquals(Waters.NONE, touch.release(TAP));
        assertEquals(RIVER, touch.shown());
        touch.press(RIVER + WIDTH + 1, LONG); // o dedo caiu ao lado
        assertEquals(RIVER, touch.release(LONG + TAP));
        assertFalse(touch.isShowing());
    }

    @Test
    @DisplayName("dois toques em lugares diferentes do rio não erguem nada: mostram o segundo")
    void tappingElsewhereOnlyLooks() {
        touch.press(RIVER, 0L);
        touch.release(TAP);
        touch.press(RIVER + 9, LONG);
        assertEquals(Waters.NONE, touch.release(LONG + TAP));
        assertEquals(RIVER + 9, touch.shown());
    }

    @Test
    @DisplayName("segurar mostra, e soltar no rio ergue")
    void holdingRaises() {
        touch.press(RIVER, 0L);
        assertTrue(touch.isHeld() && touch.isShowing());
        assertEquals(RIVER, touch.release(LONG));
    }

    @Test
    @DisplayName("arrastar leva o plano junto, soltar fora do rio desiste, e voltar ao rio serve")
    void draggingOffTheRiverCancels() {
        touch.press(RIVER, 0L);
        touch.drag(RIVER + 9);
        assertEquals(RIVER + 9, touch.shown());
        touch.drag(Waters.NONE);
        assertFalse(touch.isShowing());
        assertEquals(Waters.NONE, touch.release(LONG));

        touch.press(RIVER, 0L);
        touch.drag(Waters.NONE);
        touch.drag(RIVER + 5);
        assertEquals(RIVER + 5, touch.release(LONG));
    }

    @Test
    @DisplayName("tocar fora do rio, ou pôr o segundo dedo, desiste do que estava à vista")
    void tappingLandCancels() {
        touch.press(RIVER, 0L);
        touch.release(TAP);
        touch.press(Waters.NONE, LONG);
        assertEquals(Waters.NONE, touch.release(2 * LONG));
        assertFalse(touch.isShowing());

        touch.press(RIVER, 0L);
        touch.cancel();
        assertEquals(Waters.NONE, touch.release(LONG));
    }
}
