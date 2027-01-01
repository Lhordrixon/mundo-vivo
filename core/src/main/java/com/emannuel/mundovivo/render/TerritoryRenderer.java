package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Territory;
import com.emannuel.mundovivo.sim.world.World;

import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * Mostra de quem é cada pedaço de terra: a cor do reino por cima do bioma,
 * uma linha na divisa, e o nome escrito no meio da terra dele.
 *
 * <p>O nome não é enfeite: só com a cor, quem não distingue duas delas não
 * saberia de quem é a terra.
 *
 * <p>Mesma técnica do {@link WorldRenderer}, um pixel por tile numa textura
 * só. A pintura acontece quando o território é atualizado, uma vez por
 * segundo, e não a cada quadro.
 */
public final class TerritoryRenderer implements Disposable {

    /**
     * Opacidade do interior. De perto é só um tom, para o chão manter a cor
     * dele; de longe a cor manda, e o mapa se lê como um mapa de reinos.
     */
    private static final float NEAR_ALPHA = 0.05f;
    private static final float FAR_ALPHA = 0.46f;

    /** Altura da tela, em tiles, em que o tom começa a crescer e em que ele acaba. */
    private static final float NEAR_TILES = 30f;
    private static final float FAR_TILES = 90f;
    /** Com menos tiles que isto na altura da tela, a linha da divisa some. */
    private static final float LINE_FROM_TILES = 20f;

    /** Opacidade da linha contra outro reino, e contra terra sem dono. */
    private static final float BORDER_ALPHA = 0.5f;
    private static final float EDGE_ALPHA = 0.4f;

    /** Largura da linha, em unidades de mundo e, no mínimo, em pixels de desenho. */
    private static final float LINE_UNITS = 0.8f;
    private static final float LINE_PIXELS = 2f;

    /** Lados de um tile, na ordem dos bits de {@link #borders}. */
    private static final int LEFT = 0;
    private static final int RIGHT = 1;
    private static final int UP = 2;
    private static final int DOWN = 3;

    /** Quanto do caminho até o lugar novo o nome anda por segundo. */
    private static final float NAME_SPEED = 2f;

    private final World world;
    private final Territory territory;
    private final FactionRegistry factions;
    private final Pixmap pixmap;
    private final Texture texture;

    /**
     * A memória do pixmap, escrita de uma vez: chamar {@code drawPixel} 49
     * mil vezes por segundo cruzaria 49 mil vezes para o código nativo.
     */
    private final IntBuffer pixels;
    private final int[] colors;

    /** Um pixel branco, para as linhas. */
    private final Texture white;

    /**
     * Os trechos de divisa: tile, lado (2 bits) e se é contra outro reino
     * (1 bit). Cresce até caber o maior mapa de divisas já visto.
     */
    private int[] borders = new int[1024];
    private int borderCount;
    private final Color line = new Color();

    /** Onde cada nome está, em unidades de mundo, e o que ele diz. */
    private float[] nameX = new float[0];
    private float[] nameY = new float[0];
    private int[] nameTile = new int[0];
    private String[] nameText = new String[0];
    private int[] namePeople = new int[0];
    private Color[] nameColor = new Color[0];

    private int paintedVersion;
    private final Vector3 projected = new Vector3();

    public TerritoryRenderer(Simulation simulation) {
        this.world = simulation.world();
        this.territory = simulation.territory();
        this.factions = simulation.factions();

        pixmap = new Pixmap(world.width(), world.height(), Pixmap.Format.RGBA8888);
        // RGBA8888 na memória é R, G, B, A: o mesmo que um int big-endian.
        pixels = pixmap.getPixels().order(ByteOrder.BIG_ENDIAN).asIntBuffer();
        colors = new int[world.tileCount()];
        paint();
        texture = new Texture(pixmap);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);

