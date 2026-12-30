package com.emannuel.mundovivo.sim.creature;

/**
 * A que espécie uma criatura pertence.
 *
 * <p>Decide quem pode ter filho com quem, e a aparência. Os nomes dizem o
 * que se vê na tela, e nada além:
 * docs/decisoes/0009-nomes-secos-de-especie.md.
 *
 * <p>Uma criatura viva nunca tem espécie nula: {@link Creature#reset} atribui
 * um valor válido antes de qualquer outra coisa, e {@code Simulation}
 * sobrescreve logo em seguida — por sorteio, no povoamento inicial, ou por
 * herança, a cada nascimento.
 *
 * <p>O array {@link #VALUES} existe pela mesma razão do de
 * {@link CreatureState}: {@code values()} clona o array a cada chamada, e
 * este enum é consultado dentro do laço de simulação.
 */
public enum Species {

    /** Orelhudos: orelhas compridas e pele clara. */
    EARED,

    /** Chifrudos: chifres e pele verde. */
    HORNED,

    /** Cervos: pastam em bando e fogem. */
    DEER,

    /** Lobos: caçam cervos em alcateia. */
    WOLF;

    /** Cache de {@code values()} — ver nota na documentação da classe. */
    public static final Species[] VALUES = values();

    /** As que formam reinos. Os bichos ficam de fora: ver {@code Wildlife}. */
    public static final Species[] PEOPLE = {EARED, HORNED};

    public boolean isPerson() {
        return this == EARED || this == HORNED;
    }
}
