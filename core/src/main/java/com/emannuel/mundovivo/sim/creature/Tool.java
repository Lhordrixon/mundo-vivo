package com.emannuel.mundovivo.sim.creature;

/**
 * A ferramenta que alguém tem na mão. Cada uma é feita por gente, na oficina
 * de uma vila, está numa mão ou num depósito, e se gasta com o uso.
 *
 * <p>A posição na lista vai no save: nova, só no fim.
 */
public enum Tool {
    /** Galho e pedra do chão: serve, devagar, e não acaba. */
    NONE(1f, 0f),
    /** Pedra lascada na oficina. */
    STONE(1.2f, 30f),
    /** Ferro da forja, que também fere e protege na luta. */
    IRON(1.5f, 120f);

    /** Quantas vezes mais depressa se trabalha com ela. */
    public final float pace;
    /** Quantos segundos de trabalho aguenta. */
    public final float edge;

    Tool(float pace, float edge) {
        this.pace = pace;
        this.edge = edge;
    }

    /** Cache de {@code values()}. */
    public static final Tool[] VALUES = values();
}
