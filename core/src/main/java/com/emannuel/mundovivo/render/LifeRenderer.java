package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.Boats;
import com.emannuel.mundovivo.sim.Customs;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.util.Arrays;

/**
 * As cenas de vida que a simulação faz sozinha: o barco e o cais, o farol,
 * a muralha com o portão, o cemitério e o cortejo, a festa, a pipa das
 * crianças, a ponte da vila e o que sobra de uma batalha.
 *
 * <p>Desenha em duas camadas: o que fica no chão e atrás das pessoas, antes
 * delas; e o que fica na frente ou no ar, depois.
 */
public final class LifeRenderer {

    /** A que altura do casco fica o convés da balsa, em pixels do desenho. */
    static final float DECK = 5f;

    private static final float TILE = TileMapping.TILE_SIZE;
    private static final int MOST_REMAINS = 64;
    private static final float REMAINS_SECONDS = 7f; // mais que isso, a arma esquecida no chão parecia defeito
    private static final float REMAINS_FADE_SECONDS = 6f;
    private static final float WOUNDED = 0.5f;
    private static final int R = Customs.WALL_RADIUS;

    private final Simulation simulation;
    private final World world;
    private final Villages villages;
    private final Customs customs;
    private final Boats boats;
    private final CreatureRenderer people;
    private final SceneSprites art;
    private final float height;

    private final long[] seenId;
    private final float[] seenX;
    private final float[] seenY;
    private final String[] seenCause;

    private final float[] remainsX = new float[MOST_REMAINS];
    private final float[] remainsY = new float[MOST_REMAINS];
    private final float[] remainsAt = new float[MOST_REMAINS];
    private final byte[] remainsKind = new byte[MOST_REMAINS];
    private int nextRemains;
    private int remainsCount;

    private final float[] kiteX = new float[Villages.CAPACITY];
    private final float[] kiteY = new float[Villages.CAPACITY];
    private final long[] kiteChild = new long[Villages.CAPACITY];

