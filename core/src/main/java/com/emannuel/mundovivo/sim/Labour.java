package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.creature.Tool;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.World;

/**
 * O trabalho da gente: cortar, quebrar pedra, plantar, colher, erguer e
 * carregar para o depósito.
 *
 * <p>Só quem faz ferramenta tem ofício: {@link Crafts}. Quem está à toa em casa, sem fome e sem par,
 * olha o que a vila precisa e pega a tarefa mais perto. O que a pessoa está
 * fazendo sai do estado dela e do que há no tile para onde ela foi, então a
 * tela mostra sempre o trabalho de verdade.
 */
public final class Labour {

    /** O que alguém está fazendo pela vila. */
    public enum Job { NONE, CHOP, MINE, SOW, REAP, BUILD, CARRY, ARM, FORGE, LEARN }

    private static final float CHOP_SECONDS = 4f;
    private static final float MINE_SECONDS = 5f;
    private static final float FIELD_SECONDS = 1.5f;
    /**
     * Plantar é mais demorado que ceifar: abrir o sulco, pôr a muda e firmá-la. Em segundo e meio ninguém via.
     * No mesmo tempo ele planta também os pedaços dos lados, e a vila não passa fome por isso.
     */
    private static final float SOW_SECONDS = 2.4f;

    /** O que sai de uma viagem, e quanto da pedra ela gasta. */
    private static final int LOG = 2;
    private static final int STONES = 2;
    private static final int ROCK_PER_TRIP = FloraMap.FULL / 5;
    /** Um veio de minério dá dez viagens. */
    private static final int ORE_PER_TRIP = FloraMap.FULL / 10;
    private static final int ORES = 2;

    /** A muda que o orelhudo deixa no lugar da árvore que cortou. */
    static final int SAPLING = 5;
    private static final int SHEAF = 1;

    /** Até onde da vila se vai buscar, e até onde da pessoa ela enxerga. */
    private static final int GATHER_TILES = 16;
    private static final int LOOK_TILES = 10;

    /** Com isto guardado, a vila para de buscar. */
    private static final int WOOD_GOAL = 24;

    /** Quem está quase pronto para ter filho não pega tarefa: senão a vila trabalha e acaba. */
    private static final float COURTING_SECONDS = 15f;

    private static final int MOST_BUILDERS = 3;

    /** De até onde se volta ao depósito para comer, e a fome que faz largar a carga. */
    private static final int MEAL_TILES = 10;
    private static final float TOO_HUNGRY = 0.7f;
    /** Antes desta fome, quem não acha refeição ainda procura no mato: o trigo enche o depósito. */
    private static final float REAPS_TO_EAT = 0.7f;

    /** O que a vila guarda para quem estiver com muita fome. */
    private static final int RESERVE = 20;

    /** Quem corta fica ao lado da árvore; quem planta, em cima da terra. */
    private static final float BESIDE_TILES = 0.95f;
    private static final float ON_TILE = 0.4f;

    private final Simulation simulation;
    private final World world;
    private final CreatureConfig config;
    private final CreaturePool pool;
    private final FloraMap flora;
    private final Villages villages;
    private final Works works;
    private final Crafts crafts;

    Labour(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.config = simulation.config();
        this.pool = simulation.creatures();
        this.flora = simulation.flora();
        this.villages = simulation.villages();
        this.works = simulation.works();
        this.crafts = simulation.crafts();
    }

    /** O que a pessoa está fazendo agora, a caminho ou já com a mão na massa. */
    public Job jobOf(Creature c) {
        return c.state == CreatureState.CARRYING ? Job.CARRY : isRaisingBridge(c) ? Job.BUILD
                : c.state == CreatureState.WORKING && c.targetTile >= 0 ? jobAt(c.targetTile, c) : Job.NONE;
    }

