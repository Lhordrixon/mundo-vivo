package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.nio.ByteOrder;
import java.nio.IntBuffer;

/**
 * Desenha o terreno.
 *
 * <p>O mapa inteiro, pintado pelo {@link TerrainPainter}, vive numa única
 * textura e sai numa chamada de desenho por quadro. Mudar um tile repinta e
 * reenvia só a vizinhança dele. Por quê:
 * docs/decisoes/0003-mundo-como-textura.md.
 */
public final class WorldRenderer implements Disposable {

    /**
     * Tamanho de um tile em unidades de mundo (não em pixels de tela).
     * Mora em {@link TileMapping} porque a conversão de volta, de mundo
     * para tile, precisa dele e precisa ser testável sem abrir tela.
     */
    public static final float TILE_SIZE = TileMapping.TILE_SIZE;

    /** Linhas de tiles pintadas por vez, para não pedir o mapa todo à memória. */
    private static final int STRIP_TILES = 16;

    /** O quintal de uma casa, em tiles: para cada lado e para a frente. */
    private static final int YARD_SIDE = 1;
    private static final int YARD_FRONT = 2;

    private final World world;
    private final TerrainPainter painter;
    private final Texture texture;

    /** A parte da textura que tem mapa. */
    private final TextureRegion map;

    /** Retângulo de tiles a repintar; vazio quando {@code dirtyLeft > dirtyRight}. */
    private int dirtyLeft;
    private int dirtyTop;
    private int dirtyRight;
    private int dirtyBottom;

    /** A volta do mapa, para a terra da beirada acabar em praia. */
    private final Rim[] rims;

    /** Onde havia casa na última pintura: perto delas não há árvore. */
    private final Villages villages;
    private final boolean[] houses;
    private int seenVillages;

