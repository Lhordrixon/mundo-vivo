package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;

import java.util.Arrays;

/**
 * Desenha os bichos, linha por linha do mapa, misturados com casas e gente.
 * Quem chama é o {@link CreatureRenderer}.
 */
final class AnimalRenderer {

    /** Tiles andados entre um passo e o outro. */
    private static final float STRIDE_TILES = 0.55f;
    private static final float STILL_SECONDS = 0.12f;

    private final Simulation simulation;
    private final CreaturePool pool;
    private final AnimalSprites sprites;
    private final float worldPixelHeight;

    // Memória do quadro anterior, por slot do pool.
    private final long[] seenId;
    private final float[] lastX;
    private final float[] lastY;
    private final float[] walked;
    private final float[] movedAt;
    private final boolean[] facesLeft;

    private final int[] order;
    private final int[] rowEnd;

    AnimalRenderer(Simulation simulation, AnimalSprites sprites, float worldPixelHeight) {
        this.simulation = simulation;
        this.pool = simulation.wildlife().animals();
        this.sprites = sprites;
        this.worldPixelHeight = worldPixelHeight;
        int capacity = pool.capacity();
        seenId = new long[capacity];
        Arrays.fill(seenId, -1L);
        lastX = new float[capacity];
        lastY = new float[capacity];
        walked = new float[capacity];
        movedAt = new float[capacity];
        facesLeft = new boolean[capacity];
        order = new int[capacity];
        rowEnd = new int[simulation.world().height() + 2];
    }

    /** Olha cada bicho e os põe em ordem, de cima para baixo. Uma vez por quadro. */
    void prepare() {
        float now = simulation.elapsedSeconds();
        int count = pool.activeCount();
        Arrays.fill(rowEnd, 0);
        for (int i = 0; i < count; i++) {
            observe(pool.activeAt(i), now);
            rowEnd[rowOf(pool.activeAt(i)) + 1]++;
        }
        for (int row = 1; row < rowEnd.length; row++) {
            rowEnd[row] += rowEnd[row - 1];
        }
        for (int i = 0; i < count; i++) {
            order[rowEnd[rowOf(pool.activeAt(i))]++] = i;
        }
    }

    /** O primeiro bicho depois da linha: percorra {@link #at} da linha anterior até aqui. */
    int endOf(int row) {
        return rowEnd[row];
    }

    Creature at(int position) {
        return pool.activeAt(order[position]);
    }

    private int rowOf(Creature c) {
        return Math.max(0, Math.min(rowEnd.length - 2, Math.round(c.y)));
    }

    private void observe(Creature c, float now) {
        int slot = c.slot();
        if (seenId[slot] != c.id) {
            seenId[slot] = c.id;
            walked[slot] = 0f;
            movedAt[slot] = -1000f;
            facesLeft[slot] = (c.id & 1L) == 0L;
        } else {
            float dx = c.x - lastX[slot];
            float dy = c.y - lastY[slot];
            if (dx != 0f || dy != 0f) {
                walked[slot] += (float) Math.sqrt(dx * dx + dy * dy);
                movedAt[slot] = now;
            }
            if (Math.abs(dx) > Math.abs(dy) * 0.2f) {
                facesLeft[slot] = dx < 0f;
            }
        }
        lastX[slot] = c.x;
        lastY[slot] = c.y;
    }

    void draw(SpriteBatch batch, Creature c, float scale) {
        int slot = c.slot();
        AnimalSprites.Pose pose = AnimalSprites.Pose.STAND;
        if (simulation.elapsedSeconds() - movedAt[slot] < STILL_SECONDS) {
            pose = ((int) (walked[slot] / STRIDE_TILES) & 1) == 0
                    ? AnimalSprites.Pose.STEP_A : AnimalSprites.Pose.STEP_B;
        } else if (c.state == CreatureState.EATING) {
            pose = AnimalSprites.Pose.EAT;
        }
        float x = c.x * TileMapping.TILE_SIZE;
        float y = worldPixelHeight - c.y * TileMapping.TILE_SIZE;
        batch.setColor(Color.WHITE);
        sprites.shadow().draw(batch, x, y, scale);
        Sheet.Piece piece = sprites.piece(c.species, !c.isAdult(simulation.config()), c.id % 3 == 0, pose);
        if (facesLeft[slot]) {
            piece.drawMirrored(batch, x, y, scale);
        } else {
            piece.draw(batch, x, y, scale);
        }
    }
}
