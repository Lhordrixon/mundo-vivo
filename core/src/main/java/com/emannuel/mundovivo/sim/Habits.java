package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.world.TileType;

/**
 * O jeito de viver de cada bicho, em números: onde mora, o que come, quem
 * caça, de quem foge, quantos andam juntos e quantos cabem no mundo.
 * Quem usa é {@link Wildlife}.
 */
final class Habits {

    enum Home { LAND, SHORE, WATER, AIR }

    /** Quem investe contra o que o ameaça, em vez de fugir. */
    boolean charges;
    /** Fecha-se no casco, e quase nada o fere. */
    boolean hides;
    /** Não se assusta com gente. */
    boolean tame;
    /** Caça, em vez de pastar ou catar comida na água. */
    boolean hunts;
    /** A fome extrema o faz atacar gente. */
    boolean manEater;
    /** Some e volta: um grupo novo chega de fora quando quase não há mais. */
    boolean returns;

    Home home = Home.LAND;
    float hunger;
    float life;
    float walk = 0.45f;
    float run = 1.35f;
    float bite;
    float sight = 11f;
    float herdTiles = 14f;
    int herd;
    float cooldown;
    int groupMin;
    int groupMax;
    /** Quantos cabem no mundo, e quantos grupos um mundo novo tem para cada mil tiles do chão deles. */
    int most;
    float groups;
    /** Quantos segundos descansa entre um passeio e outro. */
    float rest = 2.5f;
    private int prey;

    private Habits(float hunger, float life, int herd, float cooldown, int groupMin, int groupMax, int most,
                   float groups) {
        this.hunger = hunger;
        this.life = life;
        this.herd = herd;
        this.cooldown = cooldown;
        this.groupMin = groupMin;
        this.groupMax = groupMax;
        this.most = most;
        this.groups = groups;
    }

    boolean eats(Species species) {
        return (prey & 1 << species.ordinal()) != 0;
    }

    private Habits hunting(float bite, float run, float sight, Species... victims) {
        hunts = true;
        this.bite = bite;
        this.run = run;
        this.sight = sight;
        for (Species species : victims) {
            prey |= 1 << species.ordinal();
        }
        return this;
    }

    private Habits pace(float walk, float run, float rest) {
        this.walk = walk;
        this.run = run;
        this.rest = rest;
        return this;
    }

    /** Chão em que vive e anda. */
    boolean lives(TileType type) {
        switch (home) {
            case AIR:   return type != TileType.LAVA;
            case WATER: return type == TileType.SHALLOW_WATER || type == TileType.OCEAN;
            case SHORE: return type.walkable() || type == TileType.SHALLOW_WATER;
            default:    return type.walkable();
        }
    }

    private static final Habits[] OF = new Habits[Species.VALUES.length];

    static {
        Habits deer = put(Species.DEER, new Habits(0.5f, 1.3f, 8, 38f, 5, 8, 170, 0f));
        deer.sight = 0f;

        Habits wolf = put(Species.WOLF, new Habits(0.16f, 2f, 4, 90f, 2, 3, 40, 0f))
                .hunting(0.7f, 1.6f, 11f, Species.DEER, Species.SHEEP, Species.RABBIT, Species.BISON, Species.BOAR);
        wolf.herdTiles = 28f;
        wolf.manEater = true;

        Habits sheep = put(Species.SHEEP, new Habits(0.4f, 1.3f, 9, 45f, 6, 9, 60, 0.32f)).pace(0.35f, 1.05f, 3.5f);
        sheep.tame = true;

        Habits bison = put(Species.BISON, new Habits(0.45f, 1.8f, 7, 60f, 4, 7, 36, 0.22f)).pace(0.4f, 1.25f, 3f);
        bison.charges = true;
        bison.tame = true;
        bison.bite = 0.22f;

        Habits bear = put(Species.BEAR, new Habits(0.12f, 2.4f, 2, 110f, 1, 2, 14, 0.16f))
                .hunting(0.8f, 1.45f, 9f, Species.DEER, Species.SHEEP, Species.BOAR, Species.FISH);
        bear.herdTiles = 24f;
        bear.manEater = true;

        Habits gull = put(Species.GULL, new Habits(0.4f, 1.4f, 9, 40f, 4, 7, 60, 0.75f)).pace(0.9f, 1.7f, 0.7f);
        gull.home = Home.AIR;

        Habits falcon = put(Species.FALCON, new Habits(0.14f, 2f, 2, 90f, 1, 2, 14, 0.2f))
                .hunting(0.9f, 2.3f, 13f, Species.RABBIT, Species.GULL, Species.FISH);
        falcon.home = Home.AIR;
        falcon.walk = 1f;
        falcon.rest = 0.2f;
        falcon.herdTiles = 26f;

        Habits rabbit = put(Species.RABBIT, new Habits(0.4f, 0.8f, 9, 20f, 5, 8, 70, 0.45f)).pace(0.8f, 1.7f, 1.4f);
        rabbit.returns = true;

        Habits boar = put(Species.BOAR, new Habits(0.4f, 1.5f, 5, 50f, 3, 5, 40, 0.3f)).pace(0.5f, 1.4f, 2f);
        boar.charges = true;
        boar.bite = 0.16f;

        Habits turtle = put(Species.TURTLE, new Habits(0.12f, 5f, 4, 80f, 2, 4, 36, 0.6f)).pace(0.16f, 0.2f, 3f);
        turtle.home = Home.SHORE;
        turtle.hides = true;

        Habits shark = put(Species.SHARK, new Habits(0.12f, 2.4f, 2, 100f, 1, 2, 14, 0.4f))
                .hunting(0.8f, 1.7f, 12f, Species.FISH, Species.TURTLE);
        shark.home = Home.WATER;
        shark.walk = 0.7f;
        shark.rest = 0.3f;
        shark.herdTiles = 24f;
        shark.manEater = true;

        Habits fish = put(Species.FISH, new Habits(0.3f, 1f, 7, 26f, 4, 7, 80, 1.5f)).pace(0.55f, 1.5f, 0.9f);
        fish.home = Home.WATER;

        for (Species species : Species.VALUES) {
            if (!species.isPerson() && species != Species.DEER && species != Species.WOLF) {
                OF[species.ordinal()].returns = true;
            }
        }
    }

    private static Habits put(Species species, Habits habits) {
        OF[species.ordinal()] = habits;
        return habits;
    }

    static Habits of(Species species) {
        return OF[species.ordinal()];
    }
}
