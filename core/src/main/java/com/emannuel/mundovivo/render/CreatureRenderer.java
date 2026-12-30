package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.emannuel.mundovivo.render.CreatureSprites.Pose;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;

/**
 * Desenha as criaturas por cima do terreno, como bonequinhos animados.
 *
 * <p>A roupa tem a cor do reino. O que cada um faz se vê pelo gesto: anda,
 * come com a fruta na mão, golpeia com a arma. Quem procura par leva um
 * coração, e quem está faminto, uma tigela vazia. É forma, e não só cor.
 *
 * <p>A simulação não sabe que é desenhada. Direção, passo e luta são
 * deduzidos aqui, comparando cada criatura com o quadro anterior. O relógio
 * da animação é o do mundo: com o jogo pausado, todos param.
 */
public final class CreatureRenderer {

    /** Tiles andados entre um pé e o outro. */
    private static final float STRIDE_TILES = 0.45f;

    /** Segundos em cada quadro de comer e de lutar. */
    private static final float EAT_SECONDS = 0.35f;
    private static final float FIGHT_SECONDS = 0.22f;

    /** Quanto tempo, em segundos do mundo, um golpe levado fica visível. */
    private static final float HURT_SECONDS = 0.25f;

    /** Quem parou há menos que isto ainda está com o passo no ar. */
    private static final float STILL_SECONDS = 0.12f;

    /** Fome a partir da qual a tigela vazia aparece. */
    private static final float VERY_HUNGRY = 0.8f;

    /** Quantas vezes maior que o mínimo o boneco precisa estar para ter ícone. */
    private static final float ICON_ZOOM = 1.5f;

    private static final float NEVER = -1000f;

    private static final Color HURT = new Color(1f, 0.45f, 0.45f, 1f);

    private final CreatureSprites sprites;
    private final Simulation simulation;
    private final CreaturePool pool;
    private final CreatureConfig config;
    private final float worldPixelHeight;
    private Color[] kingdomColor = new Color[0];

    // Memória do quadro anterior, por slot do pool.
    private final long[] seenId;
    private final float[] lastX;
    private final float[] lastY;
    private final float[] lastHealth;
    private final float[] walked;
    private final float[] movedAt;
    private final float[] foughtAt;
    private final float[] hurtAt;
    private final boolean[] facesLeft;

    /** Criaturas ordenadas de cima para baixo no mapa. */
    private final int[] order;
    private final int[] rowStart;

    private final VillageRenderer houses;

    public CreatureRenderer(WorldRenderer worldRenderer, VillageRenderer houses, Simulation simulation) {
        this.houses = houses;
        this.sprites = houses.people();
        this.simulation = simulation;
        this.pool = simulation.creatures();
        this.config = simulation.config();
        this.worldPixelHeight = worldRenderer.worldPixelHeight();

        int capacity = pool.capacity();
        seenId = new long[capacity];
        java.util.Arrays.fill(seenId, -1L);
        lastX = new float[capacity];
        lastY = new float[capacity];
        lastHealth = new float[capacity];
        walked = new float[capacity];
        movedAt = new float[capacity];
        foughtAt = new float[capacity];
        hurtAt = new float[capacity];
        facesLeft = new boolean[capacity];
        order = new int[capacity];
        rowStart = new int[simulation.world().height() + 1];
    }

