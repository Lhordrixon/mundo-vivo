package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.Waters;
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

    /** Em quantos quadros o mapa todo é conferido, e quantos tiles se repintam por quadro. */
    private static final int LOOK_FRAMES = 60;
    private static final int REPAINTS = 2;

    /** De quantos em quantos quadros as cópias menores acompanham as plantas. */
    private static final int COPY_FRAMES = 300;

    private final World world;
    private final TerrainPainter painter;
    private final Texture texture;

    /** A parte da textura que tem mapa. */
    private final TextureRegion map;

    /**
     * Retângulos de tiles a repintar. Mudanças vizinhas se juntam; as distantes
     * ficam separadas: um só retângulo em volta de duas pontas do mapa repintava
     * o mapa inteiro e travava o quadro.
     */
    private static final int DIRTY = 24;
    private static final int DIRTY_NEAR = 3;
    private final int[] dirtyLeft = new int[DIRTY];
    private final int[] dirtyTop = new int[DIRTY];
    private final int[] dirtyRight = new int[DIRTY];
    private final int[] dirtyBottom = new int[DIRTY];
    private int dirtyCount;

    /** A volta do mapa, para a terra da beirada acabar em praia. */
    private final Rim[] rims;

    /** O desenho que cada tile tinha quando foi pintado: planta cresce, cai e brota. */
    private final short[] drawn;
    /** E o chão: lava, cratera e pedra que vira terra mudam sem o jogador tocar. */
    private final byte[] drawnGround;
    private int nextLook;

    /** O que a água muda não espera a volta do mapa: aparece logo, uns tiles por quadro. */
    private static final int WATER_REPAINTS = 8;
    private final Waters waters;
    private int seenWaters;
    private boolean waterIsMoving;
    private int framesSinceCopy;
    private boolean copiesAreOld;

    public WorldRenderer(Simulation simulation) {
        this.world = simulation.world();
        this.waters = simulation.waters();
        this.seenWaters = waters.version();
        this.drawn = new short[world.tileCount()];
        this.drawnGround = new byte[world.tileCount()];
        this.painter = new TerrainPainter(world, simulation.flora(), simulation.trails(), simulation.fire());
        this.painter.follow(simulation.waters());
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
        remember(0, 0, world.width() - 1, world.height() - 1);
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

    /** Repinta onde o rio encheu, secou ou mudou de leito. */
    private void followWater() {
        if (seenWaters == waters.version() && !waterIsMoving) {
            return;
        }
        seenWaters = waters.version();
        int repaints = 0;
        for (int tile = 0; tile < drawn.length && repaints < WATER_REPAINTS; tile++) {
            int x = tile % world.width();
            int y = tile / world.width();
            TileType type = world.tileAtUnsafe(x, y);
            if (drawnGround[tile] != (byte) type.ordinal()
                    || type == TileType.RIVER && painter.isPaintedDry(drawn[tile]) != waters.isDry(tile)) {
                repaint(x, y, x, y);
                repaints++;
            }
        }
        waterIsMoving = repaints == WATER_REPAINTS;
        copiesAreOld |= repaints > 0;
    }

    /**
     * Repinta onde uma planta, uma pedra ou um caminho mudou de cara. Confere uma parte do
     * mapa por quadro e repinta poucos tiles por vez, para nunca pesar.
     */
    private void followNature() {
        int slice = drawn.length / LOOK_FRAMES + 1;
        int repaints = 0;
        for (int i = 0; i < slice && repaints < REPAINTS; i++) {
            int x = nextLook % world.width();
            int y = nextLook / world.width();
            int look = painter.lookOf(x, y);
            boolean sameGround = drawnGround[nextLook] == (byte) world.tileAtUnsafe(x, y).ordinal();
            if (drawn[nextLook] != look || !sameGround) {
                if (sameGround && TerrainPainter.sameThing(drawn[nextLook], look)) {
                    // Só o chão mudou: ele alcança o tile vizinho, e não a altura de uma árvore.
                    drawn[nextLook] = (short) look;
                    sendAround(x, y, x, y, 1, 1, 1);
                } else {
                    repaint(x, y, x, y);
                }
                repaints++;
                copiesAreOld = true;
            }
            nextLook = (nextLook + 1) % drawn.length;
        }
        if (++framesSinceCopy >= COPY_FRAMES && copiesAreOld) {
            makeSmallerCopies(texture);
            copiesAreOld = false;
            framesSinceCopy = 0;
        }
    }

    /** Anota o que foi pintado em cada tile: só vale onde a planta inteira foi pintada. */
    private void remember(int left, int top, int right, int bottom) {
        for (int y = Math.max(0, top); y <= Math.min(world.height() - 1, bottom); y++) {
            for (int x = Math.max(0, left); x <= Math.min(world.width() - 1, right); x++) {
                drawn[world.index(x, y)] = (short) painter.lookOf(x, y);
                drawnGround[world.index(x, y)] = (byte) world.tileAtUnsafe(x, y).ordinal();
            }
        }
    }

    /** Repinta o que uma mudança nestes tiles pode alcançar. */
    private void repaint(int left, int top, int right, int bottom) {
        remember(left, top, right, bottom);
        sendAround(left, top, right, bottom,
                TerrainPainter.REACH_SIDE, TerrainPainter.REACH_UP, TerrainPainter.REACH_DOWN);
    }

    private void sendAround(int left, int top, int right, int bottom, int side, int up, int down) {
        left = Math.max(0, left - side);
        top = Math.max(0, top - up);
        right = Math.min(world.width() - 1, right + side);
        bottom = Math.min(world.height() - 1, bottom + down);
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
        return Land.calm(TerrainPainter.baseColor(TileType.DEEP_OCEAN));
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
        int left = x - reach;
        int right = x + reach;
        int top = y - reach;
        int bottom = y + reach;
        int into = -1;
        for (int i = 0; i < dirtyCount && into < 0; i++) {
            if (left <= dirtyRight[i] + DIRTY_NEAR && right >= dirtyLeft[i] - DIRTY_NEAR
                    && top <= dirtyBottom[i] + DIRTY_NEAR && bottom >= dirtyTop[i] - DIRTY_NEAR) {
                into = i;
            }
        }
        if (into < 0 && dirtyCount < DIRTY) {
            into = dirtyCount++;
            dirtyLeft[into] = left;
            dirtyRight[into] = right;
            dirtyTop[into] = top;
            dirtyBottom[into] = bottom;
            return;
        }
        if (into < 0) {
            into = 0; // lista cheia: o primeiro cresce até alcançar
        }
        dirtyLeft[into] = Math.min(dirtyLeft[into], left);
        dirtyRight[into] = Math.max(dirtyRight[into], right);
        dirtyTop[into] = Math.min(dirtyTop[into], top);
        dirtyBottom[into] = Math.max(dirtyBottom[into], bottom);
    }

    private void clearDirty() {
        dirtyCount = 0;
    }

    /** @param sky dá a cor que faz o mapa sentir a estação */
    public void render(SpriteBatch batch, View view, SkyRenderer sky) {
        if (dirtyCount > 0) {
            batch.flush();
            for (int i = 0; i < dirtyCount; i++) {
                repaint(dirtyLeft[i], dirtyTop[i], dirtyRight[i], dirtyBottom[i]);
            }
            makeSmallerCopies(texture);
            clearDirty();
        }
        batch.flush();
        followWater();
        followNature();
        batch.setColor(sky.nature(1f));
        for (Rim rim : rims) {
            if (rim.isSeen(view)) {
                rim.render(batch);
            }
        }
        // Sem flipY: o SpriteBatch já desenha a linha 0 da textura no topo,
        // e a linha 0 é o topo do mundo. Com o flip o terreno sai de cabeça
        // para baixo: aconteceu, e quem segura agora é o ScreenTest.
        batch.draw(map, 0f, 0f, worldPixelWidth(), worldPixelHeight());
        batch.setColor(Color.WHITE);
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
