package com.emannuel.mundovivo.sim.creature;

import java.util.Arrays;

/**
 * Quem está em cada quadrado do mapa, para achar vizinhos sem olhar o mundo
 * inteiro.
 *
 * <p>Cada quadrado tem {@value #CELL_TILES} tiles de lado e guarda uma
 * corrente de criaturas, ligada pelos slots do pool. Entrar, sair e mudar de
 * quadrado custam o mesmo com dez ou com três mil criaturas, e nada aloca.
 *
 * <p>A ordem da corrente não quer dizer nada. Quem usa a grade não pode
 * depender dela, ou a mesma semente deixaria de contar a mesma história.
 */
public final class CreatureGrid {

    public static final int NONE = -1;
    public static final int CELL_TILES = 4;
    /** Em {@link #folk}: já passou gente de mais de um reino pelo quadrado. */
    private static final int MANY = -2;

    private final int columns;
    private final int rows;
    private final int[] first;
    private final int[] next;
    private final int[] previous;
    private final int[] cellOf;
    /** O único reino visto em cada quadrado desde {@link #rebuild}, {@link #MANY}, ou {@link #NONE}. */
    private final int[] folk;

    public CreatureGrid(int width, int height, int capacity) {
        columns = (width + CELL_TILES - 1) / CELL_TILES;
        rows = (height + CELL_TILES - 1) / CELL_TILES;
        first = new int[columns * rows];
        folk = new int[columns * rows];
        next = new int[capacity];
        previous = new int[capacity];
        cellOf = new int[capacity];
        Arrays.fill(folk, NONE);
        Arrays.fill(first, NONE);
        Arrays.fill(cellOf, NONE);
    }

    /** Refaz tudo a partir de quem está vivo agora. */
    public void rebuild(CreaturePool pool) {
        Arrays.fill(folk, NONE);
        Arrays.fill(first, NONE);
        Arrays.fill(cellOf, NONE);
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            place(pool.activeAt(i));
        }
    }

    /** Põe a criatura no quadrado onde ela está agora, tirando-a do antigo. */
    public void place(Creature c) {
        int slot = c.slot();
        int cell = rowOf(c.y) * columns + columnOf(c.x);
        if (cellOf[slot] == cell) {
            return;
        }
        remove(c);
        cellOf[slot] = cell;
        if (c.factionId >= 0 && folk[cell] != c.factionId) {
            folk[cell] = folk[cell] == NONE ? c.factionId : MANY;
        }
        previous[slot] = NONE;
        next[slot] = first[cell];
        if (first[cell] != NONE) {
            previous[first[cell]] = slot;
        }
        first[cell] = slot;
    }

    /** Tira a criatura da grade. Ignora quem não está nela. */
    public void remove(Creature c) {
        int slot = c.slot();
        if (cellOf[slot] == NONE) {
            return;
        }
        if (previous[slot] == NONE) {
            first[cellOf[slot]] = next[slot];
        } else {
            next[previous[slot]] = next[slot];
        }
        if (next[slot] != NONE) {
            previous[next[slot]] = previous[slot];
        }
        cellOf[slot] = NONE;
    }

    /** O quadrado existe? */
    public boolean holds(int column, int row) {
        return column >= 0 && row >= 0 && column < columns && row < rows;
    }

    /** A coluna de um {@code x}, presa ao mapa. */
    public int columnOf(float x) {
        return Math.max(0, Math.min(columns - 1, (int) x / CELL_TILES));
    }

    /** A linha de um {@code y}, presa ao mapa. */
    public int rowOf(float y) {
        return Math.max(0, Math.min(rows - 1, (int) y / CELL_TILES));
    }

    /**
     * Pode haver no quadrado gente de outro reino? O não é certo; o sim pode
     * ser de alguém que já saiu.
     */
    public boolean mayHoldOthers(int column, int row, int factionId) {
        int seen = folk[row * columns + column];
        return seen != NONE && seen != factionId;
    }

    /** O slot de alguém do quadrado, ou {@link #NONE}. */
    public int firstIn(int column, int row) {
        return first[row * columns + column];
    }

    /** O slot do próximo do mesmo quadrado, ou {@link #NONE}. */
    public int after(int slot) {
        return next[slot];
    }
}
