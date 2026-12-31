package com.emannuel.mundovivo.sim.faction;

/** Para os testes: a guerra começa agora, sem mágoa, caminho nem marcha. */
public final class WarAtOnce {

    private WarAtOnce() {
    }

    public static void between(Chronicle chronicle, int a, int b) {
        chronicle.beginWar(a, b, Chronicle.Cause.PLAYER, Chronicle.NONE, 0, 0, 0);
    }
}
