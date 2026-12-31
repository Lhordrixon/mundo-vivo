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
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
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
        assertEquals(2L, sim.births(), "quem o jogador cria conta como nascido");
        run(sim, 120f);

        assertTrue(sim.births() > 2, "o casal não teve filhos");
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
        new PlayerPowers(sim).paintAt(8, 8, brush, PlayerPowers.Size.MEDIUM);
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
        powers.paintAt(20, 20, Brush.SEA, PlayerPowers.Size.MEDIUM);
        run(sim, 10f);
        assertEquals(1, sim.population(), "afogou num lago de cinco tiles");
        assertTrue(sim.world().tileAt(c.tileX(), c.tileY()).walkable(), "não saiu da água");

        for (int y = 0; y < 40; y += 2) {
            for (int x = 0; x < 40; x += 2) {
                powers.paintAt(x, y, Brush.SEA, PlayerPowers.Size.MEDIUM);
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
            powers.paintAt(x, 20, Brush.MOUNTAIN, PlayerPowers.Size.MEDIUM);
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
        powers.paintAt(tile % 40, tile / 40, Brush.SEA, PlayerPowers.Size.MEDIUM);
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
        powers.paintAt(12, 12, Brush.FOREST, PlayerPowers.Size.MEDIUM);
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

        powers.paintAt(12, 12, Brush.SAND, PlayerPowers.Size.MEDIUM);
        for (int i = 0; i < 40; i++) {
            powers.rainAt(12, 12);
        }
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(12, 12));
    }

    @Test
    @DisplayName("curar fecha a ferida de gente e de bicho por perto, e não a de quem está longe nem a fome")
    void healingReachesOnlyTheWoundedNearby() {
        Simulation sim = emptyField(24);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature near = powers.createAt(12, 12, Species.EARED);
        Creature away = powers.createAt(18, 12, Species.EARED);
        Creature deer = powers.createAnimalAt(13, 12, Species.DEER);
        assertEquals(0, powers.healAt(12, 12));
        near.applyDamage(0.6f, Creature.CAUSE_WOLF);
        away.applyDamage(0.6f, Creature.CAUSE_WOLF);
        deer.applyDamage(0.6f, Creature.CAUSE_WOLF);
        float hunger = near.hunger;

        assertEquals(2, powers.healAt(12, 12));

        assertEquals(1f, near.health, 0f);
        assertEquals(1f, deer.health, 0f);
        assertEquals(0.4f, away.health, 1e-6f);
        assertEquals(hunger, near.hunger, 0f);
    }

    @Test
    @DisplayName("bicho criado entra na conta, nasce adulto, e o limite de bichos vale para ele")
    void createdAnimalsObeyTheLimit() {
        Simulation sim = emptyField(24);
        PlayerPowers powers = new PlayerPowers(sim);
        sim.config().maxAnimals = sim.wildlife().count(Species.DEER) + sim.wildlife().count(Species.WOLF) + 1;
        int wolves = sim.wildlife().count(Species.WOLF);
        Creature wolf = powers.createAnimalAt(12, 12, Species.WOLF);
        assertTrue(wolf.isAdult(sim.config()));
        assertEquals(wolves + 1, sim.wildlife().count(Species.WOLF));
        assertNull(powers.createAnimalAt(12, 12, Species.DEER));
        assertNull(powers.createAnimalAt(12, 12, Species.EARED), "gente não entra por esta porta");
        assertEquals(0, sim.population());
    }

    @Test
    @DisplayName("muda pega em campo e cresce; na areia, na montanha e no quintal da vila, não")
    void saplingsTakeOnlyInSoil() {
        Simulation sim = emptyField(24);
        PlayerPowers powers = new PlayerPowers(sim);
        int planted = powers.plantAt(12, 12, PlayerPowers.Size.MEDIUM);
        assertTrue(planted > 0);
        int tile = -1;
        for (int i = 0; i < sim.world().tileCount(); i++) {
            if (sim.flora().kindAt(i) == FloraMap.Kind.TREE && sim.flora().growthAt(i) < FloraMap.YOUNG) {
                tile = i;
            }
        }
        assertNotEquals(-1, tile);
        int before = sim.flora().growthAt(tile);
        run(sim, 60f);
        assertTrue(sim.flora().growthAt(tile) > before);

        for (Brush brush : new Brush[] {Brush.SAND, Brush.MOUNTAIN, Brush.SEA}) {
            powers.paintAt(4, 4, brush, PlayerPowers.Size.MEDIUM);
            for (int i = 0; i < 5; i++) {
                sim.flora().clear(sim.world().index(4, 4));
                powers.plantAt(4, 4, PlayerPowers.Size.MEDIUM);
                assertEquals(FloraMap.Kind.NONE, sim.flora().kindAt(sim.world().index(4, 4)), brush.name());
            }
        }
    }

    // ------------------------------------------------------- pincel e borracha

    @ParameterizedTest
    @EnumSource(PlayerPowers.Size.class)
    @DisplayName("o pincel pinta da largura que diz, e o de 1 pinta um tile")
    void theBrushIsAsWideAsItSays(PlayerPowers.Size size) {
        Simulation sim = emptyField(32);
        new PlayerPowers(sim).paintAt(16, 16, Brush.SAND, size);
        int inRow = 0;
        int total = 0;
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            boolean sand = sim.world().tileAt(tile % 32, tile / 32) == TileType.DESERT;
            total += sand ? 1 : 0;
            inRow += sand && tile / 32 == 16 ? 1 : 0;
        }
        assertEquals(size.width(), inRow);
        assertTrue(size == PlayerPowers.Size.ONE ? total == 1 : total > size.width());
    }

    @Test
    @DisplayName("a borracha devolve o chão do começo do mundo, mesmo depois de salvar e abrir")
    void theEraserBringsTheFirstGroundBack() throws Exception {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
        byte[] born = sim.world().rawTiles().clone();
        PlayerPowers powers = new PlayerPowers(sim);
        for (int x = 20; x < 60; x += 6) {
            powers.paintAt(x, 40, Brush.values()[x / 6 % 6], PlayerPowers.Size.HUGE);
        }
        run(sim, 5f);
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        int changed = 0;
        for (int tile = 0; tile < born.length; tile++) {
            changed += again.world().rawTiles()[tile] == born[tile] ? 0 : 1;
        }
        assertTrue(changed > 200, "só " + changed + " tiles mudaram: o teste não prova nada");
        for (int y = 0; y < again.world().height(); y += 4) {
            for (int x = 0; x < again.world().width(); x += 4) {
                new PlayerPowers(again).eraseGroundAt(x, y, PlayerPowers.Size.LARGE);
            }
        }
        assertArrayEquals(born, again.world().rawTiles());
        run(again, 5f);
    }

    @Test
    @DisplayName("derrubar tira as construções sem ferir ninguém e sem deixar ruína")
    void demolishingHurtsNobody() {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
        run(sim, 200f);
        int village = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            village = sim.villages().housesOf(v) > sim.villages().housesOf(village) ? v : village;
        }
        int center = sim.villages().centerOf(village);
        int width = sim.world().width();
        int people = sim.population();
        PlayerPowers powers = new PlayerPowers(sim);
        assertTrue(powers.demolishAt(center % width, center / width, PlayerPowers.Size.HUGE) >= 3);
        assertEquals(people, sim.population());
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            int dx = tile % width - center % width;
            int dy = tile / width - center / width;
            if (dx * dx + dy * dy <= 49) {
                assertEquals(Villages.NONE, sim.villages().villageAt(tile));
                assertEquals(0, sim.villages().ruins().levelAt(tile));
                assertEquals(com.emannuel.mundovivo.sim.faction.Works.Place.NONE, sim.works().placeAt(tile));
            }
        }
        assertEquals(0, powers.demolishAt(center % width, center / width, PlayerPowers.Size.HUGE));
        run(sim, 60f);
        assertTrue(sim.population() > 0);
    }

    @Test
    @DisplayName("tirar a vida leva só quem está embaixo, gente e bicho, e a crônica diz de quem foi a mão")
    void removingLifeTakesOnlyWhoIsUnder() {
        Simulation sim = emptyField(40);
        PlayerPowers powers = new PlayerPowers(sim);
        for (int x = 0; x < 40; x += 5) {
            for (int y = 0; y < 40; y += 5) {
                powers.removeLifeAt(x, y, PlayerPowers.Size.HUGE); // os bichos do campo
            }
        }
        assertEquals(0, sim.wildlife().count(Species.DEER));
        Creature under = powers.createAt(20, 20, Species.EARED);
        powers.createAt(23, 20, Species.EARED);
        powers.createAnimalAt(21, 20, Species.DEER);
        powers.createAnimalAt(30, 20, Species.DEER);
        long id = under.id;
        assertEquals(2, powers.removeLifeAt(20, 20, PlayerPowers.Size.MEDIUM));
        assertEquals(1, sim.population());
        assertEquals(1, sim.factions().memberCountOf(0));
        assertEquals(1, sim.wildlife().count(Species.DEER));
        boolean told = false;
        for (int i = 0; i < sim.chronicle().lifeCount(); i++) {
            Chronicle.Entry entry = sim.chronicle().life(i);
            told |= entry.kind == Chronicle.Kind.DEATH && entry.person == id && entry.cause == Chronicle.Cause.PLAYER;
        }
        assertTrue(told);
        assertEquals(0, powers.removeLifeAt(5, 5, PlayerPowers.Size.HUGE));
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
            powers.paintAt(point[0], point[1], Brush.SEA, PlayerPowers.Size.MEDIUM);
            assertFalse(powers.igniteAt(point[0], point[1]));
            assertEquals(0, powers.plantAt(point[0], point[1], PlayerPowers.Size.MEDIUM));
            assertEquals(0, powers.healAt(point[0], point[1]));
            assertNull(powers.createAnimalAt(point[0], point[1], Species.DEER));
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
            powers.paintAt(x, y, Brush.values()[i % Brush.values().length], PlayerPowers.Size.MEDIUM);
            powers.createAt(x + 3, y, Species.VALUES[i % 2]);
            powers.rainAt(x - 4, y);
            powers.lightningAt(x, y + 3);
            powers.plantAt(x, y - 5, PlayerPowers.Size.MEDIUM);
            powers.igniteAt(x + 1, y - 6);
            powers.createAnimalAt(x + 3, y, Species.WOLF);
            powers.healAt(x + 3, y);
            run(sim, 1f);
            if (reopenInTheMiddle && i == 20) {
                sim = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
            }
        }
        return WorldSave.toBytes(sim);
    }
}
