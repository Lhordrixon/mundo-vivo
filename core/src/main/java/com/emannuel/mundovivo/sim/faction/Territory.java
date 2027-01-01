package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * De quem é cada tile de terra.
 *
 * <p>A terra de um reino é a que fica perto das vilas dele. Cada vila
 * segura o que se alcança a pé dentro de um círculo, e o círculo cresce com
 * as casas. Por isso a divisa só anda por uma causa que se vê no mapa:
 * uma casa nova, uma vila fundada, tomada ou abandonada.
 *
 * <p><b>A terra tem memória.</b> Onde o alcance de dois reinos se cruza, o
 * tile é de quem chegou primeiro, enquanto a vila que o segura existir. A
 * exceção é a vila que troca de dono: leva consigo o chão mais perto dela, ou
 * as casas ficariam em terra alheia. Por quê:
 * docs/decisoes/0013-vilas-seguram-a-terra.md.
 *
 * <p>Uma busca em largura por vila, só até o alcance dela, com os arrays já
 * alocados. Água e montanha nunca têm dono.
 */
public final class Territory {

    /** Nenhuma facção é dona do tile: é água, ou terra longe de toda vila. */
    public static final int UNCLAIMED = -1;

    /** Até que distância uma vila de uma casa segura a terra, em tiles. */
    static final float BASE_REACH = 6f;

    /** Quanto cada casa a mais empurra a divisa. */
    static final float REACH_PER_HOUSE = 0.75f;

    /** Pares de reinos trocando terra no mesmo segundo; o normal é nenhum. */
    private static final int MAX_TRANSFERS = 32;

    /** Até onde da terra uma palafita fica. */
    private static final int STILTS_TILES = 2;

    private final World world;
    private final Chronicle chronicle;
    private final int[] ownerFaction;

    /** Rascunhos de {@link #update}. */
    private final int[] nearestVillage;
    private final int[] nearestDistance;
    private final boolean[] held;
    private final int[] visitedBy;
    private final int[] distance;
    private final int[] queue;
    private int visit;

    /** Terra que foi de um reino direto para outro neste segundo. */
    private final int[] winners = new int[MAX_TRANSFERS];
    private final int[] losers = new int[MAX_TRANSFERS];
    private final int[] transferred = new int[MAX_TRANSFERS];
    private final int[] transferTile = new int[MAX_TRANSFERS];
    private int transfers;

    private int version;

    /** O que a última conta viu: sem vila nem chão novo, ela daria o mesmo. */
    private Villages seenVillages;
    private int seenVillagesVersion;
    private int seenWorldVersion;

    public Territory(World world, Chronicle chronicle) {
        this.world = world;
        this.chronicle = chronicle;
        int size = world.tileCount();
        this.ownerFaction = new int[size];
        this.nearestVillage = new int[size];
        this.nearestDistance = new int[size];
        this.held = new boolean[size];
        this.visitedBy = new int[size];
        this.distance = new int[size];
        this.queue = new int[size];
        Arrays.fill(ownerFaction, UNCLAIMED);
    }

    /** Facção dona do tile, ou {@link #UNCLAIMED}. */
    public int ownerAt(int index) {
        return ownerFaction[index];
    }

    /** Facção dona do tile, ou {@link #UNCLAIMED}. */
    public int ownerAt(int x, int y) {
        return ownerFaction[world.index(x, y)];
    }

    /** Muda quando a terra é refeita: é como o desenho sabe que precisa repintar. */
    public int version() {
        return version;
    }

    /**
     * O tile da facção mais perto do meio da terra dela, ou -1 se ela não
     * tem terra. É onde o nome do reino cabe no mapa.
     *
     * <p>O meio puro não serve: num reino em volta de uma baía, ele cai no
     * mar ou na terra do vizinho.
     */
    public int centralTileOf(int factionId) {
        int width = world.width();
        long sumX = 0L;
        long sumY = 0L;
        int total = 0;
        for (int i = 0; i < ownerFaction.length; i++) {
            if (ownerFaction[i] == factionId) {
                sumX += i % width;
                sumY += i / width;
                total++;
            }
        }
        if (total == 0) {
            return -1;
        }
        float middleX = (float) sumX / total;
        float middleY = (float) sumY / total;
        int best = -1;
        float bestDistance = Float.MAX_VALUE;
        for (int i = 0; i < ownerFaction.length; i++) {
            if (ownerFaction[i] != factionId) {
                continue;
            }
            float dx = i % width - middleX;
            float dy = i / width - middleY;
            float squared = dx * dx + dy * dy;
            if (squared < bestDistance) {
                bestDistance = squared;
                best = i;
            }
        }
        return best;
    }

    /** Quantos tiles a facção controla. */
    public int tileCountOf(int factionId) {
        int total = 0;
        for (int owner : ownerFaction) {
            if (owner == factionId) {
                total++;
            }
        }
        return total;
    }

    /** Refaz a posse a partir das vilas, lembrando quem já era dono. */
    public void update(Villages villages) {
        if (seenVillages != villages || seenVillagesVersion != villages.version()
                || seenWorldVersion != world.version()) {
            seenVillages = villages;
            seenVillagesVersion = villages.version();
            seenWorldVersion = world.version();
            share(villages);
        }
        villages.forgetLosses();
    }

