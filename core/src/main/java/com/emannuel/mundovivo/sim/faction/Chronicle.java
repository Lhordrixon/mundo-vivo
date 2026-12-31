package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * A crônica do mundo: quem, onde, quando, o que houve e por qual causa.
 *
 * <p>Quem escreve é o próprio lugar onde o fato acontece: a morte em
 * {@code Simulation.die}, a vila em {@link Villages}, a terra em
 * {@link Territory}. A causa vai junto, na hora, e nunca é adivinhada
 * depois. Quando um fato provocou outro, a linha do segundo guarda o número
 * da linha do primeiro ({@link Entry#because}), e dá para seguir a corrente
 * até a origem. Causa que ninguém mediu fica escrita como desconhecida.
 * Aqui só há números; as frases são montadas em {@code render/ChronicleText},
 * quando alguém lê.
 *
 * <p>São dois cadernos, cada um com lugar contado. O das <b>vidas</b>
 * recebe centenas de linhas por minuto e esquece as mais antigas. O da
 * <b>história</b> (reinos, vilas, terra e guerra) enche devagar. As somas
 * por reino nunca se perdem. Por quê: docs/decisoes/0014-cronica-do-mundo.md.
 *
 * <p>Escrever não aloca: as linhas são criadas uma vez e reaproveitadas.
 * Ler a crônica não muda a simulação, que nunca a consulta para decidir.
 */
public final class Chronicle {

    /** O que houve. Novas só no fim: o número vai no save. */
    public enum Kind {
        KINGDOM_FOUNDED, KINGDOM_FELL,
        VILLAGE_FOUNDED, VILLAGE_TAKEN, VILLAGE_ENDED,
        LAND_TAKEN, WAR_BEGAN, WAR_ENDED,
        BIRTH, DEATH,
        /** O último morador morreu ou foi embora, e as casas começam a cair. */
        VILLAGE_DESERTED,
        /** Um reino junta gente e parte para tomar uma vila. */
        MARCH_BEGAN,
        /** A marcha desiste. Quando vence, a linha é a da vila tomada. */
        MARCH_ENDED,
        /** Dois reinos se juntam contra um terceiro, que fica em {@code amount}. */
        ALLIANCE_MADE, ALLIANCE_ENDED,
        /** Morre o último bicho de uma espécie, que fica em {@code amount}. */
        ANIMALS_GONE,
        /** Um incêndio se apaga. Árvores queimadas em {@code amount}, e casas em {@code otherAmount}. */
        WILDFIRE,
        /**
         * Alguém passa a reinar. Antes reinava {@code second}, por
         * {@code amount} segundos; a casa é a de {@code third}.
         */
        KING_CROWNED,
        /** A capital passa para outra vila. O nome da antiga, em número, em {@code amount}. */
        CAPITAL_MOVED,
        /** Uma força da natureza. Mortos até agora em {@code amount}, e casas em {@code otherAmount}. */
        DISASTER,
        /** O jogador impõe trégua a dois reinos que não estavam em guerra. */
        TRUCE_IMPOSED,
        /** O jogador muda uma lei do mundo: a lei em {@code amount}, e o ponto dela em {@code otherAmount}. */
        LAW_CHANGED,
        /** Um reino forja o primeiro ferro dele. */
        FIRST_IRON,
        /** O jogador ergue uma barragem num rio. */
        DAM_RAISED,
        /** Ela cai. A água que desceu em {@code amount}, e as casas que ela alcançou em {@code otherAmount}. */
        DAM_FELL,
        /** Uma roda de moinho para por falta de água, e volta a girar. */
        WHEEL_STOPPED, WHEEL_TURNS,
        /** Quem levava carga ergue uma ponte. A vila do outro lado, em número, em {@code amount}. */
        BRIDGE_BUILT,
        /** Uma ponte cai. */
        BRIDGE_FELL,
        /** O caminho entre duas vilas firmou. A outra em {@code amount}, e os passos em {@code otherAmount}. */
        ROAD_MADE,
        /** Duas vilas passam a trocar comida. A outra em {@code amount}. */
        TRADE_BEGAN,
        /** Uma família chega à vila nova. A de onde saiu em {@code amount}, e quantos são em {@code otherAmount}. */
        FAMILY_MOVED,
        /** Falta comida e não há para onde ir: a vila trabalha só no que se come. */
        VILLAGE_SPARES,
        /** Alguém passa a saber fazer ferramentas. Quem ensinou em {@code second}. */
        CRAFT_LEARNED,
        /** Quem sabia, em {@code person}, era o último da vila. */
        CRAFT_LOST,
        /** O aliado chamado não vai. Quem chamou em {@code other}, e contra quem em {@code amount}. */
        ALLY_REFUSED,
        /**
         * Dois reinos assinam um tratado. Deve {@code kingdom} a {@code other}:
         * quantas refeições em {@code amount}; e o fiador, ou {@link #NONE}, em
         * {@code otherAmount}.
         */
        TREATY_SIGNED,
        /** O prazo do tratado passou, e ele foi cumprido. */
        TREATY_ENDED,
        /**
         * Alguém o rompe. Por não pagar: o que devia em {@code amount} e o que
         * entregou em {@code otherAmount}. Por atacar: o fiador em {@code amount}.
         */
        TREATY_BROKEN,
        /** O fiador, em {@code amount}, já não garante. Quem fica no lugar dele em {@code otherAmount}. */
        GUARANTOR_CHANGED,
        /** Chegou a última parte do que se devia. */
        DEBT_PAID,
        /** Chega um monstro ou uma lendária: qual, em {@code amount}. Pela mão do jogador, a causa diz. */
        MONSTER_CAME,
        /** Morre um monstro, de {@code amount}; a causa diz de quê. */
        MONSTER_FELL,
        /** A lendária de {@code amount} vai embora viva. */
        MONSTER_LEFT,
        /** Dois poderes se encontraram e deu no que nenhum dá sozinho: qual mistura, em {@code amount}. */
        MIX;

        static final Kind[] VALUES = values();

        public boolean isLife() {
            return this == BIRTH || this == DEATH;
        }
    }

    /** Por que houve. Novas só no fim: o número vai no save. */
    public enum Cause {
        UNKNOWN,
        /** O mundo começou assim. */
        WORLD_BEGAN,
        /** O jogador quis. */
        PLAYER,
        PARENTS,
        HUNGER, OLD_AGE, COMBAT, LIGHTNING, DROWNING,
        /** Gente do reino junta no mesmo lugar. */
        GATHERING,
        /** Mais inimigos que defensores em volta. */
        SIEGE,
        /** Ninguém mais morava lá. */
        EMPTINESS,
        /** O chão virou água ou montanha. */
        TERRAIN,
        /** Dois minutos sem ninguém morrer em luta. */
        PEACE,
        /** Um dos lados deixou de existir. */
        FALL,
        /** O último morador está vivo, mas mora longe agora. */
        DEPARTURE,
        /** Gente demais para a terra que o reino tem. */
        LAND,
        /** O outro reino matou gente deste, ou tomou uma vila dele. */
        REVENGE,
        /** Muito mais gente que o outro reino. */
        STRENGTH,
        /** Quem marchou tomou a vila que queria. */
        VICTORY,
        /** Gente demais morreu na marcha. */
        LOSSES,
        /** A marcha não tomou a vila a tempo. */
        DELAY,
        /** A vila acabou, ou já era de outro reino. */
        LOST_TARGET,
        /** Uma vila longe demais da capital de um reino grande. */
        DISTANCE,
        /** O mesmo vizinho mais forte feriu os dois. */
        COMMON_ENEMY,
        /** Os aliados juntos já são bem mais fortes que o inimigo. */
        THREAT_OVER,
        /** Um lobo faminto. */
        WOLF,
        /** Um incêndio. */
        FIRE,
        /** Filho, ou irmão, de quem reinava. */
        CHILD, SIBLING,
        /** Sem família que herde, reina quem melhor lidera. */
        CHOSEN,
        METEOR, TORNADO, QUAKE,
        /** Um vulcão, ou a lava dele. */
        LAVA,
        /** Gente que se junta entre as ruínas de outra vila. */
        RUINS,
        /** Uma flecha, de longe. */
        ARROW,
        /** A forja da vila, com o minério que a gente trouxe. */
        FORGE,
        /** A água não chegou. */
        WATER,
        /** Nenhum caminho até outra vila; ou o caminho custa mais do que ela oferece. */
        NO_PATH, NOT_WORTH,
        /** Uma vila bebeu do rio o que faltou aqui. */
        THIRST,
        /** Acompanhando quem sabe; ou errando até acertar. */
        TAUGHT, ALONE,
        /** O aliado chamou. */
        ALLY,
        /** O ataque que se foi impedir acabou. */
        RELIEVED,
        /** A vila caiu antes de o aliado chegar. */
        TOO_LATE,
        /** Quem chamou desistiu, ou deixou de ser aliado. */
        RECALLED,
        /** Por que o aliado não vai: há perigo em casa, a gente dele já marcha, ou é pouca. */
        THREATENED, BUSY, FEW,
        /** Quem devia não entregou a tempo. */
        UNPAID,
        /** Um bicho que não é lobo: urso, javali, tubarão. */
        BEAST,
        /** Um monstro ou uma lendária. */
        MONSTER,
        /** Uma maldição do jogador: peste ou granizo. */
        CURSE;

        public static final Cause[] VALUES = values();
    }

    /** Uma linha. O que não se aplica fica em {@link #NONE} ou zero. */
    public static final class Entry {
        public Kind kind = Kind.BIRTH;
        public Cause cause = Cause.UNKNOWN;
        /** O número da linha: cresce sempre, nos dois cadernos juntos. */
        public int id;
        /**
         * A linha do fato que provocou este, ou {@link #NONE}: ou a origem é
         * aqui mesmo, ou a causa não veio de um fato escrito. Leia com
         * {@link Chronicle#find}.
         */
        public int because;
        /** Segundos desde o começo do mundo. */
        public float time;
        /** De quem é o fato, e o outro reino envolvido. */
        public int kingdom;
        public int other;
        /** Quem nasceu, morreu, fundou, ou morava por último na vila. */
        public long person;
        /** Quem matou, ou um dos pais; e o outro dos pais. */
        public long second;
        public long third;
        /** Onde: o tile e a vila por perto, se havia uma. */
        public int tile;
        public int village;
        /**
         * Morte: idade em segundos. Vila fundada: gente junta. Terra tomada,
         * na luta ou não: tiles. Guerra: mortos de cada lado. Vila tomada:
         * também quantos inimigos havia a mais que defensores. Marcha: quantos
         * soldados, e quantos partiram. Começo de guerra: o que se mediu para
         * decidir (gente e terra; gente de um e do outro; mortos). Reino que
         * nasce de outro: a gente que parte, e quantas vilas; se foi pela
         * distância, quantos passos, ou zero se nem há caminho a pé. Aliança:
         * o inimigo comum.
         */
        public int amount;
        public int otherAmount;

        private void clear() {
            because = NONE;
            kingdom = NONE;
            other = NONE;
            person = NONE;
            second = NONE;
            third = NONE;
            village = 0;
            amount = 0;
            otherAmount = 0;
        }

        public boolean involves(long id) {
            return id != NONE && (person == id || second == id || third == id);
        }

        public boolean involvesKingdom(int id) {
            return kingdom == id || other == id;
        }

        private void writeTo(DataOutput out) throws IOException {
            out.writeByte(kind.ordinal());
            out.writeByte(cause.ordinal());
            out.writeInt(id);
            out.writeInt(because);
            out.writeFloat(time);
            out.writeShort(kingdom);
            out.writeShort(other);
            // Número de gente cabe em int: seriam dois bilhões de nascimentos.
            out.writeInt((int) person);
            out.writeInt((int) second);
            out.writeInt((int) third);
            out.writeInt(tile);
            out.writeInt(village);
            out.writeInt(amount);
            out.writeInt(otherAmount);
        }

        private void readFrom(DataInput in, int version, int tileCount, int factionCount)
                throws IOException {
            kind = Kind.VALUES[in.readByte()];
            cause = Cause.VALUES[in.readByte()];
            if (version >= 5) {
                id = in.readInt();
                because = in.readInt();
            }
            time = in.readFloat();
            kingdom = in.readShort();
            other = in.readShort();
            person = in.readInt();
            second = in.readInt();
            third = in.readInt();
            tile = in.readInt();
            village = in.readInt();
            amount = in.readInt();
            otherAmount = in.readInt();
            require(kingdom >= NONE && kingdom < factionCount, "reino " + kingdom);
            require(other >= NONE && other < factionCount, "reino " + other);
            require(tile >= 0 && tile < tileCount, "lugar " + tile);
        }
    }

    /** Um caderno de tamanho fixo: cheio, escreve por cima da linha mais velha. */
    private static final class Book {
        final Entry[] entries;
        int next;
        int size;

        Book(int capacity) {
            entries = new Entry[capacity];
            for (int i = 0; i < capacity; i++) {
                entries[i] = new Entry();
            }
        }

        Entry take() {
            Entry entry = entries[next];
            next = (next + 1) % entries.length;
            size = Math.min(size + 1, entries.length);
            entry.clear();
            return entry;
        }

        Entry recent(int back) {
            return entries[Math.floorMod(next - 1 - back, entries.length)];
        }

        /** Busca binária: os números só crescem. */
        Entry find(int id) {
            int low = 0;
            int high = size - 1;
            while (low <= high) {
                int back = (low + high) >>> 1;
                Entry entry = recent(back);
                if (entry.id == id) {
                    return entry;
                }
                if (entry.id > id) {
                    low = back + 1;
                } else {
                    high = back - 1;
                }
            }
            return null;
        }
    }

    /** Dois reinos se matando, declarada guerra ou não. */
    private static final class War {
        int a = NONE;
        int b = NONE;
        int deadOfA;
        int deadOfB;
        boolean declared;
        float lastDeathAt;
        long firstVictim;
        long firstKiller;
        /** As linhas da primeira morte e da última. */
        int firstDeath;
        int lastDeath;
        /** A linha em que ela começou. */
        int line;
        int tile;
        int village;
    }

    public static final int NONE = -1;

    /** Em {@code second} de um {@link Kind#DISASTER}: foi o jogador que o soltou. */
    public static final long BY_PLAYER = -2L;

    static final int LIFE_CAPACITY = 8000;
    static final int HISTORY_CAPACITY = 2000;
    private static final int MAX_WARS = 32;

    /** Quantas causas havia na versão 4 do save. */
    private static final int CAUSES_IN_VERSION_4 = 15;
    private static final int CAUSES_IN_VERSION_5 = 16;
    private static final int CAUSES_IN_VERSION_6 = 23;
    private static final int CAUSES_IN_VERSION_7 = 26;
    private static final int CAUSES_IN_VERSION_8 = 27;
    private static final int CAUSES_IN_VERSION_10 = 28;
    private static final int CAUSES_IN_VERSION_12 = 31;
    private static final int CAUSES_IN_VERSION_14 = 36;
    private static final int CAUSES_IN_VERSION_16 = 38;
    private static final int CAUSES_IN_VERSION_17 = 42;
    private static final int CAUSES_IN_VERSION_18 = 44;
    private static final int CAUSES_IN_VERSION_19 = 51;
    private static final int CAUSES_IN_VERSION_20 = 52;

    /** Fatos da mesma volta de um segundo das vilas, com folga. */
    private static final float SAME_SECOND = 1.5f;

    /** Uma briga vira guerra na terceira morte e acaba após tanto sossego. */
    static final int DEATHS_FOR_WAR = 3;
    static final float PEACE_SECONDS = 120f;

    private final Book lives = new Book(LIFE_CAPACITY);
    private final Book history = new Book(HISTORY_CAPACITY);
    private final War[] wars = new War[MAX_WARS];

    /** Por reino: nascimentos, e mortes por causa (reino × causa). */
    private int[] births = new int[0];
    private int[] deaths = new int[0];

    private float now;
    private float startedAt;
    private int nextId;
    private int version;

    public Chronicle() {
        for (int i = 0; i < wars.length; i++) {
            wars[i] = new War();
        }
    }

    // --------------------------------------------------------------- escrever

    /** O relógio das próximas linhas. */
    public void setTime(float seconds) {
        now = seconds;
    }

    /** Começa agora: é o caso de um mundo salvo antes de haver crônica. */
    public void startNow(float seconds) {
        now = seconds;
        startedAt = seconds;
    }

    /**
     * Escreve uma linha.
     *
     * @return a linha, para quem chamou completar o que se aplica. Não
     *         guarde: ela será reaproveitada
     */
    public Entry write(Kind kind, Cause cause, int kingdom, int tile) {
        Entry entry = (kind.isLife() ? lives : history).take();
        entry.kind = kind;
        entry.cause = cause;
        entry.id = nextId++;
        entry.time = now;
        entry.kingdom = kingdom;
        entry.tile = tile;
        version++;
        if (kingdom != NONE && kind.isLife()) {
            makeRoomFor(kingdom);
            if (kind == Kind.BIRTH) {
                births[kingdom]++;
            } else {
                deaths[kingdom * Cause.VALUES.length + cause.ordinal()]++;
            }
        }
        return entry;
    }

    /** Um desastre levou mais alguém, ou mais uma casa: soma na linha dele, se ela ainda existe. */
    public void addLoss(int disaster, int people, int houses) {
        Entry entry = find(disaster);
        if (entry != null && entry.kind == Kind.DISASTER) {
            entry.amount += people;
            entry.otherAmount += houses;
            version++;
        }
    }

    /** O reino está em guerra com alguém. */
    public boolean hasWar(int kingdom) {
        for (War war : wars) {
            if (war.declared && (war.a == kingdom || war.b == kingdom)) {
                return true;
            }
        }
        return false;
    }

    /** Só aloca quando aparece um reino novo, como o registro de reinos. */
    private void makeRoomFor(int kingdom) {
        if (kingdom >= births.length) {
            int capacity = Math.max(8, 2 * (kingdom + 1));
            births = Arrays.copyOf(births, capacity);
            deaths = Arrays.copyOf(deaths, capacity * Cause.VALUES.length);
        }
    }

    /** Uma morte em luta: conta para a guerra entre os dois reinos. */
    public void countCombatDeath(Entry death) {
        if (death.kingdom == NONE || death.other == NONE) {
            return;
        }
        War war = warBetween(death.kingdom, death.other);
        if (war == null) {
            return; // trinta e duas brigas ao mesmo tempo: esta fica só nas vidas
        }
        if (war.a == death.kingdom) {
            war.deadOfA++;
        } else {
            war.deadOfB++;
        }
        war.lastDeathAt = now;
        war.lastDeath = death.id;
        if (war.deadOfA + war.deadOfB == 1) {
            war.firstVictim = death.person;
            war.firstKiller = death.second;
            war.firstDeath = death.id;
            war.tile = death.tile;
            war.village = death.village;
        }
        if (!war.declared && war.deadOfA + war.deadOfB >= DEATHS_FOR_WAR) {
            war.declared = true;
            Entry entry = write(Kind.WAR_BEGAN, Cause.COMBAT, war.a, war.tile);
            entry.other = war.b;
            entry.person = war.firstVictim;
            entry.second = war.firstKiller;
            entry.because = war.firstDeath;
            war.line = entry.id;
            entry.village = war.village;
        }
    }

    /**
     * Um reino decide atacar outro. Se já estavam em guerra, nada muda.
     *
     * @return a linha em que a guerra começou, ou {@link #NONE} se não coube
     */
    int beginWar(int attacker, int defender, Cause cause, int because, int tile,
                 int amount, int otherAmount) {
        War war = warBetween(attacker, defender);
        if (war == null) {
            return NONE;
        }
        war.lastDeathAt = now;
        if (war.declared) {
            return war.line;
        }
        Entry entry = write(Kind.WAR_BEGAN, cause, attacker, tile);
        entry.other = defender;
        entry.amount = amount;
        entry.otherAmount = otherAmount;
        entry.because = because;
        war.declared = true;
        war.line = entry.id;
        if (war.deadOfA + war.deadOfB == 0) {
            war.tile = tile;
            war.village = 0;
            war.lastDeath = NONE;
        }
        return entry.id;
    }

    /** Há uma marcha entre os dois: a guerra não acaba por falta de mortes. */
    void keepWar(int a, int b) {
        for (War war : wars) {
            if (war.declared && (war.a == a && war.b == b || war.a == b && war.b == a)) {
                war.lastDeathAt = now;
            }
        }
    }

    /**
     * A marcha acabou, e a guerra com ela.
     *
     * @return a linha, ou {@code null} se os dois já não estavam em guerra
     */
    Entry endWar(int attacker, int defender, Cause cause, int because) {
        for (War war : wars) {
            if (!war.declared || !(war.a == attacker && war.b == defender
                    || war.a == defender && war.b == attacker)) {
                continue;
            }
            Entry entry = write(Kind.WAR_ENDED, cause, attacker, war.tile);
            entry.other = defender;
            entry.village = war.village;
            entry.amount = war.a == attacker ? war.deadOfA : war.deadOfB;
            entry.otherAmount = war.a == attacker ? war.deadOfB : war.deadOfA;
            entry.because = because;
            war.a = NONE;
            war.b = NONE;
            war.declared = false;
            return entry;
        }
        return null;
    }

    void endAllWars(Cause cause) {
        for (War war : wars) {
            if (war.declared) {
                endWar(war.a, war.b, cause, NONE);
            }
        }
    }

    /** Mexer várias vezes seguidas na mesma lei fica numa linha só. */
    public void lawChanged(int law, int level) {
        Entry last = history.size == 0 ? null : history.recent(0);
        if (last == null || last.kind != Kind.LAW_CHANGED || last.amount != law) {
            last = write(Kind.LAW_CHANGED, Cause.PLAYER, NONE, 0);
        }
        last.amount = law;
        last.otherAmount = level;
        last.time = now;
        version++;
    }

    /** A linha da vila tomada neste segundo, ou {@code null}. */
    Entry captureOf(int village) {
        for (int back = 0; back < history.size; back++) {
            Entry entry = history.recent(back);
            if (now - entry.time > SAME_SECOND) {
                return null;
            }
            if (entry.kind == Kind.VILLAGE_TAKEN && entry.village == village) {
                return entry;
            }
        }
        return null;
    }

    private War warBetween(int a, int b) {
        War free = null;
        for (War war : wars) {
            if (war.a == a && war.b == b || war.a == b && war.b == a) {
                return war;
            }
            if (free == null && war.a == NONE) {
                free = war;
            }
        }
        if (free != null) {
            free.a = a;
            free.b = b;
            free.deadOfA = 0;
            free.deadOfB = 0;
            free.declared = false;
            // Nada da guerra que usou esta vaga antes: o save gravaria o resto dela.
            free.lastDeathAt = 0f;
            free.firstVictim = 0L;
            free.firstKiller = 0L;
            free.firstDeath = 0;
            free.lastDeath = 0;
            free.line = 0;
            free.tile = 0;
            free.village = 0;
        }
        return free;
    }

    /** Uma vez por segundo: fecha as guerras que acabaram. */
    public void closeWars(FactionRegistry factions) {
        for (War war : wars) {
            if (war.a == NONE) {
                continue;
            }
            boolean fallen = factions.isExtinct(war.a) || factions.isExtinct(war.b);
            if (!fallen && now - war.lastDeathAt < PEACE_SECONDS) {
                continue;
            }
            if (war.declared) {
                int because = !fallen ? war.deadOfA + war.deadOfB > 0 ? war.lastDeath : war.line
                        : fallOf(factions.isExtinct(war.a) ? war.a : war.b);
                Entry entry = write(Kind.WAR_ENDED, fallen ? Cause.FALL : Cause.PEACE, war.a, war.tile);
                entry.because = because;
                entry.other = war.b;
                entry.village = war.village;
                entry.amount = war.deadOfA;
                entry.otherAmount = war.deadOfB;
            }
            war.a = NONE;
            war.b = NONE;
            war.declared = false;
        }
    }

    /** A linha em que o reino acabou, ou {@link #NONE}. */
    int fallOf(int kingdom) {
        for (int back = 0; back < history.size; back++) {
            Entry entry = history.recent(back);
            if (entry.kind == Kind.KINGDOM_FELL && entry.kingdom == kingdom) {
                return entry.id;
            }
        }
        return NONE;
    }

    /**
     * Terra que passou de um reino direto para outro neste segundo.
     *
     * @param cause   o que a vila que a segurava sofreu neste segundo
     * @param village o nome dela, em número; zero, se nenhuma sofreu nada
     * @param because a linha do que houve com ela. Se foi tomada pelo mesmo
     *                reino que ganha a terra, a terra é somada àquela linha; se
     *                foi ela que rompeu, a linha do rompimento já conta isso
     */
    void landTaken(int winner, int loser, int tiles, int tile, Cause cause, int village, int because) {
        Entry capture = cause == Cause.SIEGE ? find(because) : null;
        if (capture != null && capture.kingdom == winner) {
            capture.amount += tiles;
            version++;
            return;
        }
        Entry birth = find(because);
        if (birth != null && birth.kind == Kind.KINGDOM_FOUNDED && birth.kingdom == winner) {
            return;
        }
        Entry entry = write(Kind.LAND_TAKEN, cause, winner, tile);
        entry.other = loser;
        entry.amount = tiles;
        entry.village = village;
        entry.because = because;
    }

    /** A linha da morte de alguém que estava vivo há um segundo, ou {@code null}. */
    Entry justDied(long person) {
        for (int back = 0; back < lives.size; back++) {
            Entry entry = lives.recent(back);
            if (now - entry.time > SAME_SECOND) {
                return null;
            }
            if (entry.kind == Kind.DEATH && entry.person == person) {
                return entry;
            }
        }
        return null;
    }

    /** Quem veio de um save sem pais os recupera das linhas de nascimento que restam. */
    public void recallParents(CreaturePool pool) {
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            Entry birth = find(birthOf(c.id));
            if (birth != null) {
                c.firstParent = birth.second;
                c.secondParent = birth.third;
            }
        }
    }

    /** A linha do nascimento de alguém, ou {@link #NONE} se não há ou foi esquecida. */
    public int birthOf(long person) {
        for (int back = 0; back < lives.size; back++) {
            Entry entry = lives.recent(back);
            if (entry.kind == Kind.BIRTH && entry.person == person) {
                return entry.id;
            }
        }
        return NONE;
    }

    /** A linha em que o reino foi fundado, ou {@link #NONE}. */
    int foundingOf(int kingdom) {
        for (int back = 0; back < history.size; back++) {
            Entry entry = history.recent(back);
            if (entry.kind == Kind.KINGDOM_FOUNDED && entry.kingdom == kingdom) {
                return entry.id;
            }
        }
        return NONE;
    }

    // -------------------------------------------------------------------- ler

    /** Muda a cada linha nova. */
    public int version() {
        return version;
    }

    /** Desde que segundo do mundo há crônica: zero, menos em saves antigos. */
    public float startedAt() {
        return startedAt;
    }

    /** A linha de número {@code id}, ou {@code null} se nunca houve ou foi esquecida. */
    public Entry find(int id) {
        if (id == NONE) {
            return null;
        }
        Entry entry = history.find(id);
        return entry != null ? entry : lives.find(id);
    }

    public int lifeCount() {
        return lives.size;
    }

    /** Uma linha do caderno das vidas; 0 é a mais nova. */
    public Entry life(int back) {
        return lives.recent(back);
    }

    /** O caderno das vidas já esqueceu alguma linha? */
    public boolean hasForgottenLives() {
        return lives.size == LIFE_CAPACITY;
    }

    public int historyCount() {
        return history.size;
    }

    /** Uma linha do caderno da história; 0 é a mais nova. */
    public Entry history(int back) {
        return history.recent(back);
    }

    /** Quantos nasceram no reino desde que há crônica. */
    public int birthsOf(int kingdom) {
        return kingdom < births.length ? births[kingdom] : 0;
    }

    public int deathsOf(int kingdom, Cause cause) {
        int cell = kingdom * Cause.VALUES.length + cause.ordinal();
        return cell < deaths.length ? deaths[cell] : 0;
    }

    public int deathsOf(int kingdom) {
        int total = 0;
        for (Cause cause : Cause.VALUES) {
            total += deathsOf(kingdom, cause);
        }
        return total;
    }

    /** Os dois reinos estão em guerra agora? */
    public boolean atWar(int a, int b) {
        for (War war : wars) {
            if (war.declared && (war.a == a && war.b == b || war.a == b && war.b == a)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out, int factionCount) throws IOException {
        out.writeFloat(startedAt);
        out.writeInt(nextId);
        writeBook(out, history);
        writeBook(out, lives);
        out.writeByte(Cause.VALUES.length);
        for (int f = 0; f < factionCount; f++) {
            out.writeInt(birthsOf(f));
            for (Cause cause : Cause.VALUES) {
                out.writeInt(deathsOf(f, cause));
            }
        }
        for (War war : wars) {
            out.writeShort(war.a);
            if (war.a != NONE) {
                out.writeShort(war.b);
                out.writeInt(war.deadOfA);
                out.writeInt(war.deadOfB);
                out.writeBoolean(war.declared);
                out.writeFloat(war.lastDeathAt);
                out.writeLong(war.firstVictim);
                out.writeLong(war.firstKiller);
                out.writeInt(war.firstDeath);
                out.writeInt(war.lastDeath);
                out.writeInt(war.line);
                out.writeInt(war.tile);
                out.writeInt(war.village);
            }
        }
    }

    private static void writeBook(DataOutput out, Book book) throws IOException {
        out.writeInt(book.size);
        for (int back = book.size - 1; back >= 0; back--) {
            book.recent(back).writeTo(out);
        }
    }

    /** @param version a do save: na 4, as linhas não tinham número nem ligação */
    public void readFrom(DataInput in, int version, float seconds, int tileCount, int factionCount)
            throws IOException {
        now = seconds;
        startedAt = in.readFloat();
        nextId = version >= 5 ? in.readInt() : 0;
        readBook(in, version, history, tileCount, factionCount);
        readBook(in, version, lives, tileCount, factionCount);
        // Desde a 21 o save diz quantas causas conhecia.
        int causes = version >= 21 ? in.readByte() : version == 20 ? CAUSES_IN_VERSION_20 : version == 19 ? CAUSES_IN_VERSION_19
                : version == 18 ? CAUSES_IN_VERSION_18 : version == 17 ? CAUSES_IN_VERSION_17
                : version >= 15 ? CAUSES_IN_VERSION_16
                : version >= 13 ? CAUSES_IN_VERSION_14 : version >= 11 ? CAUSES_IN_VERSION_12
                : version == 10 ? CAUSES_IN_VERSION_10
                : version >= 8 ? CAUSES_IN_VERSION_8 : version == 7 ? CAUSES_IN_VERSION_7
                : version == 6 ? CAUSES_IN_VERSION_6
                : version == 5 ? CAUSES_IN_VERSION_5 : CAUSES_IN_VERSION_4;
        if (factionCount > 0) {
            makeRoomFor(factionCount - 1);
        }
        for (int f = 0; f < factionCount; f++) {
            births[f] = in.readInt();
            for (int cause = 0; cause < causes; cause++) {
                deaths[f * Cause.VALUES.length + cause] = in.readInt();
            }
        }
        for (War war : wars) {
            war.a = in.readShort();
            if (war.a == NONE) {
                continue;
            }
            war.b = in.readShort();
            war.deadOfA = in.readInt();
            war.deadOfB = in.readInt();
            war.declared = in.readBoolean();
            war.lastDeathAt = in.readFloat();
            war.firstVictim = in.readLong();
            war.firstKiller = in.readLong();
            war.firstDeath = version >= 5 ? in.readInt() : NONE;
            war.lastDeath = version >= 5 ? in.readInt() : NONE;
            war.line = version >= 6 ? in.readInt() : NONE;
            war.tile = in.readInt();
            war.village = in.readInt();
            require(war.a >= 0 && war.a < factionCount && war.b >= 0 && war.b < factionCount,
                    "guerra entre " + war.a + " e " + war.b);
            require(war.tile >= 0 && war.tile < tileCount, "guerra em " + war.tile);
        }
        this.version++;
    }

    private void readBook(DataInput in, int version, Book book, int tileCount, int factionCount)
            throws IOException {
        int size = in.readInt();
        require(size >= 0 && size <= book.entries.length, "linhas " + size);
        for (int i = 0; i < size; i++) {
            Entry entry = book.take();
            entry.readFrom(in, version, tileCount, factionCount);
            if (version < 5) {
                entry.id = nextId++;
            }
            require(entry.id < nextId && entry.because < entry.id
                    && (i == 0 || entry.id > book.recent(1).id), "linha " + entry.id);
        }
    }

    private static void require(boolean condition, String what) throws IOException {
        if (!condition) {
            throw new IOException("crônica impossível no save: " + what);
        }
    }
}
