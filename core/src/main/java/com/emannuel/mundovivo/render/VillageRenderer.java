package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.Arrows;
import com.emannuel.mundovivo.sim.Crafts;
import com.emannuel.mundovivo.sim.Fire;
import com.emannuel.mundovivo.sim.Journeys;
import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.Tales;
import com.emannuel.mundovivo.sim.Waters;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.faction.Ruins;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.World;

import java.util.Arrays;

/**
 * Desenha as casas das vilas, com a bandeira na cor do reino, e o que há em
 * volta delas: fogueira, depósito, lavoura e moinho.
 *
 * <p>A vila cresce à vista: cada casa é tenda, depois de madeira, depois de
 * pedra, e o depósito mostra o que há nele. Tudo é lido da simulação. A casa principal é maior e tem bandeira. Quem chama é o
 * {@link CreatureRenderer}, linha por linha do mapa, para quem passa na
 * frente cobrir a casa e a casa cobrir quem passa atrás.
 */
public final class VillageRenderer implements Disposable {

    /** O que sobra para fora do pé de uma casa, árvore ou pessoa, em pixels do desenho. */
    static final float OVERHANG = 40f;

    /**
     * Quanto da escala mínima dos ícones vale para casa e gente. Elas quase
     * não param de encolher: de longe, o que diz onde há vida é a vila e o
     * nome do reino, e não um amontoado de bonecos por cima do mapa. Medido
     * em docs/decisoes/0017-escala-do-mundo.md.
     */
    static final float FAR = 0.35f;

    /** De mais longe que isto o nome da vila some e fica só o do reino. */
    private static final float NAME_ZOOM = 0.62f;
    private static final float CLOSE_TILES = 20f;

    /** 14 casas de cada uma das 64 vilas, e fogueira, depósito, moinho e forja. */
    private static final int MAX_BUILDINGS = Villages.CAPACITY * (Villages.MAX_HOUSES + 4);

    /** Segundos em cada quadro da chama, e das pás do moinho. */
    private static final float FLAME_SECONDS = 0.16f;
    private static final float SAIL_SECONDS = 0.14f;
    private static final float IDLE_SAIL_SECONDS = 0.55f;

    /** As três pilhas do depósito, da esquerda para a direita. */
    private static final Works.Good[] PILED = {Works.Good.WOOD, Works.Good.STONE, Works.Good.MEAL};

    private static final String[] SWORDS = {
            "m.....m",
            "mm...mm",
            ".mm.mm.",
            "..mmm..",
            ".tm.mt.",
            "tt...tt",
    };

    /** O que cada soldado leva: arco, ou clava; com ferro, machado. */
    private static final String[][] WEAPONS = {
            {"t..", ".t.", "..t", "..t", "..t", ".t.", "t.."},
            {"tt", "tt", "t.", "t.", "t."},
            {"mmt", "mmt", "m.t", "..t", "..t", "..t"},
    };

    /** Que altura a flecha ganha no meio do voo, em parte da distância. */
    private static final float ARROW_ARC = 0.16f;
    private static final Color ARROW_HEAD = new Color(0xE6ECF2FF);
    private static final Color ARROW_SHAFT = new Color(0xA9743FFF);
    private static final Color ARROW_TAIL = new Color(0xF4EFE2FF);
    private static final Color ARROW_EDGE = new Color(0x201820FF);

    private final Villages villages;
    private final Works works;
    private final Crafts crafts;
    private final Simulation simulation;
    private final World world;
    private final Waters waters;

    /** Quantos desenhos de casa cada povo tem, sem e com as principais. */
    private static final int HOUSES = HouseArt.STAGES * HouseArt.VARIANTS;
    private static final int DRAWINGS = HOUSES + HouseArt.HALLS;

    private final Sheet sheet = new Sheet();

    /** De cada povo, as casas por fase e aparência, e depois as principais. */
    private final Sheet.Piece[] walls;
    private final Sheet.Piece[] cloth;
    private final Sheet.Piece[] hearth = new Sheet.Piece[2];
    private final Sheet.Piece[] flames = new Sheet.Piece[WorkArt.FLAMES];
    private final Sheet.Piece[] blaze = new Sheet.Piece[WorkArt.FLAMES];
    private final Sheet.Piece store;
    private final Sheet.Piece[] heaps = new Sheet.Piece[3 * WorkArt.HEAPS];
    private final Sheet.Piece[] crops = new Sheet.Piece[WorkArt.CROP_STAGES * WorkArt.CROP_VARIANTS * WorkArt.CROP_EDGES];
    private final Sheet.Piece mill;
    private final Sheet.Piece[] forge = new Sheet.Piece[2];
    private final Sheet.Piece[] ironHeap = new Sheet.Piece[WorkArt.HEAPS];
    private final Sheet.Piece[] sails = new Sheet.Piece[WorkArt.MILL_TURNS];
    private final Sheet.Piece waterMill;
    private final Sheet.Piece[] wheel = new Sheet.Piece[WorkArt.WHEEL_TURNS];
    /** As barragens: primeiro as que atravessam a tela, por posição da comporta. */
    private final Sheet.Piece[] dams = new Sheet.Piece[2 * WorkArt.DAM_GATES];
    private final Sheet.Piece scaffold;
    private final Sheet.Piece[] ruins = new Sheet.Piece[Species.PEOPLE.length * HOUSES * 2];
    private final Sheet.Piece[] flora = new Sheet.Piece[FloraArt.COUNT];
    private final Sheet.Piece swords;
    private final Flags flags;
    private final Sheet.Piece[] weapons = new Sheet.Piece[WEAPONS.length];
    private final Sheet.Piece white;
    /** A fumaça, da bolinha à bola. */
    private final Sheet.Piece[] puffs = new Sheet.Piece[5];
    private final Creature[] leader = new Creature[Wars.CAPACITY];
    private final int[] leaderSteps = new int[Wars.CAPACITY];
    private final CreatureSprites people;
    private final AnimalSprites animals;

    /** O que está de pé, de cima para baixo no mapa. */
    /** Desde quando cada tile arde, para quem desenha: um fogo novo começa pequeno. */
    private final float[] burningSince;
    private final int[] buildingTiles = new int[MAX_BUILDINGS];
    private final int[] firstOfRow;
    /** Os tiles com casa ou oficina de pé: o que a gente, de longe, não pode tampar. */
    private int buildingCount;
    private int seenVersion = -1;
    private int seenWorks = -1;
    private int seenRuins = -1;
    /** O que estava de pé na última conta, e até quando ficam no chão os restos do que o meteoro levou. */
    private final boolean[] stood;
    private final float[] debrisUntil;
    private static final float DEBRIS_SECONDS = 12f;
    private int seenWaters = -1;

