package com.emannuel.mundovivo;

import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.WorldSave;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Guarda os mundos em arquivos e os traz de volta.
 *
 * <p>Há {@value #SLOTS} lugares, um arquivo em cada, e um deles é o aberto. O
 * primeiro usa o nome de quando só cabia um mundo: quem já jogava encontra o
 * seu lá. Não usa libGDX: recebe a pasta pronta, e por isso é testável sem
 * tela.
 *
 * <p>Os métodos que mexem em arquivo são {@code synchronized}: o jogo grava
 * de tempos em tempos numa linha de execução à parte.
 */
public final class WorldStorage {

    /** Quantos mundos cabem. */
    public static final int SLOTS = 6;

    public static final int NONE = -1;

    static final String FILE_NAME = "mundo.save";

    /** Para onde vai um save que não abriu. Não se apaga o mundo de ninguém. */
    static final String UNREADABLE_NAME = "mundo-que-nao-abriu.save";

    /** O último mundo que o jogador apagou: dá para voltar atrás uma vez. */
    static final String DELETED_NAME = "mundo-apagado.save";

    /** O número do lugar aberto. */
    static final String CURRENT_NAME = "mundo-aberto.txt";

    private final Path folder;
    private int current;

    public WorldStorage(File folder) {
        this.folder = folder.toPath();
        this.current = readCurrent();
    }

    private int readCurrent() {
        int slot = 0;
        try {
            slot = Integer.parseInt(new String(
                    Files.readAllBytes(folder.resolve(CURRENT_NAME)), StandardCharsets.UTF_8).trim());
        } catch (IOException | NumberFormatException e) {
            slot = 0; // sem o papel, ou com ele rasgado: o primeiro que houver
        }
        if (slot >= 0 && slot < SLOTS && exists(slot)) {
            return slot;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (exists(i)) {
                return i;
            }
        }
        return 0;
    }

    private Path fileOf(int slot) {
        return folder.resolve(slot == 0 ? FILE_NAME : "mundo-" + (slot + 1) + ".save");
    }

    /** O lugar do mundo aberto. */
    public int current() {
        return current;
    }

    /** O mundo aberto passa a ser o deste lugar, agora e na próxima vez. */
    public synchronized void choose(int slot) throws IOException {
        current = slot;
        replace(folder.resolve(CURRENT_NAME), Integer.toString(slot).getBytes(StandardCharsets.UTF_8));
    }

    public boolean exists() {
        return exists(current);
    }

    public boolean exists(int slot) {
        return Files.exists(fileOf(slot));
    }

    /** O primeiro lugar vazio, ou {@link #NONE}. */
    public int freeSlot() {
        for (int slot = 0; slot < SLOTS; slot++) {
            if (!exists(slot)) {
                return slot;
            }
        }
        return NONE;
    }

    public void save(Simulation simulation) throws IOException {
        write(current, WorldSave.toBytes(simulation));
    }

    /** @param world o que {@link WorldSave#toBytes} devolveu */
    public synchronized void write(int slot, byte[] world) throws IOException {
        replace(fileOf(slot), world);
    }

    /**
     * Grava num arquivo ao lado e só então troca de nome. Se o celular
     * desligar no meio, o anterior continua inteiro.
     */
    private static void replace(Path file, byte[] bytes) throws IOException {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(temporary, bytes);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
    }

    public Simulation load(CreatureConfig config) throws IOException {
        return load(current, config);
    }

    public synchronized Simulation load(int slot, CreatureConfig config) throws IOException {
        return WorldSave.fromBytes(Files.readAllBytes(fileOf(slot)), config);
    }

    /** O resumo do mundo do lugar, ou {@code null} se não há um que se consiga ler. */
    public WorldSave.Summary summaryOf(int slot) {
        return summaryOf(fileOf(slot));
    }

    private static WorldSave.Summary summaryOf(Path file) {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(file))) {
            return WorldSave.peek(in);
        } catch (IOException e) {
            return null;
        }
    }

    /** Tira do caminho um save que não abriu, sem apagá-lo. */
    public synchronized void setAside() throws IOException {
        Path aside = folder.resolve(UNREADABLE_NAME);
        for (int i = 2; Files.exists(aside); i++) {
            aside = folder.resolve(i + "-" + UNREADABLE_NAME);
        }
        Files.move(fileOf(current), aside);
    }

    /** Esvazia um lugar. O mundo fica guardado até que outro seja apagado. */
    public synchronized void delete(int slot) throws IOException {
        if (slot == current) {
            throw new IllegalArgumentException("o mundo aberto não se apaga");
        }
        Files.move(fileOf(slot), folder.resolve(DELETED_NAME), StandardCopyOption.REPLACE_EXISTING);
    }

    /** O último apagado, ou {@code null} se não há nenhum. */
    public WorldSave.Summary deleted() {
        return summaryOf(folder.resolve(DELETED_NAME));
    }

    /** Traz de volta o último apagado, para o primeiro lugar vazio. Chame só se há um. */
    public synchronized void restoreDeleted() throws IOException {
        Files.move(folder.resolve(DELETED_NAME), fileOf(freeSlot()));
    }
}
