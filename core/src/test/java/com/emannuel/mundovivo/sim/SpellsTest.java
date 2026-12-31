package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** As bênçãos, as maldições, as invocações e as misturas. */
class SpellsTest {

    private static final float STEP = 0.05f;
    private static final int SIZE = 48;
    private static final int MIDDLE = 24;
    /** Longe do meio: o que acontece lá não chega aqui. */
    private static final int FAR = 6;

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            sim.step(STEP);
        }
    }

    /** Um mundo vazio, sem desastre nem monstro por conta própria. À esquerda de {@code shore} é mar. */
    private static Simulation world(TileType land, int shore) {
        World world = new World(SIZE, SIZE, 5L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % SIZE, i / SIZE, i % SIZE < shore ? TileType.OCEAN : land);
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 60;
        Simulation sim = Calm.of(new Simulation(world, config));
        new PlayerPowers(sim).changeLaw(Laws.Law.DISASTERS);
        return sim;
    }

    private static Simulation land(TileType type) {
        return world(type, 0);
    }

    private static Simulation village(long seed) {
        Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
        new PlayerPowers(sim).changeLaw(Laws.Law.DISASTERS);
        run(sim, 100f);
        return sim;
    }

    private static int biggestVillage(Simulation sim) {
        int best = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            best = sim.villages().housesOf(v) > sim.villages().housesOf(best) ? v : best;
        }
        return best;
    }

    private static int levels(Simulation sim) {
        int sum = 0;
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            sum += sim.villages().villageAt(tile) != Villages.NONE ? sim.villages().levelOf(tile) : 0;
        }
        return sum;
    }

    private static int count(Simulation sim, TileType type) {
        int n = 0;
        for (int i = 0; i < sim.world().tileCount(); i++) {
            n += sim.world().tileAtUnsafe(i % SIZE, i / SIZE) == type ? 1 : 0;
        }
        return n;
    }

    private static int tile(int x, int y) {
        return y * SIZE + x;
    }

    private static int zones(Simulation sim, int kind) {
        int n = 0;
        for (int i = 0; i < Spells.CAPACITY; i++) {
            n += sim.spells().isActive(i) && sim.spells().kindOf(i) == kind ? 1 : 0;
        }
        return n;
    }

    private static boolean told(Simulation sim, Spells.Mix mix) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            Chronicle.Entry e = sim.chronicle().history(i);
            if (e.kind == Chronicle.Kind.MIX && e.amount == mix.ordinal()) {
                return true;
            }
        }
        return false;
    }

    private static void assertMixed(Simulation sim, Spells.Mix mix) {
        assertEquals(mix, sim.spells().lastMix());
        assertTrue(sim.spells().mixes() > 0);
        assertTrue(told(sim, mix), "a crônica não contou a mistura " + mix);
    }

    // --------------------------------------------------------------- bênçãos

    @Test
    @DisplayName("fartura: a comida comida volta inteira onde ela pega, e só ali")
    void plentyFillsTheFood() {
        Simulation sim = land(TileType.GRASSLAND);
        sim.foodMap().consume(tile(MIDDLE, MIDDLE), Float.MAX_VALUE);
        sim.foodMap().consume(tile(FAR, FAR), Float.MAX_VALUE);
        assertTrue(new PlayerPowers(sim).cast(Spells.Kind.FARTURA, MIDDLE, MIDDLE) > 0);
        assertEquals(sim.foodMap().capacityAt(tile(MIDDLE, MIDDLE)), sim.foodMap().amountAt(tile(MIDDLE, MIDDLE)));
        assertEquals(0f, sim.foodMap().amountAt(tile(FAR, FAR)));
    }

    @Test
    @DisplayName("berço: o ferido e faminto fica são e farto, e o adulto, pronto para ter filho")
    void cradleHeals() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature near = powers.createAt(MIDDLE, MIDDLE, Species.EARED);
        Creature far = powers.createAt(FAR, FAR, Species.EARED);
        near.health = far.health = 0.3f;
        near.hunger = far.hunger = 0.9f;
        near.reproductionCooldown = far.reproductionCooldown = 50f;
        assertEquals(1, powers.cast(Spells.Kind.BERCO, MIDDLE, MIDDLE));
        assertEquals(1f, near.health);
        assertTrue(near.hunger < 0.1f);
        assertEquals(near.isAdult(sim.config()) ? 0f : 50f, near.reproductionCooldown);
        assertEquals(0.3f, far.health);
    }

    @Test
    @DisplayName("escudo: enquanto dura, o fogo não pega ali; fora dele pega, e depois dele também")
    void shieldKeepsFireOut() {
        Simulation sim = land(TileType.FOREST);
        PlayerPowers powers = new PlayerPowers(sim);
        assertEquals(1, powers.cast(Spells.Kind.ESCUDO, MIDDLE, MIDDLE));
        assertTrue(sim.spells().shields(tile(MIDDLE, MIDDLE)));
        assertFalse(sim.spells().shields(tile(FAR, FAR)));
        assertFalse(powers.igniteAt(MIDDLE, MIDDLE));
        assertTrue(powers.igniteAt(FAR, FAR));
        sim.fire().water(tile(FAR, FAR));
        run(sim, Spells.Kind.ESCUDO.seconds + 1f);
        assertFalse(sim.spells().shields(tile(MIDDLE, MIDDLE)));
        assertTrue(powers.igniteAt(MIDDLE, MIDDLE));
    }

    @Test
    @DisplayName("escudo: o granizo fere quem está fora dele e não quem está dentro")
    void shieldKeepsHailOut() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature in = powers.createAt(MIDDLE, MIDDLE, Species.EARED);
        powers.cast(Spells.Kind.ESCUDO, MIDDLE, MIDDLE);
        powers.cast(Spells.Kind.SONO, MIDDLE, MIDDLE); // para ninguém sair do lugar
        powers.cast(Spells.Kind.GRANIZO, MIDDLE, MIDDLE);
        Creature out = powers.createAt(FAR, FAR, Species.EARED);
        powers.cast(Spells.Kind.SONO, FAR, FAR);
        powers.cast(Spells.Kind.GRANIZO, FAR, FAR);
        run(sim, 6f);
        assertEquals(1f, in.health);
        assertTrue(out.health < 1f, "o granizo não feriu quem estava sem escudo");
    }

    @Test
    @DisplayName("primavera: a neve vira campo, a areia vira savana, e longe dali nada muda")
    void springThaws() {
        Simulation snow = land(TileType.SNOW);
        new PlayerPowers(snow).cast(Spells.Kind.PRIMAVERA, MIDDLE, MIDDLE);
        assertEquals(TileType.GRASSLAND, snow.world().tileAt(MIDDLE, MIDDLE));
        assertEquals(TileType.SNOW, snow.world().tileAt(FAR, FAR));
        Simulation sand = land(TileType.DESERT);
        new PlayerPowers(sand).cast(Spells.Kind.PRIMAVERA, MIDDLE, MIDDLE);
        assertEquals(TileType.SAVANNA, sand.world().tileAt(MIDDLE + 2, MIDDLE));
    }

    @Test
    @DisplayName("vigor: quem está nele anda mais depressa, e só enquanto dura")
    void vigourQuickens() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature near = powers.createAt(MIDDLE, MIDDLE, Species.EARED);
        Creature far = powers.createAt(FAR, FAR, Species.EARED);
        powers.cast(Spells.Kind.VIGOR, MIDDLE, MIDDLE);
        assertEquals(1.5f, sim.spells().paceOf(near));
        assertEquals(1f, sim.spells().paceOf(far));
        near.x = MIDDLE + 0.5f;
        near.y = MIDDLE + 0.5f;
        run(sim, Spells.Kind.VIGOR.seconds + 1f);
        near.x = MIDDLE + 0.5f;
        near.y = MIDDLE + 0.5f;
        assertEquals(1f, sim.spells().paceOf(near));
    }

    @Test
    @DisplayName("mutirão: as casas da vila sobem um degrau; num lugar sem casa, nada")
    void joinedWorkRaisesHouses() {
        Simulation sim = village(7L);
        int v = biggestVillage(sim);
        int center = sim.villages().centerOf(v);
        int before = levels(sim);
        int raised = new PlayerPowers(sim).cast(Spells.Kind.MUTIRAO, center % sim.world().width(), center / sim.world().width());
        assertTrue(raised > 0, "nenhuma casa subiu");
        assertEquals(before + raised, levels(sim));
        assertEquals(0, new PlayerPowers(land(TileType.GRASSLAND)).cast(Spells.Kind.MUTIRAO, MIDDLE, MIDDLE));
    }

    // -------------------------------------------------------------- maldições

    @Test
    @DisplayName("peste: quem fica nela morre dela, e a crônica diz que foi maldição; longe, ninguém adoece")
    void plagueKills() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature near = powers.createAt(MIDDLE, MIDDLE, Species.EARED);
        Creature far = powers.createAt(FAR, FAR, Species.EARED);
        long id = near.id;
        powers.cast(Spells.Kind.SONO, MIDDLE, MIDDLE);
        powers.cast(Spells.Kind.PESTE, MIDDLE, MIDDLE);
        run(sim, 25f);
        powers.cast(Spells.Kind.SONO, MIDDLE, MIDDLE);
        run(sim, 25f);
        assertEquals(1f, far.health);
        boolean died = false;
        for (int i = 0; i < sim.chronicle().lifeCount(); i++) {
            Chronicle.Entry e = sim.chronicle().life(i);
            died |= e.kind == Chronicle.Kind.DEATH && e.cause == Chronicle.Cause.CURSE && e.person == id;
        }
        assertTrue(died, "ninguém morreu de peste");
    }

    @Test
    @DisplayName("seca: o campo vira savana e a comida some")
    void droughtDries() {
        Simulation sim = land(TileType.GRASSLAND);
        new PlayerPowers(sim).cast(Spells.Kind.SECA, MIDDLE, MIDDLE);
        assertEquals(TileType.SAVANNA, sim.world().tileAt(MIDDLE, MIDDLE));
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(FAR, FAR));
        run(sim, 5f);
        assertEquals(0f, sim.foodMap().amountAt(tile(MIDDLE, MIDDLE)));
        assertTrue(sim.foodMap().amountAt(tile(FAR, FAR)) > 0f);
    }

    @Test
    @DisplayName("gafanhotos: comem a comida por onde andam, e andam")
    void locustsEat() {
        Simulation sim = land(TileType.GRASSLAND);
        float before = sim.foodMap().totalFood();
        new PlayerPowers(sim).cast(Spells.Kind.GAFANHOTOS, MIDDLE, MIDDLE);
        Simulation same = land(TileType.GRASSLAND);
        run(sim, 20f);
        run(same, 20f);
        assertTrue(sim.foodMap().totalFood() < same.foodMap().totalFood() - 20f,
                "os gafanhotos não comeram: " + before + " -> " + sim.foodMap().totalFood());
        int slot = -1;
        for (int i = 0; i < Spells.CAPACITY; i++) {
            slot = sim.spells().isActive(i) ? i : slot;
        }
        assertTrue(slot >= 0);
        assertTrue(sim.spells().xOf(slot) != MIDDLE + 0.5f || sim.spells().yOf(slot) != MIDDLE + 0.5f, "a nuvem não saiu do lugar");
    }

    @Test
    @DisplayName("sono: quem está nele não sai do lugar; quando acaba, anda")
    void sleepHolds() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature c = powers.createAt(MIDDLE, MIDDLE, Species.EARED);
        c.hunger = 0.4f;
        float x = c.x;
        float y = c.y;
        powers.cast(Spells.Kind.SONO, MIDDLE, MIDDLE);
        run(sim, 20f);
        assertTrue(sim.spells().sleeps(c));
        assertEquals(x, c.x);
        assertEquals(y, c.y);
        run(sim, 11f);
        assertFalse(sim.spells().sleeps(c));
        // Pode ser noite quando o sono acaba: aí dorme por conta própria até de manhã.
        for (int i = 0; i < 60f / STEP && c.x == x && c.y == y; i++) {
            sim.step(STEP);
        }
        assertTrue(c.x != x || c.y != y, "acordou e não andou");
    }

    @Test
    @DisplayName("nevasca: neve funda em terra, e o fogo que havia se apaga")
    void blizzardSnows() {
        Simulation sim = land(TileType.FOREST);
        PlayerPowers powers = new PlayerPowers(sim);
        assertTrue(powers.igniteAt(MIDDLE, MIDDLE));
        powers.cast(Spells.Kind.NEVASCA, MIDDLE, MIDDLE);
        run(sim, 20f);
        assertEquals(0, sim.fire().count());
        int deep = 0;
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                deep += sim.climate().isDeepSnow(tile(MIDDLE + dx, MIDDLE + dy)) ? 1 : 0;
            }
        }
        assertTrue(deep > 30, "pouca neve: " + deep);
        assertFalse(sim.climate().isDeepSnow(tile(FAR, FAR)));
    }

    // ------------------------------------------------------------- invocações

    @Test
    @DisplayName("sentinela: vai até o monstro e o fere; sem ela, o monstro segue inteiro")
    void sentinelFightsMonsters() {
        Simulation sim = land(TileType.GRASSLAND);
        Creature slime = sim.monsters().summon(Monsters.Kind.RAIZUDO, MIDDLE + 6, MIDDLE, true);
        assertNotNull(slime);
        assertTrue(new PlayerPowers(sim).call(Summons.Kind.SENTINELA, MIDDLE, MIDDLE));
        run(sim, 25f);
        assertTrue(slime.health < 1f || sim.monsters().pool().activeCount() == 0, "a sentinela não bateu");
        Simulation alone = land(TileType.GRASSLAND);
        Creature other = alone.monsters().summon(Monsters.Kind.RAIZUDO, MIDDLE + 6, MIDDLE, true);
        run(alone, 25f);
        assertEquals(1f, other.health);
    }

    @Test
    @DisplayName("aguaceira: acha o fogo e o apaga; no mesmo mundo sem ela, a mata segue queimando")
    void cloudPutsFireOut() {
        Simulation with = land(TileType.FOREST);
        Simulation without = land(TileType.FOREST);
        for (Simulation sim : new Simulation[] {with, without}) {
            for (int tile = 0; tile < sim.world().tileCount(); tile++) {
                sim.flora().clear(tile);
                sim.flora().plant(tile, FloraMap.FULL); // mata fechada: o fogo não se apaga sozinho
            }
            assertTrue(new PlayerPowers(sim).igniteAt(MIDDLE + 5, MIDDLE));
        }
        assertTrue(new PlayerPowers(with).call(Summons.Kind.AGUACEIRA, MIDDLE, MIDDLE));
        run(with, 30f);
        run(without, 30f);
        assertTrue(without.fire().count() > 0, "o fogo de controle se apagou sozinho");
        assertTrue(with.fire().count() < without.fire().count(),
                "com a nuvem " + with.fire().count() + ", sem ela " + without.fire().count());
    }

    @Test
    @DisplayName("vagalumes: vão ao ferido e o curam")
    void lightsHeal() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature hurt = powers.createAt(MIDDLE + 6, MIDDLE, Species.EARED);
        hurt.health = 0.2f;
        powers.cast(Spells.Kind.SONO, MIDDLE + 6, MIDDLE);
        assertTrue(powers.call(Summons.Kind.VAGALUMES, MIDDLE, MIDDLE));
        run(sim, 12f);
        assertEquals(1f, hurt.health);
    }

    @Test
    @DisplayName("baleião: só vem no mar, e traz peixe")
    void whaleBringsFish() {
        Simulation sim = world(TileType.GRASSLAND, 30);
        PlayerPowers powers = new PlayerPowers(sim);
        assertFalse(powers.call(Summons.Kind.BALEIAO, 40, MIDDLE));
        assertTrue(powers.call(Summons.Kind.BALEIAO, 12, MIDDLE));
        run(sim, 40f);
        assertTrue(sim.wildlife().count(Species.FISH) >= 3, "peixes: " + sim.wildlife().count(Species.FISH));
        int whale = sim.summons().nearest(12, MIDDLE, 40f);
        assertTrue(whale >= 0);
        assertTrue(sim.world().tileAt((int) sim.summons().xOf(whale), (int) sim.summons().yOf(whale)).isWater());
    }

    @Test
    @DisplayName("obreiro: vai de casa em casa e as deixa melhores; depois vai embora")
    void builderRaisesHouses() {
        Simulation with = village(7L);
        Simulation without = village(7L);
        int center = with.villages().centerOf(biggestVillage(with));
        boolean came = false;
        for (int dx = 0; dx > -6 && !came; dx--) {
            came = new PlayerPowers(with).call(Summons.Kind.OBREIRO, center % with.world().width() + dx, center / with.world().width());
        }
        assertTrue(came, "o obreiro não achou onde pisar");
        run(with, 60f);
        run(without, 60f);
        assertTrue(with.summons().acts() >= 2, "o obreiro melhorou " + with.summons().acts() + " casas");
        assertTrue(levels(with) > levels(without), "com ele " + levels(with) + ", sem ele " + levels(without));
        run(with, Summons.Kind.OBREIRO.seconds);
        assertEquals(0, with.summons().count(Summons.Kind.OBREIRO));
    }

    @Test
    @DisplayName("abelhão: por onde voa a comida volta")
    void beeBringsFoodBack() {
        Simulation sim = land(TileType.GRASSLAND);
        Simulation same = land(TileType.GRASSLAND);
        for (Simulation s : new Simulation[] {sim, same}) {
            new PlayerPowers(s).cast(Spells.Kind.SECA, MIDDLE, MIDDLE);
            run(s, Spells.Kind.SECA.seconds + 1f);
        }
        float before = sim.foodMap().totalFood();
        assertTrue(new PlayerPowers(sim).call(Summons.Kind.ABELHAO, MIDDLE, MIDDLE));
        run(sim, 30f);
        run(same, 30f);
        assertTrue(sim.foodMap().totalFood() > same.foodMap().totalFood() + 5f,
                "com ele " + sim.foodMap().totalFood() + ", sem ele " + same.foodMap().totalFood() + ", antes " + before);
    }

    @ParameterizedTest
    @EnumSource(Summons.Kind.class)
    @DisplayName("a borracha tira o invocado, e todo invocado vai embora sozinho")
    void summonsLeave(Summons.Kind kind) {
        Simulation sim = world(TileType.GRASSLAND, 20);
        PlayerPowers powers = new PlayerPowers(sim);
        int x = kind == Summons.Kind.BALEIAO ? 8 : 34;
        assertTrue(powers.call(kind, x, MIDDLE));
        assertTrue(powers.call(kind, x, MIDDLE + 12));
        assertEquals(1, powers.removeLifeAt(x, MIDDLE, PlayerPowers.Size.MEDIUM));
        assertEquals(1, sim.summons().count(kind));
        run(sim, kind.seconds + 1f);
        assertEquals(0, sim.summons().count(kind));
    }

    // --------------------------------------------------------------- misturas

    @Test
    @DisplayName("mistura 1, névoa: chuva no fogo levanta névoa, e nela nada pega fogo enquanto dura")
    void rainOnFireMakesFog() {
        Simulation sim = land(TileType.FOREST);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.rainAt(FAR, FAR);
        assertEquals(0, sim.spells().mixes());
        assertTrue(powers.igniteAt(MIDDLE, MIDDLE));
        powers.rainAt(MIDDLE, MIDDLE);
        assertMixed(sim, Spells.Mix.NEVOA);
        assertEquals(1, zones(sim, Spells.FOG));
        assertFalse(powers.igniteAt(MIDDLE + 6, MIDDLE), "pegou fogo dentro da névoa");
        run(sim, Spells.FOG_SECONDS + 1f);
        assertEquals(0, zones(sim, Spells.FOG));
        assertTrue(powers.igniteAt(MIDDLE + 6, MIDDLE));
    }

    @Test
    @DisplayName("mistura 2, minério de raio: o raio na areia deixa minério; no capim, não")
    void lightningOnSandLeavesOre() {
        Simulation sand = land(TileType.BEACH);
        new PlayerPowers(sand).lightningAt(MIDDLE, MIDDLE);
        assertEquals(FloraMap.Kind.ORE, sand.flora().kindAt(tile(MIDDLE, MIDDLE)));
        assertMixed(sand, Spells.Mix.MINERIO);
        Simulation grass = land(TileType.GRASSLAND);
        new PlayerPowers(grass).lightningAt(MIDDLE, MIDDLE);
        assertEquals(0, grass.spells().mixes());
    }

    @Test
    @DisplayName("mistura 3, tromba d'água: tornado no mar faz chover peixe, e o faminto da praia come")
    void tornadoOnSeaRainsFish() {
        Simulation sim = world(TileType.GRASSLAND, 24);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature hungry = powers.createAt(26, MIDDLE, Species.EARED);
        hungry.hunger = 0.9f;
        powers.cast(Spells.Kind.SONO, 26, MIDDLE);
        assertTrue(powers.unleash(Forces.Kind.TORNADO, 21, MIDDLE));
        run(sim, 1.5f);
        assertMixed(sim, Spells.Mix.TROMBA);
        assertTrue(hungry.hunger < 0.2f, "fome: " + hungry.hunger);
    }

    @Test
    @DisplayName("mistura 4, redemoinho de fogo: o tornado que passa no fogo leva o fogo consigo")
    void tornadoOnFireCarriesIt() {
        Simulation sim = land(TileType.FOREST);
        PlayerPowers powers = new PlayerPowers(sim);
        assertTrue(powers.igniteAt(MIDDLE, MIDDLE));
        assertTrue(powers.unleash(Forces.Kind.TORNADO, MIDDLE, MIDDLE));
        run(sim, 1.5f);
        assertMixed(sim, Spells.Mix.REDEMOINHO);
        boolean whirls = false;
        for (int f = 0; f < Forces.CAPACITY; f++) {
            whirls |= sim.forces().isActive(f) && sim.spells().whirls(f);
        }
        assertTrue(whirls);
    }

    @Test
    @DisplayName("mistura 5, onda: o meteoro no mar cobre a beira, e a terra volta depois")
    void meteorOnSeaMakesAWave() {
        Simulation sim = world(TileType.GRASSLAND, 24);
        int land = count(sim, TileType.GRASSLAND);
        assertTrue(new PlayerPowers(sim).unleash(Forces.Kind.METEOR, 20, MIDDLE));
        run(sim, Forces.FALL_SECONDS + 1.5f);
        assertMixed(sim, Spells.Mix.ONDA);
        int flooded = count(sim, TileType.SHALLOW_WATER);
        assertTrue(flooded >= 8, "a onda cobriu " + flooded);
        run(sim, 60f);
        assertEquals(0, count(sim, TileType.SHALLOW_WATER));
        assertEquals(land, count(sim, TileType.GRASSLAND));
    }

    @Test
    @DisplayName("mistura 6, ponte de gelo: a nevasca gela o mar, dá para pisar, e depois ele volta a ser mar")
    void blizzardOnSeaMakesIce() {
        Simulation sim = world(TileType.GRASSLAND, 24);
        int sea = count(sim, TileType.OCEAN);
        new PlayerPowers(sim).cast(Spells.Kind.NEVASCA, 22, MIDDLE);
        assertMixed(sim, Spells.Mix.PONTE_DE_GELO);
        assertEquals(TileType.SNOW, sim.world().tileAt(20, MIDDLE));
        assertTrue(sim.world().tileAt(20, MIDDLE).walkable());
        run(sim, Spells.Kind.NEVASCA.seconds + 120f);
        assertEquals(sea, count(sim, TileType.OCEAN));
    }

    @Test
    @DisplayName("mistura 7, imunidade: a chuva de cura acaba com a peste, e ali a peste não pega de novo")
    void healingRainEndsThePlague() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        assertEquals(1, powers.cast(Spells.Kind.PESTE, MIDDLE, MIDDLE));
        assertTrue(powers.unleash(Forces.Kind.HEALING_RAIN, MIDDLE, MIDDLE));
        run(sim, 1.5f);
        assertMixed(sim, Spells.Mix.IMUNIDADE);
        assertEquals(0, sim.spells().count(Spells.Kind.PESTE));
        assertEquals(1, zones(sim, Spells.IMMUNE));
        assertEquals(0, powers.cast(Spells.Kind.PESTE, MIDDLE, MIDDLE));
        assertEquals(1, powers.cast(Spells.Kind.PESTE, FAR, FAR));
    }

    @Test
    @DisplayName("mistura 8, assado: fogo nos gafanhotos acaba com eles e mata a fome de quem está perto")
    void fireRoastsTheLocusts() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature hungry = powers.createAt(MIDDLE + 3, MIDDLE, Species.EARED);
        hungry.hunger = 0.9f;
        powers.cast(Spells.Kind.GAFANHOTOS, MIDDLE, MIDDLE);
        powers.igniteAt(MIDDLE, MIDDLE);
        assertMixed(sim, Spells.Mix.ASSADO);
        assertEquals(0, sim.spells().count(Spells.Kind.GAFANHOTOS));
        assertTrue(hungry.hunger <= 0.1f);
    }

    @Test
    @DisplayName("mistura 9, pedreira: o raio no trolho de pedra o parte, e fica pedra e minério no lugar")
    void lightningBreaksTheStoneTrolho() {
        Simulation sim = land(TileType.GRASSLAND);
        Creature trolho = sim.monsters().summon(Monsters.Kind.TROLHO, MIDDLE, MIDDLE, false);
        run(sim, 5f);
        assertEquals(Monsters.HIDDEN, sim.monsters().modeOf(trolho));
        new PlayerPowers(sim).lightningAt(MIDDLE, MIDDLE);
        assertMixed(sim, Spells.Mix.PEDREIRA);
        assertEquals(0, sim.monsters().count(Monsters.Kind.TROLHO));
        int stones = 0;
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                FloraMap.Kind kind = sim.flora().kindAt(tile(MIDDLE + dx, MIDDLE + dy));
                stones += kind == FloraMap.Kind.ROCK || kind == FloraMap.Kind.ORE ? 1 : 0;
            }
        }
        assertTrue(stones >= 5, "pedras: " + stones);
    }

    @Test
    @DisplayName("mistura 10, bosque: a primavera na cinza devolve a mata adulta")
    void springOnAshBringsTheGrove() {
        Simulation sim = land(TileType.GRASSLAND);
        for (int dx = -2; dx <= 2; dx++) {
            sim.fire().scorchGround(tile(MIDDLE + dx, MIDDLE));
        }
        new PlayerPowers(sim).cast(Spells.Kind.PRIMAVERA, MIDDLE, MIDDLE);
        assertMixed(sim, Spells.Mix.BOSQUE);
        for (int dx = -2; dx <= 2; dx++) {
            assertEquals(TileType.FOREST, sim.world().tileAt(MIDDLE + dx, MIDDLE));
            assertEquals(FloraMap.Kind.TREE, sim.flora().kindAt(tile(MIDDLE + dx, MIDDLE)));
            assertEquals(FloraMap.FULL, sim.flora().growthAt(tile(MIDDLE + dx, MIDDLE)));
            assertEquals(0, sim.fire().ashAt(tile(MIDDLE + dx, MIDDLE)));
        }
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(MIDDLE, MIDDLE + 3));
    }

    // ------------------------------------------------------------------ o save

    @Test
    @DisplayName("o que está solto e quem foi chamado vão no save e seguem iguais depois de abrir")
    void spellsAndSummonsAreSaved() throws IOException {
        Simulation sim = village(11L);
        PlayerPowers powers = new PlayerPowers(sim);
        int center = sim.villages().centerOf(biggestVillage(sim));
        int x = center % sim.world().width();
        int y = center / sim.world().width();
        powers.cast(Spells.Kind.ESCUDO, x, y);
        powers.cast(Spells.Kind.GAFANHOTOS, x + 5, y);
        powers.cast(Spells.Kind.PESTE, x - 4, y + 3);
        powers.cast(Spells.Kind.NEVASCA, x, y - 6);
        for (Summons.Kind kind : Summons.Kind.VALUES) {
            if (kind != Summons.Kind.BALEIAO) {
                assertTrue(powers.call(kind, x + 1, y + 1), kind + " não veio");
            }
        }
        powers.igniteAt(x + 8, y + 2);
        powers.rainAt(x + 8, y + 2);
        run(sim, 5f);
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
        assertEquals(1, again.spells().count(Spells.Kind.ESCUDO));
        assertEquals(1, again.summons().count(Summons.Kind.OBREIRO));
        run(sim, 30f);
        run(again, 30f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }
}
