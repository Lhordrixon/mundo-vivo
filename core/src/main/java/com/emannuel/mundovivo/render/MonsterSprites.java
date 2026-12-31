package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Monsters;

/** Os monstros e as lendárias na folha: cada um, o trolho de pedra e a gosma nos três tamanhos. */
final class MonsterSprites {

    static final String[] NAMES = {"trolho", "minhocao", "brasido", "geadao", "raizudo", "gosmao",
            "cinzarra", "maregao", "galhaflor"};

    private final Figure[] figures = new Figure[Monsters.Kind.VALUES.length];
    private final Figure stone;
    private final Figure[] slimes = new Figure[Monsters.WHOLE];
    private final Sheet.Piece white;

    MonsterSprites(Sheet sheet) {
        for (Monsters.Kind kind : Monsters.Kind.VALUES) {
            figures[kind.ordinal()] = new Figure(sheet, NAMES[kind.ordinal()]);
        }
        stone = new Figure(sheet, "trolho.pedra");
        slimes[0] = new Figure(sheet, "gosmao.miudo");
        slimes[1] = new Figure(sheet, "gosmao.meio");
        slimes[2] = figures[Monsters.Kind.GOSMAO.ordinal()];
        Drawing dot = new Drawing(1, 1, 0, 0);
        dot.set(0, 0, 0xFFFFFFFF);
        white = sheet.add(dot);
    }

    Figure figure(Monsters.Kind kind) {
        return figures[kind.ordinal()];
    }

    /** O desenho de agora: o trolho escondido é pedra, a gosma tem o tamanho que lhe resta. */
    Figure figure(Monsters.Kind kind, int size, boolean hidden) {
        if (kind == Monsters.Kind.TROLHO && hidden) {
            return stone;
        }
        return kind == Monsters.Kind.GOSMAO ? slimes[Math.max(1, Math.min(Monsters.WHOLE, size)) - 1] : figures[kind.ordinal()];
    }

    /** Um pixel branco, para pintar o céu. */
    Sheet.Piece white() {
        return white;
    }
}
