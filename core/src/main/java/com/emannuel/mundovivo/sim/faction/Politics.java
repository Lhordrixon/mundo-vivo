package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.util.Rng;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * Como reinos nascem de outros, e como se juntam.
 *
 * <p>Uma vila onde a fome matou, ou de onde saiu um exército que não voltou,
 * se revolta e leva as vizinhas. Um reino grande se divide quando há vilas
 * longe demais da capital. E dois reinos feridos pelo mesmo vizinho mais
 * forte se aliam, até a ameaça passar.
 *
 * <p>Nada aqui sorteia, a não ser o nome e a cor do reino novo. Os prazos e
 * o porquê estão em docs/decisoes/0016-reinos-que-nascem-e-acabam.md.
 */
public final class Politics {

    private static final int NONE = -1;

    /** Mortos que revoltam uma vila: ao menos tantos, e esta fração de quem mora lá. */
    static final float STARVED_FOR_REVOLT = 10f;
    static final float STARVED_FRACTION = 0.3f;
    /** Quem o reino mandou morrer longe pesa mais que a fome. */
    static final float FALLEN_FOR_REVOLT = 6f;
    static final float FALLEN_FRACTION = 0.15f;
    /** Um morto a menos na conta a cada tantos segundos: a raiva passa. */
    private static final float ANGER_FADES_SECONDS = 45f;

    /** A partir de quantas vilas um reino é grande, e de quantos passos uma vila é longe. */
    static final int LARGE_VILLAGES = 14;
    static final int FAR_STEPS = 90;

    /** O reino novo precisa de gente para durar, e o velho fica com mais da metade. */
    static final int MIN_PEOPLE = 50;
    static final int MIN_PEOPLE_AFAR = 60;

    /** Quantas vezes mais perto da vila que rompe que da capital, no caso mais apertado. */
    private static final int MAX_CLOSER = 3;

    /** Nem reino recém-nascido nem recém-partido se parte de novo. */
    static final float WHOLE_SECONDS = 900f;
    /** Tempo para cada lado juntar os seus, e a paz de quem se separou sem briga. */
    static final float REVOLT_TRUCE_SECONDS = 480f;
    static final float SPLIT_TRUCE_SECONDS = 900f;

    /** O inimigo comum tem ao menos tantas vezes a gente de cada aliado. */
    static final float THREAT = 1.5f;
    /** Mágoa, em mortos, para querer ajuda contra alguém. */
    static final float GRUDGE_FOR_ALLIANCE = 3f;
    private static final float TRUCE_AFTER_ALLIANCE_SECONDS = 120f;

    private static final int LOOK_EVERY_SECONDS = 5;

    private final Villages villages;
    private final Wars wars;
    private final Relations relations;
    private final FactionRegistry factions;
    private final Chronicle chronicle;

    /** Por vila: mortos de fome e na guerra, quando se contou e a linha do último. */
    private final int[] angerName = new int[Villages.CAPACITY];
    private final float[] starved = new float[Villages.CAPACITY];
    private final float[] fallen = new float[Villages.CAPACITY];
    private final float[] angerAt = new float[Villages.CAPACITY];
    private final int[] starvedLine = new int[Villages.CAPACITY];
    private final int[] fallenLine = new int[Villages.CAPACITY];

    /** Por reino: quando nasceu ou se partiu pela última vez. */
    private float[] wholeSince = new float[16];
    private int known;

    private final boolean[] leaves = new boolean[Villages.CAPACITY];
    private int tick;
    private float now;

    public Politics(Villages villages, Wars wars, Relations relations, FactionRegistry factions,
                    Chronicle chronicle) {
        this.villages = villages;
        this.wars = wars;
        this.relations = relations;
        this.factions = factions;
        this.chronicle = chronicle;
    }

    public void setTime(float seconds) {
        now = seconds;
    }

    // ------------------------------------------------------------------ raiva

    /** Alguém do reino morreu de fome: a vila onde morava não esquece logo. */
    public void mournStarved(int faction, float x, float y, int line) {
        int home = villages.homeOf(faction, x, y);
        if (home != NONE) {
            fade(home);
            starved[home]++;
            starvedLine[home] = line;
        }
    }

    /** Uma marcha recuou. A vila de onde ela saiu conta os que não voltam. */
    private void mournSoldiers() {
        for (int m = 0; m < Wars.CAPACITY; m++) {
            int home = wars.homeOf(m);
            if (wars.justRetreated(m) && villages.exists(home)
                    && villages.factionOf(home) == wars.attackerOf(m)) {
                fade(home);
                fallen[home] += wars.deadOf(m);
                fallenLine[home] = wars.retreatLineOf(m);
            }
        }
    }