    private void share(Villages villages) {
        version++;
        Arrays.fill(nearestVillage, Villages.NONE);
        Arrays.fill(nearestDistance, Integer.MAX_VALUE);
        Arrays.fill(held, false);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v)) {
                spreadFrom(v, villages.centerOf(v), villages.factionOf(v),
                        BASE_REACH + REACH_PER_HOUSE * (villages.housesOf(v) - 1));
            }
        }
        transfers = 0;
        for (int tile = 0; tile < ownerFaction.length; tile++) {
            int village = nearestVillage[tile];
            if (!held[tile] || villages.leftKingdom(village, ownerFaction[tile])) {
                int faction = village == Villages.NONE ? UNCLAIMED : villages.factionOf(village);
                if (ownerFaction[tile] != UNCLAIMED && faction != UNCLAIMED && ownerFaction[tile] != faction) {
                    countTransfer(faction, ownerFaction[tile], tile);
                }
                ownerFaction[tile] = faction;
            }
        }
        for (int i = 0; i < transfers; i++) {
            int loss = villages.lossNear(losers[i], transferTile[i]);
            boolean known = loss != Villages.NONE;
            chronicle.landTaken(winners[i], losers[i], transferred[i], transferTile[i],
                    known ? villages.lossCauseOf(loss) : Chronicle.Cause.UNKNOWN,
                    known ? villages.lossNameOf(loss) : 0,
                    known ? villages.lossBecauseOf(loss) : Chronicle.NONE);
        }
    }

    private void countTransfer(int winner, int loser, int tile) {
        int i = 0;
        while (i < transfers && (winners[i] != winner || losers[i] != loser)) {
            i++;
        }
        if (i == transfers) {
            if (transfers == MAX_TRANSFERS) {
                return;
            }
            winners[i] = winner;
            losers[i] = loser;
            transferred[i] = 0;
            transferTile[i] = tile;
            transfers++;
        }
        transferred[i]++;
    }

    private void spreadFrom(int village, int center, int faction, float reach) {
        int width = world.width();
        int centerX = center % width;
        int centerY = center / width;
        visit++;
        int tail = 0;
        // O meio da vila pode ser uma palafita: a terra dela começa na margem encostada.
        int off = world.tileAtUnsafe(centerX, centerY).walkable() ? 0 : STILTS_TILES;
        for (int y = Math.max(0, centerY - off); y <= Math.min(world.height() - 1, centerY + off); y++) {
            for (int x = Math.max(0, centerX - off); x <= Math.min(width - 1, centerX + off); x++) {
                if (world.tileAtUnsafe(x, y).walkable()) {
                    int start = world.index(x, y);
                    visitedBy[start] = visit;
                    distance[start] = 0;
                    queue[tail++] = start;
                }
            }
        }
        for (int head = 0; head < tail; head++) {
            int tile = queue[head];
            if (ownerFaction[tile] == faction) {
                held[tile] = true;
            }
            if (distance[tile] < nearestDistance[tile]) {
                nearestDistance[tile] = distance[tile];
                nearestVillage[tile] = village;
            }
            int x = tile % width;
            int y = tile / width;
            float dx = x - centerX;
            float dy = y - centerY;
            float limit = reach + unevenness(x, y);
            if (dx * dx + dy * dy < limit * limit) {
                tail = enqueue(x - 1, y, tile, tail);
                tail = enqueue(x + 1, y, tile, tail);
                tail = enqueue(x, y - 1, tile, tail);
                tail = enqueue(x, y + 1, tile, tail);
            }
        }
    }

    /** De -1 a 1, fixo por pedaço do mapa: divisa de compasso parece falsa. */
    private static float unevenness(int x, int y) {
        int h = (x >> 2) * 0x27D4EB2D ^ (y >> 2) * 0x165667B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        return ((h >>> 24) - 127.5f) / 127.5f;
    }

    private int enqueue(int x, int y, int from, int tail) {
        if (!world.inBounds(x, y) || !world.tileAtUnsafe(x, y).walkable()) {
            return tail;
        }
        int tile = world.index(x, y);
        // Já alcançado: numa busca em largura, a primeira chegada é a mais curta.
        if (visitedBy[tile] == visit) {
            return tail;
        }
        visitedBy[tile] = visit;
        distance[tile] = distance[from] + 1;
        queue[tail] = tile;
        return tail + 1;
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        for (int owner : ownerFaction) {
            out.writeShort(owner);
        }
    }

    public void readFrom(DataInput in, int factionCount) throws IOException {
        version++;
        for (int tile = 0; tile < ownerFaction.length; tile++) {
            ownerFaction[tile] = readFaction(in, factionCount);
        }
    }

    /**
     * Pula a posse da versão 2 do save, de quando a terra não dependia de
     * vila. O mundo aberto dela funda vilas, e a terra sai delas.
     */
    public void skipVersion2(DataInput in, int factionCount) throws IOException {
        for (int tile = 0; tile < ownerFaction.length; tile++) {
            readFaction(in, factionCount);
            in.readByte(); // segundos de abandono
            if (in.readByte() > 0) { // segundos de ocupação
                readFaction(in, factionCount);
            }
        }
    }

    private static int readFaction(DataInput in, int factionCount) throws IOException {
        int faction = in.readShort();
        if (faction < UNCLAIMED || faction >= factionCount) {
            throw new IOException("terra de um reino que não existe: " + faction);
        }
        return faction;
    }
}