    /**
     * @param minScale menor tamanho, em unidades de mundo, de um pixel do
     *                 desenho. Com o mapa afastado, o boneco para de encolher
     *                 aqui: de longe ainda se vê onde tem gente
     */
    public void render(SpriteBatch batch, View view, float minScale) {
        float now = simulation.elapsedSeconds();
        float scale = Math.max(1f, minScale);
        int count = pool.activeCount();
        noticeNewKingdoms();

        for (int i = 0; i < count; i++) {
            observe(pool.activeAt(i), now);
        }
        // De cima para baixo: o que está na frente cobre o que está atrás.
        sortByRow(count);
        houses.prepare();
        int next = 0;
        for (int row = 0; row < rowStart.length - 1; row++) {
            houses.renderRow(batch, view, row, minScale);
            // Depois da ordenação, rowStart guarda onde cada linha acaba.
            for (; next < rowStart[row]; next++) {
                Creature c = pool.activeAt(order[next]);
                if (isSeen(view, c, scale)) {
                    draw(batch, c, now, scale);
                }
            }
        }
        if (minScale * ICON_ZOOM <= 1f) {
            for (int i = 0; i < count; i++) {
                if (isSeen(view, pool.activeAt(i), scale)) {
                    drawIcon(batch, pool.activeAt(i), now, scale);
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    private boolean isSeen(View view, Creature c, float scale) {
        return view.shows(c.x * TileMapping.TILE_SIZE, worldPixelHeight - c.y * TileMapping.TILE_SIZE,
                VillageRenderer.OVERHANG * scale);
    }

    /** Um poder pode fundar um reino no meio do jogo. */
    private void noticeNewKingdoms() {
        int known = kingdomColor.length;
        int total = simulation.factions().factionCount();
        if (known < total) {
            kingdomColor = java.util.Arrays.copyOf(kingdomColor, total);
            for (int i = known; i < total; i++) {
                kingdomColor[i] = new Color(simulation.factions().colorOf(i));
            }
        }
    }

    /** Compara a criatura com o quadro anterior e anota o que mudou. */
    private void observe(Creature c, float now) {
        int slot = c.slot();
        if (seenId[slot] != c.id) {
            // Slot reciclado: é outra vida, sem passado.
            seenId[slot] = c.id;
            walked[slot] = 0f;
            movedAt[slot] = NEVER;
            foughtAt[slot] = NEVER;
            hurtAt[slot] = NEVER;
            facesLeft[slot] = (c.id & 1L) == 0L;
        } else {
            float dx = c.x - lastX[slot];
            float dy = c.y - lastY[slot];
            if (dx != 0f || dy != 0f) {
                walked[slot] += (float) Math.sqrt(dx * dx + dy * dy);
                movedAt[slot] = now;
            }
            if (c.health < lastHealth[slot]) {
                if (Creature.CAUSE_COMBAT.equals(c.lastDamageCause)) {
                    foughtAt[slot] = now;
                } else if (Creature.CAUSE_LIGHTNING.equals(c.lastDamageCause)) {
                    hurtAt[slot] = now;
                }
            }
            if (now - foughtAt[slot] < HURT_SECONDS) {
                faceNearestRival(c);
            } else if (Math.abs(dx) > Math.abs(dy) * 0.2f) {
                facesLeft[slot] = dx < 0f;
            }
        }
        lastX[slot] = c.x;
        lastY[slot] = c.y;
        lastHealth[slot] = c.health;
    }

    /** Só quem está lutando procura, então a varredura é de poucos. */
    private void faceNearestRival(Creature c) {
        float best = Float.MAX_VALUE;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature other = pool.activeAt(i);
            if (other.factionId == c.factionId) {
                continue;
            }
            float dx = other.x - c.x;
            float dy = other.y - c.y;
            float squared = dx * dx + dy * dy;
            if (squared < best) {
                best = squared;
                facesLeft[c.slot()] = dx < 0f;
            }
        }
    }

    /** Ordenação por contagem das linhas do mapa: O(criaturas + linhas), sem alocar. */
    private void sortByRow(int count) {
        java.util.Arrays.fill(rowStart, 0);
        for (int i = 0; i < count; i++) {
            rowStart[rowOf(i) + 1]++;
        }
        for (int row = 1; row < rowStart.length; row++) {
            rowStart[row] += rowStart[row - 1];
        }
        for (int i = 0; i < count; i++) {
            order[rowStart[rowOf(i)]++] = i;
        }
    }

    private int rowOf(int activeIndex) {
        return Math.max(0, Math.min(rowStart.length - 2, pool.activeAt(activeIndex).tileY()));
    }

    private void draw(SpriteBatch batch, Creature c, float now, float scale) {
        int slot = c.slot();
        boolean child = !c.isAdult(config);
        Pose pose = poseOf(c, now);
        float width = CreatureSprites.WIDTH * scale;
        float height = CreatureSprites.HEIGHT * scale;
        float left = c.x * TileMapping.TILE_SIZE - width * 0.5f;
        float bottom = worldPixelHeight - c.y * TileMapping.TILE_SIZE
                - CreatureSprites.ANCHOR * scale;
        if (facesLeft[slot]) {
            left += width; // largura negativa espelha
            width = -width;
        }

        boolean hurt = now - hurtAt[slot] < HURT_SECONDS;
        batch.setColor(hurt ? HURT : Color.WHITE);
        batch.draw(sprites.body(c.species, child, pose), left, bottom, width, height);
        batch.setColor(hurt ? HURT : c.factionId >= 0 ? kingdomColor[c.factionId] : Color.LIGHT_GRAY);
        batch.draw(sprites.clothes(c.species, child, pose), left, bottom, width, height);
    }

    private Pose poseOf(Creature c, float now) {
        int slot = c.slot();
        if (now - foughtAt[slot] < HURT_SECONDS) {
            return alternate(now + slot * 0.07f, FIGHT_SECONDS) ? Pose.FIGHT_B : Pose.FIGHT_A;
        }
        if (now - movedAt[slot] < STILL_SECONDS) {
            return alternate(walked[slot], STRIDE_TILES) ? Pose.STEP_B : Pose.STEP_A;
        }
        if (c.state == CreatureState.EATING) {
            return alternate(now + slot * 0.13f, EAT_SECONDS) ? Pose.EAT_B : Pose.EAT_A;
        }
        return Pose.STAND;
    }

    private static boolean alternate(float value, float period) {
        return ((int) (value / period) & 1) == 1;
    }

    private void drawIcon(SpriteBatch batch, Creature c, float now, float scale) {
        TextureRegion icon;
        if (c.hunger >= VERY_HUNGRY) {
            icon = sprites.hunger();
        } else if (c.state == CreatureState.SEEKING_MATE) {
            icon = sprites.heart();
        } else {
            return;
        }
        float bob = alternate(now + c.slot() * 0.19f, 0.5f) ? scale : 0f;
        float width = icon.getRegionWidth() * scale;
        batch.setColor(Color.WHITE);
        batch.draw(icon,
                c.x * TileMapping.TILE_SIZE - width * 0.5f,
                worldPixelHeight - c.y * TileMapping.TILE_SIZE
                        + (CreatureSprites.HEIGHT - CreatureSprites.ANCHOR) * scale + bob,
                width, icon.getRegionHeight() * scale);
    }
}
