package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.Waters;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * As ondas do mar, a correnteza dos rios e, com a barragem na mão, para onde
 * a água vai se ela subir ali.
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
    private final TextureRegion wave;
    private final TextureRegion dot;
    private final Waters waters;

    /** Quantos segundos um risco leva de um tile de rio ao seguinte, com água para uma roda. */
    private static final float CURRENT_SECONDS = 1.1f;

    private static final Color FLOOD = new Color(0.35f, 0.75f, 1f, 1f);
    private static final Color DRIED = new Color(0.98f, 0.62f, 0.25f, 1f);
    private final Color color = new Color(0.72f, 0.88f, 0.96f, 1f);
    private float seconds;

    public WaterRenderer(Simulation simulation) {
        this.world = simulation.world();
        this.waters = simulation.waters();
        this.painter = new TerrainPainter(world);
        Pixmap pixmap = new Pixmap(WAVE[0].length() + 1, WAVE.length, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < WAVE.length; y++) {
            for (int x = 0; x < WAVE[y].length(); x++) {
                pixmap.drawPixel(x, y, WAVE[y].charAt(x) == '#' ? 0xFFFFFFFF : 0);
            }
        }
        pixmap.drawPixel(WAVE[0].length(), 0, 0xFFFFFFFF);
        texture = new Texture(pixmap);
        wave = new TextureRegion(texture, 0, 0, WAVE[0].length(), WAVE.length);
        dot = new TextureRegion(texture, WAVE[0].length(), 0, 1, 1);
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
                if (world.tileAtUnsafe(x, y) == TileType.RIVER) {
                    drawCurrent(batch, world.index(x, y), random);
                    continue;
                }
                if (Math.floorMod(random, SPARSITY) != 0 || !openWater(x, y)) {
                    continue;
                }
                float phase = (seconds / PERIOD + (random >>> 8 & 0xFF) / 256f) % 1f;
                float strength = (float) Math.sin(phase * Math.PI);
                color.a = MAX_ALPHA * strength * strength;
                batch.setColor(color);
                // Passo inteiro: a onda anda de pixel em pixel, como o resto.
                float drift = (float) Math.floor(phase * DRIFT);
                batch.draw(wave,
                        x * TileMapping.TILE_SIZE + drift - 2f,
                        (world.height() - y - 1) * TileMapping.TILE_SIZE + (random >>> 16 & 5),
                        WAVE[0].length(), WAVE.length);
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** Um risco claro que desce o rio, tile a tile: mais água, mais riscos e mais pressa. */
    private void drawCurrent(SpriteBatch batch, int tile, int random) {
        int flow = waters.flowAt(tile);
        int next = waters.nextOf(tile);
        if (flow == 0 || waters.isPond(tile) || next == Waters.NONE || next == tile
                || flow < Waters.WHEEL && Math.floorMod(random, 3) != 0) {
            return;
        }
        float pace = Math.min(2.5f, (float) flow / Waters.WHEEL) / CURRENT_SECONDS;
        float phase = (seconds * pace + (random >>> 8 & 3) * 0.25f) % 1f;
        int acrossX = next % world.width() - tile % world.width();
        int acrossY = tile / world.width() - next / world.width();
        float side = (random >>> 12 & 3) - 1.5f;
        float x = centerX(tile) + acrossX * (phase - 0.5f) * TileMapping.TILE_SIZE + acrossY * side;
        float y = centerY(tile) + acrossY * (phase - 0.5f) * TileMapping.TILE_SIZE + acrossX * side;
        batch.setColor(0.82f, 0.94f, 1f, 0.75f * (float) Math.sin(phase * Math.PI));
        batch.draw(dot, (float) Math.floor(x), (float) Math.floor(y), acrossX == 0 ? 1f : 3f, acrossX == 0 ? 3f : 1f);
    }

    /**
     * O que a barragem faria: ondas onde a água sobe, setas no leito novo e
     * um X em cada tile que seca. Forma e cor dizem a mesma coisa.
     *
     * @param minScale menor tamanho, em unidades de mundo, de um pixel do desenho
     */
    public void renderPlan(SpriteBatch batch, Waters.Plan plan, float minScale) {
        float scale = Math.max(1f, minScale * 0.5f);
        for (int i = 0; i < plan.pondCount; i++) {
            fill(batch, plan.pond[i], FLOOD, 0.45f);
            batch.setColor(1f, 1f, 1f, 0.9f);
            batch.draw(wave, centerX(plan.pond[i]) - 3f, centerY(plan.pond[i]) - 1f, 7f, 2f);
        }
        for (int i = 0; i < plan.dryCount; i++) {
            if (plan.routeCount > 0) {
                fill(batch, plan.dry[i], DRIED, 0.45f);
                drawCross(batch, plan.dry[i], scale);
            }
        }
        for (int i = 0; i < plan.routeCount; i++) {
            fill(batch, plan.route[i], FLOOD, 0.7f);
            drawArrow(batch, plan.route[i], i + 1 < plan.routeCount ? plan.route[i + 1] : plan.end, scale);
        }
        float beat = 0.6f + 0.4f * (float) Math.sin(seconds * 5f);
        batch.setColor(1f, 0.95f, 0.6f, beat);
        float x = centerX(plan.tile);
        float y = centerY(plan.tile);
        float half = 6f * scale;
        batch.draw(dot, x - half, y - half, 2f * half, scale);
        batch.draw(dot, x - half, y + half - scale, 2f * half, scale);
        batch.draw(dot, x - half, y - half, scale, 2f * half);
        batch.draw(dot, x + half - scale, y - half, scale, 2f * half);
        batch.setColor(Color.WHITE);
    }

    private void fill(SpriteBatch batch, int tile, Color tint, float alpha) {
        batch.setColor(tint.r, tint.g, tint.b, alpha);
        batch.draw(dot, centerX(tile) - 4f, centerY(tile) - 4f, TileMapping.TILE_SIZE, TileMapping.TILE_SIZE);
    }

    private void drawCross(SpriteBatch batch, int tile, float scale) {
        batch.setColor(0.25f, 0.10f, 0.03f, 0.95f);
        for (int i = -2; i <= 2; i++) {
            batch.draw(dot, centerX(tile) + i * scale, centerY(tile) + i * scale, scale, scale);
            batch.draw(dot, centerX(tile) + i * scale, centerY(tile) - i * scale, scale, scale);
        }
    }

    private void drawArrow(SpriteBatch batch, int tile, int to, float scale) {
        int alongX = Integer.signum(to % world.width() - tile % world.width());
        int alongY = Integer.signum(tile / world.width() - to / world.width());
        batch.setColor(Color.WHITE);
        for (int i = 0; i < 3; i++) {
            float back = (1 - i) * scale;
            for (int side = -1; side <= 1; side += 2) {
                batch.draw(dot, centerX(tile) + alongX * back + alongY * side * i * scale,
                        centerY(tile) + alongY * back + alongX * side * i * scale, scale, scale);
            }
        }
    }

    private float centerX(int tile) {
        return (tile % world.width() + 0.5f) * TileMapping.TILE_SIZE;
    }

    private float centerY(int tile) {
        return (world.height() - tile / world.width() - 0.5f) * TileMapping.TILE_SIZE;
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
