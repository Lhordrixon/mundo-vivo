package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.ecology.FoodMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Territory;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * O que o jogador pode fazer com o mundo: criar gente, pintar terreno,
 * soltar raio e fazer chover.
 *
 * <p>Nenhum poder inventa regra própria. Gente criada escolhe reino e vive
 * como qualquer outra; o raio fere pela mesma porta de dano da fome; o
 * terreno pintado muda a comida que cresce ali. Por quê:
 * docs/decisoes/0012-poderes-do-jogador.md.
 *
 * <p><b>Quando chamar.</b> Entre passos, a partir do toque, nunca de dentro
 * de {@link Simulation#step(float)}. Tocar fora do mapa não é erro: não
 * acontece nada.
 */
public final class PlayerPowers {

    /** Pincéis de terreno: o tipo do miolo e o da borda da pincelada. */
    public enum Brush {
        /** Fundo no meio e raso na beira: dá para nadar até a margem. */
        SEA(TileType.DEEP_OCEAN, TileType.SHALLOW_WATER),
        SAND(TileType.DESERT, TileType.DESERT),
        FIELD(TileType.GRASSLAND, TileType.GRASSLAND),
        FOREST(TileType.FOREST, TileType.FOREST),
        MOUNTAIN(TileType.MOUNTAIN, TileType.ROCK),
        SNOW(TileType.SNOW, TileType.SNOW);

        private final TileType core;
        private final TileType rim;

        Brush(TileType core, TileType rim) {
            this.core = core;
            this.rim = rim;
        }
    }

    /** Alcance de cada poder, em tiles a partir do toque. */
    public static final int BRUSH_REACH = 2;
    public static final int LIGHTNING_REACH = 1;
    public static final int RAIN_REACH = 4;

    /** Distâncias ao quadrado: discos, e não quadrados. */
    private static final int BRUSH_DISC = 5;
    private static final int BRUSH_CORE = 2;
    private static final int RAIN_DISC = 18;

    /** Até onde quem é criado em terra sem dono procura um povo para entrar. */
    static final int NEIGHBOUR_TILES = 12;

    /** Fome de quem acaba de ser criado: nem faminto, nem cheio. */
    private static final float CREATED_HUNGER = 0.2f;

    /** Chance de um tile seco ficar mais verde em cada chuva. */
    private static final float GREENING_CHANCE = 0.25f;

    private final Simulation simulation;
    private final World world;
    private final FoodMap foodMap;
    private final FloraMap flora;
    private final CreaturePool pool;
    private final FactionRegistry factions;

    public PlayerPowers(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.foodMap = simulation.foodMap();
        this.flora = simulation.flora();
        this.pool = simulation.creatures();
        this.factions = simulation.factions();
    }

    // ------------------------------------------------------------------ criar

    /**
     * Cria um adulto no tile.
     *
     * @return a criatura, ou {@code null} se ali não se anda ou se o mundo
     *         já tem o máximo de gente
     */
    public Creature createAt(int x, int y, Species species) {
        if (!world.inBounds(x, y) || !world.tileAt(x, y).walkable() || pool.isFull()) {
            return null;
        }
        int kingdom = kingdomFor(x, y);
        Creature c = simulation.spawnFounder(x, y, CREATED_HUNGER);
        c.age = simulation.config().adultAgeSeconds;
        c.species = species;
        if (kingdom == Territory.UNCLAIMED) {
            c.factionId = simulation.foundKingdom(); // já conta o fundador
            simulation.tell(Chronicle.Kind.KINGDOM_FOUNDED, Chronicle.Cause.PLAYER, c);
        } else {
            c.factionId = kingdom;
            factions.join(kingdom);
        }
        simulation.tell(Chronicle.Kind.BIRTH, Chronicle.Cause.PLAYER, c);
        return c;
    }

    /**
     * O reino de quem nasce do nada: o dono da terra; sem dono, o de quem
     * vive por perto; sem ninguém, nenhum, e ele funda o seu.
     */
    private int kingdomFor(int x, int y) {
        int owner = simulation.territory().ownerAt(x, y);
        if (owner != Territory.UNCLAIMED && !factions.isExtinct(owner)) {
            return owner;
        }
        int nearest = Territory.UNCLAIMED;
        float best = NEIGHBOUR_TILES * NEIGHBOUR_TILES;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature other = pool.activeAt(i);
            float dx = other.x - (x + 0.5f);
            float dy = other.y - (y + 0.5f);
            float distance = dx * dx + dy * dy;
            if (other.factionId >= 0 && distance < best) {
                best = distance;
                nearest = other.factionId;
            }
        }
        return nearest;
    }

    // ---------------------------------------------------------------- terreno

    /** Uma pincelada. Quem estiver no lugar errado sai andando ou nadando. */
    public void paintAt(int centerX, int centerY, Brush brush) {
        for (int dy = -BRUSH_REACH; dy <= BRUSH_REACH; dy++) {
            for (int dx = -BRUSH_REACH; dx <= BRUSH_REACH; dx++) {
                int distance = dx * dx + dy * dy;
                int x = centerX + dx;
                int y = centerY + dy;
                if (distance > BRUSH_DISC || !world.inBounds(x, y)) {
                    continue;
                }
                if (distance <= BRUSH_CORE) {
                    change(x, y, brush.core);
                } else if (!alreadyDeeper(world.tileAt(x, y), brush)) {
                    change(x, y, brush.rim);
                }
            }
        }
    }

    /** A beira de uma pincelada não aterra o mar nem corta a montanha ao lado. */
    private static boolean alreadyDeeper(TileType type, Brush brush) {
        switch (brush) {
            case SEA:      return type.isWater();
            case MOUNTAIN: return type == TileType.MOUNTAIN || type == TileType.SNOW_PEAK;
            default:       return false;
        }
    }

    private void change(int x, int y, TileType type) {
        world.setTile(x, y, type);
        foodMap.retile(x, y, type);
        flora.retile(world.index(x, y), simulation.rng());
        simulation.works().retile(world.index(x, y));
        simulation.trails().clear(world.index(x, y));
    }

    // ------------------------------------------------------------------- raio

    /**
     * Um raio: mata quem está no tile, fere quem está encostado nele,
     * derruba a casa atingida e queima a comida e a mata em cruz.
     *
     * @return quantas criaturas ele atingiu
     */
    public int lightningAt(int x, int y) {
        if (!world.inBounds(x, y)) {
            return 0;
        }
        simulation.villages().destroyHouse(world.index(x, y), Chronicle.Cause.LIGHTNING);
        simulation.works().strike(world.index(x, y));
        // Antes de ferir: o corpo de quem morre ainda vira comida ali.
        burn(x, y);
        burn(x - 1, y);
        burn(x + 1, y);
        burn(x, y - 1);
        burn(x, y + 1);

        int hits = 0;
        // De trás para frente: quem morre dá o lugar ao último da lista.
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            int dx = Math.abs(c.tileX() - x);
            int dy = Math.abs(c.tileY() - y);
            if (dx <= LIGHTNING_REACH && dy <= LIGHTNING_REACH) {
                boolean direct = dx == 0 && dy == 0;
                simulation.hurt(c, direct ? 1f : simulation.config().playerStrikeDamage,
                        Creature.CAUSE_LIGHTNING);
                hits++;
            }
        }
        return hits;
    }

    private void burn(int x, int y) {
        if (!world.inBounds(x, y)) {
            return;
        }
        foodMap.consume(world.index(x, y), Float.MAX_VALUE);
        flora.clear(world.index(x, y));
        switch (world.tileAt(x, y)) {
            case FOREST: change(x, y, TileType.GRASSLAND); break;
            case JUNGLE: change(x, y, TileType.SAVANNA); break;
            case TAIGA:  change(x, y, TileType.TUNDRA); break;
            default:     break;
        }
    }

    // ------------------------------------------------------------------ chuva

    /**
     * Uma chuva: a comida volta ao máximo do terreno, e parte da terra seca
     * fica mais verde (areia vira savana, savana vira campo).
     */
    public void rainAt(int centerX, int centerY) {
        for (int dy = -RAIN_REACH; dy <= RAIN_REACH; dy++) {
            for (int dx = -RAIN_REACH; dx <= RAIN_REACH; dx++) {
                int x = centerX + dx;
                int y = centerY + dy;
                if (dx * dx + dy * dy > RAIN_DISC || !world.inBounds(x, y)) {
                    continue;
                }
                TileType type = world.tileAt(x, y);
                if (type == TileType.DESERT && simulation.rng().chance(GREENING_CHANCE)) {
                    change(x, y, TileType.SAVANNA);
                } else if (type == TileType.SAVANNA && simulation.rng().chance(GREENING_CHANCE)) {
                    change(x, y, TileType.GRASSLAND);
                }
                int tile = world.index(x, y);
                foodMap.deposit(tile, foodMap.capacityAt(tile));
                flora.water(tile);
                simulation.works().water(tile);
            }
        }
    }
}
