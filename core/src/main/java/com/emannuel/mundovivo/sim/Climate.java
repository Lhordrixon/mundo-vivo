package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.ecology.FoodMap;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * O céu: dia e noite, estações, nuvens que andam e molham ou nevam, e o
 * quanto cada tile está úmido ou coberto de neve.
 *
 * <p>É daqui que sai o ritmo da comida e da mata: planta cresce na terra
 * molhada e quente, e quase para debaixo de neve. A hora e a estação saem do
 * relógio do mundo, então não vão no save. Ver
 * docs/decisoes/0022-mundo-que-muda.md.
 */
public final class Climate {

    public enum Season {
        SPRING, SUMMER, AUTUMN, WINTER;

        static final Season[] VALUES = values();
    }

    /** Uma estação dura quase uma geração, e um dia inteiro cabe em um minuto. */
    public static final float SEASON_SECONDS = 90f;
    public static final float DAY_SECONDS = 60f;

    /** As partes do dia: o mundo começa de manhã. */
    private static final float DUSK = 0.62f;
    private static final float NIGHT = 0.72f;
    private static final float DAWN = 0.92f;

    /** Terra fria, onde sempre neva no inverno; amena; e quente, onde nunca neva. */
    private enum Zone { COLD, MILD, HOT }

    /** Quanto a planta cresce em cada estação. Um pouco acima de 1 na média: o inverno custa mais do que o verão devolve. */
    private static final float[][] GROWTH = {
            {1.40f, 1.60f, 0.90f, 0.45f},
            {1.35f, 1.25f, 1.00f, 0.65f},
            {1.10f, 1.00f, 1.00f, 1.00f},
    };

    /** O chão seco dá menos, o molhado dá mais; um quarto úmido, o de sempre. */
    private static final float DRY_GROWTH = 0.90f;
    private static final float WET_GROWTH = 0.80f;
    private static final float SNOW_STOPS = 0.50f;

    /** Quantas nuvens grandes cada estação quer no céu. */
    private static final int[] CLOUDS = {5, 3, 5, 5};
    public static final int MOST_CLOUDS = 6;
    private static final float NEW_CLOUD = 0.10f;
    private static final int SMALLEST = 16;
    private static final int LARGEST = 30;
    private static final int SHORTEST_LIFE = 50;
    private static final int LONGEST_LIFE = 110;

    /** A nuvem engrossa e some devagar. */
    private static final float FADE_SECONDS = 8f;

    /** Um tile é visitado a cada tantos segundos. */
    private static final int ROUND_SECONDS = 4;
    private static final int RAIN_PER_ROUND = 22;
    private static final int DRYING_PER_ROUND = 2;
    private static final int SNOW_PER_ROUND = 18;
    private static final int FROST_PER_ROUND = 5;
    private static final int THAW_PER_ROUND = 9;

    /** Até onde a geada do inverno cobre sozinha, sem nuvem. */
    private static final int COLD_FROST = 70;
    private static final int MILD_FROST = 34;

    /** Terra junto do rio nunca seca abaixo disto. */
    private static final int BANK = 75;
    private static final int BANK_TILES = 2;

    /** A chuva da nuvem apaga o fogo com esta chance por segundo. */
    private static final float DOUSING = 0.35f;
    /** Embaixo do telhado a chuva custa a chegar: dá tempo de a vizinhança vir com os baldes. */
    private static final float ROOF_DOUSING = 0.07f;

    public static final int FULL = 100;

    /** Neve a partir da qual se anda devagar. */
    private static final int DEEP_SNOW = 45;

    private final World world;
    private final FoodMap food;
    private final byte[] wet;
    private final byte[] snow;

    /** Sorteador só do céu: o tempo que faz não muda a sorte de ninguém. */
    private final Rng sky;
    private Waters waters;

    private final float[] cloudX = new float[MOST_CLOUDS];
    private final float[] cloudY = new float[MOST_CLOUDS];
    private final float[] cloudReach = new float[MOST_CLOUDS];
    private final float[] cloudSpeed = new float[MOST_CLOUDS];
    private final float[] cloudAge = new float[MOST_CLOUDS];

    /** Quantos segundos a nuvem dura; zero é vaga. */
    private final float[] cloudLife = new float[MOST_CLOUDS];

    private float seconds;
    private int cursor;

    public Climate(World world, FoodMap food) {
        this.world = world;
        this.food = food;
        this.wet = new byte[world.tileCount()];
        this.snow = new byte[world.tileCount()];
        this.sky = new Rng(world.seed() ^ 0x5C1EL);
    }

