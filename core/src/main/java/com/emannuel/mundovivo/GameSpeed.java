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

    /** O maior atraso de um quadro que o mundo ainda recupera, em segundos: voltar ao jogo não é atraso. */
    private static final float MOST_BEHIND = 0.4f;

    /** Em quantos passos iguais se divide o tempo de um quadro lento: um passo só não passa de {@code longest}. */
    static int slices(float delta, float longest) {
        return Math.max(1, (int) Math.ceil(Math.min(delta, MOST_BEHIND) / longest - 1e-4f));
    }

    static float slice(float delta, float longest) {
        return Math.min(delta, MOST_BEHIND) / slices(delta, longest);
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