    /** A vila que é capital de cada reino. */
    private int[] capital = new int[0];

    /** A linha do mapa em que cada vila acaba. */
    private final int[] lastRow = new int[Villages.CAPACITY];

    private final String[] names = new String[Villages.CAPACITY];
    private Color[] kingdomColor = new Color[0];
    private final Vector3 projected = new Vector3();

    public VillageRenderer(Simulation simulation) {
        this.simulation = simulation;
        this.villages = simulation.villages();
        this.works = simulation.works();
        this.crafts = simulation.crafts();
        this.world = simulation.world();
        this.waters = simulation.waters();
        this.firstOfRow = new int[world.height() + 1];
        this.stood = new boolean[world.tileCount()];
        this.bornAt = new float[world.tileCount()];
        this.raisedAt = new float[world.tileCount()];
        this.scaffoldedAt = new float[world.tileCount()];
        this.mannedAt = new float[world.tileCount()];
        Arrays.fill(mannedAt, -1000f);
        Arrays.fill(bornAt, -1000f);
        Arrays.fill(raisedAt, -1000f);
        this.debrisUntil = new float[world.tileCount()];
        this.burningSince = new float[world.tileCount()];
        Arrays.fill(burningSince, -1000f);

        walls = new Sheet.Piece[Species.PEOPLE.length * DRAWINGS];
        cloth = new Sheet.Piece[walls.length];
        for (int i = 0; i < walls.length; i++) {
            Species people = Species.PEOPLE[i / DRAWINGS];
            int which = i % DRAWINGS;
            SpriteBook.Page art = which < HOUSES
                    ? HouseArt.house(people, which / HouseArt.VARIANTS, which % HouseArt.VARIANTS)
                    : HouseArt.hall(people, which - HOUSES);
            walls[i] = sheet.add(art.body);
            cloth[i] = sheet.add(art.cloth);
        }
        Drawing[] plants = FloraArt.all();
        for (int i = 0; i < flora.length; i++) {
            flora[i] = sheet.add(plants[i]);
        }
        hearth[0] = sheet.add(Palette.outline(Palette.repaint(WorkArt.hearth(false))));
        hearth[1] = sheet.add(Palette.outline(Palette.repaint(WorkArt.hearth(true))));
        for (int i = 0; i < flames.length; i++) {
            flames[i] = sheet.add(WorkArt.flame(i));
            blaze[i] = sheet.add(WorkArt.blaze(i));
        }
        store = sheet.add(Palette.outline(Palette.repaint(WorkArt.store())));
        for (int i = 0; i < heaps.length; i++) {
            heaps[i] = sheet.add(WorkArt.heap(PILED[i / WorkArt.HEAPS], i % WorkArt.HEAPS + 1));
        }
        for (int i = 0; i < crops.length; i++) {
            int kind = i / WorkArt.CROP_EDGES;
            Drawing crop = Palette.repaint(WorkArt.crop(kind / WorkArt.CROP_VARIANTS, kind % WorkArt.CROP_VARIANTS, i % WorkArt.CROP_EDGES));
            FloraArt.soften(crop, 0.3f); // a roça é chão: quem chama o olho é quem planta
            crops[i] = sheet.add(crop); // rente ao chão: sem fio preto em volta
        }
        mill = sheet.add(Palette.outline(Palette.repaint(WorkArt.mill())));
        forge[0] = sheet.add(Palette.outline(Palette.repaint(WorkArt.forge(false))));
        forge[1] = sheet.add(Palette.outline(Palette.repaint(WorkArt.forge(true))));
        for (int i = 0; i < ironHeap.length; i++) {
            ironHeap[i] = sheet.add(WorkArt.heap(Works.Good.IRON, i + 1));
        }
        for (int i = 0; i < sails.length; i++) {
            sails[i] = sheet.add(WorkArt.sails(i));
        }
        waterMill = sheet.add(Palette.outline(Palette.repaint(WorkArt.waterMill())));
        for (int i = 0; i < wheel.length; i++) {
            wheel[i] = sheet.add(Palette.outline(Palette.repaint(WorkArt.wheel(i))));
        }
        for (int i = 0; i < dams.length; i++) {
            dams[i] = sheet.add(Palette.outline(Palette.repaint(WorkArt.dam(i < WorkArt.DAM_GATES, i % WorkArt.DAM_GATES))));
        }
        for (int i = 0; i < ruins.length; i++) {
            int house = i / 2 % HOUSES;
            ruins[i] = sheet.add(HouseArt.fallen(Species.PEOPLE[i / 2 / HOUSES], house / HouseArt.VARIANTS, house % HouseArt.VARIANTS, i % 2 == 1));
        }
        scaffold = sheet.add(Palette.outline(Palette.repaint(WorkArt.scaffold())));
        swords = sheet.add(stamp(SWORDS));
        flags = new Flags(sheet, simulation.factions());
        for (int i = 0; i < weapons.length; i++) {
            weapons[i] = sheet.add(stamp(WEAPONS[i]));
        }
        Drawing dot = new Drawing(1, 1, 0, 0);
        dot.set(0, 0, 0xFFFFFFFF);
        white = sheet.add(dot);
        for (int i = 0; i < puffs.length; i++) {
            puffs[i] = sheet.add(MeteorArt.disc(i + 1));
        }
        people = new CreatureSprites(sheet);
        animals = new AnimalSprites(sheet);
        sheet.build();
    }

