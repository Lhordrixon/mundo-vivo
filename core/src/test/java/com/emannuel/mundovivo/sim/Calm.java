package com.emannuel.mundovivo.sim;

/** O mundo sem monstro que venha sozinho, para o teste de outra coisa. */
final class Calm {

    private Calm() {
    }

    static Simulation of(Simulation sim) {
        sim.monsters().stayAway();
        return sim;
    }
}
