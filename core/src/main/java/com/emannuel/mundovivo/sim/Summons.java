package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * As invocações: seres que o jogador chama para trabalhar por ele. Vêm,
 * fazem o que sabem por um tempo e vão embora. Ninguém os fere e eles não
 * ferem gente; não nascem sozinhos.
 */
public final class Summons {

    public enum Kind {
        /** Vai atrás de monstro e bate nele. */
        SENTINELA(150f, 1.3f, false),
        /** Uma nuvem viva: procura fogo e chove em cima. */
        AGUACEIRA(80f, 2.4f, true),
        /** Um enxame de luzes: procura ferido e o cura. */
        VAGALUMES(70f, 2.6f, true),
        /** No mar: traz cardume e leva os barbatões embora. */
        BALEIAO(100f, 1.1f, false),
        /** Vai de casa em casa e a deixa melhor. */
        OBREIRO(90f, 1.2f, false),
        /** Por onde voa, o arbusto dá fruta, a lavoura amadurece e a comida volta. */
        ABELHAO(70f, 2.2f, true);

        public static final Kind[] VALUES = values();

        /** Quanto fica no mundo. */
        public final float seconds;
        /** Tiles por segundo. */
        public final float pace;
        public final boolean flies;

        Kind(float seconds, float pace, boolean flies) {
            this.seconds = seconds;
            this.pace = pace;
            this.flies = flies;
        }
    }

    public static final int CAPACITY = 12;

    /** Quanto dura o gesto de agir, e a chegada e a saída. */
    public static final float ACT_SECONDS = 0.7f;
    public static final float COME_SECONDS = 1.2f;

    private static final float SEEK_TILES = 18f;
    private static final float SENTINEL_BLOW = 2.4f;
    private static final float SENTINEL_EVERY = 1.1f;
    private static final float BUILD_SECONDS = 2.4f;
    private static final float CURE_PER_SECOND = 0.6f;
    private static final float WANDER_TILES = 7f;

    private final Simulation simulation;
    private final World world;

    private final boolean[] active = new boolean[CAPACITY];
    private final Kind[] kind = new Kind[CAPACITY];
    private final float[] x = new float[CAPACITY];
    private final float[] y = new float[CAPACITY];
    private final float[] homeX = new float[CAPACITY];
    private final float[] homeY = new float[CAPACITY];
    private final float[] targetX = new float[CAPACITY];
    private final float[] targetY = new float[CAPACITY];
    private final float[] since = new float[CAPACITY];
    private final float[] until = new float[CAPACITY];
    private final float[] thinkAt = new float[CAPACITY];
    private final float[] actedAt = new float[CAPACITY];
    private final float[] busyUntil = new float[CAPACITY];
    private final int[] job = new int[CAPACITY];
    private final boolean[] left = new boolean[CAPACITY];
    private final boolean[] moving = new boolean[CAPACITY];

    private float now;
    private int acts;
    private int lastActTile;
    private Kind lastActKind;

    Summons(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        java.util.Arrays.fill(kind, Kind.SENTINELA);
        java.util.Arrays.fill(actedAt, -100f);
    }

    // --------------------------------------------------------------- consultas

    public boolean isActive(int slot) {
        return active[slot];
    }

    public Kind kindOf(int slot) {
        return kind[slot];
    }

    public float xOf(int slot) {
        return x[slot];
    }

    public float yOf(int slot) {
        return y[slot];
    }

    public boolean facesLeft(int slot) {
        return left[slot];
    }

    public boolean isMoving(int slot) {
        return moving[slot];
    }

    public float ageOf(int slot) {
        return now - since[slot];
    }

    public float secondsLeft(int slot) {
        return until[slot] - now;
    }

    /** Há quanto tempo fez o que sabe fazer. */
    public float sinceAct(int slot) {
        return now - actedAt[slot];
    }

    /** Quantos há agora, de todos os tipos. */
    public int count() {
        int total = 0;
        for (int slot = 0; slot < CAPACITY; slot++) {
            total += isActive(slot) ? 1 : 0;
        }
        return total;
    }

