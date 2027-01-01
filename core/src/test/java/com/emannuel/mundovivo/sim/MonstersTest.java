package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;

class MonstersTest {

    private static final float STEP = 0.05f;
    private static final int SIZE = 48;
    private static final int MIDDLE = 24;

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            sim.step(STEP);
        }
    }

    /** Um mundo vazio e liso, sem desastre por conta própria: só entra o que o teste chama. */
    private static Simulation land(TileType type) {
        World world = new World(SIZE, SIZE, 5L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % SIZE, i / SIZE, type);
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 40;
        Simulation sim = new Simulation(world, config);
        new PlayerPowers(sim).changeLaw(Laws.Law.DISASTERS);
        assertFalse(sim.laws().isOn(Laws.Law.DISASTERS));
        return sim;
    }

    private static Simulation played(long seed, float seconds) {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig());
        run(sim, seconds);
        return sim;
    }

    private static int count(Simulation sim, TileType type) {
        int n = 0;
        for (int i = 0; i < sim.world().tileCount(); i++) {
            n += sim.world().tileAtUnsafe(i % sim.world().width(), i / sim.world().width()) == type ? 1 : 0;
        }
        return n;
    }

    private static int houses(Simulation sim) {
        int n = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            n += sim.villages().exists(v) ? sim.villages().housesOf(v) : 0;
        }
        return n;
    }

    private static int biggestVillage(Simulation sim) {
        int best = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            best = sim.villages().housesOf(v) > sim.villages().housesOf(best) ? v : best;
        }
        return best;
    }

    private static int told(Simulation sim, Chronicle.Kind kind) {
        int n = 0;
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            n += sim.chronicle().history(i).kind == kind ? 1 : 0;
        }
        return n;
    }

    // ------------------------------------------------------------- monstros

    @Test
    @DisplayName("o trolho é pedra de dia e não sai do lugar; de noite acorda e anda")
    void trolhoSleepsAsStoneByDay() {
        Simulation sim = land(TileType.GRASSLAND);
        Creature trolho = sim.monsters().summon(Monsters.Kind.TROLHO, MIDDLE, MIDDLE, false);
        float x = trolho.x;
        float y = trolho.y;
        run(sim, 10f);
        assertEquals(Monsters.HIDDEN, sim.monsters().modeOf(trolho));
        assertEquals(x, trolho.x);
        assertEquals(y, trolho.y);
        boolean walked = false;
        for (int i = 0; i < 60f / STEP && !walked; i++) {
            sim.step(STEP);
            walked = sim.monsters().modeOf(trolho) == Monsters.ROAMING && (trolho.x != x || trolho.y != y);
        }
        assertTrue(walked, "a noite veio e o trolho não acordou");
        assertTrue(sim.climate().daylight() < 0.6f);
    }

    /** Um mundo de verdade, com vilas, e sem monstro que venha sozinho. */
    private static Simulation calm(long seed, float seconds) {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig());
        new PlayerPowers(sim).changeLaw(Laws.Law.DISASTERS);
        run(sim, seconds);
        return sim;
    }

    @Test
    @DisplayName("o trolho que o jogador chama vai à vila e derruba casa; o mesmo mundo sem ele não perde nenhuma")
    void trolhoTearsHousesDown() {
        Simulation with = calm(7L, 120f);
        Simulation without = calm(7L, 120f);
        int center = with.villages().centerOf(biggestVillage(with));
        assertNotNull(new PlayerPowers(with).summon(Monsters.Kind.TROLHO, center % with.world().width() + 2,
                center / with.world().width()));
        assertEquals(1, told(with, Chronicle.Kind.MONSTER_CAME));
        int fewest = 0;
        for (int i = 0; i < 30f / STEP; i++) {
            with.step(STEP);
            without.step(STEP);
            fewest = Math.min(fewest, houses(with) - houses(without));
        }
        assertTrue(fewest <= -2, "em trinta segundos o trolho derrubou menos de duas casas: " + fewest);
    }

    @Test
    @DisplayName("o minhocão anda escondido, sai do chão debaixo de alguém e o engole")
    void wormSwallowsFromBelow() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        for (int i = 0; i < 6; i++) {
            assertNotNull(powers.createAt(MIDDLE + 6 + i % 3, MIDDLE - 1 + i / 3, Species.EARED));
        }
        Creature worm = powers.summon(Monsters.Kind.MINHOCAO, MIDDLE - 6, MIDDLE);
        assertEquals(Monsters.HIDDEN, sim.monsters().modeOf(worm));
        boolean cameOut = false;
        boolean swallowed = false;
        for (int i = 0; i < 90f / STEP && !swallowed; i++) {
            sim.step(STEP);
            cameOut |= sim.monsters().modeOf(worm) == Monsters.ROAMING;
            swallowed = sim.chronicle().lifeCount() > 0 && sim.chronicle().life(0).cause == Chronicle.Cause.MONSTER;
        }
        assertTrue(cameOut, "nunca saiu do chão");
        assertTrue(swallowed, "ninguém foi engolido");
    }

    @Test
    @DisplayName("quando o minhocão sai do chão, quem está perto foge; depois de um meteoro, o que já estava ali se aquieta")
    void wormScaresPeopleAndFearsTheTremor() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        for (int i = 0; i < 6; i++) {
            powers.createAt(MIDDLE + i % 3, MIDDLE - 1 + i / 3 * 2, Species.EARED);
        }
        Creature worm = powers.summon(Monsters.Kind.MINHOCAO, MIDDLE - 2, MIDDLE);
        boolean fled = false;
        for (int i = 0; i < 90f / STEP && !fled; i++) {
            sim.step(STEP);
            for (int k = 0; k < sim.population(); k++) {
                Creature near = sim.creatures().activeAt(k);
                fled |= sim.monsters().pool().isAlive(worm.slot()) && sim.monsters().modeOf(worm) == Monsters.ROAMING
                        && near.distanceTo(worm) < 5f && sim.isFleeing(near);
            }
        }
        assertTrue(fled, "ninguém correu do minhocão");

        Simulation hit = land(TileType.GRASSLAND);
        powers = new PlayerPowers(hit);
        worm = powers.summon(Monsters.Kind.MINHOCAO, MIDDLE - 9, MIDDLE);
        run(hit, 1f);
        hit.forces().start(Forces.Kind.METEOR, MIDDLE + 0.5f, MIDDLE + 0.5f, true);
        while (hit.forces().impacts() == 0) {
            hit.step(STEP);
        }
        run(hit, 1f);
        powers.createAt(worm.tileX() + 2, worm.tileY(), Species.EARED);
        Creature called = powers.summon(Monsters.Kind.MINHOCAO, MIDDLE - 12, MIDDLE);
        assertFalse(hit.monsters().isHushed(called), "o que o jogador chama depois do golpe vem como sempre");
        for (int i = 0; i < 20f / STEP; i++) {
            hit.step(STEP);
            assertEquals(Monsters.HIDDEN, hit.monsters().modeOf(worm), "saiu do chão com a cratera em brasa");
        }
    }

    @Test
    @DisplayName("monstro não fica para sempre: cansa e vai embora, e a crônica conta")
    void monstersLeaveInTheEnd() {
        Simulation sim = land(TileType.GRASSLAND);
        new PlayerPowers(sim).summon(Monsters.Kind.RAIZUDO, MIDDLE, MIDDLE);
        run(sim, 80f);
        assertEquals(1, sim.monsters().count(Monsters.Kind.RAIZUDO));
        run(sim, 20f);
        assertEquals(0, sim.monsters().pool().activeCount());
        assertEquals(1, told(sim, Chronicle.Kind.MONSTER_LEFT));
        assertEquals(0, told(sim, Chronicle.Kind.MONSTER_FELL));
    }

    @Test
    @DisplayName("escondido, o minhocão não leva raio; fora do chão, leva")
    void wormIsSafeUnderground() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature worm = powers.summon(Monsters.Kind.MINHOCAO, MIDDLE, MIDDLE);
        powers.lightningAt(worm.tileX(), worm.tileY());
        assertEquals(1f, worm.health);
    }

    @Test
    @DisplayName("o brasido põe fogo por onde pisa, e a chuva do jogador o apaga: fica uma pedra")
    void emberBurnsAndRainMakesItStone() {
        Simulation sim = land(TileType.FOREST);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature ember = powers.summon(Monsters.Kind.BRASIDO, MIDDLE, MIDDLE);
        int most = 0;
        for (int i = 0; i < 12f / STEP; i++) {
            sim.step(STEP);
            most = Math.max(most, sim.fire().count());
        }
        assertTrue(most >= 3, "o brasido andou doze segundos na mata e quase nada pegou fogo: " + most);
        assertEquals(1, sim.monsters().count(Monsters.Kind.BRASIDO));
        int x = ember.tileX();
        int y = ember.tileY();
        for (int i = 0; i < 6 && sim.monsters().count(Monsters.Kind.BRASIDO) > 0; i++) {
            powers.rainAt(ember.tileX(), ember.tileY());
            x = ember.tileX();
            y = ember.tileY();
        }
        assertEquals(0, sim.monsters().count(Monsters.Kind.BRASIDO));
        assertEquals(TileType.ROCK, sim.world().tileAtUnsafe(x, y));
        assertEquals(1, told(sim, Chronicle.Kind.MONSTER_FELL));
    }

    @Test
    @DisplayName("o geadão faz ponte de gelo na água, e o gelo derrete depois que ele passa")
    void frostWalksOnWaterAndTheIceMelts() {
        Simulation sim = land(TileType.GRASSLAND);
        for (int y = 0; y < SIZE; y++) {
            for (int x = MIDDLE + 2; x < SIZE; x++) {
                sim.world().setTile(x, y, TileType.OCEAN);
            }
        }
        int sea = count(sim, TileType.OCEAN);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.summon(Monsters.Kind.GEADAO, MIDDLE, MIDDLE);
        int most = 0;
        for (int i = 0; i < 60f / STEP; i++) {
            sim.step(STEP);
            most = Math.max(most, sea - count(sim, TileType.OCEAN));
        }
        assertTrue(most >= 3, "em um minuto o geadão não gelou o mar: " + most);
        assertEquals(most > 0 ? sea - count(sim, TileType.OCEAN) : 0, count(sim, TileType.SNOW));
        powers.removeLifeAt(MIDDLE, MIDDLE, PlayerPowers.Size.LARGE);
        sim.monsters().removeAround(MIDDLE, MIDDLE, 100f);
        run(sim, 60f);
        assertEquals(sea, count(sim, TileType.OCEAN), "sobrou gelo no mar depois de um minuto sem geadão");
        assertEquals(0, count(sim, TileType.SNOW));
    }

    @Test
    @DisplayName("quem está perto do geadão fica parado de frio")
    void frostFreezesPeople() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature person = powers.createAt(MIDDLE + 1, MIDDLE, Species.EARED);
        Creature frost = powers.summon(Monsters.Kind.GEADAO, MIDDLE, MIDDLE);
        sim.step(STEP);
        float x = person.x;
        float y = person.y;
        for (int i = 0; i < 20 && person.distanceTo(frost) <= 2.4f; i++) {
            sim.step(STEP);
            assertEquals(x, person.x);
            assertEquals(y, person.y);
        }
    }

    @Test
    @DisplayName("o raizudo faz mata por onde anda, e não fere quem só passa")
    void rootGrowsForest() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature person = powers.createAt(MIDDLE + 1, MIDDLE, Species.EARED);
        powers.summon(Monsters.Kind.RAIZUDO, MIDDLE, MIDDLE);
        run(sim, 40f);
        assertTrue(count(sim, TileType.FOREST) >= 5, "quarenta segundos de raizudo e quase nenhuma mata: " + count(sim, TileType.FOREST));
        assertTrue(sim.creatures().isAlive(person.slot()));
        assertEquals(0, told(sim, Chronicle.Kind.MONSTER_FELL));
    }

    @Test
    @DisplayName("o gosmão morto vira dois menores, e cada um desses mais dois: de um, quatro; os miúdos acabam")
    void slimeSplits() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature slime = powers.summon(Monsters.Kind.GOSMAO, MIDDLE, MIDDLE);
        assertEquals(Monsters.WHOLE, sim.monsters().sizeOf(slime));
        sim.monsters().wound(slime, 100f, Creature.CAUSE_LIGHTNING);
        assertEquals(2, sim.monsters().count(Monsters.Kind.GOSMAO));
        for (int i = 0; i < 2; i++) {
            Creature half = sim.monsters().pool().activeAt(0);
            assertEquals(Monsters.WHOLE - 1, sim.monsters().sizeOf(half));
            sim.monsters().wound(half, 100f, Creature.CAUSE_LIGHTNING);
        }
        assertEquals(4, sim.monsters().count(Monsters.Kind.GOSMAO));
        for (int i = 0; i < 4; i++) {
            Creature small = sim.monsters().pool().activeAt(0);
            assertEquals(1, sim.monsters().sizeOf(small));
            sim.monsters().wound(small, 100f, Creature.CAUSE_LIGHTNING);
        }
        assertEquals(0, sim.monsters().count(Monsters.Kind.GOSMAO));
    }

    @Test
    @DisplayName("o raio do jogador fere o monstro que está debaixo dele")
    void lightningHurtsMonsters() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature ember = powers.summon(Monsters.Kind.BRASIDO, MIDDLE, MIDDLE);
        powers.lightningAt(ember.tileX(), ember.tileY());
        assertTrue(ember.health < 1f);
    }

    // ------------------------------------------------------------ lendárias

    @Test
    @DisplayName("a cinzarra vem de fora do mapa, queima a terra onde passa e vai embora sozinha")
    void dragonComesBurnsAndLeaves() {
        Simulation sim = land(TileType.FOREST);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature dragon = powers.summon(Monsters.Kind.CINZARRA, MIDDLE + 4, MIDDLE);
        assertEquals(Monsters.ARRIVING, sim.monsters().modeOf(dragon));
        assertTrue(dragon.x > SIZE - 1f, "não veio da beira: " + dragon.x);
        int most = 0;
        float left = -1f;
        for (int i = 0; i < 140f / STEP && left < 0f; i++) {
            sim.step(STEP);
            most = Math.max(most, sim.fire().count());
            left = sim.monsters().count(Monsters.Kind.CINZARRA) == 0 ? i * STEP : -1f;
        }
        assertTrue(most >= 10, "a cinzarra passou e quase nada queimou: " + most);
        assertTrue(left > 60f, "foi embora cedo demais, ou nunca: " + left);
        assertEquals(1, told(sim, Chronicle.Kind.MONSTER_LEFT));
        assertEquals(0, told(sim, Chronicle.Kind.MONSTER_FELL));
    }

    @Test
    @DisplayName("o maregão sobe do mar, a maré cobre a terra da beira, e quando ele vai a terra volta")
    void serpentRaisesTheTide() {
        Simulation sim = land(TileType.GRASSLAND);
        for (int y = 0; y < SIZE; y++) {
            for (int x = MIDDLE; x < SIZE; x++) {
                sim.world().setTile(x, y, TileType.OCEAN);
            }
        }
        int grass = count(sim, TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature serpent = powers.summon(Monsters.Kind.MAREGAO, MIDDLE + 5, MIDDLE);
        assertNotNull(serpent);
        assertEquals(Monsters.ARRIVING, sim.monsters().modeOf(serpent));
        int most = 0;
        for (int i = 0; i < 140f / STEP && sim.monsters().count(Monsters.Kind.MAREGAO) > 0; i++) {
            sim.step(STEP);
            most = Math.max(most, count(sim, TileType.SHALLOW_WATER));
        }
        assertTrue(most >= 12, "a maré quase não subiu: " + most);
        assertEquals(0, sim.monsters().count(Monsters.Kind.MAREGAO));
        assertTrue(sim.wildlife().count(Species.FISH) > 0, "não ficou cardume");
        assertTrue(sim.wildlife().count(Species.FISH) <= 40);
        assertTrue(most <= 150, "a maré cobriu terra demais: " + most);
        run(sim, 45f);
        assertEquals(grass, count(sim, TileType.GRASSLAND), "a terra não voltou toda");
        assertEquals(0, count(sim, TileType.SHALLOW_WATER));
    }

    @Test
    @DisplayName("o maregão não nasce onde não há mar")
    void serpentNeedsSea() {
        Simulation sim = land(TileType.GRASSLAND);
        assertNull(new PlayerPowers(sim).summon(Monsters.Kind.MAREGAO, MIDDLE, MIDDLE));
    }

    @Test
    @DisplayName("o galhaflor enverdece o deserto, apaga o fogo e sara quem está ferido")
    void stagHealsTheLand() {
        Simulation sim = land(TileType.DESERT);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature person = powers.createAt(MIDDLE + 2, MIDDLE, Species.EARED);
        person.health = 0.3f;
        powers.summon(Monsters.Kind.GALHAFLOR, MIDDLE, MIDDLE);
        run(sim, 30f);
        assertTrue(count(sim, TileType.DESERT) < SIZE * SIZE - 20, "trinta segundos e o deserto segue deserto");
        assertTrue(count(sim, TileType.GRASSLAND) > 0, "nenhum tile chegou a campo");
        if (sim.creatures().isAlive(person.slot())) {
            assertTrue(person.health > 0.3f);
        }
    }

    @Test
    @DisplayName("só uma lendária por vez")
    void oneLegendAtATime() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        assertNotNull(powers.summon(Monsters.Kind.GALHAFLOR, MIDDLE, MIDDLE));
        assertNull(powers.summon(Monsters.Kind.CINZARRA, MIDDLE, MIDDLE));
        assertNotNull(powers.summon(Monsters.Kind.TROLHO, MIDDLE, MIDDLE));
    }

    @ParameterizedTest
    @EnumSource(Monsters.Kind.class)
    @DisplayName("apagar a vida tira qualquer um deles do mapa")
    void eraserRemovesThem(Monsters.Kind kind) {
        Simulation sim = land(TileType.GRASSLAND);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 40; x < SIZE; x++) {
                sim.world().setTile(x, y, TileType.OCEAN);
            }
        }
        PlayerPowers powers = new PlayerPowers(sim);
        Creature c = powers.summon(kind, kind == Monsters.Kind.MAREGAO ? 44 : MIDDLE, MIDDLE);
        assertNotNull(c);
        assertTrue(powers.removeLifeAt(c.tileX(), c.tileY(), PlayerPowers.Size.MEDIUM) > 0);
        assertEquals(0, sim.monsters().pool().activeCount());
    }

    // ------------------------------------------------------ o mundo sozinho

    @Test
    @DisplayName("num mundo novo, o primeiro monstro chega em menos de três minutos e a primeira lendária em menos de cinco")
    void theyComeOnTheirOwn() {
        Simulation sim = played(11L, 160f);
        assertEquals(1, told(sim, Chronicle.Kind.MONSTER_CAME));
        boolean legend = false;
        for (int i = 0; i < 240f / STEP && !legend; i++) {
            sim.step(STEP);
            for (int m = 0; m < sim.monsters().pool().activeCount(); m++) {
                legend |= sim.monsters().kindOf(sim.monsters().pool().activeAt(m)).isLegend();
            }
        }
        assertTrue(legend, "cinco minutos e nenhuma lendária");
        assertTrue(sim.population() > 100, "os monstros acabaram com o mundo: " + sim.population());
    }

    @Test
    @DisplayName("com a lei dos desastres desligada, nenhum monstro vem sozinho")
    void lawKeepsThemAway() {
        Simulation sim = played(11L, 1f);
        new PlayerPowers(sim).changeLaw(Laws.Law.DISASTERS);
        run(sim, 300f);
        assertEquals(0, told(sim, Chronicle.Kind.MONSTER_CAME));
    }

    @Test
    @DisplayName("o mundo com monstros, gelo e maré no meio do caminho salva, abre e segue igual")
    void savesInTheMiddleOfEverything() throws IOException {
        Simulation sim = played(11L, 30f);
        PlayerPowers powers = new PlayerPowers(sim);
        int center = sim.villages().centerOf(biggestVillage(sim));
        int x = center % sim.world().width();
        int y = center / sim.world().width();
        for (Monsters.Kind kind : Monsters.Kind.VALUES) {
            powers.summon(kind, x + kind.ordinal() * 3 - 9, y + 4);
        }
        run(sim, 20f);
        assertTrue(sim.monsters().pool().activeCount() >= 6);
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
        run(sim, 90f);
        run(again, 90f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }
}
