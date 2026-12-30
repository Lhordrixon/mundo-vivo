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
}
