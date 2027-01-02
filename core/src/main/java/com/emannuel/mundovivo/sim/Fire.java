package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.ecology.FoodMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * O fogo que passa de tile em tile.
 *
 * <p>Só queima o que existe: árvore, arbusto, capim alto, lavoura crescida,
 * tenda, casa de madeira, depósito e moinho. Casa de pedra não pega. Onde
 * queimou fica cinza, que não pega fogo de novo até sumir; é ela, a água e o
 * chão pelado que fazem um incêndio parar. Medições:
 * docs/decisoes/0020-interface-e-poderes.md.
 */
public final class Fire {

    /** O que há no tile para queimar; zero é nada. */
    private static final int GRASS = 1;
    private static final int LOW = 2;
    private static final int TREE = 3;
    private static final int BUILDING = 4;

    /** Por segundo, a chance de o fogo passar para um vizinho, e quanto cada coisa queima. */
    private static final float[] CATCHES = {0f, 0.02f, 0.06f, 0.09f, 0.10f};
    private static final int[] BURN_SECONDS = {2, 3, 6, 10, 11};
    /** O mais que uma casa arde até cair. */
    public static final int HOUSE_SECONDS = 13;

    /** Fagulha alcança telhado a esta distância; o resto só pega encostado. */
    private static final int SPARK_TILES = 3;
    private static final float SPARK_CHANCE = 0.024f;

    /** Capim só pega com isto do que cabe no tile. */
    private static final float TALL_GRASS = 0.6f;
    private static final int CROP_BURNS = 30;

    static final float BURN_PER_SECOND = 0.25f;

    /** A cinza some em uns dois minutos; acima de {@link #SAFE_ASH}, não há o que queimar. */
    public static final int FRESH_ASH = 100;
    private static final int SAFE_ASH = 30;
    private static final int ROUND_SECONDS = 8;
    private static final int ASH_PER_ROUND = 6;

    /** De quantos tiles se foge do fogo. */
    private static final int FEAR_TILES = 2;

    private final Simulation simulation;
    private final World world;
    private final byte[] left;
    private final byte[] ash;

    /** Os tiles acesos, sem ordem. */
    private final int[] burning;
    private int count;
    private int cursor;

    /** O incêndio de agora, para a crônica: onde começou e o que levou. */
    private int origin;
    private Chronicle.Cause startedBy = Chronicle.Cause.PLAYER;
    private int trees;
    private int houses;

    private float awayX;
    private float awayY;

    Fire(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.left = new byte[world.tileCount()];
        this.ash = new byte[world.tileCount()];
        this.burning = new int[world.tileCount()];
    }

    // --------------------------------------------------------------- consultas

    public int count() {
        return count;
    }

    /** O tile aceso de número {@code index}, de 0 a {@link #count()} menos um. */
    public int burningAt(int index) {
        return burning[index];
    }

