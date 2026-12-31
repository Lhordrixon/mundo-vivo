package com.emannuel.mundovivo.sim.ecology;

import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.noise.FractalNoise;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * O que há em cima de cada tile: árvore, arbusto, pedra ou minério.
 *
 * <p>Árvore e arbusto nascem de semente, crescem, morrem de velhos e voltam.
 * Pedra e minério não voltam: o que se tira acaba. A mata tem miolo fechado e
 * clareira porque cada tile tem uma vocação, sorteada uma vez com a chance que
 * um ruído largo dá ali. O que muda é o quanto dela está ocupado. Medições:
 * docs/decisoes/0018-natureza-viva.md.
 *
 * <p>Uma coisa por tile, em dois arrays. O mapa inteiro é visitado aos
 * poucos, uma fatia por segundo, e nada aloca depois da construção.
 */
public final class FloraMap {

    /** O que ocupa um tile. Novas só no fim: o número vai no save. */
    public enum Kind {
        NONE, TREE, BUSH, ROCK, ORE;

        static final Kind[] VALUES = values();
    }

    /** Planta adulta, arbusto com fruta madura, ou pedra inteira. */
    public static final int FULL = 100;

    /** Menor que isto é broto; menor que {@link #GROWN}, árvore nova. */
    public static final int YOUNG = 30;
    public static final int GROWN = 70;

    /** De quantos em quantos segundos cada tile é visitado. */
    static final int ROUND_SECONDS = 10;

    private static final int TREE_GROWTH = 4;
    private static final int BUSH_GROWTH = 5;

    /** Quanto sobra de um arbusto depois de colhido. */
    private static final int PICKED = 40;

    /** Chance por visita: a árvore adulta vive em média uma hora e meia. */
    private static final float TREE_DEATH = 1f / 550f;

    /** Chance de brotar por visita, com planta-mãe por perto e sem ela. */
    private static final float SPROUT = 0.02f;
    private static final float SPROUT_FAR = 0.0005f;

    /** Até onde uma planta conta como vizinha. */
    private static final int NEAR = 2;

    /** Fertilidade do chão que segura uma muda plantada. */
    private static final float SOIL_FOR_TREES = 0.15f;

    /** O que a chuva adianta no crescimento. */
    private static final int RAIN_GROWTH = 15;

    private final World world;
    private final byte[] kind;
    private final byte[] growth;

    /** A planta que pode nascer em cada tile, ou nenhuma. Sai do chão: não vai no save. */
    private final byte[] vocation;

    /** Quintal de casa: nada brota. Sai das vilas, então não vai no save. */
    private final boolean[] yard;

    private final FractalNoise soil;
    private int cursor;

    public FloraMap(World world) {
        this.world = world;
        int size = world.tileCount();
        kind = new byte[size];
        growth = new byte[size];
        vocation = new byte[size];
        yard = new boolean[size];
        soil = new FractalNoise(world.seed() ^ 0x501L, 2, 2f, 0.5f);
        for (int tile = 0; tile < size; tile++) {
            findVocation(tile);
        }
    }

    /** Cobre o mundo como se a natureza já estivesse aqui há muito tempo. */
    public void populate(Rng rng) {
        for (int tile = 0; tile < kind.length; tile++) {
            settle(tile, rng, rng.chance(0.85f) ? FULL : rng.range(10, FULL));
        }
    }

    /** Sorteia o que há em um tile vazio, com esta idade. */
    private void settle(int tile, Rng rng, int age) {
        if (vocation[tile] != 0) {
            put(tile, Kind.VALUES[vocation[tile]], age);
            return;
        }
        float roll = rng.nextFloat() * 100f;
        TileType type = typeAt(tile);
        if (roll < rockShare(type)) {
            put(tile, Kind.ROCK, FULL);
        } else if (roll - rockShare(type) < oreShare(type)) {
            put(tile, Kind.ORE, FULL);
        }
    }

    // --------------------------------------------------------------- consultas

    public Kind kindAt(int tile) {
        return Kind.VALUES[kind[tile]];
    }

    /** Quanto a planta já cresceu, ou quanto resta da pedra: de 0 a {@link #FULL}. */
    public int growthAt(int tile) {
        return growth[tile];
    }