    /** Desconta o tempo que passou. O número de uma vila que acabou volta zerado. */
    private void fade(int v) {
        if (angerName[v] != villages.nameSeedOf(v)) {
            angerName[v] = villages.nameSeedOf(v);
            starved[v] = 0f;
            fallen[v] = 0f;
        }
        float passed = (now - angerAt[v]) / ANGER_FADES_SECONDS;
        starved[v] = Math.max(0f, starved[v] - passed);
        fallen[v] = Math.max(0f, fallen[v] - passed);
        angerAt[v] = now;
    }

    // --------------------------------------------------------------- um segundo

    /** Chamar uma vez por segundo, depois das guerras. */
    public void update(CreaturePool pool, Rng rng) {
        tick++;
        makeRoom(factions.factionCount());
        mournSoldiers();
        endAlliances();
        if (tick % LOOK_EVERY_SECONDS != 0) {
            return;
        }
        makeAlliances();
        for (int f = 0, n = factions.factionCount(); f < n; f++) {
            // Com gente marchando o reino não se parte: o exército ficaria sem casa.
            if (!factions.isExtinct(f) && now - wholeSince[f] >= WHOLE_SECONDS
                    && wars.marchOf(f) == Wars.NONE && villages.countOf(f) >= 2
                    && !revolt(f, pool, rng)) {
                divide(f, pool, rng);
            }
        }
    }

    /** Só aloca quando aparece um reino novo, como o registro de reinos. */
    private void makeRoom(int count) {
        if (count > wholeSince.length) {
            wholeSince = Arrays.copyOf(wholeSince, 2 * count);
        }
        for (; known < count; known++) {
            wholeSince[known] = now;
        }
    }

    // ------------------------------------------------------- revolta e divisão