    /** Daqui em diante, leito seco não molha a margem. */
    void follow(Waters waters) {
        this.waters = waters;
    }

    /** O céu de um mundo que ainda não o tinha: o novo, e o salvo antes de ele existir. */
    void begin(float now) {
        seconds = now;
        for (int tile = 0; tile < wet.length; tile++) {
            boolean dry = typeAt(tile) == TileType.DESERT || typeAt(tile) == TileType.SAVANNA;
            wet[tile] = (byte) Math.max(dry ? 30 : 50, isBank(tile) ? BANK : 0);
            snow[tile] = (byte) frostAt(tile);
            tellTheFood(tile);
        }
        while (cloudCount() < CLOUDS[season().ordinal()]) {
            gather(sky.range(FADE_SECONDS, SHORTEST_LIFE / 2f));
        }
    }

    void setTime(float now) {
        seconds = now;
    }

    // ----------------------------------------------------------------- relógio

    public Season season() {
        return Season.VALUES[(int) (seconds / SEASON_SECONDS) % Season.VALUES.length];
    }

    /** Quanto da estação já passou, de 0 a 1. */
    public float seasonProgress() {
        return seconds / SEASON_SECONDS % 1f;
    }

    /** A hora, de 0 (nascer do sol) a 1. */
    public float hour() {
        return seconds / DAY_SECONDS % 1f;
    }

    /** De 0, noite fechada, a 1, dia claro. */
    public float daylight() {
        float hour = hour();
        if (hour < DUSK) {
            return 1f;
        }
        return hour < NIGHT ? (NIGHT - hour) / (NIGHT - DUSK) : hour < DAWN ? 0f : (hour - DAWN) / (1f - DAWN);
    }

    /** Do entardecer ao fim da noite: quem está à toa se recolhe antes de escurecer. */
    boolean isLate(long id) {
        return hour() > NIGHT - TURNS_IN && hour() < DAWN || isBedtime(id);
    }

    private static final float TURNS_IN = 0.05f;

    /** De noite, com a hora de deitar e de acordar um pouco diferente para cada um. */
    boolean isBedtime(long id) {
        float late = (id * 0x9E3779B1L >>> 8 & 0xFF) / 255f * 0.05f;
        return hour() > NIGHT + late && hour() < DAWN + late;
    }

    // ------------------------------------------------------------------- nuvens

    /** Se a vaga de número {@code i}, até {@link #MOST_CLOUDS}, tem uma nuvem. */
    public boolean hasCloud(int i) {
        return cloudLife[i] > 0f;
    }

    /** O meio da nuvem, em tiles. */
    public float cloudX(int i) {
        return cloudX[i];
    }

    public float cloudY(int i) {
        return cloudY[i];
    }

    public float cloudReach(int i) {
        return cloudReach[i];
    }

    /** De 0 a 1: ela se forma e se desfaz aos poucos. */
    public float cloudStrength(int i) {
        return Math.max(0f, Math.min(1f, Math.min(cloudAge[i], cloudLife[i] - cloudAge[i]) / FADE_SECONDS));
    }

    /** Desfaz as nuvens de agora. Para os testes que precisam de tempo firme. */
    void clearSky() {
        java.util.Arrays.fill(cloudLife, 0f);
    }

    /** Põe aqui uma nuvem já formada. */
    void coverWithCloud(int x, int y) {
        clearSky();
        gather(FADE_SECONDS);
        cloudX[0] = x;
        cloudY[0] = y;
        cloudReach[0] = LARGEST;
        cloudSpeed[0] = 0f;
        cloudLife[0] = LONGEST_LIFE;
    }

    private int cloudCount() {
        int count = 0;
        for (float life : cloudLife) {
            count += life > 0f ? 1 : 0;
        }
        return count;
    }

    private void gather(float age) {
        for (int i = 0; i < MOST_CLOUDS; i++) {
            if (cloudLife[i] == 0f) {
                cloudLife[i] = sky.range(SHORTEST_LIFE, LONGEST_LIFE);
                cloudAge[i] = age;
                cloudReach[i] = Math.min(sky.range(SMALLEST, LARGEST), world.width() / 6f);
                cloudX[i] = sky.nextInt(world.width());
                cloudY[i] = sky.nextInt(world.height());
                cloudSpeed[i] = sky.range(0.25f, 0.7f) * (sky.chance(0.5f) ? 1f : -1f);
                return;
            }
        }
    }

