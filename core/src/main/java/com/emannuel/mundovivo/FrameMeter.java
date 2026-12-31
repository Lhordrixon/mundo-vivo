package com.emannuel.mundovivo;

/**
 * Mede a fluidez no aparelho em que o jogo está rodando, a cada
 * {@value #WINDOW_SECONDS} segundos. É a única medida que vale para um
 * celular: a do computador e a do emulador não dizem nada sobre ele.
 */
final class FrameMeter {

    static final float WINDOW_SECONDS = 10f;

    private float seconds;
    private int frames;
    private float slowest;
    private long simulationNanos;

    private int framesPerSecond;
    private int slowestMillis;
    private float simulationMillis;
    private boolean measured;

    /**
     * O primeiro quadro conta o tempo desde antes de o mundo ser montado:
     * é a demora de abrir, e não um engasgo.
     */
    private boolean first = true;

    /**
     * Conta um quadro.
     *
     * @return {@code true} quando acaba de fechar uma medida nova
     */
    boolean count(float deltaSeconds, long nanosInSimulation) {
        if (first) {
            first = false;
            return false;
        }
        seconds += deltaSeconds;
        frames++;
        slowest = Math.max(slowest, deltaSeconds);
        simulationNanos += nanosInSimulation;
        if (seconds < WINDOW_SECONDS) {
            return false;
        }
        framesPerSecond = Math.round(frames / seconds);
        slowestMillis = Math.round(slowest * 1000f);
        simulationMillis = simulationNanos / 1e6f / frames;
        measured = true;
        clear();
        return true;
    }

    /** Joga fora a medida em curso: carregar ou voltar ao jogo não é engasgo. */
    void restart() {
        clear();
        first = true;
    }

    private void clear() {
        seconds = 0f;
        frames = 0;
        slowest = 0f;
        simulationNanos = 0L;
    }

    /** Para ler no jogo; nulo antes da primeira medida. */
    String sentence() {
        return measured ? "Neste aparelho: " + framesPerSecond
                + " quadros por segundo; o mais lento levou " + slowestMillis + " ms" : null;
    }

    /** Para o registro do aparelho. Sem acento: o logcat pode trocá-los. */
    String record() {
        return "quadros: " + framesPerSecond + " por segundo, o mais lento " + slowestMillis
                + " ms, simulacao " + Math.round(simulationMillis * 100f) / 100f + " ms por quadro";
    }
}
