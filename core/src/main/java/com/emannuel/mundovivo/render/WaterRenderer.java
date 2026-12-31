package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * As ondas: riscos claros que nascem, andam um pouco e somem no mar.
 *
 * <p>É só enfeite, e não toca na simulação. Só desenha o que a câmera vê.
 */
public final class WaterRenderer implements Disposable {

    /** Um tile de água em cada tantos tem onda. */
    private static final int SPARSITY = 11;

    /** Segundos do ciclo de uma onda, da calmaria até sumir. */
    private static final float PERIOD = 5f;

    /** Quanto uma onda anda no ciclo, em unidades de mundo. */
    private static final float DRIFT = 5f;

    private static final float MAX_ALPHA = 0.55f;

    /** De mais longe que isto, em unidades por pixel, a onda some no desenho. */
    private static final float FARTHEST = 2.2f;

    private static final String[] WAVE = {
            ".##...##.",
            "#..###..#",
    };

    private final World world;
    private final TerrainPainter painter;
    private final Texture texture;
    private final Color color = new Color(0.72f, 0.88f, 0.96f, 1f);
    private float seconds;

    public WaterRenderer(World world) {
        this.world = world;
        this.painter = new TerrainPainter(world);
        Pixmap pixmap = new Pixmap(WAVE[0].length(), WAVE.length, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < WAVE.length; y++) {
            for (int x = 0; x < WAVE[y].length(); x++) {
                pixmap.drawPixel(x, y, WAVE[y].charAt(x) == '#' ? 0xFFFFFFFF : 0);
            }
        }
        texture = new Texture(pixmap);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pixmap.dispose();
    }

    /** Chamar entre o terreno e as criaturas. */
    public void render(SpriteBatch batch, OrthographicCamera camera, float deltaSeconds) {
        seconds = (seconds + deltaSeconds) % (PERIOD * 1000f);
        if (camera.zoom > FARTHEST) {
            return;
        }
        float halfWidth = camera.viewportWidth * camera.zoom * 0.5f;
        float halfHeight = camera.viewportHeight * camera.zoom * 0.5f;
        int left = Math.max(0, TileMapping.tileX(camera.position.x - halfWidth) - 1);
        int right = Math.min(world.width() - 1, TileMapping.tileX(camera.position.x + halfWidth) + 1);
        int top = Math.max(0, TileMapping.tileY(camera.position.y + halfHeight, world.height()) - 1);
        int bottom = Math.min(world.height() - 1,
                TileMapping.tileY(camera.position.y - halfHeight, world.height()) + 1);

        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                int random = painter.hash(x, y, 77);
                if (Math.floorMod(random, SPARSITY) != 0 || !openWater(x, y)) {
                    continue;
                }
                float phase = (seconds / PERIOD + (random >>> 8 & 0xFF) / 256f) % 1f;
                float strength = (float) Math.sin(phase * Math.PI);
                color.a = MAX_ALPHA * strength * strength;
                batch.setColor(color);
                // Passo inteiro: a onda anda de pixel em pixel, como o resto.
                float drift = (float) Math.floor(phase * DRIFT);
                batch.draw(texture,
                        x * TileMapping.TILE_SIZE + drift - 2f,
                        (world.height() - y - 1) * TileMapping.TILE_SIZE + (random >>> 16 & 5),
                        WAVE[0].length(), WAVE.length);
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** Água com água dos dois lados: onda não passa por cima da praia. */
    private boolean openWater(int x, int y) {
        return isWater(x - 1, y) && isWater(x, y) && isWater(x + 1, y);
    }

    private boolean isWater(int x, int y) {
        return world.inBounds(x, y) && world.tileAtUnsafe(x, y).isWater()
                && world.tileAtUnsafe(x, y) != TileType.RIVER;
    }

    @Override
    public void dispose() {
        texture.dispose();
    }
}