    /** Está debaixo de uma nuvem que já engrossou? */
    public boolean isUnderCloud(int x, int y) {
        for (int i = 0; i < MOST_CLOUDS; i++) {
            float dx = x + 0.5f - cloudX[i];
            float dy = (y + 0.5f - cloudY[i]) * 1.4f; // nuvem é mais larga que alta
            if (cloudLife[i] > 0f && dx * dx + dy * dy < cloudReach[i] * cloudReach[i]
                    && cloudStrength(i) > 0.5f) {
                return true;
            }
        }
        return false;
    }

    /** O que cai de uma nuvem aqui e agora é neve? */
    public boolean snowsAt(int x, int y) {
        Zone zone = zoneOf(world.tileAtUnsafe(x, y));
        return zone == Zone.COLD && season() != Season.SUMMER || zone == Zone.MILD && season() == Season.WINTER;
    }

    // --------------------------------------------------------------- um segundo

    void update(Fire fire, Forces forces) {
        for (int i = 0; i < MOST_CLOUDS; i++) {
            if (cloudLife[i] > 0f) {
                cloudX[i] += cloudSpeed[i];
                cloudAge[i] += 1f;
                if (cloudAge[i] >= cloudLife[i]) {
                    cloudLife[i] = 0f;
                }
            }
        }
        if (cloudCount() < CLOUDS[season().ordinal()] && sky.chance(NEW_CLOUD)) {
            gather(0f);
        }
        for (int i = fire.count() - 1; i >= 0; i--) {
            int tile = fire.burningAt(i);
            if (isUnderCloud(tile % world.width(), tile / world.width())
                    && !forces.isFreshStrike(tile) // pedra em brasa não se apaga com chuva: quem apaga é a vila
                    && sky.chance(fire.isBuilding(tile) ? ROOF_DOUSING : DOUSING)) {
                fire.water(tile);
            }
        }
        int slice = (wet.length + ROUND_SECONDS - 1) / ROUND_SECONDS;
        for (int i = 0; i < slice; i++) {
            visit(cursor, forces);
            cursor = cursor + 1 == wet.length ? 0 : cursor + 1;
        }
    }

    private void visit(int tile, Forces forces) {
        int x = tile % world.width();
        int y = tile / world.width();
        TileType type = world.tileAtUnsafe(x, y);
        if (type.isWater()) {
            snow[tile] = 0;
            return;
        }
        if (type == TileType.LAVA) {
            snow[tile] = 0;
            wet[tile] = 0;
            if (isUnderCloud(x, y)) {
                forces.water(tile);
            }
            return;
        }
        boolean cloudy = isUnderCloud(x, y);
        boolean freezing = snowsAt(x, y);
        int frost = frostAt(tile);
        if (freezing && cloudy) {
            snow[tile] = (byte) Math.min(FULL, snow[tile] + SNOW_PER_ROUND);
        } else if (snow[tile] < frost) {
            snow[tile] = (byte) Math.min(frost, snow[tile] + FROST_PER_ROUND);
        } else if (!freezing && snow[tile] > 0) {
            snow[tile] = (byte) Math.max(0, snow[tile] - THAW_PER_ROUND);
            wet[tile] = (byte) Math.min(FULL, wet[tile] + DRYING_PER_ROUND + 1); // a neve que derrete molha
        }
        if (cloudy && !freezing) {
            wet[tile] = (byte) Math.min(FULL, wet[tile] + RAIN_PER_ROUND);
        } else {
            wet[tile] = (byte) Math.max(isBank(tile) ? BANK : 0, wet[tile] - DRYING_PER_ROUND);
        }
        tellTheFood(tile);
    }

    private void tellTheFood(int tile) {
        food.setPace(tile, growthAt(tile));
    }

    /** A neve que o inverno põe sem nuvem nenhuma. */
    private int frostAt(int tile) {
        if (season() != Season.WINTER) {
            return 0;
        }
        TileType type = typeAt(tile);
        Zone zone = zoneOf(type);
        return type.isWater() || zone == Zone.HOT ? 0 : zone == Zone.COLD ? COLD_FROST : MILD_FROST;
    }

    private boolean isBank(int tile) {
        int x = tile % world.width();
        int y = tile / world.width();
        for (int d = 1; d <= BANK_TILES; d++) {
            if (isRiver(x + d, y) || isRiver(x - d, y) || isRiver(x, y + d) || isRiver(x, y - d)) {
                return true;
            }
        }
        return false;
    }

