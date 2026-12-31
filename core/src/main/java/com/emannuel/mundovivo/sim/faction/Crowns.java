package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.genetics.Phenotype;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * Quem reina em cada reino, de que casa é, e quem vem depois.
 *
 * <p>O rei é uma pessoa como as outras: come, trabalha, luta e morre. Quando
 * morre, a coroa vai para o filho mais novo já adulto; sem ele, para o irmão
 * mais novo adulto; sem irmão, para um filho ainda criança; sem família, para
 * quem melhor lidera na capital, e aí começa outra casa. O mais novo, e não o
 * mais velho, porque aqui se tem filho cedo: o mais velho já seria um ancião.
 *
 * <p>As três habilidades saem do genoma, então passam de pai para filho, e
 * cada uma muda uma regra: liderança, a lealdade das vilas
 * ({@link Politics}); diplomacia, quanto se aguenta antes da vingança e quão
 * cedo se acha um aliado; guerra, quanto o reino apanha em luta. Nada aqui
 * sorteia. Por quê: docs/decisoes/0021-gente-com-historia.md.
 */
public final class Crowns {

    public static final int NONE = -1;

    /** Quanto a lealdade cai quando a coroa muda de cabeça, e quando a capital se perde. */
    private static final float CHILD_SHOCK = 6f;
    private static final float SIBLING_SHOCK = 12f;
    private static final float STRANGER_SHOCK = 22f;
    private static final float CAPITAL_SHOCK = 22f;
    /** Em quantos segundos o abalo passa. */
    static final float SETTLE_SECONDS = 90f;

    /** Cada ponto de guerra do rei, acima ou abaixo do meio, muda o dano nisto. */
    private static final float ARMOR_PER_POINT = 0.035f;
    /** Cada ponto de diplomacia muda nisto a paciência com quem fez mal. */
    private static final float PATIENCE_PER_POINT = 0.08f;
    private static final float MIDDLE = 5.5f;

    /** Quem é escolhido precisa ter ao menos esta parte da vida pela frente. */
    private static final float LIFE_AHEAD = 0.5f;

    private final Villages villages;
    private final FactionRegistry factions;
    private final Chronicle chronicle;

    private long[] king = new long[0];
    private long[] house = new long[0];
    /** O último a reinar, os pais dele, quando começou e a linha da morte. */
    private long[] last = new long[0];
    private long[] lastFirstParent = new long[0];
    private long[] lastSecondParent = new long[0];
    private int[] lastDeath = new int[0];
    private float[] since = new float[0];
    private float[] shock = new float[0];
    private float[] shockAt = new float[0];
    private int[] seatName = new int[0];
    private byte[] skills = new byte[0];

    /** O dano em luta de cada reino, já com a habilidade do rei: lido a cada golpe. */
    private float[] armor = new float[0];
    private float now;

    public Crowns(Villages villages, FactionRegistry factions, Chronicle chronicle) {
        this.villages = villages;
        this.factions = factions;
        this.chronicle = chronicle;
    }

    public void setTime(float seconds) {
        now = seconds;
    }

    // --------------------------------------------------------------- consultas

    /** O número de quem reina, ou {@link #NONE}. */
    public long kingOf(int faction) {
        return faction >= 0 && faction < king.length ? king[faction] : NONE;
    }

    public boolean isKing(Creature c) {
        return c.factionId >= 0 && kingOf(c.factionId) == c.id;
    }

    /** O número de quem começou a casa que reina. */
    public long houseOf(int faction) {
        return faction < house.length ? house[faction] : NONE;
    }

    /** Desde que segundo o rei de agora reina. */
    public float reignsSince(int faction) {
        return since[faction];
    }

    /** De 1 a 10; {@code which} é uma das habilidades de {@link Phenotype}. Sem rei, o meio. */
    public float skillOf(int faction, int which) {
        return kingOf(faction) == NONE ? MIDDLE : skills[faction * Phenotype.SKILLS + which];
    }

    /** Por quanto se multiplica o dano que alguém do reino leva em luta. */
    public float armorOf(int faction) {
        return faction < armor.length ? armor[faction] : 1f;
    }

    /** Por quanto se multiplica a mágoa que o reino aguenta calado. */
    float patienceOf(int faction) {
        return 1f + (skillOf(faction, Phenotype.DIPLOMACY) - MIDDLE) * PATIENCE_PER_POINT;
    }

