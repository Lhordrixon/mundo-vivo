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

/**
 * Mostra de quem é cada pedaço de terra: a cor do reino por cima do bioma,
 * a fronteira mais forte, e o nome escrito no meio da terra dele.
 *
 * <p>O nome não é enfeite: só com a cor, quem não distingue duas delas não
 * saberia de quem é a terra.
 *
 * <p>Mesma técnica do {@link WorldRenderer}, um pixel por tile numa textura
 * só. A pintura acontece quando o território é atualizado, uma vez por
 * segundo, e não a cada quadro.
 */
public final class TerritoryRenderer implements Disposable {

    /** Opacidade do interior: dá para ver o bioma por baixo. */
    private static final int FILL_ALPHA = 0x26;

    /** Opacidade do tile que encosta em outro reino. */
    private static final int BORDER_ALPHA = 0xE6;

    /** Opacidade do tile que encosta em terra sem dono. */
    private static final int EDGE_ALPHA = 0x80;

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

    /** Onde cada nome está, em unidades de mundo, e o que ele diz. */
    private final float[] nameX;
    private final float[] nameY;
    private final int[] nameTile;
    private final String[] nameText;
    private final Color[] nameColor;

    private int paintedVersion;
    private final Vector3 projected = new Vector3();

    public TerritoryRenderer(Simulation simulation) {
        this.world = simulation.world();
        this.territory = simulation.territory();
        this.factions = simulation.factions();

        // Nenhum reino nasce depois da fundação, então os tamanhos não mudam.
        int count = factions.factionCount();
        nameX = new float[count];
        nameY = new float[count];
        nameTile = new int[count];
        nameText = new String[count];
        nameColor = new Color[count];
        for (int i = 0; i < count; i++) {
            nameTile[i] = -1;
            nameColor[i] = new Color(factions.colorOf(i));
        }

        pixmap = new Pixmap(world.width(), world.height(), Pixmap.Format.RGBA8888);
        // RGBA8888 na memória é R, G, B, A: o mesmo que um int big-endian.
        pixels = pixmap.getPixels().order(ByteOrder.BIG_ENDIAN).asIntBuffer();
        colors = new int[world.tileCount()];
        paint();
        texture = new Texture(pixmap);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
    }

    private void paint() {
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                colors[world.index(x, y)] = colorAt(x, y);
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
            nameText[i] = factions.nameOf(i) + " (" + factions.memberCountOf(i) + ")";
            if (appeared) {
                nameX[i] = targetX(i);
                nameY[i] = targetY(i);
            }
        }
        paintedVersion = territory.version();
    }

    private int colorAt(int x, int y) {
        int owner = territory.ownerAt(x, y);
        if (owner == Territory.UNCLAIMED) {
            return 0;
        }
        int alpha = Math.max(
                Math.max(alphaAgainst(owner, x - 1, y), alphaAgainst(owner, x + 1, y)),
                Math.max(alphaAgainst(owner, x, y - 1), alphaAgainst(owner, x, y + 1)));
        return (factions.colorOf(owner) & 0xFFFFFF00) | alpha;
    }

    /** Litoral não conta como divisa: a costa já se vê. */
    private int alphaAgainst(int owner, int x, int y) {
        if (!world.inBounds(x, y) || !world.tileAtUnsafe(x, y).walkable()) {
            return FILL_ALPHA;
        }
        int other = territory.ownerAt(x, y);
        if (other == owner) {
            return FILL_ALPHA;
        }
        return other == Territory.UNCLAIMED ? EDGE_ALPHA : BORDER_ALPHA;
    }

    private float targetX(int faction) {
        return (nameTile[faction] % world.width() + 0.5f) * TileMapping.TILE_SIZE;
    }

    private float targetY(int faction) {
        return (world.height() - nameTile[faction] / world.width() - 0.5f) * TileMapping.TILE_SIZE;
    }

    /** Pinta a terra. Chamar entre o terreno e as criaturas. */
    public void render(SpriteBatch batch) {
        if (paintedVersion != territory.version()) {
            paint();
            texture.draw(pixmap, 0, 0);
        }
        batch.draw(texture, 0f, 0f,
                world.width() * TileMapping.TILE_SIZE, world.height() * TileMapping.TILE_SIZE);
    }

    /**
     * Escreve os nomes. Chamar com o batch já em pixels de tela.
     *
     * @param deltaSeconds tempo do quadro: o nome desliza até o lugar novo,
     *                     em vez de pular a cada recálculo
     */
    public void renderNames(SpriteBatch batch, OrthographicCamera camera,
                            LabelRenderer labels, float deltaSeconds) {
        float step = Math.min(1f, NAME_SPEED * deltaSeconds);
        for (int i = 0; i < nameTile.length; i++) {
            if (nameTile[i] < 0) {
                continue;
            }
            nameX[i] += (targetX(i) - nameX[i]) * step;
            nameY[i] += (targetY(i) - nameY[i]) * step;
            camera.project(projected.set(nameX[i], nameY[i], 0f));
            labels.draw(batch, nameText[i], nameColor[i], projected.x, projected.y);
        }
    }

    @Override
    public void dispose() {
        texture.dispose();
        pixmap.dispose();
    }
}