    /** O que esta pessoa faz ali: na bancada, um faz a peça e outro aprende. */
    private Job jobAt(int tile, Creature c) {
        Job job = jobAt(tile);
        return job == Job.FORGE && crafts.isFollowing(c, works.villageAt(tile)) ? Job.LEARN : job;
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
            return works.hasTool(works.villageAt(tile)) ? Job.ARM : Job.NONE;
        }
        if (works.placeAt(tile) == Works.Place.FORGE) {
            return Job.FORGE;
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
        if (c.factionId < 0 || c.soldier || !c.isAdult(config)) {
            return false;
        }
        // Quem está na hora de namorar não pega serviço, a não ser a roça, quando falta comida.
        boolean courting = c.reproductionCooldown < COURTING_SECONDS && !(c.reproductionCooldown > 0f && crafts.counts(c));
        int v = homeOf(c);
        if (v == Villages.NONE || villages.isUnderSiege(v) || works.depotOf(v) == Villages.NONE) {
            return false;
        }
        int tile = !courting ? jobIn(v, c) : isShortOfFood(v) ? fieldFor(v, c) : -1;
        if (tile < 0) {
            return false;
        }
        c.state = CreatureState.WORKING;
        c.targetTile = tile;
        c.work = 0f;
        return true;
    }

    /** Menos de uma refeição guardada para cada dois moradores. */
    private boolean isShortOfFood(int v) {
        return 2 * (works.stockOf(v, Works.Good.MEAL) + works.stockOf(v, Works.Good.GRAIN)) < villages.residentsOf(v);
    }

    /** Com fome e sem refeição guardada, quem tem trigo maduro perto colhe e come ali mesmo. */
    boolean reapsToEat(Creature c) {
        if (c.hunger < REAPS_TO_EAT || c.factionId < 0 || c.soldier || !c.isAdult(config) || c.cargo != Works.Good.NONE) {
            return false;
        }
        int v = homeOf(c);
        int tile = v == Villages.NONE || villages.isUnderSiege(v) ? -1 : fieldFor(v, c, true);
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
        if (!isSparing(v) && wantsTool(v, c) && isClear(c.tileX(), c.tileY(), works.depotOf(v))) {
            return works.depotOf(v);
        }
        // Sem nenhuma ferramenta guardada, a oficina vem antes da obra e da lavoura; com alguma, depois.
        int urgent = isSparing(v) || works.hasTool(v) ? Crafts.NONE : benchFor(v, c);
        if (urgent != Crafts.NONE) {
            return urgent;
        }
        // Com casa no chão, ninguém aumenta a que está inteira: confundia qual delas caiu.
        int site = isSparing(v) || villages.hasFallenHouse(v) || simulation.forces().grieves(villages.centerOf(v)) ? Villages.NONE : works.siteOf(v);
        if (site != Villages.NONE && isClear(c, site) && workersAt(site, c) < MOST_BUILDERS) {
            return site;
        }
        int field = fieldFor(v, c);
        if (field >= 0 || isSparing(v)) {
            return field;
        }
        int bench = benchFor(v, c);
        if (bench != Crafts.NONE) {
            return bench;
        }
        int ore = works.wantsOre(v) ? nearest(v, c, FloraMap.Kind.ORE) : -1;
        if (ore >= 0) {
            return ore;
        }
        float wood = works.stockOf(v, Works.Good.WOOD) / (float) WOOD_GOAL;
        float stone = works.stoneGoalOf(v) > 0 ? works.stockOf(v, Works.Good.STONE) / (float) works.stoneGoalOf(v) : 1f;
        int first = wood >= 1f && stone >= 1f ? -1
                : nearest(v, c, wood <= stone ? FloraMap.Kind.TREE : FloraMap.Kind.ROCK);
        if (first < 0 && Math.max(wood, stone) < 1f) {
            return nearest(v, c, wood <= stone ? FloraMap.Kind.ROCK : FloraMap.Kind.TREE);
        }
        return first;
    }

    private int benchFor(int v, Creature c) {
        int forge = works.forgeOf(v);
        return forge != Villages.NONE && isClear(c.tileX(), c.tileY(), standAt(forge, Job.FORGE, c))
                ? crafts.benchFor(v, c) : Crafts.NONE;
    }