    public boolean isRipe(int tile) {
        return kind[tile] == Kind.BUSH.ordinal() && growth[tile] >= FULL;
    }

    public int count(Kind wanted) {
        int total = 0;
        for (byte k : kind) {
            total += k == wanted.ordinal() ? 1 : 0;
        }
        return total;
    }

    // ---------------------------------------------------------------- mudanças

    /** Alguém comeu as frutas: o arbusto fica, e leva dois minutos para dar outras. */
    public void pick(int tile) {
        if (isRipe(tile)) {
            growth[tile] = PICKED;
        }
    }

    /**
     * Tira um pouco da árvore ou da pedra; quando não resta nada, o tile fica vazio.
     *
     * @return quanto saiu
     */
    public int harvest(int tile, int amount) {
        int taken = Math.min(growth[tile], amount);
        growth[tile] = (byte) (growth[tile] - taken);
        if (growth[tile] == 0) {
            kind[tile] = 0;
        }
        return taken;
    }

    /** O que veio do céu fica: minério, onde não há nada. */
    public void leaveOre(int tile) {
        if (!yard[tile]) {
            put(tile, Kind.ORE, FULL);
        }
    }

    public void clear(int tile) {
        put(tile, Kind.NONE, 0);
    }

    /** O tipo do chão mudou: o que não vive nele some, e nasce o que é dele. */
    public void retile(int tile, Rng rng) {
        findVocation(tile);
        clear(tile);
        if (!yard[tile]) {
            settle(tile, rng, rng.range(5, YOUNG));
        }
    }

    /** Alguém planta uma muda, mesmo onde ela não nasceria sozinha. @return se coube */
    public boolean plant(int tile, int age) {
        TileType type = typeAt(tile);
        if (kind[tile] != 0 || yard[tile] || !type.walkable() || type.fertility() < SOIL_FOR_TREES) {
            return false;
        }
        put(tile, Kind.TREE, age);
        return true;
    }

    /** A planta fica adulta, e o arbusto, com fruta, de uma vez. */
    public void ripen(int tile) {
        if (isPlant(tile)) {
            growth[tile] = (byte) FULL;
        }
    }

    /** Pedra solta onde não há nada, fora de quintal. */
    public void leaveRock(int tile) {
        if (!yard[tile] && kind[tile] == 0) {
            put(tile, Kind.ROCK, FULL);
        }
    }

    public void water(int tile) {
        if (isPlant(tile)) {
            growth[tile] = (byte) Math.min(FULL, growth[tile] + RAIN_GROWTH);
        }
    }

    /** As casas mudaram: chame {@link #addYard} para cada quintal de agora. */
    public void forgetYards() {
        java.util.Arrays.fill(yard, false);
    }

    /**
     * Quintal não tem árvore: o que havia é derrubado.
     *
     * @return se caiu uma árvore que já dava madeira
     */
    public boolean addYard(int tile) {
        boolean wood = kind[tile] == Kind.TREE.ordinal() && growth[tile] >= GROWN;
        yard[tile] = true;
        clear(tile);
        return wood;
    }

    /** Um segundo de natureza: a fatia da vez cresce, morre e brota. */
    public void update(Rng rng, Climate climate) {
        int slice = (kind.length + ROUND_SECONDS - 1) / ROUND_SECONDS;
        for (int i = 0; i < slice; i++) {
            visit(cursor, rng, climate);
            cursor = cursor + 1 == kind.length ? 0 : cursor + 1;
        }
    }

    private void visit(int tile, Rng rng, Climate climate) {
        if (kind[tile] == Kind.TREE.ordinal()) {
            if (growth[tile] < FULL) {
                growth[tile] = (byte) Math.min(FULL, growth[tile] + climate.growthOf(tile, TREE_GROWTH, rng));
            } else if (rng.chance(TREE_DEATH)) {
                clear(tile);
            }
        } else if (kind[tile] == Kind.BUSH.ordinal() && growth[tile] < FULL) {
            growth[tile] = (byte) Math.min(FULL, growth[tile] + climate.growthOf(tile, BUSH_GROWTH, rng));
        } else if (kind[tile] == 0 && vocation[tile] != 0 && !yard[tile]
                && rng.chance(hasNeighbour(tile) ? SPROUT : SPROUT_FAR) && climate.growthAt(tile) > 0.5f) {
            put(tile, Kind.VALUES[vocation[tile]], 1);
        }
    }

