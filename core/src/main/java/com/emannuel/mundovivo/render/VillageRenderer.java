package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.world.World;

import java.util.Arrays;

/**
 * Desenha as casas das vilas, com a bandeira na cor do reino.
 *
 * <p>A vila cresce à vista: palhoças, depois casas de madeira, depois de
 * pedra. A casa principal é maior e tem bandeira. Quem chama é o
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

    /** Uma casa a mais do que nunca: 14 de cada uma das 64 vilas. */
    private static final int MAX_HOUSES = Villages.CAPACITY * Villages.MAX_HOUSES;

    private static final String[] SWORDS = {
            "m.....m",
            "mm...mm",
            ".mm.mm.",
            "..mmm..",
            ".tm.mt.",
            "tt...tt",
    };

    /** O estandarte de um exército: haste, pano na cor do reino e ponta. */
    private static final String[] BANNER = {
            "m.........",
            "p.........",
            "prrrrrrr..",
            "prrrrrr...",
            "prrrrr....",
            "prrrrrr...",
            "prrrrrrr..",
            "p.........",
            "p.........",
            "p.........",
            "p.........",
    };

    private static final String[] SPEAR = {
            "m",
            "m",
            "t",
            "t",
            "t",
            "t",
            "t",
    };

    private final Villages villages;
    private final Simulation simulation;
    private final World world;

    private final Sheet sheet = new Sheet();

    /** Casas por fase e aparência, e depois as principais. */
    private final Sheet.Piece[] walls;
    private final Sheet.Piece[] cloth;
    private final Sheet.Piece[] flora = new Sheet.Piece[FloraArt.COUNT];
    private final Sheet.Piece swords;
    private final Sheet.Piece bannerPole;
    private final Sheet.Piece bannerCloth;
    private final Sheet.Piece spear;
    private final Sheet.Piece white;
    private final Creature[] leader = new Creature[Wars.CAPACITY];
    private final int[] leaderSteps = new int[Wars.CAPACITY];
    private final CreatureSprites people;
    private final AnimalSprites animals;

    /** As casas de pé, de cima para baixo no mapa. */
    private final int[] houseTiles = new int[MAX_HOUSES];
    private final int[] firstOfRow;
    private int houseCount;
    private int seenVersion = -1;

    /** A vila que é capital de cada reino. */
    private int[] capital = new int[0];

    private final String[] names = new String[Villages.CAPACITY];
    private Color[] kingdomColor = new Color[0];
    private final Vector3 projected = new Vector3();

    public VillageRenderer(Simulation simulation) {
        this.simulation = simulation;
        this.villages = simulation.villages();
        this.world = simulation.world();
        this.firstOfRow = new int[world.height() + 1];

        int houses = HouseArt.STAGES * HouseArt.VARIANTS;
        walls = new Sheet.Piece[houses + HouseArt.HALLS];
        cloth = new Sheet.Piece[walls.length];
        for (int i = 0; i < walls.length; i++) {
            HouseArt art = i < houses ? HouseArt.house(i / HouseArt.VARIANTS, i % HouseArt.VARIANTS)
                    : HouseArt.hall(i - houses);
            walls[i] = sheet.add(art.body);
            cloth[i] = sheet.add(art.cloth);
        }
        Drawing[] plants = FloraArt.all();
        for (int i = 0; i < flora.length; i++) {
            flora[i] = sheet.add(plants[i]);
        }
        swords = sheet.add(stamp(SWORDS, false));
        bannerPole = sheet.add(stamp(BANNER, false));
        bannerCloth = sheet.add(stamp(BANNER, true));
        spear = sheet.add(stamp(SPEAR, false));
        Drawing dot = new Drawing(1, 1, 0, 0);
        dot.set(0, 0, 0xFFFFFFFF);
        white = sheet.add(dot);
        people = new CreatureSprites(sheet);
        animals = new AnimalSprites(sheet);
        sheet.build();
    }

    /** As letras viram desenho, com um halo escuro em volta e o pé no canto de baixo. */
    private static Drawing stamp(String[] letters, boolean onlyCloth) {
        Drawing d = new Drawing(letters[0].length() + 2, letters.length + 2, 1, letters.length);
        for (int y = 0; y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                char letter = at(letters, x - 1, y - 1);
                boolean tinted = letter == 'r';
                if (tinted == onlyCloth && letter != '.') {
                    d.set(x, y, colorOf(letter));
                } else if (!onlyCloth && letter == '.' && touchesDrawing(letters, x - 1, y - 1)) {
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
            case 'p': return 0x5B4632FF; // mastro
            case 'm': return 0xE6ECF2FF; // lâmina
            case 't': return 0xC98B4AFF; // cabo
            case 'r': return 0xFFFFFFFF; // pano: a cor vem do reino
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
        if (seenVersion == villages.version() && capital.length == total) {
            return;
        }
        if (capital.length < total) {
            capital = new int[total];
        }
        for (int i = 0; i < total; i++) {
            capital[i] = villages.capitalOf(i);
        }
        seenVersion = villages.version();
        houseCount = 0;
        for (int y = 0; y < world.height(); y++) {
            firstOfRow[y] = houseCount;
            for (int x = 0; x < world.width(); x++) {
                int tile = world.index(x, y);
                if (villages.villageAt(tile) != Villages.NONE) {
                    houseTiles[houseCount++] = tile;
                }
            }
        }
        firstOfRow[world.height()] = houseCount;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            names[v] = villages.exists(v) ? villages.nameOf(v) : null;
        }
    }

    /** Os bonecos, que moram na mesma folha das casas. */
    CreatureSprites people() {
        return people;
    }

    AnimalSprites animals() {
        return animals;
    }

    /** Uma planta ou pedra, pelo número de {@link TerrainPainter#thingIndexAt}. */
    Sheet.Piece flora(int index) {
        return flora[index];
    }

    /** As casas de uma linha do mapa. */
    void renderRow(SpriteBatch batch, View view, int row, float minScale) {
        float scale = Math.max(1f, minScale * FAR);
        for (int i = firstOfRow[row]; i < firstOfRow[row + 1]; i++) {
            int tile = houseTiles[i];
            if (!view.shows(centerX(tile), centerY(tile), OVERHANG * scale)) {
                continue;
            }
            int v = villages.villageAt(tile);
            boolean hall = villages.centerOf(v) == tile;
            int look = Villages.scramble(tile, 7) >>> 8;
            int drawing = hall ? HouseArt.STAGES * HouseArt.VARIANTS + hallOf(v)
                    : villages.stageOf(v) * HouseArt.VARIANTS + look % HouseArt.VARIANTS;
            // Um pouco fora do prumo, para a rua não parecer tabuleiro.
            float x = centerX(tile) + (hall ? 0 : (look >>> 4) % 5 - 2);
            float y = centerY(tile) - 3f + (hall ? 0 : (look >>> 8) % 4);
            batch.setColor(Color.WHITE);
            walls[drawing].draw(batch, x, y, scale);
            batch.setColor(kingdomColor[villages.factionOf(v)]);
            cloth[drawing].draw(batch, x, y, scale);
            batch.setColor(Color.WHITE);
            if (villages.residentsOf(v) > 0 && minScale <= 1f) {
                drawSmoke(batch, tile, x + (hall ? 7f : 4f), y + (hall ? 20f : 15f));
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
            batch.setColor(0.92f, 0.92f, 0.94f, 0.5f * (1f - rise));
            float size = 1f + rise * 2f;
            white.draw(batch, x + (float) Math.floor(rise * 3f), y + (float) Math.floor(rise * 8f), size);
        }
        batch.setColor(Color.WHITE);
    }

    private float centerX(int tile) {
        return (tile % world.width() + 0.5f) * TileMapping.TILE_SIZE;
    }

    private float centerY(int tile) {
        return (world.height() - tile / world.width() - 0.5f) * TileMapping.TILE_SIZE;
    }

    // -------------------------------------------------------- cercos e nomes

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
     * Os exércitos: uma lança em cada soldado e o estandarte do reino em quem
     * vai na frente. De longe só o estandarte aparece. Chamar depois das
     * criaturas.
     */
    public void renderArmies(SpriteBatch batch, View view, float minScale) {
        Wars wars = simulation.wars();
        float scale = Math.max(1f, minScale);
        Arrays.fill(leader, null);
        for (int i = 0, n = simulation.creatures().activeCount(); i < n; i++) {
            Creature c = simulation.creatures().activeAt(i);
            int march = c.soldier ? wars.marchOf(c.factionId) : Wars.NONE;
            if (march == Wars.NONE) {
                continue;
            }
            if (minScale <= 1f && view.shows(screenX(c), screenY(c), OVERHANG * scale)) {
                spear.draw(batch, screenX(c) + 4f * scale, screenY(c), scale);
            }
            int steps = wars.stepsToGoal(march, world.index(c.tileX(), c.tileY()));
            if (leader[march] == null || steps < leaderSteps[march]) {
                leader[march] = c;
                leaderSteps[march] = steps;
            }
        }
        for (Creature c : leader) {
            if (c != null) {
                float left = screenX(c);
                float bottom = screenY(c) + 8f * Math.max(1f, minScale * FAR);
                bannerPole.draw(batch, left, bottom, scale);
                batch.setColor(kingdomColor[c.factionId]);
                bannerCloth.draw(batch, left, bottom, scale);
                batch.setColor(Color.WHITE);
            }
        }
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
        if (minScale > NAME_ZOOM) {
            return;
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (names[v] == null || !villages.exists(v)) {
                continue;
            }
            int tile = villages.centerOf(v);
            camera.project(projected.set(centerX(tile), centerY(tile) - 7f, 0f));
            labels.drawSmall(batch, names[v], kingdomColor[villages.factionOf(v)], projected.x, projected.y);
        }
    }

    @Override
    public void dispose() {
        sheet.dispose();
    }
}
