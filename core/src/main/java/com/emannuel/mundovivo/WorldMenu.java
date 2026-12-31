package com.emannuel.mundovivo;

import com.emannuel.mundovivo.render.ChronicleText;
import com.emannuel.mundovivo.render.WorldNumbers;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.WorldSave;

/**
 * A página dos mundos salvos: abrir outro, criar, apagar e voltar atrás.
 *
 * <p>Só monta a página e guarda o que espera confirmação; quem troca o mundo
 * é o jogo. Não usa libGDX.
 */
final class WorldMenu {

    /** O que a página pede ao jogo. */
    interface Actions {
        void open(int slot);

        void create();

        void delete(int slot);

        void restoreDeleted();

        void news();
    }

    private final WorldStorage storage;
    private final Actions actions;

    /** O que está em cada lugar, lido uma vez por mudança: ler arquivo custa. */
    private final WorldSave.Summary[] summaries = new WorldSave.Summary[WorldStorage.SLOTS];
    private WorldSave.Summary deleted;
    private boolean stale = true;

    /** O lugar que só falta um toque para esvaziar, ou nenhum. */
    private int doomed = WorldStorage.NONE;

    WorldMenu(WorldStorage storage, Actions actions) {
        this.storage = storage;
        this.actions = actions;
    }

    /** Algum arquivo mudou, ou a página abriu de novo. */
    void refresh() {
        stale = true;
        doomed = WorldStorage.NONE;
    }

    ChronicleText.Page page(Simulation open) {
        if (stale) {
            for (int slot = 0; slot < WorldStorage.SLOTS; slot++) {
                summaries[slot] = storage.exists(slot) ? storage.summaryOf(slot) : null;
            }
            deleted = storage.deleted();
            stale = false;
        }
        ChronicleText.Page page = new ChronicleText.Page("Mundos");
        page.button("Novidades: Era das Lendas", "O que chegou, com cada desenho se mexendo", actions::news);
        page.heading("Aberto agora");
        page.say(nameOf(open.world().seed()) + ", " + ageOf(open.elapsedSeconds(), open.population()));
        page.say("O jogo salva sozinho: ao sair, ao trocar de mundo e de tempos em tempos.");

        page.heading("Abrir outro");
        int free = 0;
        for (int slot = 0; slot < WorldStorage.SLOTS; slot++) {
            free += storage.exists(slot) || slot == storage.current() ? 0 : 1;
            if (slot != storage.current() && storage.exists(slot)) {
                int chosen = slot;
                page.button(nameOf(slot), describe(summaries[slot]), () -> actions.open(chosen));
            }
        }
        if (free > 0) {
            page.button("Criar um mundo novo", "Este fica salvo. "
                    + (free == 1 ? "Sobra 1 lugar." : "Sobram " + free + " lugares."), actions::create);
        } else {
            page.say("Os " + WorldStorage.SLOTS + " lugares estão cheios. Para criar outro, apague um.");
        }

        boolean headed = false;
        for (int slot = 0; slot < WorldStorage.SLOTS; slot++) {
            if (slot == storage.current() || !storage.exists(slot)) {
                continue;
            }
            if (!headed) {
                page.heading("Apagar");
                headed = true;
            }
            int chosen = slot;
            page.button((slot == doomed ? "Toque de novo para apagar " : "Apagar ") + nameOf(slot),
                    slot == doomed ? "Dá para trazer de volta, até você apagar outro." : null,
                    () -> askToDelete(chosen));
        }
        if (deleted != null && free > 0) {
            page.button("Trazer de volta " + nameOf(deleted.seed), "O último que você apagou: " + describe(deleted) + ".",
                    actions::restoreDeleted);
        }
        return page;
    }

    private void askToDelete(int slot) {
        if (slot == doomed) {
            doomed = WorldStorage.NONE;
            actions.delete(slot);
        } else {
            doomed = slot;
        }
    }

    private String nameOf(int slot) {
        return summaries[slot] == null ? "o mundo do lugar " + (slot + 1) : nameOf(summaries[slot].seed);
    }

    private static String nameOf(long seed) {
        return WorldNumbers.worldName(seed);
    }

    private static String describe(WorldSave.Summary world) {
        return world == null ? "Este arquivo não abre" : ageOf(world.elapsedSeconds, world.population);
    }

    private static String ageOf(float seconds, int people) {
        return "ano " + WorldNumbers.year(seconds)
                + (people < 0 ? "" : people == 0 ? ", sem ninguém" : people == 1 ? ", 1 pessoa" : ", " + people + " pessoas");
    }
}
