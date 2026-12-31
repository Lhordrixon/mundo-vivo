package com.emannuel.mundovivo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.WorldSave;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

class WorldStorageTest {

    @TempDir
    File folder;

    private static Simulation world(long seed) {
        return new Simulation(
                WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig());
    }

    @Test
    @DisplayName("salvar de novo troca o mundo e não deixa sobra")
    void savingAgainReplaces() throws IOException {
        WorldStorage storage = new WorldStorage(folder);
        assertFalse(storage.exists());

        storage.save(world(1L));
        Simulation second = world(2L);
        storage.save(second);

        assertArrayEquals(WorldSave.toBytes(second),
                WorldSave.toBytes(storage.load(new CreatureConfig())));
        assertEquals(1, folder.list().length);
    }

    @Test
    @DisplayName("save estragado sai do caminho, mas não é apagado")
    void unreadableSaveIsKeptAside() throws IOException {
        WorldStorage storage = new WorldStorage(folder);
        byte[] garbage = {1, 2, 3};
        Files.write(new File(folder, WorldStorage.FILE_NAME).toPath(), garbage);

        assertThrows(IOException.class, () -> storage.load(new CreatureConfig()));
        storage.setAside();

        assertFalse(storage.exists());
        File kept = new File(folder, WorldStorage.UNREADABLE_NAME);
        assertTrue(kept.exists());
        assertArrayEquals(garbage, Files.readAllBytes(kept.toPath()));
    }

    @Test
    @DisplayName("cada mundo tem o seu lugar, e o jogo reabre no último escolhido")
    void eachWorldHasItsPlace() throws IOException {
        WorldStorage storage = new WorldStorage(folder);
        storage.save(world(1L));
        assertEquals(1, storage.freeSlot());
        storage.choose(storage.freeSlot());
        storage.save(world(2L));

        WorldStorage later = new WorldStorage(folder);
        assertEquals(1, later.current());
        assertEquals(2L, later.load(new CreatureConfig()).world().seed());
        assertEquals(1L, later.load(0, new CreatureConfig()).world().seed());
        assertEquals(1L, later.summaryOf(0).seed);
        assertEquals(world(1L).population(), later.summaryOf(0).population);
    }

    @Test
    @DisplayName("sem saber qual estava aberto, abre um que exista")
    void aLostNoteDoesNotLoseTheWorld() throws IOException {
        WorldStorage storage = new WorldStorage(folder);
        storage.choose(3);
        storage.save(world(4L));
        for (String note : new String[] {"", "abc", "99", "-1", "2"}) {
            Files.write(new File(folder, WorldStorage.CURRENT_NAME).toPath(), note.getBytes());
            assertEquals(3, new WorldStorage(folder).current(), "com '" + note + "' anotado");
        }
    }

    @Test
    @DisplayName("o mundo apagado volta inteiro, e o aberto não se apaga")
    void aDeletedWorldComesBack() throws IOException {
        WorldStorage storage = new WorldStorage(folder);
        Simulation first = world(1L);
        storage.save(first);
        assertThrows(IllegalArgumentException.class, () -> storage.delete(0));
        storage.choose(1);
        storage.save(world(2L));

        storage.delete(0);
        assertFalse(storage.exists(0));
        assertEquals(1L, storage.deleted().seed);
        storage.restoreDeleted();
        assertArrayEquals(WorldSave.toBytes(first), WorldSave.toBytes(storage.load(0, new CreatureConfig())));
        assertEquals(null, storage.deleted());
    }

    @Test
    @DisplayName("com todos os lugares cheios não sobra nenhum, e um arquivo estragado não derruba a lista")
    void placesRunOut() throws IOException {
        WorldStorage storage = new WorldStorage(folder);
        byte[] small = WorldSave.toBytes(world(1L));
        for (int slot = 0; slot < WorldStorage.SLOTS; slot++) {
            storage.write(slot, slot == 2 ? new byte[] {7} : small);
        }
        assertEquals(WorldStorage.NONE, storage.freeSlot());
        assertEquals(null, storage.summaryOf(2));
        assertThrows(IOException.class, () -> storage.load(2, new CreatureConfig()));
    }
}
