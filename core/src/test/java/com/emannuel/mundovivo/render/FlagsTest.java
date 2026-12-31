package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.util.Rng;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagsTest {

    @Test
    @DisplayName("a faixa sempre se destaca do pano, qualquer que seja a cor do reino")
    void theBandStandsOut() {
        FactionRegistry factions = new FactionRegistry();
        Rng rng = new Rng(5L);
        for (int i = 0; i < 300; i++) {
            int f = factions.create(rng);
            int ground = KingdomColor.rgba(factions.colorOf(f));
            int band = Flags.dyeFor(ground, FactionRegistry.dyeOf(factions.flagOf(f)));
            assertTrue(Flags.distance(ground, band) >= 150, Integer.toHexString(ground) + " " + Integer.toHexString(band));
        }
    }

    @Test
    @DisplayName("trocar de bandeira passa por todas antes de repetir")
    void changingGoesThroughAll() {
        FactionRegistry factions = new FactionRegistry();
        int f = factions.create(new Rng(5L));
        int all = FactionRegistry.FLAG_BANDS * FactionRegistry.FLAG_EMBLEMS * FactionRegistry.FLAG_DYES;
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < all; i++) {
            seen.add(factions.flagOf(f));
            factions.changeFlag(f);
        }
        assertEquals(all, seen.size());
    }
}
