package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * As guerras: quando um reino decide atacar, quem marcha, até onde e por
 * que para.
 *
 * <p>Uma vez por segundo, cada reino descansado olha para si. Se há motivo
 * no mundo (gente que morreu nas mãos do vizinho, fome, terra de menos ou
 * força de sobra) e força para isso, escolhe uma vila ao alcance dos pés,
 * junta gente e marcha. Quem toma a vila é o cerco de {@link Villages}. A
 * marcha acaba com a vila tomada, com gente demais morta ou com demora, e a
 * guerra acaba junto, numa trégua.
 *
 * <p>O caminho é um campo de distâncias a pé até o destino, um por marcha:
 * cada soldado só desce o campo. Nada aqui sorteia. Os prazos e o porquê
 * estão em docs/decisoes/0015-guerra-que-marcha.md.
 */
public final class Wars {

    public static final int NONE = -1;

    /** Marchas ao mesmo tempo no mundo; cada reino faz uma por vez. */
    public static final int CAPACITY = 8;

    /** O que uma marcha está fazendo. Novas só no fim: o número vai no save. */
    public enum Phase {
        /** Junta gente na vila de onde sai. */
        GATHERING,
        /** Vai até a vila do inimigo e a cerca. */
        MARCHING,
        /** Volta para a vila de onde saiu. */
        RETURNING;

        static final Phase[] VALUES = values();
    }

    static final int GATHER_SECONDS = 30;
    static final int HELP_GATHER_SECONDS = 15;
    static final int MARCH_SECONDS = 120;
    static final int RETURN_SECONDS = 40;
    static final int GATHERED_TILES = 6;
    /** Um soldado a até tantos passos da vila já foi visto de lá. */
    static final int SEEN_TILES = 18;

    /** Até quantos passos da vila mora quem pode ser chamado, e até onde se marcha. */
    static final int CALL_TILES = 45;
    static final int MAX_MARCH_TILES = 75;

    /** Por um aliado se vai mais longe: o que segura é a conta de {@link Aid}. */
    static final int MAX_HELP_TILES = 150;

    /** Em {@code second} da linha de quem vai ajudar, ou recusa: para que ele foi chamado. */
    public static final long DEFENDS = 1L;
    public static final long ATTACKS = 2L;

    static final int MIN_ARMY = 7;
    static final int MAX_ARMY = 26;
    /** Soldados a mais que os defensores da vila. */
    private static final int ARMY_MARGIN = 6;
    /** Fração dos adultos do reino que pode partir de uma vez. */
    static final float MAX_ARMY_FRACTION = 0.45f;
    /** Com menos que esta fração de pé, a marcha recua. */
    static final float RETREAT_FRACTION = 0.4f;

    /** Quem tem menos vida que isso pela frente fica. */
    private static final float SECONDS_LEFT_TO_LIVE = 45f;

    static final float TRUCE_SECONDS = 90f;
    /** Descanso depois da guerra. Quem tem mais vilas leva mais tempo para se arrumar. */
    static final float REST_AFTER_VICTORY = 120f;
    static final float REST_AFTER_DEFEAT = 180f;
    static final float REST_PER_VILLAGE = 20f;
    static final float REST_AFTER_HELP = 60f;
    static final float GUARANTOR_TRUCE_SECONDS = 180f;
    /** Com esta fome quem marcha come do que levou, antes de precisar parar e procurar. */
    private static final float EATS_RATION_AT = 0.6f;
    /** Nenhum reino marcha nos primeiros minutos do mundo. */
    static final float FIRST_WAR_SECONDS = 180f;

    /** Uma mágoa pesa 1 por morte e isto por vila, e perde 1 a cada tantos segundos. */
    private static final float VILLAGE_GRUDGE = 6f;
    private static final float GRUDGE_FADES_SECONDS = 40f;
    static final float GRUDGE_FOR_WAR = 5f;
    /** Contra reino de outro povo, menos mágoa já basta. */
    static final float WARY_PATIENCE = 0.7f;
    /** Mortos de fome há pouco: ao menos tantos, e ao menos esta fração do reino. */
    static final float STARVED_FOR_WAR = 3f;
    static final float STARVED_FRACTION = 0.04f;
    private static final int MAX_GRUDGES = 64;

    /** Pessoas a cada mil tiles de terra a partir de que falta terra: um reino em cada seis está assim. */
    static final int CROWDED_PER_THOUSAND = 45;
    /** Quantas vezes mais gente que o vizinho é força de sobra. */
    static final float STRONGER = 2.5f;

    /** Mandado pelo jogador, o reino vai mesmo em desvantagem, desde que haja esta gente. */
    private static final int MIN_ORDERED_ARMY = 3;
    /** A trégua que o jogador impõe: 150 anos. */
    public static final float IMPOSED_TRUCE_SECONDS = 300f;

    private static final int DECIDE_EVERY_SECONDS = 5;
    static final short UNREACHABLE = Short.MAX_VALUE;

    /** O que um reino fez da ordem do jogador para atacar outro. */
    public enum Order {
        MARCHES,
        /** Falta gente por perto, ou ele já marcha contra um terceiro. */
        WAITS,
        /** Não há caminho a pé até nenhuma vila do outro. */
        NO_PATH
    }

    /** Uma marcha. Reaproveitada; livre quando {@code attacker} é {@link #NONE}. */
    private static final class March {
        int attacker = NONE;
        int defender;
        int home;
        int target;
        /** O nome da vila alvo: o número dela pode ser reaproveitado. */
        int targetName;
        Phase phase;
        int seconds;
        int enlisted;
        int alive;
        int gathered;
        /** Quem defende já viu o exército chegar. */
        boolean seen;
        /** A linha da crônica em que ela partiu. */
        int line;
        /** Aquela em que desistiu; só vale no segundo em que isso acontece. */
        int retreatLine;
        /** O tile de destino agora, e o campo de distâncias até ele. */
        int goal;
        final short[] distance;
        int fieldGoal = NONE;
        int fieldVersion;
        /** A vila de cuja muralha o caminho desvia, ou {@link Villages#NONE}. */
        int fieldWall = NONE;
        /** Passos da vila de onde saiu até o alvo, no dia da partida. */
        int steps;
        /** O que respondeu o aliado de quem ataca, o de quem defende, e o fiador. */
        final Aid.Answer[] reply = {Aid.Answer.NONE, Aid.Answer.NONE, Aid.Answer.NONE};
        /** Quem garantia o tratado que esta marcha rompeu, ou {@link #NONE}. */
        int guarantor = NONE;
        /** Se vai em ajuda: quem chamou, a que marcha, e a linha em que ela partiu. */
        int caller = NONE;
        int called;
        int calledLine;
        /** Quem foi ajudar chegou a tempo de lutar. */
        boolean arrived;
        /** Foi defender a vila do aliado, e não tomar a do inimigo. */
        boolean defends;
        /** As refeições que ainda levam. */
        int rations;

