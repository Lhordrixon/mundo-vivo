package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Spells;
import com.emannuel.mundovivo.sim.Summons;

/** Na folha: os invocados, os ícones dos poderes, as marcas do chão e os sinais que sobem deles. */
final class SpellSprites {

    static final String[] SUMMONS = {"sentinela", "aguaceira", "vagalumes", "baleiao", "obreiro", "abelhao"};
    static final String[] SPELLS = {"fartura", "berco", "escudo", "primavera", "vigor", "mutirao",
            "peste", "seca", "gafanhotos", "sono", "nevasca", "granizo"};

    /** Os sinais pequenos que sobem ou caem. */
    enum Sign {
        Z("z"), HEART("coracao"), ARROW("seta"), LOCUST("gafanhoto"), STONE("pedrinha"), FLAKE("floco"),
        PETAL("petala"), GRAIN("grao"), FISH("peixe"), BUBBLE("bolha");

        static final Sign[] VALUES = values();

        final String art;

        Sign(String art) {
            this.art = art;
        }
    }

    private final Figure[] figures = new Figure[Summons.Kind.VALUES.length];
    private final Sheet.Piece[] icons = new Sheet.Piece[Spells.Kind.VALUES.length];
    private final Sheet.Piece[] tabs = new Sheet.Piece[3];
    private final Sheet.Piece[] marks = new Sheet.Piece[GroundMarks.Mark.VALUES.length];
    private final Sheet.Piece[] signs = new Sheet.Piece[Sign.VALUES.length];
    private final Sheet.Piece dome;
    private final Sheet.Piece storm;
    private final Sheet.Piece fog;

    SpellSprites(Sheet sheet) {
        SpriteBook book = SpriteBook.get();
        for (Summons.Kind kind : Summons.Kind.VALUES) {
            figures[kind.ordinal()] = new Figure(sheet, SUMMONS[kind.ordinal()]);
        }
        for (Spells.Kind kind : Spells.Kind.VALUES) {
            icons[kind.ordinal()] = sheet.add(book.page("icone/" + SPELLS[kind.ordinal()]).body);
        }
        tabs[0] = sheet.add(book.page("icone/aba.bencaos").body);
        tabs[1] = sheet.add(book.page("icone/aba.maldicoes").body);
        tabs[2] = sheet.add(book.page("icone/aba.invocacoes").body);
        for (GroundMarks.Mark mark : GroundMarks.Mark.VALUES) {
            marks[mark.ordinal()] = sheet.add(book.page("marca/" + mark.art).body);
        }
        for (Sign sign : Sign.VALUES) {
            signs[sign.ordinal()] = sheet.add(book.page("sinal/" + sign.art).body);
        }
        dome = sheet.add(book.page("ar/redoma").body);
        storm = sheet.add(book.page("ar/nuvem").body);
        fog = sheet.add(book.page("ar/nevoa").body);
    }

    Figure figure(Summons.Kind kind) {
        return figures[kind.ordinal()];
    }

    Sheet.Piece icon(Spells.Kind kind) {
        return icons[kind.ordinal()];
    }

    /** 0, bênçãos; 1, maldições; 2, invocações. */
    Sheet.Piece tab(int which) {
        return tabs[which];
    }

    Sheet.Piece mark(GroundMarks.Mark mark) {
        return marks[mark.ordinal()];
    }

    /** A redoma do escudo, com o pé no meio do chão que ela cobre. */
    Sheet.Piece dome() {
        return dome;
    }

    /** A nuvem escura do granizo. */
    Sheet.Piece storm() {
        return storm;
    }

    /** Um floco de névoa. */
    Sheet.Piece fog() {
        return fog;
    }

    Sheet.Piece sign(Sign sign) {
        return signs[sign.ordinal()];
    }
}
