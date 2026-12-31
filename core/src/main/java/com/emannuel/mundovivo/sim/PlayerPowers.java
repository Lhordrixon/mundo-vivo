package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.ecology.FoodMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Territory;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * O que o jogador pode fazer com o mundo: criar gente e bichos, curar,
 * plantar, pintar terreno, soltar raio, acender fogo, fazer chover, apagar,
 * pôr dois reinos em guerra ou em paz e mudar as leis do mundo.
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

    /** Tamanhos do pincel. Valem para o que se usa arrastando: pintar, plantar e apagar. */
    public enum Size {
        ONE(0, 0, 0), MEDIUM(2, 5, 2), LARGE(4, 18, 9), HUGE(7, 52, 34);

        /** Quantos tiles a partir do meio. */
        public final int reach;
        /** Ao quadrado: discos, e não quadrados. O miolo é onde o mar fica fundo. */
        private final int disc;
        private final int core;

        Size(int reach, int disc, int core) {
            this.reach = reach;
            this.disc = disc;
            this.core = core;
        }

        /** Largura da pincelada, em tiles. */
        public int width() {
            return 2 * reach + 1;
        }

        public Size next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** Alcance de cada poder, em tiles a partir do toque. */
    public static final int LIGHTNING_REACH = 1;
    public static final int RAIN_REACH = 4;
    public static final int HEAL_REACH = 3;

    /** Distâncias ao quadrado: discos, e não quadrados. */
    private static final int RAIN_DISC = 18;
    private static final int HEAL_DISC = 10;

    /** Uma pincelada de mudas não enche o chão: a mata precisa de ar. */
    private static final float PLANT_CHANCE = 0.4f;
    private static final int SAPLING_YOUNG = 20;
    private static final int SAPLING_OLD = 50;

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
        if (!world.inBounds(x, y) || !Simulation.canStand(species, world.tileAt(x, y)) || pool.isFull()) {
            return null;
        }
        int kingdom = kingdomFor(x, y);
        Creature c = simulation.spawnFounder(x, y, CREATED_HUNGER);
        simulation.countBirth();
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

    /** Cria um bicho adulto; {@code null} se ele não vive ali ou não cabe. */
    public Creature createAnimalAt(int x, int y, Species species) {
        if (!species.isAnimal() || !world.inBounds(x, y)
                || !simulation.wildlife().lives(species, world.tileAt(x, y))) {
            return null;
        }
        return simulation.wildlife().create(species, x, y);
    }

    /** Chama um monstro ou uma lendária; {@code null} se ali não há lugar para ele, ou já há uma lendária no mundo. */
    public Creature summon(Monsters.Kind kind, int x, int y) {
        return simulation.monsters().summon(kind, x, y, true);
    }

    /**
     * Fecha as feridas de gente e de bicho em volta do ponto. Não mata a
     * fome: quem tem fome e não acha comida volta a se ferir.
     *
     * @return quantos estavam feridos
     */
    public int healAt(int x, int y) {
        return heal(pool, x, y) + heal(simulation.wildlife().animals(), x, y);
    }

    private static int heal(CreaturePool pool, int x, int y) {
        int healed = 0;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            float dx = c.x - (x + 0.5f);
            float dy = c.y - (y + 0.5f);
            if (c.health < 1f && dx * dx + dy * dy <= HEAL_DISC) {
                c.health = 1f;
                healed++;
            }
        }
        return healed;
    }

    // ----------------------------------------------------------------- plantar

    /** Espalha mudas de árvore em volta do ponto. @return quantas pegaram */
    public int plantAt(int centerX, int centerY, Size size) {
        simulation.clearYards();
        int planted = 0;
        for (int dy = -size.reach; dy <= size.reach; dy++) {
            for (int dx = -size.reach; dx <= size.reach; dx++) {
                int x = centerX + dx;
                int y = centerY + dy;
                if (dx * dx + dy * dy <= size.disc && world.inBounds(x, y)
                        && (size == Size.ONE || simulation.rng().chance(PLANT_CHANCE))
                        && flora.plant(world.index(x, y), simulation.rng().range(SAPLING_YOUNG, SAPLING_OLD))) {
                    planted++;
                }
            }
        }
        return planted;
    }

    // -------------------------------------------------------------------- fogo

    /**
     * Acende o tile ou, se ali não há o que queimar, um dos encostados.
     *
     * @return se algo pegou fogo
     */
    public boolean igniteAt(int centerX, int centerY) {
        if (world.inBounds(centerX, centerY)) {
            simulation.spells().burnAt(centerX + 0.5f, centerY + 0.5f);
        }
        if (world.inBounds(centerX, centerY) && simulation.fire().ignite(world.index(centerX, centerY))) {
            return true;
        }
        for (int y = centerY - 1; y <= centerY + 1; y++) {
            for (int x = centerX - 1; x <= centerX + 1; x++) {
                if (world.inBounds(x, y) && simulation.fire().ignite(world.index(x, y))) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- terreno

    /** Uma pincelada. Quem estiver no lugar errado sai andando ou nadando. */
    public void paintAt(int centerX, int centerY, Brush brush, Size size) {
        for (int dy = -size.reach; dy <= size.reach; dy++) {
            for (int dx = -size.reach; dx <= size.reach; dx++) {
                int distance = dx * dx + dy * dy;
                int x = centerX + dx;
                int y = centerY + dy;
                if (distance > size.disc || !world.inBounds(x, y)) {
                    continue;
                }
                if (distance <= size.core) {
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
            case SEA:      return type.isWater() && type != TileType.RIVER;
            case MOUNTAIN: return type == TileType.MOUNTAIN || type == TileType.SNOW_PEAK;
            default:       return false;
        }
    }

    private void change(int x, int y, TileType type) {
        simulation.changeGround(world.index(x, y), type);
    }

    // ----------------------------------------------------------------- apagar

    /** A borracha: o chão volta a ser o do começo do mundo, sem cinza, caminho nem ruína. */
    public void eraseGroundAt(int centerX, int centerY, Size size) {
        for (int y = centerY - size.reach; y <= centerY + size.reach; y++) {
            for (int x = centerX - size.reach; x <= centerX + size.reach; x++) {
                if (isUnder(size, x - centerX, y - centerY) && world.inBounds(x, y)) {
                    simulation.eraseGround(world.index(x, y));
                }
            }
        }
    }

    // -------------------------------------------------------------- barragem

    /** Ergue terra no rio, onde {@link Waters#plan} mostrou. @return se ergueu */
    public boolean raiseDamAt(int x, int y) {
        return world.inBounds(x, y) && simulation.waters().raiseDam(world.index(x, y));
    }

    /** A comporta passa para a posição seguinte, e da última volta à primeira. */
    public void turnGate(int dam) {
        simulation.waters().setGate(dam, (simulation.waters().gateOf(dam) + 1) % Waters.GATES);
    }

    /** O rio volta ao leito, com a água guardada de uma vez. */
    public void breakDam(int dam) {
        simulation.waters().breakDam(dam);
    }

    /**
     * Derruba casas, moinhos, depósitos, fogueiras e lavouras, sem ferir
     * ninguém e sem deixar ruína: ali ninguém reergue a vila antiga.
     *
     * @return quantas construções e ruínas saíram
     */
    public int demolishAt(int centerX, int centerY, Size size) {
        int gone = 0;
        for (int y = centerY - size.reach; y <= centerY + size.reach; y++) {
            for (int x = centerX - size.reach; x <= centerX + size.reach; x++) {
                if (!isUnder(size, x - centerX, y - centerY) || !world.inBounds(x, y)) {
                    continue;
                }
                int tile = world.index(x, y);
                boolean stood = simulation.villages().destroyHouse(tile, Chronicle.Cause.PLAYER)
                        | simulation.works().placeAt(tile) != Works.Place.NONE
                        | simulation.villages().ruins().levelAt(tile) != 0;
                simulation.works().strike(tile);
                simulation.villages().ruins().clear(tile);
                if (world.tileAt(x, y) == TileType.DAM) {
                    breakDam(simulation.waters().damNear(tile));
                    stood = true;
                }
                stood |= simulation.journeys().breakBridge(tile, Chronicle.Cause.PLAYER);
                gone += stood ? 1 : 0;
            }
        }
        return gone;
    }

    /** Tira do mundo gente e bicho embaixo do pincel. @return quantos */
    public int removeLifeAt(int x, int y, Size size) {
        return removeLife(pool, x, y, size) + removeLife(simulation.wildlife().animals(), x, y, size)
                + simulation.monsters().removeAround(x + 0.5f, y + 0.5f, size.reach + 0.5f)
                + simulation.summons().removeAround(x + 0.5f, y + 0.5f, size.reach + 0.5f);
    }

    private int removeLife(CreaturePool from, int x, int y, Size size) {
        int removed = 0;
        // De trás para frente: quem morre dá o lugar ao último da lista.
        for (int i = from.activeCount() - 1; i >= 0; i--) {
            Creature c = from.activeAt(i);
            if (isUnder(size, c.tileX() - x, c.tileY() - y)) {
                remove(c);
                removed++;
            }
        }
        return removed;
    }

    /** Tira uma criatura só. */
    public void remove(Creature c) {
        c.applyDamage(1f, Creature.CAUSE_PLAYER);
        simulation.dieOf(c, Chronicle.NONE);
    }

    /** O tile a essa distância do meio leva a pincelada? */
    public static boolean isUnder(Size size, int dx, int dy) {
        return dx * dx + dy * dy <= size.disc;
    }

    // ----------------------------------------------------------- guerra e paz

    /** O que aconteceu quando o jogador pôs dois reinos em guerra. */
    public enum WarOutcome { MARCHES, WAITS, NO_PATH, FORBIDDEN }

    /** Manda {@code attacker} à guerra. Trégua e aliança entre os dois acabam. */
    public WarOutcome declareWar(int attacker, int defender) {
        if (!simulation.laws().isOn(Laws.Law.WAR)) {
            return WarOutcome.FORBIDDEN;
        }
        simulation.politics().breakAlliance(attacker, defender);
        switch (simulation.wars().order(attacker, defender, pool, simulation.config())) {
            case MARCHES: return WarOutcome.MARCHES;
            case WAITS:   return WarOutcome.WAITS;
            default:      return WarOutcome.NO_PATH;
        }
    }

    /** O que aconteceu quando o jogador impôs a paz. */
    public enum PeaceOutcome { WAR_ENDED, TRUCE, ALREADY_ALLIES }

    /** Acaba a guerra, se há, e põe os dois em trégua por {@link Wars#IMPOSED_TRUCE_SECONDS}. */
    public PeaceOutcome makePeace(int a, int b) {
        if (simulation.relations().allied(a, b)) {
            return PeaceOutcome.ALREADY_ALLIES;
        }
        if (simulation.wars().imposePeace(a, b)) {
            return PeaceOutcome.WAR_ENDED;
        }
        int home = simulation.villages().capitalOf(a);
        Chronicle.Entry entry = simulation.chronicle().write(Chronicle.Kind.TRUCE_IMPOSED, Chronicle.Cause.PLAYER,
                a, home == Villages.NONE ? 0 : simulation.villages().centerOf(home));
        entry.other = b;
        return PeaceOutcome.TRUCE;
    }

    // ------------------------------------------------- bênçãos e maldições

    /**
     * Solta uma bênção ou uma maldição.
     *
     * @return quanto mudou; zero se ali não havia em que pegar
     */
    public int cast(Spells.Kind spell, int x, int y) {
        return simulation.spells().cast(spell, x, y);
    }

    /** Chama um ser para trabalhar por você. @return se ele veio: cada um tem o seu chão */
    public boolean call(Summons.Kind who, int x, int y) {
        return simulation.summons().call(who, x, y) >= 0;
    }

    // ------------------------------------------------------------------- leis

    /** Passa a lei para o próximo ponto: de ligada para desligada, e de volta. */
    public void changeLaw(Laws.Law law) {
        simulation.setLaw(law, (simulation.laws().levelOf(law) + 1) % Laws.levelsOf(law));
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
        simulation.journeys().breakBridge(world.index(x, y), Chronicle.Cause.LIGHTNING);
        // Antes de ferir: o corpo de quem morre ainda vira comida ali.
        burn(x, y);
        burn(x - 1, y);
        burn(x + 1, y);
        burn(x, y - 1);
        burn(x, y + 1);

        simulation.spells().struck(x, y);
        int hits = simulation.monsters().strike(x + 0.5f, y + 0.5f, LIGHTNING_REACH + 1f,
                simulation.config().playerStrikeDamage * 12f, Creature.CAUSE_LIGHTNING);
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
     * Uma chuva: o fogo se apaga, a comida volta ao máximo do terreno, e parte
     * da terra seca fica mais verde (areia vira savana, savana vira campo).
     */
    public void rainAt(int centerX, int centerY) {
        simulation.monsters().douse(centerX + 0.5f, centerY + 0.5f, RAIN_REACH + 0.5f);
        int hot = 0;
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
                hot += simulation.fire().isBurning(tile) || type == TileType.LAVA ? 1 : 0;
                foodMap.deposit(tile, foodMap.capacityAt(tile));
                flora.water(tile);
                simulation.climate().soak(tile);
                simulation.works().water(tile);
                simulation.fire().water(tile);
                simulation.forces().water(tile);
            }
        }
        if (world.inBounds(centerX, centerY)) {
            simulation.spells().rainedOn(centerX, centerY, hot);
        }
    }

    // ------------------------------------------------------- força da natureza

    /**
     * Solta um meteoro, um tornado, um terremoto ou uma chuva de cura. Um
     * vulcão que já está ali acorda, em vez de nascer outro.
     *
     * @return se coube: o mundo aguenta {@link Forces#CAPACITY} de uma vez
     */
    public boolean unleash(Forces.Kind force, int x, int y) {
        if (!world.inBounds(x, y)) {
            return false;
        }
        int volcano = force == Forces.Kind.VOLCANO ? simulation.forces().volcanoNear(x, y) : -1;
        if (volcano >= 0) {
            simulation.forces().erupt(volcano, true);
            return true;
        }
        return simulation.forces().start(force, x + 0.5f, y + 0.5f, true) >= 0;
    }
}
