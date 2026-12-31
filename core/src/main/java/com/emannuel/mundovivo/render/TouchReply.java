package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * O que o mundo responde ao dedo: quem é tocado pula, a casa e a árvore tremem,
 * a água faz roda, o chão solta um tufo. Tudo ganha quatro cantos em volta.
 */
public final class TouchReply {

    /** No que o dedo caiu, para o jogo escolher o som. */
    public enum What { PERSON, ANIMAL, HOUSE, PLANT, STONE, WATER, GROUND, NOTHING }

    private static final float SECONDS = 0.75f;
    private static final float SHAKE_SECONDS = 0.5f;
    private static final Color GOLD = new Color(Palette.FIRE_3);
    private static final Color INK = new Color(Palette.INK);

    private final Simulation simulation;
    private final World world;
    private final TerrainPainter painter;
    private final VillageRenderer houses;
    private final CreatureRenderer creatures;
    private final Particles particles;
    private final float worldHeight;

    private What what = What.NOTHING;
    private Creature being;
    private long beingId;
    private int plantX;
    private int plantY;
    private float x;
    private float y;
    private float halfWidth;
    private float height;
    private float age = SECONDS;

    public TouchReply(Simulation simulation, WorldRenderer ground, VillageRenderer houses, CreatureRenderer creatures,
                      EffectRenderer effects) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.painter = ground.painter();
        this.houses = houses;
        this.creatures = creatures;
        this.particles = effects.particles();
        this.worldHeight = ground.worldPixelHeight();
    }

    /** Tremida de um lado para o outro, em pixels inteiros, que se acalma. */
    static float wobble(long since) {
        float t = (System.nanoTime() - since) / 1e9f / SHAKE_SECONDS;
        return t >= 1f ? 0f : Math.round(2.4f * (1f - t) * (float) Math.sin(t * Math.PI * 7d));
    }

    /**
     * @param tileX onde o dedo caiu, em tiles, com fração
     * @param near a criatura embaixo do dedo, ou nula
     */
    public What touch(float tileX, float tileY, Creature near) {
        age = 0f;
        being = null;
        if (near != null) {
            touchBeing(near);
        } else if (!touchHouse((int) Math.floor(tileX), (int) Math.floor(tileY)) && !touchPlant(tileX, tileY)) {
            touchGround(tileX, tileY);
        }
        return what;
    }

    private void touchBeing(Creature near) {
        what = near.species.isPerson() ? What.PERSON : What.ANIMAL;
        being = near;
        beingId = near.id;
        Figure figure = creatures.figureOf(near);
        halfWidth = Math.max(5f, figure.wide / 2f);
        height = figure.tall;
        creatures.poke(near);
        particles.burst(Palette.WHITE, Palette.FIRE_3, near.x * TileMapping.TILE_SIZE,
                worldHeight - near.y * TileMapping.TILE_SIZE, height, 7, 26f, 0.6f);
    }

    /** A casa é mais alta que o tile dela: o dedo no telhado também vale. */
    private boolean touchHouse(int column, int row) {
        for (int foot = row; foot <= row + 2; foot++) {
            for (int side = 0; side >= -1; side = side == 0 ? 1 : side == 1 ? -1 : -2) {
                if (!world.inBounds(column + side, foot)) {
                    continue;
                }
                int tile = world.index(column + side, foot);
                Works.Place place = simulation.works().placeAt(tile);
                boolean built = simulation.villages().villageAt(tile) != Villages.NONE
                        || place != Works.Place.NONE && place != Works.Place.FIELD
                        || side == 0 && foot == row && world.tileAtUnsafe(column, foot) == TileType.DAM;
                if (built) {
                    what = What.HOUSE;
                    x = (column + side + 0.5f) * TileMapping.TILE_SIZE;
                    y = worldHeight - (foot + 1) * TileMapping.TILE_SIZE;
                    halfWidth = 12f;
                    height = 24f;
                    houses.poke(tile);
                    particles.burst(Palette.SAND_2, Palette.EARTH_3, x, y, 2f, 12, 24f, 0.7f);
                    return true;
                }
            }
        }
        return false;
    }

    /** A planta mais à frente que tem um pixel embaixo do dedo. */
    private boolean touchPlant(float tileX, float tileY) {
        int px = (int) Math.floor(tileX * TerrainPainter.PIXELS);
        int py = (int) Math.floor(tileY * TerrainPainter.PIXELS);
        int column = (int) Math.floor(tileX);
        int row = (int) Math.floor(tileY);
        for (int v = row + TerrainPainter.REACH_UP; v >= row - 1; v--) {
            for (int u = column - TerrainPainter.REACH_SIDE; u <= column + TerrainPainter.REACH_SIDE; u++) {
                Drawing d = world.inBounds(u, v) ? painter.thingAt(u, v) : null;
                if (d == null) {
                    continue;
                }
                int dx = px - painter.footX(u, v) + d.footX;
                int dy = py - painter.footY(u, v) + d.footY;
                if (dx < 0 || dy < 0 || dx >= d.width || dy >= d.height || d.pixels[dy * d.width + dx] == 0) {
                    continue;
                }
                FloraMap.Kind kind = simulation.flora().kindAt(world.index(u, v));
                boolean leafy = kind == FloraMap.Kind.TREE || kind == FloraMap.Kind.BUSH;
                what = leafy ? What.PLANT : What.STONE;
                plantX = u;
                plantY = v;
                x = painter.footX(u, v) + 0.5f;
                y = worldHeight - painter.footY(u, v) - 0.5f;
                halfWidth = d.width / 2f;
                height = d.footY + 1;
                pokedAt = System.nanoTime();
                for (int i = 0; i < (leafy ? 14 : 8); i++) {
                    particles.add(leafy ? (i % 2 == 0 ? Palette.LEAF_4 : Palette.LEAF_3)
                                    : i % 2 == 0 ? Palette.GREY_3 : Palette.GREY_2,
                            x + particles.around() * halfWidth, y - 1f, height * (0.4f + 0.5f * particles.any()),
                            particles.around() * 14f, -2f, 8f * particles.any(), leafy ? 26f : 90f, i % 3 == 0 ? 2f : 1f,
                            0.8f + 0.5f * particles.any());
                }
                return true;
            }
        }
        return false;
    }

    private void touchGround(float tileX, float tileY) {
        int column = (int) Math.floor(tileX);
        int row = (int) Math.floor(tileY);
        if (!world.inBounds(column, row)) {
            what = What.NOTHING;
            age = SECONDS;
            return;
        }
        x = tileX * TileMapping.TILE_SIZE;
        y = worldHeight - tileY * TileMapping.TILE_SIZE;
        halfWidth = 5f;
        height = 6f;
        TileType type = world.tileAt(column, row);
        if (type.isWater()) {
            what = What.WATER;
            particles.burst(Palette.WHITE, Palette.SEA_4, x, y, 0f, 12, 30f, 0.6f);
        } else {
            what = What.GROUND;
            int color = TerrainPainter.baseColor(type);
            particles.burst(color, Palette.shadowOf(color), x, y, 0f, 12, 26f, 0.7f);
        }
    }

    private long pokedAt;

    /** @param scale o tamanho de um pixel de boneco, em unidades de mundo */
    public void render(SpriteBatch batch, LabelRenderer labels, float scale, float delta) {
        if (age >= SECONDS) {
            return;
        }
        age += delta;
        float progress = Math.min(1f, age / SECONDS);
        if (what == What.PLANT || what == What.STONE) {
            int thing = painter.thingIndexAt(plantX, plantY);
            float wobble = wobble(pokedAt);
            if (thing >= 0 && wobble != 0f) {
                houses.flora(thing).draw(batch, x + wobble, y, 1f);
            }
        }
        float grow = 1f;
        if (being != null) {
            if (being.id != beingId || !creatures.isAround(being)) {
                return;
            }
            grow = Math.max(1f, scale);
            x = being.x * TileMapping.TILE_SIZE;
            y = worldHeight - being.y * TileMapping.TILE_SIZE;
        }
        if (what == What.WATER) {
            rings(batch, labels, progress);
            return;
        }
        float open = Math.round(6f * Math.max(0f, 1f - 5f * progress)) + 1f;
        float alpha = Math.min(1f, 3f * (1f - progress));
        INK.a = alpha;
        GOLD.a = alpha;
        corners(batch, labels, INK, (halfWidth + open) * grow, (height + open) * grow, open * grow, 3f * grow, grow);
        corners(batch, labels, GOLD, (halfWidth + open) * grow, (height + open) * grow, open * grow, grow, grow);
    }

    /** Quatro cantos de moldura em volta do que foi tocado. */
    private void corners(SpriteBatch batch, LabelRenderer labels, Color color, float half, float up, float down,
                         float thick, float pixel) {
        float arm = 4f * pixel + thick;
        float edge = (thick - pixel) / 2f;
        for (int side = -1; side <= 1; side += 2) {
            float corner = (float) Math.floor(x + side * half);
            for (int end = 0; end < 2; end++) {
                float level = (float) Math.floor(end == 0 ? y - down : y + up);
                labels.fill(batch, color, side < 0 ? corner - edge : corner + pixel + edge - arm, level - edge, arm, thick);
                labels.fill(batch, color, corner - edge, end == 0 ? level - edge : level + pixel + edge - arm, thick, arm);
            }
        }
    }

    /** Duas rodas que se abrem na água, em pixels. */
    private void rings(SpriteBatch batch, LabelRenderer labels, float progress) {
        for (int ring = 0; ring < 2; ring++) {
            float part = progress * 1.3f - ring * 0.25f;
            if (part <= 0f || part >= 1f) {
                continue;
            }
            float radius = 2f + 13f * part;
            Color color = ring == 0 ? Color.WHITE : FOAM;
            int dots = (int) (radius * 5f);
            for (int i = 0; i < dots; i++) {
                double angle = Math.PI * 2d * i / dots;
                if ((i / 3) % 4 != 3 || part < 0.5f) { // a roda se desfaz em pedaços
                    labels.fill(batch, color, (float) Math.floor(x + Math.cos(angle) * radius),
                            (float) Math.floor(y + Math.sin(angle) * radius * 0.5f), 1f, 1f);
                }
            }
        }
    }

    private static final Color FOAM = new Color(Palette.SEA_4);
}
