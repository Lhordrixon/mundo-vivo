package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Works;

/** Gente na folha: cada povo de dois jeitos, criança e com ferro, e o que se leva na cabeça. */
final class CreatureSprites {

    /** Os nomes no ateliê, na ordem de {@link Species}. */
    static final String[] NAMES = {"orelhudo", "chifrudo", "cervo", "lobo", "guelrudo", "toupeiro", "plumado", "chapeludo", "lanudo",
            "bisonho", "ursao", "gaivao", "rasante", "saltico", "javardo", "cascudo", "barbatao", "prateado"};

    /** A roupa de cada ofício, na ordem em que fica na folha: quem a tem anda com ela, trabalhando ou não. */
    private static final String[] TRADES = {"roca", "lenha", "pedra", "obra", "forja"};
    private static final int ELDER = 4;
    private static final int FIRST_TRADE = 5;
    private static final int LOOKS = FIRST_TRADE + TRADES.length;

    private final Figure[] figures = new Figure[Species.VALUES.length * LOOKS];
    private final Sheet.Piece crown;
    /** A lápide com flor de quem acabou de morrer. */
    final Sheet.Piece stone;
    private final Sheet.Piece[] wings = new Sheet.Piece[4];
    private final Sheet.Piece[] waterline = new Sheet.Piece[2];
    private final Sheet.Piece[] burrow = new Sheet.Piece[2];
    private final Sheet.Piece[] balloons = new Sheet.Piece[WorkArt.THOUGHTS.length];
    private final Sheet.Piece[] shoulder = new Sheet.Piece[Labour.Job.values().length];
    private final Sheet.Piece buckets;
    private final Sheet.Piece[] cargo = new Sheet.Piece[Works.Good.VALUES.length];

    /** Põe todos os quadros numa folha, que ainda precisa ser enviada. */
    CreatureSprites(Sheet sheet) {
        for (Species species : Species.PEOPLE) {
            String name = NAMES[species.ordinal()];
            figures[species.ordinal() * LOOKS] = new Figure(sheet, name);
            figures[species.ordinal() * LOOKS + 1] = new Figure(sheet, name + ".cria");
            figures[species.ordinal() * LOOKS + 2] = new Figure(sheet, name + ".ferro");
            figures[species.ordinal() * LOOKS + 3] = new Figure(sheet, name + ".outro");
            Figure plain = figures[species.ordinal() * LOOKS];
            figures[species.ordinal() * LOOKS + ELDER] = new Figure(sheet, name + ".velho", plain);
            for (int i = 0; i < TRADES.length; i++) {
                figures[species.ordinal() * LOOKS + FIRST_TRADE + i] = new Figure(sheet, name + "." + TRADES[i], plain);
            }
        }
        SpriteBook book = SpriteBook.get();
        for (int i = 0; i < balloons.length; i++) {
            balloons[i] = sheet.add(Palette.repaint(WorkArt.balloon(WorkArt.THOUGHTS[i])));
        }
        for (Works.Good good : Works.Good.VALUES) {
            cargo[good.ordinal()] = good == Works.Good.NONE ? null
                    : sheet.add(Palette.outline(Palette.repaint(WorkArt.load(good))));
        }
        shoulder[Labour.Job.CHOP.ordinal()] = sheet.add(book.page("ombro/machado").body);
        shoulder[Labour.Job.MINE.ordinal()] = sheet.add(book.page("ombro/picareta").body);
        shoulder[Labour.Job.SOW.ordinal()] = sheet.add(book.page("ombro/enxada").body);
        shoulder[Labour.Job.REAP.ordinal()] = sheet.add(book.page("ombro/foice").body);
        shoulder[Labour.Job.BUILD.ordinal()] = sheet.add(book.page("ombro/tabua").body);
        shoulder[Labour.Job.NONE.ordinal()] = sheet.add(book.page("ombro/cesta").body);
        buckets = sheet.add(book.page("ombro/canga").body);
        shoulder[Labour.Job.FORGE.ordinal()] = sheet.add(book.page("ombro/martelo").body);
        crown = sheet.add(book.page("coroa").body);
        stone = sheet.add(book.page("cena/cova/2").body);
        for (int i = 0; i < wings.length; i++) {
            wings[i] = sheet.add(book.page("asa/" + i).body);
        }
        for (int i = 0; i < 2; i++) {
            waterline[i] = sheet.add(book.page("agua/" + i).body);
            burrow[i] = sheet.add(book.page("terra/" + i).body);
        }
    }

    /** @param iron quem leva ferro tem elmo e arma de metal */
    Figure figure(Species species, boolean child, boolean iron) {
        return figures[species.ordinal() * LOOKS + (child ? 1 : iron ? 2 : 0)];
    }

    /** O outro jeito do mesmo povo: túnica mais comprida e outras cores na cabeça. */
    Figure other(Species species) {
        return figures[species.ordinal() * LOOKS + 3];
    }

    /** Cabelo branco e bengala. */
    Figure elder(Species species) {
        return figures[species.ordinal() * LOOKS + ELDER];
    }

    /** O chapéu, o avental e o corpo de quem faz isto, ou nulo se o trabalho não tem roupa. */
    Figure dressedFor(Species species, Labour.Job job) {
        int trade;
        switch (job) {
            case SOW:
            case REAP:  trade = 0; break;
            case CHOP:  trade = 1; break;
            case MINE:  trade = 2; break;
            case BUILD: trade = 3; break;
            case FORGE: trade = 4; break;
            default:    return null;
        }
        return figures[species.ordinal() * LOOKS + FIRST_TRADE + trade];
    }

    /** As asas abertas, atrás do corpo de quem voa. */
    Sheet.Piece wings(int frame) {
        return wings[frame % wings.length];
    }

    /** A espuma na barriga de quem nada. */
    Sheet.Piece waterline(int frame) {
        return waterline[frame % 2];
    }

    /** A terra remexida em volta de quem passa por dentro da serra. */
    Sheet.Piece burrow(int frame) {
        return burrow[frame % 2];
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

    /** A canga com dois baldes cheios, de quem corre para o incêndio. */
    Sheet.Piece buckets() {
        return buckets;
    }

    /** A ferramenta no ombro de quem vai fazer isto, ou nulo se vai de mãos vazias. */
    Sheet.Piece onShoulder(Labour.Job job) {
        return shoulder[job.ordinal()];
    }

    Sheet.Piece cargo(Works.Good good) {
        return cargo[good.ordinal()];
    }
}
