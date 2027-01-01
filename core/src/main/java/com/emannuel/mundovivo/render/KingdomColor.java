package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;

/**
 * A cor de um reino como pano tingido, e não como tinta pura: o matiz é o
 * mesmo do registro, com um pouco de terra misturada, para caber na mesma
 * luz do mapa. Cor de areia, palha ou mato some contra a casa e o chão: essas
 * vão para o tom vizinho que aparece.
 */
final class KingdomColor {

    private static final int EARTH = 0x8C7A66FF;

    private KingdomColor() {
    }

    static Color of(FactionRegistry factions, int faction) {
        return new Color(rgba(factions.colorOf(faction)));
    }

    static int rgba(int color) {
        return TerrainPainter.mix(clear(color), EARTH, 0.18f);
    }

    /** A mesma cor, fora dos tons do chão e da mata, e nunca desbotada. */
    static int clear(int color) {
        float r = (color >>> 24) / 255f;
        float g = (color >> 16 & 255) / 255f;
        float b = (color >> 8 & 255) / 255f;
        float most = Math.max(r, Math.max(g, b));
        float least = Math.min(r, Math.min(g, b));
        float span = most - least;
        float hue = span <= 0f ? 0f : most == r ? 60f * ((g - b) / span) : most == g ? 60f * ((b - r) / span + 2f) : 60f * ((r - g) / span + 4f);
        if (hue < 0f) {
            hue += 360f;
        }
        if (hue >= 15f && hue < 45f) {
            hue = (348f + (hue - 15f) * 0.5f) % 360f; // palha e barro: vermelho vinho, mais fundo que o telhado e a areia
            least = most * 0.18f;
            span = most - least;
            most = Math.min(most, 0.80f);
        } else if (hue >= 45f && hue < 70f) {
            hue = 300f + (hue - 45f) * 1.2f; // areia: rosa
        } else if (hue >= 70f && hue < 160f) {
            hue = 160f + (hue - 70f) * 0.3f; // mato: verde-água
        }
        return hsv(hue, Math.max(0.62f, most <= 0f ? 0f : Math.min(1f, span / most)), Math.max(0.72f, most));
    }

    private static int hsv(float hue, float saturation, float value) {
        int rgba = 0xFF;
        for (int i = 0; i < 3; i++) {
            float k = ((i == 0 ? 5f : i == 1 ? 3f : 1f) + hue / 60f) % 6f;
            float part = value - value * saturation * Math.max(0f, Math.min(1f, Math.min(k, 4f - k)));
            rgba |= Math.round(part * 255f) << 24 - 8 * i;
        }
        return rgba;
    }
}
