package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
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

    public WorldRenderer(World world) {
        this.world = world;
        this.painter = new TerrainPainter(world);
        // Lado em potência de 2: em celular com OpenGL ES 2, textura com
        // cópias menores e outro tamanho pode sair toda preta.
        int width = world.width() * TerrainPainter.PIXELS;
        int height = world.height() * TerrainPainter.PIXELS;
        texture = new Texture(MathUtils.nextPowerOfTwo(width),
                MathUtils.nextPowerOfTwo(height), Pixmap.Format.RGBA8888);
        map = new TextureRegion(texture, 0, 0, width, height);
        for (int top = 0; top < world.height(); top += STRIP_TILES) {
            send(0, top, world.width(), Math.min(STRIP_TILES, world.height() - top));
        }
        // De longe, a média das cores; de perto, pixels quadrados.
        texture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Nearest);
        makeSmallerCopies();
        clearDirty();
    }

    /** Pinta um retângulo de tiles e o envia para a placa de vídeo. */
    private void send(int left, int top, int width, int height) {
        int pixels = TerrainPainter.PIXELS;
        int[] colors = new int[width * height * pixels * pixels];
        painter.paint(left, top, width, height, colors);
        Pixmap pixmap = new Pixmap(width * pixels, height * pixels, Pixmap.Format.RGBA8888);
        IntBuffer buffer = pixmap.getPixels().order(ByteOrder.BIG_ENDIAN).asIntBuffer();
        buffer.put(colors);
        texture.draw(pixmap, left * pixels, top * pixels);
        pixmap.dispose();
    }

    private void makeSmallerCopies() {
        texture.bind();
        Gdx.gl20.glGenerateMipmap(GL20.GL_TEXTURE_2D);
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
        // Borda irregular, espuma e copas de árvore vazam para os vizinhos.
        dirtyLeft = Math.min(dirtyLeft, Math.max(0, x - reach - 1));
        dirtyRight = Math.max(dirtyRight, Math.min(world.width() - 1, x + reach + 1));
        dirtyTop = Math.min(dirtyTop, Math.max(0, y - reach - 2));
        dirtyBottom = Math.max(dirtyBottom, Math.min(world.height() - 1, y + reach + 1));
    }

    private void clearDirty() {
        dirtyLeft = world.width();
        dirtyTop = world.height();
        dirtyRight = -1;
        dirtyBottom = -1;
    }

    public void render(SpriteBatch batch) {
        if (dirtyLeft <= dirtyRight) {
            batch.flush();
            send(dirtyLeft, dirtyTop, dirtyRight - dirtyLeft + 1, dirtyBottom - dirtyTop + 1);
            makeSmallerCopies();
            clearDirty();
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
    }
}
