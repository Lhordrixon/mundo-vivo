package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Um ser desenhado, com todos os gestos dele, já na folha. Quem desenha pede
 * um gesto e um quadro; quem não tem o gesto fica parado.
 */
final class Figure {

    enum Gesture {
        STAND("parado"), WALK("andar"), ACT("agir"), DIE("morrer"), SHOOT("atira"), EAT("come"),
        // Cada ofício tem o seu, com a ferramenta já na mão.
        CHOP("corta"), MINE("quebra"), SOW("planta"), REAP("colhe"), BUILD("ergue"), FORGE("forja"), CARRY("leva"),
        TALK("fala"), FLEE("foge"), DANCE("danca"), MOURN("luto"), POINT("aponta"), SLEEP("dorme"), SCARE("susto"), DOUSE("balde"), SWEEP("varre"), SIT("senta"), NAIL("prega");

        private static final Gesture[] VALUES = values();
        final String art;

        Gesture(String name) {
            this.art = name;
        }
    }

    private final Sheet.Piece[][] bodies = new Sheet.Piece[Gesture.VALUES.length][];
    private final Sheet.Piece[][] clothes = new Sheet.Piece[Gesture.VALUES.length][];
    private final Sheet.Piece shadow;

    /** Do pé ao alto da cabeça, em pixels do desenho, parado. */
    final int tall;
    final int wide;

    /** @param name o nome no ateliê, com {@code .cria}, {@code .ferro} ou {@code .outro} se for o caso */
    Figure(Sheet sheet, String name) {
        this(sheet, name, null);
    }

    /** @param plain de quem vêm os gestos que este jeito não tem: o mesmo povo, sem a roupa do ofício */
    Figure(Sheet sheet, String name, Figure plain) {
        SpriteBook book = SpriteBook.get();
        for (Gesture gesture : Gesture.VALUES) {
            int frames = 0;
            while (book.has(name + "/" + gesture.art + "/" + frames)) {
                frames++;
            }
            int g = gesture.ordinal();
            if (frames == 0 && plain != null) {
                bodies[g] = plain.bodies[g];
                clothes[g] = plain.clothes[g];
                continue;
            }
            bodies[g] = new Sheet.Piece[frames];
            clothes[g] = new Sheet.Piece[frames];
            for (int i = 0; i < frames; i++) {
                SpriteBook.Page page = book.page(name + "/" + gesture.art + "/" + i);
                bodies[g][i] = sheet.add(page.body);
                clothes[g][i] = page.cloth == null ? null : sheet.add(page.cloth);
            }
        }
        Drawing standing = book.page(name + "/parado/0").body;
        tall = standing.footY + 1;
        wide = standing.width;
        shadow = sheet.add(shadow(Math.max(7, wide * 3 / 4)));
    }

    /** Uma mancha oval no chão, sob o pé. */
    private static Drawing shadow(int width) {
        int height = Math.max(3, width / 4 | 1);
        Drawing d = new Drawing(width, height, width / 2, height / 2);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                float dx = (x - (width - 1) / 2f) / (width / 2f);
                float dy = (y - (height - 1) / 2f) / (height / 2f);
                if (dx * dx + dy * dy <= 1f) {
                    d.set(x, y, Palette.INK & 0xFFFFFF00 | 0x68);
                }
            }
        }
        return d;
    }

    int frames(Gesture gesture) {
        return bodies[gesture.ordinal()].length;
    }

    Sheet.Piece shadow() {
        return shadow;
    }

    Sheet.Piece body(Gesture gesture, int frame) {
        return bodies[known(gesture)][frame % bodies[known(gesture)].length];
    }

    private int known(Gesture gesture) {
        return bodies[gesture.ordinal()].length == 0 ? Gesture.STAND.ordinal() : gesture.ordinal();
    }

    /**
     * Desenha com o pé em (x, y).
     *
     * @param tint a cor do corpo; branca, a do desenho
     * @param cloth a cor do reino
     */
    void draw(SpriteBatch batch, Gesture gesture, int frame, float x, float y, float scale, boolean left,
              Color tint, Color cloth) {
        int g = known(gesture);
        int i = frame % bodies[g].length;
        batch.setColor(tint);
        place(batch, bodies[g][i], x, y, scale, left);
        if (clothes[g][i] != null) {
            batch.setColor(cloth);
            place(batch, clothes[g][i], x, y, scale, left);
        }
        batch.setColor(Color.WHITE);
    }

    /** Como {@link #draw}, com {@code sunk} pixels do pé escondidos: quem nada, ou anda dentro da terra. */
    void drawSunk(SpriteBatch batch, Gesture gesture, int frame, float x, float y, float scale, boolean left,
                  Color cloth, int sunk) {
        int g = known(gesture);
        int i = frame % bodies[g].length;
        batch.setColor(Color.WHITE);
        bodies[g][i].drawSunk(batch, x, y, scale, left, sunk);
        if (clothes[g][i] != null) {
            batch.setColor(cloth);
            clothes[g][i].drawSunk(batch, x, y, scale, left, sunk);
        }
        batch.setColor(Color.WHITE);
    }

    static void place(SpriteBatch batch, Sheet.Piece piece, float x, float y, float scale, boolean left) {
        if (left) {
            piece.drawMirrored(batch, x, y, scale);
        } else {
            piece.draw(batch, x, y, scale);
        }
    }
}
