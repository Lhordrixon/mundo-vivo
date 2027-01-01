package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Tool;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * O ofício: quem faz as ferramentas da vila, e quem aprende a fazer.
 *
 * <p>Uma peça pede quatro coisas ao mesmo tempo: a bancada, o material, a
 * ferramenta na mão de quem a faz e o que essa pessoa já sabe. Só um
 * trabalha na bancada por vez. Um aprendiz pode acompanhar, e enquanto
 * ensina o mestre rende menos.
 *
 * <p>O que se sabe mora em {@link Creature#craft}, de 0 a 1, e cresce a
 * cada instante na bancada: quem viu meia peça guarda o que viu. Morre com
 * a pessoa. A peça pela metade fica na bancada, à espera de quem a termine.
 * Os números e o porquê: docs/decisoes/0030-oficio-e-ferramenta.md.
 */
public final class Crafts {

    public static final int NONE = -1;

    /** Quanto um mestre sozinho leva numa peça. */
    static final float STONE_SECONDS = 4f;
    static final float IRON_SECONDS = 6f;

    /** Quanto se acompanha um mestre até saber tudo, e quanto se erra sozinho até o mesmo ponto. */
    public static final float FOLLOWING_SECONDS = 6f;
    static final float ALONE_SECONDS = 18f;

    /** O ritmo de quem ainda não sabe nada, e o do mestre com um aprendiz ao lado. */
    private static final float NOVICE_PACE = 0.5f;
    private static final float TEACHING_PACE = 0.7f;

    /** Com isto guardado, a oficina para. */
    private static final int STONE_GOAL = 3;
    private static final int IRON_GOAL = 6;

    /** Com menos gente que isto sabendo o ofício, a vila quer um aprendiz. */
    private static final int ENOUGH_MASTERS = 2;

    /** Enquanto alguém souber isto, o ofício não se perdeu na vila. */
    private static final float STILL_KNOWN = 0.5f;

    /** Depois de tanto tempo morando em outra vila, ele não é mais daqui. */
    private static final int AWAY_SECONDS = 30;

    private final Simulation simulation;
    private final CreatureConfig config;
    private final CreaturePool pool;
    private final Villages villages;
    private final Works works;
    private final Chronicle chronicle;

    /** De quem é o que está escrito aqui: a vaga de uma vila que acaba serve a outra. */
    private final int[] name = new int[Villages.CAPACITY];
    /** A peça na bancada, já paga em material, e quanto dela está feito. */
    private final Works.Good[] piece = new Works.Good[Villages.CAPACITY];
    private final float[] done = new float[Villages.CAPACITY];
    /** Quem está na bancada e quem acompanha. Só vale com a pessoa ainda lá: ver {@link #present}. */
    private final int[] masterSlot = new int[Villages.CAPACITY];
    private final long[] master = new long[Villages.CAPACITY];
    private final int[] apprenticeSlot = new int[Villages.CAPACITY];
    private final long[] apprentice = new long[Villages.CAPACITY];
    /** Quem mais sabe na vila, quanto, quantos sabem tudo, e quem deve aprender. */
    private final long[] best = new long[Villages.CAPACITY];
    private final float[] bestCraft = new float[Villages.CAPACITY];
    private final int[] masters = new int[Villages.CAPACITY];
    private final long[] heir = new long[Villages.CAPACITY];
    private final float[] heirScore = new float[Villages.CAPACITY];
    /** O último mestre que a vila teve, e a linha da morte dele. */
    private final long[] lastMaster = new long[Villages.CAPACITY];
    private final int[] lostLine = new int[Villages.CAPACITY];
    /** Há quantos segundos ele mora em outra vila. */
    private final int[] away = new int[Villages.CAPACITY];

    Crafts(Simulation simulation) {
        this.simulation = simulation;
        this.config = simulation.config();
        this.pool = simulation.creatures();
        this.villages = simulation.villages();
        this.works = simulation.works();
        this.chronicle = simulation.chronicle();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            forget(v);
        }
    }

    private void forget(int v) {
        name[v] = 0;
        piece[v] = Works.Good.NONE;
        done[v] = 0f;
        master[v] = NONE;
        masterSlot[v] = 0;
        apprentice[v] = NONE;
        apprenticeSlot[v] = 0;
        best[v] = NONE;
        bestCraft[v] = 0f;
        masters[v] = 0;
        heir[v] = NONE;
        lastMaster[v] = NONE;
        lostLine[v] = NONE;
        away[v] = 0;
    }

    // --------------------------------------------------------------- consultas

    /** O que está na bancada, ou {@link Works.Good#NONE}. */
    public Works.Good pieceOf(int v) {
        return piece[v];
    }

    /** Quanto da peça está feito, de 0 a 1. */
    public float progressOf(int v) {
        return piece[v] == Works.Good.NONE ? 0f : done[v] / secondsOf(piece[v]);
    }

    /** Quem está na bancada agora, a caminho ou já trabalhando; ou {@code null}. */
    public Creature masterAt(int v) {
        return present(v, masterSlot[v], master[v]);
    }

    /** Quem acompanha o mestre agora, ou {@code null}. */
    public Creature apprenticeAt(int v) {
        return present(v, apprenticeSlot[v], apprentice[v]);
    }

    /** Quantos moradores sabem o ofício inteiro. */
    public int mastersOf(int v) {
        return masters[v];
    }

    /** Há ferro na bancada e alguém batendo nele: a forja está acesa. */
    public boolean isForging(int v) {
        Creature smith = piece[v] == Works.Good.IRON ? masterAt(v) : null;
        return smith != null && smith.work > 0f;
    }

    /** O que falta para sair ferramenta. */
    public enum BenchState { NO_BENCH, WORKING, ENOUGH, NO_MATERIAL, NOBODY }

    public BenchState stateOf(int v) {
        if (works.forgeOf(v) == Villages.NONE) {
            return BenchState.NO_BENCH;
        }
        Creature smith = masterAt(v);
        if (smith != null && smith.work > 0f) {
            return BenchState.WORKING;
        }
        if (piece[v] != Works.Good.NONE || next(v, true) != Works.Good.NONE) {
            return BenchState.NOBODY;
        }
        return works.stockOf(v, Works.Good.FLINT) >= STONE_GOAL ? BenchState.ENOUGH : BenchState.NO_MATERIAL;
    }

    /** A oficina espera por esta pessoa: ninguém mais na vila faz por ela. */
    boolean counts(Creature c) {
        return c.craft > 0f;
    }

    /** Mestre ou quem vai aprender com ele: de uma hora para outra a bancada o chama. */
    boolean isOnCall(Creature c) {
        if (counts(c)) {
            return true;
        }
        for (long next : heir) {
            if (next == c.id) {
                return true;
            }
        }
        return false;
    }

    /** Este é quem aprende, e não quem faz. */
    boolean isFollowing(Creature c, int v) {
        return apprentice[v] == c.id;
    }

    private Creature present(int v, int slot, long id) {
        if (id == NONE || !pool.isAlive(slot)) {
            return null;
        }
        Creature c = pool.bySlot(slot);
        return c.id == id && c.state == CreatureState.WORKING && c.targetTile == works.forgeOf(v) ? c : null;
    }

    private static float secondsOf(Works.Good what) {
        return what == Works.Good.IRON ? IRON_SECONDS : STONE_SECONDS;
    }

    /**
     * A próxima peça que a vila quer e pode pagar: um minério e uma lenha, ou
     * uma pedra. Ferro não se bate com a mão nua.
     */
    private Works.Good next(int v, boolean armed) {
        if (armed && works.stockOf(v, Works.Good.ORE) > 0 && works.stockOf(v, Works.Good.WOOD) > 0
                && works.stockOf(v, Works.Good.IRON) < IRON_GOAL) {
            return Works.Good.IRON;
        }
        return works.stockOf(v, Works.Good.STONE) > 0 && works.stockOf(v, Works.Good.FLINT) < STONE_GOAL
                ? Works.Good.FLINT : Works.Good.NONE;
    }

    /** Quem começa do zero precisa de vida pela frente para usar o que aprender. */
    private static boolean isYoung(Creature c) {
        return c.age < c.maxAgeSeconds / 2f;
    }

    private boolean hasWorkFor(int v, Creature c) {
        boolean armed = c.tool != Tool.NONE;
        return piece[v] == Works.Good.NONE ? next(v, armed) != Works.Good.NONE
                : armed || piece[v] != Works.Good.IRON;
    }

    // ---------------------------------------------------------------- bancada

    /**
     * Quem está à toa se oferece para a oficina: faz, se é quem mais sabe, ou
     * acompanha, se é quem deve aprender.
     *
     * @return o tile da bancada, já reservado para a pessoa, ou {@link #NONE}
     */
    int benchFor(int v, Creature c) {
        int bench = works.forgeOf(v);
        if (bench == Villages.NONE) {
            return NONE;
        }
        Creature smith = masterAt(v);
        if (smith == null) {
            if ((best[v] == NONE ? isYoung(c) : best[v] == c.id || heir[v] == c.id) && hasWorkFor(v, c)) {
                master[v] = c.id;
                masterSlot[v] = c.slot();
                if (apprentice[v] == c.id) {
                    apprentice[v] = NONE;
                }
                return bench;
            }
            return NONE;
        }
        if (smith.craft > c.craft && heir[v] == c.id && apprenticeAt(v) == null) {
            apprentice[v] = c.id;
            apprenticeSlot[v] = c.slot();
            return bench;
        }
        return NONE;
    }

    /**
     * Quem está na bancada trabalha, ou aprende, por este tempo.
     *
     * @return se há o que continuar fazendo ali
     */
    boolean step(int v, Creature c, float dt) {
        Creature smith = masterAt(v);
        if (smith != c) {
            return follow(c, smith, dt);
        }
        if (piece[v] == Works.Good.NONE && !begin(v, next(v, c.tool != Tool.NONE))) {
            return false;
        }
        if (piece[v] == Works.Good.IRON && c.tool == Tool.NONE) {
            return false; // a ferramenta quebrou no meio: a peça espera
        }
        Creature pupil = apprenticeAt(v);
        float pace = NOVICE_PACE + (1f - NOVICE_PACE) * c.craft;
        done[v] += dt * (pupil != null && pupil.work > 0f ? pace * TEACHING_PACE : pace);
        learn(c, dt / ALONE_SECONDS, null);
        if (done[v] < secondsOf(piece[v])) {
            return true;
        }
        works.store(v, piece[v], 1);
        if (piece[v] == Works.Good.IRON) {
            villages.tellIron(v);
        }
        piece[v] = Works.Good.NONE;
        done[v] = 0f;
        // Sem ferramenta, a primeira que sai é dele; e a vida dele não é só a bancada.
        return c.tool != Tool.NONE && c.reproductionCooldown > 0f && hasWorkFor(v, c);
    }

    private boolean begin(int v, Works.Good what) {
        if (what == Works.Good.NONE) {
            return false;
        }
        if (what == Works.Good.IRON) {
            works.takeOut(v, Works.Good.WOOD, 1);
            works.takeOut(v, Works.Good.ORE, 1);
        } else {
            works.takeOut(v, Works.Good.STONE, 1);
        }
        piece[v] = what;
        done[v] = 0f;
        return true;
    }

    private boolean follow(Creature c, Creature smith, float dt) {
        if (smith == null || smith.craft <= c.craft) {
            return false; // ninguém ensina o que não sabe
        }
        if (smith.work > 0f) {
            c.taughtBy = smith.id;
            learn(c, Math.min(dt / FOLLOWING_SECONDS, smith.craft - c.craft), smith);
        }
        return c.craft < smith.craft;
    }

    private void learn(Creature c, float much, Creature teacher) {
        if (c.craft >= 1f) {
            return;
        }
        c.craft = Math.min(1f, c.craft + much);
        int v = homeOf(c);
        // Só é notícia onde ninguém sabia: senão a história da vila seria só isto.
        if (c.craft >= 1f && v != Villages.NONE && lastMaster[v] == NONE) {
            lastMaster[v] = c.id;
            Chronicle.Entry entry = simulation.tell(Chronicle.Kind.CRAFT_LEARNED,
                    c.taughtBy == NONE ? Chronicle.Cause.ALONE : Chronicle.Cause.TAUGHT, c);
            entry.second = teacher != null ? teacher.id : c.taughtBy;
        }
    }

    // ------------------------------------------------------------- um segundo

    /** Quem sabe, quem deve aprender, e se o ofício se perdeu. Depois das vilas e das obras. */
    void update() {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (name[v] != 0 && (!villages.exists(v) || villages.nameSeedOf(v) != name[v])) {
                forget(v);
            }
            if (villages.exists(v)) {
                name[v] = villages.nameSeedOf(v);
            }
            if (works.forgeOf(v) == Villages.NONE) {
                piece[v] = Works.Good.NONE; // caiu a oficina, e a peça junto
                done[v] = 0f;
            }
        }
        findBest();
        findHeirs();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (lastMaster[v] == NONE) {
                continue;
            }
            if (masters[v] > 0) {
                lastMaster[v] = best[v];
                lostLine[v] = NONE;
                away[v] = 0;
            } else if (bestCraft[v] < STILL_KNOWN) {
                noticeLoss(v);
            }
        }
    }

    private boolean livesIn(Creature c, int v) {
        return v != Villages.NONE && !c.soldier && c.isAdult(config);
    }

    private int homeOf(Creature c) {
        return c.factionId < 0 || c.state == CreatureState.TRAVELLING ? Villages.NONE
                : villages.homeOf(c.factionId, c.x, c.y);
    }

    private void findBest() {
        Arrays.fill(best, NONE);
        Arrays.fill(bestCraft, 0f);
        Arrays.fill(masters, 0);
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.craft <= 0f) {
                continue;
            }
            int v = homeOf(c);
            if (!livesIn(c, v)) {
                continue;
            }
            masters[v] += c.craft >= 1f ? 1 : 0;
            if (best[v] == NONE || c.craft > bestCraft[v] || c.craft == bestCraft[v] && c.id < best[v]) {
                best[v] = c.id;
                bestCraft[v] = c.craft;
            }
        }
    }

    /** O aprendiz é quem já viu mais; senão, um filho do mestre; senão, o mais novo. */
    private void findHeirs() {
        Arrays.fill(heir, NONE);
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.craft >= 1f || !c.species.isPerson() || c.soldier || !c.isAdult(config)) {
                continue;
            }
            int v = homeOf(c);
            if (v == Villages.NONE || best[v] == NONE || best[v] == c.id || masters[v] >= ENOUGH_MASTERS
                    || works.forgeOf(v) == Villages.NONE) {
                continue;
            }
            boolean child = c.firstParent == best[v] || c.secondParent == best[v];
            float score = c.craft * 2f + (child ? 1f : 0f) - c.age / c.maxAgeSeconds;
            if (heir[v] == NONE || score > heirScore[v] || score == heirScore[v] && c.id < heir[v]) {
                heir[v] = c.id;
                heirScore[v] = score;
            }
        }
    }

    /** O último mestre morreu, ou mora agora em outra vila. Na guerra ou na estrada, ele ainda volta. */
    private void noticeLoss(int v) {
        Chronicle.Cause cause = null;
        if (lostLine[v] != NONE) {
            Chronicle.Entry death = chronicle.find(lostLine[v]);
            cause = death == null ? Chronicle.Cause.UNKNOWN : death.cause;
        } else {
            for (int i = 0, n = pool.activeCount(); i < n; i++) {
                Creature c = pool.activeAt(i);
                int home = c.id == lastMaster[v] && !c.soldier ? homeOf(c) : Villages.NONE;
                if (home != Villages.NONE && home != v) {
                    away[v]++;
                }
            }
            cause = away[v] >= AWAY_SECONDS ? Chronicle.Cause.DEPARTURE : null;
        }
        if (cause == null) {
            return;
        }
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.CRAFT_LOST, cause, villages.factionOf(v),
                villages.centerOf(v));
        entry.village = name[v];
        entry.person = lastMaster[v];
        entry.because = lostLine[v];
        lastMaster[v] = NONE;
        lostLine[v] = NONE;
        away[v] = 0;
    }

    /** Alguém morreu: se era o último a saber numa vila, a linha da morte explica a perda. */
    void mourn(Creature c, int line) {
        for (int v = 0; c.craft >= 1f && v < Villages.CAPACITY; v++) {
            if (lastMaster[v] == c.id) {
                lostLine[v] = line;
            }
        }
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            out.writeInt(name[v]);
            if (name[v] == 0) {
                continue;
            }
            out.writeByte(piece[v].ordinal());
            out.writeFloat(done[v]);
            out.writeInt(masterSlot[v]);
            out.writeLong(master[v]);
            out.writeInt(apprenticeSlot[v]);
            out.writeLong(apprentice[v]);
            out.writeLong(best[v]);
            out.writeFloat(bestCraft[v]);
            out.writeInt(masters[v]);
            out.writeLong(heir[v]);
            out.writeLong(lastMaster[v]);
            out.writeInt(lostLine[v]);
            out.writeByte(away[v]);
        }
    }

    void readFrom(DataInput in) throws IOException {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            name[v] = in.readInt();
            if (name[v] == 0) {
                continue;
            }
            int what = in.readByte();
            done[v] = in.readFloat();
            masterSlot[v] = in.readInt();
            master[v] = in.readLong();
            apprenticeSlot[v] = in.readInt();
            apprentice[v] = in.readLong();
            best[v] = in.readLong();
            bestCraft[v] = in.readFloat();
            masters[v] = in.readInt();
            heir[v] = in.readLong();
            lastMaster[v] = in.readLong();
            lostLine[v] = in.readInt();
            away[v] = in.readByte();
            if (what < 0 || what >= Works.Good.VALUES.length || masterSlot[v] < 0 || masterSlot[v] >= pool.capacity()
                    || apprenticeSlot[v] < 0 || apprenticeSlot[v] >= pool.capacity()) {
                throw new IOException("oficina impossível no save");
            }
            piece[v] = Works.Good.VALUES[what];
        }
    }
}