        Pixmap dot = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        dot.setColor(Color.WHITE);
        dot.fill();
        white = new Texture(dot);
        dot.dispose();
    }

    private void paint() {
        noticeNewKingdoms();
        borderCount = 0;
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                int owner = territory.ownerAt(x, y);
                colors[world.index(x, y)] = owner == Territory.UNCLAIMED
                        ? 0 : KingdomColor.clear(factions.colorOf(owner)) | 0xFF;
                if (owner != Territory.UNCLAIMED) {
                    addBorder(owner, x, y, LEFT, x - 1, y);
                    addBorder(owner, x, y, RIGHT, x + 1, y);
                    addBorder(owner, x, y, UP, x, y - 1);
                    addBorder(owner, x, y, DOWN, x, y + 1);
                }
            }
        }
        pixels.clear();
        pixels.put(colors);
        for (int i = 0; i < nameTile.length; i++) {
            boolean appeared = nameTile[i] < 0;
            nameTile[i] = territory.centralTileOf(i);
            if (nameTile[i] < 0) {
                continue; // reino sem terra: sem nome no mapa
            }
            writeName(i);
            if (appeared) {
                nameX[i] = targetX(i);
                nameY[i] = targetY(i);
            }
        }
        paintedVersion = territory.version();
    }

    /** O nome com a população, refeito só quando ela muda. */
    private void writeName(int faction) {
        int people = factions.memberCountOf(faction);
        if (nameText[faction] == null || namePeople[faction] != people) {
            namePeople[faction] = people;
            nameText[faction] = factions.nameOf(faction) + (people == 0 ? " (sem ninguém)" : " (" + people + ")");
        }
    }

    /** Um poder pode fundar um reino no meio do jogo. */
    private void noticeNewKingdoms() {
        int known = nameTile.length;
        int total = factions.factionCount();
        if (known == total) {
            return;
        }
        nameX = Arrays.copyOf(nameX, total);
        nameY = Arrays.copyOf(nameY, total);
        nameTile = Arrays.copyOf(nameTile, total);
        nameText = Arrays.copyOf(nameText, total);
        namePeople = Arrays.copyOf(namePeople, total);
        nameColor = Arrays.copyOf(nameColor, total);
        for (int i = known; i < total; i++) {
            nameTile[i] = -1;
            nameColor[i] = new Color(KingdomColor.clear(factions.colorOf(i)));
        }
    }

    /** Litoral não conta como divisa: a costa já se vê. */
    private void addBorder(int owner, int x, int y, int side, int otherX, int otherY) {
        if (!world.inBounds(otherX, otherY) || !world.tileAtUnsafe(otherX, otherY).walkable()) {
            return;
        }
        int other = territory.ownerAt(otherX, otherY);
        if (other == owner) {
            return;
        }
        if (borderCount == borders.length) {
            borders = Arrays.copyOf(borders, borders.length * 2);
        }
        int rival = other == Territory.UNCLAIMED ? 0 : 1;
        borders[borderCount++] = world.index(x, y) << 3 | side << 1 | rival;
    }

    /** Cada reino traça a linha do seu lado: na guerra, vê-se uma dupla. */
    private void drawBorders(SpriteBatch batch, View view, float unitsPerPixel) {
        // Dentro da vila a divisa é só um risco solto no chão: ela aparece conforme se afasta.
        float shown = Math.min(1f, (view.height() / TileMapping.TILE_SIZE - LINE_FROM_TILES) / (NEAR_TILES - LINE_FROM_TILES));
        if (shown <= 0f) {
            return;
        }
        float size = TileMapping.TILE_SIZE;
        float width = Math.max(LINE_UNITS, LINE_PIXELS * unitsPerPixel);
        for (int i = 0; i < borderCount; i++) {
            int tile = borders[i] >> 3;
            int side = borders[i] >> 1 & 3;
            float left = tile % world.width() * size;
            float bottom = (world.height() - 1 - tile / world.width()) * size;
            if (!view.shows(left, bottom, size + width)) {
                continue;
            }
            // Com um tanto de terra na tinta: a divisa se lê, mas não acende.
            line.set(nameColor[territory.ownerAt(tile)]).lerp(0.42f, 0.36f, 0.28f, 1f, 0.38f);
            line.a = shown * ((borders[i] & 1) == 1 ? BORDER_ALPHA : EDGE_ALPHA);
            batch.setColor(line);
            switch (side) {
                case LEFT:  batch.draw(white, left, bottom, width, size); break;
                case RIGHT: batch.draw(white, left + size - width, bottom, width, size); break;
                case UP:    batch.draw(white, left, bottom + size - width, size, width); break;
                default:    batch.draw(white, left, bottom, size, width); break;
            }
        }
        batch.setColor(Color.WHITE);
    }

    private float targetX(int faction) {
        return (nameTile[faction] % world.width() + 0.5f) * TileMapping.TILE_SIZE;
    }

    private float targetY(int faction) {
        return (world.height() - nameTile[faction] / world.width() - 0.5f) * TileMapping.TILE_SIZE;
    }

    /**
     * Pinta a terra. Chamar entre o terreno e as criaturas.
     *
     * @param unitsPerPixel unidades de mundo em um pixel de desenho: o zoom,
     *                      vezes os pixels de tela que o celular junta em um
     */
    public void render(SpriteBatch batch, View view, float unitsPerPixel) {
        if (paintedVersion != territory.version()) {
            paint();
            texture.draw(pixmap, 0, 0);
        }
        float away = (view.height() / TileMapping.TILE_SIZE - NEAR_TILES) / (FAR_TILES - NEAR_TILES);
        batch.setColor(1f, 1f, 1f, NEAR_ALPHA + (FAR_ALPHA - NEAR_ALPHA) * Math.max(0f, Math.min(1f, away)));
        batch.draw(texture, 0f, 0f,
                world.width() * TileMapping.TILE_SIZE, world.height() * TileMapping.TILE_SIZE);
        batch.setColor(Color.WHITE);
        drawBorders(batch, view, unitsPerPixel);
    }

    /**
     * Escreve os nomes. Chamar com o batch já em pixels de tela.
     *
     * @param deltaSeconds tempo do quadro: o nome desliza até o lugar novo,
     *                     em vez de pular a cada recálculo
     */
    public void renderNames(SpriteBatch batch, OrthographicCamera camera,
                            LabelRenderer labels, Flags flags, View view, float deltaSeconds) {
        float step = Math.min(1f, NAME_SPEED * deltaSeconds);
        for (int i = 0; i < nameTile.length; i++) {
            if (nameTile[i] < 0) {
                continue;
            }
            writeName(i);
            nameX[i] += (targetX(i) - nameX[i]) * step;
            nameY[i] += (targetY(i) - nameY[i]) * step;
            if (view.height() < NEAR_TILES * TileMapping.TILE_SIZE) {
                continue; // de perto, quem diz de quem é a terra é o nome da vila
            }
            camera.project(projected.set(nameX[i], nameY[i], 0f));
            labels.drawWithFlag(batch, nameText[i], nameColor[i], flags, i, projected.x, projected.y);
        }
    }

    @Override
    public void dispose() {
        texture.dispose();
        white.dispose();
        pixmap.dispose();
    }
}