        /** Uma marcha que veio ajudar outra, e não por conta própria. */
        boolean isHelp() {
            return caller != NONE;
        }

        boolean isRelief() {
            return isHelp() && defends;
        }

        March(int tiles) {
            distance = new short[tiles];
        }
    }

    /** O que um reino sofreu: por mãos de outro, ou de fome ({@code by} é {@link #NONE}). */
    private static final class Grudge {
        int of = NONE;
        int by;
        float weight;
        float at;
        int line;
    }

    private final World world;
    private final Chronicle chronicle;
    private final Relations relations;
    private final Villages villages;
    private final FactionRegistry factions;
    private final Territory territory;
    private final Crowns crowns;
    private final Treaties treaties;

    private final March[] marches = new March[CAPACITY];
    private final Grudge[] grudges = new Grudge[MAX_GRUDGES];
    private float[] restUntil = new float[16];
    /** Quem o jogador mandou cada reino atacar, ou {@link #NONE}. */
    private int[] ordered = new int[16];
    private int[] adults = new int[16];

    /** De quem era cada vila no segundo anterior. */
    private final int[] seenOwner = new int[Villages.CAPACITY];
    private final int[] seenName = new int[Villages.CAPACITY];

    private final int[] queue;
    private final short[] reach;
    private final byte[] reachedFrom;
    private int tick;
    private float now;

    public Wars(World world, Chronicle chronicle, Relations relations, Villages villages,
                FactionRegistry factions, Territory territory, Crowns crowns) {
        this.world = world;
        this.chronicle = chronicle;
        this.relations = relations;
        this.villages = villages;
        this.factions = factions;
        this.territory = territory;
        this.crowns = crowns;
        this.treaties = new Treaties(villages, factions, relations, chronicle, crowns);
        this.queue = new int[world.tileCount()];
        this.reach = new short[world.tileCount()];
        this.reachedFrom = new byte[world.tileCount()];
        for (int i = 0; i < CAPACITY; i++) {
            marches[i] = new March(world.tileCount());
        }
        for (int i = 0; i < MAX_GRUDGES; i++) {
            grudges[i] = new Grudge();
        }
        Arrays.fill(seenOwner, NONE);
        Arrays.fill(ordered, NONE);
    }

    // --------------------------------------------------------------- consultas

    /** A marcha do reino, ou {@link #NONE}. */
    /** O que barra a marcha além do terreno: a muralha da vila atacada. */
    public interface Barrier {
        boolean blocks(int village, int tile);
    }

    private Barrier barrier;
    private int fieldTarget = NONE;

    public void setBarrier(Barrier barrier) {
        this.barrier = barrier;
    }

    /** Uma muralha subiu: os caminhos das marchas são refeitos. */
    public void forgetFields() {
        for (March m : marches) {
            m.fieldGoal = NONE;
        }
    }

    public int marchOf(int faction) {
        for (int m = 0; m < CAPACITY; m++) {
            if (marches[m].attacker == faction && faction != NONE) {
                return m;
            }
        }
        return NONE;
    }

    public int attackerOf(int march) {
        return marches[march].attacker;
    }

    public int defenderOf(int march) {
        return marches[march].defender;
    }

    /** A vila que a marcha quer tomar. */
    public int targetOf(int march) {
        return marches[march].target;
    }

    public Phase phaseOf(int march) {
        return marches[march].phase;
    }

    /** Quem chamou a marcha em ajuda, ou {@link #NONE} se ela é por conta própria. */
    public int callerOf(int march) {
        return marches[march].caller;
    }

    /** A marcha foi defender uma vila do aliado, e não tomar uma do inimigo. */
    public boolean isRelief(int march) {
        return marches[march].isRelief();
    }

    /** O que respondeu o aliado de quem ataca, ou o de quem defende. */
    public Aid.Answer answerOf(int march, boolean attackersAlly) {
        return marches[march].reply[attackersAlly ? 0 : 1];
    }

    /** Quem garantia o tratado que a marcha rompeu, ou {@link #NONE}. */
    public int guarantorOf(int march) {
        return marches[march].guarantor;
    }

    /** O que respondeu esse fiador. */
    public Aid.Answer guarantorsAnswer(int march) {
        return marches[march].reply[2];
    }

    /** O que os reinos prometeram ao fim das guerras. */
    public Treaties treaties() {
        return treaties;
    }

    /** A vila de onde a marcha saiu. */
    int homeOf(int march) {
        return marches[march].home;
    }

    /** A marcha desistiu neste segundo? */
    boolean justRetreated(int march) {
        March m = marches[march];
        return m.attacker != NONE && m.phase == Phase.RETURNING && m.seconds == 0;
    }

    int deadOf(int march) {
        return marches[march].enlisted - marches[march].alive;
    }

    int retreatLineOf(int march) {
        return marches[march].retreatLine;
    }

    /** Passos a pé de cada tile até este. Vale só até a próxima conta: não guarde. */
    short[] stepsFrom(int tile) {
        Arrays.fill(reach, UNREACHABLE);
        reach[tile] = 0;
        queue[0] = tile;
        spread(reach, 1, UNREACHABLE - 1, null);
        return reach;
    }

    /** Há um exército à vista da vila? */
    public boolean isThreatened(int village) {
        for (March m : marches) {
            if (m.attacker != NONE && m.seen && m.target == village && !m.isRelief()) {
                return true;
            }
        }
        return false;
    }

    /** Quantos soldados estão de pé, na conta do último segundo. */
    public int aliveIn(int march) {
        return marches[march].alive;
    }

