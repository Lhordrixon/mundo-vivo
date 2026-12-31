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
    WOLF(1f, 1f, 1f, 1f, 1f, 1f),

    // Daqui para a frente, só no fim: a posição vai no save.

    /** Guelrudos: gente da água. Nadam no raso, comem do que há nele e moram em palafita. Bons vizinhos. */
    GILLED(2, 0.8f, 0.9f, 0.9f, 1.1f, 0.9f, 1f, 1f, 1.5f, 0.9f),

    /** Toupeiros: gente de baixo da terra. Atravessam montanha, quebram pedra como ninguém; não fazem aliança nem começam guerra. */
    DELVER(3, 0.7f, 0.8f, 2.2f, 1.2f, 1f, 1.25f, 0.85f, 1f, 0.8f),

    /** Plumados: gente das penas. Voam por cima de água e de serra, atiram de longe e brigam por pouco. */
    FEATHERED(4, 1f, 0.8f, 0.7f, 0.9f, 0.9f, 0.85f, 1.3f, 0.55f, 1.1f),

    /** Chapeludos: gente do cogumelo. Plantam mais que todos, saram depressa, não desconfiam de ninguém; onde um morre, nasce uma árvore. */
    CAPPED(5, 0.8f, 1.9f, 0.7f, 0.9f, 0.7f, 0.85f, 0.85f, 2f, 0.95f),

    /** Lanudos: rebanho manso que anda junto e não teme gente. */
    SHEEP,
    /** Bisonhos: rebanho pesado que se vira e investe contra quem caça. */
    BISON,
    /** Ursões: caçam sozinhos, pescam na beira e ficam de pé para bater. */
    BEAR,
    /** Gaivões: voam em bando sobre a praia e pescam no raso. */
    GULL,
    /** Rasantes: planam em roda e mergulham em bicho miúdo. */
    FALCON,
    /** Sálticos: miúdos, aos pulos, e muitos. */
    RABBIT,
    /** Javardos: fuçam a mata e investem contra quem chega perto. */
    BOAR,
    /** Cascudos: vivem entre a areia e a água; com medo, fecham-se no casco. */
    TURTLE,
    /** Barbatões: rondam a costa e saltam em cima do cardume, ou de quem nada. */
    SHARK,
    /** Prateados: o cardume, que salta fora da água. */
    FISH,
    /** Monstros e lendárias. Quem é cada um, {@code Monsters} sabe. */
    MONSTER;

    /** Quantas vezes mais depressa corta árvore, cuida da lavoura, quebra pedra e constrói. */
    public final float chopping;
    public final float farming;
    public final float mining;
    public final float building;

    /** Quanto fere de perto, e quanto aguenta: os números e a medida em docs/decisoes/0025-povos-diferentes.md. */
    public final float striking;
    public final float toughness;

    /** O passo, sobre o comum; e quanta mágoa junta antes de ir à guerra, sobre a comum. */
    public final float pace;
    public final float patience;

    /** A fome, sobre a comum. */
    public final float appetite;

    /** A posição em {@link #PEOPLE}, ou -1 para os bichos. */
    public final int people;

    Species() {
        this(-1, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f);
    }

    /** As quatro primeiras: a posição é a mesma nas duas listas. */
    Species(float chopping, float farming, float mining, float building, float striking, float toughness) {
        this(-2, chopping, farming, mining, building, striking, toughness, 1f, 1f, 1f);
    }

    Species(int people, float chopping, float farming, float mining, float building, float striking, float toughness,
            float pace, float patience, float appetite) {
        this.appetite = appetite;
        this.people = people == -2 ? ordinal() < 2 ? ordinal() : -1 : people;
        this.pace = pace;
        this.patience = patience;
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
    public static final Species[] PEOPLE = {EARED, HORNED, GILLED, DELVER, FEATHERED, CAPPED};

    /** Atira de longe, em vez de só bater de perto. */
    public boolean isArcher() {
        return this == EARED || this == FEATHERED;
    }

    public boolean isPerson() {
        return people >= 0;
    }

    /** Bicho do mato, do ar ou da água: nem gente, nem monstro. */
    public boolean isAnimal() {
        return people < 0 && this != MONSTER;
    }

    /** Não estranha povo nenhum, e nenhum o estranha. */
    public boolean isWelcoming() {
        return this == GILLED || this == CAPPED;
    }

    /** Vive fechado: não se alia nem começa guerra. */
    public boolean isClosed() {
        return this == DELVER;
    }
}
