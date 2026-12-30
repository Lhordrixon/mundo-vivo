package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.world.World;

import java.util.Arrays;

/**
 * Desenha as casas das vilas, com o telhado na cor do reino.
 *
 * <p>A vila cresce à vista: palhoças, depois casas de madeira, depois de
 * pedra. A casa principal é maior e tem bandeira. Quem chama é o
 * {@link CreatureRenderer}, linha por linha do mapa, para quem passa na
 * frente cobrir a casa e a casa cobrir quem passa atrás.
 */
public final class VillageRenderer implements Disposable {

    private static final int STAGES = 3;
    private static final int CELL = 22;

    /** Onde, na folha, começam os bonecos. */
    private static final int PEOPLE_TOP = 3 * CELL;

    /** O que sobra para fora do pé de uma casa ou pessoa, em pixels do desenho. */
    static final float OVERHANG = 32f;

    /** Quanto do chão do tile fica abaixo do pé da casa, em pixels. */
    private static final int ANCHOR = 3;

    /** De mais longe que isto o nome da vila some e fica só o do reino. */
    private static final float NAME_ZOOM = 0.62f;

    /** Uma casa a mais do que nunca: 14 de cada uma das 64 vilas. */
    private static final int MAX_HOUSES = Villages.CAPACITY * Villages.MAX_HOUSES;

    private static final String[][] HOUSES = {
        {
            ".....yy.....",
            "...yyYyyy...",
            "..yYyyyYyy..",
            ".yyyYyyyyYy.",
            "yYyyyyYyyyyY",
            ".rRrrRrrRrr.",
            ".wwWwooWwwW.",
            ".wWwwooWwWw.",
            ".wwWwooWwww.",
        },
        {
            ".........kk.",
            "..rrrrrrrkk.",
            ".rrrrrrrrrr.",
            "rrrrrrrrrrrr",
            "RRRRRRRRRRRR",
            ".wWwWwWwWwW.",
            ".wllwooWllw.",
            ".wllwooWllw.",
            ".WwWwooWwWw.",
        },
        {
            "..........kk.",
            "...rrrrrrrkk.",
            "..rrrrrrrrrr.",
            ".rrrrrrrrrrr.",
            "rrrrrrrrrrrrr",
            "RRRRRRRRRRRRR",
            ".sSssSssSssS.",
            ".sllsoosllss.",
            ".SllsoosllSs.",
            ".ssSsoosSssS.",
        },
    };

