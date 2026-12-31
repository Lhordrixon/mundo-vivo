package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Works;

/** Gente na folha: cada povo adulto, criança e com ferro, e o que se leva na mão e na cabeça. */
final class CreatureSprites {

    /** Onde a mão segura a ferramenta, contado do pé: erguida e no fim do golpe. São as do ateliê. */
    static final int[] HAND_X = {4, 6};
    static final int[] HAND_Y = {8, 4};

    /** Os nomes no ateliê, na ordem de {@link Species}. */
    static final String[] NAMES = {"orelhudo", "chifrudo", "cervo", "lobo"};

    private static final int LOOKS = 3;

    private final Figure[] figures = new Figure[Species.VALUES.length * LOOKS];
    private final Sheet.Piece crown;
    private final Sheet.Piece[] tools = new Sheet.Piece[Labour.Job.values().length * 4];
    private final Sheet.Piece[] balloons = new Sheet.Piece[WorkArt.THOUGHTS.length];
    private final Sheet.Piece[] cargo = new Sheet.Piece[Works.Good.VALUES.length];

    /** Põe todos os quadros numa folha, que ainda precisa ser enviada. */
    CreatureSprites(Sheet sheet) {
        for (Species species : Species.PEOPLE) {
            String name = NAMES[species.ordinal()];
            figures[species.ordinal() * LOOKS] = new Figure(sheet, name);
            figures[species.ordinal() * LOOKS + 1] = new Figure(sheet, name + ".cria");
            figures[species.ordinal() * LOOKS + 2] = new Figure(sheet, name + ".ferro");
        }
        SpriteBook book = SpriteBook.get();
        for (Labour.Job job : Labour.Job.values()) {
            for (int i = 0; i < 4; i++) {
                String name = "lida/" + job + "/" + i;
                tools[job.ordinal() * 4 + i] = book.has(name) ? sheet.add(book.page(name).body) : null;
            }
        }
        for (int i = 0; i < balloons.length; i++) {
            balloons[i] = sheet.add(Palette.repaint(WorkArt.balloon(WorkArt.THOUGHTS[i])));
        }
        for (Works.Good good : Works.Good.VALUES) {
            cargo[good.ordinal()] = good == Works.Good.NONE ? null
                    : sheet.add(Palette.outline(Palette.repaint(WorkArt.load(good))));
        }
        crown = sheet.add(book.page("coroa").body);
    }

    /** @param iron quem leva ferro tem elmo e arma de metal */
    Figure figure(Species species, boolean child, boolean iron) {
        return figures[species.ordinal() * LOOKS + (child ? 1 : iron ? 2 : 0)];
    }

    Sheet.Piece crown() {
        return crown;
    }

    /** O balão com um dos desenhos de {@link WorkArt#THOUGHTS}. */
    Sheet.Piece balloon(String[] thought) {
        for (int i = 0; i < balloons.length; i++) {
            if (WorkArt.THOUGHTS[i] == thought) {
                return balloons[i];
            }
        }
        throw new IllegalArgumentException("pensamento sem balão");
    }

    /** A ferramenta na mão, com o pé do desenho na mão; nula para quem trabalha sem uma. */
    Sheet.Piece tool(Labour.Job job, boolean down, boolean iron) {
        return tools[job.ordinal() * 4 + (iron ? 2 : 0) + (down ? 1 : 0)];
    }

    Sheet.Piece cargo(Works.Good good) {
        return cargo[good.ordinal()];
    }
}
