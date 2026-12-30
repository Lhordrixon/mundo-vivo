package com.emannuel.mundovivo;

/**
 * A velocidade que o jogador escolheu, e a pausa.
 *
 * <p>Acelerar é dar mais passos por quadro, todos do mesmo tamanho, e não
 * passos maiores: passo grande muda o equilíbrio do mundo (mordidas maiores
 * por visita a um tile) e bateria no teto de
 * {@code Simulation.MAX_STEP_SECONDS}.
 */
public final class GameSpeed {

    private static final int[] SPEEDS = {1, 2, 5};

    private int index;
    private boolean paused;

    /** Quantas vezes mais rápido que o normal, com ou sem pausa. */
    public int multiplier() {
        return SPEEDS[index];
    }

    public boolean paused() {
        return paused;
    }

    /** Passos de simulação a dar neste quadro. */
    public int stepsPerFrame() {
        return paused ? 0 : multiplier();
    }

    public void togglePause() {
        paused = !paused;
    }

    /** Vai para a próxima velocidade; depois da maior, volta à normal. */
    public void next() {
        index = (index + 1) % SPEEDS.length;
    }
}