    private static final String[][] HALLS = {
        {
            ".......p.......",
            ".......prrr....",
            ".......prrrr...",
            ".......prr.....",
            ".....yyyyy.....",
            "...yyyYyyyyy...",
            "..yYyyyyyYyyy..",
            ".yyyyYyyyyyyYy.",
            "yyYyyyyyYyyyyyy",
            ".rRrrRrrRrrRrr.",
            ".wwWwwoooWwwWw.",
            ".wWwwWoooWwWww.",
            ".wwWwwoooWwwwW.",
            ".WwwWwoooWwWww.",
        },
        {
            "........p.........",
            "........prrr......",
            "........prrrr.....",
            "........prr.......",
            "....rrrrrrrrrr....",
            "...rrrrrrrrrrrr...",
            "..rrrrrrrrrrrrrr..",
            ".rrrrrrrrrrrrrrrr.",
            "rrrrrrrrrrrrrrrrrr",
            "RRRRRRRRRRRRRRRRRR",
            ".wWwWwWwWwWwWwWwW.",
            ".wllwWllooollwllw.",
            ".WllwWllooollwllW.",
            ".wWwWwWwoooWwWwWw.",
            ".WwWwWwWoooWwWwWw.",
        },
        {
            "..........p.........",
            "..........prrrr.....",
            "..........prrrrr....",
            "..........prrr......",
            "........s.ss.s......",
            ".s.s.s..ssSsss..s.s.",
            ".sssss..sSssSs.ssss.",
            ".sSssS..sslsss.sSss.",
            ".ssslsrrsslssrrslss.",
            ".sSsssrrrrrrrrrssSs.",
            ".ssSssRRRRRRRRRssss.",
            ".sssSssSssSsssSsSss.",
            ".sSssslsssssslssssS.",
            ".sssSslssooosslsSss.",
            ".sSssssSsoooSssssSs.",
            ".sssSsssSoooSsSssss.",
            ".SsssSssSoooSssssSs.",
        },
    };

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
            "t",
            "t",
    };

    private final Villages villages;
    private final Simulation simulation;
    private final World world;

    private final Texture texture;
    private final TextureRegion[] walls = new TextureRegion[STAGES * 2];
    private final TextureRegion[] cloth = new TextureRegion[STAGES * 2];
    private final TextureRegion swords;
    private final TextureRegion bannerPole;
    private final TextureRegion bannerCloth;
    private final TextureRegion spear;
    private final Creature[] leader = new Creature[Wars.CAPACITY];
    private final int[] leaderSteps = new int[Wars.CAPACITY];
    private final TextureRegion white;
    private final CreatureSprites people;

    /** As casas de pé, de cima para baixo no mapa. */
    private final int[] houseTiles = new int[MAX_HOUSES];
    private final int[] firstOfRow;
    private int houseCount;
    private int seenVersion = -1;

    private final String[] names = new String[Villages.CAPACITY];
    private Color[] kingdomColor = new Color[0];
    private final Vector3 projected = new Vector3();

    public VillageRenderer(Simulation simulation) {
        this.simulation = simulation;
        this.villages = simulation.villages();
        this.world = simulation.world();
        this.firstOfRow = new int[world.height() + 1];

        // Casa e gente na mesma folha: elas se alternam a cada linha do mapa, e
        // cada troca de folha é uma ida a mais à placa de vídeo.
        Pixmap sheet = new Pixmap(Math.max(CELL * STAGES * 2, CreatureSprites.SHEET_WIDTH),
                PEOPLE_TOP + CreatureSprites.SHEET_HEIGHT, Pixmap.Format.RGBA8888);
        sheet.setBlending(Pixmap.Blending.None);
        for (int i = 0; i < STAGES * 2; i++) {
            String[] drawing = i < STAGES ? HOUSES[i] : HALLS[i - STAGES];
            stamp(sheet, drawing, i * CELL, 0, false);
            stamp(sheet, drawing, i * CELL, CELL, true);
        }
        stamp(sheet, SWORDS, 0, 2 * CELL, false);
        stamp(sheet, BANNER, 2 * CELL, 2 * CELL, false);
        stamp(sheet, BANNER, 3 * CELL, 2 * CELL, true);
        stamp(sheet, SPEAR, 4 * CELL, 2 * CELL, false);
        sheet.setColor(Color.WHITE);
        sheet.fillRectangle(CELL, 2 * CELL, 4, 4);
        CreatureSprites.paintAll(sheet, PEOPLE_TOP);
        texture = new Texture(sheet);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        sheet.dispose();
        people = new CreatureSprites(texture, PEOPLE_TOP);
        for (int i = 0; i < STAGES * 2; i++) {
            walls[i] = new TextureRegion(texture, i * CELL, 0, CELL, CELL);
            cloth[i] = new TextureRegion(texture, i * CELL, CELL, CELL, CELL);
        }
        swords = new TextureRegion(texture, 0, 2 * CELL, CELL, CELL);
        bannerPole = new TextureRegion(texture, 2 * CELL, 2 * CELL, CELL, CELL);
        bannerCloth = new TextureRegion(texture, 3 * CELL, 2 * CELL, CELL, CELL);
        spear = new TextureRegion(texture, 4 * CELL, 2 * CELL, CELL, CELL);
        white = new TextureRegion(texture, CELL + 1, 2 * CELL + 1, 2, 2);
    }

    /** Desenha no pé da célula, no meio, com contorno escuro em volta. */
    private static void stamp(Pixmap sheet, String[] drawing, int left, int top, boolean onlyCloth) {
        int offsetX = (CELL - drawing[0].length()) / 2;
        int offsetY = CELL - 1 - drawing.length;
        for (int y = 0; y < CELL; y++) {
            for (int x = 0; x < CELL; x++) {
                char letter = at(drawing, x - offsetX, y - offsetY);
                boolean tinted = letter == 'r' || letter == 'R';
                int color = 0;
                if (tinted == onlyCloth && letter != '.') {
                    color = colorOf(letter);
                } else if (!onlyCloth && letter == '.' && touchesDrawing(drawing, x - offsetX, y - offsetY)) {
                    color = 0x1C1720FF;
                }
                sheet.drawPixel(left + x, top + y, color);
            }
        }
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
            case 'y': return 0xD9B45CFF; // palha
            case 'Y': return 0xB98F3FFF;
            case 'w': return 0x9A6B42FF; // madeira
            case 'W': return 0x81572FFF;
            case 's': return 0xB4B2ABFF; // pedra
            case 'S': return 0x94928CFF;
            case 'o': return 0x3B2A20FF; // porta
            case 'l': return 0xFFE08AFF; // janela com luz
            case 'k': return 0x6E6A66FF; // chaminé
            case 'p': return 0x5B4632FF; // mastro
            case 'm': return 0xE6ECF2FF; // lâmina
            case 't': return 0xC98B4AFF; // cabo
            case 'r': return 0xFFFFFFFF; // pano e telhado: a cor vem do reino
            case 'R': return 0xB0B0B0FF;
            default: throw new IllegalArgumentException("casa sem cor: " + letter);
        }
    }

    // ----------------------------------------------------------------- casas

    /** Chamar uma vez por quadro, antes de {@link #renderRow}. */
    void prepare() {
        int total = simulation.factions().factionCount();
        for (int i = kingdomColor.length; i < total; i++) {
            kingdomColor = Arrays.copyOf(kingdomColor, i + 1);
            kingdomColor[i] = new Color(simulation.factions().colorOf(i));
        }
        if (seenVersion == villages.version()) {
            return;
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

    /** As casas de uma linha do mapa. */
    void renderRow(SpriteBatch batch, View view, int row, float minScale) {
        float scale = Math.max(1f, minScale * 0.75f);
        for (int i = firstOfRow[row]; i < firstOfRow[row + 1]; i++) {
            int tile = houseTiles[i];
            if (!view.shows(centerX(tile), centerY(tile), OVERHANG * scale)) {
                continue;
            }
            int v = villages.villageAt(tile);
            boolean hall = villages.centerOf(v) == tile;
            int drawing = villages.stageOf(v) + (hall ? STAGES : 0);
            float size = CELL * scale;
            float left = centerX(tile) - size / 2f;
            float bottom = centerY(tile) - (ANCHOR + 1) * scale;
            batch.setColor(Color.WHITE);
            batch.draw(walls[drawing], left, bottom, size, size);
            batch.setColor(kingdomColor[villages.factionOf(v)]);
            batch.draw(cloth[drawing], left, bottom, size, size);
            batch.setColor(Color.WHITE);
            if (villages.residentsOf(v) > 0 && minScale <= 1f) {
                drawSmoke(batch, tile, left + size * 0.68f, bottom + (hall ? 15f : 11f) * scale);
            }
        }
    }

    /** Fumaça só em vila com gente: casa vazia não tem fogo aceso. */
    private void drawSmoke(SpriteBatch batch, int tile, float x, float y) {
        float time = simulation.elapsedSeconds() * 0.45f + tile * 0.37f;
        for (int i = 0; i < 3; i++) {
            float rise = (time + i / 3f) % 1f;
            batch.setColor(0.92f, 0.92f, 0.94f, 0.5f * (1f - rise));
            float size = 1f + rise * 2f;
            batch.draw(white, x + (float) Math.floor(rise * 3f), y + (float) Math.floor(rise * 8f), size, size);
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
                float size = CELL * scale;
                batch.draw(swords, centerX(tile) - size / 2f, centerY(tile) + 17f * scale + bob, size, size);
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
        float size = CELL * scale;
        Arrays.fill(leader, null);
        for (int i = 0, n = simulation.creatures().activeCount(); i < n; i++) {
            Creature c = simulation.creatures().activeAt(i);
            int march = c.soldier ? wars.marchOf(c.factionId) : Wars.NONE;
            if (march == Wars.NONE) {
                continue;
            }
            if (minScale <= 1f && view.shows(screenX(c), screenY(c), OVERHANG * scale)) {
                batch.draw(spear, screenX(c) - size / 2f + 5f * scale, screenY(c) - 2f * scale, size, size);
            }
            int steps = wars.stepsToGoal(march, world.index(c.tileX(), c.tileY()));
            if (leader[march] == null || steps < leaderSteps[march]) {
                leader[march] = c;
                leaderSteps[march] = steps;
            }
        }
        for (Creature c : leader) {
            if (c != null) {
                float left = screenX(c) - size / 2f + 4f * scale;
                float bottom = screenY(c) + 10f * scale;
                batch.draw(bannerPole, left, bottom, size, size);
                batch.setColor(kingdomColor[c.factionId]);
                batch.draw(bannerCloth, left, bottom, size, size);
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
        texture.dispose();
    }
}
