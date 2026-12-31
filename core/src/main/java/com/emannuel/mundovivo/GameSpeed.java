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

    private int multiplier = 1;
    private boolean paused;

    /** Quantas vezes mais rápido que o normal, com ou sem pausa. */
    public int multiplier() {
        return multiplier;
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

    /** Muda a velocidade e, se estava pausado, volta a andar: quem pede 3x quer ver 3x. */
    public void run(int times) {
        multiplier = times;
        paused = false;
    }
}
