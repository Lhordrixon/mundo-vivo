package com.emannuel.mundovivo.sim.world;

import com.emannuel.mundovivo.sim.noise.FractalNoise;

/**
 * Abre os rios de um mundo novo: a água que cai em cada tile desce pelo
 * vizinho mais baixo até o mar, e onde passa muita há um rio.
 *
 * <p>Começa pelo mar e sobe a terra do ponto mais baixo para o mais alto.
 * Assim todo tile sabe por onde a água dele sai, e nenhum rio morre num
 * buraco no meio do caminho. Ver docs/decisoes/0022-mundo-que-muda.md.
 */
final class Rivers {

    /** O ruído que entorta o rio: sem ele, a planície lisa dá rio em linha reta. */
    private static final float MEANDER = 0.08f;
    private static final float MEANDER_TILES = 9f;

    /** Um rio com tantas vezes a água do mais fino tem dois tiles de largura. */
    private static final float WIDE = 4.5f;

    private final World world;
    private final int width;
    private final float[] height;

    /** Por onde sai a água de cada tile, e a ordem do mar para o alto. */
    private final int[] below;
    private final int[] order;
    private int reached;

    /** Fila de prioridade: os tiles da borda, o mais baixo em cima. */
    private final int[] heap;
    private int heapSize;

    private Rivers(World world) {
        this.world = world;
        this.width = world.width();
        int size = world.tileCount();
        height = new float[size];
        below = new int[size];
        order = new int[size];
        heap = new int[size];
    }

    /** @param rain quanta terra precisa escoar por um tile para ele virar rio, em tiles */
    static void carve(World world, float rain) {
        if (rain > 0f) {
            new Rivers(world).run(rain);
        }
    }

    private void run(float rain) {
        FractalNoise bends = new FractalNoise(world.seed() ^ 0x21FEL, 3, 2f, 0.5f);
        for (int tile = 0; tile < height.length; tile++) {
            int x = tile % width;
            int y = tile / width;
            height[tile] = world.rawElevation()[tile]
                    + MEANDER * bends.fbm01(x / MEANDER_TILES + 0.31f, y / MEANDER_TILES + 0.17f);
            below[tile] = -1;
        }
        climbFromTheSea();
        float[] water = new float[height.length];
        // Do alto para o mar: quando chega a vez de um tile, tudo que cai nele já caiu.
        for (int i = reached - 1; i >= 0; i--) {
            int tile = order[i];
            water[tile] += rainOn(typeAt(tile));
            if (below[tile] != tile) {
                water[below[tile]] += water[tile];
            }
        }
        boolean[] flows = new boolean[height.length];
        for (int i = reached - 1; i >= 0; i--) {
            int tile = order[i];
            // Depois de nascer ele não para: se há pedra no caminho, corta a pedra.
            if (typeAt(tile).isLand() && (flows[tile] || water[tile] >= rain && canHold(tile))) {
                flows[below[tile]] = true;
                set(tile, TileType.RIVER);
                if (water[tile] >= rain * WIDE) {
                    widen(tile);
                }
            }
        }
        greenTheBanks();
    }

    private void climbFromTheSea() {
        for (int tile = 0; tile < height.length; tile++) {
            if (typeAt(tile).isWater()) {
                below[tile] = tile;
                push(tile);
            }
        }
        while (heapSize > 0) {
            int tile = pop();
            order[reached++] = tile;
            int x = tile % width;
            int y = tile / width;
            reach(x + 1, y, tile);
            reach(x - 1, y, tile);
            reach(x, y + 1, tile);
            reach(x, y - 1, tile);
        }
    }

    private void reach(int x, int y, int from) {
        if (!world.inBounds(x, y) || below[world.index(x, y)] >= 0) {
            return;
        }
        int tile = world.index(x, y);
        below[tile] = from;
        // Um buraco enche até a beira por onde transborda.
        height[tile] = Math.max(height[tile], height[from] + 1e-5f);
        push(tile);
    }

    /** O rio nasce no pé da montanha: em cima dela, a água ainda é um fio. */
    private boolean canHold(int tile) {
        TileType type = typeAt(tile);
        return type.walkable() && type != TileType.ROCK;
    }

    private void widen(int tile) {
        int x = tile % width;
        int y = tile / width;
        boolean sideways = below[tile] == tile + width || below[tile] == tile - width;
        int other = sideways ? (x + 1 < width ? tile + 1 : tile) : (y + 1 < world.height() ? tile + width : tile);
        if (canHold(other)) {
            set(other, TileType.RIVER);
        }
    }

    /** À beira d'água a areia vira savana, e a savana, campo. */
    private void greenTheBanks() {
        for (int tile = 0; tile < height.length; tile++) {
            TileType type = typeAt(tile);
            if (type == TileType.DESERT && riverWithin(tile, 2)) {
                set(tile, TileType.SAVANNA);
            } else if (type == TileType.SAVANNA && riverWithin(tile, 1)) {
                set(tile, TileType.GRASSLAND);
            }
        }
    }

    private boolean riverWithin(int tile, int reach) {
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int x = tile % width + dx;
                int y = tile / width + dy;
                if (world.inBounds(x, y) && world.tileAtUnsafe(x, y) == TileType.RIVER) {
                    return true;
                }
            }
        }
        return false;
    }

    private static float rainOn(TileType type) {
        switch (type) {
            case DESERT:    return 0.15f;
            case SAVANNA:   return 0.5f;
            case JUNGLE:
            case SWAMP:     return 1.5f;
            case ROCK:
            case MOUNTAIN:
            case SNOW_PEAK: return 2f;
            default:        return 1f;
        }
    }

    private TileType typeAt(int tile) {
        return world.tileAtUnsafe(tile % width, tile / width);
    }

    private void set(int tile, TileType type) {
        world.setTile(tile % width, tile / width, type);
    }

    // ------------------------------------------------------------------ fila

    private boolean lower(int a, int b) {
        // O número do tile desempata: a mesma semente dá sempre o mesmo rio.
        return height[a] < height[b] || height[a] == height[b] && a < b;
    }

    private void push(int tile) {
        int at = heapSize++;
        while (at > 0 && lower(tile, heap[(at - 1) / 2])) {
            heap[at] = heap[(at - 1) / 2];
            at = (at - 1) / 2;
        }
        heap[at] = tile;
    }

    private int pop() {
        int top = heap[0];
        int last = heap[--heapSize];
        int at = 0;
        while (2 * at + 1 < heapSize) {
            int child = 2 * at + 1;
            if (child + 1 < heapSize && lower(heap[child + 1], heap[child])) {
                child++;
            }
            if (!lower(heap[child], last)) {
                break;
            }
            heap[at] = heap[child];
            at = child;
        }
        heap[at] = last;
        return top;
    }
}
