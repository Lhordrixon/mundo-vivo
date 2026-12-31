package com.emannuel.mundovivo.sim.creature;

/** Estados possíveis de uma criatura. */
public enum CreatureState {

    /** Sem necessidade urgente: anda a esmo pelo terreno caminhável. */
    WANDERING,

    /** Com fome: procura e caminha até um tile com comida. */
    SEEKING_FOOD,

    /** Parada sobre comida, comendo. */
    EATING,

    /** Saciada e adulta: procura outra criatura no mesmo estado. */
    SEEKING_MATE,

    /** Foi chamada para a guerra: segue a marcha do seu reino. */
    MARCHING,

    /** Bicho: corre de um lobo ou de gente. */
    FLEEING,

    /** Lobo: persegue uma presa. */
    HUNTING,

    /** Vai cortar, quebrar pedra, plantar, colher ou erguer, ou já está nisso. */
    WORKING,

    /** Leva o que colheu para o depósito da vila. */
    CARRYING,

    /** De noite, em casa. Acorda com o sol, com fome ou com perigo. */
    SLEEPING,

    /** Vai de uma vila a outra com carga, de volta para casa, ou de mudança com a família. */
    TRAVELLING;

    /** Cache de {@code values()} — o enum é consultado dentro do laço de simulação. */
    public static final CreatureState[] VALUES = values();
}
