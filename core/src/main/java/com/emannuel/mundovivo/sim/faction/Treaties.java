package com.emannuel.mundovivo.sim.faction;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * Os tratados: o que dois reinos prometem quando uma guerra acaba.
 *
 * <p>Cada um tem uma condição (quem matou mais devolve comida), um prazo mais
 * longo que uma vida, e um fiador: um terceiro reino que vai defender quem for
 * atacado. O tratado é dos reinos, e não dos reis que o assinaram: vale para
 * quem reinar depois. O porquê e as medidas: docs/decisoes/0032.
 */
public final class Treaties {

    public static final int CAPACITY = 32;
    public static final int NONE = -1;

    /** 150 anos: ninguém que assinou vê o fim. */
    public static final float TERM_SECONDS = 300f;
    /** O prazo para devolver tudo. */
    public static final float PAY_SECONDS = 240f;
    /** Refeições por morto a mais, até um tanto que uma vila consiga juntar. */
    static final int MEALS_PER_DEAD = 2;
    static final int MOST_OWED = 24;
    /** Nem o mais apressado rompe antes disto. */
    static final float FIRST_BREACH_SECONDS = 90f;
    /** Um fiador com menos que esta parte da gente de quem quer romper não assusta. */
    static final float DETERS = 0.5f;
    private static final int MOST_GUARANTEES = 2;
    /** Não pagar dói tanto quanto tantos mortos. */
    private static final float GRUDGE_PER_LOAD = 2f;
    private static final int LOOK_EVERY_SECONDS = 5;

    /** Um lugar está livre quando {@code debtor} é {@link #NONE}. Quem não deve nada também fica ali. */
    private final int[] debtor = new int[CAPACITY];
    private final int[] creditor = new int[CAPACITY];
    private final int[] guarantor = new int[CAPACITY];
    private final int[] owed = new int[CAPACITY];
    private final int[] paid = new int[CAPACITY];
    private final float[] signedAt = new float[CAPACITY];
    private final long[] debtorKing = new long[CAPACITY];
    private final long[] creditorKing = new long[CAPACITY];
    private final int[] line = new int[CAPACITY];
    /** O jogador impôs a paz: ninguém a rompe, a não ser por ordem dele. */
    private final boolean[] imposed = new boolean[CAPACITY];
    /** Já se contou que está sem fiador. */
    private final boolean[] alone = new boolean[CAPACITY];

    private final Villages villages;
    private final FactionRegistry factions;
    private final Relations relations;
    private final Chronicle chronicle;
    private final Crowns crowns;
    private int tick;
    private float now;

    Treaties(Villages villages, FactionRegistry factions, Relations relations, Chronicle chronicle, Crowns crowns) {
        this.villages = villages;
        this.factions = factions;
        this.relations = relations;
        this.chronicle = chronicle;
        this.crowns = crowns;
        Arrays.fill(debtor, NONE);
    }

    void setTime(float seconds) {
        now = seconds;
    }

    // --------------------------------------------------------------- consultas

    public boolean exists(int t) {
        return debtor[t] != NONE;
    }

    /** O tratado entre os dois, ou {@link #NONE}. */
    public int between(int a, int b) {
        for (int t = 0; t < CAPACITY; t++) {
            if (debtor[t] != NONE && (debtor[t] == a && creditor[t] == b || debtor[t] == b && creditor[t] == a)) {
                return t;
            }
        }
        return NONE;
    }

    public int debtorOf(int t) {
        return debtor[t];
    }

    public int creditorOf(int t) {
        return creditor[t];
    }

    /** O reino que defende quem for atacado, ou {@link #NONE}. */
    public int guarantorOf(int t) {
        return guarantor[t];
    }

    public int owedIn(int t) {
        return owed[t];
    }

    public int paidIn(int t) {
        return paid[t];
    }

    public float signedAt(int t) {
        return signedAt[t];
    }

    /** Quem reinava em {@code faction} no dia da assinatura, ou {@link Chronicle#NONE}. */
    public long signerOf(int t, int faction) {
        return debtor[t] == faction ? debtorKing[t] : creditorKing[t];
    }

    /** A linha da crônica em que o assinaram. */
    public int lineOf(int t) {
        return line[t];
    }

    /** O que {@code from} ainda deve a {@code to}, em refeições. */
    public int dueBetween(int from, int to) {
        int t = between(from, to);
        return t == NONE || debtor[t] != from ? 0 : owed[t] - paid[t];
    }

    /** Um tratado em que o reino ainda deve, contando a partir de {@code first}; ou {@link #NONE}. */
    public int nextDebt(int faction, int first) {
        for (int t = first; t < CAPACITY; t++) {
            if (debtor[t] == faction && owed[t] > paid[t]) {
                return t;
            }
        }
        return NONE;
    }

