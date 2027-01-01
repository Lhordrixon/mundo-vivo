package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.ecology.TrailMap;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.util.Arrays;

/**
 * O caminho a pé entre dois tiles, para quem viaja com carga ou com a
 * família: contorna o mar, a montanha e o rio com água, e prefere estrada.
 *
 * <p>Só se cruza rio com água por uma ponte. Quem planeja pode pedir também
 * os pontos em que daria para erguer uma. O sorteador não entra aqui: o
 * mesmo mundo dá sempre o mesmo caminho.
 */
public final class Paths {

    /** O caminho mais comprido que alguém encara. */
    public static final int MOST = 160;

    /** O que custa um passo reto em cada chão. */
    private static final int ROAD = 7;
    private static final int TRAIL = 8;
    private static final int PLAIN = 10;
    /** Um tile de ponte por erguer vale a volta de tantos passos. */
    private static final int FORD = 80;
    /** Passar por cima de muralha, e não pela porta: só se a volta for enorme. */
    private static final int OVER_WALL = 60;
    private static final int MOST_COST = MOST * PLAIN;

    private final World world;
    private final TrailMap trails;
    private final Waters waters;

    private final Simulation simulation;

    private final int[] cost;
    private final int[] from;
    private final boolean[] done;
    private final int[] touched;
    private int touchedCount;
    /** Monte binário de tiles, do mais promissor ao menos; {@code place} é onde cada um está nele. */
    private final int[] heap;
    private final int[] rank;
    private final int[] place;
    private int heapSize;

    private final int[] route = new int[MOST];
    private int length;
    private int fords;

    Paths(World world, TrailMap trails, Waters waters, Simulation simulation) {
        this.simulation = simulation;
        this.world = world;
        this.trails = trails;
        this.waters = waters;
        int size = world.tileCount();
        cost = new int[size];
        from = new int[size];
        done = new boolean[size];
        touched = new int[size];
        heap = new int[size];
        rank = new int[size];
        place = new int[size];
        Arrays.fill(cost, Integer.MAX_VALUE);
    }

    /** Dá para pisar aqui com carga: chão, leito seco, barragem ou ponte. */
    public boolean isOpen(int tile) {
        return typeAt(tile).walkable() && !isFord(tile);
    }

    /** Rio com água e sem ponte. */
    public boolean isFord(int tile) {
        return typeAt(tile) == TileType.RIVER && waters.isWet(tile) && !trails.isPassage(tile);
    }

    /**
     * Procura o caminho mais barato. O resultado fica em {@link #tileAt} até a próxima busca.
     *
     * @param mayBridge aceita passar onde haveria uma ponte por erguer
     */
    public boolean find(int start, int goal, boolean mayBridge) {
        length = 0;
        fords = 0;
        for (int i = 0; i < touchedCount; i++) {
            cost[touched[i]] = Integer.MAX_VALUE;
            done[touched[i]] = false;
        }
        touchedCount = 0;
        heapSize = 0;
        reach(start, start, 0, goal);
        while (heapSize > 0) {
            int tile = pop();
            if (tile == goal) {
                return trace(start, goal);
            }
            done[tile] = true;
            spread(tile, goal, mayBridge);
        }
        return false;
    }

    private void spread(int tile, int goal, boolean mayBridge) {
        int width = world.width();
        int x = tile % width;
        int y = tile / width;
        // Quem já está na água quando a ponte cai pode sair dela; entrar, não.
        boolean inWater = isFord(tile) && !mayBridge;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dy == 0 || !world.inBounds(x + dx, y + dy)) {
                    continue;
                }
                int next = world.index(x + dx, y + dy);
                boolean straight = dx == 0 || dy == 0;
                boolean ford = isFord(next);
                if (done[next] || !typeAt(next).walkable() || ford && !(straight && (mayBridge || inWater))
                        || !straight && !(isOpen(world.index(x + dx, y)) && isOpen(world.index(x, y + dy)))) {
                    continue;
                }
                int step = ford ? FORD : trails.isRoad(next) ? ROAD : trails.levelAt(next) == 2 ? TRAIL : PLAIN;
                step += simulation.customs().isStone(next) ? OVER_WALL : 0;
                int total = cost[tile] + (straight ? step : step * 14 / 10);
                if (total <= MOST_COST) {
                    reach(next, tile, total, goal);
                }
            }
        }
    }

    private boolean trace(int start, int goal) {
        for (int t = goal; t != start; t = from[t]) {
            length++;
        }
        if (length > MOST) {
            length = 0;
            return false;
        }
        int i = length;
        for (int t = goal; t != start; t = from[t]) {
            route[--i] = t;
            fords += isFord(t) ? 1 : 0;
        }
        return true;
    }

    /** Quantos passos tem o último caminho achado; o tile de saída não conta. */
    public int length() {
        return length;
    }

    public int tileAt(int step) {
        return route[step];
    }

    /** Quantos tiles de ponte ele pede. */
    public int fords() {
        return fords;
    }

    private TileType typeAt(int tile) {
        return world.tileAtUnsafe(tile % world.width(), tile / world.width());
    }

    // ----------------------------------------------------------------- o monte

    private void reach(int tile, int by, int total, int goal) {
        if (total >= cost[tile]) {
            return;
        }
        int at;
        if (cost[tile] == Integer.MAX_VALUE) {
            touched[touchedCount++] = tile;
            at = heapSize++;
        } else {
            at = place[tile];
        }
        cost[tile] = total;
        from[tile] = by;
        int width = world.width();
        int across = Math.abs(tile % width - goal % width);
        int down = Math.abs(tile / width - goal / width);
        // Nunca mais que o custo de verdade, com estrada até o fim.
        rank[tile] = total + ROAD * Math.max(across, down) + (ROAD * 14 / 10 - ROAD) * Math.min(across, down);
        while (at > 0 && isBefore(tile, heap[(at - 1) / 2])) {
            put(heap[(at - 1) / 2], at);
            at = (at - 1) / 2;
        }
        put(tile, at);
    }

    private int pop() {
        int top = heap[0];
        int last = heap[--heapSize];
        int at = 0;
        while (2 * at + 1 < heapSize) {
            int child = 2 * at + 1;
            if (child + 1 < heapSize && isBefore(heap[child + 1], heap[child])) {
                child++;
            }
            if (!isBefore(heap[child], last)) {
                break;
            }
            put(heap[child], at);
            at = child;
        }
        if (heapSize > 0) {
            put(last, at);
        }
        return top;
    }

    /** Empate se decide pelo número do tile, para o caminho não depender da ordem da busca. */
    private boolean isBefore(int a, int b) {
        return rank[a] < rank[b] || rank[a] == rank[b] && a < b;
    }

    private void put(int tile, int at) {
        heap[at] = tile;
        place[tile] = at;
    }
}
