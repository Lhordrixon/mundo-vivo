package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.creature.Species;

/** Os bichos na folha: adulto, cria e, no cervo, o macho de galhada. */
final class AnimalSprites {

    private final Figure[] adults = new Figure[Species.VALUES.length];
    private final Figure[] young = new Figure[Species.VALUES.length];
    private final Figure stag;

    AnimalSprites(Sheet sheet) {
        for (Species species : Species.VALUES) {
            if (!species.isPerson()) {
                String name = CreatureSprites.NAMES[species.ordinal()];
                adults[species.ordinal()] = new Figure(sheet, name);
                young[species.ordinal()] = new Figure(sheet, name + ".cria");
            }
        }
        stag = new Figure(sheet, "galhudo");
    }

    Figure figure(Species species, boolean child, boolean antlers) {
        return child ? young[species.ordinal()]
                : antlers && species == Species.DEER ? stag : adults[species.ordinal()];
    }
}