    /** O reino romperia? Só passado algum tempo, e se ninguém de peso garante. */
    boolean mayBreak(int f, int other) {
        int t = between(f, other);
        return t != NONE && !imposed[t] && now - signedAt[t] >= FIRST_BREACH_SECONDS && !relations.allied(f, other)
                && (guarantor[t] == NONE
                || factions.memberCountOf(guarantor[t]) < DETERS * factions.memberCountOf(f));
    }

    // ------------------------------------------------------------ a assinatura

    /**
     * A guerra acabou. Só se assina quando ela de fato acaba, e por isso
     * encerrá-la outra vez não muda o que se deve.
     *
     * @param end a linha da crônica do fim da guerra, com os mortos de cada lado
     * @return se assinaram; não, se um dos dois acabou ou se não cabe mais um
     */
    boolean sign(Chronicle.Entry end) {
        int a = end.kingdom;
        int b = end.other;
        int deadOfA = end.amount;
        int deadOfB = end.otherAmount;
        int because = end.id;
        Chronicle.Cause cause = end.cause;
        int t = between(a, b);
        if (t == NONE) {
            t = freePlace();
        }
        if (t == NONE || factions.isExtinct(a) || factions.isExtinct(b)) {
            return false;
        }
        // Quem matou mais devolve; quem tomou a vila não devolve nada, e quem a perdeu já pagou.
        boolean taken = cause == Chronicle.Cause.VICTORY;
        boolean aOwes = taken || deadOfB >= deadOfA;
        debtor[t] = aOwes ? a : b;
        creditor[t] = aOwes ? b : a;
        owed[t] = taken ? 0 : Math.min(MOST_OWED, MEALS_PER_DEAD * Math.abs(deadOfA - deadOfB));
        paid[t] = 0;
        imposed[t] = cause == Chronicle.Cause.PLAYER;
        signedAt[t] = now;
        debtorKing[t] = crowns.kingOf(debtor[t]);
        creditorKing[t] = crowns.kingOf(creditor[t]);
        guarantor[t] = NONE;
        guarantor[t] = bestGuarantor(t);
        alone[t] = guarantor[t] == NONE;
        relations.endTruce(a, b);
        relations.makeTruce(a, b, TERM_SECONDS);
        Chronicle.Entry entry = write(Chronicle.Kind.TREATY_SIGNED,
                cause == Chronicle.Cause.PLAYER ? cause : Chronicle.Cause.PEACE, t);
        entry.amount = owed[t];
        entry.otherAmount = guarantor[t];
        entry.because = because;
        line[t] = entry.id;
        return true;
    }

    private Chronicle.Entry write(Chronicle.Kind kind, Chronicle.Cause cause, int t) {
        int home = villages.capitalOf(debtor[t]);
        Chronicle.Entry entry = chronicle.write(kind, cause, debtor[t], home == NONE ? 0 : villages.centerOf(home));
        entry.other = creditor[t];
        entry.because = line[t];
        return entry;
    }

    private int freePlace() {
        for (int t = 0; t < CAPACITY; t++) {
            if (debtor[t] == NONE) {
                return t;
            }
        }
        return NONE;
    }

    /** O reino com mais gente que esteja em paz com os dois e não garanta tratados demais. */
    private int bestGuarantor(int t) {
        int best = NONE;
        for (int f = 0; f < factions.factionCount(); f++) {
            if (canGuarantee(f, t) && guaranteesOf(f) < MOST_GUARANTEES
                    && (best == NONE || factions.memberCountOf(f) > factions.memberCountOf(best))) {
                best = f;
            }
        }
        return best;
    }

    private boolean canGuarantee(int f, int t) {
        return f != debtor[t] && f != creditor[t] && !factions.isExtinct(f) && villages.countOf(f) > 0
                && !chronicle.atWar(f, debtor[t]) && !chronicle.atWar(f, creditor[t]);
    }

    private int guaranteesOf(int f) {
        int count = 0;
        for (int t = 0; t < CAPACITY; t++) {
            count += debtor[t] != NONE && guarantor[t] == f ? 1 : 0;
        }
        return count;
    }

    // --------------------------------------------------------------- um segundo

    /** Chamar uma vez por segundo, antes das guerras. */
    void update(Wars wars) {
        tick++;
        for (int t = 0; t < CAPACITY; t++) {
            if (debtor[t] == NONE) {
                continue;
            }
            if (factions.isExtinct(debtor[t]) || factions.isExtinct(creditor[t])) {
                debtor[t] = NONE; // a crônica já conta a queda
            } else if (now - signedAt[t] >= TERM_SECONDS) {
                write(Chronicle.Kind.TREATY_ENDED, Chronicle.Cause.PEACE, t);
                debtor[t] = NONE;
            } else if (owed[t] > paid[t] && now - signedAt[t] >= PAY_SECONDS) {
                fail(t, wars);
            } else {
                if (!relations.atTruce(debtor[t], creditor[t]) && !chronicle.atWar(debtor[t], creditor[t])) {
                    // O jogador mandou atacar, ninguém partiu, e a guerra passou: o tratado segue.
                    relations.makeTruce(debtor[t], creditor[t], TERM_SECONDS - (now - signedAt[t]));
                }
                keepGuarantor(t);
            }
        }
    }