    /** Passos do tile até o destino da marcha; enorme, se não há caminho. */
    public int stepsToGoal(int march, int tile) {
        March m = marches[march];
        refreshField(m, m.isRelief() ? NONE : m.target);
        return m.distance[tile];
    }

    /**
     * O tile vizinho por onde se chega mais perto do destino, ou -1 se dali
     * não há caminho.
     */
    public int nextTile(int march, int tile) {
        March m = marches[march];
        refreshField(m, m.isRelief() ? NONE : m.target);
        int width = world.width();
        int x = tile % width;
        int y = tile / width;
        int best = -1;
        int bestSteps = m.distance[tile];
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (!world.inBounds(x + dx, y + dy)) {
                    continue;
                }
                int next = world.index(x + dx, y + dy);
                // Na diagonal, os dois lados têm de ser chão, ou o corpo esbarra.
                if (m.distance[next] < bestSteps && (dx == 0 || dy == 0
                        || world.tileAtUnsafe(x + dx, y).walkable()
                        && world.tileAtUnsafe(x, y + dy).walkable())) {
                    bestSteps = m.distance[next];
                    best = next;
                }
            }
        }
        return best;
    }

    public void setTime(float seconds) {
        now = seconds;
        treaties.setTime(seconds);
    }

    // --------------------------------------------------------------- mágoas

    /** Alguém do reino morreu em luta. */
    public void mournCombat(int faction, int killer, int line) {
        resent(faction, killer, 1f, line);
    }

    /** Alguém do reino morreu de fome. */
    public void mournStarved(int faction, int line) {
        resent(faction, NONE, 1f, line);
    }

    /** O outro não entregou o que devia pelo tratado. */
    void resentDebt(int faction, int by, float weight, int line) {
        resent(faction, by, weight, line);
    }

    private void resent(int faction, int by, float weight, int line) {
        Grudge free = grudges[0];
        for (Grudge g : grudges) {
            if (g.of == faction && g.by == by) {
                g.weight = weightNow(g) + weight;
                g.at = now;
                g.line = line;
                return;
            }
            if (weightNow(g) < weightNow(free)) {
                free = g;
            }
        }
        free.of = faction;
        free.by = by;
        free.weight = weight;
        free.at = now;
        free.line = line;
    }

    private float weightNow(Grudge g) {
        return g.of == NONE ? 0f : Math.max(0f, g.weight - (now - g.at) / GRUDGE_FADES_SECONDS);
    }

    /** Quanto o reino ainda sente pelo que o outro lhe fez, em mortos. */
    float grudgeWeight(int faction, int by) {
        Grudge g = grudgeOf(faction, by);
        return g == null ? 0f : weightNow(g);
    }

    /** A linha do último mal que o outro fez ao reino, ou {@link #NONE}. */
    int grudgeLine(int faction, int by) {
        Grudge g = grudgeOf(faction, by);
        return g == null ? NONE : g.line;
    }

    private Grudge grudgeOf(int faction, int by) {
        for (Grudge g : grudges) {
            if (g.of == faction && g.by == by) {
                return g;
            }
        }
        return null;
    }

    /**
     * Um reino nasceu de vilas de outro. Não foram tomadas, então não há
     * mágoa; e os dois se arrumam antes de marchar contra alguém.
     */
    void noticeBreakAway(int old, int born) {
        makeRoom(factions.factionCount());
        rememberVillages();
        restUntil[old] = Math.max(restUntil[old], now + REST_AFTER_VICTORY);
        restUntil[born] = now + REST_AFTER_DEFEAT;
    }

    private void forgive(int faction, int by) {
        for (Grudge g : grudges) {
            if (g.of == faction && g.by == by) {
                g.of = NONE;
            }
        }
    }

    // --------------------------------------------------------------- um segundo

    /** Chamar uma vez por segundo, depois das vilas, da terra e do que há guardado. */
    public void update(CreaturePool pool, CreatureConfig config, Works works) {
        tick++;
        makeRoom(factions.factionCount());
        noticeLostVillages();
        treaties.update(this);
        countSoldiers(pool, config);
        for (March m : marches) {
            if (m.attacker != NONE) {
                int f = m.attacker;
                advance(m);
                if (m.attacker == NONE && m.rations > 0) {
                    // O que não comeram volta para a vila de onde saiu.
                    if (villages.exists(m.home) && villages.factionOf(m.home) == f) {
                        works.store(m.home, Works.Good.MEAL, m.rations);
                    }
                    m.rations = 0;
                }
            }
        }
        if (relations.warAllowed()) {
            for (int i = 0; i < CAPACITY; i++) {
                if (i % DECIDE_EVERY_SECONDS == tick % DECIDE_EVERY_SECONDS) {
                    callAllies(i, pool, config, works);
                }
            }
        }
        for (int f = tick % DECIDE_EVERY_SECONDS; f < factions.factionCount() && relations.warAllowed();
                f += DECIDE_EVERY_SECONDS) {
            if (ordered[f] != NONE && !chronicle.atWar(f, ordered[f])) {
                ordered[f] = NONE; // sem conseguir marchar, a guerra acabou por sossego
            }
            if (ordered[f] != NONE && marchOf(f) == NONE && !factions.isExtinct(f) && villages.countOf(f) > 0) {
                obey(f, pool, config);
            } else if (now >= FIRST_WAR_SECONDS && now >= restUntil[f] && marchOf(f) == NONE
                    && !factions.isExtinct(f) && villages.countOf(f) > 0) {
                consider(f, pool, config);
            }
        }
        rememberVillages();
    }

    /** Só aloca quando aparece um reino novo, como o registro de reinos. */
    private void makeRoom(int count) {
        if (count > restUntil.length) {
            int before = ordered.length;
            restUntil = Arrays.copyOf(restUntil, 2 * count);
            ordered = Arrays.copyOf(ordered, 2 * count);
            Arrays.fill(ordered, before, ordered.length, NONE);
            adults = Arrays.copyOf(adults, 2 * count);
        }
    }

    private void noticeLostVillages() {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v) || seenOwner[v] == NONE || seenOwner[v] == villages.factionOf(v)
                    || seenName[v] != villages.nameSeedOf(v)) {
                continue;
            }
            int loser = seenOwner[v];
            int winner = villages.factionOf(v);
            Chronicle.Entry capture = chronicle.captureOf(seenName[v]);
            int line = capture == null ? NONE : capture.id;
            resent(loser, winner, VILLAGE_GRUDGE, line);
            int march = marchOf(winner);
            if (march != NONE && marches[march].target == v && !marches[march].isHelp()
                    && marches[march].targetName == seenName[v]) {
                if (capture != null) {
                    capture.because = marches[march].line;
                }
                win(marches[march], line);
            }
        }
    }

    private void rememberVillages() {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            seenOwner[v] = villages.exists(v) ? villages.factionOf(v) : NONE;
            seenName[v] = villages.exists(v) ? villages.nameSeedOf(v) : 0;
        }
    }

    private void countSoldiers(CreaturePool pool, CreatureConfig config) {
        Arrays.fill(adults, 0);
        for (March m : marches) {
            m.alive = 0;
            m.gathered = 0;
            m.seen = false;
        }
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.factionId < 0) {
                continue;
            }
            if (c.isAdult(config)) {
                adults[c.factionId]++;
            }
            if (!c.soldier) {
                continue;
            }
            int march = marchOf(c.factionId);
            if (march == NONE) {
                c.soldier = false;
                continue;
            }
            marches[march].alive++;
            if (c.hunger >= EATS_RATION_AT && marches[march].rations > 0) {
                marches[march].rations--;
                c.hunger = 0f;
            }
            int steps = stepsToGoal(march, world.index(c.tileX(), c.tileY()));
            if (steps <= GATHERED_TILES) {
                marches[march].gathered++;
            }
            marches[march].seen |= steps <= SEEN_TILES && marches[march].phase == Phase.MARCHING;
        }
    }

    private void advance(March m) {
        m.seconds++;
        if (factions.isExtinct(m.attacker) || m.alive == 0 && m.phase == Phase.RETURNING) {
            relations.standFor(index(m), NONE, NONE);
            m.attacker = NONE;
            return;
        }
        if (m.phase == Phase.RETURNING) {
            if (m.seconds >= RETURN_SECONDS || m.gathered == m.alive) {
                m.attacker = NONE; // os soldados notam no próximo segundo
            }
            return;
        }
        chronicle.keepWar(m.attacker, m.defender);
        if (m.isHelp()) {
            March called = marches[m.called];
            boolean goesOn = called.attacker != NONE && called.line == m.calledLine && called.phase != Phase.RETURNING;
            if (!goesOn || !relations.allied(m.attacker, m.caller) && called.guarantor != m.attacker) {
                sendHome(m, Chronicle.Cause.RECALLED, NONE);
                return;
            }
            // Chegou quem já está no cerco: a dois passos de lutar.
            m.arrived |= m.phase == Phase.MARCHING && m.gathered > 0;
        }
        boolean targetStands = villages.exists(m.target) && villages.nameSeedOf(m.target) == m.targetName
                && villages.factionOf(m.target) == (m.isRelief() ? m.caller : m.defender);
        if (!targetStands) {
            giveUp(m, Chronicle.Cause.LOST_TARGET);
        } else if (m.alive < m.enlisted * RETREAT_FRACTION) {
            giveUp(m, Chronicle.Cause.LOSSES);
        } else if (m.phase == Phase.GATHERING) {
            if (villages.exists(m.home) && villages.factionOf(m.home) == m.attacker) {
                m.goal = villages.centerOf(m.home);
            }
            if (m.gathered >= m.alive * 0.75f || m.seconds >= (m.isHelp() ? HELP_GATHER_SECONDS : GATHER_SECONDS)) {
                m.phase = Phase.MARCHING;
                m.seconds = 0;
                m.goal = villages.centerOf(m.target);
            }
        } else {
            m.goal = villages.centerOf(m.target);
            // Com o cerco já apertando, espera: falta pouco para um lado ou outro.
            if (m.seconds >= MARCH_SECONDS && !villages.isUnderSiege(m.target) && !m.isHelp()) {
                giveUp(m, Chronicle.Cause.DELAY);
            }
        }
    }

    // ----------------------------------------------------------- fim da marcha

    private void win(March m, int captureLine) {
        dismiss(m, true, false, captureLine);
        fulfil(m);
        rest(m.attacker, REST_AFTER_VICTORY);
        forgive(m.attacker, m.defender);
        int attacker = m.attacker;
        m.attacker = NONE; // quem marchou fica por lá, na vila nova
        makePeace(attacker, m.defender, Chronicle.Cause.VICTORY, captureLine, true);
    }

    private void rest(int faction, float seconds) {
        restUntil[faction] = now + seconds + REST_PER_VILLAGE * villages.countOf(faction);
    }

    /** A ordem do jogador foi cumprida, dando certo ou não. */
    private void fulfil(March m) {
        if (ordered[m.attacker] == m.defender) {
            ordered[m.attacker] = NONE;
        }
    }

    private void giveUp(March m, Chronicle.Cause cause) {
        if (m.isHelp()) {
            sendHome(m, cause, NONE);
            return;
        }
        turnBack(m, cause);
        makePeace(m.attacker, m.defender, cause, m.retreatLine, true);
    }

    private void turnBack(March m, Chronicle.Cause cause) {
        fulfil(m);
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.MARCH_ENDED, cause, m.attacker, m.goal);
        entry.other = m.defender;
        entry.village = m.targetName;
        entry.amount = m.alive;
        entry.otherAmount = m.enlisted;
        entry.because = m.line;
        m.retreatLine = entry.id;
        if (m.isHelp()) {
            restUntil[m.attacker] = Math.max(restUntil[m.attacker], now + REST_AFTER_HELP);
            relations.standFor(index(m), NONE, NONE);
        } else {
            dismiss(m, false, cause == Chronicle.Cause.PLAYER, entry.id);
            rest(m.attacker, REST_AFTER_DEFEAT);
            forgive(m.attacker, m.defender);
        }
        m.phase = Phase.RETURNING;
        m.seconds = 0;
        if (villages.exists(m.home) && villages.factionOf(m.home) == m.attacker) {
            m.goal = villages.centerOf(m.home);
        }
    }

    /**
     * Um tratado, ou só uma trégua se um deles veio ajudar; a não ser que o
     * outro lado também esteja marchando contra este.
     */
    private void makePeace(int attacker, int defender, Chronicle.Cause cause, int because, boolean signs) {
        int back = marchOf(defender);
        if (back != NONE && marches[back].defender == attacker
                && marches[back].phase != Phase.RETURNING || factions.isExtinct(defender)) {
            return;
        }
        Chronicle.Entry end = chronicle.endWar(attacker, defender, cause, because);
        if ((end == null || !signs || !treaties.sign(end)) && treaties.between(attacker, defender) == NONE) {
            relations.makeTruce(attacker, defender, TRUCE_SECONDS);
        }
    }

    // ------------------------------------------------------ a mão do jogador

    /** O jogador manda {@code f} atacar {@code enemy}. Não há trégua nem descanso que segure. */
    public Order order(int f, int enemy, CreaturePool pool, CreatureConfig config) {
        makeRoom(factions.factionCount());
        relations.endTruce(f, enemy);
        int capital = villages.capitalOf(f);
        chronicle.beginWar(f, enemy, Chronicle.Cause.PLAYER, NONE,
                capital == NONE ? 0 : villages.centerOf(capital), 0, 0);
        ordered[f] = enemy;
        if (marchOf(f) != NONE) {
            return marches[marchOf(f)].defender == enemy
                    && marches[marchOf(f)].phase != Phase.RETURNING ? Order.MARCHES : Order.WAITS;
        }
        reachFrom(f);
        if (targetFor(f, enemy, 0f) == NONE) {
            return Order.NO_PATH;
        }
        return obey(f, pool, config) ? Order.MARCHES : Order.WAITS;
    }

    private boolean obey(int f, CreaturePool pool, CreatureConfig config) {
        March free = freeMarch();
        if (free == null) {
            return false;
        }
        reachFrom(f);
        return depart(free, f, targetFor(f, ordered[f], 0f), Chronicle.Cause.PLAYER, NONE, 0, 0, pool, config);
    }

    /** O jogador põe os dois em trégua. @return se havia guerra entre eles */
    public boolean imposePeace(int a, int b) {
        makeRoom(factions.factionCount());
        boolean atWar = chronicle.atWar(a, b);
        for (March m : marches) {
            if (m.phase != Phase.RETURNING && (m.attacker == a && m.defender == b
                    || m.attacker == b && m.defender == a)) {
                turnBack(m, Chronicle.Cause.PLAYER);
            }
        }
        ordered[a] = ordered[a] == b ? NONE : ordered[a];
        ordered[b] = ordered[b] == a ? NONE : ordered[b];
        forgive(a, b);
        forgive(b, a);
        Chronicle.Entry end = chronicle.endWar(a, b, Chronicle.Cause.PLAYER, NONE);
        if (end == null || !treaties.sign(end)) {
            relations.endTruce(a, b);
            relations.makeTruce(a, b, IMPOSED_TRUCE_SECONDS);
        }
        return atWar;
    }

    /** A lei da guerra foi desligada: todo exército volta, e toda guerra acaba. */
    public void standDown() {
        for (March m : marches) {
            if (m.attacker != NONE && m.phase != Phase.RETURNING) {
                turnBack(m, Chronicle.Cause.PLAYER);
            }
        }
        Arrays.fill(ordered, NONE);
        chronicle.endAllWars(Chronicle.Cause.PLAYER);
    }

    // -------------------------------------------------------- decidir e partir

    /** Há motivo, alvo e gente? Então o reino marcha. */
    private void consider(int f, CreaturePool pool, CreatureConfig config) {
        March free = freeMarch();
        if (free == null || adults[f] * MAX_ARMY_FRACTION < MIN_ARMY || relations.peoples().of(f).isClosed()) {
            return;
        }
        Grudge worst = null;
        Grudge hunger = null;
        for (Grudge g : grudges) {
            if (g.of != f) {
                continue;
            }
            if (g.by == NONE) {
                float enough = Math.max(STARVED_FOR_WAR, STARVED_FRACTION * factions.memberCountOf(f));
                hunger = weightNow(g) >= enough ? g : hunger;
            } else if (weightNow(g) >= GRUDGE_FOR_WAR * crowns.patienceOf(f)
                    * relations.peoples().of(f).patience
                    * (relations.wary(f, g.by) ? WARY_PATIENCE : 1f) && !factions.isExtinct(g.by)
                    && (worst == null || weightNow(g) > weightNow(worst))) {
                worst = g;
            }
        }
        int land = territory.tileCountOf(f);
        boolean crowded = factions.memberCountOf(f) * 1000 >= CROWDED_PER_THOUSAND * land;
        reachFrom(f);
        if (worst != null && depart(free, f, targetFor(f, worst.by, 0f),
                Chronicle.Cause.REVENGE, worst.line, Math.round(weightNow(worst)), 0, pool, config)) {
            return;
        }
        if (hunger != null && depart(free, f, targetFor(f, NONE, 0f),
                Chronicle.Cause.HUNGER, hunger.line, Math.round(weightNow(hunger)), 0, pool, config)) {
            return;
        }
        if (crowded && depart(free, f, targetFor(f, NONE, 0f),
                Chronicle.Cause.LAND, NONE, factions.memberCountOf(f), land, pool, config)) {
            return;
        }
        int weak = targetFor(f, NONE, STRONGER);
        if (weak != NONE) {
            depart(free, f, weak, Chronicle.Cause.STRENGTH, NONE, factions.memberCountOf(f),
                    factions.memberCountOf(villages.factionOf(weak)), pool, config);
        }
    }

    private March freeMarch() {
        for (March m : marches) {
            if (m.attacker == NONE) {
                return m;
            }
        }
        return null;
    }

    // --------------------------------------------------------------- o aliado

    /**
     * O aliado de quem ataca é chamado a atacar junto, e o de quem defende, a
     * defender. Se o ataque rompeu um tratado, o fiador dele também.
     */
    private void callAllies(int i, CreaturePool pool, CreatureConfig config, Works works) {
        March m = marches[i];
        if (m.attacker == NONE || m.isHelp() || m.phase == Phase.RETURNING) {
            return;
        }
        for (int side = 0; side < m.reply.length; side++) {
            int caller = side == 0 ? m.attacker : m.defender;
            int foe = side == 0 ? m.defender : m.attacker;
            int ally = side < 2 ? relations.allyOf(caller) : m.guarantor;
            if (ally == NONE || ally == foe || m.reply[side] == Aid.Answer.COMES || villages.countOf(ally) == 0
                    || factions.isExtinct(ally) || side == 2 && ally == relations.allyOf(caller)) { // já foi chamado
                continue;
            }
            Aid.Answer answer = answer(i, side, ally, caller, foe, pool, config, works);
            // Ele pensa de novo a cada cinco segundos, mas a crônica só conta a primeira recusa.
            if (answer != Aid.Answer.COMES && m.reply[side] == Aid.Answer.NONE) {
                Chronicle.Entry entry = chronicle.write(Chronicle.Kind.ALLY_REFUSED, causeOf(answer), ally,
                        villages.centerOf(m.target));
                entry.other = caller;
                entry.village = m.targetName;
                entry.amount = foe;
                entry.second = side == 0 ? ATTACKS : DEFENDS;
                entry.because = m.line;
            }
            m.reply[side] = answer;
        }
    }

    private Aid.Answer answer(int i, int side, int ally, int caller, int foe, CreaturePool pool,
                              CreatureConfig config, Works works) {
        March m = marches[i];
        March free = freeMarch();
        int center = villages.centerOf(m.target);
        reachFrom(ally, MAX_HELP_TILES);
        int steps = reach[center];
        int home = steps == UNREACHABLE ? NONE : reachedFrom[center];
        int gathering = m.phase == Phase.GATHERING ? (int) Aid.GATHER_SECONDS : 0;
        float foeArrives = Math.max(0f, gathering + Aid.secondsFor(m.steps) - m.seconds);
        int wanted = Math.max(Aid.MIN_HELP, side == 0 ? m.enlisted / 2 : m.alive - villages.guardsOf(m.target) + 2);
        int spare = Math.min(Math.min(wanted, MAX_ARMY), (int) (adults[ally] * Aid.MOST_OF_ADULTS));
        int fed = home == NONE ? 0
                : Aid.fedBy(works.stockOf(home, Works.Good.MEAL), villages.residentsOf(home), steps);
        Aid.Answer answer = Aid.judge(free == null || marchOf(ally) != NONE, isInDanger(ally),
                relations.atTruce(ally, foe), steps, foeArrives, spare, fed);
        if (answer != Aid.Answer.COMES) {
            return answer;
        }
        gatherAt(free, m.target, side != 0);
        int army = Math.min(spare, fed);
        discharge(ally, pool);
        if (countCallable(free, ally, CALL_TILES, pool, config) < Aid.MIN_HELP) {
            return Aid.Answer.FEW;
        }
        free.caller = caller;
        free.called = i;
        free.calledLine = m.line;
        free.defends = side != 0;
        if (side == 2) {
            relations.makeTruce(ally, caller, GUARANTOR_TRUCE_SECONDS); // lutam lado a lado
        }
        enlist(free, ally, foe, m.target, army, pool, config);
        free.rations = free.enlisted * Aid.mealsEach(steps);
        works.takeOut(home, Works.Good.MEAL, free.rations);
        writeDeparture(free, Chronicle.Cause.ALLY, m.line, caller, 0);
        if (side == 0) {
            relations.standFor(index(free), ally, caller);
        }
        return answer;
    }

    /** Quem voltou neste mesmo segundo já não é soldado: senão entraria na marcha nova sem ser chamado. */
    private static void discharge(int f, CreaturePool pool) {
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.factionId == f) {
                c.soldier = false;
            }
        }
    }

    /** Alguém marcha contra o reino, ou cerca uma vila dele. */
    private boolean isInDanger(int f) {
        for (March m : marches) {
            if (m.attacker != NONE && m.defender == f && m.phase != Phase.RETURNING) {
                return true;
            }
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && villages.factionOf(v) == f && villages.isUnderSiege(v)) {
                return true;
            }
        }
        return false;
    }

    private static Chronicle.Cause causeOf(Aid.Answer answer) {
        switch (answer) {
            case BUSY:       return Chronicle.Cause.BUSY;
            case THREATENED: return Chronicle.Cause.THREATENED;
            case AT_PEACE:   return Chronicle.Cause.PEACE;
            case TOO_FAR:    return Chronicle.Cause.DISTANCE;
            case FEW:        return Chronicle.Cause.FEW;
            default:         return Chronicle.Cause.HUNGER;
        }
    }

    /**
     * A marcha acabou: quem veio por causa dela, dos dois lados, volta no
     * mesmo instante, e a guerra dele acaba junto.
     *
     * @param taken  a vila foi tomada
     * @param player foi o jogador que a parou
     */
    private void dismiss(March m, boolean taken, boolean player, int line) {
        for (March help : marches) {
            if (help.attacker == NONE || !help.isHelp() || help.phase == Phase.RETURNING
                    || marches[help.called] != m || help.calledLine != m.line) {
                continue;
            }
            Chronicle.Cause cause = player ? Chronicle.Cause.PLAYER
                    : taken && !help.arrived ? Chronicle.Cause.TOO_LATE
                    : taken || help.defends && !stillHolds(help)
                    ? help.defends ? Chronicle.Cause.LOST_TARGET : Chronicle.Cause.VICTORY
                    : help.defends ? Chronicle.Cause.RELIEVED : Chronicle.Cause.RECALLED;
            sendHome(help, cause, line);
        }
    }

    private boolean stillHolds(March relief) {
        return villages.exists(relief.target) && villages.nameSeedOf(relief.target) == relief.targetName
                && villages.factionOf(relief.target) == relief.caller;
    }

    /** Quem foi ajudar volta. A guerra dele acaba também, a não ser que tenha outra ordem do jogador. */
    private void sendHome(March m, Chronicle.Cause cause, int because) {
        turnBack(m, cause);
        if (ordered[m.attacker] != m.defender) {
            makePeace(m.attacker, m.defender, cause, because == NONE ? m.retreatLine : because, false);
        }
    }

    private int index(March m) {
        for (int i = 0; i < CAPACITY; i++) {
            if (marches[i] == m) {
                return i;
            }
        }
        return NONE;
    }

    private void reachFrom(int f) {
        reachFrom(f, MAX_MARCH_TILES);
    }

    /** Passos a pé da vila mais próxima do reino até cada tile. */
    private void reachFrom(int f, int limit) {
        Arrays.fill(reach, UNREACHABLE);
        int tail = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && villages.factionOf(v) == f) {
                int center = villages.centerOf(v);
                reach[center] = 0;
                reachedFrom[center] = (byte) v;
                queue[tail++] = center;
            }
        }
        spread(reach, tail, limit, reachedFrom);
    }

    /**
     * A vila inimiga mais fácil: perto e com pouca gente em volta.
     *
     * @param enemy    só deste reino; {@link #NONE} para qualquer um
     * @param stronger só de reino com esta fração da gente de {@code f}, ou menos
     */
    private int targetFor(int f, int enemy, float stronger) {
        int best = NONE;
        int bestCost = Integer.MAX_VALUE;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v)) {
                continue;
            }
            int owner = villages.factionOf(v);
            int steps = reach[villages.centerOf(v)];
            if (steps == UNREACHABLE || !relations.hostile(f, owner) && !treaties.mayBreak(f, owner)
                    || enemy != NONE && owner != enemy
                    || factions.memberCountOf(owner) * stronger > factions.memberCountOf(f)) {
                continue;
            }
            int cost = steps + 4 * villages.guardsOf(v);
            if (cost < bestCost) {
                best = v;
                bestCost = cost;
            }
        }
        return best;
    }

    private boolean depart(March m, int f, int target, Chronicle.Cause cause, int because,
                           int amount, int otherAmount, CreaturePool pool, CreatureConfig config) {
        if (target == NONE) {
            return false;
        }
        int wanted = Math.max(MIN_ARMY, villages.guardsOf(target) + ARMY_MARGIN);
        boolean isOrder = cause == Chronicle.Cause.PLAYER;
        if (isOrder) {
            wanted = Math.min(wanted, Math.max(MIN_ORDERED_ARMY,
                    Math.min(MAX_ARMY, (int) (adults[f] * MAX_ARMY_FRACTION))));
        } else if (wanted > MAX_ARMY || wanted > adults[f] * MAX_ARMY_FRACTION) {
            return false; // defendida demais para a gente que tem
        }
        int defender = villages.factionOf(target);
        gatherAt(m, target, false);
        discharge(f, pool);
        if (countCallable(m, f, CALL_TILES, pool, config) < (isOrder ? MIN_ORDERED_ARMY : wanted)) {
            return false;
        }
        m.caller = NONE;
        m.defends = false;
        m.rations = 0;
        enlist(m, f, defender, target, wanted, pool, config);
        writeDeparture(m, cause, because, amount, otherAmount);
        m.guarantor = treaties.breach(f, defender, cause, m.line);
        return true;
    }

    /** O exército se junta na vila do reino mais perto do alvo, na última conta de {@link #reachFrom}. */
    private void gatherAt(March m, int target, boolean defends) {
        m.home = reachedFrom[villages.centerOf(target)];
        m.steps = reach[villages.centerOf(target)];
        m.goal = villages.centerOf(m.home);
        // Decidido agora, e não lido da marcha: ali ainda está o alvo da última, que o save não guarda.
        refreshField(m, defends ? NONE : target);
    }

    private void enlist(March m, int f, int enemy, int target, int wanted, CreaturePool pool, CreatureConfig config) {
        m.attacker = f;
        m.defender = enemy;
        m.target = target;
        m.targetName = villages.nameSeedOf(target);
        m.phase = Phase.GATHERING;
        m.seconds = 0;
        m.enlisted = 0;
        m.arrived = false;
        m.guarantor = NONE;
        Arrays.fill(m.reply, Aid.Answer.NONE);
        // Primeiro quem está mais perto.
        for (int radius = 5; radius <= CALL_TILES && m.enlisted < wanted; radius += 5) {
            for (int i = 0, n = pool.activeCount(); i < n && m.enlisted < wanted; i++) {
                Creature c = pool.activeAt(i);
                if (isCallable(m, c, f, radius, config)) {
                    c.soldier = true;
                    m.enlisted++;
                    if (c.state == CreatureState.WANDERING || c.state == CreatureState.SEEKING_MATE) {
                        c.state = CreatureState.MARCHING;
                        c.targetTile = -1;
                        c.targetMateSlot = -1;
                    }
                }
            }
        }
        m.alive = m.enlisted;
        m.seen = false;
    }

    private void writeDeparture(March m, Chronicle.Cause cause, int because, int amount, int otherAmount) {
        int warLine = chronicle.beginWar(m.attacker, m.defender, cause, because, m.goal, amount, otherAmount);
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.MARCH_BEGAN, cause, m.attacker, m.goal);
        entry.other = m.defender;
        entry.village = m.targetName;
        entry.amount = m.enlisted;
        entry.otherAmount = m.isHelp() ? m.caller : 0;
        entry.second = m.isHelp() ? m.defends ? DEFENDS : ATTACKS : Chronicle.NONE;
        entry.because = warLine;
        m.line = entry.id;
    }

    private int countCallable(March m, int f, int radius, CreaturePool pool, CreatureConfig config) {
        int total = 0;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            if (isCallable(m, pool.activeAt(i), f, radius, config)) {
                total++;
            }
        }
        return total;
    }

    private boolean isCallable(March m, Creature c, int f, int radius, CreatureConfig config) {
        float lifespan = c.maxAgeSeconds > 0f ? c.maxAgeSeconds : config.maxAgeSeconds;
        return c.factionId == f && !c.soldier && c.isAdult(config) && c.health > 0.5f
                && lifespan - c.age > SECONDS_LEFT_TO_LIVE
                && m.distance[world.index(c.tileX(), c.tileY())] <= radius;
    }

    // --------------------------------------------------------------- caminhos

    /** Refaz o campo se o destino, a muralha no caminho ou o terreno mudou. */
    private void refreshField(March m, int wall) {
        if (m.fieldGoal == m.goal && m.fieldWall == wall && m.fieldVersion == world.version()) {
            return;
        }
        m.fieldGoal = m.goal;
        m.fieldWall = wall;
        m.fieldVersion = world.version();
        Arrays.fill(m.distance, UNREACHABLE);
        m.distance[m.goal] = 0;
        queue[0] = m.goal;
        fieldTarget = barrier != null ? wall : NONE;
        spread(m.distance, 1, UNREACHABLE - 1, null);
        fieldTarget = NONE;
    }

    /** Busca em largura a partir do que já está na fila. */
    private void spread(short[] steps, int tail, int limit, byte[] source) {
        int width = world.width();
        for (int head = 0; head < tail; head++) {
            int tile = queue[head];
            if (steps[tile] >= limit) {
                continue;
            }
            int x = tile % width;
            for (int side = 0; side < 4; side++) {
                int nx = x + (side == 0 ? -1 : side == 1 ? 1 : 0);
                int ny = tile / width + (side == 2 ? -1 : side == 3 ? 1 : 0);
                if (!world.inBounds(nx, ny)) {
                    continue;
                }
                int next = world.index(nx, ny);
                if (steps[next] != UNREACHABLE || !world.tileAtUnsafe(nx, ny).walkable()
                        || fieldTarget != NONE && barrier.blocks(fieldTarget, next)) {
                    continue;
                }
                steps[next] = (short) (steps[tile] + 1);
                if (source != null) {
                    source[next] = source[tile];
                }
                queue[tail++] = next;
            }
        }
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(tick);
        for (March m : marches) {
            out.writeInt(m.attacker);
            if (m.attacker == NONE) {
                continue;
            }
            out.writeInt(m.defender);
            out.writeByte(m.home);
            out.writeByte(m.target);
            out.writeInt(m.targetName);
            out.writeByte(m.phase.ordinal());
            out.writeInt(m.seconds);
            out.writeInt(m.enlisted);
            out.writeInt(m.alive);
            out.writeBoolean(m.seen);
            out.writeInt(m.line);
            out.writeInt(m.goal);
            out.writeInt(m.steps);
            out.writeByte(m.reply[0].ordinal());
            out.writeByte(m.reply[1].ordinal());
            out.writeByte(m.reply[2].ordinal());
            out.writeInt(m.guarantor);
            out.writeInt(m.caller);
            if (m.isHelp()) {
                out.writeByte(m.called);
                out.writeInt(m.calledLine);
                out.writeBoolean(m.defends);
                out.writeBoolean(m.arrived);
                out.writeInt(m.rations);
            }
        }
        for (Grudge g : grudges) {
            out.writeInt(g.of);
            if (g.of != NONE) {
                out.writeInt(g.by);
                out.writeFloat(g.weight);
                out.writeFloat(g.at);
                out.writeInt(g.line);
            }
        }
        for (int f = 0; f < factions.factionCount(); f++) {
            out.writeFloat(f < restUntil.length ? restUntil[f] : 0f);
            out.writeShort(f < ordered.length ? ordered[f] : NONE);
        }
    }

    /** @param version a do save: antes da 14 o jogador não mandava reino nenhum atacar */
    public void readFrom(DataInput in, int version, float seconds) throws IOException {
        now = seconds;
        int count = factions.factionCount();
        makeRoom(count);
        tick = in.readInt();
        for (March m : marches) {
            m.attacker = in.readInt();
            require(m.attacker >= NONE && m.attacker < count, "marcha de " + m.attacker);
            if (m.attacker == NONE) {
                continue;
            }
            m.defender = in.readInt();
            m.home = in.readByte();
            m.target = in.readByte();
            m.targetName = in.readInt();
            m.phase = Phase.VALUES[in.readByte()];
            m.seconds = in.readInt();
            m.enlisted = in.readInt();
            m.alive = in.readInt();
            m.seen = in.readBoolean();
            m.line = in.readInt();
            m.goal = in.readInt();
            require(m.defender >= 0 && m.defender < count, "marcha contra " + m.defender);
            require(m.home >= 0 && m.home < Villages.CAPACITY && m.target >= 0
                    && m.target < Villages.CAPACITY, "vilas da marcha");
            require(m.goal >= 0 && m.goal < world.tileCount(), "destino " + m.goal);
            if (version >= 19) {
                readAid(in, m, version, count);
            }
        }
        for (Grudge g : grudges) {
            g.of = in.readInt();
            if (g.of != NONE) {
                g.by = in.readInt();
                g.weight = in.readFloat();
                g.at = in.readFloat();
                g.line = in.readInt();
                require(g.of >= 0 && g.of < count && g.by >= NONE && g.by < count, "mágoa de " + g.of);
            }
        }
        for (int f = 0; f < count; f++) {
            restUntil[f] = in.readFloat();
            ordered[f] = version >= 14 ? in.readShort() : NONE;
            require(ordered[f] >= NONE && ordered[f] < count, "ordem de atacar " + ordered[f]);
        }
        rememberVillages();
    }

    /** Antes da versão 19 ninguém chamava o aliado: a marcha em curso o chama agora. */
    private void readAid(DataInput in, March m, int version, int count) throws IOException {
        m.steps = in.readInt();
        for (int side = 0; side < (version >= 20 ? 3 : 2); side++) {
            int answer = in.readByte();
            require(answer >= 0 && answer < Aid.Answer.VALUES.length, "resposta do aliado " + answer);
            m.reply[side] = Aid.Answer.VALUES[answer];
        }
        if (version >= 20) {
            m.guarantor = in.readInt();
            require(m.guarantor >= NONE && m.guarantor < count, "fiador " + m.guarantor);
        }
        m.caller = in.readInt();
        require(m.caller >= NONE && m.caller < count, "ajuda a " + m.caller);
        if (m.isHelp()) {
            m.called = in.readByte();
            m.calledLine = in.readInt();
            m.defends = in.readBoolean();
            m.arrived = in.readBoolean();
            m.rations = in.readInt();
            require(m.rations >= 0, "refeições da marcha " + m.rations);
            require(m.called >= 0 && m.called < CAPACITY, "chamado " + m.called);
            if (m.phase != Phase.RETURNING && !m.defends) {
                relations.standFor(index(m), m.attacker, m.caller);
            }
        }
    }

    private static void require(boolean condition, String what) throws IOException {
        if (!condition) {
            throw new IOException("guerra impossível no save: " + what);
        }
    }
}
