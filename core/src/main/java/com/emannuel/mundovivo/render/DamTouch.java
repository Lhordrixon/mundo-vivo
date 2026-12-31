package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Waters;

/**
 * O que o dedo quer com a barragem: olhar, erguer ou desistir. Só decide; não
 * desenha nem mexe no mundo, e por isso se testa sem tela.
 *
 * <p>Toque rápido no rio mostra o que aconteceria, e um segundo toque ali
 * ergue. Quem segura o dedo vê enquanto segura, e ergue ao soltar no rio.
 * Toque ou dedo solto fora do rio desiste.
 */
public final class DamTouch {

    /** Segurar menos que isto é um toque: não ergue nada sem mostrar antes. */
    static final long HOLD_NANOS = 400_000_000L;
    /** O dedo não acerta um tile: perto assim ainda é o mesmo lugar. */
    public static final int FINGER_TILES = 2;

    private final int width;
    private int shown = Waters.NONE;
    private boolean held;
    private boolean second;
    private boolean moved;
    private long since;

    public DamTouch(int worldWidth) {
        width = worldWidth;
    }

    /** O tile de rio em que a barragem ficaria, ou {@link Waters#NONE}. */
    public int shown() {
        return shown;
    }

    public boolean isShowing() {
        return shown != Waters.NONE;
    }

    public boolean isHeld() {
        return held;
    }

    public void cancel() {
        shown = Waters.NONE;
        held = false;
    }

    /** @param river o tile de rio debaixo do dedo, ou {@link Waters#NONE} */
    public void press(int river, long now) {
        second = isShowing() && river != Waters.NONE && isNear(river, shown);
        shown = second ? shown : river;
        held = isShowing();
        moved = false;
        since = now;
    }

    public void drag(int river) {
        if (held && (river == Waters.NONE || !isShowing() || !isNear(river, shown))) {
            shown = river;
            moved = true;
        }
    }

    /** @return onde erguer agora, ou {@link Waters#NONE} se era só para olhar ou para desistir */
    public int release(long now) {
        if (!held) {
            return Waters.NONE;
        }
        held = false;
        if (!isShowing() || !second && !moved && now - since <= HOLD_NANOS) {
            return Waters.NONE;
        }
        int river = shown;
        shown = Waters.NONE;
        return river;
    }

    private boolean isNear(int a, int b) {
        return Math.abs(a % width - b % width) <= FINGER_TILES && Math.abs(a / width - b / width) <= FINGER_TILES;
    }
}
