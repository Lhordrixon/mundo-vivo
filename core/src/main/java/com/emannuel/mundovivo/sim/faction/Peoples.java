package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * De que povo é cada reino: o da maior parte da gente dele, contado uma vez
 * por segundo. No empate, continua o que era.
 *
 * <p>Reinos de povos diferentes se estranham: ver {@link Relations#wary}.
 */
public final class Peoples {

    private byte[] people = new byte[16];
    private boolean[] knowsIron = new boolean[16];
    /** Quantos orelhudos a mais que chifrudos, na conta de agora. */
    private int[] lead = new int[16];

    public Species of(int faction) {
        return Species.PEOPLE[faction < people.length ? people[faction] : 0];
    }

    /** O reino já forjou ferro alguma vez. */
    public boolean knowsIron(int faction) {
        return faction < knowsIron.length && knowsIron[faction];
    }

    void learnIron(int faction) {
        makeRoom(faction + 1);
        knowsIron[faction] = true;
    }

    /** Só aloca quando aparece um reino novo, como o registro de reinos. */
    private void makeRoom(int count) {
        if (count > people.length) {
            people = Arrays.copyOf(people, 2 * count);
            knowsIron = Arrays.copyOf(knowsIron, 2 * count);
            lead = new int[2 * count];
        }
    }

    public void update(CreaturePool pool, int factionCount) {
        makeRoom(factionCount);
        Arrays.fill(lead, 0);
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.factionId >= 0) {
                lead[c.factionId] += c.species == Species.EARED ? 1 : -1;
            }
        }
        for (int f = 0; f < factionCount; f++) {
            if (lead[f] != 0) {
                people[f] = (byte) (lead[f] > 0 ? Species.EARED : Species.HORNED).ordinal();
            }
        }
    }

    public void writeTo(DataOutput out, int factionCount) throws IOException {
        for (int f = 0; f < factionCount; f++) {
            out.writeByte(f < people.length ? people[f] : 0);
            out.writeBoolean(knowsIron(f));
        }
    }

    public void readFrom(DataInput in, int factionCount) throws IOException {
        makeRoom(factionCount);
        for (int f = 0; f < factionCount; f++) {
            people[f] = in.readByte();
            knowsIron[f] = in.readBoolean();
            if (people[f] < 0 || people[f] >= Species.PEOPLE.length) {
                throw new IOException("povo impossível no save: " + people[f]);
            }
        }
    }
}