    public int count(Kind what) {
        int total = 0;
        for (int i = 0; i < CAPACITY; i++) {
            total += active[i] && kind[i] == what ? 1 : 0;
        }
        return total;
    }

    /** Quantas vezes algum deles agiu de um jeito que muda o chão ou uma casa; onde, em {@link #lastActTile()}. */
    public int acts() {
        return acts;
    }

    public int lastActTile() {
        return lastActTile;
    }

    public Kind lastActKind() {
        return lastActKind;
    }

    /** O invocado mais perto do ponto, ou -1. */
    public int nearest(float atX, float atY, float tiles) {
        int best = -1;
        float nearest = tiles * tiles;
        for (int i = 0; i < CAPACITY; i++) {
            float d = (x[i] - atX) * (x[i] - atX) + (y[i] - atY) * (y[i] - atY);
            if (active[i] && d < nearest) {
                nearest = d;
                best = i;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ chamar

    /** @return o lugar dele, ou -1 se ali ele não vive (o baleião quer mar; os de pé, chão) ou não cabe mais um */
    int call(Kind what, int tileX, int tileY) {
        if (!world.inBounds(tileX, tileY) || !stands(what, tileX, tileY)) {
            return -1;
        }
        for (int i = 0; i < CAPACITY; i++) {
            if (!active[i]) {
                active[i] = true;
                kind[i] = what;
                x[i] = tileX + 0.5f;
                y[i] = tileY + 0.5f;
                homeX[i] = x[i];
                homeY[i] = y[i];
                targetX[i] = x[i];
                targetY[i] = y[i];
                since[i] = now;
                until[i] = now + what.seconds;
                thinkAt[i] = now + COME_SECONDS;
                actedAt[i] = -100f;
                busyUntil[i] = 0f;
                job[i] = -1;
                left[i] = false;
                moving[i] = false;
                return i;
            }
        }
        return -1;
    }

    private boolean stands(Kind what, int tx, int ty) {
        if (!world.inBounds(tx, ty)) {
            return false;
        }
        TileType type = world.tileAtUnsafe(tx, ty);
        if (what == Kind.BALEIAO) {
            return type == TileType.OCEAN || type == TileType.DEEP_OCEAN;
        }
        return what.flies || type.walkable() && !type.hazardous();
    }

    /** A borracha do jogador. @return quantos tirou */
    int removeAround(float atX, float atY, float tiles) {
        int removed = 0;
        for (int i = 0; i < CAPACITY; i++) {
            if (active[i] && (x[i] - atX) * (x[i] - atX) + (y[i] - atY) * (y[i] - atY) <= tiles * tiles) {
                active[i] = false;
                removed++;
            }
        }
        return removed;
    }

    // ------------------------------------------------------------------ passo

    void step(float dt) {
        now += dt;
        for (int i = 0; i < CAPACITY; i++) {
            if (!active[i]) {
                continue;
            }
            if (now >= until[i]) {
                active[i] = false;
                continue;
            }
            moving[i] = false;
            if (now - since[i] < COME_SECONDS || until[i] - now < COME_SECONDS) {
                continue; // chegando ou indo: não faz nada
            }
            switch (kind[i]) {
                case SENTINELA: stepSentinel(i, dt); break;
                case AGUACEIRA: stepCloud(i, dt); break;
                case VAGALUMES: stepLights(i, dt); break;
                case BALEIAO:   stepWhale(i, dt); break;
                case OBREIRO:   stepBuilder(i, dt); break;
                default:        stepBee(i, dt); break;
            }
        }
    }

    private void stepSentinel(int i, float dt) {
        Creature foe = simulation.monsters().nearest(x[i], y[i], SEEK_TILES);
        if (foe == null) {
            goHome(i, dt);
            return;
        }
        float far = (float) Math.sqrt((foe.x - x[i]) * (foe.x - x[i]) + (foe.y - y[i]) * (foe.y - y[i]));
        if (far > 1.8f) {
            targetX[i] = foe.x;
            targetY[i] = foe.y;
            go(i, dt);
            return;
        }
        left[i] = foe.x < x[i];
        if (now - actedAt[i] >= SENTINEL_EVERY) {
            actedAt[i] = now;
            simulation.monsters().strike(foe.x, foe.y, 0.6f, SENTINEL_BLOW, Creature.CAUSE_PLAYER);
        }
    }

    private void stepCloud(int i, float dt) {
        Fire fire = simulation.fire();
        if (now >= thinkAt[i]) {
            thinkAt[i] = now + 1.5f;
            int best = -1;
            float nearest = Float.MAX_VALUE;
            for (int n = 0; n < fire.count(); n++) {
                int tile = fire.burningAt(n);
                float d = square(tile % world.width() + 0.5f - x[i]) + square(tile / world.width() + 0.5f - y[i]);
                if (d < nearest) {
                    nearest = d;
                    best = tile;
                }
            }
            if (best >= 0) {
                targetX[i] = best % world.width() + 0.5f;
                targetY[i] = best / world.width() + 0.5f;
            } else if (reached(i)) {
                wander(i);
            }
        }
        go(i, dt);
        // Chove o tempo todo debaixo dela.
        Rng rng = simulation.rng();
        int hot = 0;
        for (int n = 0; n < 3 && rng.chance(dt * 12f); n++) {
            int tx = (int) x[i] + rng.nextInt(5) - 2;
            int ty = (int) y[i] + rng.nextInt(5) - 2;
            if (!world.inBounds(tx, ty)) {
                continue;
            }
            int tile = world.index(tx, ty);
            hot += fire.isBurning(tile) ? 1 : 0;
            fire.water(tile);
            simulation.flora().water(tile);
            simulation.works().water(tile);
            simulation.climate().soak(tile);
            simulation.forces().water(tile);
            simulation.foodMap().deposit(tile, 0.5f);
        }
        if (hot > 0) {
            actedAt[i] = now;
            simulation.monsters().douse(x[i], y[i], 2.5f);
            simulation.spells().rainedOn((int) x[i], (int) y[i], hot);
        }
    }

    private void stepLights(int i, float dt) {
        CreaturePool people = simulation.creatures();
        if (now >= thinkAt[i]) {
            thinkAt[i] = now + 1f;
            Creature worst = null;
            float lowest = 0.85f;
            for (int n = 0; n < people.activeCount(); n++) {
                Creature c = people.activeAt(n);
                if (c.health < lowest && Math.abs(c.x - x[i]) <= SEEK_TILES && Math.abs(c.y - y[i]) <= SEEK_TILES) {
                    lowest = c.health;
                    worst = c;
                }
            }
            if (worst != null) {
                targetX[i] = worst.x;
                targetY[i] = worst.y;
            } else if (reached(i)) {
                wander(i);
            }
        }
        go(i, dt);
        for (int n = 0; n < people.activeCount(); n++) {
            Creature c = people.activeAt(n);
            if (c.health > 0f && c.health < 1f && square(c.x - x[i]) + square(c.y - y[i]) <= 4f) {
                c.health = Math.min(1f, c.health + CURE_PER_SECOND * dt);
                actedAt[i] = now;
            }
        }
    }

    private void stepWhale(int i, float dt) {
        Rng rng = simulation.rng();
        if (now >= thinkAt[i] || reached(i)) {
            thinkAt[i] = now + 8f;
            for (int attempt = 0; attempt < 8; attempt++) {
                int tx = (int) x[i] + rng.nextInt(17) - 8;
                int ty = (int) y[i] + rng.nextInt(17) - 8;
                if (stands(Kind.BALEIAO, tx, ty)) {
                    targetX[i] = tx + 0.5f;
                    targetY[i] = ty + 0.5f;
                    break;
                }
            }
        }
        go(i, dt);
        // O esguicho: um peixe novo perto dela.
        if (now - actedAt[i] >= 5f) {
            actedAt[i] = now;
            int tx = (int) x[i] + rng.nextInt(5) - 2;
            int ty = (int) y[i] + rng.nextInt(5) - 2;
            if (world.inBounds(tx, ty) && world.isWater(tx, ty) && world.tileAtUnsafe(tx, ty) != TileType.RIVER) {
                simulation.wildlife().create(Species.FISH, tx, ty);
            }
        }
        // Barbatão que chega perto leva uma rabada.
        CreaturePool animals = simulation.wildlife().animals();
        for (int n = animals.activeCount() - 1; n >= 0; n--) {
            Creature c = animals.activeAt(n);
            if (c.species == Species.SHARK && square(c.x - x[i]) + square(c.y - y[i]) <= 16f) {
                simulation.hurt(c, 0.8f * dt, Creature.CAUSE_PLAYER);
            }
        }
    }

    private void stepBuilder(int i, float dt) {
        Villages villages = simulation.villages();
        if (job[i] >= 0) {
            boolean still = villages.villageAt(job[i]) != Villages.NONE && villages.levelOf(job[i]) < Villages.BIG_HOUSE;
            if (!still) {
                job[i] = -1;
            } else if (!reached(i, 1.3f)) {
                go(i, dt);
            } else if (busyUntil[i] == 0f) {
                busyUntil[i] = now + BUILD_SECONDS;
                actedAt[i] = now;
            } else if (now >= busyUntil[i]) {
                villages.raiseHouse(job[i]);
                tell(i, job[i]);
                busyUntil[i] = 0f;
                job[i] = -1;
            } else if (now - actedAt[i] >= ACT_SECONDS) {
                actedAt[i] = now; // bate de novo
            }
            return;
        }
        if (now < thinkAt[i]) {
            goHome(i, dt);
            return;
        }
        thinkAt[i] = now + 1.5f;
        int reach = (int) SEEK_TILES;
        int best = -1;
        float nearest = Float.MAX_VALUE;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int tx = (int) x[i] + dx;
                int ty = (int) y[i] + dy;
                if (!world.inBounds(tx, ty)) {
                    continue;
                }
                int tile = world.index(tx, ty);
                if (villages.villageAt(tile) != Villages.NONE && villages.levelOf(tile) < Villages.BIG_HOUSE
                        && dx * dx + dy * dy < nearest) {
                    nearest = dx * dx + dy * dy;
                    best = tile;
                }
            }
        }
        if (best >= 0) {
            job[i] = best;
            busyUntil[i] = 0f;
            targetX[i] = best % world.width() + 0.5f;
            targetY[i] = best / world.width() + 0.5f;
        }
    }

    private void stepBee(int i, float dt) {
        if (now >= thinkAt[i] || reached(i)) {
            thinkAt[i] = now + 3f;
            wander(i);
        }
        go(i, dt);
        Rng rng = simulation.rng();
        for (int n = 0; n < 2 && rng.chance(dt * 10f); n++) {
            int tx = (int) x[i] + rng.nextInt(5) - 2;
            int ty = (int) y[i] + rng.nextInt(5) - 2;
            if (!world.inBounds(tx, ty)) {
                continue;
            }
            int tile = world.index(tx, ty);
            simulation.foodMap().deposit(tile, simulation.foodMap().capacityAt(tile));
            simulation.flora().ripen(tile);
            simulation.works().ripen(tile);
            actedAt[i] = now;
        }
    }

    // --------------------------------------------------------------- o andar

    private static float square(float value) {
        return value * value;
    }

    private boolean reached(int i) {
        return reached(i, 0.4f);
    }

    private boolean reached(int i, float tiles) {
        return square(targetX[i] - x[i]) + square(targetY[i] - y[i]) <= tiles * tiles;
    }

    private void wander(int i) {
        Rng rng = simulation.rng();
        for (int attempt = 0; attempt < 6; attempt++) {
            float tx = homeX[i] + rng.range(-WANDER_TILES, WANDER_TILES);
            float ty = homeY[i] + rng.range(-WANDER_TILES, WANDER_TILES);
            if (stands(kind[i], (int) tx, (int) ty)) {
                targetX[i] = tx;
                targetY[i] = ty;
                return;
            }
        }
    }

    private void goHome(int i, float dt) {
        targetX[i] = homeX[i];
        targetY[i] = homeY[i];
        if (!reached(i)) {
            go(i, dt);
        }
    }

    /** Um passo rumo ao alvo; quem anda a pé contorna o que não pisa, um eixo de cada vez. */
    private void go(int i, float dt) {
        float dx = targetX[i] - x[i];
        float dy = targetY[i] - y[i];
        float far = (float) Math.sqrt(dx * dx + dy * dy);
        if (far < 0.05f) {
            return;
        }
        float stride = Math.min(far, kind[i].pace * dt);
        float nx = x[i] + dx / far * stride;
        float ny = y[i] + dy / far * stride;
        if (Math.abs(dx) > 0.2f) {
            left[i] = dx < 0f;
        }
        if (stands(kind[i], (int) nx, (int) ny)) {
            x[i] = nx;
            y[i] = ny;
            moving[i] = true;
        } else if (stands(kind[i], (int) nx, (int) y[i])) {
            x[i] = nx;
            moving[i] = true;
        } else if (stands(kind[i], (int) x[i], (int) ny)) {
            y[i] = ny;
            moving[i] = true;
        } else {
            thinkAt[i] = Math.min(thinkAt[i], now + 0.5f); // não passa: pensa de novo logo
            job[i] = -1;
        }
    }

    private void tell(int i, int tile) {
        acts++;
        lastActTile = tile;
        lastActKind = kind[i];
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        out.writeFloat(now);
        int count = 0;
        for (int i = 0; i < CAPACITY; i++) {
            count += active[i] ? 1 : 0;
        }
        out.writeByte(count);
        for (int i = 0; i < CAPACITY; i++) {
            if (!active[i]) {
                continue;
            }
            out.writeByte(i); // a vaga também: quem reabre preenche as livres na mesma ordem
            out.writeByte(kind[i].ordinal());
            out.writeFloat(x[i]);
            out.writeFloat(y[i]);
            out.writeFloat(homeX[i]);
            out.writeFloat(homeY[i]);
            out.writeFloat(targetX[i]);
            out.writeFloat(targetY[i]);
            out.writeFloat(since[i]);
            out.writeFloat(until[i]);
            out.writeFloat(thinkAt[i]);
            out.writeFloat(actedAt[i]);
            out.writeFloat(busyUntil[i]);
            out.writeInt(job[i]);
            out.writeBoolean(left[i]);
        }
    }

    void readFrom(DataInput in) throws IOException {
        now = in.readFloat();
        int count = in.readUnsignedByte();
        if (count > CAPACITY) {
            throw new IOException("invocados demais no save: " + count);
        }
        int tiles = world.width() * world.height();
        for (int n = 0; n < count; n++) {
            int i = in.readUnsignedByte();
            if (i >= CAPACITY || active[i]) {
                throw new IOException("vaga de invocado impossível no save: " + i);
            }
            int what = in.readUnsignedByte();
            x[i] = in.readFloat();
            y[i] = in.readFloat();
            homeX[i] = in.readFloat();
            homeY[i] = in.readFloat();
            targetX[i] = in.readFloat();
            targetY[i] = in.readFloat();
            since[i] = in.readFloat();
            until[i] = in.readFloat();
            thinkAt[i] = in.readFloat();
            actedAt[i] = in.readFloat();
            busyUntil[i] = in.readFloat();
            job[i] = in.readInt();
            left[i] = in.readBoolean();
            if (what >= Kind.VALUES.length || job[i] < -1 || job[i] >= tiles
                    || !(x[i] >= 0f && x[i] < world.width() && y[i] >= 0f && y[i] < world.height())) {
                throw new IOException("invocado impossível no save");
            }
            kind[i] = Kind.VALUES[what];
            active[i] = true;
        }
    }

    /** Um mundo de antes das invocações: o relógio delas começa agora. */
    void startFrom(float seconds) {
        now = seconds;
    }
}
