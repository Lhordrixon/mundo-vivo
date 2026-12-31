package com.emannuel.mundovivo.sim.faction;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * Quem pode ferir quem. Dois reinos diferentes são hostis, menos durante a
 * trégua que vem depois de uma guerra e enquanto são aliados.
 *
 * <p>As listas são curtas e de tamanho fixo. Cheia, a trégua mais perto do
 * fim dá lugar à nova; com o máximo de alianças, ninguém mais se alia.
 */
public final class Relations {

    private static final int MAX_TRUCES = 64;
    /** Alianças ao mesmo tempo no mundo; cada reino tem uma por vez. */
    static final int MAX_ALLIANCES = 16;
    private static final int NONE = -1;

    private final int[] first = new int[MAX_TRUCES];
    private final int[] second = new int[MAX_TRUCES];
    private final float[] until = new float[MAX_TRUCES];
    private final int[] ally = new int[MAX_ALLIANCES];
    private final int[] otherAlly = new int[MAX_ALLIANCES];
    /** Contra quem se aliaram, e a linha da crônica que conta isso. */
    private final int[] against = new int[MAX_ALLIANCES];
    private final int[] allianceLine = new int[MAX_ALLIANCES];
    /** Quem luta pela bandeira de outro, por marcha em ajuda. Refeito ao abrir um save. */
    private final int[] helper = new int[Wars.CAPACITY];
    private final int[] helped = new int[Wars.CAPACITY];
    private float now;
    private boolean warAllowed = true;
    private boolean waryAllowed = true;
    private final Peoples peoples = new Peoples();

    public Relations() {
        java.util.Arrays.fill(first, NONE);
        java.util.Arrays.fill(second, NONE);
        java.util.Arrays.fill(ally, NONE);
        java.util.Arrays.fill(otherAlly, NONE);
        java.util.Arrays.fill(helper, NONE);
    }

    /** Enquanto a marcha durar, o que {@code f} tomar é de {@code other}; {@link Wars#NONE} acaba com isso. */
    void standFor(int march, int f, int other) {
        helper[march] = f;
        helped[march] = other;
    }

    /** Em nome de quem o reino luta: do aliado que ajuda, ou dele mesmo. */
    int bannerOf(int f) {
        for (int i = 0; i < helper.length; i++) {
            if (helper[i] == f && f != NONE) {
                return helped[i];
            }
        }
        return f;
    }

    public void setTime(float seconds) {
        now = seconds;
    }

    /** De que povo é cada reino. */
    public Peoples peoples() {
        return peoples;
    }

    /** Os reinos são de povos diferentes, e a lei deixa que isso pese entre eles. */
    public boolean wary(int a, int b) {
        return waryAllowed && peoples.of(a) != peoples.of(b)
                && !peoples.of(a).isWelcoming() && !peoples.of(b).isWelcoming();
    }

    public void allowWariness(boolean allowed) {
        waryAllowed = allowed;
    }

    /** Nada proíbe os dois de lutar: não há trégua, aliança nem lei contra. */
    public boolean hostile(int a, int b) {
        return warAllowed && a != b && !atTruce(a, b) && !allied(a, b);
    }

    /** Com a lei da guerra desligada ninguém é hostil a ninguém. */
    public void allowWar(boolean allowed) {
        warAllowed = allowed;
    }

    boolean warAllowed() {
        return warAllowed;
    }

    void endTruce(int a, int b) {
        for (int i = 0; i < MAX_TRUCES; i++) {
            if (first[i] == a && second[i] == b || first[i] == b && second[i] == a) {
                until[i] = 0f;
            }
        }
    }

    public boolean atTruce(int a, int b) {
        for (int i = 0; i < MAX_TRUCES; i++) {
            if (until[i] > now && (first[i] == a && second[i] == b || first[i] == b && second[i] == a)) {
                return true;
            }
        }
        return false;
    }

