package com.emannuel.mundovivo.render;

/**
 * As marcas que os poderes deixam no chão. Ficam um tempo e somem devagar,
 * pelo relógio do mundo: com o jogo parado não somem, a 10x somem depressa.
 * Não usa placa de vídeo, e nada se cria por quadro: a mais velha dá lugar à nova.
 */
public final class GroundMarks {

    /** O desenho de cada marca; o nome é o do ateliê. */
    public enum Mark {
        SCORCH("queimado"), CRACK("terra"), PUDDLE("agua"), ICE("gelo"),
        BLESSING("bencao"), CURSE("maldicao"), SUMMON("invocacao"), BRUSH("pincel"), LIFE("vida");

        static final Mark[] VALUES = values();

        final String art;

        Mark(String art) {
            this.art = art;
        }
    }

    public static final int MOST = 96;

    /** A largura do desenho, em pixels de mundo, e até que tamanho ele cresce. */
    static final int ART_WIDTH = 44;
    static final int BIGGEST = 4;

    private final Mark[] marks = new Mark[MOST];
    private final float[] xs = new float[MOST];
    private final float[] ys = new float[MOST];
    private final int[] scales = new int[MOST];
    private final int[] tints = new int[MOST];
    private final float[] born = new float[MOST];
    private final float[] lives = new float[MOST];
    private int next;

    /** O mundo é outro: nada do que havia vale. */
    public void clear() {
        java.util.Arrays.fill(lives, 0f);
    }

    /**
     * @param reach de quantos tiles, do meio à beira, é o que o poder pegou
     * @param now o relógio do mundo
     * @param seconds quanto tempo do mundo ela leva para sumir
     * @param tint a cor, em RGBA; branco deixa a do desenho
     */
    public void add(Mark mark, float tileX, float tileY, int reach, float now, float seconds, int tint) {
        int scale = scaleFor(reach);
        float near = Math.max(1f, reach * 0.75f);
        // O dedo que arrasta não empilha: a marca vizinha, igual, só se renova.
        for (int old = 0; old < MOST; old++) {
            if (marks[old] == mark && scales[old] == scale && strength(old, now) > 0f
                    && Math.abs(xs[old] - tileX) <= near && Math.abs(ys[old] - tileY) <= near) {
                born[old] = now;
                lives[old] = seconds;
                tints[old] = tint;
                return;
            }
        }
        int i = next;
        next = (next + 1) % MOST;
        marks[i] = mark;
        xs[i] = tileX;
        ys[i] = tileY;
        scales[i] = scale;
        tints[i] = tint;
        born[i] = now;
        lives[i] = seconds;
    }

    /** Sempre um número inteiro de vezes: o desenho não borra. */
    static int scaleFor(int reach) {
        float wide = (2 * reach + 1) * TileMapping.TILE_SIZE;
        return Math.max(1, Math.min(BIGGEST, Math.round(wide / ART_WIDTH)));
    }

    /** Quanto se vê da marca: 1 inteira, 0 sumida. Fica inteira na primeira metade da vida e some na segunda. */
    public float strength(int index, float now) {
        if (lives[index] <= 0f || now < born[index]) {
            return 0f;
        }
        float age = (now - born[index]) / lives[index];
        return age >= 1f ? 0f : Math.min(1f, 2f * (1f - age));
    }

    public int count(float now) {
        int total = 0;
        for (int i = 0; i < MOST; i++) {
            total += strength(i, now) > 0f ? 1 : 0;
        }
        return total;
    }

    Mark markAt(int index) {
        return marks[index];
    }

    float xAt(int index) {
        return xs[index];
    }

    float yAt(int index) {
        return ys[index];
    }

    int scaleAt(int index) {
        return scales[index];
    }

    int tintAt(int index) {
        return tints[index];
    }
}
