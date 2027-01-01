package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.creature.Tool;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Territory;
import com.emannuel.mundovivo.sim.faction.Aid;
import com.emannuel.mundovivo.sim.faction.Treaties;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;
import java.util.zip.CRC32;

class WorldSaveTest {

    private static final float STEP = 1f / 60f;

    private static Simulation played(long seed, float seconds) {
        Simulation sim = new Simulation(
                WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig());
        run(sim, seconds);
        return sim;
    }

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            sim.step(STEP);
        }
    }

    private static Simulation reload(Simulation sim) throws IOException {
        return WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
    }

    @ParameterizedTest
    @ValueSource(longs = {12345L, 2026L, 7L})
    @DisplayName("o mundo recarregado conta a mesma história, bit a bit")
    void reloadedWorldContinuesTheSameHistory(long seed) throws IOException {
        // 200,5 s: no meio de um intervalo de território, com terra já
        // abandonada, mortes e
        // nascimentos reaproveitando slots do pool.
        Simulation original = played(seed, 200.5f);
        Simulation reloaded = reload(original);
        assertTrue(original.births() > 0, "sem nascimentos o teste não prova nada");

        run(original, 120f);
        run(reloaded, 120f);

        assertArrayEquals(WorldSave.toBytes(original), WorldSave.toBytes(reloaded));
    }

    @Test
    @DisplayName("a posse da terra, as vilas e os traços voltam iguais")
    void derivedStateComesBack() throws IOException {
        Simulation original = played(12345L, 200f);
        Simulation reloaded = reload(original);

        for (int i = 0; i < original.world().tileCount(); i++) {
            assertEquals(original.territory().ownerAt(i), reloaded.territory().ownerAt(i));
            assertEquals(original.villages().villageAt(i), reloaded.villages().villageAt(i));
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (original.villages().exists(v)) {
                assertEquals(original.villages().nameOf(v), reloaded.villages().nameOf(v));
                assertEquals(original.villages().residentsOf(v), reloaded.villages().residentsOf(v));
            }
        }
        for (int i = 0; i < original.population(); i++) {
            Creature a = original.creatures().activeAt(i);
            Creature b = reloaded.creatures().activeAt(i);
            assertEquals(a.size, b.size);
            assertEquals(a.speedTilesPerSecond, b.speedTilesPerSecond);
            assertEquals(a.visionRadiusTiles, b.visionRadiusTiles);
            assertEquals(a.metabolicRate, b.metabolicRate);
            assertEquals(a.maxAgeSeconds, b.maxAgeSeconds);
        }
    }

    @ParameterizedTest
    @DisplayName("um mundo gravado pelo jogo antes de haver vilas ainda abre, e cada reino funda a sua")
    @ValueSource(ints = {1, 2})
    void savesOlderThanVillagesStillOpen(int version) throws IOException {
        Simulation world = opened("mundo-versao-" + version + ".save.gz");
        assertTrue(world.population() > 20);
        assertTrue(world.chronicle().startedAt() > 0f);
        for (int f = 0; f < world.factions().factionCount(); f++) {
            boolean alive = world.factions().memberCountOf(f) > 0;
            assertEquals(alive ? 1 : 0, world.villages().countOf(f), "vilas do reino " + f);
            assertEquals(alive, world.territory().tileCountOf(f) > 0, "terra do reino " + f);
        }
        run(world, 60f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de haver marchas abre em paz, e depois pode guerrear")
    void fifthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-5.save.gz");
        assertEquals(92, world.population());
        for (int m = 0; m < Wars.CAPACITY; m++) {
            assertEquals(Wars.NONE, world.wars().attackerOf(m));
        }
        run(world, 300f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de reinos nascerem de outros abre sem aliança, e segue")
    void sixthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-6.save.gz");
        assertTrue(world.population() > 20);
        assertTrue(world.chronicle().historyCount() > 0);
        for (int f = 0; f < world.factions().factionCount(); f++) {
            assertEquals(-1, world.relations().allyOf(f));
        }
        run(world, 300f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de haver bichos abre com a gente que tinha, e ganha mata e bichos")
    void seventhVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-7.save.gz");
        assertEquals(96, world.population());
        assertEquals(8, world.villages().countOf(0));
        assertTrue(world.flora().count(FloraMap.Kind.TREE) > 100);
        assertTrue(world.wildlife().count(Species.DEER) > 0);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(opened("mundo-versao-7.save.gz")));
        run(world, 300f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de haver fogo abre igual, sem nada queimando, e as mortes seguem certas")
    void ninthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-9.save.gz");
        assertEquals(69, world.population());
        assertEquals(127, world.wildlife().count(Species.DEER));
        assertEquals(0, world.fire().count());
        assertEquals(0L, world.deathsByFire());
        long byKingdom = 0;
        for (int f = 0; f < world.factions().factionCount(); f++) {
            byKingdom += world.chronicle().deathsOf(f);
        }
        assertEquals(world.deaths(), byKingdom, "a tabela de causas saiu do lugar");
        run(world, 120f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("salvar no instante em que o jogador cria um reino não muda o que vem depois")
    void aKingdomBornBetweenSecondsIsSaved() throws IOException {
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 20; // sobra terra sem ninguém por perto
        Simulation world = new Simulation(WorldGenerator.generate(WorldConfig.medium(7L)), config);
        run(world, 10.4f);
        int before = world.factions().factionCount();
        PlayerPowers powers = new PlayerPowers(world);
        for (int tile = 0; tile < world.world().tileCount() && world.factions().factionCount() == before; tile++) {
            int x = tile % world.world().width();
            int y = tile / world.world().width();
            if (world.territory().ownerAt(x, y) == Territory.UNCLAIMED) {
                powers.createAt(x, y, Species.EARED);
            }
        }
        assertEquals(before + 1, world.factions().factionCount(), "nenhum reino novo: o teste não prova nada");
        Simulation copy = reload(world);
        run(world, 3f);
        run(copy, 3f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(copy));
    }

    @Test
    @DisplayName("um mundo gravado antes de haver leis abre com todas ligadas, e a borracha volta ao chão de quando abriu")
    void thirteenthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-13.save.gz");
        assertEquals(143, world.population());
        assertEquals(92, world.wildlife().count(Species.DEER));
        for (Laws.Law law : Laws.Law.VALUES) {
            assertTrue(world.laws().isOn(law));
        }
        byte[] ground = world.world().rawTiles().clone();
        PlayerPowers powers = new PlayerPowers(world);
        powers.paintAt(40, 40, PlayerPowers.Brush.SAND, PlayerPowers.Size.HUGE);
        powers.eraseGroundAt(40, 40, PlayerPowers.Size.HUGE);
        assertArrayEquals(ground, world.world().rawTiles());
        run(world, 60f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("o resumo diz a semente, a idade e a gente sem abrir o mundo inteiro")
    void aSummaryIsReadWithoutLoading() throws IOException {
        Simulation world = new Simulation(WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
        run(world, 30f);
        byte[] start = java.util.Arrays.copyOf(WorldSave.toBytes(world), 64);
        WorldSave.Summary summary = WorldSave.peek(new java.io.ByteArrayInputStream(start));
        assertEquals(7L, summary.seed);
        assertEquals(world.elapsedSeconds(), summary.elapsedSeconds);
        assertEquals(world.population(), summary.population);
        assertThrows(IOException.class,
                () -> WorldSave.peek(new java.io.ByteArrayInputStream(new byte[] {1, 2, 3})));
    }

    @Test
    @DisplayName("um mundo gravado antes de a água ter dono abre: os rios correm, e os moinhos de vento ficam")
    void fifteenthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-15.save.gz");
        int wet = 0;
        int dry = 0;
        for (int tile = 0; tile < world.world().tileCount(); tile++) {
            wet += world.waters().isWet(tile) ? 1 : 0;
            dry += world.waters().isDry(tile) ? 1 : 0;
        }
        assertTrue(wet > 50, "só " + wet + " tiles de rio com água");
        assertEquals(0, dry, "um rio secou só de abrir o mundo");
        int mills = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            mills += world.villages().exists(v) && world.works().millOf(v) != Villages.NONE ? 1 : 0;
            assertEquals(Villages.NONE, world.works().waterMillOf(v));
            assertTrue(world.works().millOf(v) == Villages.NONE || world.works().isMillTurning(v));
        }
        assertTrue(mills > 0, "o mundo salvo não tem moinho");
        run(world, 120f);
        assertTrue(world.population() > 60, "só " + world.population() + " vivos dois minutos depois");
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes das viagens abre: a barragem continua, e ninguém está na estrada nem conta nada")
    void sixteenthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-16.save.gz");
        assertEquals(122, world.population());
        int dams = 0;
        for (int d = 0; d < Waters.CAPACITY; d++) {
            dams += world.waters().damInPlace(d) != Waters.NONE ? 1 : 0;
        }
        assertEquals(1, dams);
        assertEquals(0, world.journeys().travellers());
        assertEquals(0, world.trails().roads());
        assertEquals(0, world.tales().markCount());
        for (int v = 0; v < Villages.CAPACITY; v++) {
            assertEquals(Tales.NONE, world.tales().eventOf(v, 0));
        }
        run(world, 120f);
        assertTrue(world.population() > 60, "só " + world.population() + " vivos dois minutos depois");
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de cada povo ter o seu jeito abre: as casas ficam de quem mora nelas")
    void fourteenthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-14.save.gz");
        assertEquals(140, world.population());
        assertEquals(94, world.wildlife().count(Species.DEER));
        assertEquals(4, world.fire().count());
        assertEquals(0, world.arrows().count());
        assertTrue(world.laws().isOn(Laws.Law.WARINESS));
        for (int i = 0; i < world.population(); i++) {
            assertFalse(world.creatures().activeAt(i).hasIron());
        }
        for (int tile = 0; tile < world.world().tileCount(); tile++) {
            int v = world.villages().villageAt(tile);
            if (v != Villages.NONE) {
                assertEquals(world.villages().peopleOf(v), world.villages().builtBy(tile));
            }
        }
        run(world, 120f);
        assertTrue(world.population() > 60, "só " + world.population() + " vivos dois minutos depois");
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de haver lava abre, e aguenta um vulcão")
    void twelfthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-12.save.gz");
        assertEquals(143, world.population());
        assertEquals(92, world.wildlife().count(Species.DEER));
        assertEquals(5, world.fire().count());
        assertEquals(0, world.forces().lavaCount());
        int center = world.villages().centerOf(0);
        assertTrue(new PlayerPowers(world).unleash(
                Forces.Kind.VOLCANO, center % world.world().width(), center / world.world().width()));
        run(world, 60f);
        assertTrue(world.population() > 60, "só " + world.population() + " vivos um minuto depois");
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de haver clima abre com céu, e o mapa dele não ganha rio")
    void eleventhVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-11.save.gz");
        assertEquals(97, world.population());
        assertEquals(59, world.wildlife().count(Species.DEER));
        assertEquals(6, world.fire().count());
        int clouds = 0;
        for (int i = 0; i < Climate.MOST_CLOUDS; i++) {
            clouds += world.climate().hasCloud(i) ? 1 : 0;
        }
        assertTrue(clouds >= 3, "céu vazio");
        for (byte tile : world.world().rawTiles()) {
            assertTrue(tile != com.emannuel.mundovivo.sim.world.TileType.RIVER.ordinal());
        }
        run(world, 120f);
        assertTrue(world.population() > 40, "só " + world.population() + " vivos dois minutos depois");
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de haver reis abre, os pais voltam da crônica e a coroa logo tem dono")
    void tenthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-10.save.gz");
        assertEquals(103, world.population());
        assertEquals(86, world.wildlife().count(Species.DEER));
        assertEquals(5, world.fire().count());
        int withParents = 0;
        for (int i = 0; i < world.population(); i++) {
            withParents += world.creatures().activeAt(i).firstParent >= 0 ? 1 : 0;
        }
        assertTrue(withParents > 90, "só " + withParents + " sabem de quem nasceram");
        long byKingdom = 0;
        for (int f = 0; f < world.factions().factionCount(); f++) {
            byKingdom += world.chronicle().deathsOf(f);
            assertTrue(world.villages().countOf(f) == 0 || world.villages().capitalOf(f) != Villages.NONE);
        }
        assertEquals(world.deaths(), byKingdom, "a tabela de causas saiu do lugar");
        run(world, 2f);
        for (int f = 0; f < world.factions().factionCount(); f++) {
            assertEquals(world.factions().isExtinct(f), world.crowns().kingOf(f) < 0);
        }
        run(world, 118f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado antes de haver trabalho abre com as casas como eram, e a vila começa a trabalhar")
    void eighthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-8.save.gz");
        assertEquals(88, world.population());
        assertEquals(150, world.wildlife().count(Species.DEER));
        Villages villages = world.villages();
        for (int tile = 0; tile < world.world().tileCount(); tile++) {
            int v = villages.villageAt(tile);
            if (v != Villages.NONE) {
                assertEquals(villages.housesOf(v) >= 9 ? Villages.BIG_HOUSE
                        : villages.housesOf(v) >= 4 ? Villages.WOOD_HOUSE : Villages.TENT, villages.levelOf(tile));
            }
        }
        run(world, 120f);
        int stored = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            stored += world.works().stockOf(v, Works.Good.WOOD);
        }
        assertTrue(stored > 0, "ninguém trabalhou");
        run(world, 180f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(reload(world)));
    }

    @Test
    @DisplayName("um mundo gravado pelo jogo na versão 3, sem crônica, ainda abre, e ela começa dali")
    void thirdVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-3.save.gz");
        assertEquals(92, world.population());
        assertEquals(6, world.villages().countOf(0));
        assertEquals(0, world.chronicle().historyCount());
        assertEquals(world.elapsedSeconds(), world.chronicle().startedAt());
        run(world, 60f);
        assertTrue(world.chronicle().lifeCount() > 0);
    }

    @Test
    @DisplayName("um mundo gravado na versão 4 abre com a crônica que tinha, e segue escrevendo")
    void fourthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-4.save.gz");
        Chronicle chronicle = world.chronicle();
        assertEquals(92, world.population());
        assertEquals(0f, chronicle.startedAt());
        long births = 0;
        for (int f = 0; f < world.factions().factionCount(); f++) {
            births += chronicle.birthsOf(f);
        }
        assertEquals(world.births(), births);
        assertEquals(Chronicle.Kind.KINGDOM_FOUNDED, chronicle.history(chronicle.historyCount() - 1).kind);

        run(world, 300f);
        for (int i = 0; i < chronicle.historyCount(); i++) {
            Chronicle.Entry entry = chronicle.history(i);
            assertSame(entry, chronicle.find(entry.id));
        }
        Simulation again = reload(world);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("um mundo da versão 17 abre: quem tinha ferro o tem inteiro, e ninguém sabe o ofício ainda")
    void seventeenthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-17.save.gz");
        assertEquals(205, world.population());
        int iron = 0;
        for (int i = 0; i < world.population(); i++) {
            Creature c = world.creatures().activeAt(i);
            iron += c.hasIron() ? 1 : 0;
            assertEquals(c.hasIron() ? Tool.IRON.edge : 0f, c.edge);
            assertEquals(0f, c.craft);
        }
        assertEquals(18, iron);
        int forges = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            forges += world.villages().exists(v) && world.works().forgeOf(v) != Villages.NONE ? 1 : 0;
        }
        assertEquals(5, forges);
        Simulation again = reload(world);
        run(world, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("um mundo da versão 18 abre no meio de uma marcha: ela segue, e o aliado é chamado agora")
    void eighteenthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-18.save.gz");
        assertEquals(420, world.population());
        assertEquals(3, world.wars().attackerOf(0));
        assertEquals(Wars.NONE, world.wars().callerOf(0));
        assertEquals(Aid.Answer.NONE, world.wars().answerOf(0, true));
        Simulation again = reload(world);
        run(world, 6f);
        assertTrue(world.wars().answerOf(0, true) != Aid.Answer.NONE
                || world.wars().answerOf(0, false) != Aid.Answer.NONE, "ninguém foi chamado");
        run(world, 54f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("um mundo da versão 19 abre no meio de uma ajuda, sem tratado nenhum, e segue igual")
    void nineteenthVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-19.save.gz");
        assertEquals(488, world.population());
        assertTrue(world.wars().callerOf(1) != Wars.NONE);
        for (int t = 0; t < Treaties.CAPACITY; t++) {
            assertFalse(world.wars().treaties().exists(t));
        }
        Simulation again = reload(world);
        run(world, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("um mundo da versão 20, com dois povos e dois bichos, abre inteiro, segue igual e ganha os bichos novos")
    void twentiethVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-20.save.gz");
        assertEquals(511, world.population());
        assertEquals(142, world.wildlife().count(Species.DEER));
        assertEquals(40, world.wildlife().count(Species.WOLF));
        assertEquals(0, world.wildlife().count(Species.SHEEP));
        Simulation again = reload(world);
        run(world, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
        assertTrue(world.wildlife().count(Species.SHEEP) > 0, "nenhum bicho novo chegou");
    }

    @Test
    @DisplayName("um mundo da versão 21, de antes dos monstros, abre inteiro, segue igual e os monstros chegam")
    void twentyFirstVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-21.save.gz");
        assertEquals(416, world.population());
        assertEquals(44, world.wildlife().count(Species.SHEEP));
        assertEquals(0, world.monsters().pool().activeCount());
        Simulation again = reload(world);
        run(world, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
        run(world, 110f);
        assertTrue(world.monsters().arrivals() > 0, "nenhum monstro chegou ao mundo antigo");
    }

    @Test
    @DisplayName("um mundo da versão 22, de antes das bênçãos e das invocações, abre inteiro, segue igual e aceita os poderes novos")
    void twentySecondVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-22.save.gz");
        assertEquals(601, world.population());
        assertEquals(35, world.wildlife().count(Species.SHEEP));
        assertEquals(2, world.monsters().pool().activeCount());
        assertEquals(0, world.spells().count(Spells.Kind.ESCUDO));
        assertEquals(0, world.summons().count());
        Simulation again = reload(world);
        run(world, 30f);
        run(again, 30f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
        PlayerPowers powers = new PlayerPowers(world);
        Creature someone = world.creatures().activeAt(0);
        assertTrue(powers.cast(Spells.Kind.ESCUDO, someone.tileX(), someone.tileY()) > 0);
        assertTrue(powers.call(Summons.Kind.VAGALUMES, someone.tileX(), someone.tileY()));
        run(world, 5f);
        assertEquals(1, world.spells().count(Spells.Kind.ESCUDO));
        assertEquals(1, world.summons().count());
    }

    @Test
    @DisplayName("um mundo da versão 23, de antes dos barcos, das muralhas e das festas, abre inteiro, segue igual e ganha as cenas novas")
    void twentyThirdVersionStillOpens() throws IOException {
        Simulation world = opened("mundo-versao-23.save.gz");
        assertEquals(567, world.population());
        assertEquals(60, world.wildlife().count(Species.SHEEP));
        assertEquals(3, world.monsters().pool().activeCount());
        assertEquals(1, world.spells().count(Spells.Kind.ESCUDO));
        assertEquals(1, world.summons().count());
        assertEquals(0, world.customs().feasts());
        assertEquals(0, world.boats().count(Boats.Kind.FISHER));
        Simulation again = reload(world);
        run(world, 90f);
        run(again, 90f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
        assertTrue(world.boats().count(Boats.Kind.FISHER) > 0, "nenhum barco saiu");
        assertTrue(world.boats().caught() > 0, "nenhum peixe chegou");
    }

    @Test
    @DisplayName("um mundo da versão 24, de casas coladas, abre com as mesmas casas e com rua entre elas")
    void twentyFourthVersionGetsStreets() throws IOException {
        Simulation world = opened("mundo-versao-24.save.gz");
        int width = world.world().width();
        int houses = 0;
        int glued = 0;
        for (int tile = width + 1; tile < world.world().tileCount() - width - 1; tile++) {
            if (world.villages().villageAt(tile) == Villages.NONE) {
                continue;
            }
            houses++;
            glued += world.villages().villageAt(tile + 1) != Villages.NONE || world.villages().villageAt(tile + width) != Villages.NONE ? 1 : 0;
        }
        int counted = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            counted += world.villages().exists(v) ? world.villages().housesOf(v) : 0;
        }
        assertEquals(counted, houses);
        assertTrue(houses > 100 && glued * 20 < houses, glued + " casas coladas em " + houses);
        Simulation again = reload(world);
        run(world, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(world), WorldSave.toBytes(again));
    }

    private static Simulation opened(String resource) throws IOException {
        try (InputStream in = new GZIPInputStream(WorldSaveTest.class.getResourceAsStream("/" + resource))) {
            return WorldSave.fromBytes(in.readAllBytes(), new CreatureConfig());
        }
    }

    @Test
    @DisplayName("terreno mudado, nomes e cores dos reinos sobrevivem")
    void editedTerrainAndKingdomsSurvive() throws IOException {
        Simulation original = played(5L, 1f);
        original.world().setTile(3, 4, TileType.JUNGLE);
        original.foodMap().retile(3, 4, TileType.JUNGLE);
        Simulation reloaded = reload(original);

        assertEquals(TileType.JUNGLE, reloaded.world().tileAt(3, 4));
        int tile = original.world().index(3, 4);
        assertEquals(original.foodMap().capacityAt(tile), reloaded.foodMap().capacityAt(tile));
        assertEquals(original.factions().factionCount(), reloaded.factions().factionCount());
        for (int i = 0; i < original.factions().factionCount(); i++) {
            assertEquals(original.factions().nameOf(i), reloaded.factions().nameOf(i));
            assertEquals(original.factions().colorOf(i), reloaded.factions().colorOf(i));
        }
    }

    @Test
    @DisplayName("arquivo vazio, cortado ou de outra coisa é recusado")
    void foreignBytesAreRefused() {
        byte[] good = WorldSave.toBytes(played(5L, 1f));
        for (int length : new int[] {0, 7, 100, good.length / 2, good.length - 1}) {
            assertRefused(Arrays.copyOf(good, length));
        }
        assertRefused(new byte[5000]);
        assertRefused(Arrays.copyOf(good, good.length + 3));
    }

    @Test
    @DisplayName("um único bit trocado, em qualquer parte, é percebido")
    void singleFlippedBitIsNoticed() {
        byte[] good = WorldSave.toBytes(played(5L, 1f));
        for (int i = 0; i < 60; i++) {
            byte[] bad = good.clone();
            int position = (int) ((long) i * (good.length - 1) / 59);
            bad[position] ^= 1 << (i % 8);
            assertRefused(bad);
        }
    }

    @Test
    @DisplayName("save íntegro de outra versão é recusado")
    void otherVersionIsRefused() {
        byte[] future = WorldSave.toBytes(played(5L, 1f));
        future[7] = (byte) (WorldSave.VERSION + 1);
        assertRefused(resealed(future));
    }

    @Test
    @DisplayName("soma certa com conteúdo sem sentido dá IOException, nunca outra")
    void sealedNonsenseIsRefusedCleanly() throws IOException {
        Simulation world = played(5L, 1f);
        byte[] good = WorldSave.toBytes(world);
        java.io.ByteArrayOutputStream monsters = new java.io.ByteArrayOutputStream();
        world.monsters().writeTo(new java.io.DataOutputStream(monsters));
        // Largura, altura, o relógio e a gente do resumo, o primeiro tile, e o meio do que é vivo (antes dos tratados e dos monstros, que vêm no fim).
        int[] positions = {8, 12, 24, 28, 32, good.length - 8 - monsters.size() - 4 * 33 - 4 * 2000};
        for (int position : positions) {
            byte[] bad = good.clone();
            Arrays.fill(bad, position, position + 4, (byte) 0x7F);
            assertRefused(resealed(bad));
        }
    }

    private static void assertRefused(byte[] bytes) {
        assertThrows(IOException.class,
                () -> WorldSave.fromBytes(bytes, new CreatureConfig()));
    }

    /** Refaz a soma do fim, para o defeito passar por ela e chegar à leitura. */
    private static byte[] resealed(byte[] bytes) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length - 8);
        long value = crc.getValue();
        for (int i = 0; i < 8; i++) {
            bytes[bytes.length - 1 - i] = (byte) (value >>> (8 * i));
        }
        return bytes;
    }
}
