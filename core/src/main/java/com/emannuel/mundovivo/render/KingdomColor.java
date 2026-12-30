package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;

/**
 * A cor de um reino como pano tingido, e não como tinta pura: o matiz é o
 * mesmo do registro, com um pouco de terra misturada, para caber na mesma
 * luz do mapa.
 */
final class KingdomColor {

    private static final int EARTH = 0x8C7A66FF;

    private KingdomColor() {
    }

    static Color of(FactionRegistry factions, int faction) {
        return new Color(rgba(factions.colorOf(faction)));
    }

    static int rgba(int color) {
        return TerrainPainter.mix(color, EARTH, 0.24f);
    }
}