    private boolean isRiver(int x, int y) {
        return world.inBounds(x, y) && world.tileAtUnsafe(x, y) == TileType.RIVER
                && (waters == null || waters.isWet(world.index(x, y)));
    }

    // ----------------------------------------------------------------- efeitos

    /** Quanto a terra está molhada, de 0 a {@link #FULL}. */
    public int wetAt(int tile) {
        return wet[tile];
    }

    /** Quanta neve cobre o tile, de 0 a {@link #FULL}. */
    public int snowAt(int tile) {
        return snow[tile];
    }

    /** O ritmo das plantas aqui e agora; 1 é o normal. */
    public float growthAt(int tile) {
        return GROWTH[zoneOf(typeAt(tile)).ordinal()][season().ordinal()]
                * (DRY_GROWTH + WET_GROWTH * wet[tile] / FULL) * (1f - SNOW_STOPS * snow[tile] / FULL);
    }

    /** O mesmo {@code amount} por visita no ritmo de agora: a fração que sobra vira sorte. */
    public int growthOf(int tile, int amount, Rng rng) {
        return (int) (amount * growthAt(tile) + rng.nextFloat());
    }

    /** Quanto o fogo pega aqui: mata molhada ou com neve quase não queima. */
    float dryness(int tile) {
        return (1.4f - 0.8f * wet[tile] / FULL) * (1f - 0.8f * snow[tile] / FULL);
    }

    boolean isDeepSnow(int tile) {
        return snow[tile] >= DEEP_SNOW;
    }

    /** O jogador fez chover aqui. */
    void soak(int tile) {
        wet[tile] = FULL;
        snow[tile] = 0;
        tellTheFood(tile);
    }

    /** Um frio que não é do tempo: neve funda aqui, já. */
    void freeze(int tile) {
        if (snow[tile] < FULL) {
            snow[tile] = (byte) FULL;
            tellTheFood(tile);
        }
    }

    void retile(int tile) {
        snow[tile] = (byte) Math.min(snow[tile], frostAt(tile));
        tellTheFood(tile);
    }

    private TileType typeAt(int tile) {
        return world.tileAtUnsafe(tile % world.width(), tile / world.width());
    }

    private static Zone zoneOf(TileType type) {
        switch (type) {
            case TAIGA:
            case TUNDRA:
            case SNOW:
            case SNOW_PEAK: return Zone.COLD;
            case GRASSLAND:
            case FOREST:
            case SWAMP:
            case ROCK:
            case MOUNTAIN:  return Zone.MILD;
            default:        return Zone.HOT;
        }
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        out.writeLong(sky.state());
        out.writeInt(cursor);
        out.write(wet);
        out.write(snow);
        for (int i = 0; i < MOST_CLOUDS; i++) {
            out.writeFloat(cloudX[i]);
            out.writeFloat(cloudY[i]);
            out.writeFloat(cloudReach[i]);
            out.writeFloat(cloudSpeed[i]);
            out.writeFloat(cloudAge[i]);
            out.writeFloat(cloudLife[i]);
        }
        for (int tile = 0; tile < wet.length; tile++) {
            out.writeFloat(food.paceAt(tile)); // o de cada tile é de quando ele foi visitado
        }
    }

    void readFrom(DataInput in, float now) throws IOException {
        seconds = now;
        sky.state(in.readLong());
        cursor = in.readInt();
        in.readFully(wet);
        in.readFully(snow);
        boolean valid = cursor >= 0 && cursor < wet.length;
        for (int i = 0; i < MOST_CLOUDS; i++) {
            cloudX[i] = in.readFloat();
            cloudY[i] = in.readFloat();
            cloudReach[i] = in.readFloat();
            cloudSpeed[i] = in.readFloat();
            cloudAge[i] = in.readFloat();
            cloudLife[i] = in.readFloat();
            valid &= Math.abs(cloudX[i]) < 1e5f && Math.abs(cloudY[i]) < 1e5f && Math.abs(cloudSpeed[i]) < 10f
                    && cloudReach[i] >= 0f && cloudReach[i] < 1e4f && cloudAge[i] >= 0f && cloudLife[i] >= 0f
                    && cloudLife[i] <= LONGEST_LIFE;
        }
        for (int tile = 0; tile < wet.length; tile++) {
            float pace = in.readFloat();
            valid &= wet[tile] >= 0 && wet[tile] <= FULL && snow[tile] >= 0 && snow[tile] <= FULL
                    && pace >= 0f && pace < 10f;
            food.setPace(tile, pace);
        }
        if (!valid) {
            throw new IOException("céu impossível no save");
        }
    }
}
