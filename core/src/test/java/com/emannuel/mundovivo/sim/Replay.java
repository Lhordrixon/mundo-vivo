package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.zip.CRC32;

/**
 * Joga uma partida escrita em texto e tira fotos dela, em texto também.
 *
 * <p>Os mesmos comandos em duas versões do código dão duas listas de fotos;
 * a primeira linha diferente diz quando elas se separaram e em quê. Não usa
 * JUnit: roda só com o JDK, contra as classes de qualquer versão. Passo a
 * passo em docs/verificacao.md.
 */
final class Replay {

    private static final float STEP = 1f / 30f;

    private final List<String> photos = new ArrayList<>();
    /** Salva e reabre o mundo antes de cada comando: a partida tem de dar no mesmo. */
    private final boolean reopening;
    private Simulation sim;
    private PlayerPowers powers;

    private Replay(boolean reopening) {
        this.reopening = reopening;
    }

    public static void main(String[] args) throws IOException {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        for (String photo : play(Files.readAllLines(Path.of(args[0])), false)) {
            out.println(photo);
        }
    }

    static List<String> play(List<String> commands, boolean reopening) throws IOException {
        Replay replay = new Replay(reopening);
        for (String line : commands) {
            if (!line.isBlank() && !line.startsWith("#")) {
                replay.obey(line.trim().split("\\s+"));
            }
        }
        return replay.photos;
    }

    private void obey(String[] c) throws IOException {
        if (c[0].equals("mundo")) {
            long seed = Long.parseLong(c[2]);
            use(new Simulation(WorldGenerator.generate(c[1].equals("pequeno")
                    ? WorldConfig.small(seed) : WorldConfig.medium(seed)), new CreatureConfig()));
            return;
        }
        if (reopening) {
            use(WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig()));
        }
        switch (c[0]) {
            case "andar":
                for (int i = 0, n = Math.round(Float.parseFloat(c[1]) / STEP); i < n; i++) {
                    sim.step(STEP);
                }
                break;
            case "foto": photos.addAll(photo()); break;
            case "pintar": powers.paintAt(at(c, 1), at(c, 2), PlayerPowers.Brush.valueOf(c[3]), size(c, 4)); break;
            case "desfazer-terreno": powers.eraseGroundAt(at(c, 1), at(c, 2), size(c, 3)); break;
            case "plantar": powers.plantAt(at(c, 1), at(c, 2), size(c, 3)); break;
            case "raio": powers.lightningAt(at(c, 1), at(c, 2)); break;
            case "chuva": powers.rainAt(at(c, 1), at(c, 2)); break;
            case "gente": powers.createAt(at(c, 1), at(c, 2), Species.valueOf(c[3])); break;
            case "bicho": powers.createAnimalAt(at(c, 1), at(c, 2), Species.valueOf(c[3])); break;
            case "forca": powers.unleash(Forces.Kind.valueOf(c[1]), at(c, 2), at(c, 3)); break;
            case "barragem": powers.raiseDamAt(at(c, 1), at(c, 2)); break;
            case "comporta": powers.turnGate(sim.waters().damNear(at(c, 2) * sim.world().width() + at(c, 1))); break;
            case "derrubar": powers.breakDam(sim.waters().damNear(at(c, 2) * sim.world().width() + at(c, 1))); break;
            case "guerra": powers.declareWar(at(c, 1), at(c, 2)); break;
            case "paz": powers.makePeace(at(c, 1), at(c, 2)); break;
            case "lei": powers.changeLaw(Laws.Law.valueOf(c[1])); break;
            default: throw new IllegalArgumentException("comando desconhecido: " + c[0]);
        }
    }

    private void use(Simulation simulation) {
        sim = simulation;
        powers = new PlayerPowers(simulation);
    }

    private static int at(String[] command, int index) {
        return Integer.parseInt(command[index]);
    }

    private static PlayerPowers.Size size(String[] command, int index) {
        return PlayerPowers.Size.valueOf(command[index]);
    }

    /** Uma linha por assunto: assim a comparação diz em que as partidas se separaram. */
    private List<String> photo() {
        String at = String.format(Locale.ROOT, "%4.0f s | ", sim.elapsedSeconds());
        int villages = 0;
        int houses = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            villages += sim.villages().exists(v) ? 1 : 0;
            houses += sim.villages().exists(v) ? sim.villages().housesOf(v) : 0;
        }
        StringBuilder laws = new StringBuilder();
        for (Laws.Law law : Laws.Law.VALUES) {
            laws.append(sim.laws().levelOf(law));
        }
        StringBuilder told = new StringBuilder();
        Chronicle chronicle = sim.chronicle();
        for (int i = 0; i < Math.min(4, chronicle.historyCount()); i++) {
            Chronicle.Entry e = chronicle.history(i);
            told.append(' ').append(e.kind).append('/').append(e.cause);
        }
        Waters water = sim.waters();
        int dams = 0;
        int dry = 0;
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            dams += water.damAt(tile) != Waters.NONE ? 1 : 0;
            dry += water.isDry(tile) ? 1 : 0;
        }
        byte[] save = WorldSave.toBytes(sim);
        return Arrays.asList(
                at + "terreno " + sum(sim.world().rawTiles()),
                at + "vida: " + sim.population() + " vivos, " + sim.births() + " nascidos, "
                        + sim.deathsByStarvation() + " de fome, " + sim.deathsByCombat() + " em luta, "
                        + sim.deaths() + " mortos",
                at + "reinos: " + sim.factions().livingFactionCount() + " vivos, " + villages + " vilas, "
                        + houses + " casas",
                at + "leis " + laws,
                at + "crônica: " + chronicle.historyCount() + " fatos;" + told,
                at + "água: " + water.entered() + " das nascentes = " + water.toSea() + " no mar + "
                        + water.drunk() + " nas vilas + " + water.soaked() + " na terra + " + water.held()
                        + " guardada; " + dams + " barragens, " + dry + " tiles secos",
                at + "save: " + save.length + " bytes, soma " + sum(save));
    }

    private static String sum(byte[] bytes) {
        CRC32 crc = new CRC32();
        crc.update(bytes);
        return String.format("%08x", crc.getValue());
    }
}