    /** As letras viram desenho, com um halo escuro em volta e o pé no canto de baixo. */
    private static Drawing stamp(String[] letters) {
        Drawing d = new Drawing(letters[0].length() + 2, letters.length + 2, 1, letters.length);
        for (int y = 0; y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                char letter = at(letters, x - 1, y - 1);
                if (letter != '.') {
                    d.set(x, y, colorOf(letter));
                } else if (touchesDrawing(letters, x - 1, y - 1)) {
                    d.set(x, y, 0x1E161CA0);
                }
            }
        }
        return d;
    }

    private static char at(String[] drawing, int x, int y) {
        return y >= 0 && y < drawing.length && x >= 0 && x < drawing[y].length()
                ? drawing[y].charAt(x) : '.';
    }

    private static boolean touchesDrawing(String[] drawing, int x, int y) {
        return at(drawing, x - 1, y) != '.' || at(drawing, x + 1, y) != '.'
                || at(drawing, x, y - 1) != '.' || at(drawing, x, y + 1) != '.';
    }

    private static int colorOf(char letter) {
        switch (letter) {
            case 'm': return 0xE6ECF2FF; // lâmina
            case 't': return 0xC98B4AFF; // cabo
            default: throw new IllegalArgumentException("desenho sem cor: " + letter);
        }
    }

    // ----------------------------------------------------------------- casas

    /** Chamar uma vez por quadro, antes de {@link #renderRow}. */
    void prepare() {
        int total = simulation.factions().factionCount();
        for (int i = kingdomColor.length; i < total; i++) {
            kingdomColor = Arrays.copyOf(kingdomColor, i + 1);
            kingdomColor[i] = KingdomColor.of(simulation.factions(), i);
        }
        if (seenVersion == villages.version() && seenWorks == works.version()
                && seenRuins == villages.ruins().version() && seenWaters == waters.version() && capital.length == total) {
            return;
        }
        if (capital.length < total) {
            capital = new int[total];
        }
        for (int i = 0; i < total; i++) {
            capital[i] = villages.capitalOf(i);
        }
        seenVersion = villages.version();
        seenWorks = works.version();
        seenRuins = villages.ruins().version();
        seenWaters = waters.version();
        buildingCount = 0;
        Arrays.fill(lastRow, 0);
        for (int y = 0; y < world.height(); y++) {
            firstOfRow[y] = buildingCount;
            for (int x = 0; x < world.width(); x++) {
                int tile = world.index(x, y);
                Works.Place place = works.placeAt(tile);
                boolean building = villages.villageAt(tile) != Villages.NONE || place != Works.Place.NONE && place != Works.Place.FIELD;
                if (stood[tile] && !building && (simulation.forces().isShaken(x, y) || simulation.fire().ashAt(tile) > 90)) {
                    debrisUntil[tile] = simulation.elapsedSeconds() + DEBRIS_SECONDS;
                }
                if (!stood[tile] && (villages.villageAt(tile) != Villages.NONE || place == Works.Place.DEPOT) && known) {
                    bornAt[tile] = simulation.elapsedSeconds();
                }
                stood[tile] = building;
                if (debrisUntil[tile] > simulation.elapsedSeconds()
                        || villages.villageAt(tile) != Villages.NONE
                        || place != Works.Place.NONE && place != Works.Place.FIELD
                        || villages.ruins().levelAt(tile) != 0
                        || world.tileAtUnsafe(x, y) == TileType.DAM && waters.damAt(tile) != Waters.NONE) {
                    buildingTiles[buildingCount++] = tile;
                }
                int owner = villages.villageAt(tile) != Villages.NONE ? villages.villageAt(tile)
                        : place != Works.Place.NONE ? works.villageAt(tile) : Villages.NONE;
                if (owner != Villages.NONE && y - villages.centerOf(owner) / world.width() <= 9) {
                    lastRow[owner] = y;
                }
            }
        }
        known = true;
        firstOfRow[world.height()] = buildingCount;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            names[v] = villages.exists(v) ? villages.nameOf(v) : null;
        }
    }

    /** Os bonecos, que moram na mesma folha das casas. */
    CreatureSprites people() {
        return people;
    }

    /** As bandeiras, que também aparecem no nome do reino e na página dele. */
    public Flags flags() {
        return flags;
    }

    AnimalSprites animals() {
        return animals;
    }

    /** Uma planta ou pedra, pelo número de {@link TerrainPainter#thingIndexAt}. */
    Sheet.Piece flora(int index) {
        return flora[index];
    }

    /** As lavouras, rentes ao chão: antes de tudo que fica de pé. */
    void renderFields(SpriteBatch batch, View view, SkyRenderer sky) {
        findHalls();
        batch.setColor(sky.nature(1f));
        for (int v = 0; v < Villages.CAPACITY; v++) {
            for (int i = 0; i < Works.MAX_PLOTS && villages.exists(v); i++) {
                int corner = works.plotOf(v, i);
                if (corner == Villages.NONE || !view.shows(centerX(corner), centerY(corner), OVERHANG)) {
                    continue;
                }
                for (int t = 0; t < Works.PLOT_TILES; t++) {
                    int tile = works.plotTile(corner, t);
                    if (works.isFieldOf(v, tile)) {
                        int width = world.width();
                        int outside = (works.isFieldOf(v, tile - 1) ? 0 : 1) | (works.isFieldOf(v, tile + 1) ? 0 : 2)
                                | (works.isFieldOf(v, tile - width) ? 0 : 4) | (works.isFieldOf(v, tile + width) ? 0 : 8);
                        batch.setColor(sky.nature(1f, STANDING - 0.77f * simulation.fire().ashAt(tile) / Fire.FRESH_ASH)); // roça queimada é chão preto
                        if (works.growthAt(tile) >= Works.RIPE && simulation.fire().ashAt(tile) == 0) {
                            batch.setColor(sky.snowless(STANDING));
                        }
                        crops[(cropStage(works.growthAt(tile)) * WorkArt.CROP_VARIANTS + tile % WorkArt.CROP_VARIANTS) * WorkArt.CROP_EDGES + outside]
                                .draw(batch, centerX(tile) + 0.5f, centerY(tile) - 0.5f, 1f);
                    }
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    private static int cropStage(int growth) {
        return growth == 0 ? 0 : growth >= Works.RIPE ? 4 : growth < 30 ? 1 : growth < 65 ? 2 : 3;
    }

    /** Fogueira, depósito, moinho ou forja. */
    private void drawPlace(SpriteBatch batch, SkyRenderer sky, int tile, float scale, float minScale) {
        int v = works.villageAt(tile);
        float x = centerX(tile);
        float y = centerY(tile) - 3f;
        float now = simulation.elapsedSeconds();
        batch.setColor(Color.WHITE);
        switch (works.placeAt(tile)) {
            case FIRE:
                hearth[works.isLit(v) ? 1 : 0].draw(batch, x, y, scale);
                if (works.isLit(v)) {
                    flames[(int) (now / FLAME_SECONDS + v) % flames.length].draw(batch, x, y + 1.5f * scale, scale);
                    if (minScale <= 1f) {
                        drawSmoke(batch, tile, x, y + 9f);
                    }
                }
                break;
            case DEPOT:
                batch.setColor(sky.nature(1f, 0.96f * (1f - sootAt(tile))));
                float since = now - bornAt[tile];
                boolean inWorks = works.villageOfSite(tile) != Villages.NONE;
                if (inWorks || since >= 0f && since < BUILDING_SECONDS) {
                    store.drawRising(batch, x, y, scale, 0.1f + 0.9f * (inWorks ? works.depotRaised(v) : since / BUILDING_SECONDS));
                    batch.setColor(Color.WHITE);
                    scaffold.draw(batch, x, y, scale);
                    break;
                }
                store.draw(batch, x, y, scale);
                batch.setColor(Color.WHITE);
                for (int i = 0; i < PILED.length; i++) {
                    int size = heapSize(v, PILED[i]);
                    if (size > 0) {
                        heaps[i * WorkArt.HEAPS + size - 1].draw(batch, x + (i * 6 - 6) * scale, y + scale, scale);
                    }
                }
                int bars = Math.min(ironHeap.length, (works.stockOf(v, Works.Good.IRON) + 1) / 2);
                if (bars > 0) {
                    ironHeap[bars - 1].draw(batch, x + 8f * scale, y - 2f * scale, scale);
                }
                break;
            case FORGE:
                boolean hot = crafts.isForging(v);
                batch.setColor(hot ? Color.WHITE : sky.nature(1f, 0.96f * (1f - sootAt(tile))));
                forge[hot ? 1 : 0].draw(batch, x, y, scale);
                batch.setColor(Color.WHITE);
                if (works.villageOfSite(tile) != Villages.NONE) {
                    scaffold.draw(batch, x, y, scale);
                } else if (hot && minScale <= 1f) {
                    drawSmoke(batch, tile, x + 4f, y + 14f);
                }
                break;
            case WATERMILL:
                drawWaterMill(batch, sky, tile, v, scale, minScale);
                break;
            default:
                batch.setColor(sky.nature(1f, 0.96f * (1f - sootAt(tile))));
                mill.draw(batch, x, y, scale);
                batch.setColor(Color.WHITE);
                if (works.villageOfSite(tile) != Villages.NONE) {
                    scaffold.draw(batch, x, y, scale);
                } else {
                    int turn = (int) (now / (works.isMilling(v) ? SAIL_SECONDS : IDLE_SAIL_SECONDS)) % sails.length; // vento sempre há
                    sails[turn].draw(batch, x, y + WorkArt.MILL_HUB * scale, scale);
                }
                break;
        }
    }

    /** De nada a {@link WorkArt#HEAPS}; qualquer coisa guardada já se vê. */
    private int heapSize(int v, Works.Good good) {
        int stock = works.stockOf(v, good) + (good == Works.Good.MEAL ? works.stockOf(v, Works.Good.GRAIN) : 0);
        int full = good == Works.Good.STONE ? 16 : 24;
        return Math.min(WorkArt.HEAPS, (stock * WorkArt.HEAPS + full - 1) / full);
    }

    /** As construções de uma linha do mapa. */
    void renderRow(SpriteBatch batch, View view, SkyRenderer sky, int row, float minScale) {
        float scale = Math.max(1f, minScale * FAR);
        drawNewSites(batch, view, sky, row, scale);
        for (int i = firstOfRow[row]; i < firstOfRow[row + 1]; i++) {
            int tile = buildingTiles[i];
            if (!view.shows(centerX(tile), centerY(tile), OVERHANG * scale)) {
                continue;
            }
            if (works.placeAt(tile) != Works.Place.NONE) {
                drawPlace(batch, sky, tile, scale, minScale);
                continue;
            }
            if (world.tileAtUnsafe(tile % world.width(), row) == TileType.DAM) {
                drawDam(batch, sky, tile, scale);
                continue;
            }
            int v = villages.villageAt(tile);
            if (v == Villages.NONE && villages.ruins().levelAt(tile) == 0) {
                float left = debrisUntil[tile] - simulation.elapsedSeconds();
                if (left > 0f) { // tenda, forja ou depósito: os restos ficam um tempo no chão
                    batch.setColor(1f, 1f, 1f, Math.min(1f, left / 3f));
                    ruinOf(tile, 0, false).draw(batch, centerX(tile), centerY(tile) - 3f, scale);
                    batch.setColor(Color.WHITE);
                }
                continue;
            }
            if (v == Villages.NONE) {
                drawRuin(batch, sky, tile, scale);
                continue;
            }
            boolean hall = hallTile[v] == tile;
            int look = Villages.scramble(tile, 7) >>> 8;
            int drawing = villages.builtBy(tile).people * DRAWINGS + (hall ? HOUSES + hallOf(v)
                    : villages.levelOf(tile) * HouseArt.VARIANTS + look % HouseArt.VARIANTS);
            // Um pouco fora do prumo, para a rua não parecer tabuleiro.
            float x = centerX(tile) + (hall ? 0 : (look >>> 4) % 5 - 2);
            float y = centerY(tile) - 3f + (hall ? 0 : (look >>> 8) % 4);
            // Cada casa tem a sua tinta, e metade delas olha para o outro lado: rua, e não carimbo.
            float soot = sootAt(tile);
            float paint = (hall ? 0.96f : 0.80f + 0.08f * ((look >>> 12) % 3)) * (1f - soot);
            boolean turned = !hall && (look >>> 15 & 1) == 1;
            batch.setColor(sky.nature(1f, paint));
            Color kingdom = kingdomColor[villages.factionOf(v)];
            float age = simulation.elapsedSeconds() - bornAt[tile];
            if (age >= 0f && age < BUILDING_SECONDS && bornAt[tile] - raisedAt[tile] > 3f) {
                // Casa nova sobe do chão dentro do andaime: pronta de um quadro para o outro, parecia truque.
                scaffold.draw(batch, x, y, scale);
                walls[drawing].drawRising(batch, x, y, scale, 0.1f + 0.9f * age / BUILDING_SECONDS);
                batch.setColor(kingdom.r * paint, kingdom.g * paint, kingdom.b * paint, 1f);
                cloth[drawing].drawRising(batch, x, y, scale, 0.1f + 0.9f * age / BUILDING_SECONDS);
                batch.setColor(Color.WHITE);
                continue;
            }
            if (simulation.fire().isBurning(tile) && soot > SINKS_FROM) {
                // O telhado cede: a casa afunda aos poucos, e só depois é ruína.
                float part = 1f - 0.9f * (soot - SINKS_FROM) / (MOST_SOOT - SINKS_FROM) * 0.6f;
                walls[drawing].drawRising(batch, x, y, scale, part);
                batch.setColor(0.13f, 0.11f, 0.12f, 1f);
                cloth[drawing].drawRising(batch, x, y, scale, part);
                batch.setColor(Color.WHITE);
                continue;
            }
            drawHouse(batch, walls[drawing], x, y, scale, turned);
            batch.setColor(kingdom.r * paint, kingdom.g * paint, kingdom.b * paint, 1f);
            drawHouse(batch, cloth[drawing], x, y, scale, turned);
            batch.setColor(Color.WHITE);
            if (simulation.tales().markAt(tile) != Tales.NONE) {
                drawFloodMark(batch, sky, tile, x, y, scale);
            }
            if (works.villageOfSite(tile) != Villages.NONE && !(age >= 0f && age < SETTLED_SECONDS)) {
                // Casa que acabou de subir não volta ao andaime na frente do jogador, mesmo que já a aumentem.
                drawPoles(batch, tile, x, y, scale);
            }
            if (hall && capital[villages.factionOf(v)] == v) {
                flags.drawOnPole(batch, villages.factionOf(v), x - 17f * scale, y - 2f * scale, scale);
            }
            if (villages.residentsOf(v) > 0 && villages.levelOf(tile) > Villages.TENT && minScale <= 1f) {
                drawSmoke(batch, tile, x + 4f, y + (walls[drawing].height() - 4f) * scale);
            }
        }
    }

    /** O andaime da casa que aumenta: arma-se quando chega quem trabalha nela, e sai quando a obra fica sozinha. */
    private void drawPoles(SpriteBatch batch, int tile, float x, float y, float scale) {
        float now = simulation.elapsedSeconds();
        if (isManned(tile)) {
            if (now - mannedAt[tile] > POLES_STAY_SECONDS || now < mannedAt[tile]) {
                scaffoldedAt[tile] = now;
            }
            mannedAt[tile] = now;
        }
        float alone = now - mannedAt[tile];
        if (alone >= 0f && alone < POLES_STAY_SECONDS) {
            float part = Math.min(0.15f + (now - scaffoldedAt[tile]) / SCAFFOLD_SECONDS, (POLES_STAY_SECONDS - alone) / SCAFFOLD_SECONDS);
            scaffold.drawRising(batch, x, y, scale, Math.min(1f, part));
        }
    }

    private boolean isManned(int tile) {
        for (int i = 0; i < simulation.population(); i++) {
            Creature c = simulation.creatures().activeAt(i);
            if (c.targetTile == tile && simulation.labour().jobOf(c) == Labour.Job.BUILD) {
                return true; // quem ainda vem a caminho também conta: o andaime espera por ele
            }
        }
        return false;
    }

    /** Quem bate vai buscar material e volta: o andaime espera um pouco, mas sem ninguém a caminho ele sai. */
    private static final float POLES_STAY_SECONDS = 7f;
    private final float[] mannedAt;

    private static void drawHouse(SpriteBatch batch, Sheet.Piece piece, float x, float y, float scale, boolean turned) {
        if (turned) {
            piece.drawMirrored(batch, x, y, scale);
        } else {
            piece.draw(batch, x, y, scale);
        }
    }

    /** Até onde a água subiu na parede: a lama embaixo, e a risca escura no alto dela. */
    private void drawFloodMark(SpriteBatch batch, SkyRenderer sky, int tile, float x, float y, float scale) {
        Color light = sky.nature(1f);
        for (int i = -5; i <= 5; i++) {
            int look = Villages.scramble(tile, i) >>> 8;
            float top = 4f + look % 2;
            batch.setColor(0.25f * light.r, 0.18f * light.g, 0.12f * light.b, 0.9f);
            white.draw(batch, x + i * scale, y + top * scale, scale);
            // Manchas soltas de lama daí para baixo: a parede e a porta continuam à vista.
            batch.setColor(0.45f * light.r, 0.35f * light.g, 0.24f * light.b, 0.8f);
            for (int h = 0; h < top; h++) {
                if ((look >> 2 + h & 3) == 0 || h == top - 1 && (look & 2) == 0) {
                    white.draw(batch, x + i * scale, y + h * scale, scale);
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void drawDam(SpriteBatch batch, SkyRenderer sky, int tile, float scale) {
        int dam = waters.damAt(tile);
        if (dam == Waters.NONE) {
            return;
        }
        boolean across = Math.abs(waters.nextOf(tile) - tile) != 1;
        batch.setColor(sky.nature(1f, STANDING));
        dams[(across ? 0 : WorkArt.DAM_GATES) + waters.gateOf(dam)].draw(batch, centerX(tile), centerY(tile), scale);
        batch.setColor(Color.WHITE);
    }

    /**
     * A roda gira quando a água dá conta, haja grão ou não: isso é força. A
     * poeira de farinha na porta só sai quando há farinha saindo.
     */
    private void drawWaterMill(SpriteBatch batch, SkyRenderer sky, int tile, int v, float scale, float minScale) {
        float x = centerX(tile);
        float y = centerY(tile) - 3f;
        int side = waters.sideOfWater(tile);
        int flow = waters.flowBeside(tile);
        boolean ready = works.villageOfSite(tile) == Villages.NONE;
        boolean turning = ready && flow >= Waters.WHEEL;
        // Com mais água, mais depressa.
        float pace = SAIL_SECONDS * Waters.WHEEL / Math.max(Waters.WHEEL, Math.min(4 * Waters.WHEEL, flow));
        int turn = turning ? (int) (simulation.elapsedSeconds() / pace) % wheel.length : 0;
        float wheelX = x + (side == 0 ? 9f : side == 1 ? -10f : 0f) * scale;
        float wheelY = y + (side == 2 ? -1f : side == 3 ? 16f : 4f) * scale;
        Color light = sky.nature(1f, 0.96f * (1f - sootAt(tile)));
        if (side == 3) {
            batch.setColor(light);
            wheel[turn].draw(batch, wheelX, wheelY, scale);
        }
        batch.setColor(light);
        waterMill.draw(batch, x, y, scale);
        if (side != 3) {
            wheel[turn].draw(batch, wheelX, wheelY, scale);
        }
        if (turning && minScale <= 1f) {
            for (int i = 0; i < 4; i++) { // a espuma onde a pá entra na água
                float beat = (simulation.elapsedSeconds() * 1.7f + i * 0.31f) % 1f;
                batch.setColor(0.92f, 0.97f, 1f, 0.9f * (1f - beat));
                white.draw(batch, wheelX + (float) Math.floor((i - 1.5f) * 3f), wheelY - 7f + (float) Math.floor(beat * 3f), 1f);
            }
        }
        batch.setColor(Color.WHITE);
        if (!ready) {
            scaffold.draw(batch, x, y, scale);
        } else if (works.isMilling(v) && minScale <= 1f) {
            for (int i = 0; i < 4; i++) {
                float drift = (simulation.elapsedSeconds() * 0.6f + i / 4f) % 1f;
                batch.setColor(0.98f, 0.95f, 0.84f, 0.9f * (1f - drift));
                white.draw(batch, x - 1f + (float) Math.floor(drift * 5f) - i % 2 * 2f, y + 1f + (float) Math.floor(drift * 4f), 1f + i % 2);
            }
            batch.setColor(Color.WHITE);
        }
    }

    /** O que restou da casa que estava aqui: a do mesmo povo, com a mesma aparência. */
    private Sheet.Piece ruinOf(int tile, int level, boolean old) {
        int house = villages.builtBy(tile).people * HOUSES + level * HouseArt.VARIANTS + (Villages.scramble(tile, 7) >>> 8) % HouseArt.VARIANTS;
        return ruins[house * 2 + (old ? 1 : 0)];
    }

    private void drawRuin(SpriteBatch batch, SkyRenderer sky, int tile, float scale) {
        Ruins left = villages.ruins();
        batch.setColor(sky.nature(Math.min(1f, left.wholeness(tile) * 6f), STANDING));
        ruinOf(tile, left.levelAt(tile), left.wholeness(tile) < 0.6f).draw(batch, centerX(tile), centerY(tile) - 3f, scale);
        batch.setColor(Color.WHITE);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            for (int k = 0; k < Villages.SITES && villages.exists(v); k++) {
                if (villages.siteOf(v, k) == tile) {
                    drawSite(batch, sky, v, tile, scale);
                }
            }
        }
    }

    /** As casas novas que sobem nesta linha em terra livre: o andaime vem antes da casa. */
    private void drawNewSites(SpriteBatch batch, View view, SkyRenderer sky, int row, float scale) {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            int tile = villages.siteOf(v, 0); // em terra livre, uma de cada vez
            if (tile != Villages.NONE && tile / world.width() == row && villages.ruins().levelAt(tile) == 0
                    && villages.villageAt(tile) == Villages.NONE && works.placeAt(tile) == Works.Place.NONE
                    && view.shows(centerX(tile), centerY(tile), OVERHANG * scale)) {
                drawSite(batch, sky, v, tile, scale);
            }
        }
    }

    private void drawSite(SpriteBatch batch, SkyRenderer sky, int v, int tile, float scale) {
        if (villages.isScaffolded(v, tile)) {
            // A casa sobe atrás do andaime, do chão para o telhado: vê-se quanto falta.
            int drawing = villages.peopleOf(v).people * DRAWINGS + (hallTile[v] == tile ? HOUSES + hallOf(v)
                    : (Villages.scramble(tile, 7) >>> 8) % HouseArt.VARIANTS);
            float part = 0.25f + 0.7f * villages.raisedPart(v, tile);
            float now = simulation.elapsedSeconds();
            if (now - raisedAt[tile] > 1f || now < raisedAt[tile]) {
                scaffoldedAt[tile] = villages.raisedPart(v, tile) < 0.2f ? now : now - SCAFFOLD_SECONDS; // obra já andada não recomeça
            }
            raisedAt[tile] = now;
            float poles = Math.min(1f, 0.15f + (now - scaffoldedAt[tile]) / SCAFFOLD_SECONDS);
            batch.setColor(sky.nature(1f, STANDING));
            if (poles >= 1f) {
                walls[drawing].drawRising(batch, centerX(tile), centerY(tile) - 3f, scale, part);
                batch.setColor(kingdomColor[villages.factionOf(v)]);
                cloth[drawing].drawRising(batch, centerX(tile), centerY(tile) - 3f, scale, part);
                batch.setColor(sky.nature(1f, STANDING));
            }
            scaffold.drawRising(batch, centerX(tile), centerY(tile) - 3f, scale, poles); // na frente: é obra, e não casa cortada
            batch.setColor(Color.WHITE);
        }
    }

    /** O tom de quem está de pé: abaixo de 0,98 a neve só branqueia o alto, e não some com a obra como faz com o chão. */
    private static final float STANDING = 0.96f;

    private static final float MOST_SOOT = 0.75f;
    private static final float SINKS_FROM = 0.5f;

    /** Quanto a construção escureceu: mais a cada segundo de fogo, e aos poucos menos na que se salvou. */
    private float sootAt(int tile) {
        Fire fire = simulation.fire();
        if (!fire.isBurning(tile) && isNew(tile, 1.4f * (Fire.FRESH_ASH - fire.ashAt(tile)))) {
            return 0f; // a cinza é mais velha do que a casa: quem queimou foi a outra
        }
        return fire.isBurning(tile) ? MOST_SOOT * Math.max(0.1f, 1f - fire.secondsLeftAt(tile) / (float) Fire.HOUSE_SECONDS)
                : 0.34f * fire.ashAt(tile) / Fire.FRESH_ASH;
    }

    /** Ergueram isto há menos de {@code ash} segundos, mais a folga da própria obra. */
    private boolean isNew(int tile, float ash) {
        float age = simulation.elapsedSeconds() - bornAt[tile];
        return age >= 0f && age < ash + 2f;
    }

    /** Quando cada casa apareceu, e quando a obra de uma ruína foi vista pela última vez. */
    private final float[] bornAt;
    private final float[] raisedAt;
    private final float[] scaffoldedAt;
    /** Em quanto tempo o andaime se arma, do chão para cima. */
    private static final float SCAFFOLD_SECONDS = 1.6f;
    private boolean known;
    private static final float BUILDING_SECONDS = 7f;
    private static final float SETTLED_SECONDS = 90f;

    /** Onde está a casa principal de cada vila, e até quando a vaga dela espera pela obra. */
    private final int[] hallTile = new int[Villages.CAPACITY];

    {
        Arrays.fill(hallTile, Villages.NONE);
    }

    private final float[] hallUntil = new float[Villages.CAPACITY];
    private static final float HALL_WAIT_SECONDS = 90f;

    /**
     * Caiu a casa principal: outra não vira palácio de um quadro para o outro. O
     * lugar espera a obra, e só se ela não vier a vila elege outra casa.
     */
    private void findHalls() {
        float now = simulation.elapsedSeconds();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v)) {
                hallTile[v] = Villages.NONE;
                continue;
            }
            int center = villages.centerOf(v);
            int at = hallTile[v];
            if (at == center || at != Villages.NONE && villages.villageAt(at) == v) {
                hallUntil[v] = now + HALL_WAIT_SECONDS;
            } else if (at == Villages.NONE || villages.villageAt(at) != Villages.NONE || villages.housesOf(v) < 2 || now > hallUntil[v]) {
                hallTile[v] = center;
            }
        }
    }

    /** Castelo é só da capital: quem olha o mapa sabe onde mora o reino. */
    private int hallOf(int v) {
        int stage = villages.stageOf(v);
        return stage == HouseArt.STAGES - 1 && capital[villages.factionOf(v)] == v ? HouseArt.CASTLE : stage;
    }

    /** Fumaça só em vila com gente: casa vazia não tem fogo aceso. */
    private void drawSmoke(SpriteBatch batch, int tile, float x, float y) {
        float time = simulation.elapsedSeconds() * 0.45f + tile * 0.37f;
        for (int i = 0; i < 3; i++) {
            float rise = (time + i / 3f) % 1f;
            batch.setColor(0.80f, 0.79f, 0.82f, 0.7f * (1f - rise));
            puffs[Math.min(puffs.length - 1, (int) (rise * puffs.length))]
                    .draw(batch, x + (float) Math.floor(rise * 5f), y + (float) Math.floor(rise * 14f), 1f);
        }
        batch.setColor(Color.WHITE);
    }

    private int poked = -1;
    private long pokedAt;

    /** O dedo tocou na construção deste tile: ela treme. */
    void poke(int tile) {
        poked = tile;
        pokedAt = System.nanoTime();
    }

    private float centerX(int tile) {
        return (tile % world.width() + 0.5f) * TileMapping.TILE_SIZE
                + (tile == poked ? TouchReply.wobble(pokedAt) : 0f);
    }

    private float centerY(int tile) {
        return (world.height() - tile / world.width() - 0.5f) * TileMapping.TILE_SIZE;
    }

    // -------------------------------------------------------- cercos e nomes

    /** Construções que ardiam há pouco, para o vapor de quando o balde vence o fogo. */
    private final int[] hot = new int[16];
    private final float[] hotAt = new float[16];
    private static final float STEAM_SECONDS = 4f;

    private boolean isBuilt(int tile) {
        Works.Place place = works.placeAt(tile);
        return villages.villageAt(tile) != Villages.NONE || place != Works.Place.NONE && place != Works.Place.FIELD && place != Works.Place.FIRE;
    }

    private void alight(int tile, float now) {
        int free = 0;
        for (int i = 0; i < hot.length; i++) {
            if (hot[i] == tile && hotAt[i] > 0f) {
                hotAt[i] = now;
                return;
            }
            if (hotAt[i] < hotAt[free]) {
                free = i;
            }
        }
        hot[free] = tile;
        hotAt[free] = now;
    }

    /** O fogo apagou e a casa ficou de pé: sobe um vapor branco e grosso. Vê-se que foi salva. */
    private void renderSteam(SpriteBatch batch, float now, float scale) {
        for (int i = 0; i < hot.length; i++) {
            float since = now - hotAt[i];
            if (hotAt[i] <= 0f || since < 0f || since > STEAM_SECONDS || simulation.fire().isBurning(hot[i])
                    || !isBuilt(hot[i]) && simulation.villages().ruins().levelAt(hot[i]) == 0) {
                continue;
            }
            for (int puff = 0; puff < 7; puff++) {
                float rise = (now * 0.5f + puff / 7f) % 1f;
                batch.setColor(0.95f, 0.97f, 1f, 0.85f * (1f - rise) * Math.min(1f, STEAM_SECONDS - since));
                puffs[1 + Math.min(puffs.length - 2, (int) (rise * (puffs.length - 1)))].draw(batch,
                        centerX(hot[i]) + (float) Math.floor((puff * 5 % 7 - 3) * 3f * scale),
                        centerY(hot[i]) + (float) Math.floor((4f + rise * 26f) * scale), scale);
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** As labaredas do que queima e a fumaça acima delas. Chamar depois das criaturas. */
    public void renderFire(SpriteBatch batch, View view, float minScale) {
        Fire fire = simulation.fire();
        float scale = Math.max(1f, minScale * FAR);
        float now = simulation.elapsedSeconds();
        for (int i = 0; i < fire.count(); i++) {
            int tile = fire.burningAt(i);
            float x = centerX(tile);
            float y = centerY(tile);
            if (!view.shows(x, y, OVERHANG * scale)) {
                continue;
            }
            if (now - burningSince[tile] > 60f || now < burningSince[tile]) {
                burningSince[tile] = now;
            }
            batch.setColor(Color.WHITE);
            // Começa chama, vira labareda e acaba em brasa: o fogo tem idade.
            int left = fire.secondsLeftAt(tile);
            boolean full = now - burningSince[tile] > 1.5f && left > 2;
            int step = (int) (now / FLAME_SECONDS + tile * 0.618f);
            boolean built = isBuilt(tile);
            if (built && full) {
                // Casa em chamas arde inteira: do telhado e dos lados, e não uma fogueira na porta.
                blaze[(step + 1) % blaze.length].draw(batch, x + scale, y + 13f * scale, scale);
                blaze[(step + 2) % blaze.length].draw(batch, x - 7f * scale, y + 2f * scale, scale);
                flames[(step + 3) % flames.length].draw(batch, x + 8f * scale, y + 4f * scale, scale);
                alight(tile, now);
            } else {
                if (simulation.villages().ruins().levelAt(tile) != 0) {
                    alight(tile, now); // o entulho apagado também solta vapor
                }
                (full ? blaze[step % blaze.length] : flames[step % flames.length]).draw(batch, x, y + (built ? 8f : -3f),
                        full && left <= 5 ? 0.7f * scale : scale); // levou água, ou está no fim: a labareda encolhe
            }
            float time = now * 0.4f + tile * 0.37f;
            int smoke = built ? 4 : 2;
            for (int puff = 0; puff < smoke; puff++) {
                float rise = (time + puff / (float) smoke) % 1f;
                batch.setColor(0.25f, 0.24f, 0.25f, 0.75f * (1f - rise));
                puffs[1 + Math.min(puffs.length - 2, (int) (rise * (puffs.length - 1)))].draw(batch,
                        x + (float) Math.floor(rise * 6f * scale), y + (float) Math.floor((built ? 20f : 8f) * scale + rise * 22f * scale), scale);
            }
        }
        renderSteam(batch, now, scale);
        batch.setColor(Color.WHITE);
    }

    /** Espadas sobre a vila cercada. Chamar depois das criaturas. */
    public void renderSieges(SpriteBatch batch, float minScale) {
        float scale = Math.max(1f, minScale);
        float bob = ((int) (simulation.elapsedSeconds() * 3f) & 1) * scale;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && villages.isUnderSiege(v)) {
                int tile = villages.centerOf(v);
                swords.draw(batch, centerX(tile) - 3f * scale, centerY(tile) + 30f * Math.max(1f, minScale * FAR) + bob,
                        scale);
            }
        }
    }

    /**
     * Os exércitos: uma arma em cada soldado e o estandarte do reino em quem
     * vai na frente. De longe só o estandarte aparece. Quem leva a outro
     * reino o que um tratado manda devolver vai de bandeira branca. Chamar
     * depois das criaturas.
     */
    public void renderArmies(SpriteBatch batch, View view, float minScale, CreatureRenderer bodies) {
        Wars wars = simulation.wars();
        float scale = Math.max(1f, minScale);
        Arrays.fill(leader, null);
        for (int i = 0, n = simulation.creatures().activeCount(); i < n; i++) {
            Creature c = simulation.creatures().activeAt(i);
            boolean plain = minScale > 1f || bodies.isPlain(c); // arma ou bandeira sem dono à vista parecia andar sozinha
            if (plain && c.state == CreatureState.TRAVELLING && minScale <= 1f
                    && view.shows(screenX(c), screenY(c), OVERHANG * scale)) {
                int journey = simulation.journeys().of(c);
                if (journey != Journeys.NONE && simulation.journeys().errandOf(journey) == Journeys.Errand.PAY) {
                    flags.drawWhiteOnPole(batch, screenX(c) + 5f * scale, screenY(c), scale);
                }
            }
            int march = c.soldier ? wars.marchOf(c.factionId) : Wars.NONE;
            if (march == Wars.NONE) {
                continue;
            }
            if (plain && minScale <= 1f && view.shows(screenX(c), screenY(c), OVERHANG * scale)) {
                weapons[c.species.isArcher() ? 0 : c.hasIron() ? 2 : 1]
                        .draw(batch, screenX(c) + 4f * scale, screenY(c) + scale, scale);
            }
            int steps = wars.stepsToGoal(march, world.index(c.tileX(), c.tileY()));
            if (plain && (leader[march] == null || steps < leaderSteps[march])) {
                leader[march] = c;
                leaderSteps[march] = steps;
            }
        }
        for (Creature c : leader) {
            if (c != null) {
                float left = screenX(c);
                float bottom = screenY(c) + 8f * Math.max(1f, minScale * FAR);
                flags.drawOnPole(batch, c.factionId, left, bottom, scale);
                int caller = wars.callerOf(wars.marchOf(c.factionId));
                if (caller != Wars.NONE) {
                    flags.drawUnder(batch, caller, left, bottom, scale); // de quem é a guerra
                }
            }
        }
    }

    /** As flechas no ar, cada uma com a sua sombra no chão. De longe não se veem. */
    public void renderArrows(SpriteBatch batch, View view, float minScale) {
        Arrows arrows = simulation.arrows();
        float scale = Math.max(1f, minScale);
        for (int i = 0; i < arrows.count() && minScale <= 1f; i++) {
            float dx = (arrows.toX(i) - arrows.fromX(i)) * TileMapping.TILE_SIZE;
            float dy = (arrows.fromY(i) - arrows.toY(i)) * TileMapping.TILE_SIZE;
            float distance = Math.max(1f, (float) Math.sqrt(dx * dx + dy * dy));
            float along = Math.min(1f, arrows.progress(i));
            float x = arrows.fromX(i) * TileMapping.TILE_SIZE + dx * along;
            float y = (world.height() - arrows.fromY(i)) * TileMapping.TILE_SIZE + dy * along;
            if (!view.shows(x, y, OVERHANG)) {
                continue;
            }
            batch.setColor(0f, 0f, 0f, 0.3f);
            white.draw(batch, x, y, scale);
            for (int k = 18; k >= 6; k--) { // o risco no ar: parada no quadro, a flecha parecia um bastão largado
                float back = along - k * 1.1f * scale / distance;
                if (back > 0f) {
                    batch.setColor(1f, 1f, 1f, 0.5f * (19 - k) / 13f);
                    white.draw(batch, x - dx / distance * k * 1.1f * scale, y - dy / distance * k * 1.1f * scale
                            + 4f + 4f * ARROW_ARC * distance * back * (1f - back), scale);
                }
            }
            for (int k = 11; k >= 0; k--) { // primeiro a borda escura, depois a flecha: fina e clara, sumia na chuva
                boolean edge = k > 5;
                int part = edge ? k - 6 : k;
                float back = along - part * 1.1f * scale / distance;
                float lift = 4f + 4f * ARROW_ARC * distance * back * (1f - back);
                batch.setColor(edge ? ARROW_EDGE : part == 0 ? ARROW_HEAD : part >= 4 ? ARROW_TAIL : ARROW_SHAFT);
                white.draw(batch, x - dx / distance * part * 1.1f * scale, y - dy / distance * part * 1.1f * scale + lift, edge ? scale * 1.9f : scale);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private static float screenX(Creature c) {
        return c.x * TileMapping.TILE_SIZE;
    }

    private float screenY(Creature c) {
        return (world.height() - c.y) * TileMapping.TILE_SIZE;
    }

    /** Os nomes, em pixels de tela, quando a câmera está perto. */
    public void renderNames(SpriteBatch batch, OrthographicCamera camera, LabelRenderer labels,
                            float minScale) {
        if (minScale > NAME_ZOOM || camera.viewportHeight * camera.zoom < CLOSE_TILES * TileMapping.TILE_SIZE) {
            return; // de perto a tela é da vila, e o nome dela taparia alguém
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (names[v] == null || !villages.exists(v)) {
                continue;
            }
            // Embaixo da última fileira de casas: o nome não tapa a vila que ele nomeia.
            camera.project(projected.set(centerX(villages.centerOf(v)), (world.height() - lastRow[v] - 1.6f) * TileMapping.TILE_SIZE, 0f));
            labels.drawSmall(batch, names[v], kingdomColor[villages.factionOf(v)], projected.x, projected.y);
        }
    }

    @Override
    public void dispose() {
        sheet.dispose();
    }
}
