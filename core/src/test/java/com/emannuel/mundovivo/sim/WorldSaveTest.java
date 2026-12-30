package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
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
import java.util.Arrays;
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
    @DisplayName("a posse da terra e os traços voltam iguais")
    void derivedStateComesBack() throws IOException {
        Simulation original = played(12345L, 200f);
        Simulation reloaded = reload(original);

        for (int i = 0; i < original.world().tileCount(); i++) {
            assertEquals(original.territory().ownerAt(i), reloaded.territory().ownerAt(i));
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

    @Test
    @DisplayName("um save da versão 1, sem a posse da terra, ainda abre")
    void firstVersionStillOpens() throws IOException {
        Simulation original = played(12345L, 30f);
        ByteArrayOutputStream territory = new ByteArrayOutputStream();
        original.territory().writeTo(new DataOutputStream(territory));
        byte[] now = WorldSave.toBytes(original);
        byte[] first = Arrays.copyOf(now, now.length - territory.size());
        first[7] = 1;

        Simulation reloaded = WorldSave.fromBytes(resealed(first), new CreatureConfig());

        assertEquals(original.population(), reloaded.population());
        original.territory().divide(original.creatures());
        for (int i = 0; i < original.world().tileCount(); i++) {
            assertEquals(original.territory().ownerAt(i), reloaded.territory().ownerAt(i));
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
    void sealedNonsenseIsRefusedCleanly() {
        byte[] good = WorldSave.toBytes(played(5L, 1f));
        int[] positions = {8, 12, 24, good.length - 8 - 4 * 2000};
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
