package com.emannuel.mundovivo.sim.faction;

/**
 * O aliado chamado a uma guerra que não é dele: vai ou não vai, e por quê.
 *
 * <p>Aqui só há contas, com o que ele vê da própria casa. Quem chama, junta
 * a gente e a leva é {@link Wars}. Os números e o porquê estão em
 * docs/decisoes/0031-o-aliado-que-calcula.md.
 */
public final class Aid {

    /** O que o aliado respondeu, na última vez que pensou. Novas só no fim: o número vai no save. */
    public enum Answer {
        /** Ninguém foi chamado, ou ele ainda não respondeu. */
        NONE,
        COMES,
        /** Já tem gente em outra marcha: um soldado não vai a duas. */
        BUSY,
        /** Há um exército contra ele, ou uma vila dele cercada. */
        THREATENED,
        /** Está em trégua com quem se combate. */
        AT_PEACE,
        /** Chegaria depois de tudo acabar, ou não há caminho a pé. */
        TOO_FAR,
        /** Falta gente para mandar. */
        FEW,
        /** Falta comida guardada para a viagem. */
        NO_FOOD;

        static final Answer[] VALUES = values();
    }

    /** Menos gente que isto não muda nada. */
    static final int MIN_HELP = 4;
    /** A fração dos adultos que um reino arrisca por outro: menos do que arrisca por si. */
    static final float MOST_OF_ADULTS = 0.3f;

    /** Tiles por segundo de um exército, com as paradas. */
    static final float PACE = 1.8f;
    /** Quanto se espera juntar gente antes de sair. */
    static final float GATHER_SECONDS = 10f;
    /** Uma vila atacada aguenta uns tantos segundos depois que o inimigo chega. Com rua larga e ruína reerguida, aguenta mais. */
    static final float HOLDS_SECONDS = 45f;

    /** Uma refeição por pessoa leva até tantos passos; a vila de onde saem fica com uma para cada quatro moradores. */
    static final int STEPS_PER_MEAL = 90;
    private static final int RESIDENTS_PER_MEAL = 4;

    private Aid() {
    }

    /** Em quantos segundos quem está a tantos passos chega. */
    static float secondsFor(int steps) {
        return steps / PACE;
    }

    /** Quantas refeições cada um leva. */
    static int mealsEach(int steps) {
        return 1 + steps / STEPS_PER_MEAL;
    }

    /** Quanta gente a comida guardada sustenta na viagem, sem deixar a vila sem nada. */
    static int fedBy(int meals, int residents, int steps) {
        return Math.max(0, meals - residents / RESIDENTS_PER_MEAL) / mealsEach(steps);
    }

    /**
     * A conta do aliado, na ordem em que ele pensa: primeiro a própria casa,
     * depois o tempo, depois a gente e a comida.
     *
     * @param steps       passos até a vila, ou {@link Wars#UNREACHABLE}
     * @param secondsLeft quanto falta para o inimigo chegar a ela, na conta dele
     * @param spare       quanta gente ele pode mandar
     * @param fed         quanta a comida sustenta
     */
    static Answer judge(boolean busy, boolean threatened, boolean atPeace, int steps, float secondsLeft,
                        int spare, int fed) {
        if (busy) {
            return Answer.BUSY;
        }
        if (threatened) {
            return Answer.THREATENED;
        }
        if (atPeace) {
            return Answer.AT_PEACE;
        }
        if (steps == Wars.UNREACHABLE || GATHER_SECONDS + secondsFor(steps) > secondsLeft + HOLDS_SECONDS) {
            return Answer.TOO_FAR;
        }
        if (spare < MIN_HELP) {
            return Answer.FEW;
        }
        return fed < MIN_HELP ? Answer.NO_FOOD : Answer.COMES;
    }
}
