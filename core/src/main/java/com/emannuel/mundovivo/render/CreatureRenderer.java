package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.render.CreatureSprites.Pose;
import com.emannuel.mundovivo.sim.faction.Crowns;
import com.emannuel.mundovivo.sim.Arrows;
import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.World;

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

    private static final float WORK_SECONDS = 0.3f;

    /** Quanto tempo o balão fica quando alguém começa outra coisa. */
    private static final float BALLOON_SECONDS = 2.5f;
    /** Quem atirou ou apanhou há menos que isto ainda está na luta. */
    private static final float BATTLE_SECONDS = 3f;

    /** Fome a partir da qual a tigela vazia aparece. */
    private static final float VERY_HUNGRY = 0.8f;

    /** Quantas vezes maior que o mínimo o boneco precisa estar para ter ícone. */
    private static final float ICON_ZOOM = 1.5f;

    private static final float NEVER = -1000f;

    /** Até esta escala vale redesenhar as copas na frente de alguém. */
    private static final float NEAR = 1.3f;

    /** Quanto de uma copa se vê quando há alguém atrás dela. */
    private static final float SEE_THROUGH = 0.55f;

    private static final float BOW_DRAWN_SECONDS = 1.2f;
    private static final Color HURT = new Color(1f, 0.45f, 0.45f, 1f);

    private final CreatureSprites sprites;
    private final Simulation simulation;
    private final Labour labour;
    private final Crowns crowns;
    private final CreaturePool pool;
    private final CreatureConfig config;
    private final float worldPixelHeight;
    private final TerrainPainter painter;
    private final World world;

    /** Quadro em que alguém passou atrás deste tile: a copa dele é redesenhada. */
    private final int[] hidesSomeone;
    private int frame;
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
    private final String[][] thought;
    private final float[] thoughtAt;
    private final float[] battleAt;
    /** O último quadro em que o lugar teve balão em cima. */
    private final int[] balloonIn;
    private int balloonFrame;

    /** Criaturas ordenadas de cima para baixo no mapa. */
    private final int[] order;
    private final int[] rowStart;

    private final VillageRenderer houses;
    private final AnimalRenderer animals;

    public CreatureRenderer(WorldRenderer worldRenderer, VillageRenderer houses, Simulation simulation) {
        this.houses = houses;
        this.sprites = houses.people();
        this.simulation = simulation;
        this.labour = simulation.labour();
        this.crowns = simulation.crowns();
        this.pool = simulation.creatures();
        this.config = simulation.config();
        this.worldPixelHeight = worldRenderer.worldPixelHeight();
        this.painter = worldRenderer.painter();
        this.world = simulation.world();
        this.animals = new AnimalRenderer(simulation, houses.animals(), worldPixelHeight);
        this.hidesSomeone = new int[world.tileCount()];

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
        thought = new String[capacity][];
        thoughtAt = new float[capacity];
        battleAt = new float[capacity];
        balloonIn = new int[simulation.world().tileCount()];
        order = new int[capacity];
        rowStart = new int[simulation.world().height() + 2];
    }

    /**
     * @param minScale menor tamanho, em unidades de mundo, de um pixel do
     *                 desenho. Com o mapa afastado, o boneco para de encolher
     *                 aqui: de longe ainda se vê onde tem gente
     */
    public void render(SpriteBatch batch, View view, SkyRenderer sky, float minScale) {
        float now = simulation.elapsedSeconds();
        float scale = Math.max(1f, minScale * VillageRenderer.FAR);
        boolean near = minScale <= NEAR;
        frame++;
        int count = pool.activeCount();
        noticeNewKingdoms();

        for (int i = 0; i < count; i++) {
            observe(pool.activeAt(i), now);
        }
        // De cima para baixo: o que está na frente cobre o que está atrás.
        sortByRow(count);
        houses.prepare();
        houses.renderFields(batch, view, sky);
        animals.prepare();
        int next = 0;
        int nextAnimal = 0;
        for (int row = 0; row < rowStart.length - 1; row++) {
            // Depois da ordenação, rowStart guarda onde cada linha acaba.
            for (; next < rowStart[row]; next++) {
                Creature c = pool.activeAt(order[next]);
                if (isSeen(view, c, scale)) {
                    draw(batch, c, now, scale);
                    if (near) {
                        markCrowns(c);
                    }
                }
            }
            for (; nextAnimal < animals.endOf(row); nextAnimal++) {
                Creature c = animals.at(nextAnimal);
                if (isSeen(view, c, scale)) {
                    animals.draw(batch, c, scale);
                    if (near) {
                        markCrowns(c);
                    }
                }
            }
            if (row < world.height()) {
                houses.renderRow(batch, view, sky, row, minScale);
                if (near) {
                    drawCrowns(batch, view, sky, row);
                }
            }
        }
        if (minScale * ICON_ZOOM <= 1f) {
            balloonFrame++;
            for (int i = 0; i < count; i++) {
                if (isSeen(view, pool.activeAt(i), scale)) {
                    drawIcon(batch, pool.activeAt(i), now, scale);
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** As árvores em volta, na frente desta pessoa, podem tapá-la. */
    private void markCrowns(Creature c) {
        for (int y = c.tileY(); y <= Math.min(world.height() - 1, c.tileY() + TerrainPainter.REACH_UP - 1); y++) {
            for (int x = Math.max(0, c.tileX() - 1); x <= Math.min(world.width() - 1, c.tileX() + 1); x++) {
                hidesSomeone[world.index(x, y)] = frame;
            }
        }
    }

    /**
     * O mapa já tem as árvores pintadas, por baixo de todo mundo. Aqui voltam
     * só as que estão na frente de alguém, meio transparentes: a pessoa entra
     * na mata sem sumir.
     */
    private void drawCrowns(SpriteBatch batch, View view, SkyRenderer sky, int row) {
        int from = Math.max(0, view.firstColumn());
        int to = Math.min(world.width() - 1, view.lastColumn());
        batch.setColor(sky.nature(SEE_THROUGH));
        for (int x = from; x <= to; x++) {
            if (hidesSomeone[world.index(x, row)] == frame) {
                int thing = painter.thingIndexAt(x, row);
                if (thing >= 0) {
                    houses.flora(thing).draw(batch, painter.footX(x, row) + 0.5f,
                            worldPixelHeight - painter.footY(x, row) - 0.5f, 1f);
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
                kingdomColor[i] = KingdomColor.of(simulation.factions(), i);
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
            thought[slot] = null;
            battleAt[slot] = -BATTLE_SECONDS;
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
                } else if (!Creature.CAUSE_STARVATION.equals(c.lastDamageCause)
                        && !Creature.CAUSE_HAZARDOUS_TERRAIN.equals(c.lastDamageCause)
                        && !Creature.CAUSE_WOLF.equals(c.lastDamageCause)) {
                    hurtAt[slot] = now;
                }
            }
            if (now - foughtAt[slot] < HURT_SECONDS || c.reload > Arrows.LOOK_SECONDS) {
                faceNearestRival(c);
                battleAt[slot] = now;
            } else if (Math.abs(dx) > Math.abs(dy) * 0.2f) {
                facesLeft[slot] = dx < 0f;
            }
            if (labour.isAtWork(c) && c.targetTile >= 0) {
                facesLeft[slot] = c.targetTile % world.width() + 0.5f < c.x;
            }
        }
        String[] thinking = thoughtOf(c);
        if (thinking != thought[slot]) {
            thought[slot] = thinking;
            thoughtAt[slot] = now;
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

    /**
     * O pé de uma casa ou árvore fica do meio para baixo do tile. Quem está
     * acima do meio vem antes delas; quem está abaixo, com a linha seguinte.
     */
    private int rowOf(int activeIndex) {
        return Math.max(0, Math.min(rowStart.length - 2, Math.round(pool.activeAt(activeIndex).y)));
    }

    /** Altura da cabeça, em pixels do boneco: onde a coroa assenta. */
    private static final float CROWN_ON_ADULT = 6f;
    private static final float CROWN_ON_CHILD = 4f;
    private static final float CROWN_ON_CARGO = 9f;

    private void draw(SpriteBatch batch, Creature c, float now, float scale) {
        int slot = c.slot();
        boolean child = !c.isAdult(config);
        Pose pose = poseOf(c, now);
        float x = c.x * TileMapping.TILE_SIZE;
        float y = worldPixelHeight - c.y * TileMapping.TILE_SIZE;
        boolean hurt = now - hurtAt[slot] < HURT_SECONDS;
        batch.setColor(Color.WHITE);
        sprites.shadow().draw(batch, x, y, scale);
        if (c.state == CreatureState.SLEEPING) {
            float lying = y + 2f * scale;
            sprites.body(c.species, child, Pose.STAND).drawLying(batch, x, lying, scale);
            batch.setColor(c.factionId >= 0 ? kingdomColor[c.factionId] : Color.LIGHT_GRAY);
            sprites.clothes(c.species, child, Pose.STAND).drawLying(batch, x, lying, scale);
            batch.setColor(Color.WHITE);
            return;
        }
        batch.setColor(hurt ? HURT : Color.WHITE);
        place(batch, sprites.body(c.species, child, pose, c.hasIron()), x, y, scale, facesLeft[slot]);
        batch.setColor(hurt ? HURT : c.factionId >= 0 ? kingdomColor[c.factionId] : Color.LIGHT_GRAY);
        place(batch, sprites.clothes(c.species, child, pose), x, y, scale, facesLeft[slot]);
        batch.setColor(Color.WHITE);
        if (labour.isAtWork(c)) {
            place(batch, sprites.tool(labour.jobOf(c), pose == Pose.WORK_B, c.hasIron()), x, y, scale, facesLeft[slot]);
        } else if (c.cargo != Works.Good.NONE) {
            place(batch, sprites.cargo(c.cargo), x, y, scale, facesLeft[slot]);
        }
        if (crowns.isKing(c)) {
            // Por cima da carga, que também vai na cabeça.
            float head = child ? CROWN_ON_CHILD : c.cargo != Works.Good.NONE ? CROWN_ON_CARGO : CROWN_ON_ADULT;
            place(batch, sprites.crown(), x, y + head * scale, scale, facesLeft[slot]);
        }
    }

    private static void place(SpriteBatch batch, Sheet.Piece piece, float x, float y, float scale, boolean left) {
        if (left) {
            piece.drawMirrored(batch, x, y, scale);
        } else {
            piece.draw(batch, x, y, scale);
        }
    }

    private Pose poseOf(Creature c, float now) {
        int slot = c.slot();
        if (now - foughtAt[slot] < HURT_SECONDS) {
            return alternate(now + slot * 0.07f, FIGHT_SECONDS) ? Pose.FIGHT_B : Pose.FIGHT_A;
        }
        if (c.reload > Arrows.LOOK_SECONDS) {
            // A corda puxada é o que vem antes do tiro; logo depois dele, o arco descansa.
            return c.reload < BOW_DRAWN_SECONDS ? Pose.SHOOT_B : Pose.SHOOT_A;
        }
        if (labour.isAtWork(c) && labour.jobOf(c) != Labour.Job.LEARN) {
            return alternate(now + slot * 0.11f, WORK_SECONDS) ? Pose.WORK_B : Pose.WORK_A;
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
        int slot = c.slot();
        if (now - battleAt[slot] < BATTLE_SECONDS) {
            return; // na luta, o balão taparia o gesto
        }
        // Fome grande é sempre dita; o resto, só quando a pessoa muda de ideia.
        if (thought[slot] == null || thought[slot] != WorkArt.BOWL && now - thoughtAt[slot] > BALLOON_SECONDS) {
            return;
        }
        if (!isRoomForBalloon(c.tileX(), c.tileY())) {
            return;
        }
        float bob = alternate(now + slot * 0.19f, 0.5f) ? scale : 0f;
        batch.setColor(Color.WHITE);
        sprites.balloon(thought[slot]).draw(batch, c.x * TileMapping.TILE_SIZE,
                worldPixelHeight - c.y * TileMapping.TILE_SIZE + CreatureSprites.HEIGHT * scale + bob, scale);
    }

    /** Numa roda de gente basta um balão: empilhados, ninguém lê nenhum e eles tapam a cena. */
    private boolean isRoomForBalloon(int x, int y) {
        if (balloonIn[world.index(x, y)] == balloonFrame) {
            return false;
        }
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (world.inBounds(x + dx, y + dy)) {
                    balloonIn[world.index(x + dx, y + dy)] = balloonFrame;
                }
            }
        }
        return true;
    }

    /** O que a pessoa tem na cabeça, como desenho; nulo quando passeia. */
    private String[] thoughtOf(Creature c) {
        if (c.hunger >= VERY_HUNGRY) {
            return WorkArt.BOWL;
        }
        switch (c.state) {
            case SEEKING_MATE: return WorkArt.HEART;
            case MARCHING:     return WorkArt.SPEAR;
            case SLEEPING:     return WorkArt.SLEEP;
            default:           break;
        }
        switch (labour.jobOf(c)) {
            case CHOP:  return WorkArt.AXE;
            case MINE:  return WorkArt.PICK;
            case ARM:   return WorkArt.HELMET;
            case SOW:   return WorkArt.SPROUT;
            case REAP:  return WorkArt.WHEAT;
            case BUILD: return WorkArt.HAMMER;
            case FORGE: return WorkArt.ANVIL;
            case LEARN: return WorkArt.EYE;
            case CARRY: return WorkArt.LOAD;
            default:    return null;
        }
    }
}