    public WorldRenderer(Simulation simulation) {
        this.world = simulation.world();
        this.villages = simulation.villages();
        this.houses = new boolean[world.tileCount()];
        for (int tile = 0; tile < houses.length; tile++) {
            houses[tile] = villages.villageAt(tile) != Villages.NONE;
        }
        seenVillages = villages.version();
        this.painter = new TerrainPainter(world, this::isCleared);
        // Lado em potência de 2: em celular com OpenGL ES 2, textura com
        // cópias menores e outro tamanho pode sair toda preta.
        int width = world.width() * TerrainPainter.PIXELS;
        int height = world.height() * TerrainPainter.PIXELS;
        texture = seaTexture(width, height);
        map = new TextureRegion(texture, 0, 0, width, height);
        for (int top = 0; top < world.height(); top += STRIP_TILES) {
            send(0, top, world.width(), Math.min(STRIP_TILES, world.height() - top));
        }
        // De longe, a média das cores; de perto, pixels quadrados.
        texture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Nearest);
        makeSmallerCopies(texture);
        clearDirty();
        int rim = TerrainPainter.RIM;
        rims = new Rim[] {
            new Rim(-rim, -rim, world.width() + 2 * rim, rim),
            new Rim(-rim, world.height(), world.width() + 2 * rim, rim),
            new Rim(-rim, 0, rim, world.height()),
            new Rim(world.width(), 0, rim, world.height()),
        };
    }

    /**
     * Uma textura onde o tamanho cabe, já cheia de mar: a sobra ao lado do
     * mapa se mistura à beirada dele nas cópias menores, e não pode ser preta.
     */
    private static Texture seaTexture(int width, int height) {
        Pixmap sea = new Pixmap(MathUtils.nextPowerOfTwo(width), MathUtils.nextPowerOfTwo(height),
                Pixmap.Format.RGBA8888);
        sea.setColor(seaColor());
        sea.fill();
        Texture texture = new Texture(sea);
        sea.dispose();
        return texture;
    }

    /** Uma das quatro tiras em volta do mapa. Não muda: ninguém mexe lá. */
    private final class Rim {

        private final Texture strip;
        private final TextureRegion region;
        private final float left;
        private final float bottom;

        Rim(int tileX, int tileY, int width, int height) {
            int pixels = TerrainPainter.PIXELS;
            strip = seaTexture(width * pixels, height * pixels);
            region = new TextureRegion(strip, 0, 0, width * pixels, height * pixels);
            send(strip, tileX, tileY, width, height, 0, 0);
            strip.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Nearest);
            makeSmallerCopies(strip);
            left = tileX * TILE_SIZE;
            bottom = (world.height() - tileY - height) * TILE_SIZE;
        }

        boolean isSeen(View view) {
            return view.touches(left, bottom, region.getRegionWidth(), region.getRegionHeight());
        }

        void render(SpriteBatch batch) {
            batch.draw(region, left, bottom, region.getRegionWidth(), region.getRegionHeight());
        }
    }

    /** Casa e quintal: o próprio tile, os dos lados e os da frente, que a tapariam. */
    private boolean isCleared(int tile) {
        int x = tile % world.width();
        int y = tile / world.width();
        for (int dy = -YARD_FRONT; dy <= 0; dy++) {
            for (int dx = -YARD_SIDE; dx <= YARD_SIDE; dx++) {
                if (world.inBounds(x + dx, y + dy) && houses[world.index(x + dx, y + dy)]) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Casa nova abre clareira; casa que cai devolve a mata. */
    private void followVillages() {
        if (seenVillages == villages.version()) {
            return;
        }
        seenVillages = villages.version();
        for (int tile = 0; tile < houses.length; tile++) {
            if (houses[tile] != (villages.villageAt(tile) != Villages.NONE)) {
                houses[tile] = !houses[tile];
                int x = tile % world.width();
                int y = tile / world.width();
                repaint(x - YARD_SIDE, y, x + YARD_SIDE, y + YARD_FRONT);
            }
        }
        makeSmallerCopies(texture);
    }

    /** Repinta o que uma mudança nestes tiles pode alcançar. */
    private void repaint(int left, int top, int right, int bottom) {
        left = Math.max(0, left - TerrainPainter.REACH_SIDE);
        top = Math.max(0, top - TerrainPainter.REACH_UP);
        right = Math.min(world.width() - 1, right + TerrainPainter.REACH_SIDE);
        bottom = Math.min(world.height() - 1, bottom + TerrainPainter.REACH_DOWN);
        send(left, top, right - left + 1, bottom - top + 1);
    }

    TerrainPainter painter() {
        return painter;
    }

    /** Pinta um retângulo de tiles e o envia para a placa de vídeo. */
    private void send(int left, int top, int width, int height) {
        send(texture, left, top, width, height, left * TerrainPainter.PIXELS, top * TerrainPainter.PIXELS);
    }

    private void send(Texture target, int left, int top, int width, int height, int x, int y) {
        int pixels = TerrainPainter.PIXELS;
        int[] colors = new int[width * height * pixels * pixels];
        painter.paint(left, top, width, height, colors);
        Pixmap pixmap = new Pixmap(width * pixels, height * pixels, Pixmap.Format.RGBA8888);
        IntBuffer buffer = pixmap.getPixels().order(ByteOrder.BIG_ENDIAN).asIntBuffer();
        buffer.put(colors);
        target.draw(pixmap, x, y);
        pixmap.dispose();
    }

    private static void makeSmallerCopies(Texture target) {
        target.bind();
        Gdx.gl20.glGenerateMipmap(GL20.GL_TEXTURE_2D);
    }

    /** O mar que cerca tudo, RGBA8888. */
    public static int seaColor() {
        return TerrainPainter.baseColor(TileType.DEEP_OCEAN);
    }

    public World world() {
        return world;
    }

    /** Largura do mundo em unidades de mundo. */
    public float worldPixelWidth() {
        return world.width() * TILE_SIZE;
    }

    /** Altura do mundo em unidades de mundo. */
    public float worldPixelHeight() {
        return world.height() * TILE_SIZE;
    }

    /**
     * Avisa que o terreno mudou em volta de um tile. O repinte acontece no
     * próximo desenho.
     *
     * @param reach até quantos tiles do centro a mudança chega
     */
    public void terrainChanged(int x, int y, int reach) {
        dirtyLeft = Math.min(dirtyLeft, x - reach);
        dirtyRight = Math.max(dirtyRight, x + reach);
        dirtyTop = Math.min(dirtyTop, y - reach);
        dirtyBottom = Math.max(dirtyBottom, y + reach);
    }

    private void clearDirty() {
        dirtyLeft = 2 * world.width();
        dirtyTop = 2 * world.height();
        dirtyRight = -world.width();
        dirtyBottom = -world.height();
    }

    public void render(SpriteBatch batch, View view) {
        if (dirtyLeft <= dirtyRight) {
            batch.flush();
            repaint(dirtyLeft, dirtyTop, dirtyRight, dirtyBottom);
            makeSmallerCopies(texture);
            clearDirty();
        }
        followVillages();
        for (Rim rim : rims) {
            if (rim.isSeen(view)) {
                rim.render(batch);
            }
        }
        // Sem flipY: o SpriteBatch já desenha a linha 0 da textura no topo,
        // e a linha 0 é o topo do mundo. Com o flip o terreno sai de cabeça
        // para baixo: aconteceu, e quem segura agora é o ScreenTest.
        batch.draw(map, 0f, 0f, worldPixelWidth(), worldPixelHeight());
    }

    /**
     * Converte uma coordenada X de mundo em coluna de tile.
     * Pode devolver valor fora da grade — verifique com
     * {@link World#inBounds(int, int)} antes de usar.
     */
    public int tileX(float worldX) {
        return TileMapping.tileX(worldX);
    }

    /**
     * Converte uma coordenada Y de mundo em linha de tile, já compensando
     * que o Y do desenho cresce para cima e o do mundo, para baixo.
     */
    public int tileY(float worldY) {
        return TileMapping.tileY(worldY, world.height());
    }

    @Override
    public void dispose() {
        texture.dispose();
        for (Rim rim : rims) {
            rim.strip.dispose();
        }
    }
}