    /** O que falta à lealdade porque a coroa ou a capital mudou há pouco. */
    public float unrestOf(int faction) {
        return faction < shock.length
                ? shock[faction] * Math.max(0f, 1f - (now - shockAt[faction]) / SETTLE_SECONDS) : 0f;
    }

    /** Quem herdaria a coroa agora, ou nulo se ninguém da família serve. */
    public Creature heirOf(int faction, CreaturePool pool, CreatureConfig config) {
        long id = kingOf(faction);
        for (int i = 0, n = pool.activeCount(); id != NONE && i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.id == id) {
                return heir(faction, id, c.firstParent, c.secondParent, pool, config);
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- sucessão

    /** Alguém vai morrer. Se era o rei, a coroa fica vaga até o próximo segundo. */
    public void mourn(Creature c, int deathLine) {
        if (!isKing(c)) {
            return;
        }
        int f = c.factionId;
        king[f] = NONE;
        last[f] = c.id;
        lastFirstParent[f] = c.firstParent;
        lastSecondParent[f] = c.secondParent;
        lastDeath[f] = deathLine;
        armor[f] = 1f;
    }

    /** Chamar uma vez por segundo, depois das vilas. */
    public void update(CreaturePool pool, CreatureConfig config) {
        makeRoom(factions.factionCount());
        for (int f = 0; f < king.length; f++) {
            if (factions.isExtinct(f)) {
                king[f] = NONE;
                continue;
            }
            noticeCapital(f);
            if (king[f] == NONE) {
                succeed(f, pool, config);
            }
        }
    }

    private void noticeCapital(int f) {
        int capital = villages.capitalOf(f);
        int name = capital == Villages.NONE ? 0 : villages.nameSeedOf(capital);
        if (name != seatName[f] && seatName[f] != 0) {
            shake(f, CAPITAL_SHOCK);
        }
        seatName[f] = name;
    }

    /** Dois abalos juntos não se somam: vale o maior. */
    private void shake(int f, float amount) {
        if (amount > unrestOf(f)) {
            shock[f] = amount;
            shockAt[f] = now;
        }
    }

    private void succeed(int f, CreaturePool pool, CreatureConfig config) {
        long before = last[f];
        Creature next = heir(f, before, lastFirstParent[f], lastSecondParent[f], pool, config);
        Chronicle.Cause cause = next == null ? Chronicle.Cause.CHOSEN
                : isChildOf(next, before) ? Chronicle.Cause.CHILD : Chronicle.Cause.SIBLING;
        if (next == null) {
            next = ablest(f, pool, config);
        }
        if (next == null) {
            return;
        }
        if (before != NONE) {
            shake(f, cause == Chronicle.Cause.CHILD ? CHILD_SHOCK
                    : cause == Chronicle.Cause.SIBLING ? SIBLING_SHOCK : STRANGER_SHOCK);
        }
        if (cause == Chronicle.Cause.CHOSEN) {
            house[f] = next.id;
        }
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.KING_CROWNED, cause, f,
                villages.tileAt(next.x, next.y));
        entry.person = next.id;
        entry.second = before;
        entry.third = house[f];
        entry.village = villages.nameSeedNear(next.x, next.y);
        entry.amount = before == NONE ? 0 : (int) (now - since[f]);
        entry.because = before == NONE ? NONE : lastDeath[f];
        king[f] = next.id;
        since[f] = now;
        for (int s = 0; s < Phenotype.SKILLS; s++) {
            skills[f * Phenotype.SKILLS + s] = (byte) Phenotype.skill(next.genome, s);
        }
        sharpen(f);
    }

    private void sharpen(int f) {
        armor[f] = 1f - (skillOf(f, Phenotype.WAR) - MIDDLE) * ARMOR_PER_POINT;
    }

    private static boolean isChildOf(Creature c, long parent) {
        return parent != NONE && (c.firstParent == parent || c.secondParent == parent);
    }

    /** O filho adulto mais novo, o irmão adulto mais novo, ou o filho criança mais velho. */
    private static Creature heir(int f, long king, long firstParent, long secondParent,
                                 CreaturePool pool, CreatureConfig config) {
        Creature best = null;
        int bestRank = 0;
        for (int i = 0, n = pool.activeCount(); king != NONE && i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.factionId != f || c.id == king) {
                continue;
            }
            boolean child = isChildOf(c, king);
            boolean sibling = isChildOf(c, firstParent) || isChildOf(c, secondParent);
            boolean adult = c.isAdult(config);
            int rank = child && adult ? 3 : sibling && adult ? 2 : child ? 1 : 0;
            // O número cresce com o nascimento: é a idade, sem empate.
            if (rank > bestRank || rank == bestRank && rank > 0
                    && (rank == 1 ? c.id < best.id : c.id > best.id)) {
                best = c;
                bestRank = rank;
            }
        }
        return best;
    }