    /** De mão vazia, qualquer ferramenta serve; quem tem a de pedra troca pela de ferro. */
    private boolean wantsTool(int v, Creature c) {
        return c.tool == Tool.NONE ? works.hasTool(v)
                : c.tool == Tool.STONE && works.stockOf(v, Works.Good.IRON) > 0;
    }

    /** Com fome e sem para onde ir, a vila larga a obra e a mata e só cuida da lavoura. */
    private boolean isSparing(int v) {
        return simulation.journeys().hardshipOf(v) != Journeys.Hardship.NONE;
    }

    /** O pedaço de lavoura mais perto que pede mão e não tem ninguém. */
    private int fieldFor(int v, Creature c) {
        return fieldFor(v, c, false);
    }

    private int fieldFor(int v, Creature c, boolean onlyRipe) {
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
                if ((job == Job.SOW && !onlyRipe || job == Job.REAP && (onlyRipe || !full)) && distance < bestDistance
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

    /** Como {@link #isClear(int, int, int)}, para quem também anda onde os outros não andam. */
    boolean isClear(Creature c, int to) {
        return isClear(c.tileX(), c.tileY(), to, false, c.species);
    }

    /** Dá para chegar ao lado: o que se quebra na beira da montanha não se pisa. */
    private boolean isClearBeside(int fromX, int fromY, int to) {
        return isClear(fromX, fromY, to, true);
    }

    private boolean isClear(int fromX, int fromY, int to, boolean beside) {
        return isClear(fromX, fromY, to, beside, Species.EARED);
    }

    private boolean isClear(int fromX, int fromY, int to, boolean beside, Species species) {
        int dx = to % world.width() - fromX;
        int dy = to / world.width() - fromY;
        int steps = Math.max(Math.abs(dx), Math.abs(dy)) * 2;
        for (int i = 1; i <= steps; i++) {
            int x = (int) (fromX + 0.5f + dx * i / (float) steps);
            int y = (int) (fromY + 0.5f + dy * i / (float) steps);
            if (!Simulation.canStand(species, world.tileAtUnsafe(x, y))) {
                return beside && world.index(x, y) == to;
            }
        }
        return true;
    }

    /**
     * Na oficina se fica à frente do forno, à vista: o mestre no meio, e quem
     * aprende ao lado. No campo e na mata, ao lado do que se corta: em cima
     * do trigo ou embaixo da árvore, a lâmina batia no vazio do tile vizinho.
     */
    private int standAt(int tile, Job job, Creature c) {
        if (job == Job.CHOP || job == Job.MINE || job == Job.SOW || job == Job.REAP) {
            int near = c.x < tile % world.width() + 0.5f ? -1 : 1;
            return canStandBeside(tile, near) && isClear(c, tile + near) ? tile + near
                    : canStandBeside(tile, -near) && isClear(c, tile - near) ? tile - near : tile;
        }
        int x = tile % world.width() - (job == Job.LEARN ? 1 : 0);
        int y = tile / world.width() + 1;
        return (job == Job.FORGE || job == Job.LEARN) && world.inBounds(x, y) && world.tileAtUnsafe(x, y).walkable()
                ? world.index(x, y) : tile;
    }

    private boolean canStandBeside(int tile, int side) {
        int x = tile % world.width() + side;
        int y = tile / world.width();
        if (!world.inBounds(x, y) || !world.tileAtUnsafe(x, y).walkable() || villages.villageAt(tile + side) != Villages.NONE) {
            return false;
        }
        Works.Place place = works.placeAt(tile + side);
        return place == Works.Place.NONE || place == Works.Place.FIELD;
    }

    // --------------------------------------------------------------- trabalhar

    void stepWorking(Creature c, float dt) {
        int tile = c.targetTile;
        Job job = c.soldier || tile < 0 ? Job.NONE : jobAt(tile, c);
        if (c.hunger >= config.hungerSeekThreshold && job != Job.REAP) {
            rest(c);
            c.state = CreatureState.SEEKING_FOOD;
            return;
        }
        if (job == Job.NONE) {
            rest(c);
            return;
        }
        if (job == Job.ARM && !wantsTool(works.villageAt(tile), c)) {
            rest(c);
            return;
        }
        int stand = standAt(tile, job, c);
        float reach = stand != tile || job == Job.SOW || job == Job.REAP ? ON_TILE : BESIDE_TILES;
        float dx = stand % world.width() + 0.5f - c.x;
        float dy = stand / world.width() + 0.5f - c.y;
        if (c.work == 0f && dx * dx + dy * dy > reach * reach) {
            if (simulation.dropsWorkForARuin(c, dt)) {
                return;
            }
            simulation.moveToTile(c, stand, dt);
            return;
        }
        float effort = dt * paceOf(c, job);
        c.work += effort;
        if (job != Job.ARM && job != Job.LEARN) {
            wear(c, dt);
        }
        switch (job) {
            case ARM:
                takeTool(works.villageAt(tile), c);
                rest(c);
                break;
            case FORGE:
            case LEARN:
                if (!crafts.step(works.villageAt(tile), c, dt)) {
                    rest(c);
                }
                break;
            case BUILD:
                works.hammer(works.villageOfSite(tile), effort);
                break;
            case CHOP:
                if (c.work >= CHOP_SECONDS) {
                    flora.harvest(tile, FloraMap.FULL);
                    if (c.species == Species.EARED || c.species == Species.CAPPED) {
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
                if (c.work >= SOW_SECONDS) {
                    works.sow(tile);
                    sowBeside(tile);
                    rest(c);
                }
                break;
            default:
                if (c.work >= FIELD_SECONDS && works.reap(tile)) {
                    if (c.hunger >= config.hungerSeekThreshold) {
                        c.hunger = config.hungerFullThreshold; // come ali mesmo, e ainda leva um feixe: sem isso o depósito secava
                        pickUp(c, Works.Good.GRAIN, SHEAF);
                        break;
                    }
                    pickUp(c, Works.Good.GRAIN, SHEAF);
                }
                break;
        }
    }

    /** Os pedaços nus dos dois lados, na mesma fileira. */
    private void sowBeside(int tile) {
        int x = tile % world.width();
        if (x > 0) {
            works.sow(tile - 1); // o que não é roça nua fica como está
        }
        if (x + 1 < world.width()) {
            works.sow(tile + 1);
        }
    }

    /** O ferro primeiro. A que ela tinha, se ainda serve, fica para outro. */
    private void takeTool(int v, Creature c) {
        Tool better = works.takeOut(v, Works.Good.IRON, 1) ? Tool.IRON
                : works.takeOut(v, Works.Good.FLINT, 1) ? Tool.STONE : Tool.NONE;
        if (better != Tool.NONE) {
            leaveTool(v, c);
            c.hold(better, better.edge);
        }
    }

    /** A ferramenta volta ao depósito se ainda aguenta metade do que aguentava; gasta demais, vai fora. */
    void leaveTool(int v, Creature c) {
        if (c.tool != Tool.NONE && c.edge >= c.tool.edge / 2f) {
            works.store(v, c.hasIron() ? Works.Good.IRON : Works.Good.FLINT, 1);
        }
        c.hold(Tool.NONE, 0f);
    }

    /** O uso gasta a ferramenta, até ela quebrar. */
    private static void wear(Creature c, float dt) {
        if (c.tool != Tool.NONE) {
            c.edge -= dt;
            if (c.edge <= 0f) {
                c.hold(Tool.NONE, 0f);
            }
        }
    }

    /** Cada povo tem mão boa para uma coisa, e a ferramenta ajuda em todas. */
    private static float paceOf(Creature c, Job job) {
        float skill = job == Job.CHOP ? c.species.chopping : job == Job.MINE ? c.species.mining
                : job == Job.BUILD ? c.species.building : c.species.farming;
        return skill * c.tool.pace;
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
