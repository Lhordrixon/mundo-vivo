package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.World;

/**
 * O trabalho da gente: cortar, quebrar pedra, plantar, colher, erguer e
 * carregar para o depósito.
 *
 * <p>Ninguém tem profissão. Quem está à toa em casa, sem fome e sem par,
 * olha o que a vila precisa e pega a tarefa mais perto. O que a pessoa está
 * fazendo sai do estado dela e do que há no tile para onde ela foi, então a
 * tela mostra sempre o trabalho de verdade.
 */
public final class Labour {

    /** O que alguém está fazendo pela vila. */
    public enum Job { NONE, CHOP, MINE, SOW, REAP, BUILD, CARRY, ARM }

    private static final float CHOP_SECONDS = 4f;
    private static final float MINE_SECONDS = 5f;
    private static final float FIELD_SECONDS = 1.5f;

    /** O que sai de uma viagem, e quanto da pedra ela gasta. */
    private static final int LOG = 2;
    private static final int STONES = 2;
    private static final int ROCK_PER_TRIP = FloraMap.FULL / 5;
    /** Um veio de minério dá dez viagens. */
    private static final int ORE_PER_TRIP = FloraMap.FULL / 10;
    private static final int ORES = 2;

    /** Quantas vezes mais depressa se trabalha com ferramenta de ferro. */
    private static final float IRON_TOOL = 1.25f;
    /** A muda que o orelhudo deixa no lugar da árvore que cortou. */
    static final int SAPLING = 5;
    private static final int SHEAF = 1;

    /** Até onde da vila se vai buscar, e até onde da pessoa ela enxerga. */
    private static final int GATHER_TILES = 16;
    private static final int LOOK_TILES = 10;

    /** Com isto guardado, a vila para de buscar. */
    private static final int WOOD_GOAL = 24;
    private static final int STONE_GOAL = 16;

    /** Quem está quase pronto para ter filho não pega tarefa: senão a vila trabalha e acaba. */
    private static final float COURTING_SECONDS = 15f;

    private static final int MOST_BUILDERS = 3;

    /** De até onde se volta ao depósito para comer, e a fome que faz largar a carga. */
    private static final int MEAL_TILES = 10;
    private static final float TOO_HUNGRY = 0.7f;

    /** O que a vila guarda para quem estiver com muita fome. */
    private static final int RESERVE = 20;

    /** Quem corta fica ao lado da árvore; quem planta, em cima da terra. */
    private static final float BESIDE_TILES = 0.95f;

    private final Simulation simulation;
    private final World world;
    private final CreatureConfig config;
    private final CreaturePool pool;
    private final FloraMap flora;
    private final Villages villages;
    private final Works works;

    Labour(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.config = simulation.config();
        this.pool = simulation.creatures();
        this.flora = simulation.flora();
        this.villages = simulation.villages();
        this.works = simulation.works();
    }

    /** O que a pessoa está fazendo agora, a caminho ou já com a mão na massa. */
    public Job jobOf(Creature c) {
        return c.state == CreatureState.CARRYING ? Job.CARRY : isRaisingBridge(c) ? Job.BUILD
                : c.state == CreatureState.WORKING && c.targetTile >= 0 ? jobAt(c.targetTile) : Job.NONE;
    }

    /** Já chegou e está trabalhando, e não a caminho. */
    public boolean isAtWork(Creature c) {
        return (c.state == CreatureState.WORKING || c.state == CreatureState.TRAVELLING) && c.work > 0f;
    }

    /** Quem viaja só para no caminho com as mãos ocupadas para isto. */
    private static boolean isRaisingBridge(Creature c) {
        return c.state == CreatureState.TRAVELLING && c.work > 0f;
    }

