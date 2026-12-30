package com.emannuel.mundovivo;

import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.WorldSave;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Guarda o mundo num arquivo e o traz de volta.
 *
 * <p>Um mundo só, sempre no mesmo arquivo. Não usa libGDX: recebe a pasta
 * pronta, e por isso é testável sem tela.
 */
public final class WorldStorage {

    static final String FILE_NAME = "mundo.save";

    /** Para onde vai um save que não abriu. Não se apaga o mundo de ninguém. */
    static final String UNREADABLE_NAME = "mundo-que-nao-abriu.save";

    private final Path file;
    private final Path temporary;
    private final Path unreadable;

    public WorldStorage(File folder) {
        this.file = folder.toPath().resolve(FILE_NAME);
        this.temporary = folder.toPath().resolve(FILE_NAME + ".tmp");
        this.unreadable = folder.toPath().resolve(UNREADABLE_NAME);
    }

    public boolean exists() {
        return Files.exists(file);
    }

    /**
     * Grava num arquivo ao lado e só então troca de nome. Se o celular
     * desligar no meio, o save anterior continua inteiro.
     */
    public void save(Simulation simulation) throws IOException {
        Files.write(temporary, WorldSave.toBytes(simulation));
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
    }

    public Simulation load(CreatureConfig config) throws IOException {
        return WorldSave.fromBytes(Files.readAllBytes(file), config);
    }

    /** Tira do caminho um save que não abriu, sem apagá-lo. */
    public void setAside() throws IOException {
        Files.move(file, unreadable, StandardCopyOption.REPLACE_EXISTING);
    }
}