    public boolean allied(int a, int b) {
        for (int i = 0; i < MAX_ALLIANCES; i++) {
            if (ally[i] != NONE && (ally[i] == a && otherAlly[i] == b || ally[i] == b && otherAlly[i] == a)) {
                return true;
            }
        }
        return false;
    }

    /** O aliado do reino, ou -1. */
    public int allyOf(int faction) {
        int i = allianceOf(faction);
        return i == NONE ? NONE : ally[i] == faction ? otherAlly[i] : ally[i];
    }

    /** O inimigo comum que uniu o reino ao aliado dele, ou -1. */
    public int commonEnemyOf(int faction) {
        int i = allianceOf(faction);
        return i == NONE ? NONE : against[i];
    }

    private int allianceOf(int faction) {
        for (int i = 0; i < MAX_ALLIANCES; i++) {
            if (ally[i] != NONE && (ally[i] == faction || otherAlly[i] == faction)) {
                return i;
            }
        }
        return NONE;
    }

    boolean canAlly() {
        for (int faction : ally) {
            if (faction == NONE) {
                return true;
            }
        }
        return false;
    }

    /** Chame só com {@link #canAlly}. */
    void ally(int a, int b, int enemy, int line) {
        int slot = 0;
        while (ally[slot] != NONE) {
            slot++;
        }
        ally[slot] = a;
        otherAlly[slot] = b;
        against[slot] = enemy;
        allianceLine[slot] = line;
    }

    /** O primeiro reino da aliança {@code i}, ou -1 se o lugar está livre. */
    int firstAlly(int i) {
        return ally[i];
    }

    int secondAlly(int i) {
        return otherAlly[i];
    }

    int againstWhom(int i) {
        return against[i];
    }

    int lineOfAlliance(int i) {
        return allianceLine[i];
    }

    /** Acaba a aliança {@code i}, numa trégua para cada um voltar para o seu lado. */
    void part(int i, float truceSeconds) {
        makeTruce(ally[i], otherAlly[i], truceSeconds);
        ally[i] = NONE;
        otherAlly[i] = NONE;
    }

    void makeTruce(int a, int b, float seconds) {
        int slot = 0;
        for (int i = 1; i < MAX_TRUCES; i++) {
            if (until[i] < until[slot]) {
                slot = i;
            }
        }
        first[slot] = a;
        second[slot] = b;
        until[slot] = now + seconds;
    }

    public void writeTo(DataOutput out) throws IOException {
        for (int i = 0; i < MAX_TRUCES; i++) {
            out.writeInt(first[i]);
            out.writeInt(second[i]);
            out.writeFloat(until[i]);
        }
        for (int i = 0; i < MAX_ALLIANCES; i++) {
            out.writeInt(ally[i]);
            if (ally[i] != NONE) {
                out.writeInt(otherAlly[i]);
                out.writeInt(against[i]);
                out.writeInt(allianceLine[i]);
            }
        }
    }

    /** @param version a do save: antes da 7 não havia alianças */
    public void readFrom(DataInput in, int version, float seconds, int factionCount) throws IOException {
        now = seconds;
        for (int i = 0; i < MAX_TRUCES; i++) {
            first[i] = in.readInt();
            second[i] = in.readInt();
            until[i] = in.readFloat();
        }
        for (int i = 0; version >= 7 && i < MAX_ALLIANCES; i++) {
            ally[i] = in.readInt();
            if (ally[i] != NONE) {
                otherAlly[i] = in.readInt();
                against[i] = in.readInt();
                allianceLine[i] = in.readInt();
                if (Math.min(ally[i], Math.min(otherAlly[i], against[i])) < 0
                        || Math.max(ally[i], Math.max(otherAlly[i], against[i])) >= factionCount) {
                    throw new IOException("aliança impossível no save: " + ally[i] + " e " + otherAlly[i]);
                }
            }
        }
    }
}
