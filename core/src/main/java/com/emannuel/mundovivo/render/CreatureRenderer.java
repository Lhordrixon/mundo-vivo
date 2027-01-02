package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Crowns;
import com.emannuel.mundovivo.sim.Arrows;
import com.emannuel.mundovivo.sim.Customs;
import com.emannuel.mundovivo.sim.Fire;
import com.emannuel.mundovivo.sim.Forces;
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

import java.util.Arrays;

/**
 * Desenha as criaturas por cima do terreno, como bonequinhos animados.
 *
 * <p>A roupa tem a cor do reino. O que cada um faz se vê pelo gesto: anda,
 * planta, racha lenha, martela a obra, conversa, foge. Cada ofício tem o
 * compasso dele em {@link Trade}. Só vira balão o que não tem gesto: quem
 * procura par leva um coração, e quem está faminto, uma tigela vazia.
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
    private static final float HURT_SECONDS = 0.15f;

    /** Quem parou há menos que isto ainda está com o passo no ar. */
    private static final float STILL_SECONDS = 0.12f;

    private static final float TALK_SECONDS = 0.38f;
    private static final float POINT_SECONDS = 0.35f;
    private static final float DANCE_SECONDS = 0.22f;

    /** Até esta distância do lugar, em tiles, quem não fugiu ainda para e aponta o meteoro. */
    private static final float SEES_METEOR_TILES = 20f;
    /** Daqui até a cratera é luto; mais longe, é espanto. */
    private static final float MOURNS_TILES = 8f;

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

    private static final float BOW_DRAWN_SECONDS = 1.2f;
    private static final Color HURT = new Color(1f, 0.68f, 0.68f, 1f);

    private final CreatureSprites sprites;
    private final Simulation simulation;
    private final Labour labour;
    private final Crowns crowns;
    private final CreaturePool pool;
    private final CreatureConfig config;
    private final float worldPixelHeight;
    private final World world;

    private int frame;

    /** Cada pedaço de chão mostra uma pessoa só: o resto da roda está ali. */
    private final int[] crowdAt;
    private final float[] crowdX;
    private final float[] crowdY;
    private final float[] crowdTalk;
    private final int[] lostAt;
    private final float[] lostSince;
    private static final float AWAY_SECONDS = 1.5f;
    private static final float BUSY_AWAY_SECONDS = 0.3f;
    private final int crowdWide;
    private boolean crowded;
    private static final float CROWD_FROM = 0.7f;
    private static final int CROWD_CELL = 2;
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
        this.world = simulation.world();
        this.animals = new AnimalRenderer(simulation, houses.animals(), corpses, worldPixelHeight);
        this.lastFigure = new Figure[pool.capacity()];
        this.lastKingdom = new int[pool.capacity()];
        this.indoors = new boolean[pool.capacity()];
        this.trade = new Labour.Job[pool.capacity()];
        java.util.Arrays.fill(trade, Labour.Job.NONE);
        this.tradeOwner = new long[pool.capacity()];
        this.crowdWide = world.width() + 1;
        this.crowdAt = new int[crowdWide * (world.height() + 1)];
        this.crowdX = new float[crowdAt.length];
        this.crowdY = new float[crowdAt.length];
        this.crowdTalk = new float[crowdAt.length];
        this.chatStep = new float[pool.capacity()];
        this.listened = new boolean[pool.capacity()];
        this.lostAt = new int[pool.capacity()];
        this.rank = new byte[pool.capacity()];
        this.wasSeen = new boolean[pool.capacity()];
        this.beastLost = new int[simulation.wildlife().animals().capacity()];
        Arrays.fill(beastLost, -1);
        this.lostSince = new float[pool.capacity()];
        Arrays.fill(lostSince, -AWAY_SECONDS);
        this.presence = new float[pool.capacity()];

        int capacity = pool.capacity();
        seenId = new long[capacity];
        java.util.Arrays.fill(seenId, -1L);
        lastX = new float[capacity];
        lastY = new float[capacity];
        lastHealth = new float[capacity];
        walked = new float[capacity];
        movedAt = new float[capacity];
        watered = new int[capacity];
        foughtAt = new float[capacity];
        hurtAt = new float[capacity];
        facesLeft = new boolean[capacity];
        walled = new boolean[simulation.world().tileCount()];
        beside = new byte[simulation.world().tileCount()];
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
        frame++;
        crowded = minScale >= CROWD_FROM;
        int count = pool.activeCount();
        noticeNewKingdoms();

        for (int i = 0; i < count; i++) {
            observe(pool.activeAt(i), now);
        }
        before = lastNow;
        lastNow = now;
        buryTheGone(now);
        noticeWalls();
        // De cima para baixo: o que está na frente cobre o que está atrás.
        sortByRow(count);
        houses.prepare();
        thinTheCrowd(view, count, scale, Math.min(0.1f, Gdx.graphics.getDeltaTime()));
        animals.prepare();
        thinTheHerds(view, scale);
        corpses.render(batch, view, now, scale);
        int next = 0;
        int nextAnimal = 0;
        for (int row = 0; row < rowStart.length - 1; row++) {
            // Depois da ordenação, rowStart guarda onde cada linha acaba.
            for (; next < rowStart[row]; next++) {
                Creature c = pool.activeAt(order[next]);
                if (presence[c.slot()] > 0f && isSeen(view, c, scale)) {
                    draw(batch, c, now, scale);
                }
            }
            for (; nextAnimal < animals.endOf(row); nextAnimal++) {
                Creature c = animals.at(nextAnimal);
                if (isSeen(view, c, scale) && beastLost[c.slot()] != frame) {
                    animals.draw(batch, c, scale);
                }
            }
            if (row < world.height()) {
                if (between != null) {
                    between.renderRow(batch, view, scale, row);
                }
                houses.renderRow(batch, view, sky, row, minScale);
            }
        }
        if (minScale * ICON_ZOOM <= 1f) {
            balloonFrame++;
            spoken = 0;
            corpses.renderSigns(batch, view, now, scale);
            for (int pass = 0; pass < 2; pass++) { // primeiro quem conversa: sem o balão, são dois parados
                for (int i = 0; i < count; i++) {
                    Creature c = pool.activeAt(i);
                    if (simulation.isTalking(c) == (pass == 0) && isSeen(view, c, scale) && view.shows(c.x * TileMapping.TILE_SIZE, worldPixelHeight - c.y * TileMapping.TILE_SIZE, 0f) && !isHidden(c) && presence[c.slot()] > 0.5f) {
                        drawIcon(batch, c, now, scale);
                    }
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** O que passa no meio das casas e da gente, linha por linha. */
    private LifeRenderer between;

    /** Quanto de cada um aparece, de 0 a 1: quem some na roda, ou volta dela, esmaece em vez de piscar. */
    private final float[] presence;
    private static final float FADE_SECONDS = 0.1f;
    private final Color tintNow = new Color();
    private final Color clothNow = new Color();

    /**
     * Decide, antes de desenhar, quem aparece: cada pedaço de chão mostra um,
     * e quem já estava à vista tem a vez. De perto, só some quem está em cima
     * do outro. Passageiro de balsa,
     * rei, quem foi tocado e quem está na ficha aparecem
     * sempre.
     */
    private void thinTheCrowd(View view, int count, float scale, float delta) {
        for (int f = 0; f < Customs.FUNERALS && !crowded; f++) {
            if (simulation.customs().isFuneral(f) && simulation.customs().funeralStage(f) == Customs.WALK) {
                keepPlace(simulation.customs().funeralX(f) - 1f, simulation.customs().funeralY(f));
                keepPlace(simulation.customs().funeralX(f) + 1f, simulation.customs().funeralY(f));
            }
        }
        for (int i = 0; i < count; i++) {
            Creature c = pool.activeAt(i);
            rank[c.slot()] = !isSeen(view, c, scale) ? NOT_SEEN : (byte) rankOf(c);
        }
        for (int turn = 0; turn < NOT_SEEN; turn++) {
            for (int i = 0; i < count; i++) {
                Creature c = pool.activeAt(i);
                if (rank[c.slot()] == turn) {
                    // Quem está à vista só sai se ficar mesmo em cima de outro; quem está fora só volta se houver folga.
                    takePlace(c, turn == 0, turn < NOT_SEEN - 1 ? (crowded ? 0.7f : 0.95f) : crowded ? 1.25f : 1.4f);
                }
            }
        }
        float step = delta / FADE_SECONDS;
        for (int i = 0; i < count; i++) {
            int slot = pool.activeAt(i).slot();
            float wanted = lostAt[slot] == frame ? 0f : 1f;
            wasSeen[slot] = rank[slot] != NOT_SEEN;
            if (wanted == 0f) {
                lostSince[slot] = before;
            } else if (presence[slot] == 0f && before - lostSince[slot] < (rank[slot] <= 2 ? BUSY_AWAY_SECONDS : AWAY_SECONDS)) {
                wanted = 0f; // quem saiu demora a voltar: piscando, a rua parecia cheia de fantasmas
            }
            presence[slot] = presence[slot] < 0f ? wanted
                    : wanted > presence[slot] ? Math.min(1f, presence[slot] + step) : Math.max(wanted, presence[slot] - step);
        }
    }

    /**
     * Quem tem a vez num pedaço de chão. Quem já tinha o lugar no quadro
     * passado fica com ele: trocando de dono a cada quadro, numa roda cheia
     * ninguém ficava o bastante para aparecer, e a praça parecia vazia.
     */
    private int rankOf(Creature c) {
        int slot = c.slot();
        if (alwaysShows(c)) {
            return 0;
        }
        boolean held = lostAt[slot] < frame - 1 && wasSeen[slot];
        if (isBusy(c)) {
            return held ? 1 : 2;
        }
        return presence[slot] > 0.5f || c.soldier ? 3 : held ? 4 : 5;
    }

    /** Trabalha, ergue, conversa ou olha a cratera: tem a vez de quem só passa. */
    private boolean isBusy(Creature c) {
        return labour.isAtWork(c) || simulation.raises(c) >= 0 || simulation.isTalking(c) || simulation.staresAtCrater(c);
    }

    private static final byte NOT_SEEN = 6;
    private final byte[] rank;
    private final boolean[] wasSeen;

    /** Este chão já é de quem leva a maca. */
    private void keepPlace(float x, float y) {
        if (simulation.world().inBounds((int) x, (int) y)) {
            int cell = (int) y * crowdWide + (int) x;
            crowdAt[cell] = frame;
            crowdX[cell] = x;
            crowdY[cell] = y;
            crowdTalk[cell] = 0f;
        }
    }

    private void takePlace(Creature c, boolean always, float room) {
        int size = crowded ? CROWD_CELL : 1;
        int cellX = c.tileX() / size;
        int cellY = c.tileY() / size;
        for (int y = cellY - 2; y <= cellY + 2 && !always; y++) {
            for (int x = cellX - 2; x <= cellX + 2; x++) {
                int cell = Math.max(0, Math.min(crowdAt.length / crowdWide - 1, y)) * crowdWide + Math.max(0, Math.min(crowdWide - 1, x));
                if (crowdAt[cell] == frame && !(simulation.isTalking(c) && sameTalk(c.work, crowdTalk[cell])) && Math.abs(crowdX[cell] - c.x) < (crowded ? FAR_ELBOW_X : ELBOW_X) * room * size && Math.abs(crowdY[cell] - c.y) < (crowded ? FAR_ELBOW_Y : ELBOW_Y) * room * size) {
                    lostAt[c.slot()] = frame;
                    return;
                }
            }
        }
        int cell = cellY * crowdWide + cellX;
        crowdAt[cell] = frame;
        crowdX[cell] = c.x;
        crowdY[cell] = c.y;
        crowdTalk[cell] = simulation.isTalking(c) ? c.work : 0f;
    }

    /** Quanto de lado e de fundo cada um pede para si, em tiles: menos que isto, os dois viram uma mancha só. */
    private static final float ELBOW_X = 1.6f;
    private static final float ELBOW_Y = 1.4f; // um boneco de chapéu tem mais de um tile e meio: com um só, três viravam uma torre
    /** De longe a conta já é por pedaços maiores de chão. */
    private static final float FAR_ELBOW_X = 1.15f;
    private static final float FAR_ELBOW_Y = 0.8f;

    private boolean alwaysShows(Creature c) {
        return c.id == poked || c.id == watched || crowns.isKing(c)
                || simulation.boats().carries(c);
    }

    private long watched = -1L;

    /** Quem está na ficha aberta aparece sempre, mesmo no meio da roda. */
    public void watch(Creature c) {
        watched = c == null ? -1L : c.id;
    }

    /** Quanto de lado e de fundo cada bicho pede: a manada se vê como bichos contados, e não como um monte. */
    private static final float BEAST_X = 2.3f;
    private static final float BEAST_Y = 1.3f;
    private static final int MOST_BEASTS = 160;
    private final int[] beastLost;
    private final Creature[] beastsShown = new Creature[MOST_BEASTS];

    /** O mesmo que se faz com a gente: quem ficou à vista no quadro passado tem a vez, e a roda não pisca. */
    private void thinTheHerds(View view, float scale) {
        CreaturePool all = simulation.wildlife().animals();
        int shown = 0;
        for (int turn = 0; turn < 2; turn++) {
            for (int i = 0, n = all.activeCount(); i < n; i++) {
                Creature c = all.activeAt(i);
                int slot = c.slot();
                if ((beastLost[slot] >= frame - 1 && beastLost[slot] >= 0 ? 1 : 0) != turn || !isSeen(view, c, scale)) {
                    continue;
                }
                if (isBehindWall(c) || isOnBuilding(c, 0) || isOnBuilding(c, 1) || isUnderCanopy(c)) { // bicho não anda em cima do muro, da casa nem da copa
                    beastLost[slot] = frame;
                    continue;
                }
                float room = (turn == 0 ? 0.75f : 1.2f) * (crowded ? 1.3f : 1f);
                int v = c.state == CreatureState.HUNTING || c.state == CreatureState.FLEEING ? Villages.NONE : villageBeside(c);
                if (v != Villages.NONE && simulation.customs().hasWall(v) && isInsideWall(c, v)) {
                    beastLost[slot] = frame; // muro que deixa passar lobo não é muro
                    continue;
                }
                if (v != Villages.NONE) {
                    room *= BY_VILLAGE; // junto das casas quem conta é a gente
                }
                for (int k = 0; k < shown; k++) {
                    if (Math.abs(beastsShown[k].x - c.x) < BEAST_X * room && Math.abs(beastsShown[k].y - c.y) < BEAST_Y * room) {
                        beastLost[slot] = frame;
                        break;
                    }
                }
                if (beastLost[slot] != frame && shown < MOST_BEASTS) {
                    beastsShown[shown++] = c;
                }
            }
        }
        Arrays.fill(beastsShown, shown, MOST_BEASTS, null);
    }

    /** A mata é desenhada com o chão: quem está atrás de uma copa pareceria em cima dela. Caça e fuga sempre se veem. */
    private boolean isUnderCanopy(Creature c) {
        if (c.state == CreatureState.HUNTING || c.state == CreatureState.FLEEING) {
            return false;
        }
        int x = c.tileX();
        int trees = 0;
        for (int y = c.tileY(); y <= Math.min(world.height() - 1, c.tileY() + 2); y++) {
            trees += simulation.flora().kindAt(world.index(x, y)) == FloraMap.Kind.TREE ? 1 : 0;
        }
        return trees > 0;
    }

    private static final float BY_VILLAGE = 2.4f;
    private static final float BY_VILLAGE_TILES = 15f;

    private boolean isInsideWall(Creature c, int v) {
        int center = simulation.customs().wallCenter(v);
        return Math.max(Math.abs(c.tileX() - center % world.width()), Math.abs(c.tileY() - center / world.width())) <= Customs.WALL_RADIUS;
    }

    private int villageBeside(Creature c) {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (simulation.villages().exists(v)
                    && simulation.villages().squaredDistance(v, c.x, c.y) < BY_VILLAGE_TILES * BY_VILLAGE_TILES) {
                return v;
            }
        }
        return Villages.NONE;
    }

    /** Neste quadro, ela deu lugar a outra. */
    /** À vista por inteiro: nem saindo de cena, nem atrás de nada. */
    boolean isPlain(Creature c) {
        return !isHidden(c) && !isIndoors(c) && presence[c.slot()] > 0.9f;
    }

    public boolean isHidden(Creature c) {
        return (c.species.isPerson() ? lostAt : beastLost)[c.slot()] == frame;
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
        corpses.add(pool.bySlot(slot).species.isPerson(), lastFigure[slot], kingdom >= 0 ? kingdomColor[kingdom] : Color.LIGHT_GRAY,
                lastX[slot] * TileMapping.TILE_SIZE, worldPixelHeight - lastY[slot] * TileMapping.TILE_SIZE,
                facesLeft[slot], now, pool.bySlot(slot).species.isPerson() && presence[slot] > 0.5f && !indoors[slot] ? signOf(pool.bySlot(slot).lastDamageCause) : null,
                pool.bySlot(slot).species.isPerson() && isRestingPlace((int) lastX[slot], (int) lastY[slot])
                        ? sprites.stone : null);
    }

    /** Lápide, só em chão firme e livre: nem no rio, nem na roça, nem na porta de alguém. */
    private boolean isRestingPlace(int x, int y) {
        int tile = world.index(x, y);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (world.inBounds(x + dx, y + dy) && !world.tileAtUnsafe(x + dx, y + dy).isFirm()) {
                    return false; // na beira a água é desenhada por baixo dela
                }
            }
        }
        return simulation.works().placeAt(tile) == Works.Place.NONE
                && !simulation.villages().isDoorstep(tile);
    }

    /** O balão que diz de que a pessoa morreu; do que se viu cair do céu, nenhum. */
    private Sheet.Piece signOf(String cause) {
        if (cause == null) {
            return null; // de velho: a ampulheta ninguém lia
        }
        switch (cause) {
            case Creature.CAUSE_STARVATION: return sprites.balloon(WorkArt.BOWL);
            case Creature.CAUSE_WOLF:
            case Creature.CAUSE_BEAST:
            case Creature.CAUSE_MONSTER:    return sprites.balloon(WorkArt.CLAWS);
            case Creature.CAUSE_FIRE:       return sprites.balloon(WorkArt.BURNT);
            case Creature.CAUSE_PLAGUE:     return sprites.balloon(WorkArt.FEVER);
            default:                        return null; // de luta ou flecha: quem bateu está ali ao lado, e o balão de espadas ninguém lia
        }
    }

    /** O desenhista das cenas de vida deste mundo; precisa saber a altura de cada pessoa e quem está dentro de casa. */
    public LifeRenderer life(Icons icons) {
        between = new LifeRenderer(simulation, icons, this, worldPixelHeight);
        return between;
    }

    /** A lavoura é chão: vem antes da muralha, das pontes e das covas. */
    public void renderFields(SpriteBatch batch, View view, SkyRenderer sky) {
        houses.renderFields(batch, view, sky);
    }

    /** Os tiles que a muralha tapa: o dela, e o de trás dela nos lados de cima e de baixo. */
    private final boolean[] walled;
    private int walledAt = -1;

    private void noticeWalls() {
        int second = (int) simulation.elapsedSeconds();
        if (second == walledAt) {
            return;
        }
        walledAt = second;
        Arrays.fill(walled, false);
        Arrays.fill(beside, (byte) 0);
        int r = Customs.WALL_RADIUS;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!simulation.villages().exists(v) || !simulation.customs().hasWall(v)) {
                continue;
            }
            int cx = simulation.customs().wallCenter(v) % world.width();
            int cy = simulation.customs().wallCenter(v) / world.width();
            for (int d = -r; d <= r; d++) {
                coverWith(v, cx + d, cy - r, true);
                coverWith(v, cx + d, cy + r, true);
                coverWith(v, cx - r, cy + d, false);
                coverWith(v, cx + r, cy + d, false);
            }
            int gate = simulation.customs().gateTile(v);
            if (gate != Customs.NONE && simulation.customs().gateSide(v) % 2 == 1) {
                // Quem passa por um portão de lado está debaixo dele, e ele é largo.
                for (int x = Math.max(0, gate % world.width() - 1); x <= Math.min(world.width() - 1, gate % world.width() + 1); x++) {
                    walled[world.index(x, gate / world.width())] = true;
                }
            }
        }
    }

    private void coverWith(int v, int x, int y, boolean tall) {
        if (simulation.customs().isWall(v, x, y)) {
            walled[world.index(x, y)] = true;
            if (tall && y > 0) {
                walled[world.index(x, y - 1)] = true;
            }
            if (!tall) {
                coverSide(x, y);
            }
        }
    }

    /** De que lado do muro está este tile, encostado nele: -1, 1, ou 0 se não encosta. */
    private final byte[] beside;
    private static final float FROM_WALL = 0.9f;

    private void coverSide(int x, int y) {
        walled[world.index(x, y)] = true;
        if (x > 0) {
            beside[world.index(x - 1, y)] = -1;
        }
        if (x < world.width() - 1) {
            beside[world.index(x + 1, y)] = 1;
        }
    }

    /** Debaixo do muro, ou tão encostado nele que dois de braço dado pisariam em cima. */
    boolean isAtWall(float x, float y) {
        int tile = world.index((int) x, (int) y);
        return walled[tile] || beside[tile] != 0;
    }

    /** Ombro encostado no muro de lado parecia gente em pé em cima dele: desenha-se um pouco mais para fora. */
    private float offTheWall(Creature c) {
        int side = beside[world.index(c.tileX(), c.tileY())];
        float into = c.x - c.tileX();
        return side > 0 ? Math.max(0f, FROM_WALL - into) : side < 0 ? -Math.max(0f, into - 1f + FROM_WALL) : 0f;
    }

    private boolean isBehindWall(Creature c) {
        if (walled[world.index(c.tileX(), c.tileY())]) {
            return true;
        }
        // O bicho é comprido: encostado no muro, já pisa nele.
        int right = (int) Math.min(world.width() - 1f, c.x + 2.2f);
        for (int x = (int) Math.max(0f, c.x - 2.2f); !c.species.isPerson() && x <= right; x++) {
            if (walled[world.index(x, c.tileY())]) {
                return true;
            }
        }
        return false;
    }

    /** Andando agora mesmo. */
    boolean isRunning(Creature c) {
        return simulation.elapsedSeconds() - movedAt[c.slot()] < STILL_SECONDS && !isIndoors(c);
    }

    /** -1 para a esquerda, 1 para a direita. */
    float headingOf(Creature c) {
        return facesLeft[c.slot()] ? -1f : 1f;
    }

    private static final float BEARER_APART = 8f;

    /**
     * Os dois que levam a maca na cabeça: no chão, ela parecia um móvel.
     *
     * @return a que altura ela vai
     */
    float drawBearers(SpriteBatch batch, int village, float x, float y, Figure.Gesture gesture, float now, float scale) {
        if (!simulation.villages().exists(village)) {
            return 0f;
        }
        Figure figure = sprites.figure(simulation.villages().peopleOf(village), false, false);
        Color cloth = clothNow.set(kingdomColor[simulation.villages().factionOf(village)]);
        mix(cloth, 1f, 1f, 1f, 0.30f);
        wear(cloth, village);
        for (int side = -1; side <= 1; side += 2) {
            figure.shadow().draw(batch, x + side * BEARER_APART * scale, y, scale);
            figure.draw(batch, gesture, (int) (now * 5f) + side + 1, x + side * BEARER_APART * scale, y, scale, false, Color.WHITE, cloth);
        }
        batch.setColor(Color.WHITE);
        return (figure.tall - 1) * scale;
    }

    Figure figureOf(Creature c) {
        return c.species.isPerson() ? lookOf(c) : animals.figureOf(c);
    }

    /** O ferro só se veste para lutar ou trabalhar; na rua, cada um tem o seu jeito. */
    private Figure lookOf(Creature c) {
        if (!c.isAdult(config)) {
            return sprites.figure(c.species, true, false);
        }
        if (c.hasIron() && (c.soldier || c.state == CreatureState.WORKING
                || simulation.elapsedSeconds() - battleAt[c.slot()] < BATTLE_SECONDS)) {
            return sprites.figure(c.species, false, true);
        }
        // A roupa do último ofício fica na pessoa: na rua, de folga ou fugindo, ainda se sabe quem é quem.
        Labour.Job now = simulation.raises(c) >= 0 ? Labour.Job.BUILD : c.state == CreatureState.WORKING ? labour.jobOf(c) : Labour.Job.NONE;
        int slot = c.slot();
        if (tradeOwner[slot] != c.id) {
            tradeOwner[slot] = c.id;
            trade[slot] = Labour.Job.NONE;
        }
        if (now != Labour.Job.NONE && sprites.dressedFor(c.species, now) != null) {
            trade[slot] = now;
        }
        Figure dressed = c.soldier || crowns.isKing(c) ? null : sprites.dressedFor(c.species, trade[slot]);
        if (dressed != null && (now != Labour.Job.NONE || !isOld(c))) {
            return dressed;
        }
        return isOld(c) && !c.soldier ? sprites.elder(c.species)
                : (c.id & 2L) == 0L ? sprites.figure(c.species, false, false) : sprites.other(c.species);
    }

    private final Labour.Job[] trade;
    private final long[] tradeOwner;

    /** Do último quinto da vida em diante. */
    private boolean isOld(Creature c) {
        return c.age >= OLD * (c.maxAgeSeconds > 0f ? c.maxAgeSeconds : config.maxAgeSeconds);
    }

    private static final float OLD = 0.8f;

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
        if (!c.soldier && c.id != poked && isBehindWall(c)) {
            return true;
        }
        int slot = c.slot();
        // Por cima da casa, da banca ou do moinho ninguém anda: quem passa ali está dentro ou atrás.
        if (!c.soldier && c.id != poked && (!crowns.isKing(c) || c.state == CreatureState.SLEEPING) && simulation.raises(c) < 0 && !labour.isAtWork(c) && !simulation.staresAtCrater(c) && (isOnBuilding(c) || isBehindRoof(c) || isBehindTrees(c))) {
            return true;
        }
        boolean idle = c.state == CreatureState.SLEEPING || c.state == CreatureState.WANDERING
                || c.state == CreatureState.SEEKING_MATE;
        if (!idle || simulation.raises(c) >= 0 || simulation.isTalking(c) || simulation.isFleeing(c) || c.id == poked || c.cargo != Works.Good.NONE || crowns.isKing(c) || c.reload > 0f
                || now - hurtAt[slot] < HURT_SECONDS || now - battleAt[slot] < BATTLE_SECONDS) {
            return false;
        }
        if (gawksAt(c) != 0f) {
            return false; // com o meteoro ali, ninguém fica em casa
        }
        // Quem está na festa, no cortejo, na praça ou na balsa fica à vista.
        if (simulation.boats().carries(c) || simulation.customs().moodOf(c) != Customs.IDLE) {
            return false;
        }
        float reach = indoors[slot] || c.state == CreatureState.SLEEPING ? YARD_TILES : DOOR_TILES; // cama encostada na parede de fora, não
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

    /** O chão que a construção ocupa, para os lados do tile dela. */
    private static final float FOOTPRINT_TILES = 0.85f;

    private boolean isOnBuilding(Creature c) {
        return isOnBuilding(c, 0);
    }

    /** @param front quantas linhas à frente da construção ainda contam como em cima dela */
    private boolean isOnBuilding(Creature c, int front) {
        int y = Math.max(0, c.tileY() - front);
        for (int x = Math.max(0, c.tileX() - 1); x <= Math.min(world.width() - 1, c.tileX() + 1); x++) {
            int tile = world.index(x, y);
            if (Math.abs(x + 0.5f - c.x) < FOOTPRINT_TILES && (simulation.villages().villageAt(tile) != Villages.NONE
                    || simulation.works().placeAt(tile) != Works.Place.NONE && simulation.works().placeAt(tile) != Works.Place.FIELD)) {
                return true;
            }
        }
        return false;
    }

    private static final float ROOF_TILES = 1.3f;

    /** Na água rente à mata: a copa sobe até ali, e a cabeça com espuma aparecia nadando em cima das árvores. */
    private boolean isBehindTrees(Creature c) {
        if (!world.tileAtUnsafe(c.tileX(), c.tileY()).isWater()) {
            return false;
        }
        for (int y = c.tileY() + 1; y <= Math.min(world.height() - 1, c.tileY() + 2); y++) {
            if (simulation.flora().kindAt(world.index(c.tileX(), y)) == FloraMap.Kind.TREE) {
                return true;
            }
        }
        return false;
    }

    /** Logo atrás de uma casa: dela para baixo nada se vê. */
    private boolean isBehindRoof(Creature c) {
        for (int down = 1; down <= 3; down++) {
            int y = c.tileY() + down;
            // A casa tem três tiles de largura: atrás da ponta do telhado também só se viam os chifres.
            for (int x = Math.max(0, c.tileX() - 1); x <= Math.min(world.width() - 1, c.tileX() + 1); x++) {
                if (y < world.height() && Math.abs(x + 0.5f - c.x) < ROOF_TILES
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
        return t >= 1f ? 0f : Math.round(6f * (float) Math.sin(t * Math.PI));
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
            chatStep[slot] = 0f;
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
            if (simulation.isTalking(c)) {
                faceWhoTalks(c);
            } else {
                stepBack(slot, 0f);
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
        lastFigure[slot] = lookOf(c);
        lastKingdom[slot] = c.factionId;
        indoors[slot] = staysIn(c, now);
    }

    /** Entre quem conversa cabe um vão: é por ele que se vê que são dois, e que um olha para o outro. */
    private static final float CHAT_TILES = 1.6f;
    /** O passo que cada um dá para trás, na tela, para abrir esse vão. */
    private final float[] chatStep;

    private void stepBack(int slot, float wanted) {
        float most = 0.03f;
        chatStep[slot] += Math.max(-most, Math.min(most, wanted - chatStep[slot]));
    }

    /** Os dois da mesma conversa têm o mesmo tempo de conversa pela frente. */
    private static boolean sameTalk(float mine, float other) {
        return mine < 0f && Math.abs(mine - other) < 0.001f;
    }

    /** O outro da conversa também está à vista? Falando sozinha, a pessoa parece perdida. */
    private final boolean[] listened;

    /** Um fala e o outro escuta: trocam de vez. */
    private boolean speaks(Creature c, float now) {
        return listened[c.slot()] && ((int) (now / 1.6f) + (facesLeft[c.slot()] ? 1 : 0) & 1) == 0;
    }

    /** As tábuas que se veem passam um pouco do tile da ponte: pisando nelas, ninguém está na água. */
    private boolean isOnPlanks(Creature c) {
        if (simulation.trails().isPassage(world.index(c.tileX(), c.tileY()))) {
            return true;
        }
        int x = (int) Math.floor(c.x - 0.5f);
        int y = (int) Math.floor(c.y - 0.5f);
        float across = c.x - 0.5f - x;
        float down = c.y - 0.5f - y;
        return (wornAt(x, y) * (1f - across) + wornAt(x + 1, y) * across) * (1f - down)
                + (wornAt(x, y + 1) * (1f - across) + wornAt(x + 1, y + 1) * across) * down > PLANKS_FROM;
    }

    private static final float PLANKS_FROM = 1.1f;

    private int wornAt(int x, int y) {
        return world.inBounds(x, y) ? Math.min(2, simulation.trails().levelAt(world.index(x, y))) : 0;
    }

    private void faceWhoTalks(Creature c) {
        float best = 10f;
        float wanted = 0f;
        listened[c.slot()] = false;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature other = pool.activeAt(i);
            float dx = other.x - c.x;
            float dy = other.y - c.y;
            if (other != c && dx * dx + dy * dy < best && simulation.isTalking(other) && sameTalk(c.work, other.work)) {
                best = dx * dx + dy * dy;
                facesLeft[c.slot()] = dx < 0f;
                listened[c.slot()] = presence[other.slot()] > 0.5f;
                wanted = Math.max(0f, CHAT_TILES - Math.abs(dx)) * (dx < 0f ? 0.5f : -0.5f);
            }
        }
        stepBack(c.slot(), wanted);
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
    private static final int FLIGHT = 7;
    private static final int LOW_FLIGHT = 3;
    private static final float WING_SECONDS = 0.11f;
    private static final int SWIMMING = 4;
    private static final int DUG_IN = 3;
    /** No rio a água bate no joelho. */
    private static final int WADING = 2;

    /** O instante do quadro passado: entre ele e agora é que a ferramenta bateu. */
    private float before;
    private float lastNow;

    private Figure.Gesture gesture;
    private int gestureFrame;

    private void draw(SpriteBatch batch, Creature c, float now, float scale) {
        int slot = c.slot();
        Figure figure = lastFigure[slot];
        float x = (c.x + ranks(c) + chatStep[c.slot()] + offTheWall(c)) * TileMapping.TILE_SIZE;
        float y = worldPixelHeight - c.y * TileMapping.TILE_SIZE;
        boolean left = facesLeft[slot];
        float shown = presence[slot];
        Color cloth = clothNow.set(c.factionId >= 0 ? kingdomColor[c.factionId] : Color.LIGHT_GRAY);
        if (!c.soldier && !crowns.isKing(c)) {
            wear(cloth, c.id);
        }
        cloth.a = shown;
        batch.setColor(1f, 1f, 1f, shown);
        TileType ground = world.tileAtUnsafe(c.tileX(), c.tileY());
        boolean flies = c.species == Species.FEATHERED && c.isAdult(config)
                && (!ground.walkable() || simulation.isFleeing(c)); // no chão anda a pé: asa aberta é de quem cruza a água ou foge
        boolean aboard = simulation.boats().carries(c);
        if (aboard) {
            y += LifeRenderer.DECK * scale; // de pé no convés, não dentro d'água
        }
        boolean wades = ground == TileType.RIVER && !isOnPlanks(c);
        if ((!ground.walkable() || flies || wades) && !aboard) {
            if (c.species == Species.FEATHERED) {
                figure.shadow().draw(batch, x, y, scale);
                y += ((ground.walkable() ? LOW_FLIGHT : FLIGHT) + Math.round(1.5f * (float) Math.sin(now * 5f + slot))) * scale;
                sprites.wings((int) (now / WING_SECONDS + slot)).draw(batch, x, y, scale);
            } else {
                boolean digs = c.species == Species.DELVER && !ground.isWater();
                float jump = c.id == poked ? hop(pokedAt) * scale : 0f;
                figure.drawSunk(batch, Figure.Gesture.WALK, (int) (walked[slot] / STRIDE_TILES), x, y + jump, scale, left,
                        cloth, digs ? DUG_IN : wades ? WADING : SWIMMING);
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
        if (meteor != null) {
            y += meteor.jolt(x, y) * scale;
        }
        if (c.state == CreatureState.SLEEPING && gawksAt(c) == 0f) { // com um estrondo desses ninguém dorme
            figure.draw(batch, Figure.Gesture.SLEEP, (int) ((now + slot * 0.37f) / 1.4f), x, y, scale, left, tintNow.set(1f, 1f, 1f, shown), cloth);
            return;
        }
        choose(c, now);
        left = facesLeft[slot]; // o gesto pode ter virado a pessoa para a obra, o fogo ou a cratera
        boolean hurt = now - hurtAt[slot] < HURT_SECONDS;
        tintNow.set(hurt ? HURT : Color.WHITE).a = shown;
        Sheet.Piece tool = gesture == Figure.Gesture.WALK && !c.soldier && c.isAdult(config)
                ? sprites.onShoulder(c.state == CreatureState.WORKING ? labour.jobOf(c)
                        : simulation.raises(c) >= 0 ? Labour.Job.BUILD : Labour.Job.NONE) : null;
        if (tool != null && labour.jobOf(c) == Labour.Job.NONE && simulation.raises(c) < 0 && !(c.id % 2 == 0 && isAtEase(c))) {
            tool = null; // só parte dos que não têm ofício leva cesta, e só quem anda por casa
        }
        if (gesture == Figure.Gesture.WALK && simulation.fire().runsToHelp(c)) {
            tool = sprites.buckets();
        }
        if (tool != null) { // a caminho já se vê o ofício; o cabo some atrás da pessoa
            Figure.place(batch, tool, x, y, scale, left);
        }
        figure.draw(batch, gesture, gestureFrame, x, y, scale, left, tintNow, hurt ? tintNow : cloth);
        batch.setColor(1f, 1f, 1f, shown);
        if (chips != null && scale <= 1.2f && labour.isAtWork(c) && Trade.strikes(labour.jobOf(c), slot, before, now)) {
            shed(labour.jobOf(c), x, y, scale, left);
        }
        float head = y + (figure.tall - 1) * scale;
        if (crowns.isKing(c)) {
            Figure.place(batch, sprites.crown(), x, head - scale, scale, left); // na cabeça: por cima do feixe, era o feixe que reinava
            head += c.cargo == Works.Good.NONE ? 0f : 2f * scale;
        }
        if (c.cargo != Works.Good.NONE && !labour.isAtWork(c)) {
            Sheet.Piece load = sprites.cargo(c.cargo);
            Figure.place(batch, load, x, head, scale, left);
            head += (load.height() - 1) * scale;
        }
        batch.setColor(Color.WHITE);
    }

    /**
     * Cada um tem a sua roupa: a cor do reino viva, desbotada de sol, lavada ou
     * de linho cru; sempre mais clara que o telhado e a parede. O rei e a tropa vestem a cor inteira.
     */
    private static void wear(Color cloth, long id) {
        switch ((int) ((id >> 1) * 5L % 4L)) {
            case 1:
                mix(cloth, 1f, 1f, 1f, 0.30f); // mais clara da mesma cor: misturada com areia, o azul virava cinza de parede
                break;
            case 2:
                mix(cloth, 1f, 0.97f, 0.92f, 0.48f); // lavada: a escura sumia na frente do telhado
                break;
            case 3:
                mix(cloth, 1f, 0.98f, 0.93f, 0.80f); // linho alvejado: o cru era da cor do chão
                break;
            default:
                mix(cloth, 1f, 1f, 1f, 0.14f);
                break;
        }
    }

    private static void mix(Color cloth, float r, float g, float b, float much) {
        cloth.r += (r - cloth.r) * much;
        cloth.g += (g - cloth.g) * much;
        cloth.b += (b - cloth.b) * much;
    }

    /** A tropa anda em leque: todos pelo mesmo caminho, um atrás do outro, viravam um totem. */
    private static float ranks(Creature c) {
        return c.soldier ? (c.id % 3L - 1L) * 0.85f : 0f;
    }

    /** O que a pessoa está fazendo, e em que quadro. */
    private void choose(Creature c, float now) {
        int slot = c.slot();
        int mood = simulation.customs().moodOf(c);
        if (now - foughtAt[slot] < HURT_SECONDS) {
            show(Figure.Gesture.ACT, (now + slot * 0.07f) / FIGHT_SECONDS);
        } else if (c.reload > Arrows.LOOK_SECONDS) {
            // A corda puxada é o que vem antes do tiro; logo depois dele, o arco descansa.
            show(Figure.Gesture.SHOOT, c.reload < BOW_DRAWN_SECONDS ? 1 : 0);
        } else if (simulation.isFleeing(c)) {
            // Sem para onde ir, encolhe-se: correr no lugar parecia defeito.
            boolean cornered = now - movedAt[slot] >= STILL_SECONDS;
            show(cornered ? Figure.Gesture.SCARE : Figure.Gesture.FLEE, cornered ? (now + slot * 0.07f) / SCARE_SECONDS : walked[slot] / STRIDE_TILES);
        } else if (now - movedAt[slot] >= STILL_SECONDS && simulation.fire().dousedBy(c) >= 0) {
            int home = simulation.fire().dousedBy(c);
            facesLeft[slot] = home % world.width() + 0.5f < c.x;
            int beat = douseBeat(c);
            // O arco desenhado sai de lado: com a chama acima ou abaixo, só o balde vira, e a água que voa é a que vai até ela.
            boolean aside = Math.abs(home % world.width() + 0.5f - c.x) > 1.5f * Math.abs(home / world.width() + 0.5f - c.y);
            show(Figure.Gesture.DOUSE, beat == 0 ? 0 : aside ? beat - 1 : Math.min(1, beat - 1));
            watered[slot] = home;
            if (beat == 3) {
                throwWater(c, home, now);
            } else if (c.work % Fire.BUCKET_SECONDS < 0.3f && c.work >= Fire.BUCKET_SECONDS) {
                steam(home, now, 0.06f);
            }
        } else if (now - movedAt[slot] >= STILL_SECONDS && simulation.fire().catchesBreath(c)) {
            show(Figure.Gesture.DOUSE, 1); // o balde vazio virado, e a fumaça branca onde estava o fogo
            steam(watered[slot], now, 0.07f);
        } else if (!isComingDown(c) && now - movedAt[slot] >= STILL_SECONDS && simulation.raises(c) >= 0) {
            facesLeft[slot] = simulation.raises(c) % world.width() + 0.5f < c.x;
            if (simulation.villages().isRubble(simulation.raises(c))) {
                show(Figure.Gesture.SWEEP, (now + slot * 0.21f) / SWEEP_SECONDS); // primeiro sai o entulho
                return;
            }
            show(Figure.Gesture.NAIL, Trade.frameAt(Labour.Job.BUILD, slot, now));
        } else if (watchesTheSky(c)) {
            // Mãos na cabeça, e cabeça baixa: cada um na sua vez, e ninguém vira estátua.
            if (comesDown) {
                // Primeiro aponta para o que vem, depois se encolhe, cada um na sua hora: seis segundos agachado era um boneco parado.
                if (comesIn > 1.3f + (c.id & 3L) * 0.4f) {
                    show(Figure.Gesture.POINT, (now + slot * 0.11f) / POINT_SECONDS);
                    return;
                }
                show(Figure.Gesture.SCARE, (now + slot * 0.07f) / SCARE_SECONDS);
                return;
            }
            if (crater < MOURNS_TILES && !isShaken(c, now) && ((int) (now / MOURNS_FOR) + c.id) % 3 == 0) {
                // Perto do que caiu: cabeça baixa, mão no rosto e lágrima. É o luto. Um de cada vez: todos juntos, pareciam à toa.
                show(Figure.Gesture.MOURN, now / SOB_SECONDS + slot * 0.37f);
                return;
            }
            int turn = (int) (now / 1.7f + c.id * 0.37f) % 4;
            // Aponta, baixa a cabeça, olha em volta, senta-se: o mesmo braço no ar por vinte segundos era um aceno para ninguém.
            if (turn == 2) {
                facesLeft[slot] = !facesLeft[slot];
            }
            show(turn == 0 ? Figure.Gesture.POINT : turn == 1 ? Figure.Gesture.MOURN : turn == 2 ? Figure.Gesture.STAND : Figure.Gesture.SIT,
                    turn == 1 ? 0 : turn == 3 ? (int) (now / SIT_SECONDS) & 1 : (now + slot * 0.11f) / POINT_SECONDS);
        } else if (labour.isAtWork(c) && Trade.hasBeat(labour.jobOf(c))) {
            show(gestureOf(labour.jobOf(c)), Trade.frameAt(labour.jobOf(c), slot, now));
        } else if (simulation.isTalking(c) && now - movedAt[slot] >= STILL_SECONDS) {
            if (facesLeft[slot] && listened[slot] && c.isAdult(config)) {
                // Na dupla um está sentado e o outro de pé: dois em pé, lado a lado, pareciam só parados.
                show(Figure.Gesture.SIT, (speaks(c, now) ? 2 : 0) + ((int) ((now + slot * 0.13f) / TALK_SECONDS) & 1));
                return;
            }
            if (speaks(c, now)) {
                show(Figure.Gesture.TALK, (int) ((now + slot * 0.13f) / TALK_SECONDS) % 3);
            } else if (alternate(now + slot * 0.29f, 0.55f)) { // quem ouve balança a cabeça
                show(Figure.Gesture.STAND, 1);
            } else {
                show(Figure.Gesture.TALK, 3);
            }
        } else if (mood == Customs.FEASTING) {
            show(Figure.Gesture.DANCE, now / DANCE_SECONDS + slot);
        } else if (now - movedAt[slot] < STILL_SECONDS) {
            show(c.cargo != Works.Good.NONE ? Figure.Gesture.CARRY : Figure.Gesture.WALK, walked[slot] / STRIDE_TILES);
        } else if (corpses.feltFrom(c.x * TileMapping.TILE_SIZE, worldPixelHeight - c.y * TileMapping.TILE_SIZE, now) != 0f) {
            // Alguém caiu aqui ao lado: quem está parado vira-se para lá e baixa a cabeça.
            facesLeft[slot] = corpses.feltFrom(c.x * TileMapping.TILE_SIZE, worldPixelHeight - c.y * TileMapping.TILE_SIZE, now) < 0f;
            show(Figure.Gesture.MOURN, now / SOB_SECONDS + slot * 0.37f);
        } else if (c.cargo != Works.Good.NONE) {
            show(Figure.Gesture.CARRY, 0);
        } else if (mood == Customs.MOURNING) {
            show(Figure.Gesture.MOURN, 0);
        } else if (c.state == CreatureState.EATING) {
            show(Figure.Gesture.EAT, (now + slot * 0.13f) / EAT_SECONDS);
        } else if (isAtEase(c) && isNearHouse(c) && (c.id + (int) (now / SWEEPS_FOR)) % 3 != 0) {
            show(Figure.Gesture.SWEEP, (now + slot * 0.21f) / SWEEP_SECONDS); // quem não tem ofício varre a frente da casa
        } else if (now - movedAt[slot] > SITS_AFTER && rests(c)) {
            int look = (int) ((now + slot * 0.43f) / SIT_SECONDS);
            facesLeft[slot] = (look / 2 * 7 + c.id) % 5 < 2; // olha para um lado e para o outro: virado sempre igual, era uma estátua sentada
            show(Figure.Gesture.SIT, look & 1);
        } else {
            show(Figure.Gesture.STAND, (now + slot * 0.17f) / IDLE_SECONDS);
        }
    }

    private static final float SITS_AFTER = 0.8f;
    private static final float SIT_SECONDS = 1.4f;

    /** Sem nada que fazer agora: senta-se. De pé, de frente e sem gesto, parecia uma figura esquecida ali. */
    private boolean rests(Creature c) {
        // Criança, rei e quem espera a comida também se sentam: parados de pé, eram as estátuas da vila.
        return c.species.isPerson() && !c.soldier && !watchesTheSky(c)
                && (c.state == CreatureState.WANDERING || c.state == CreatureState.WORKING
                || c.state == CreatureState.SEEKING_FOOD || c.state == CreatureState.SEEKING_MATE);
    }

    private static final float SWEEP_SECONDS = 0.28f;
    private static final float SWEEPS_FOR = 6f;

    /** Gente grande da vila, sem ofício, farda nem recado agora. */
    private boolean isAtEase(Creature c) {
        return c.species.isPerson() && c.state == CreatureState.WANDERING && !c.soldier && c.isAdult(config) && !isOld(c)
                && c.cargo == Works.Good.NONE && !crowns.isKing(c) && simulation.customs().moodOf(c) == Customs.IDLE;
    }

    private boolean isNearHouse(Creature c) {
        for (int dy = -2; dy <= 1; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                int x = c.tileX() + dx;
                int y = c.tileY() + dy;
                if (simulation.world().inBounds(x, y) && simulation.villages().villageAt(simulation.world().index(x, y)) != Villages.NONE) {
                    return true;
                }
            }
        }
        return false;
    }

    /** O meteoro na tela: quem está perto pula com a batida e depois aponta a cratera. */
    public void fear(ForceRenderer forces) {
        meteor = forces.meteor();
    }

    private MeteorArt meteor;

    /** Há um meteoro vindo, um que acabou de cair ou um incêndio, e daqui se vê: a pessoa larga o que fazia e aponta. */
    private boolean watchesTheSky(Creature c) {
        float side = gawksAt(c);
        if (side == 0f && c.id % 3 != 0) {
            side = fireSeenFrom(c);
        }
        if (side == 0f || simulation.elapsedSeconds() - movedAt[c.slot()] < STILL_SECONDS && !comesDown) {
            return false;
        }
        facesLeft[c.slot()] = side < 0f;
        return true;
    }

    private static final float SCARE_SECONDS = 0.14f;
    private static final float SOB_SECONDS = 0.9f;
    private static final float MOURNS_FOR = 2.7f;
    private boolean comesDown;
    private float comesIn;
    /** A que distância está o meteoro que esta pessoa olha. */
    private float crater;

    /** Acabou de chegar à beira: ainda aponta, antes de baixar a cabeça. */
    private boolean isShaken(Creature c, float now) {
        return now - movedAt[c.slot()] < 1.5f;
    }

    /** Para que lado está o meteoro que cai, ou que caiu há pouco: -1, 1, ou 0 se não há. */
    private boolean isComingDown(Creature c) {
        return gawksAt(c) != 0f && comesDown;
    }

    private float gawksAt(Creature c) {
        Forces forces = simulation.forces();
        comesDown = false;
        crater = Float.MAX_VALUE;
        for (int i = 0; i < Forces.CAPACITY; i++) {
            if (forces.isShaking(i) || forces.kindOf(i) == Forces.Kind.METEOR && simulation.staresAtCrater(c)) {
                float dx = forces.xOf(i) - c.x;
                float dy = forces.yOf(i) - c.y;
                if (dx * dx + dy * dy <= SEES_METEOR_TILES * SEES_METEOR_TILES) {
                    comesIn = forces.kindOf(i) == Forces.Kind.METEOR ? forces.secondsLeft(i) : 0f;
                    comesDown = forces.secondsLeft(i) > -COWERS_SECONDS;
                    crater = (float) Math.sqrt(dx * dx + dy * dy);
                    return dx < 0f ? -1f : 1f;
                }
            }
        }
        return 0f;
    }

    /** Depois da batida, ainda este tanto de mãos na cabeça. */
    private static final float COWERS_SECONDS = 1.3f;
    private static final float SEES_FIRE_TILES = 7f;

    private float fireSeenFrom(Creature c) {
        Fire fire = simulation.fire();
        for (int i = 0, n = fire.count(); i < n; i++) {
            float dx = fire.burningAt(i) % world.width() + 0.5f - c.x;
            float dy = fire.burningAt(i) / world.width() + 0.5f - c.y;
            if (dx * dx + dy * dy <= SEES_FIRE_TILES * SEES_FIRE_TILES) {
                return dx < 0f ? -1f : 1f;
            }
        }
        return 0f;
    }

    private static Figure.Gesture gestureOf(Labour.Job job) {
        switch (job) {
            case CHOP: return Figure.Gesture.CHOP;
            case MINE: return Figure.Gesture.MINE;
            case SOW:  return Figure.Gesture.SOW;
            case REAP: return Figure.Gesture.REAP;
            case FORGE: return Figure.Gesture.FORGE;
            default:   return Figure.Gesture.BUILD;
        }
    }

    private Particles chips;

    /** Onde caem as lascas do trabalho. */
    public void shedInto(EffectRenderer effects) {
        chips = effects.particles();
    }

    /** O que salta quando a ferramenta encosta: lasca, faísca, terra, palha. */
    private void shed(Labour.Job job, float x, float y, float scale, boolean left) {
        int color;
        int other;
        int count = 3;
        switch (job) {
            case CHOP:  color = Palette.SAND_1;  other = Palette.EARTH_3; count = 4; break;
            case MINE:  color = Palette.GREY_3;  other = Palette.WHITE;   count = 4; break;
            case BUILD: color = Palette.SAND_2;  other = Palette.EARTH_3; count = 2; break;
            case FORGE: color = Palette.FIRE_3;  other = Palette.FIRE_1;  count = 5; break;
            case SOW:   color = Palette.EARTH_2; other = Palette.EARTH_3; break;
            default:    color = Palette.FIRE_2;  other = Palette.SAND_2;  break;
        }
        float away = (left ? -6f : 6f) * scale;
        for (int i = 0; i < count; i++) {
            chips.add(chips.any() < 0.6f ? color : other, x + away, y, 3f * scale, 9f * chips.around() + away, 4f * chips.around(),
                    16f + 16f * chips.any(), 90f, 1f, 0.3f + 0.25f * chips.any());
        }
    }

    /** Onde caiu a última água de cada um. */
    private final int[] watered;

    /** Enche, ergue, vira, joga: no compasso do balde de verdade, para a água chegar quando o fogo cede. */
    private static int douseBeat(Creature c) {
        float part = Math.max(0f, c.work) % Fire.BUCKET_SECONDS / Fire.BUCKET_SECONDS;
        return part < 0.2f ? 0 : part < 0.35f ? 1 : part < 0.5f ? 2 : 3;
    }

    /** Este quadro é o primeiro depois de mais uma volta deste relógio? */
    private boolean ticks(float now, float every) {
        return (int) (now / every) != (int) (before / every);
    }

    /** O vapor branco que sobe de onde a água bateu. */
    private void steam(int home, float now, float every) {
        if (chips == null || !ticks(now, every)) {
            return;
        }
        float x = (home % world.width() + 0.5f) * TileMapping.TILE_SIZE;
        float y = (world.height() - home / world.width() - 0.5f) * TileMapping.TILE_SIZE;
        chips.add(chips.any() < 0.6f ? Palette.WHITE : Palette.GREY_3, x + 7f * chips.around(), y, 4f, 4f * chips.around(), 3f,
                14f + 8f * chips.any(), 0f, chips.any() < 0.5f ? 3f : 2f, 1f);
    }

    /** A água que sai do balde até a casa, e o vapor que sobe de lá. */
    private void throwWater(Creature c, int home, float now) {
        if (chips == null || !ticks(now, 0.05f)) {
            return;
        }
        float x = c.x * TileMapping.TILE_SIZE;
        float y = (world.height() - c.y) * TileMapping.TILE_SIZE;
        float toX = (home % world.width() + 0.5f) * TileMapping.TILE_SIZE - x;
        float toY = (world.height() - home / world.width() - 0.5f) * TileMapping.TILE_SIZE - y;
        float side = Math.signum(toX) * 6f;
        for (int i = 0; i < 6; i++) { // um jorro, e não gotas: o olho segue o arco do balde até a chama
            float seconds = 0.4f + 0.1f * chips.any();
            chips.add(chips.any() < 0.6f ? WATER : Palette.WHITE, x + side, y, 6f, (toX - side) / seconds + 5f * chips.around(),
                    toY / seconds + 5f * chips.around(), 24f + 10f * chips.any(), 90f, i % 3 == 0 ? 3f : 2f, seconds);
        }
        if (chips.any() < 0.5f) {
            chips.add(Palette.GREY_3, x + toX + 6f * chips.around(), y + toY, 6f, 3f * chips.around(), 2f, 12f + 8f * chips.any(), 0f, 2f, 0.8f);
        }
    }

    private static final int WATER = 0x9BE3F5FF;

    private void show(Figure.Gesture next, float frame) {
        gesture = next;
        gestureFrame = (int) frame;
    }

    private static boolean alternate(float value, float period) {
        return ((int) (value / period) & 1) == 1;
    }

    /** Quantos balões a tela aguenta de cada vez; o aviso de perigo não entra na conta. */
    private static final int MOST_BALLOONS = 3;
    private static final int MOST_TALKS = 3;
    private int spoken;

    private void drawIcon(SpriteBatch batch, Creature c, float now, float scale) {
        int slot = c.slot();
        if (now - battleAt[slot] < BATTLE_SECONDS) {
            return; // na luta, o balão taparia o gesto
        }
        if (thought[slot] != WorkArt.ALARM && gawksAt(c) != 0f) {
            return; // com uma cratera fumegando ali, ninguém pensa em namoro nem em jantar
        }
        // Fome grande é sempre dita; o resto, só quando a pessoa muda de ideia.
        if (thought[slot] == null || thought[slot] != WorkArt.BOWL && now - thoughtAt[slot] > BALLOON_SECONDS) {
            return;
        }
        if (thought[slot] == WorkArt.BOWL && (now + slot * 1.7f) % 9f > BALLOON_SECONDS) {
            return; // de tempo em tempo: um balão parado em cima de cada um cansa
        }
        if (thought[slot] != WorkArt.ALARM && spoken >= (simulation.isTalking(c) ? MOST_TALKS : MOST_BALLOONS) || thought[slot] != WorkArt.LISTEN && !isRoomForBalloon(c.tileX(), c.tileY())) {
            return;
        }
        spoken++;
        float bob = alternate(now + slot * 0.19f, 0.5f) ? scale : 0f;
        batch.setColor(Color.WHITE);
        sprites.balloon(thought[slot]).draw(batch, (c.x + ranks(c) + chatStep[c.slot()] + offTheWall(c)) * TileMapping.TILE_SIZE,
                worldPixelHeight - c.y * TileMapping.TILE_SIZE + lastFigure[slot].tall * scale + bob, scale);
    }

    /** Numa roda de gente basta um balão: empilhados, ninguém lê nenhum e eles tapam a cena. */
    private boolean isRoomForBalloon(int x, int y) {
        if (balloonIn[world.index(x, y)] == balloonFrame) {
            return false;
        }
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                if (world.inBounds(x + dx, y + dy)) {
                    balloonIn[world.index(x + dx, y + dy)] = balloonFrame;
                }
            }
        }
        return true;
    }

    private static final float COURTING_TILES = 3.5f;

    /** O par está ali ao lado: sem ele, o coração em cima de uma pessoa só não diz nada. */
    private boolean isCourting(Creature c) {
        if (c.targetMateSlot < 0 || !pool.isAlive(c.targetMateSlot)) {
            return false;
        }
        Creature mate = pool.bySlot(c.targetMateSlot);
        float dx = mate.x - c.x;
        float dy = mate.y - c.y;
        return dx * dx + dy * dy <= COURTING_TILES * COURTING_TILES && presence[mate.slot()] > 0.5f;
    }

    /** O que a pessoa tem na cabeça, como desenho; nulo quando passeia. */
    private String[] thoughtOf(Creature c) {
        if (simulation.isFleeing(c) || (c.id & 1L) == 0L && isComingDown(c)) { // o susto é de quem foge e de quem só vê
            return WorkArt.ALARM;
        }
        if (simulation.forces().isShaken(c.x, c.y)) {
            return null; // perto de um meteoro ninguém pensa em namoro nem em jantar
        }
        if (simulation.isTalking(c)) {
            return speaks(c, simulation.elapsedSeconds()) ? WorkArt.TALK : listened[c.slot()] ? WorkArt.LISTEN : null;
        }
        if (c.hunger >= VERY_HUNGRY) {
            return WorkArt.BOWL;
        }
        switch (c.state) {
            case SEEKING_MATE: return isCourting(c) ? WorkArt.HEART : null;
            case MARCHING:     return WorkArt.SPEAR;
            default:           break;
        }
        return null;
    }
}
