package com.emannuel.mundovivo.sim;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * As leis do mundo: o que o jogador pode ligar e desligar nele.
 *
 * <p>Desligar uma lei nunca guarda uma conta para depois: quem não envelhece
 * hoje continua da mesma idade quando a velhice volta. Cada lei é lida no
 * lugar onde o fato acontece; aqui só está se vale. O porquê de cada uma:
 * docs/decisoes/0024-mao-do-jogador.md.
 */
public final class Laws {

    /** Novas só no fim: o número vai no save. */
    public enum Law {
        /** Gente e bicho ficam com fome. */
        HUNGER,
        /** Adulto envelhece, e morre de velhice. Criança cresce de qualquer jeito. */
        AGEING,
        /** Reinos marcham, tomam vilas e se ferem ao se encontrar. */
        WAR,
        /** Vila infeliz ou longe demais rompe com o reino. */
        REVOLT,
        /** Reinos feridos pelo mesmo vizinho se aliam. */
        ALLIANCE,
        /** Reino que já tem vila funda outras. */
        EXPANSION,
        /** De tempos em tempos a natureza solta uma força sozinha, e o vulcão que dorme acorda. */
        DISASTERS,
        /** Cervo e lobo têm filhote. */
        ANIMAL_BIRTHS,
        /** O ritmo do capim e da mata: o único com mais de dois pontos. */
        GROWTH,
        /** Gente de povos diferentes briga ao se encontrar, e reino de outro povo perdoa menos. */
        WARINESS;

        public static final Law[] VALUES = values();
    }

    /** Quanto a natureza cresce em cada ponto de {@link Law#GROWTH}. */
    private static final float[] GROWTH_PACE = {0f, 0.5f, 1f, 2f};
    private static final int NORMAL_GROWTH = 2;

    private final byte[] level = new byte[Law.VALUES.length];

    Laws() {
        for (Law law : Law.VALUES) {
            level[law.ordinal()] = (byte) (law == Law.GROWTH ? NORMAL_GROWTH : 1);
        }
    }

    public boolean isOn(Law law) {
        return level[law.ordinal()] != 0;
    }

    /** Em que ponto está: 0 é desligada. */
    public int levelOf(Law law) {
        return level[law.ordinal()];
    }

    /** Quantos pontos a lei tem. */
    public static int levelsOf(Law law) {
        return law == Law.GROWTH ? GROWTH_PACE.length : 2;
    }

    float growthPace() {
        return GROWTH_PACE[levelOf(Law.GROWTH)];
    }

    void set(Law law, int value) {
        if (value < 0 || value >= levelsOf(law)) {
            throw new IllegalArgumentException(law + " não tem o ponto " + value);
        }
        level[law.ordinal()] = (byte) value;
    }

    void writeTo(DataOutput out) throws IOException {
        out.writeByte(level.length);
        out.write(level);
    }

    /** O save pode ser de quando havia menos leis: as que faltam ficam como nascem. */
    void readFrom(DataInput in) throws IOException {
        int count = in.readByte();
        if (count < 0 || count > level.length) {
            throw new IOException("leis demais no save: " + count);
        }
        for (int i = 0; i < count; i++) {
            set(Law.VALUES[i], in.readByte());
        }
    }
}