    /** Arde aqui ou num tile encostado. */
    boolean isBeside(int tile) {
        if (count == 0) {
            return false;
        }
        int x = tile % world.width();
        int y = tile / world.width();
        for (int row = Math.max(0, y - 1); row <= Math.min(world.height() - 1, y + 1); row++) {
            for (int column = Math.max(0, x - 1); column <= Math.min(world.width() - 1, x + 1); column++) {
                if (left[world.index(column, row)] > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isBurning(int tile) {
        return left[tile] > 0;
    }

    /** Por quantos segundos ainda queima. */
    public int secondsLeftAt(int tile) {
        return left[tile];
    }

    /** Quanto resta de cinza, de 0 a {@link #FRESH_ASH}. */
    public int ashAt(int tile) {
        return ash[tile];
    }

    /** Casa, de pé ou no chão. */
    boolean isBuilding(int tile) {
        return fuelAt(tile) == BUILDING || simulation.villages().ruins().levelAt(tile) != 0;
    }

    private int fuelAt(int tile) {
        int x = tile % world.width();
        int y = tile / world.width();
        TileType type = world.tileAtUnsafe(x, y);
        if (type.isWater() || ash[tile] > SAFE_ASH) {
            return 0;
        }
        if (simulation.villages().villageAt(tile) != Villages.NONE) {
            return simulation.villages().isStone(tile) ? 0 : BUILDING;
        }
        Works works = simulation.works();
        switch (works.placeAt(tile)) {
            case DEPOT:
            case MILL:
            case WATERMILL: return BUILDING;
            case FIELD: return works.growthAt(tile) >= CROP_BURNS ? LOW : 0;
            case FIRE:  return 0; // a roda de pedras segura o fogo dela
            default:    break;
        }
        FloraMap flora = simulation.flora();
        switch (flora.kindAt(tile)) {
            case TREE: return flora.growthAt(tile) >= FloraMap.YOUNG ? TREE : LOW;
            case BUSH: return LOW;
            case NONE: break;
            default:   return 0;
        }
        FoodMap food = simulation.foodMap();
        return type.walkable() && food.capacityAt(tile) > 0f
                && food.amountAt(tile) >= TALL_GRASS * food.capacityAt(tile) ? GRASS : 0;
    }

    // ---------------------------------------------------------------- mudanças

    boolean ignite(int tile) {
        return ignite(tile, Chronicle.Cause.PLAYER);
    }

    /**
     * @param cause quem acende: conta se não há outro fogo no mundo
     * @return se havia o que queimar
     */
    boolean ignite(int tile, Chronicle.Cause cause) {
        if (left[tile] > 0) {
            return true;
        }
        int fuel = fuelAt(tile);
        if (fuel == 0 || simulation.spells().keepsFireOut(tile)) {
            return false;
        }
        light(tile, cause, BURN_SECONDS[fuel] + simulation.rng().nextInt(3));
        return true;
    }

    /** O entulho de uma casa que acabou de cair: arde o bastante para os baldes chegarem. */
    boolean kindle(int tile, Chronicle.Cause cause) {
        if (left[tile] > 0) {
            return true;
        }
        if (simulation.spells().keepsFireOut(tile) || world.tileAtUnsafe(tile % world.width(), tile / world.width()).isWater()) {
            return false;
        }
        light(tile, cause, HOUSE_SECONDS);
        return true;
    }

    private void light(int tile, Chronicle.Cause cause, int seconds) {
        if (count == 0) {
            origin = tile;
            startedBy = cause;
            trees = 0;
            houses = 0;
        }
        left[tile] = (byte) seconds;
        burning[count++] = tile;
    }

    private static final int ALIGHT = 12;
    private final int[] alight = new int[ALIGHT];
    private int alightCount;

    /** Antes de a gente se mexer: que construções e que roças ardem agora. Sai do próprio fogo, e por isso não se salva. */
    void findHomes() {
        alightCount = 0;
        for (int i = 0; i < count && alightCount < ALIGHT; i++) {
            Works.Place place = simulation.works().placeAt(burning[i]);
            if (simulation.villages().villageAt(burning[i]) != Villages.NONE || place == Works.Place.DEPOT
                    || place == Works.Place.MILL || place == Works.Place.WATERMILL) {
                alight[alightCount++] = burning[i];
            }
        }
        // Depois das casas, a roça: é a comida da vila que está a arder.
        for (int i = 0; i < count && alightCount < ALIGHT; i++) {
            if (simulation.works().placeAt(burning[i]) == Works.Place.FIELD) {
                alight[alightCount++] = burning[i];
            }
        }
        // Por fim a mata e o capim à vista da vila: é por eles que o fogo entra, e ninguém planta ao lado de uma chama.
        for (int i = 0; i < Math.min(count, LOOKS_AT) && alightCount < ALIGHT; i++) {
            if (fuelAt(burning[i]) != BUILDING && simulation.works().placeAt(burning[i]) != Works.Place.FIELD && isByAHouse(burning[i])) {
                alight[alightCount++] = burning[i];
            }
        }
    }

    private static final int LOOKS_AT = 200;
    private static final int BY_A_HOUSE = 3;

    /** Até esta distância do meio da vila, o fogo na mata é problema dela. */
    private static final float IN_SIGHT_TILES = 10f;

    private boolean isByAHouse(int tile) {
        int x = tile % world.width();
        int y = tile / world.width();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (simulation.villages().exists(v) && simulation.villages().residentsOf(v) > 0
                    && simulation.villages().squaredDistance(v, x + 0.5f, y + 0.5f) <= IN_SIGHT_TILES * IN_SIGHT_TILES) {
                return true;
            }
        }
        for (int row = Math.max(0, y - BY_A_HOUSE); row <= Math.min(world.height() - 1, y + BY_A_HOUSE); row++) {
            for (int column = Math.max(0, x - BY_A_HOUSE); column <= Math.min(world.width() - 1, x + BY_A_HOUSE); column++) {
                int near = world.index(column, row);
                // A casa que acabou de cair também conta: é ali que a vila vai erguer de novo.
                if (simulation.villages().villageAt(near) != Villages.NONE || simulation.villages().ruins().levelAt(near) != 0 || simulation.customs().isStone(near)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** De onde se joga o balde: logo fora do alcance do medo. */
    private static final int[] SPOT_X = {-3, 3, -2, 2, -1, 1, -3, 3};
    private static final int[] SPOT_Y = {1, 1, 3, 3, 3, 3, 2, 2};
    /** Com o fogo largo, de um passo mais longe. */
    private static final int[] FAR_X = {-4, 4, -2, 2, -4, 4, 0, 0};
    private static final int[] FAR_Y = {1, 1, 4, 4, 3, 3, 4, 5};
    /** Por trás, quando a frente é brasa, água ou muro: melhor a água por cima do telhado do que nenhuma. */
    private static final int[] BACK_X = {-3, 3, -2, 2, -1, 1, -3, 3};
    private static final int[] BACK_Y = {-1, -1, -3, -3, -3, -3, -2, -2};
    private static final int[][] THROW_X = {SPOT_X, FAR_X, BACK_X};
    private static final int[][] THROW_Y = {SPOT_Y, FAR_Y, BACK_Y};
    private static final float NEAR_THROW = 3.2f;
    private static final float HELP_TILES = 15f;
    private static final float SPREADS_OUT = 1.5f;
    private static final float OUT_OF_SIGHT = 6f;
    /** Encher, erguer e jogar: um balde. */
    public static final float BUCKET_SECONDS = 1.5f;
    /** A chance de um balde só apagar um telhado: com vizinho por perto, a maior parte das casas se salva. */
    private static final float BUCKET_CHANCE = 0.075f;
    /** Trigo e mata cedem mais depressa: o primeiro balde quase sempre só abaixa as chamas, o segundo apaga. */
    private static final float FIRST_BUCKET_CHANCE = 0.2f;
    /** Apagado o fogo, fica um instante a ver o vapor subir. */
    private static final float BREATH_SECONDS = 1.8f;
    private static final int WET = 45;

    /** A construção em chamas que esta pessoa pode ajudar a apagar, a mais perto, ou -1. */
    private int homeToSave(Creature c) {
        int best = -1;
        float nearest = HELP_TILES;
        for (int i = 0; i < alightCount; i++) {
            // Cada um tem a sua preferência: todos no fogo mais perto, e a casa do outro lado ardia sem ninguém.
            float away = (float) Math.hypot(alight[i] % world.width() + 0.5f - c.x, alight[i] / world.width() + 0.5f - c.y)
                    + ((c.id >> 1) + alight[i]) % 3L * SPREADS_OUT;
            if (away >= nearest || left[alight[i]] <= 0) {
                continue;
            }
            int spot = spotFor(c, alight[i]);
            away += spot < 0 || isInPlainView(spot) ? 0f : OUT_OF_SIGHT; // primeiro o fogo em que se vê quem joga a água
            if (spot >= 0 && away < nearest) {
                nearest = away;
                best = alight[i];
            }
        }
        return best;
    }

    /** De onde esta pessoa joga água: cada uma no seu lugar, dos lados e à frente; se ali não dá pé, no seguinte. -1 se em nenhum. */
    private int spotFor(Creature c, int home) {
        // Quem já está ao alcance joga dali: o fogo anda, e correr atrás do lugar certo era nunca jogar.
        float reach = NEAR_THROW + (c.id >> 1 & 3L) * 0.4f;
        float dx = home % world.width() + 0.5f - c.x;
        float dy = home / world.width() + 0.5f - c.y;
        int here = dx * dx + dy * dy <= reach * reach ? spotAt(c.tileX(), c.tileY()) : -1;
        if (here >= 0 && isInPlainView(here)) {
            return here;
        }
        int hidden = here;
        for (int turn = 0; turn < THROW_X.length * SPOT_X.length; turn++) {
            int place = (int) ((c.id >> 1) + turn & 7L);
            int round = turn / SPOT_X.length;
            int spot = spotAt(home % world.width() + THROW_X[round][place], home / world.width() + THROW_Y[round][place]);
            if (spot >= 0 && isInPlainView(spot)) {
                return spot;
            }
            hidden = hidden < 0 ? spot : hidden;
        }
        return hidden; // atrás de um telhado, só quando não há outro lugar
    }

    /** À vista, e sem a casa grande na frente: ela tapa mais chão do que as outras, e a água saía de trás do telhado. */
    private boolean isInPlainView(int spot) {
        if (!simulation.isInSight(spot)) {
            return false;
        }
        int x = spot % world.width();
        int y = spot / world.width();
        for (int row = y; row <= Math.min(world.height() - 1, y + HALL_TILES); row++) {
            for (int column = Math.max(0, x - 2); column <= Math.min(world.width() - 1, x + 2); column++) {
                int near = world.index(column, row);
                int v = simulation.villages().villageAt(near);
                if (v != Villages.NONE && simulation.villages().centerOf(v) == near) {
                    return false;
                }
            }
        }
        return true;
    }

    private static final int HALL_TILES = 3;
    private static final int HEARTH_TILES = 2;

    /** Dali a água passaria pela fogueira da praça, ao lado ou logo atrás dela, e parecia que era ela que apagavam. */
    private boolean isByTheHearth(int x, int y) {
        for (int row = Math.max(0, y - HEARTH_TILES - 1); row <= y; row++) {
            for (int column = Math.max(0, x - HEARTH_TILES); column <= Math.min(world.width() - 1, x + HEARTH_TILES); column++) {
                if (simulation.works().placeAt(world.index(column, row)) == Works.Place.FIRE) {
                    return true;
                }
            }
        }
        return false;
    }

    private int spotAt(int x, int y) {
        if (!world.inBounds(x, y) || !world.tileAtUnsafe(x, y).isFirm() || simulation.villages().isDoorstep(world.index(x, y)) || simulation.customs().isStone(world.index(x, y)) || isByTheHearth(x, y)
                || simulation.forces().isEmber(x + 0.5f, y + 0.5f)) { // sobre a brasa ninguém para: ia, queimava o pé, voltava e tornava a ir
            return -1;
        }
        for (int row = Math.max(0, y - FEAR_TILES); row <= Math.min(world.height() - 1, y + FEAR_TILES); row++) {
            for (int column = Math.max(0, x - FEAR_TILES); column <= Math.min(world.width() - 1, x + FEAR_TILES); column++) {
                if (left[world.index(column, row)] > 0) {
                    return -1;
                }
            }
        }
        return world.index(x, y);
    }

    /** Aonde esta pessoa vai para jogar água, ou -1. */
    int callFor(Creature c) {
        int home = alightCount == 0 ? -1 : homeToSave(c);
        return home < 0 ? -1 : spotFor(c, home);
    }

    /** Esta pessoa larga tudo e corre para o incêndio com os baldes. Só olha. */
    public boolean runsToHelp(Creature c) {
        return alightCount > 0 && simulation.canHelp(c) && callFor(c) >= 0;
    }

    /** A construção em que esta pessoa está a jogar água agora, ou -1. Só olha. */
    public int dousedBy(Creature c) {
        if (alightCount == 0 || !simulation.canHelp(c)) {
            return -1;
        }
        int home = homeToSave(c);
        return home >= 0 && spotFor(c, home) == world.index(c.tileX(), c.tileY()) ? home : -1;
    }

    /**
     * Mais um tanto de água na construção que esta pessoa ajuda a apagar. O
     * tempo do balde fica em {@code work}, e a água só vale quando chega:
     * fogo que some antes disso parecia apagar-se sozinho.
     */
    void douse(Creature c, float dt) {
        int home = homeToSave(c);
        if (home < 0) {
            return;
        }
        if (c.targetTile != home) { // outro fogo, outro balde: o fôlego do anterior não conta como água neste
            c.targetTile = home;
            c.work = 0f;
        }
        boolean building = fuelAt(home) == BUILDING;
        float before = Math.max(0f, c.work);
        c.work = before + dt;
        if (!building) {
            left[home] = (byte) Math.max(left[home], HELD); // enquanto jogam água, não se consome sozinho
        }
        if ((int) (c.work / BUCKET_SECONDS) == (int) (before / BUCKET_SECONDS)) {
            return;
        }
        boolean second = c.work >= 2f * BUCKET_SECONDS;
        if (second) {
            c.work = 0f;
        }
        if (isRubble(home) && left[home] > HELD) { // alto, baixo, brasa: vê-se a água vencer o fogo aos poucos
            if (simulation.rng().chance(LOWERS_RUBBLE)) {
                left[home] = left[home] > LOWERED ? LOWERED : HELD;
            }
            return;
        }
        if (simulation.rng().chance(building ? BUCKET_CHANCE : second ? 1f : FIRST_BUCKET_CHANCE)) {
            c.work = BREATH_SECONDS;
            if (building) {
                water(home);
                return;
            }
            water(home);
            ash[home] = WET; // molhado não torna a pegar
            // O que arde encostado só abaixa: quatro chamas a sumir com um balde pareciam apagar-se sozinhas.
            int x = home % world.width();
            int y = home / world.width();
            for (int row = Math.max(0, y - 1); row <= Math.min(world.height() - 1, y + 1); row++) {
                for (int column = Math.max(0, x - 1); column <= Math.min(world.width() - 1, x + 1); column++) {
                    int near = world.index(column, row);
                    if (left[near] > LOWERED && fuelAt(near) != BUILDING) {
                        left[near] = LOWERED;
                    }
                }
            }
        } else if (!building) {
            left[home] = HELD; // abaixou
        }
    }

    /** Acabou de ajudar num incêndio e olha o vapor subir. Só olha. */
    public boolean catchesBreath(Creature c) {
        return c.species.isPerson() && c.state == CreatureState.WANDERING && c.work > 0f && dousedBy(c) < 0;
    }

    /** Segundos de fogo que restam ao que já levou água: chama baixa. */
    private static final byte HELD = 2;
    private static final byte LOWERED = 5;
    /** O entulho espera alto, e a chance de um balde o baixar um degrau: com um só balde de sorte, a água mal se via. */
    private static final byte WAITS = LOWERED + 1;
    private static final float LOWERS_RUBBLE = 0.5f;
    /** A chance, a cada segundo, de o entulho se consumir um pouco mesmo com gente a caminho: ninguém chega sempre. */
    private static final float GIVES_UP = 0.2f;

    private boolean isRubble(int tile) {
        return simulation.villages().ruins().levelAt(tile) != 0 && simulation.villages().villageAt(tile) == Villages.NONE;
    }

    /** O entulho arde até os baldes chegarem: apagava-se sozinho bem quando o primeiro vizinho punha o pé ali. */
    private boolean waitsForTheBuckets(int tile) {
        if (left[tile] > WAITS || !isRubble(tile)) {
            return false;
        }
        boolean called = false;
        for (int i = 0, n = simulation.population(); i < n; i++) {
            Creature c = simulation.creatures().activeAt(i);
            if (simulation.canHelp(c) && homeToSave(c) == tile) {
                if (dousedBy(c) == tile) {
                    return true;
                }
                called = true;
            }
        }
        return called && !simulation.rng().chance(GIVES_UP);
    }

    /** A chuva apaga; o que queimava fica chamuscado, mas de pé. */
    void water(int tile) {
        if (left[tile] > 0) {
            for (int i = 0; i < count; i++) {
                if (burning[i] == tile) {
                    if (fuelAt(tile) == BUILDING) {
                        ash[tile] = FRESH_ASH; // casa salva fica preta de fuligem, e não pega de novo tão cedo
                    }
                    putOut(i);
                    break;
                }
            }
            if (count == 0) {
                tellTheEnd();
            }
        }
    }

    /** Um calor que não chega a acender: só deixa o chão preto. */
    void scorchGround(int tile) {
        water(tile);
        ash[tile] = FRESH_ASH;
    }

    /** O chão do tile mudou. */
    void retile(int tile) {
        water(tile);
        ash[tile] = 0;
    }

    private void putOut(int index) {
        left[burning[index]] = 0;
        burning[index] = burning[--count];
    }

    // --------------------------------------------------------------- um segundo

    void update() {
        fadeAsh();
        if (count == 0) {
            return;
        }
        // De trás para frente: quem acende agora entra no fim e só queima no próximo segundo.
        for (int i = count - 1; i >= 0; i--) {
            int tile = burning[i];
            if (waitsForTheBuckets(tile)) {
                continue; // nem se consome nem passa adiante: a espera não pode custar a casa do vizinho
            }
            spreadFrom(tile);
            if (--left[tile] == 0) {
                putOut(i);
                consume(tile);
            }
        }
        if (count == 0) {
            tellTheEnd();
        }
    }

    /** O golpe revirou o chão e a vila está em cima: o fogo dele pega menos, e acaba enquanto ainda se olha para lá. */
    private static final float BY_A_CRATER = 0.3f;

    private void spreadFrom(int tile) {
        int x = tile % world.width();
        int y = tile / world.width();
        boolean bySky = simulation.forces().isMournful(x + 0.5f, y + 0.5f);
        for (int row = Math.max(0, y - SPARK_TILES); row <= Math.min(world.height() - 1, y + SPARK_TILES); row++) {
            for (int column = Math.max(0, x - SPARK_TILES); column <= Math.min(world.width() - 1, x + SPARK_TILES); column++) {
                int next = world.index(column, row);
                if (left[next] > 0) {
                    continue;
                }
                int fuel = fuelAt(next);
                boolean touching = Math.abs(row - y) <= 1 && Math.abs(column - x) <= 1;
                float chance = touching ? CATCHES[fuel] * simulation.climate().dryness(next) : fuel == BUILDING ? SPARK_CHANCE : 0f;
                chance *= bySky ? BY_A_CRATER : 1f;
                if (chance > 0f && simulation.rng().chance(chance)) {
                    ignite(next);
                }
            }
        }
    }

    /** O tile acabou de queimar: o que havia nele se foi, e o chão fica preto. */
    private void consume(int tile) {
        ash[tile] = FRESH_ASH;
        simulation.foodMap().consume(tile, Float.MAX_VALUE);
        if (simulation.flora().kindAt(tile) == FloraMap.Kind.TREE) {
            trees++;
        }
        switch (simulation.flora().kindAt(tile)) {
            case TREE:
            case BUSH: simulation.flora().clear(tile); break;
            default:   break;
        }
        if (simulation.villages().villageAt(tile) != Villages.NONE
                && !simulation.villages().isStone(tile)
                && simulation.villages().destroyHouse(tile, Chronicle.Cause.FIRE)) {
            houses++;
        }
        simulation.works().burn(tile);
    }

    private void tellTheEnd() {
        if (trees + houses > 0) {
            Chronicle.Entry entry = simulation.chronicle().write(
                    Chronicle.Kind.WILDFIRE, startedBy, Chronicle.NONE, origin);
            entry.village = simulation.villages().nameSeedNear(
                    origin % world.width() + 0.5f, origin / world.width() + 0.5f);
            entry.amount = trees;
            entry.otherAmount = houses;
        }
    }

    private void fadeAsh() {
        int slice = (ash.length + ROUND_SECONDS - 1) / ROUND_SECONDS;
        for (int i = 0; i < slice; i++) {
            ash[cursor] = (byte) Math.max(0, ash[cursor] - ASH_PER_ROUND);
            cursor = cursor + 1 == ash.length ? 0 : cursor + 1;
        }
    }

    // --------------------------------------------------------- quem está perto

    /** Fere quem está dentro do fogo. */
    void scorch(Creature c, float dt) {
        if (count > 0 && left[world.index(c.tileX(), c.tileY())] > 0) {
            c.applyDamage(BURN_PER_SECOND * dt, Creature.CAUSE_FIRE);
        }
    }

    /**
     * Para onde fugir, em {@link #awayX()} e {@link #awayY()}.
     *
     * @return se há fogo perto de {@code c}
     */
    public boolean threatens(Creature c) {
        if (count == 0) {
            return false;
        }
        awayX = 0f;
        awayY = 0f;
        boolean near = false;
        for (int y = Math.max(0, c.tileY() - FEAR_TILES);
                y <= Math.min(world.height() - 1, c.tileY() + FEAR_TILES); y++) {
            for (int x = Math.max(0, c.tileX() - FEAR_TILES);
                    x <= Math.min(world.width() - 1, c.tileX() + FEAR_TILES); x++) {
                if (left[world.index(x, y)] > 0) {
                    float dx = c.x - x - 0.5f;
                    float dy = c.y - y - 0.5f;
                    float weight = 1f / Math.max(0.1f, dx * dx + dy * dy);
                    awayX += dx * weight;
                    awayY += dy * weight;
                    near = true;
                }
            }
        }
        float length = (float) Math.sqrt(awayX * awayX + awayY * awayY);
        if (near && length < 0.01f) {
            awayX = (c.id & 1L) == 0L ? 1f : -1f; // cercado por igual: sai por um lado
            length = 1f;
        }
        awayX /= Math.max(length, 0.01f);
        awayY /= Math.max(length, 0.01f);
        return near;
    }

    float awayX() {
        return awayX;
    }

    float awayY() {
        return awayY;
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        out.writeInt(count);
        for (int i = 0; i < count; i++) {
            out.writeInt(burning[i]);
            out.writeByte(left[burning[i]]);
        }
        out.writeInt(origin);
        out.writeByte(startedBy.ordinal());
        out.writeInt(trees);
        out.writeInt(houses);
        out.writeInt(cursor);
        out.write(ash);
    }

    void readFrom(DataInput in, int version) throws IOException {
        int saved = in.readInt();
        require(saved >= 0 && saved <= burning.length);
        for (int i = 0; i < saved; i++) {
            int tile = in.readInt();
            byte seconds = in.readByte();
            require(tile >= 0 && tile < left.length && seconds > 0 && left[tile] == 0);
            left[tile] = seconds;
            burning[count++] = tile;
        }
        origin = in.readInt();
        if (version >= 13) {
            int cause = in.readByte();
            require(cause >= 0 && cause < Chronicle.Cause.VALUES.length);
            startedBy = Chronicle.Cause.VALUES[cause];
        }
        trees = in.readInt();
        houses = in.readInt();
        cursor = in.readInt();
        require(origin >= 0 && origin < left.length && trees >= 0 && houses >= 0
                && cursor >= 0 && cursor < ash.length);
        in.readFully(ash);
        for (byte a : ash) {
            require(a >= 0 && a <= FRESH_ASH);
        }
    }

    private static void require(boolean valid) throws IOException {
        if (!valid) {
            throw new IOException("fogo impossível no save");
        }
    }
}
