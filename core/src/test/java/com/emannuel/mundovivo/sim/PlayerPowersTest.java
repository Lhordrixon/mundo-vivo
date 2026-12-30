package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.PlayerPowers.Brush;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Territory;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PlayerPowersTest {

    /** Um campo só, sem ninguém. */
    private static Simulation emptyField(int size) {
        World world = new World(size, size, 9L);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        return new Simulation(world, config);
    }

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds * 20f; i++) {
            sim.step(0.05f);
        }
    }

    // ------------------------------------------------------------------ criar

    @Test
    @DisplayName("criado em terra vazia funda um reino; quem vem ao lado entra nele")
    void firstCreatedFoundsAKingdomAndNeighboursJoin() {
        Simulation sim = emptyField(64);
        PlayerPowers powers = new PlayerPowers(sim);

        Creature first = powers.createAt(10, 10, Species.HORNED);
        Creature second = powers.createAt(14, 10, Species.EARED);
        Creature far = powers.createAt(50, 50, Species.EARED);

        assertEquals(0, first.factionId);
        assertEquals(0, second.factionId);
        assertEquals(1, far.factionId);
        assertEquals(2, sim.factions().memberCountOf(0));
        assertEquals(1, sim.factions().memberCountOf(1));
        assertEquals(Species.HORNED, first.species);
        assertTrue(first.isAdult(sim.config()));
    }

    @Test
    @DisplayName("criado em terra com dono é do reino dono")
    void createdOnOwnedLandJoinsTheOwner() {
        Simulation sim = new Simulation(
                WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
        World world = sim.world();
        PlayerPowers powers = new PlayerPowers(sim);
        int kingdoms = sim.factions().factionCount();
        for (int tile = 0; tile < world.tileCount(); tile += 37) {
            int owner = sim.territory().ownerAt(tile);
            if (owner != Territory.UNCLAIMED) {
                Creature c = powers.createAt(tile % world.width(), tile / world.width(), Species.EARED);
                assertEquals(owner, c.factionId);
            }
        }
        assertEquals(kingdoms, sim.factions().factionCount(), "fundou reino à toa");
    }

    @Test
    @DisplayName("ninguém é criado na água, na montanha, fora do mapa ou com o mundo cheio")
    void creationIsRefusedWhereNobodyCanStand() {
        Simulation sim = emptyField(8);
        PlayerPowers powers = new PlayerPowers(sim);
        sim.world().setTile(1, 1, TileType.SHALLOW_WATER);
        sim.world().setTile(2, 2, TileType.MOUNTAIN);

        assertNull(powers.createAt(1, 1, Species.EARED));
        assertNull(powers.createAt(2, 2, Species.EARED));
        assertNull(powers.createAt(-1, 3, Species.EARED));
        assertNull(powers.createAt(3, 8, Species.EARED));
        while (!sim.creatures().isFull()) {
            assertNotNull(powers.createAt(4, 4, Species.EARED));
        }
        assertNull(powers.createAt(4, 4, Species.EARED));
        assertEquals(sim.population(), sim.factions().memberCountOf(0));
    }

    @Test
    @DisplayName("um casal criado tem filhos no mesmo reino, e a contagem de membros bate")
    void aCreatedCoupleStartsAPeople() {
        Simulation sim = emptyField(24);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.createAt(12, 12, Species.HORNED);
        powers.createAt(13, 12, Species.HORNED);
        run(sim, 120f);

        assertTrue(sim.births() > 0, "o casal não teve filhos");
        assertEquals(1, sim.factions().factionCount());
        assertEquals(sim.population(), sim.factions().memberCountOf(0));
    }

    @Test
    @DisplayName("criatura sem reino tem filhos e morre sem derrubar o jogo")
    void kinglessCreaturesReproduceAndDie() {
        Simulation sim = emptyField(24);
        for (int i = 0; i < 2; i++) {
            Creature c = sim.creatures().spawn(12.5f + i, 12.5f, 0f, 0f);
            c.age = sim.config().adultAgeSeconds;
            assertEquals(-1, c.factionId);
        }
        run(sim, 120f);
        assertTrue(sim.births() > 0, "o casal não teve filhos");

        PlayerPowers powers = new PlayerPowers(sim);
        while (sim.population() > 0) {
            Creature c = sim.creatures().activeAt(0);
            powers.lightningAt(c.tileX(), c.tileY());
        }
        assertEquals(0, sim.factions().factionCount());
    }

    // ---------------------------------------------------------------- terreno

    @ParameterizedTest
    @EnumSource(Brush.class)
    @DisplayName("pintar muda o tile e a comida que cabe nele")
    void paintingChangesTerrainAndFood(Brush brush) {
        Simulation sim = emptyField(16);
        new PlayerPowers(sim).paintAt(8, 8, brush);
        int tile = sim.world().index(8, 8);
        TileType type = sim.world().tileAt(8, 8);

        if (brush != Brush.FIELD) {
            assertNotEquals(TileType.GRASSLAND, type);
        }
        assertEquals(type.fertility(), sim.foodMap().capacityAt(tile), 0f);
        assertTrue(sim.foodMap().amountAt(tile) <= type.fertility());
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(11, 8), "a pincelada passou do alcance");
    }

    @Test
    @DisplayName("mar pintado em cima de alguém: ele nada até a margem, e mar aberto afoga")
    void paintedSeaMakesPeopleSwimOrDrown() {
        Simulation sim = emptyField(40);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature c = powers.createAt(20, 20, Species.EARED);
        powers.paintAt(20, 20, Brush.SEA);
        run(sim, 10f);
        assertEquals(1, sim.population(), "afogou num lago de cinco tiles");
        assertTrue(sim.world().tileAt(c.tileX(), c.tileY()).walkable(), "não saiu da água");

        for (int y = 0; y < 40; y += 2) {
            for (int x = 0; x < 40; x += 2) {
                powers.paintAt(x, y, Brush.SEA);
            }
        }
        run(sim, 30f);
        assertEquals(0, sim.population());
        assertEquals(1L, sim.deathsByExternalDamage());
    }

    @Test
    @DisplayName("montanha pintada em cima de alguém não o prende")
    void paintedMountainDoesNotTrapAnyone() {
        Simulation sim = emptyField(40);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature c = powers.createAt(20, 20, Species.HORNED);
        for (int x = 14; x <= 26; x += 2) {
            powers.paintAt(x, 20, Brush.MOUNTAIN);
        }
        assertFalse(sim.world().tileAt(20, 20).walkable());
        run(sim, 10f);
        assertTrue(sim.world().tileAt(c.tileX(), c.tileY()).walkable());
    }

    @Test
    @DisplayName("terra que vira mar deixa de ter dono")
    void seaBelongsToNobody() {
        Simulation sim = emptyField(40);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.createAt(20, 20, Species.HORNED);
        powers.createAt(21, 20, Species.HORNED);
        run(sim, 40f);
        int tile = -1;
        for (int i = 0; i < sim.world().tileCount() && tile < 0; i++) {
            if (sim.territory().ownerAt(i) != Territory.UNCLAIMED) {
                tile = i;
            }
        }
        assertTrue(tile >= 0, "o casal não ocupou terra nenhuma");
        powers.paintAt(tile % 40, tile / 40, Brush.SEA);
        run(sim, 1.5f);
        assertEquals(Territory.UNCLAIMED, sim.territory().ownerAt(tile));
    }

    // ----------------------------------------------------------- raio e chuva

    @Test
    @DisplayName("o raio derruba só a casa atingida")
    void lightningBringsAHouseDown() {
        Simulation sim = new Simulation(
                WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
        run(sim, 60f);
        int width = sim.world().width();
        int v = 0;
        while (sim.villages().housesOf(v) < 2) {
            v++;
        }
        int houses = sim.villages().housesOf(v);
        int center = sim.villages().centerOf(v);

        new PlayerPowers(sim).lightningAt(center % width, center / width);

        assertEquals(houses - 1, sim.villages().housesOf(v));
        assertEquals(Villages.NONE, sim.villages().villageAt(center));
        assertNotEquals(center, sim.villages().centerOf(v));
    }

    @Test
    @DisplayName("o raio mata no ponto, fere em volta, poupa quem está longe e queima a mata")
    void lightningKillsAndBurns() {
        Simulation sim = emptyField(24);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.paintAt(12, 12, Brush.FOREST);
        Creature direct = powers.createAt(12, 12, Species.EARED);
        Creature beside = powers.createAt(13, 13, Species.EARED);
        Creature away = powers.createAt(15, 12, Species.EARED);

        assertEquals(2, powers.lightningAt(12, 12));

        assertEquals(2, sim.population());
        assertEquals(Creature.CAUSE_LIGHTNING, direct.lastDamageCause);
        assertEquals(1f - sim.config().playerStrikeDamage, beside.health, 1e-6f);
        assertEquals(1f, away.health, 0f);
        assertEquals(1L, sim.deathsByExternalDamage());
        assertEquals(2, sim.factions().memberCountOf(0));
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(12, 12));
        assertEquals(sim.config().corpseFoodValue,
                sim.foodMap().amountAt(12, 12), 1e-6f, "só o corpo deveria sobrar de comida");
        assertEquals(0f, sim.foodMap().amountAt(13, 12), 0f);
    }

    @Test
    @DisplayName("a chuva enche a comida e, insistindo, esverdeia o deserto")
    void rainFeedsAndGreens() {
        Simulation sim = emptyField(24);
        PlayerPowers powers = new PlayerPowers(sim);
        int tile = sim.world().index(12, 12);
        sim.foodMap().consume(tile, 1f);
        powers.rainAt(12, 12);
        assertEquals(TileType.GRASSLAND.fertility(), sim.foodMap().amountAt(tile), 1e-6f);

        powers.paintAt(12, 12, Brush.SAND);
        for (int i = 0; i < 40; i++) {
            powers.rainAt(12, 12);
        }
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(12, 12));
    }

    @Test
    @DisplayName("tocar fora do mapa não faz nada, em nenhum poder")
    void outsideTheMapNothingHappens() {
        Simulation sim = emptyField(8);
        PlayerPowers powers = new PlayerPowers(sim);
        byte[] before = sim.world().rawTiles().clone();
        int[][] outside = {{-9, 0}, {0, -9}, {17, 0}, {0, 17}};
        for (int[] point : outside) {
            powers.lightningAt(point[0], point[1]);
            powers.rainAt(point[0], point[1]);
            powers.paintAt(point[0], point[1], Brush.SEA);
        }
        assertArrayEquals(before, sim.world().rawTiles());
    }

    @Test
    @DisplayName("os mesmos toques, no mesmo mundo, dão a mesma história, salva ou não")
    void samePowersSameHistory() throws Exception {
        assertArrayEquals(playedWorld(false), playedWorld(true));
    }

    private static byte[] playedWorld(boolean reopenInTheMiddle) throws Exception {
        Simulation sim = new Simulation(
                WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
        run(sim, 5f);
        for (int i = 0; i < 40; i++) {
            PlayerPowers powers = new PlayerPowers(sim);
            int x = 10 + i * 2;
            int y = 20 + i;
            powers.paintAt(x, y, Brush.values()[i % Brush.values().length]);
            powers.createAt(x + 3, y, Species.VALUES[i % 2]);
            powers.rainAt(x - 4, y);
            powers.lightningAt(x, y + 3);
            run(sim, 1f);
            if (reopenInTheMiddle && i == 20) {
                sim = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
            }
        }
        return WorldSave.toBytes(sim);
    }
}