    LifeRenderer(Simulation simulation, Icons icons, CreatureRenderer people, float worldPixelHeight) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.villages = simulation.villages();
        this.customs = simulation.customs();
        this.boats = simulation.boats();
        this.people = people;
        this.art = icons.scenes();
        this.height = worldPixelHeight;
        int capacity = simulation.creatures().capacity();
        seenId = new long[capacity];
        seenX = new float[capacity];
        seenY = new float[capacity];
        seenCause = new String[capacity];
        Arrays.fill(seenId, -1L);
        Arrays.fill(remainsAt, -1000f);
    }

    /** Quantos restos de batalha há no chão agora. */
    int remains() {
        return remainsCount;
    }

    /** O chão livre mais perto: o que cai debaixo de árvore, pedra ou casa não se vê. */
    private int openGround(int tileX, int tileY) {
        int here = world.index(tileX, tileY);
        for (int ring = 0; ring <= 2; ring++) {
            for (int dy = -ring; dy <= ring; dy++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    int x = tileX + dx;
                    int y = tileY + dy;
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != ring || !world.inBounds(x, y)) {
                        continue;
                    }
                    int tile = world.index(x, y);
                    // A linha de baixo também conta: a copa e o telhado sobem um tile.
                    int below = world.inBounds(x, y + 1) ? world.index(x, y + 1) : tile;
                    if (world.tileAt(x, y).walkable() && isBare(tile) && isBare(below)) {
                        return tile;
                    }
                }
            }
        }
        return here;
    }

    private boolean isBare(int tile) {
        return simulation.flora().kindAt(tile) == com.emannuel.mundovivo.sim.ecology.FloraMap.Kind.NONE
                && villages.levelOf(tile) == 0
                && simulation.works().placeAt(tile) == com.emannuel.mundovivo.sim.faction.Works.Place.NONE;
    }

    private float px(float tileX) {
        return tileX * TILE;
    }

    private float py(float tileY) {
        return height - tileY * TILE;
    }

    private boolean showsVillage(View view, int v, float margin) {
        int c = villages.centerOf(v);
        return view.shows(px(c % world.width() + 0.5f), py(c / world.width() + 0.5f), margin);
    }

    // ------------------------------------------------------------------ chão

    /** O que fica no chão ou atrás das pessoas. Chamar antes das criaturas. */
    public void renderGround(SpriteBatch batch, View view, float scale) {
        float now = simulation.elapsedSeconds();
        watchTheFallen(now);
        int width = world.width();
        batch.setColor(1f, 1f, 1f, 1f);
        remainsCount = 0;
        for (int i = 0; i < MOST_REMAINS; i++) {
            float age = now - remainsAt[i];
            if (age < 0f || age >= REMAINS_SECONDS) {
                continue;
            }
            remainsCount++;
            if (view.shows(remainsX[i], remainsY[i], 16f)) {
                batch.setColor(1f, 1f, 1f, Math.min(1f, (REMAINS_SECONDS - age) / REMAINS_FADE_SECONDS));
                art.remains[remainsKind[i]].draw(batch, remainsX[i], remainsY[i], scale);
            }
        }
        batch.setColor(1f, 1f, 1f, 1f);
        // O barco vem antes da muralha: por cima dela, parecia navegar na pedra.
        for (int v = 0; v < Villages.CAPACITY; v++) {
            int pier = villages.exists(v) ? boats.pierOf(v) : Boats.NONE;
            if (pier != Boats.NONE) {
                int dock = boats.dockOf(v);
                float x = px((pier % width + dock % width) * 0.5f + 0.5f);
                float y = py((pier / width + dock / width) * 0.5f + 0.5f);
                if (view.shows(x, y, 40f)) {
                    art.pier.draw(batch, x, y - 2f, 1f);
                }
            }
        }
        for (int b = 0; b < Boats.CAPACITY; b++) {
            if (!boats.isActive(b)) {
                continue;
            }
            float x = px(boats.xOf(b));
            float y = py(boats.yOf(b));
            int shore = boats.pierOf(boats.homeOf(b));
            if (shore != Boats.NONE && boats.kindOf(b) == Boats.Kind.FISHER) {
                float gone = (float) Math.hypot(boats.xOf(b) - shore % width - 0.5f, boats.yOf(b) - shore / width - 0.5f);
                float pull = Math.max(0f, 1f - gone / 6f);
                int berth = berthOf(boats.homeOf(b), shore, width, now);
                x += pull * (berth % width - shore % width) * TileMapping.TILE_SIZE;
                y -= pull * (berth / width - shore / width) * TileMapping.TILE_SIZE;
            }
            if (!view.shows(x, y, 48f * scale)) {
                continue;
            }
            int frame = (int) (now * 2f + b) & 1;
            Sheet.Piece piece = boats.kindOf(b) == Boats.Kind.FERRY ? art.ferry[frame]
                    : boats.legOf(b) == Boats.Leg.FISHING ? art.net[frame] : art.boat[frame];
            if (boats.facesLeft(b)) {
                piece.drawMirrored(batch, x, y - 2f * scale, scale);
            } else {
                piece.draw(batch, x, y - 2f * scale, scale);
            }
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v)) {
                continue;
            }
            if (customs.has(v) && showsVillage(view, v, 160f)) {
                drawBridge(batch, v, width);
                drawGraves(batch, v, width);
                if (customs.isFeasting(v) && simulation.works().fireOf(v) >= 0) {
                    int fire = simulation.works().fireOf(v);
                    art.table.draw(batch, px(fire % width + 0.5f), py(fire / width - 1.5f), 1f);
                }
            }
        }
    }

    private void drawBridge(SpriteBatch batch, int v, int width) {
        int first = customs.bridgeOf(v);
        if (first == Customs.NONE) {
            return;
        }
        int length = customs.bridgeLength(v);
        boolean across = customs.bridgeAxis(v) == 0;
        for (int k = 0; k < length; k++) {
            int tile = first + k * (across ? 1 : width);
            float x = px(tile % width + 0.5f);
            float y = py(tile / width + 1f);
            boolean laid = customs.bridgeWork(v) * length >= k + 1;
            int end = k == 0 || k == length - 1 ? 1 : 0;
            if (!laid) {
                art.scaffold.draw(batch, x, y, 1f);
            } else if (across) {
                art.bridgeAcross[end].draw(batch, x, y - 1f, 1f);
            } else {
                art.bridgeDown[end].draw(batch, x, y, 1f);
            }
        }
    }

    /** Há uma árvore aqui, ou logo abaixo, e a copa dela cobre este chão. */
    private boolean isUnderLeaves(int tile, int width) {
        FloraMap flora = simulation.flora();
        for (int t = tile, rows = 0; rows < 2 && t < simulation.world().tileCount(); t += width, rows++) {
            if (t >= 0 && flora.kindAt(t) == FloraMap.Kind.TREE) {
                return true;
            }
        }
        return false;
    }

    /** As covas em fileiras; passando do que cabe, as mais antigas viram pedra alta com flor. */
    /** Além disto o cemitério deixa de ser um canto da vila e vira o assunto dela. */
    private static final int MOST_GRAVES = 3;

    private void drawGraves(SpriteBatch batch, int v, int width) {
        int plot = customs.plotOf(v);
        int graves = customs.gravesOf(v);
        if (plot == Customs.NONE || graves == 0) {
            return;
        }
        int room = Customs.PLOT_WIDE * Customs.PLOT_TALL;
        int shown = Math.min(MOST_GRAVES, Math.min((graves + 1) / 2, room / 2)); // uma cova sim, um vão não: lugar de descanso, e não um muro de pedras
        int old = Math.min(room / 2, Math.max(0, graves - room));
        int mix = villages.nameSeedOf(v);
        batch.setColor(0.94f, 0.96f, 0.94f, 0.72f); // um pouco de chão por trás: lápide não compete com gente
        for (int k = 0; k < shown; k++) {
            int chance = Villages.scramble(mix, k) >>> 8;
            int kind = k < old && chance % 3 == 0 ? 3 : k == shown - 1 && graves < room ? 4 : (chance >>> 4) % 3;
            int at = 2 * k + (Customs.PLOT_WIDE % 2 == 0 ? 2 * k / Customs.PLOT_WIDE % 2 : 0);
            int tile = plot + at % Customs.PLOT_WIDE - Customs.PLOT_WIDE / 2 + (at / Customs.PLOT_WIDE - Customs.PLOT_TALL / 2) * width;
            if (isUnderLeaves(tile, width)) {
                continue;
            }
            float x = px(plot % width + at % Customs.PLOT_WIDE - Customs.PLOT_WIDE / 2 + 0.5f);
            float y = py(plot / width + at / Customs.PLOT_WIDE - Customs.PLOT_TALL / 2 + 1f);
            art.grave[kind].draw(batch, x, y, 1f);
        }
        batch.setColor(1f, 1f, 1f, 1f);
    }

    /**
     * O pedaço da muralha que cabe nesta linha do mapa: quem está atrás vem antes
     * dela, e quem está à frente, depois. Desenhada inteira de uma vez, ou todos
     * andavam por cima ou todos sumiam atrás.
     */
    private void drawWallRow(SpriteBatch batch, View view, int row) {
        int width = world.width();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v) || !customs.has(v) || !customs.hasWall(v)) {
                continue;
            }
            int c = customs.wallCenter(v);
            int cx = c % width;
            int cy = c / width;
            if (Math.abs(row - cy) > R || !showsVillage(view, v, 160f)) {
                continue;
            }
            batch.setColor(1f, 1f, 1f, 1f);
            if (Math.abs(row - cy) == R) {
                for (int d = -R; d <= R; d++) {
                    if (customs.isWall(v, cx + d, row)) {
                        face(v, cx + d, row).draw(batch, px(cx + d + 0.5f), py(row + 1f), 1f);
                    }
                }
            }
            // O muro de lado vai uma linha adiantado: a torre e o portão ficam por cima da ponta dele.
            int d = row + 1 - cy;
            if (d < R) {
                if (customs.isWall(v, cx - R, cy + d)) {
                    side(v, cx - R, cy + d, d).draw(batch, px(cx - R + 0.5f), py(cy + d + 1f), 1f);
                }
                if (customs.isWall(v, cx + R, cy + d)) {
                    side(v, cx + R, cy + d, d).draw(batch, px(cx + R + 0.5f), py(cy + d + 1f), 1f);
                }
            }
            if (Math.abs(row - cy) == R) {
                drawTower(batch, v, cx - R, row);
                drawTower(batch, v, cx + R, row);
            }
            int gate = customs.gateTile(v);
            if (gate != Customs.NONE && gate / width == row && customs.isWalled(v)) {
                boolean aside = customs.gateSide(v) % 2 == 1;
                Sheet.Piece piece = !customs.gateStands(v) ? art.gateFallen
                        : customs.gateClosed(v) ? art.gateShut : aside ? art.gateAside : art.gateOpen;
                piece.draw(batch, px(gate % width + 0.5f), py(row + 1f), 1f);
            }
        }
    }

    private Sheet.Piece face(int v, int x, int y) {
        return customs.isPostern(v, x, y) ? art.postern[customs.gateClosed(v) ? 2 : 0] : art.wall[x & 1];
    }

    /** O muro de lado: uma torrinha de quatro em quatro tiles, e a portinhola no meio. */
    private Sheet.Piece side(int v, int x, int y, int d) {
        return customs.isPostern(v, x, y) ? art.postern[customs.gateClosed(v) ? 3 : 1] : Math.abs(d) == 4 ? art.turret : art.wallSide;
    }

    private void drawTower(SpriteBatch batch, int v, int x, int y) {
        if (customs.isWall(v, x, y)) {
            art.tower.draw(batch, px(x + 0.5f), py(y + 1f), 1f);
        }
    }

    // ---------------------------------------------------------------- frente

    /** O que fica na frente das pessoas ou no ar. Chamar depois das criaturas. */
    public void renderFront(SpriteBatch batch, View view, float scale, float minScale) {
        float now = simulation.elapsedSeconds();
        int width = world.width();
        boolean near = minScale <= 1.6f;
        boolean night = simulation.climate().daylight() < 0.5f;
        batch.setColor(1f, 1f, 1f, 1f);
        Arrays.fill(kiteChild, -1L);
        Wars wars = simulation.wars();
        CreaturePool pool = simulation.creatures();
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            float x = px(c.x);
            float y = py(c.y);
            if (!near || !c.species.isPerson() || people.isHidden(c) || !view.shows(x, y, 24f * scale)) {
                continue;
            }
            int slot = c.slot();
            float head = y + (people.figureOf(c).tall - 2) * scale;
            if (c.state == CreatureState.WANDERING) {
                int mood = customs.moodOf(c);
                if (mood == Customs.FEASTING && (slot + (int) (now * 1.5f)) % 3 == 0) {
                    float rise = (now * 9f + slot * 3f) % 9f;
                    art.note[slot & 1].draw(batch, x + ((slot & 2) - 1) * 4f * scale, head + (6f + rise) * scale, scale);
                } else if (mood == Customs.PLAYING && people.isPlain(c) && !simulation.forces().isShaken(c.x, c.y) && !isFireNear(c)) {
                    int v = villages.nearestOf(c.factionId, c.x, c.y);
                    if (v != Villages.NONE && (kiteChild[v] < 0L || c.id < kiteChild[v])) {
                        kiteChild[v] = c.id;
                        kiteX[v] = x;
                        kiteY[v] = y;
                    }
                }
            }
            if (c.health < WOUNDED && c.state == CreatureState.WANDERING && !c.soldier && people.isPlain(c) && !people.isRunning(c)) {
                art.bandage.draw(batch, x, head - 2f * scale, scale);
            }
            if (simulation.isFleeing(c) && people.isRunning(c)) { // quem foge levanta poeira: de longe se vê que corre
                art.dust[(int) (now * 8f + slot) & 1].draw(batch, x - people.headingOf(c) * 7f * scale, y, scale);
            }
            if (c.soldier && c.state == CreatureState.MARCHING) {
                int march = wars.marchOf(c.factionId);
                if (march != Wars.NONE && wars.phaseOf(march) == Wars.Phase.MARCHING
                        && wars.stepsToGoal(march, world.index(c.tileX(), c.tileY())) <= 7) {
                    art.dust[(int) (now * 6f + slot) & 1].draw(batch, x, y, scale); // a carga levanta poeira
                }
            }
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v)) {
                continue;
            }
            if (customs.has(v) && showsVillage(view, v, 160f)) {
                int fire = simulation.works().fireOf(v);
                if (customs.isFeasting(v) && fire >= 0) {
                    float x = px(fire % width + 0.5f);
                    float y = py(fire / width + 0.5f);
                    int flutter = (int) (now * 3f) & 1;
                    art.lantern.draw(batch, x - 32f, y, 1f);
                    art.lantern.draw(batch, x + 32f, y, 1f);
                    art.lantern.draw(batch, x, y + 20f, 1f);
                    art.bunting[flutter].draw(batch, x - 16f, y + 15f, 1f);
                    art.bunting[1 - flutter].draw(batch, x + 16f, y + 15f, 1f);
                }
                if (kiteChild[v] >= 0L && near) {
                    drawKite(batch, kiteX[v], kiteY[v], now + v, scale);
                }
            }
            drawLighthouse(batch, view, v, width, now, night);
        }
    }

    /** O cortejo passa na ordem das linhas: por trás das casas que estão na frente dele. */
    void renderRow(SpriteBatch batch, View view, float scale, int row) {
        drawWallRow(batch, view, row);
        float now = simulation.elapsedSeconds();
        for (int f = 0; f < Customs.FUNERALS; f++) {
            if (!customs.isFuneral(f) || (int) customs.funeralY(f) != row || people.isAtWall(customs.funeralX(f), customs.funeralY(f))) {
                continue;
            }
            float x = px(customs.funeralX(f));
            float y = py(customs.funeralY(f));
            if (view.shows(x, y, 24f * scale)) {
                // A maca só se vê nos ombros de dois: no chão, ninguém entendia o que era. Num desastre, eles fogem.
                if (simulation.forces().isShaken(customs.funeralX(f), customs.funeralY(f))) {
                    continue;
                }
                int stage = customs.funeralStage(f);
                float lift = people.drawBearers(batch, customs.funeralVillage(f), x, y, stage == Customs.BURY
                        ? Figure.Gesture.MOURN : Figure.Gesture.CARRY, stage == Customs.WALK ? now : 0f, scale);
                if (stage != Customs.BURY && lift > 0f) {
                    art.bier.draw(batch, x, y + lift, scale);
                }
            }
        }
    }

    /** Com casa ardendo por perto ninguém solta pipa. */
    private boolean isFireNear(Creature c) {
        for (int i = 0; i < simulation.fire().count(); i++) {
            int tile = simulation.fire().burningAt(i);
            if (Math.abs(tile % world.width() - c.x) < 12f && Math.abs(tile / world.width() - c.y) < 9f) {
                return true;
            }
        }
        return false;
    }

    private void drawKite(SpriteBatch batch, float x, float y, float now, float scale) {
        float sway = (float) Math.sin(now * 1.7f);
        float topX = x + (10f + 3f * sway) * scale;
        float topY = y + (17f + 2f * (float) Math.cos(now * 2.3f)) * scale;
        float handY = y + 9f * scale;
        for (int k = 1; k < 22; k++) { // inteiro, da mão da criança até ela: é o fio que diz que é pipa
            float t = k / 22f;
            // O fio faz barriga.
            art.dot.draw(batch, Math.round(x + (topX - x) * t), Math.round(handY + (topY - handY) * t * t), scale);
        }
        art.kite[(int) (now * 4f) & 1].draw(batch, topX, topY + 9f * scale, scale);
    }

    private final int[] berth = new int[Villages.CAPACITY];
    private final int[] berthPier = new int[Villages.CAPACITY];
    private final float[] berthLooked = new float[Villages.CAPACITY];
    private static final int BERTH_TILES = 4;

    /**
     * Onde se desenha o barco de pesca parado: no mar mais aberto perto do cais.
     * Encostado num canal apertado, ele parecia andar na areia, atrás das casas.
     */
    private int berthOf(int v, int pier, int width, float now) {
        if (berthPier[v] == pier + 1 && now < berthLooked[v] && now > berthLooked[v] - 10f) {
            return berth[v];
        }
        berthPier[v] = pier + 1;
        berthLooked[v] = now + 10f;
        int best = pier;
        int least = Integer.MAX_VALUE;
        for (int dy = -BERTH_TILES; dy <= BERTH_TILES; dy++) {
            for (int dx = -BERTH_TILES; dx <= BERTH_TILES; dx++) {
                int land = 0;
                for (int k = 1; k <= BERTH_TILES; k++) { // só para onde se vai por água
                    land += isLand(pier % width + Math.round(dx * k / (float) BERTH_TILES),
                            pier / width + Math.round(dy * k / (float) BERTH_TILES)) ? 100 : 0;
                }
                // A casa logo abaixo sobe na tela e taparia o barco: por isso olha mais para o sul.
                for (int y = -1; y <= 3; y++) {
                    for (int x = -2; x <= 2; x++) {
                        land += isLand(pier % width + dx + x, pier / width + dy + y) ? 4 : 0;
                    }
                }
                land += Math.abs(dx) + Math.abs(dy);
                if (land < least) {
                    least = land;
                    best = pier + dy * width + dx;
                }
            }
        }
        berth[v] = best;
        return best;
    }

    private boolean isLand(int x, int y) {
        World world = simulation.world();
        return !world.inBounds(x, y) || !world.tileAtUnsafe(x, y).isWater();
    }

    private static final float TOWER_SECONDS = 3f;
    /** Onde fica a lanterna na torre desenhada: o facho sai dela. */
    static final float LAMP_HEIGHT = 28.5f;
    /** O cais pode andar um pouco pela praia sem a torre ir atrás. */
    private static final int TOWER_TILES = 18;
    private final int[] towerAt = new int[Villages.CAPACITY];
    private final int[] towerDock = new int[Villages.CAPACITY];
    private final float[] towerLooked = new float[Villages.CAPACITY];

    /** Ao lado do cais, numa ponta livre da praia: no meio da vila a torre taparia a praça. */
    private int towerSpot(int dock, int pier, int width) {
        int outX = pier % width - dock % width;
        int outY = pier / width - dock / width;
        for (int pass = 0; pass < 2; pass++) { // primeiro em terra; se a praia está cheia, numa pedra no mar
            for (int away = 4; away <= 10; away++) { // mais perto que isto, a torre tapa o barco no cais
                for (int side = -1; side <= 1; side += 2) {
                    for (int in = 0; in <= 3; in++) {
                        int out = pass == 0 ? -in : in + 1;
                        int x = dock % width + outY * side * away + outX * out;
                        int y = dock / width + outX * side * away + outY * out;
                        if (isFreeShore(x, y, pass >= 1, 2)) {
                            return y * width + x;
                        }
                    }
                }
            }
        }
        // Vila de enseada: a praia toda é casa. A pedra livre mais perto, mesmo um pouco longe.
        for (int ring = 4; ring <= 14; ring++) {
            for (int y = -ring; y <= ring; y++) {
                for (int x = -ring; x <= ring; x += Math.abs(y) == ring ? 1 : 2 * ring) {
                    if (Math.abs(x) >= 4 && isFreeShore(pier % width + x, pier / width + y, true, 2)) {
                        return (pier / width + y) * width + pier % width + x;
                    }
                }
            }
        }
        return Boats.NONE; // não cabe em lugar nenhum: melhor sem torre que no meio das casas
    }

    private boolean isFreeShore(int x, int y, boolean sea, int room) {
        if (!world.inBounds(x - 2, y - 4) || !world.inBounds(x + 2, y + 1) || (sea ? !world.tileAtUnsafe(x, y).isWater() || world.tileAtUnsafe(x, y) == TileType.RIVER : !world.tileAtUnsafe(x, y).isFirm())) {
            return false;
        }
        // A torre tem cinco tiles de altura: nada atrás dela, nem ela em cima de uma porta.
        for (int row = y - 2 - room; row <= y + 1; row++) {
            for (int column = x - room; column <= x + room; column++) {
                int tile = world.index(column, row);
                if (simulation.forces().isEmber(column + 0.5f, row + 0.5f) || villages.villageAt(tile) != Villages.NONE || villages.ruins().levelAt(tile) != 0 || simulation.works().placeAt(tile) != com.emannuel.mundovivo.sim.faction.Works.Place.NONE) {
                    return false;
                }
            }
        }
        return true;
    }

    private void drawLighthouse(SpriteBatch batch, View view, int v, int width, float now, boolean night) {
        float work = boats.lighthouse(v);
        int dock = boats.dockOf(v);
        if (work <= 0f || dock == Boats.NONE) {
            return;
        }
        int pier = boats.pierOf(v);
        if (now >= towerLooked[v] || now < towerLooked[v] - TOWER_SECONDS) { // a praia muda devagar: olha de novo só de vez em quando
            towerLooked[v] = now + TOWER_SECONDS;
            // Torre não muda de lugar: só sai se alguém construiu ali, ou se o cais é outro.
            if (towerDock[v] == 0 || towerAt[v] == Boats.NONE || Math.hypot(towerAt[v] % width - dock % width, towerAt[v] / width - dock / width) > TOWER_TILES
                    || !isFreeShore(towerAt[v] % width, towerAt[v] / width, world.tileAtUnsafe(towerAt[v] % width, towerAt[v] / width).isWater(), 1)) {
                towerAt[v] = towerSpot(dock, pier, width);
                towerDock[v] = dock + 1;
            }
        }
        int spot = towerAt[v];
        if (spot == Boats.NONE) {
            return;
        }
        float x = px(spot % width + 0.5f);
        float y = py(spot / width + 1f);
        if (!view.shows(x, y, 64f)) {
            return;
        }
        if (world.tileAtUnsafe(spot % width, spot / width).isWater()) {
            art.reef.draw(batch, x, y, 1f);
        }
        if (work < 1f) {
            art.lighthouseWorks.draw(batch, x, y, 1f);
            return;
        }
        art.lighthouse[night ? 1 : 0].draw(batch, x, y, 1f);
        if (night) {
            batch.setColor(1f, 1f, 1f, 0.14f + 0.02f * (float) Math.sin(now * 3f));
            for (float size = 1f; size > 0.4f; size -= 0.28f) { // a luz perde força longe da lanterna
                if (((int) (now / 2.5f) + v & 1) == 0) {
                    art.beam.draw(batch, x + 3f, y + LAMP_HEIGHT, size);
                } else {
                    art.beam.drawMirrored(batch, x - 3f, y + LAMP_HEIGHT, size);
                }
            }
            batch.setColor(1f, 1f, 1f, 1f);
        }
    }

    // ---------------------------------------------------------------- restos

    /** Quem estava vivo no quadro passado e caiu em combate deixa algo no chão: lança, escudo, elmo, estandarte. */
    private void watchTheFallen(float now) {
        CreaturePool pool = simulation.creatures();
        for (int slot = 0; slot < seenId.length; slot++) {
            if (seenId[slot] < 0L) {
                continue;
            }
            Creature c = pool.isAlive(slot) ? pool.bySlot(slot) : null;
            if (c != null && c.id == seenId[slot]) {
                continue;
            }
            // A causa de quem acabou de morrer, e não a ferida de outro dia: velho que lutou em moço não deixa escudo.
            String cause = c == null ? pool.bySlot(slot).lastDamageCause : seenCause[slot];
            if (Creature.CAUSE_ARROW.equals(cause) || Creature.CAUSE_COMBAT.equals(cause)) {
                int i = nextRemains++ % MOST_REMAINS;
                int open = openGround((int) seenX[slot], (int) seenY[slot]);
                boolean moved = open != world.index((int) seenX[slot], (int) seenY[slot]);
                remainsX[i] = (moved ? px(open % world.width() + 0.5f) : px(seenX[slot])) + (seenId[slot] % 5L - 2L);
                remainsY[i] = moved ? py(open / world.width() + 0.6f) : py(seenY[slot]);
                remainsAt[i] = now;
                // As flechas fincadas viravam uma moita preta que ninguém entendia: fica a lança ou o escudo de quem caiu.
                remainsKind[i] = (byte) (seenId[slot] % 7L == 0L ? 4 : seenId[slot] % 3L == 0L ? 3 : seenId[slot] % 2L);
            }
            seenId[slot] = -1L;
        }
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            int slot = c.slot();
            seenId[slot] = c.id;
            seenX[slot] = c.x;
            seenY[slot] = c.y;
            seenCause[slot] = c.health < 1f ? c.lastDamageCause : null;
        }
    }
}
