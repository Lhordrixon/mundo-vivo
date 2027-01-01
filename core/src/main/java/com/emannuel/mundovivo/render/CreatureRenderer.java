package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.faction.Crowns;
import com.emannuel.mundovivo.sim.Arrows;
import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.world.TileType;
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
    private static final float STRIDE_TILES = 0.32f;

    /** Segundos em cada quadro de comer e de lutar. */
    private static final float IDLE_SECONDS = 0.7f;
    private static final float EAT_SECONDS = 0.35f;
    private static final float FIGHT_SECONDS = 0.13f;

    /** Quanto tempo, em segundos do mundo, um golpe levado fica visível. */
    private static final float HURT_SECONDS = 0.4f;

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

    /** De longe o boneco cresce menos que as casas: já é grande. */
    private static final float FAR = 0.6f;
    public static final float FAR_SCALE = VillageRenderer.FAR * FAR;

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

    /** De longe, cada pedaço de chão mostra uma pessoa só: o resto da roda está ali, mas não tampa a vila. */
    private final int[] crowdAt;
    private final int[] lostAt;
    private final int crowdWide;
    private int crowdCell;
    /** Até aqui, perto, todo mundo aparece. */
    private static final float CROWD_FROM = 0.3f;
    private static final float CROWD_FAR = 0.7f;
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
    private final Corpses corpses = new Corpses();

    // De quem morreu só resta o que se guardou no último quadro.
    private final Figure[] lastFigure;
    private final int[] lastKingdom;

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
        this.animals = new AnimalRenderer(simulation, houses.animals(), corpses, worldPixelHeight);
        this.lastFigure = new Figure[pool.capacity()];
        this.lastKingdom = new int[pool.capacity()];
        this.indoors = new boolean[pool.capacity()];
        this.hidesSomeone = new int[world.tileCount()];
        this.crowdWide = world.width() / 2 + 1;
        this.crowdAt = new int[crowdWide * (world.height() / 2 + 1)];
        this.lostAt = new int[pool.capacity()];
        this.presence = new float[pool.capacity()];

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
        float scale = Math.max(1f, minScale * FAR_SCALE);
        boolean near = minScale <= NEAR;
        frame++;
        crowdCell = minScale < CROWD_FROM ? 0 : minScale < CROWD_FAR ? 2 : 3;
        int count = pool.activeCount();
        noticeNewKingdoms();

        for (int i = 0; i < count; i++) {
            observe(pool.activeAt(i), now);
        }
        buryTheGone(now);
        // De cima para baixo: o que está na frente cobre o que está atrás.
        sortByRow(count);
        houses.prepare();
        thinTheCrowd(view, count, scale, Math.min(0.1f, Gdx.graphics.getDeltaTime()));
        houses.renderFields(batch, view, sky);
        animals.prepare();
        corpses.render(batch, view, now, scale);
        int next = 0;
        int nextAnimal = 0;
        for (int row = 0; row < rowStart.length - 1; row++) {
            // Depois da ordenação, rowStart guarda onde cada linha acaba.
            for (; next < rowStart[row]; next++) {
                Creature c = pool.activeAt(order[next]);
                if (presence[c.slot()] > 0f && isSeen(view, c, scale)) {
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
                if (isSeen(view, pool.activeAt(i), scale) && !isHidden(pool.activeAt(i))) {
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

    /** Quanto de cada um aparece, de 0 a 1: quem some na roda, ou volta dela, esmaece em vez de piscar. */
    private final float[] presence;
    private static final float FADE_SECONDS = 0.3f;
    private final Color tintNow = new Color();
    private final Color clothNow = new Color();

    /**
     * Decide, antes de desenhar, quem aparece de longe. A casa vence: quem
     * ficaria por cima dela some. No resto, cada pedaço de chão mostra um, e
     * quem já estava à vista tem a vez. Soldado em marcha, passageiro de balsa,
     * rei, quem ergue uma obra, quem foi tocado e quem está na ficha aparecem
     * sempre.
     */
    private void thinTheCrowd(View view, int count, float scale, float delta) {
        if (crowdCell > 0) {
            for (int turn = 0; turn < 3; turn++) {
                for (int i = 0; i < count; i++) {
                    Creature c = pool.activeAt(i);
                    int mine = alwaysShows(c) ? 0 : presence[c.slot()] > 0.5f ? 1 : 2;
                    if (mine == turn && isSeen(view, c, scale)) {
                        takePlace(c, turn == 0, scale);
                    }
                }
            }
        }
        float step = delta / FADE_SECONDS;
        for (int i = 0; i < count; i++) {
            int slot = pool.activeAt(i).slot();
            float wanted = lostAt[slot] == frame ? 0f : 1f;
            presence[slot] = presence[slot] < 0f ? wanted
                    : wanted > presence[slot] ? Math.min(1f, presence[slot] + step) : Math.max(wanted, presence[slot] - step);
        }
    }

    private void takePlace(Creature c, boolean always, float scale) {
        int cell = c.tileY() / crowdCell * crowdWide + c.tileX() / crowdCell;
        if (!always && (crowdAt[cell] == frame || houses.isInFrontOfAHouse(c.x, c.y, scale))) {
            lostAt[c.slot()] = frame;
        } else {
            crowdAt[cell] = frame;
        }
    }

    private boolean alwaysShows(Creature c) {
        return c.soldier || c.id == poked || c.id == watched || crowns.isKing(c)
                || labour.isAtWork(c) && labour.jobOf(c) == Labour.Job.BUILD || simulation.boats().carries(c);
    }

    private long watched = -1L;

    /** Quem está na ficha aberta aparece sempre, mesmo no meio da roda. */
    public void watch(Creature c) {
        watched = c == null ? -1L : c.id;
    }

    /** Neste quadro, a pessoa deu lugar a outra ou a uma casa. Bicho nunca: a conta é só da gente. */
    public boolean isHidden(Creature c) {
        return c.species.isPerson() && lostAt[c.slot()] == frame;
    }

    private boolean isSeen(View view, Creature c, float scale) {
        return !isIndoors(c) && view.shows(c.x * TileMapping.TILE_SIZE, worldPixelHeight - c.y * TileMapping.TILE_SIZE,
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

    /** Quem estava no quadro passado e não está mais morreu: tomba onde estava. */
    private void buryTheGone(float now) {
        for (int slot = 0; slot < seenId.length; slot++) {
            if (seenId[slot] >= 0 && !pool.isAlive(slot)) {
                bury(slot, now);
                seenId[slot] = -1L;
            }
        }
    }

    private void bury(int slot, float now) {
        int kingdom = lastKingdom[slot];
        corpses.add(lastFigure[slot], kingdom >= 0 ? kingdomColor[kingdom] : Color.LIGHT_GRAY,
                lastX[slot] * TileMapping.TILE_SIZE, worldPixelHeight - lastY[slot] * TileMapping.TILE_SIZE,
                facesLeft[slot], now);
    }

    /** O desenhista das cenas de vida deste mundo; precisa saber a altura de cada pessoa e quem está dentro de casa. */
    public LifeRenderer life(Icons icons) {
        return new LifeRenderer(simulation, icons, this, worldPixelHeight);
    }

    Figure figureOf(Creature c) {
        return c.species.isPerson() ? sprites.figure(c.species, !c.isAdult(config), c.hasIron()) : animals.figureOf(c);
    }

    /** A que distância da casa, em tiles, se entra nela, e a que distância já se saiu. */
    private static final float DOOR_TILES = 1.5f;
    private static final float YARD_TILES = 2.4f;

    /** Quem está dentro de casa, por slot: não se desenha nem se toca. */
    private final boolean[] indoors;

    public boolean isIndoors(Creature c) {
        return c.species.isPerson() && indoors[c.slot()];
    }

    /** À toa e à porta de uma casa, a pessoa entra: a vila mostra as casas, e na rua fica quem tem o que fazer. */
    private boolean staysIn(Creature c, float now) {
        int slot = c.slot();
        boolean idle = c.state == CreatureState.SLEEPING || c.state == CreatureState.WANDERING
                || c.state == CreatureState.SEEKING_MATE;
        if (!idle || c.id == poked || c.cargo != Works.Good.NONE || crowns.isKing(c) || c.reload > 0f
                || now - hurtAt[slot] < HURT_SECONDS || now - battleAt[slot] < BATTLE_SECONDS) {
            return false;
        }
        // Quem está na festa, no cortejo, na praça ou na balsa fica à vista.
        if (simulation.boats().carries(c) || simulation.customs().moodOf(c) != com.emannuel.mundovivo.sim.Customs.IDLE) {
            return false;
        }
        float reach = indoors[slot] ? YARD_TILES : DOOR_TILES;
        int around = (int) Math.ceil(reach);
        for (int y = Math.max(0, c.tileY() - around); y <= Math.min(world.height() - 1, c.tileY() + around); y++) {
            for (int x = Math.max(0, c.tileX() - around); x <= Math.min(world.width() - 1, c.tileX() + around); x++) {
                float dx = x + 0.5f - c.x;
                float dy = y + 0.5f - c.y;
                if (dx * dx + dy * dy <= reach * reach
                        && simulation.villages().villageAt(world.index(x, y)) != Villages.NONE) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Ainda é a mesma criatura, e está viva? */
    boolean isAround(Creature c) {
        return (c.species.isPerson() ? pool : simulation.wildlife().animals()).isAlive(c.slot());
    }

    /** O dedo tocou nela: dá um pulo. */
    void poke(Creature c) {
        if (!c.species.isPerson()) {
            animals.poke(c);
            return;
        }
        poked = c.id;
        pokedAt = System.nanoTime();
    }

    static final float HOP_SECONDS = 0.45f;
    private long poked = -1L;
    private long pokedAt;

    /** Altura do pulo agora, em pixels do desenho. */
    static float hop(long since) {
        return hopAt((System.nanoTime() - since) / 1e9f);
    }

    /** O mesmo, tantos segundos depois do toque. */
    static float hopAt(float seconds) {
        float t = seconds / HOP_SECONDS;
        return t >= 1f ? 0f : Math.round(9f * (float) Math.sin(t * Math.PI));
    }

    /** Compara a criatura com o quadro anterior e anota o que mudou. */
    private void observe(Creature c, float now) {
        int slot = c.slot();
        if (seenId[slot] != c.id) {
            // Slot reciclado: é outra vida, sem passado.
            if (seenId[slot] >= 0) {
                bury(slot, now);
            }
            seenId[slot] = c.id;
            indoors[slot] = false;
            presence[slot] = -1f; // ainda não foi visto: aparece, ou não, de uma vez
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
        lastFigure[slot] = sprites.figure(c.species, !c.isAdult(config), c.hasIron());
        lastKingdom[slot] = c.factionId;
        indoors[slot] = staysIn(c, now);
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

    /** A que altura voa o plumado, e quanto some do corpo de quem nada e de quem cava. */
    private static final int FLIGHT = 10;
    private static final int LOW_FLIGHT = 5;
    private static final float WING_SECONDS = 0.11f;
    private static final int SWIMMING = 6;
    private static final int DUG_IN = 5;

    private Figure.Gesture gesture;
    private int gestureFrame;

    private void draw(SpriteBatch batch, Creature c, float now, float scale) {
        int slot = c.slot();
        Figure figure = lastFigure[slot];
        float x = c.x * TileMapping.TILE_SIZE;
        float y = worldPixelHeight - c.y * TileMapping.TILE_SIZE;
        boolean left = facesLeft[slot];
        float shown = presence[slot];
        Color cloth = clothNow.set(c.factionId >= 0 ? kingdomColor[c.factionId] : Color.LIGHT_GRAY);
        cloth.a = shown;
        batch.setColor(1f, 1f, 1f, shown);
        TileType ground = world.tileAtUnsafe(c.tileX(), c.tileY());
        boolean flies = c.species == Species.FEATHERED && c.isAdult(config)
                && (!ground.walkable() || now - movedAt[slot] < STILL_SECONDS && !labour.isAtWork(c));
        boolean aboard = simulation.boats().carries(c);
        if (aboard) {
            y += LifeRenderer.DECK * scale; // de pé no convés, não dentro d'água
        }
        if ((!ground.walkable() || flies) && !aboard) {
            if (c.species == Species.FEATHERED) {
                figure.shadow().draw(batch, x, y, scale);
                y += ((ground.walkable() ? LOW_FLIGHT : FLIGHT) + Math.round(1.5f * (float) Math.sin(now * 5f + slot))) * scale;
                sprites.wings((int) (now / WING_SECONDS + slot)).draw(batch, x, y, scale);
            } else {
                boolean digs = c.species == Species.DELVER;
                float jump = c.id == poked ? hop(pokedAt) * scale : 0f;
                figure.drawSunk(batch, Figure.Gesture.WALK, (int) (walked[slot] / STRIDE_TILES), x, y + jump, scale, left,
                        cloth, digs ? DUG_IN : SWIMMING);
                (digs ? sprites.burrow((int) (walked[slot] / STRIDE_TILES)) : sprites.waterline((int) (now * 3f) + slot))
                        .draw(batch, x, y, scale);
                return;
            }
        } else {
            figure.shadow().draw(batch, x, y, scale);
        }
        if (c.id == poked) {
            y += hop(pokedAt) * scale;
        }
        if (c.state == CreatureState.WANDERING && !aboard
                && simulation.customs().moodOf(c) == com.emannuel.mundovivo.sim.Customs.FEASTING) {
            // Na festa se dança: um pulinho no compasso, cada um no seu tempo.
            y += Math.round(Math.abs((float) Math.sin(now * 7f + slot * 1.3f)) * 3f) * scale;
        }
        if (c.state == CreatureState.SLEEPING) {
            figure.draw(batch, Figure.Gesture.DIE, 1, x, y, scale, left, tintNow.set(1f, 1f, 1f, shown), cloth);
            return;
        }
        choose(c, now);
        boolean hurt = now - hurtAt[slot] < HURT_SECONDS;
        tintNow.set(hurt ? HURT : Color.WHITE).a = shown;
        figure.draw(batch, gesture, gestureFrame, x, y, scale, left, tintNow, hurt ? tintNow : cloth);
        batch.setColor(1f, 1f, 1f, shown);
        float side = left ? -scale : scale;
        if (gesture == Figure.Gesture.WORK) {
            int down = gestureFrame & 1;
            Sheet.Piece tool = sprites.tool(labour.jobOf(c), down == 1, c.hasIron());
            if (tool != null && c.isAdult(config)) {
                Figure.place(batch, tool, x + CreatureSprites.HAND_X[down] * side,
                        y + CreatureSprites.HAND_Y[down] * scale, scale, left);
            }
        }
        float head = y + (figure.tall - 1) * scale;
        if (c.cargo != Works.Good.NONE && !labour.isAtWork(c)) {
            Sheet.Piece load = sprites.cargo(c.cargo);
            Figure.place(batch, load, x, head - scale, scale, left);
            head += (load.height() - 3) * scale;
        }
        if (crowns.isKing(c)) {
            Figure.place(batch, sprites.crown(), x, head - 2f * scale, scale, left); // por cima da carga
        }
        batch.setColor(Color.WHITE);
    }

    /** O que a pessoa está fazendo, e em que quadro. */
    private void choose(Creature c, float now) {
        int slot = c.slot();
        if (now - foughtAt[slot] < HURT_SECONDS) {
            show(Figure.Gesture.ACT, (now + slot * 0.07f) / FIGHT_SECONDS);
        } else if (c.reload > Arrows.LOOK_SECONDS) {
            // A corda puxada é o que vem antes do tiro; logo depois dele, o arco descansa.
            show(Figure.Gesture.SHOOT, c.reload < BOW_DRAWN_SECONDS ? 1 : 0);
        } else if (labour.isAtWork(c) && labour.jobOf(c) != Labour.Job.LEARN) {
            show(Figure.Gesture.WORK, (now + slot * 0.11f) / WORK_SECONDS);
        } else if (now - movedAt[slot] < STILL_SECONDS) {
            show(Figure.Gesture.WALK, walked[slot] / STRIDE_TILES);
        } else if (c.state == CreatureState.EATING) {
            show(Figure.Gesture.EAT, (now + slot * 0.13f) / EAT_SECONDS);
        } else {
            show(Figure.Gesture.STAND, (now + slot * 0.17f) / IDLE_SECONDS);
        }
    }

    private void show(Figure.Gesture next, float frame) {
        gesture = next;
        gestureFrame = (int) frame;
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
                worldPixelHeight - c.y * TileMapping.TILE_SIZE + lastFigure[slot].tall * scale + bob, scale);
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
