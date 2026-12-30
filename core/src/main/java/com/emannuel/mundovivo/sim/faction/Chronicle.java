package com.emannuel.mundovivo.sim.faction;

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
 * depois. Aqui só há números; as frases são montadas em
 * {@code render/ChronicleText}, quando alguém lê.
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
        BIRTH, DEATH;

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
        FALL;

        static final Cause[] VALUES = values();
    }

    /** Uma linha. O que não se aplica fica em {@link #NONE} ou zero. */
    public static final class Entry {
        public Kind kind = Kind.BIRTH;
        public Cause cause = Cause.UNKNOWN;
        /** Segundos desde o começo do mundo. */
        public float time;
        /** De quem é o fato, e o outro reino envolvido. */
        public int kingdom;
        public int other;
        /** Quem nasceu, morreu ou fundou. */
        public long person;
        /** Quem matou, ou um dos pais; e o outro dos pais. */
        public long second;
        public long third;
        /** Onde: o tile e a vila por perto, se havia uma. */
        public int tile;
        public int village;
        /**
         * Morte: idade em segundos. Vila fundada: gente junta. Terra tomada,
         * na luta ou não: tiles. Guerra: mortos de cada lado.
         */
        public int amount;
        public int otherAmount;

        private void clear() {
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

        private void readFrom(DataInput in, int tileCount, int factionCount) throws IOException {
            kind = Kind.VALUES[in.readByte()];
            cause = Cause.VALUES[in.readByte()];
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
        int tile;
        int village;
    }

    public static final int NONE = -1;

    static final int LIFE_CAPACITY = 6000;
    static final int HISTORY_CAPACITY = 2000;
    private static final int MAX_WARS = 32;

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
        if (war.deadOfA + war.deadOfB == 1) {
            war.firstVictim = death.person;
            war.firstKiller = death.second;
            war.tile = death.tile;
            war.village = death.village;
        }
        if (!war.declared && war.deadOfA + war.deadOfB >= DEATHS_FOR_WAR) {
            war.declared = true;
            Entry entry = write(Kind.WAR_BEGAN, Cause.COMBAT, war.a, war.tile);
            entry.other = war.b;
            entry.person = war.firstVictim;
            entry.second = war.firstKiller;
            entry.village = war.village;
        }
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
                Entry entry = write(Kind.WAR_ENDED, fallen ? Cause.FALL : Cause.PEACE, war.a, war.tile);
                entry.other = war.b;
                entry.village = war.village;
                entry.amount = war.deadOfA;
                entry.otherAmount = war.deadOfB;
            }
            war.a = NONE;
            war.b = NONE;
        }
    }

    /**
     * Terra que passou de um reino direto para outro neste segundo. Se foi
     * junto com uma vila tomada, soma na linha da vila; senão, a causa é a
     * última perda do antigo dono.
     */
    void landTaken(int winner, int loser, int tiles, int tile) {
        Entry reason = null;
        for (int back = 0; back < history.size && reason == null; back++) {
            Entry entry = history.recent(back);
            if (now - entry.time > 1.5f) {
                break;
            }
            if (entry.kind == Kind.VILLAGE_TAKEN && entry.other == loser && entry.kingdom == winner) {
                entry.amount += tiles;
                version++;
                return;
            }
            if (entry.kind == Kind.VILLAGE_ENDED && entry.kingdom == loser
                    || entry.kind == Kind.VILLAGE_TAKEN && entry.other == loser) {
                reason = entry;
            }
        }
        // Escrever pode reaproveitar a linha da causa: copia antes.
        Cause cause = reason == null ? Cause.UNKNOWN : reason.cause;
        int village = reason == null ? 0 : reason.village;
        Entry entry = write(Kind.LAND_TAKEN, cause, winner, tile);
        entry.other = loser;
        entry.amount = tiles;
        entry.village = village;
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
        writeBook(out, history);
        writeBook(out, lives);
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

    public void readFrom(DataInput in, float seconds, int tileCount, int factionCount)
            throws IOException {
        now = seconds;
        startedAt = in.readFloat();
        readBook(in, history, tileCount, factionCount);
        readBook(in, lives, tileCount, factionCount);
        // Uma causa nova entra no fim da lista e muda o tamanho desta tabela:
        // é preciso subir WorldSave.VERSION.
        if (factionCount > 0) {
            makeRoomFor(factionCount - 1);
        }
        for (int f = 0; f < factionCount; f++) {
            births[f] = in.readInt();
            for (Cause cause : Cause.VALUES) {
                deaths[f * Cause.VALUES.length + cause.ordinal()] = in.readInt();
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
            war.tile = in.readInt();
            war.village = in.readInt();
            require(war.a >= 0 && war.a < factionCount && war.b >= 0 && war.b < factionCount,
                    "guerra entre " + war.a + " e " + war.b);
            require(war.tile >= 0 && war.tile < tileCount, "guerra em " + war.tile);
        }
        version++;
    }

    private static void readBook(DataInput in, Book book, int tileCount, int factionCount)
            throws IOException {
        int size = in.readInt();
        require(size >= 0 && size <= book.entries.length, "linhas " + size);
        for (int i = 0; i < size; i++) {
            book.take().readFrom(in, tileCount, factionCount);
        }
    }

    private static void require(boolean condition, String what) throws IOException {
        if (!condition) {
            throw new IOException("crônica impossível no save: " + what);
        }
    }
}