    /** Quem melhor lidera: de preferência um adulto novo da capital; senão, quem houver. */
    private Creature ablest(int f, CreaturePool pool, CreatureConfig config) {
        int capital = villages.capitalOf(f);
        Creature best = null;
        int bestScore = -1;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.factionId != f) {
                continue;
            }
            float lifespan = c.maxAgeSeconds > 0f ? c.maxAgeSeconds : config.maxAgeSeconds;
            int score = 2 * Phenotype.skill(c.genome, Phenotype.LEADERSHIP)
                    + Phenotype.skill(c.genome, Phenotype.DIPLOMACY) + Phenotype.skill(c.genome, Phenotype.WAR)
                    + (c.isAdult(config) ? 400 : 0) + (c.age < lifespan * (1f - LIFE_AHEAD) ? 200 : 0)
                    + (capital != Villages.NONE && villages.homeOf(f, c.x, c.y) == capital ? 100 : 0);
            if (score > bestScore || score == bestScore && c.id < best.id) {
                best = c;
                bestScore = score;
            }
        }
        return best;
    }

    /** Só aloca quando aparece um reino novo, como o registro de reinos. */
    private void makeRoom(int count) {
        int known = king.length;
        if (count <= known) {
            return;
        }
        king = Arrays.copyOf(king, count);
        house = Arrays.copyOf(house, count);
        last = Arrays.copyOf(last, count);
        lastFirstParent = Arrays.copyOf(lastFirstParent, count);
        lastSecondParent = Arrays.copyOf(lastSecondParent, count);
        lastDeath = Arrays.copyOf(lastDeath, count);
        since = Arrays.copyOf(since, count);
        shock = Arrays.copyOf(shock, count);
        shockAt = Arrays.copyOf(shockAt, count);
        seatName = Arrays.copyOf(seatName, count);
        skills = Arrays.copyOf(skills, count * Phenotype.SKILLS);
        armor = Arrays.copyOf(armor, count);
        for (int f = known; f < count; f++) {
            king[f] = NONE;
            house[f] = NONE;
            last[f] = NONE;
            lastFirstParent[f] = NONE;
            lastSecondParent[f] = NONE;
            lastDeath[f] = NONE;
            armor[f] = 1f;
        }
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(king.length);
        for (int f = 0; f < king.length; f++) {
            out.writeLong(king[f]);
            out.writeLong(house[f]);
            out.writeLong(last[f]);
            out.writeLong(lastFirstParent[f]);
            out.writeLong(lastSecondParent[f]);
            out.writeInt(lastDeath[f]);
            out.writeFloat(since[f]);
            out.writeFloat(shock[f]);
            out.writeFloat(shockAt[f]);
            out.writeInt(seatName[f]);
            for (int s = 0; s < Phenotype.SKILLS; s++) {
                out.writeByte(skills[f * Phenotype.SKILLS + s]);
            }
        }
    }

    public void readFrom(DataInput in, float seconds) throws IOException {
        now = seconds;
        int count = in.readInt();
        if (count < 0 || count > factions.factionCount()) {
            throw new IOException("coroas impossíveis no save: " + count);
        }
        makeRoom(count);
        for (int f = 0; f < count; f++) {
            king[f] = in.readLong();
            house[f] = in.readLong();
            last[f] = in.readLong();
            lastFirstParent[f] = in.readLong();
            lastSecondParent[f] = in.readLong();
            lastDeath[f] = in.readInt();
            since[f] = in.readFloat();
            shock[f] = in.readFloat();
            shockAt[f] = in.readFloat();
            seatName[f] = in.readInt();
            for (int s = 0; s < Phenotype.SKILLS; s++) {
                skills[f * Phenotype.SKILLS + s] = in.readByte();
            }
            sharpen(f);
        }
    }
}