    private Job jobAt(int tile) {
        if (works.villageOfSite(tile) != Villages.NONE) {
            return Job.BUILD;
        }
        if (works.placeAt(tile) == Works.Place.DEPOT) {
            return works.stockOf(works.villageAt(tile), Works.Good.IRON) > 0 ? Job.ARM : Job.NONE;
        }
        if (works.placeAt(tile) == Works.Place.FIELD) {
            int growth = works.growthAt(tile);
            return growth == 0 ? Job.SOW : growth >= Works.RIPE ? Job.REAP : Job.NONE;
        }
        switch (flora.kindAt(tile)) {
            case TREE: return flora.growthAt(tile) >= FloraMap.GROWN ? Job.CHOP : Job.NONE;
            case ROCK:
            case ORE:  return Job.MINE;
            default:   return Job.NONE;
        }
    }

    // --------------------------------------------------------- escolher tarefa

    /**
     * Quem está à toa vê se a vila precisa de algo.
     *
     * @return se a pessoa achou o que fazer
     */
    boolean takeJob(Creature c) {
        if (c.factionId < 0 || c.soldier || !c.isAdult(config) || c.reproductionCooldown < COURTING_SECONDS) {
            return false;
        }
        int v = homeOf(c);
        if (v == Villages.NONE || villages.isUnderSiege(v) || works.depotOf(v) == Villages.NONE) {
            return false;
        }
        int tile = jobIn(v, c);
        if (tile < 0) {
            return false;
        }
        c.state = CreatureState.WORKING;
        c.targetTile = tile;
        c.work = 0f;
        return true;
    }

    private int homeOf(Creature c) {
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        return v != Villages.NONE && villages.squaredDistance(v, c.x, c.y) <= GATHER_TILES * GATHER_TILES
                ? v : Villages.NONE;
    }

    private int jobIn(int v, Creature c) {
        if (!isSparing(v) && !c.iron && works.stockOf(v, Works.Good.IRON) > 0
                && isClear(c.tileX(), c.tileY(), works.depotOf(v))) {
            return works.depotOf(v);
        }
        int site = isSparing(v) ? Villages.NONE : works.siteOf(v);
        if (site != Villages.NONE && isClear(c.tileX(), c.tileY(), site) && workersAt(site, c) < MOST_BUILDERS) {
            return site;
        }
        int field = fieldFor(v, c);
        if (field >= 0 || isSparing(v)) {
            return field;
        }
        int ore = works.wantsOre(v) ? nearest(v, c, FloraMap.Kind.ORE) : -1;
        if (ore >= 0) {
            return ore;
        }
        float wood = works.stockOf(v, Works.Good.WOOD) / (float) WOOD_GOAL;
        float stone = works.needsStone(v) ? works.stockOf(v, Works.Good.STONE) / (float) STONE_GOAL : 1f;
        int first = wood >= 1f && stone >= 1f ? -1
                : nearest(v, c, wood <= stone ? FloraMap.Kind.TREE : FloraMap.Kind.ROCK);
        if (first < 0 && Math.max(wood, stone) < 1f) {
            return nearest(v, c, wood <= stone ? FloraMap.Kind.ROCK : FloraMap.Kind.TREE);
        }
        return first;
    }

    /** Com fome e sem para onde ir, a vila larga a obra e a mata e só cuida da lavoura. */
    private boolean isSparing(int v) {
        return simulation.journeys().hardshipOf(v) != Journeys.Hardship.NONE;
    }