    /** Venceu o prazo da comida: o tratado cai, e quem não recebeu guarda mágoa. */
    private void fail(int t, Wars wars) {
        Chronicle.Entry entry = write(Chronicle.Kind.TREATY_BROKEN, Chronicle.Cause.UNPAID, t);
        entry.amount = owed[t];
        entry.otherAmount = paid[t];
        if (!imposed[t]) {
            relations.endTruce(debtor[t], creditor[t]);
        }
        wars.resentDebt(creditor[t], debtor[t], GRUDGE_PER_LOAD * (owed[t] - paid[t]) / (float) MEALS_PER_DEAD / 2f,
                entry.id);
        debtor[t] = NONE;
    }

    /** Sem o fiador, os dois procuram outro. Reino que acabou não volta por isso. */
    private void keepGuarantor(int t) {
        if (guarantor[t] != NONE && canGuarantee(guarantor[t], t)
                || guarantor[t] == NONE && tick % LOOK_EVERY_SECONDS != t % LOOK_EVERY_SECONDS) {
            return;
        }
        int old = guarantor[t];
        boolean fell = old != NONE && factions.isExtinct(old);
        guarantor[t] = NONE;
        guarantor[t] = bestGuarantor(t);
        // Um fiador que entra em guerra com um dos dois e dá lugar a outro não é notícia: acontece demais.
        if (guarantor[t] == NONE ? !alone[t] : old == NONE || fell) {
            Chronicle.Entry entry = write(Chronicle.Kind.GUARANTOR_CHANGED, old == NONE ? Chronicle.Cause.CHOSEN
                    : fell ? Chronicle.Cause.FALL : Chronicle.Cause.COMBAT, t);
            entry.amount = old;
            entry.otherAmount = guarantor[t];
        }
        alone[t] = guarantor[t] == NONE;
    }

    // --------------------------------------------------------- pagar e romper

    /** Chegou comida. Quem levou já a deixou no depósito. */
    public void pay(int from, int to, int meals) {
        int t = between(from, to);
        if (t == NONE || debtor[t] != from || owed[t] <= paid[t] || meals <= 0) {
            return;
        }
        paid[t] = Math.min(owed[t], paid[t] + meals);
        if (paid[t] == owed[t]) {
            write(Chronicle.Kind.DEBT_PAID, Chronicle.Cause.PEACE, t).amount = owed[t];
        }
    }

    /**
     * Um exército parte contra quem tem tratado com ele: o tratado cai.
     *
     * @return o fiador, que agora é chamado; ou {@link #NONE}
     */
    int breach(int f, int other, Chronicle.Cause cause, int march) {
        int t = between(f, other);
        if (t == NONE) {
            return NONE;
        }
        int who = guarantor[t];
        Chronicle.Entry entry = write(Chronicle.Kind.TREATY_BROKEN, cause, t);
        entry.kingdom = f;
        entry.other = other;
        entry.amount = who;
        entry.because = march;
        relations.endTruce(f, other);
        debtor[t] = NONE;
        return who;
    }

    // ------------------------------------------------------- salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(tick);
        for (int t = 0; t < CAPACITY; t++) {
            out.writeInt(debtor[t]);
            if (debtor[t] == NONE) {
                continue;
            }
            out.writeInt(creditor[t]);
            out.writeInt(guarantor[t]);
            out.writeInt(owed[t]);
            out.writeInt(paid[t]);
            out.writeFloat(signedAt[t]);
            out.writeLong(debtorKing[t]);
            out.writeLong(creditorKing[t]);
            out.writeInt(line[t]);
            out.writeBoolean(alone[t]);
            out.writeBoolean(imposed[t]);
        }
    }

    public void readFrom(DataInput in, float seconds) throws IOException {
        now = seconds;
        tick = in.readInt();
        int count = factions.factionCount();
        for (int t = 0; t < CAPACITY; t++) {
            debtor[t] = in.readInt();
            if (debtor[t] == NONE) {
                continue;
            }
            creditor[t] = in.readInt();
            guarantor[t] = in.readInt();
            owed[t] = in.readInt();
            paid[t] = in.readInt();
            signedAt[t] = in.readFloat();
            debtorKing[t] = in.readLong();
            creditorKing[t] = in.readLong();
            line[t] = in.readInt();
            alone[t] = in.readBoolean();
            imposed[t] = in.readBoolean();
            if (Math.min(debtor[t], creditor[t]) < 0 || Math.max(debtor[t], creditor[t]) >= count
                    || guarantor[t] < NONE || guarantor[t] >= count || paid[t] < 0 || paid[t] > owed[t]) {
                throw new IOException("tratado impossível no save: " + debtor[t] + " e " + creditor[t]);
            }
        }
    }
}
