package com.emannuel.mundovivo.sim.creature;

/**
 * A que espécie uma criatura pertence.
 *
 * <p>Decide quem pode ter filho com quem, a aparência e o jeito de viver,
 * trabalhar e lutar. Os nomes dizem o que se vê na tela:
 * docs/decisoes/0009-nomes-secos-de-especie.md.
 *
 * <p>Uma criatura viva nunca tem espécie nula: {@link Creature#reset} atribui
 * um valor válido antes de qualquer outra coisa, e {@code Simulation}
 * sobrescreve logo em seguida — a do reino, no povoamento inicial, ou por
 * herança, a cada nascimento.
 *
 * <p>O array {@link #VALUES} existe pela mesma razão do de
 * {@link CreatureState}: {@code values()} clona o array a cada chamada, e
 * este enum é consultado dentro do laço de simulação.
 */
public enum Species {

    /** Orelhudos: orelhas compridas e pele clara. Gente da mata: arco, lavoura e casa de madeira. */
    EARED(1.5f, 1.5f, 1f, 1f, 0.8f, 1f),

    /** Chifrudos: chifres e pele verde. Gente da pedra: clava, pedreira e casa de pedra. */
    HORNED(1f, 1f, 1.5f, 1.5f, 1.2f, 1.1f),

    /** Cervos: pastam em bando e fogem. */
    DEER(1f, 1f, 1f, 1f, 1f, 1f),

    /** Lobos: caçam cervos em alcateia. */
    WOLF(1f, 1f, 1f, 1f, 1f, 1f);

    /** Quantas vezes mais depressa corta árvore, cuida da lavoura, quebra pedra e constrói. */
    public final float chopping;
    public final float farming;
    public final float mining;
    public final float building;

    /** Quanto fere de perto, e quanto aguenta: os números e a medida em docs/decisoes/0025-povos-diferentes.md. */
    public final float striking;
    public final float toughness;

    Species(float chopping, float farming, float mining, float building, float striking, float toughness) {
        this.chopping = chopping;
        this.farming = farming;
        this.mining = mining;
        this.building = building;
        this.striking = striking;
        this.toughness = toughness;
    }

    /** Cache de {@code values()} — ver nota na documentação da classe. */
    public static final Species[] VALUES = values();

    /** As que formam reinos. Os bichos ficam de fora: ver {@code Wildlife}. */
    public static final Species[] PEOPLE = {EARED, HORNED};

    /** Atira de longe, em vez de só bater de perto. */
    public boolean isArcher() {
        return this == EARED;
    }

    public boolean isPerson() {
        return this == EARED || this == HORNED;
    }
}
