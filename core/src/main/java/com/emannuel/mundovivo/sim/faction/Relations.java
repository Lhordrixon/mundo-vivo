package com.emannuel.mundovivo.sim.faction;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * Quem pode ferir quem. Dois reinos diferentes são hostis, menos durante a
 * trégua que vem depois de uma guerra.
 *
 * <p>A lista é curta e de tamanho fixo: cheia, a trégua mais perto do fim
 * dá lugar à nova.
 */
public final class Relations {

    private static final int MAX_TRUCES = 64;
    private static final int NONE = -1;

    private final int[] first = new int[MAX_TRUCES];
    private final int[] second = new int[MAX_TRUCES];
    private final float[] until = new float[MAX_TRUCES];
    private float now;

    public Relations() {
        java.util.Arrays.fill(first, NONE);
        java.util.Arrays.fill(second, NONE);
    }

    public void setTime(float seconds) {
        now = seconds;
    }

    /** Gente dos dois reinos se fere ao se encontrar? */
    public boolean hostile(int a, int b) {
        return a != b && !atTruce(a, b);
    }

    public boolean atTruce(int a, int b) {
        for (int i = 0; i < MAX_TRUCES; i++) {
            if (until[i] > now && (first[i] == a && second[i] == b || first[i] == b && second[i] == a)) {
                return true;
            }
        }
        return false;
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
    }

    public void readFrom(DataInput in, float seconds) throws IOException {
        now = seconds;
        for (int i = 0; i < MAX_TRUCES; i++) {
            first[i] = in.readInt();
            second[i] = in.readInt();
            until[i] = in.readFloat();
        }
    }
}