    /** Há por perto uma planta igual à que nasceria aqui, para dar semente? */
    private boolean hasNeighbour(int tile) {
        int width = world.width();
        int x = tile % width;
        int y = tile / width;
        for (int row = Math.max(0, y - NEAR); row <= Math.min(world.height() - 1, y + NEAR); row++) {
            for (int column = Math.max(0, x - NEAR); column <= Math.min(width - 1, x + NEAR); column++) {
                if (kind[row * width + column] == vocation[tile]) {
                    return true;
                }
            }
        }
        return false;
    }

    private void put(int tile, Kind what, int amount) {
        kind[tile] = (byte) what.ordinal();
        growth[tile] = (byte) amount;
    }

    private boolean isPlant(int tile) {
        return kind[tile] == Kind.TREE.ordinal() || kind[tile] == Kind.BUSH.ordinal();
    }

    // ------------------------------------------------------------ o que cabe

    private TileType typeAt(int tile) {
        return world.tileAtUnsafe(tile % world.width(), tile / world.width());
    }

    private void findVocation(int tile) {
        // De quase nada na clareira a quase tudo no miolo.
        float thick = soil.fbm01(tile % world.width() / 7.3f + 0.13f, tile / world.width() / 7.3f + 0.37f);
        float wood = Math.max(0f, Math.min(1f, (thick - 0.36f) * 3.6f));
        TileType type = typeAt(tile);
        int luck = luckOf(tile);
        int trees = treeShare(type, wood);
        vocation[tile] = (byte) (luck < trees ? Kind.TREE : luck < trees + bushShare(type) ? Kind.BUSH
                : Kind.NONE).ordinal();
    }

    /** De 0 a 99, fixo por tile e por mundo. */
    private int luckOf(int tile) {
        int h = (int) (world.seed() ^ world.seed() >>> 32) ^ tile * 0x9E3779B9;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        h = (h ^ h >>> 13) * 0xC2B2AE35;
        return ((h ^ h >>> 16) & 0xFFFF) * 100 >>> 16;
    }

    private static int treeShare(TileType type, float wood) {
        switch (type) {
            case FOREST:    return Math.round(wood * 62f);
            case JUNGLE:    return Math.round(12f + wood * 60f);
            case TAIGA:     return Math.round(5f + wood * 58f);
            case SNOW:      return Math.round(wood * 20f);
            case TUNDRA:    return Math.round(wood * 11f);
            case GRASSLAND: return Math.round(wood * 12f);
            case SAVANNA:   return Math.round(2f + wood * 11f);
            case SWAMP:     return Math.round(5f + wood * 17f);
            case DESERT:    return 4;
            case BEACH:     return 7;
            case ROCK:      return 3;
            default:        return 0;
        }
    }

    private static int bushShare(TileType type) {
        switch (type) {
            case FOREST:
            case GRASSLAND:
            case SAVANNA: return 4;
            case JUNGLE:  return 7;
            case SWAMP:   return 9;
            case TUNDRA:  return 3;
            default:      return 0;
        }
    }

    private static float rockShare(TileType type) {
        switch (type) {
            case ROCK:      return 17f;
            case MOUNTAIN:  return 13f;
            case SNOW_PEAK: return 10f;
            case TUNDRA:
            case TAIGA:     return 3f;
            case DESERT:
            case SNOW:      return 2f;
            case SAVANNA:   return 1.5f;
            case GRASSLAND:
            case FOREST:    return 1f;
            default:        return 0f;
        }
    }

    private static float oreShare(TileType type) {
        return type == TileType.ROCK ? 3f : type == TileType.MOUNTAIN ? 3f : 0f;
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(cursor);
        out.write(kind);
        out.write(growth);
    }

    public void readFrom(DataInput in) throws IOException {
        cursor = in.readInt();
        in.readFully(kind);
        in.readFully(growth);
        boolean valid = cursor >= 0 && cursor < kind.length;
        for (int tile = 0; tile < kind.length && valid; tile++) {
            valid = kind[tile] >= 0 && kind[tile] < Kind.VALUES.length
                    && growth[tile] >= 0 && growth[tile] <= FULL;
        }
        if (!valid) {
            throw new IOException("natureza impossível no save");
        }
    }
}
