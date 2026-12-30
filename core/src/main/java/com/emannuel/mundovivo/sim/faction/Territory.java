package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * De quem é cada tile de terra, com memória.
 *
 * <p>Na fundação, {@link #divide} dá cada tile à criatura mais próxima. Daí
 * em diante a terra é do reino, não de quem está perto. {@link #update},
 * uma vez por segundo, só muda um dono em três casos:
 *
 * <ul>
 *   <li><b>ocupar</b>: terra sem dono, com gente de um reino por perto
 *       durante {@link #CLAIM_SECONDS};</li>
 *   <li><b>tomar</b>: terra na divisa, sem ninguém do dono para defendê-la,
 *       com gente do outro reino em cima durante {@link #TAKE_SECONDS};</li>
 *   <li><b>abandonar</b>: ninguém do dono por perto durante
 *       {@link #ABANDON_SECONDS}.</li>
 * </ul>
 *
 * <p>Enquanto houver um defensor, a terra não muda de mãos: é preciso
 * matá-lo, ou que ele vá embora. Por quê: docs/decisoes/0011-territorio-com-memoria.md.
 *
 * <p>"Perto" é distância andando, por tiles caminháveis, não linha reta. As
 * buscas são em largura, com todas as criaturas saindo ao mesmo tempo:
 * O(tiles), e não O(tiles × criaturas). Os arrays são pré-alocados no
 * tamanho do mundo. Água nunca tem dono.
 */
public final class Territory {

    /** Nenhuma facção é dona do tile: é água, ou terra que ninguém ocupou. */
    public static final int UNCLAIMED = -1;

    /** Até quantos passos em volta de si uma criatura ocupa ou toma terra. */
    static final int REACH_TILES = 5;

    /** Até quantos passos em volta de si uma criatura defende a terra do reino. */
    static final int DEFENCE_TILES = 12;

    /** Segundos seguidos para ocupar terra sem dono. */
    static final int CLAIM_SECONDS = 15;

    /** Segundos seguidos para tomar um tile de outro reino. */
    static final int TAKE_SECONDS = 10;

    /** Segundos seguidos sem defensor até a terra voltar a não ter dono. */
    static final int ABANDON_SECONDS = 120;

    private final World world;
    private final int[] ownerFaction;

    /** Quem está ocupando ou tomando o tile, e há quantos segundos. */
    private final int[] claimant;
    private final byte[] claimSeconds;

    /** Há quantos segundos o dono não tem ninguém por perto. */
    private final byte[] neglectSeconds;

    /** Rascunho: a criatura mais próxima de cada tile, dentro do alcance. */
    private final int[] nearestFaction;
    private final int[] distance;
    private final int[] queue;

    private int version;

    public Territory(World world) {
        this.world = world;
        int size = world.tileCount();
        this.ownerFaction = new int[size];
        this.claimant = new int[size];
        this.claimSeconds = new byte[size];
        this.neglectSeconds = new byte[size];
        this.nearestFaction = new int[size];
        this.distance = new int[size];
        this.queue = new int[size];
        Arrays.fill(ownerFaction, UNCLAIMED);
        Arrays.fill(claimant, UNCLAIMED);
    }

    /** Facção dona do tile, ou {@link #UNCLAIMED}. */
    public int ownerAt(int index) {
        return ownerFaction[index];
    }

    /** Facção dona do tile, ou {@link #UNCLAIMED}. */
    public int ownerAt(int x, int y) {
        return ownerFaction[world.index(x, y)];
    }

    /** Muda a cada atualização: é como o desenho sabe que precisa repintar. */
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

    /**
     * Reparte o mundo do zero: cada tile fica com a criatura viva mais
     * próxima. É a fundação dos reinos; depois dela vale {@link #update}.
     *
     * <p>Duas criaturas de facções diferentes no mesmo tile: vence a que vem
     * primeiro na lista de ativos do pool. Arbitrário, mas determinístico.
     */
    public void divide(CreaturePool pool) {
        version++;
        spreadNearest(pool, ownerFaction, Integer.MAX_VALUE);
        Arrays.fill(claimant, UNCLAIMED);
        Arrays.fill(claimSeconds, (byte) 0);
        Arrays.fill(neglectSeconds, (byte) 0);
    }

    /** Avança o território em um segundo. */
    public void update(CreaturePool pool) {
        version++;
        spreadNearest(pool, nearestFaction, REACH_TILES);
        spreadDefence(pool);

        int width = world.width();
        for (int tile = 0; tile < ownerFaction.length; tile++) {
            if (!world.tileAtUnsafe(tile % width, tile / width).walkable()) {
                // O chão pode virar água durante o jogo.
                release(tile);
                claimant[tile] = UNCLAIMED;
                claimSeconds[tile] = 0;
                continue;
            }
            int owner = ownerFaction[tile];
            boolean defended = owner != UNCLAIMED && distance[tile] >= 0;
            if (defended) {
                neglectSeconds[tile] = 0;
            } else if (owner != UNCLAIMED && ++neglectSeconds[tile] >= ABANDON_SECONDS) {
                release(tile);
            }
            pressClaim(tile, defended);
        }
    }

    /** Conta mais um segundo para quem ocupa ou toma o tile; no fim, entrega. */
    private void pressClaim(int tile, boolean defended) {
        int owner = ownerFaction[tile];
        int faction = nearestFaction[tile];
        boolean pressing = faction != UNCLAIMED && faction != owner && !defended
                && (owner == UNCLAIMED || touches(tile, faction));
        if (!pressing) {
            claimant[tile] = UNCLAIMED;
            claimSeconds[tile] = 0;
            return;
        }
        if (claimant[tile] != faction) {
            claimant[tile] = faction;
            claimSeconds[tile] = 0;
        }
        claimSeconds[tile]++;
        if (claimSeconds[tile] >= (owner == UNCLAIMED ? CLAIM_SECONDS : TAKE_SECONDS)) {
            ownerFaction[tile] = faction;
            claimant[tile] = UNCLAIMED;
            claimSeconds[tile] = 0;
            neglectSeconds[tile] = 0;
        }
    }

    private void release(int tile) {
        ownerFaction[tile] = UNCLAIMED;
        neglectSeconds[tile] = 0;
    }

    /** O tile encosta em terra da facção? Tomar terra é avançar a divisa. */
    private boolean touches(int tile, int faction) {
        int x = tile % world.width();
        int y = tile / world.width();
        return ownedBy(x - 1, y, faction) || ownedBy(x + 1, y, faction)
                || ownedBy(x, y - 1, faction) || ownedBy(x, y + 1, faction);
    }

    private boolean ownedBy(int x, int y, int faction) {
        return world.inBounds(x, y) && ownerFaction[world.index(x, y)] == faction;
    }

    /** Preenche {@code result} com a facção mais próxima, até {@code reach} passos. */
    private void spreadNearest(CreaturePool pool, int[] result, int reach) {
        Arrays.fill(result, UNCLAIMED);
        Arrays.fill(distance, -1);
        int tail = 0;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            int tile = clampedTile(c);
            if (c.factionId >= 0 && distance[tile] < 0) {
                distance[tile] = 0;
                result[tile] = c.factionId;
                queue[tail++] = tile;
            }
        }
        spread(result, null, reach, tail);
    }

    /**
     * Deixa {@code distance} ≥ 0 nos tiles com alguém do dono por perto.
     *
     * <p>Cada criatura espalha só pela terra do próprio reino. Como um tile
     * tem um dono só, uma busca serve para todos os reinos de uma vez.
     */
    private void spreadDefence(CreaturePool pool) {
        Arrays.fill(distance, -1);
        int tail = 0;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            int tile = clampedTile(c);
            if (c.factionId >= 0 && ownerFaction[tile] == c.factionId && distance[tile] < 0) {
                distance[tile] = 0;
                queue[tail++] = tile;
            }
        }
        spread(null, ownerFaction, DEFENCE_TILES, tail);
    }

    /**
     * A busca em largura, a partir dos {@code tail} tiles já na fila.
     *
     * @param result se não for {@code null}, cada tile alcançado recebe o
     *               valor do tile de onde a busca veio
     * @param within se não for {@code null}, a busca só passa entre tiles de
     *               mesmo valor aqui
     */
    private void spread(int[] result, int[] within, int reach, int tail) {
        int width = world.width();
        for (int head = 0; head < tail; head++) {
            int tile = queue[head];
            if (distance[tile] >= reach) {
                continue;
            }
            int x = tile % width;
            int y = tile / width;
            tail = visit(x - 1, y, tile, result, within, tail);
            tail = visit(x + 1, y, tile, result, within, tail);
            tail = visit(x, y - 1, tile, result, within, tail);
            tail = visit(x, y + 1, tile, result, within, tail);
        }
    }

    private int visit(int x, int y, int from, int[] result, int[] within, int tail) {
        if (!world.inBounds(x, y) || !world.tileAtUnsafe(x, y).walkable()) {
            return tail;
        }
        int index = world.index(x, y);
        // Já alcançado: numa busca em largura, a primeira chegada é a mais curta.
        if (distance[index] >= 0 || (within != null && within[index] != within[from])) {
            return tail;
        }
        distance[index] = distance[from] + 1;
        if (result != null) {
            result[index] = result[from];
        }
        queue[tail] = index;
        return tail + 1;
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        for (int tile = 0; tile < ownerFaction.length; tile++) {
            out.writeShort(ownerFaction[tile]);
            out.writeByte(neglectSeconds[tile]);
            out.writeByte(claimSeconds[tile]);
            if (claimSeconds[tile] > 0) {
                out.writeShort(claimant[tile]);
            }
        }
    }

    public void readFrom(DataInput in, int factionCount) throws IOException {
        version++;
        for (int tile = 0; tile < ownerFaction.length; tile++) {
            ownerFaction[tile] = readFaction(in, UNCLAIMED, factionCount);
            neglectSeconds[tile] = readSeconds(in, ABANDON_SECONDS);
            claimSeconds[tile] = readSeconds(in, Math.max(CLAIM_SECONDS, TAKE_SECONDS));
            claimant[tile] = claimSeconds[tile] > 0 ? readFaction(in, 0, factionCount) : UNCLAIMED;
        }
    }

    private static int readFaction(DataInput in, int min, int factionCount) throws IOException {
        int faction = in.readShort();
        if (faction < min || faction >= factionCount) {
            throw new IOException("terra de um reino que não existe: " + faction);
        }
        return faction;
    }

    private static byte readSeconds(DataInput in, int limit) throws IOException {
        byte seconds = in.readByte();
        if (seconds < 0 || seconds >= limit) {
            throw new IOException("contagem de território impossível: " + seconds);
        }
        return seconds;
    }

    private int clampedTile(Creature c) {
        int x = clamp(c.tileX(), 0, world.width() - 1);
        int y = clamp(c.tileY(), 0, world.height() - 1);
        return world.index(x, y);
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