    /** O pedaço de lavoura mais perto que pede mão e não tem ninguém. */
    private int fieldFor(int v, Creature c) {
        boolean full = works.stockOf(v, Works.Good.MEAL) + works.stockOf(v, Works.Good.GRAIN)
                >= Works.roomFor(Works.Good.MEAL) * 3 / 4;
        int best = -1;
        int bestDistance = Integer.MAX_VALUE;
        for (int i = 0; i < Works.MAX_PLOTS; i++) {
            int corner = works.plotOf(v, i);
            for (int t = 0; corner != Villages.NONE && t < Works.PLOT_TILES; t++) {
                int tile = works.plotTile(corner, t);
                if (!works.isFieldOf(v, tile)) {
                    continue;
                }
                Job job = jobAt(tile);
                int distance = squared(tile, c.tileX(), c.tileY());
                if ((job == Job.SOW || job == Job.REAP && !full) && distance < bestDistance
                        && isClear(c.tileX(), c.tileY(), tile) && workersAt(tile, c) == 0) {
                    best = tile;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    /** A árvore ou pedra mais perto da pessoa, em volta da vila, com caminho reto até o depósito. */
    private int nearest(int v, Creature c, FloraMap.Kind kind) {
        Job wanted = kind == FloraMap.Kind.TREE ? Job.CHOP : Job.MINE;
        int center = villages.centerOf(v);
        int depot = works.depotOf(v);
        int best = -1;
        int bestDistance = LOOK_TILES * LOOK_TILES + 1;
        for (int r = 0; r <= LOOK_TILES && r * r < bestDistance; r++) {
            for (int dy = -r; dy <= r; dy++) {
                int stride = Math.abs(dy) == r ? 1 : 2 * r;
                for (int dx = -r; dx <= r; dx += Math.max(1, stride)) {
                    int x = c.tileX() + dx;
                    int y = c.tileY() + dy;
                    if (dx * dx + dy * dy >= bestDistance || !world.inBounds(x, y)) {
                        continue;
                    }
                    int tile = world.index(x, y);
                    if (flora.kindAt(tile) == kind && jobAt(tile) == wanted
                            && squared(tile, center % world.width(), center / world.width())
                            <= GATHER_TILES * GATHER_TILES
                            && isClearBeside(c.tileX(), c.tileY(), tile)
                            && isClearBeside(depot % world.width(), depot / world.width(), tile)
                            && workersAt(tile, c) == 0) {
                        best = tile;
                        bestDistance = dx * dx + dy * dy;
                    }
                }
            }
        }
        return best;
    }

    private int squared(int tile, int x, int y) {
        int dx = tile % world.width() - x;
        int dy = tile / world.width() - y;
        return dx * dx + dy * dy;
    }

    /** Quantos outros já foram para este tile. Olha todo mundo: é a última pergunta a fazer. */
    private int workersAt(int tile, Creature except) {
        int workers = 0;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature other = pool.activeAt(i);
            if (other.targetTile == tile && other.state == CreatureState.WORKING && other != except) {
                workers++;
            }
        }
        return workers;
    }

    /** Dá para ir em linha reta: ninguém aqui contorna lago. */
    boolean isClear(int fromX, int fromY, int to) {
        return isClear(fromX, fromY, to, false);
    }

    /** Dá para chegar ao lado: o que se quebra na beira da montanha não se pisa. */
    private boolean isClearBeside(int fromX, int fromY, int to) {
        return isClear(fromX, fromY, to, true);
    }

    private boolean isClear(int fromX, int fromY, int to, boolean beside) {
        int dx = to % world.width() - fromX;
        int dy = to / world.width() - fromY;
        int steps = Math.max(Math.abs(dx), Math.abs(dy)) * 2;
        for (int i = 1; i <= steps; i++) {
            int x = (int) (fromX + 0.5f + dx * i / (float) steps);
            int y = (int) (fromY + 0.5f + dy * i / (float) steps);
            if (!world.tileAtUnsafe(x, y).walkable()) {
                return beside && world.index(x, y) == to;
            }
        }
        return true;
    }

    // --------------------------------------------------------------- trabalhar

    void stepWorking(Creature c, float dt) {
        if (c.hunger >= config.hungerSeekThreshold) {
            rest(c);
            c.state = CreatureState.SEEKING_FOOD;
            return;
        }
        int tile = c.targetTile;
        Job job = c.soldier || tile < 0 ? Job.NONE : jobAt(tile);
        if (job == Job.NONE) {
            rest(c);
            return;
        }
        if (job == Job.ARM && c.iron) {
            rest(c);
            return;
        }
        boolean beside = job != Job.SOW && job != Job.REAP;
        float dx = tile % world.width() + 0.5f - c.x;
        float dy = tile / world.width() + 0.5f - c.y;
        if (c.work == 0f && dx * dx + dy * dy > (beside ? BESIDE_TILES * BESIDE_TILES : 0.16f)) {
            simulation.moveToTile(c, tile, dt);
            return;
        }
        float effort = dt * paceOf(c, job);
        c.work += effort;
        switch (job) {
            case ARM:
                c.iron = works.takeIron(works.villageAt(tile));
                rest(c);
                break;
            case BUILD:
                works.hammer(works.villageOfSite(tile), effort);
                break;
            case CHOP:
                if (c.work >= CHOP_SECONDS) {
                    flora.harvest(tile, FloraMap.FULL);
                    if (c.species == Species.EARED) {
                        flora.plant(tile, SAPLING);
                    }
                    pickUp(c, Works.Good.WOOD, LOG);
                }
                break;
            case MINE:
                if (c.work >= MINE_SECONDS && flora.kindAt(tile) == FloraMap.Kind.ORE) {
                    flora.harvest(tile, ORE_PER_TRIP);
                    pickUp(c, Works.Good.ORE, ORES);
                } else if (c.work >= MINE_SECONDS) {
                    flora.harvest(tile, ROCK_PER_TRIP);
                    pickUp(c, Works.Good.STONE, STONES);
                }
                break;
            case SOW:
                if (c.work >= FIELD_SECONDS) {
                    works.sow(tile);
                    rest(c);
                }
                break;
            default:
                if (c.work >= FIELD_SECONDS && works.reap(tile)) {
                    pickUp(c, Works.Good.GRAIN, SHEAF);
                }
                break;
        }
    }

    /** Cada povo tem mão boa para uma coisa, e ferro ajuda em todas. */
    private static float paceOf(Creature c, Job job) {
        float skill = job == Job.CHOP ? c.species.chopping : job == Job.MINE ? c.species.mining
                : job == Job.BUILD ? c.species.building : c.species.farming;
        return c.iron ? skill * IRON_TOOL : skill;
    }

    private static void rest(Creature c) {
        c.state = CreatureState.WANDERING;
        c.targetTile = -1;
        c.work = 0f;
    }

    private static void pickUp(Creature c, Works.Good good, int amount) {
        rest(c);
        c.cargo = good;
        c.cargoAmount = amount;
        c.state = CreatureState.CARRYING;
    }

    static void drop(Creature c) {
        c.cargo = Works.Good.NONE;
        c.cargoAmount = 0;
    }

    void stepCarrying(Creature c, float dt) {
        int v = c.soldier || c.hunger >= TOO_HUNGRY ? Villages.NONE : homeOf(c);
        int depot = v == Villages.NONE ? Villages.NONE : works.depotOf(v);
        if (depot == Villages.NONE || c.cargo == Works.Good.NONE) {
            drop(c);
            rest(c);
            return;
        }
        if (c.targetTile < 0) {
            c.targetTile = isClear(c.tileX(), c.tileY(), depot) ? depot
                    : simulation.randomWalkableNear(c.tileX(), c.tileY(), 5);
        }
        if (c.targetTile >= 0 && simulation.moveToTile(c, c.targetTile, dt)) {
            if (c.targetTile == depot) {
                works.store(v, c.cargo, c.cargoAmount);
                drop(c);
                rest(c);
            } else {
                c.targetTile = -1;
            }
        }
    }

    // ------------------------------------------------------------------ comer

    /** O depósito de casa, se há refeição nele e ele está perto; senão, -1. */
    int mealFor(Creature c) {
        int v = c.factionId < 0 ? Villages.NONE : villages.nearestOf(c.factionId, c.x, c.y);
        int depot = v == Villages.NONE ? Villages.NONE : works.depotOf(v);
        return depot != Villages.NONE && works.stockOf(v, Works.Good.MEAL) > (c.hunger >= TOO_HUNGRY ? 0 : RESERVE)
                && squared(depot, c.tileX(), c.tileY()) <= MEAL_TILES * MEAL_TILES
                && isClear(c.tileX(), c.tileY(), depot) ? depot : -1;
    }
}