    private boolean revolt(int f, CreaturePool pool, Rng rng) {
        int capital = villages.capitalOf(f);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v) || villages.factionOf(v) != f || v == capital) {
                continue;
            }
            fade(v);
            int residents = villages.residentsOf(v);
            if (fallen[v] >= Math.max(FALLEN_FOR_REVOLT, FALLEN_FRACTION * residents)
                    && breakAway(f, v, capital, MIN_PEOPLE, Chronicle.Cause.LOSSES, fallenLine[v], 0, pool, rng)
                    || starved[v] >= Math.max(STARVED_FOR_REVOLT, STARVED_FRACTION * residents)
                    && breakAway(f, v, capital, MIN_PEOPLE, Chronicle.Cause.HUNGER, starvedLine[v], 0, pool, rng)) {
                return true;
            }
        }
        return false;
    }

    private void divide(int f, CreaturePool pool, Rng rng) {
        if (villages.countOf(f) < LARGE_VILLAGES) {
            return;
        }
        int capital = villages.capitalOf(f);
        short[] steps = wars.stepsFrom(villages.centerOf(capital));
        int farthest = NONE;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && villages.factionOf(v) == f && villages.residentsOf(v) > 0
                    && steps[villages.centerOf(v)] >= FAR_STEPS && (farthest == NONE
                    || steps[villages.centerOf(v)] > steps[villages.centerOf(farthest)])) {
                farthest = v;
            }
        }
        if (farthest != NONE) {
            int distance = steps[villages.centerOf(farthest)];
            breakAway(f, farthest, capital, MIN_PEOPLE_AFAR, Chronicle.Cause.DISTANCE, NONE,
                    distance == Wars.UNREACHABLE ? 0 : distance, pool, rng);
        }
    }

    /**
     * A vila {@code first} rompe com o reino e leva as que estão mais perto
     * dela que da capital, com a gente de cada uma. Se isso é mais da metade
     * do reino, leva só as bem mais perto.
     *
     * @param distance passos até a capital, se foi por isso; zero, se não há caminho
     * @return {@code false} se não haveria gente bastante de um dos lados
     */
    private boolean breakAway(int old, int first, int capital, int minPeople, Chronicle.Cause cause,
                              int because, int distance, CreaturePool pool, Rng rng) {
        int people = Integer.MAX_VALUE;
        int count = 0;
        for (int closer = 1; closer <= MAX_CLOSER && people > factions.memberCountOf(old) / 2; closer++) {
            count = 0;
            for (int v = 0; v < Villages.CAPACITY; v++) {
                leaves[v] = villages.exists(v) && villages.factionOf(v) == old && v != capital
                        && (v == first || closer * closer * villages.squaredDistanceBetween(v, first)
                        < villages.squaredDistanceBetween(v, capital));
                count += leaves[v] ? 1 : 0;
            }
            people = 0;
            for (int i = 0, n = pool.activeCount(); i < n; i++) {
                people += follows(pool.activeAt(i), old) ? 1 : 0;
            }
        }
        if (people < minPeople || people > factions.memberCountOf(old) / 2) {
            return false;
        }

        int born = factions.create(rng); // já conta uma pessoa
        makeRoom(born + 1);
        boolean counted = true;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (!follows(c, old)) {
                continue;
            }
            factions.leave(old);
            if (!counted) {
                factions.join(born);
            }
            counted = false;
            c.factionId = born;
            c.soldier = false;
        }

        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.KINGDOM_FOUNDED, cause, born,
                villages.centerOf(first));
        entry.other = old;
        entry.village = villages.nameSeedOf(first);
        entry.amount = people;
        entry.otherAmount = cause == Chronicle.Cause.DISTANCE ? distance : count;
        entry.because = because;
        int line = entry.id;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (leaves[v]) {
                villages.secede(v, born, cause, line);
                fade(v);
                starved[v] = 0f;
                fallen[v] = 0f;
            }
        }
        wholeSince[old] = now;
        wholeSince[born] = now;
        relations.makeTruce(old, born,
                cause == Chronicle.Cause.DISTANCE ? SPLIT_TRUCE_SECONDS : REVOLT_TRUCE_SECONDS);
        wars.noticeBreakAway(old, born);
        return true;
    }

    /** Vai com as vilas que partem quem mora nelas, ou mais perto delas que das outras. */
    private boolean follows(Creature c, int old) {
        if (c.factionId != old) {
            return false;
        }
        int home = villages.nearestOf(old, c.x, c.y);
        return home != NONE && leaves[home];
    }

    // --------------------------------------------------------------- alianças

    private void makeAlliances() {
        int count = factions.factionCount();
        for (int enemy = 0; enemy < count; enemy++) {
            if (factions.isExtinct(enemy) || !relations.canAlly()) {
                continue;
            }
            for (int a = 0; a < count; a++) {
                if (!fears(a, enemy)) {
                    continue;
                }
                for (int b = a + 1; b < count; b++) {
                    if (fears(b, enemy) && relations.canAlly() && !chronicle.atWar(a, b)) {
                        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.ALLIANCE_MADE,
                                Chronicle.Cause.COMMON_ENEMY, a, villages.centerOf(villages.capitalOf(a)));
                        entry.other = b;
                        entry.amount = enemy;
                        entry.because = wars.grudgeLine(a, enemy);
                        relations.ally(a, b, enemy, entry.id);
                        break;
                    }
                }
            }
        }
    }

    /** O vizinho é bem mais forte e já feriu este reino, que ainda não tem aliado. */
    private boolean fears(int f, int enemy) {
        return f != enemy && !factions.isExtinct(f) && villages.countOf(f) > 0
                && relations.allyOf(f) == NONE && relations.allyOf(enemy) != f
                && factions.memberCountOf(enemy) >= THREAT * factions.memberCountOf(f)
                && wars.grudgeWeight(f, enemy) >= GRUDGE_FOR_ALLIANCE;
    }

    private void endAlliances() {
        for (int i = 0; i < Relations.MAX_ALLIANCES; i++) {
            int a = relations.firstAlly(i);
            if (a == NONE) {
                continue;
            }
            int b = relations.secondAlly(i);
            int enemy = relations.againstWhom(i);
            int gone = factions.isExtinct(a) ? a : factions.isExtinct(b) ? b
                    : factions.isExtinct(enemy) ? enemy : NONE;
            // Juntos eles já são bem mais fortes: o medo que os unia passou.
            boolean safe = factions.memberCountOf(enemy) * THREAT
                    < factions.memberCountOf(a) + factions.memberCountOf(b);
            if (gone == NONE && !safe) {
                continue;
            }
            int home = villages.capitalOf(a);
            Chronicle.Entry entry = chronicle.write(Chronicle.Kind.ALLIANCE_ENDED,
                    gone != NONE ? Chronicle.Cause.FALL : Chronicle.Cause.THREAT_OVER, a,
                    home == NONE ? 0 : villages.centerOf(home));
            entry.other = b;
            entry.amount = enemy;
            entry.because = gone != NONE ? chronicle.fallOf(gone) : relations.lineOfAlliance(i);
            relations.part(i, gone == NONE || gone == enemy ? TRUCE_AFTER_ALLIANCE_SECONDS : 0f);
        }
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(tick);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            out.writeInt(angerName[v]);
            out.writeFloat(starved[v]);
            out.writeFloat(fallen[v]);
            out.writeFloat(angerAt[v]);
            out.writeInt(starvedLine[v]);
            out.writeInt(fallenLine[v]);
        }
        for (int f = 0; f < factions.factionCount(); f++) {
            out.writeFloat(f < known ? wholeSince[f] : now);
        }
    }

    /** Depois de {@link #startNow}. */
    public void readFrom(DataInput in) throws IOException {
        tick = in.readInt();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            angerName[v] = in.readInt();
            starved[v] = in.readFloat();
            fallen[v] = in.readFloat();
            angerAt[v] = in.readFloat();
            starvedLine[v] = in.readInt();
            fallenLine[v] = in.readInt();
        }
        for (int f = 0; f < factions.factionCount(); f++) {
            wholeSince[f] = in.readFloat();
        }
    }

    /** Um mundo aberto, talvez salvo antes disto: ninguém se parte logo que ele abre. */
    public void startNow(float seconds) {
        now = seconds;
        makeRoom(factions.factionCount());
    }
}
