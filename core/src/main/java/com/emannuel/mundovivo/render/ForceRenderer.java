package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Forces;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.world.World;

/**
 * As forças da natureza na tela: o meteoro que desce, o funil do tornado, a
 * poeira do terremoto, o vulcão, a lava e a chuva de cura.
 *
 * <p>Tudo segue o tempo do mundo, menos a explosão do meteoro, que se vê
 * inteira mesmo com o jogo acelerado. Nenhum clarão cobre a tela: faz mal a
 * quem tem epilepsia fotossensível.
 */
public final class ForceRenderer implements Disposable {

    private static final float TILE = TileMapping.TILE_SIZE;

    /** O funil: anéis de baixo para cima, e quantas voltas de desenho. */
    private static final int RINGS = 10;
    private static final int TURNS = 4;
    private static final float RING_RISE = 5f;

    /** O tremor da tela, em unidades de mundo: pouco, para não enjoar. */
    private static final float TREMOR = 1.4f;

    private final Simulation simulation;
    private final Forces forces;
    private final World world;
    private final float worldHeight;

    private final Sheet sheet = new Sheet();
    private final Sheet.Piece[] funnel = new Sheet.Piece[RINGS * TURNS];
    private final MeteorArt meteor;
    private final Sheet.Piece shadow;
    private final Sheet.Piece crater;
    private final Sheet.Piece craterLit;
    private final Sheet.Piece puff;
    private final Sheet.Piece cloud;
    private final Sheet.Piece white;

    private int seenImpacts;
    private float seconds;

    public ForceRenderer(Simulation simulation) {
        this.simulation = simulation;
        this.forces = simulation.forces();
        this.world = simulation.world();
        this.worldHeight = world.height() * TILE;
        for (int i = 0; i < funnel.length; i++) {
            funnel[i] = sheet.add(ring(i / TURNS, i % TURNS));
        }
        meteor = new MeteorArt(sheet);
        shadow = sheet.add(oval(21, 9, 0x10141AFF, 0x10141AFF));
        crater = sheet.add(craterDrawing(false));
        craterLit = sheet.add(craterDrawing(true));
        puff = sheet.add(oval(9, 9, 0xFFFFFFFF, 0xD8D8D8FF));
        cloud = sheet.add(SkyRenderer.cloud(1, false));
        Drawing dot = new Drawing(1, 1, 0, 0);
        dot.set(0, 0, 0xFFFFFFFF);
        white = sheet.add(dot);
        sheet.build();
        seenImpacts = forces.impacts();
    }

    /**
     * Um meteoro bateu desde a última pergunta?
     *
     * @return o tile, ou -1
     */
    public int newImpact() {
        if (seenImpacts == forces.impacts()) {
            return -1;
        }
        seenImpacts = forces.impacts();
        meteor.hit(centerX(forces.lastImpact()), centerY(forces.lastImpact()), simulation.elapsedSeconds());
        return forces.lastImpact();
    }

    /** Quanto a tela treme para o lado agora; zero sem terremoto à vista. */
    public float tremor(View view) {
        for (int slot = 0; slot < Forces.CAPACITY; slot++) {
            if (forces.kindOf(slot) == Forces.Kind.QUAKE && forces.isActive(slot)
                    && view.shows(forces.xOf(slot) * TILE, worldHeight - forces.yOf(slot) * TILE, 9f * TILE)) {
                return TREMOR * (float) Math.sin(simulation.elapsedSeconds() * 47f)
                        * Math.min(1f, forces.secondsLeft(slot));
            }
        }
        return 0f;
    }

    /** O que fica rente ao chão: lava viva, crateras e sombras. Chamar antes das criaturas. */
    public void renderGround(SpriteBatch batch, View view) {
        float now = simulation.elapsedSeconds();
        if (forces.lavaCount() > 0) {
            for (int tile = 0, n = world.tileCount(); tile < n; tile++) {
                float glow = forces.glowAt(tile);
                if (glow > 0f && view.shows(centerX(tile), centerY(tile), TILE)) {
                    drawLava(batch, tile, glow, now);
                }
            }
        }
        meteor.renderGround(batch, view, now);
        for (int slot = 0; slot < Forces.CAPACITY; slot++) {
            if (forces.kindOf(slot) == Forces.Kind.METEOR) {
                if (forces.isActive(slot)) {
                    meteor.renderWarning(batch, forces.xOf(slot) * TILE, worldHeight - forces.yOf(slot) * TILE, forces.secondsLeft(slot));
                }
            } else if (forces.kindOf(slot) == Forces.Kind.VOLCANO) {
                batch.setColor(Color.WHITE);
                (forces.isActive(slot) ? craterLit : crater).draw(batch, forces.xOf(slot) * TILE,
                        worldHeight - forces.yOf(slot) * TILE - 5f, 1f);
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** Duas manchas claras que andam na crosta, e uma fagulha que sobe. */
    private void drawLava(SpriteBatch batch, int tile, float glow, float now) {
        float left = centerX(tile) - TILE / 2f;
        float bottom = centerY(tile) - TILE / 2f;
        for (int i = 0; i < 3; i++) {
            float time = now * 0.35f + FloraArt.unit(tile, i, 5);
            int turn = (int) time;
            float part = time - turn;
            float strength = glow * (float) Math.sin(part * Math.PI);
            batch.setColor(1f, i == 0 ? 0.86f : 0.58f, i == 0 ? 0.40f : 0.16f, 0.85f * strength);
            batch.draw(white.region(), left + (float) Math.floor(FloraArt.unit(tile, i, turn) * 6f),
                    bottom + (float) Math.floor(FloraArt.unit(i, tile, turn) * 7f), 3f, 1f + i % 2);
        }
        float rise = (now * 0.6f + FloraArt.unit(tile, 9, 9)) % 1f;
        if ((tile & 3) == 0) {
            batch.setColor(1f, 0.62f, 0.22f, glow * (1f - rise));
            batch.draw(white.region(), left + 3f + rise * 3f, bottom + 4f + rise * 16f, 1f, 1f);
        }
    }

    /** O que fica acima de tudo. Chamar depois das criaturas. */
    public void render(SpriteBatch batch, View view, float minScale, float deltaSeconds) {
        seconds += deltaSeconds;
        float scale = Math.max(1f, minScale * VillageRenderer.FAR);
        for (int slot = 0; slot < Forces.CAPACITY; slot++) {
            float x = forces.xOf(slot) * TILE;
            float y = worldHeight - forces.yOf(slot) * TILE;
            if (forces.kindOf(slot) == Forces.Kind.NONE || forces.kindOf(slot) == Forces.Kind.METEOR && !forces.isActive(slot) || !view.shows(x, y, 36f * TILE * scale)) {
                continue;
            }
            switch (forces.kindOf(slot)) {
                case METEOR:       meteor.renderTarget(batch, x, y, forces.secondsLeft(slot)); meteor.renderFall(batch, x, y, forces.secondsLeft(slot), scale, seconds); break;
                case TORNADO:      drawTornado(batch, slot, x, y, scale); break;
                case QUAKE:        drawDust(batch, slot, x, y); break;
                case VOLCANO:      drawPlume(batch, slot, x, y, scale); break;
                default:           drawHealing(batch, slot, x, y); break;
            }
        }
        meteor.renderBlasts(batch, view, scale, simulation.elapsedSeconds(), deltaSeconds);
        batch.setColor(Color.WHITE);
    }

    /** O que brilha no escuro. Chamar depois da noite. */
    public void renderLight(SpriteBatch batch, View view, float minScale) {
        float darkness = 1f - simulation.climate().daylight();
        if (darkness <= 0.05f) {
            return;
        }
        float scale = Math.max(1f, minScale * VillageRenderer.FAR);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        meteor.renderLight(batch, view, simulation.elapsedSeconds(), darkness);
        for (int slot = 0; slot < Forces.CAPACITY; slot++) {
            if (forces.kindOf(slot) == Forces.Kind.METEOR && forces.isActive(slot)) {
                meteor.renderFallLight(batch, forces.xOf(slot) * TILE, worldHeight - forces.yOf(slot) * TILE,
                        forces.secondsLeft(slot), scale, darkness);
            }
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    /** O meteoro que caiu, para a gente reagir a ele. */
    MeteorArt meteor() {
        return meteor;
    }

    private void drawTornado(SpriteBatch batch, int slot, float x, float y, float scale) {
        float now = simulation.elapsedSeconds();
        float strength = Math.min(1f, forces.secondsLeft(slot) / 2f);
        batch.setColor(1f, 1f, 1f, 0.35f * strength);
        shadow.draw(batch, x, y, 1.3f * scale);
        int frame = (int) (now * 14f);
        for (int i = 0; i < RINGS; i++) {
            float sway = (float) Math.sin(now * 2.6f + i * 0.55f) * (1f + i * 0.55f);
            batch.setColor(1f, 1f, 1f, (0.95f - i * 0.045f) * strength);
            funnel[i * TURNS + Math.floorMod(frame + i, TURNS)].draw(batch,
                    x + sway * scale, y + (2f + i * RING_RISE) * scale, scale);
        }
        for (int i = 0; i < 14; i++) { // o que ele levou
            float turn = now * (5f - i * 0.12f) + i * 1.7f;
            float height = 3f + i * 3.4f;
            float wide = 8f + i * 1.4f;
            float depth = (float) Math.sin(turn);
            batch.setColor(i % 3 == 0 ? 0.35f : 0.48f, i % 3 == 0 ? 0.50f : 0.34f, 0.20f,
                    strength * (depth < 0f ? 0.95f : 0.45f));
            white.draw(batch, x + (float) Math.cos(turn) * wide * scale,
                    y + (height - depth * 2f) * scale, (1.5f + i % 2) * scale);
        }
    }

    private void drawDust(SpriteBatch batch, int slot, float x, float y) {
        float now = simulation.elapsedSeconds();
        float strength = Math.min(1f, forces.secondsLeft(slot));
        for (int i = 0; i < 90; i++) {
            float time = now * 1.1f + i * 0.37f;
            int turn = (int) time;
            float part = time - turn;
            double angle = FloraArt.unit(i, turn, 11) * Math.PI * 2d;
            float away = (float) Math.sqrt(FloraArt.unit(turn, i, 12)) * 9f * TILE;
            float tone = 0.8f + 0.2f * (i % 3) / 2f;
            batch.setColor(0.66f * tone, 0.55f * tone, 0.42f * tone, 0.8f * strength * (1f - part));
            puff.draw(batch, x + (float) Math.cos(angle) * away,
                    y + (float) Math.sin(angle) * away + part * 14f, 0.5f + part * 1.3f);
        }
    }

    /** O vulcão que dorme solta um fio de fumaça; o que acordou, uma nuvem escura e lava pelo ar. */
    private void drawPlume(SpriteBatch batch, int slot, float x, float y, float scale) {
        float now = simulation.elapsedSeconds();
        boolean active = forces.isActive(slot);
        int puffs = active ? 16 : 4;
        float top = active ? 88f : 26f;
        for (int i = 0; i < puffs; i++) {
            float rise = (now * (active ? 0.30f : 0.16f) + i / (float) puffs) % 1f;
            float drift = rise * rise * (active ? 34f : 10f)
                    + (FloraArt.unit(i, slot, 6) - 0.5f) * (active ? 16f : 3f) * rise;
            float tone = active ? 0.20f + 0.22f * rise : 0.62f;
            boolean lit = active && rise < 0.14f;
            batch.setColor(lit ? 1f : tone, lit ? 0.55f : tone, lit ? 0.2f : tone * 1.02f,
                    (active ? 0.80f : 0.40f) * (1f - rise));
            puff.draw(batch, x + drift * scale, y + (3f + rise * top) * scale,
                    (active ? 0.8f + rise * 2.2f : 0.3f + rise * 0.6f) * scale);
        }
        for (int i = 0; active && i < 9; i++) {
            float time = now * 0.8f + i * 0.31f;
            int turn = (int) time;
            float part = time - turn;
            float side = (FloraArt.unit(i, turn, 21) - 0.5f) * 62f;
            batch.setColor(1f, 0.60f - 0.35f * part, 0.16f, 1f);
            white.draw(batch, x + side * part * scale,
                    y + (4f + 96f * part * (1f - part) - 8f * part) * scale, (part < 0.5f ? 2.5f : 2f) * scale);
        }
    }

    private void drawHealing(SpriteBatch batch, int slot, float x, float y) {
        float now = simulation.elapsedSeconds();
        float strength = Math.min(1f, Math.min(forces.secondsLeft(slot), 14f - forces.secondsLeft(slot)) * 1.5f + 0.1f);
        float reach = Forces.HEALING_TILES * TILE;
        for (int i = 0; i < 56; i++) {
            float time = now * 0.75f + i * 0.618f;
            int turn = (int) time;
            float fall = time - turn;
            double angle = FloraArt.unit(i, turn, 31) * Math.PI * 2d;
            float away = (float) Math.sqrt(FloraArt.unit(turn, i, 32)) * reach;
            float dropX = (float) Math.floor(x + Math.cos(angle) * away);
            float dropY = (float) Math.floor(y + Math.sin(angle) * away * 0.9f + (1f - fall) * 52f);
            batch.setColor(0.24f, 0.86f, 0.40f, 0.95f * strength * Math.min(1f, 4f * (1f - fall)));
            if (i % 4 == 0) { // uma cruz a cada quatro gotas: não é só a cor que diz o que é
                batch.draw(white.region(), dropX - 2f, dropY, 5f, 1f);
                batch.draw(white.region(), dropX, dropY - 2f, 1f, 5f);
            } else {
                batch.draw(white.region(), dropX, dropY, 1f, 4f);
            }
        }
        batch.setColor(0.86f, 1f, 0.88f, 0.80f * strength);
        cloud.draw(batch, x, y + 7.5f * TILE, 2.1f * reach / 112f);
    }

    private float centerX(int tile) {
        return (tile % world.width() + 0.5f) * TILE;
    }

    private float centerY(int tile) {
        return (world.height() - tile / world.width() - 0.5f) * TILE;
    }

    // ---------------------------------------------------------------- desenhos

    /** Um anel deitado do funil, com riscos que dão a volta. */
    private static Drawing ring(int level, int turn) {
        int width = 7 + level * 3;
        int height = 7 + level / 2;
        Drawing d = new Drawing(width, height, width / 2, height / 2);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                float dx = (x + 0.5f) / width * 2f - 1f;
                float dy = (y + 0.5f) / height * 2f - 1f;
                if (dx * dx + dy * dy > 1f) {
                    continue;
                }
                float angle = (float) Math.asin(Math.max(-1f, Math.min(1f, dx)));
                float stripe = (angle * 1.6f + turn * 0.785f + dy * 0.9f) % 1.57f;
                stripe = stripe < 0f ? stripe + 1.57f : stripe;
                int tone = stripe < 0.35f ? 0xE2DCD2FF : stripe < 0.9f ? 0xB4AEA8FF : 0x8B8786FF;
                d.set(x, y, dx > 0.62f ? TerrainPainter.shade(tone, -24) : dx < -0.7f
                        ? TerrainPainter.shade(tone, 10) : tone);
            }
        }
        return d;
    }

    private static Drawing craterDrawing(boolean lit) {
        Drawing d = new Drawing(17, 11, 8, 5);
        for (int y = 0; y < 11; y++) {
            for (int x = 0; x < 17; x++) {
                float away = (float) Math.hypot((x - 8f) / 8.4f, (y - 5f) / 5.4f);
                if (away <= 1f) {
                    d.set(x, y, away > 0.78f ? y < 5 ? 0xB0A79BFF : 0x6B625CFF
                            : away > 0.55f ? y < 5 ? 0x3A302EFF : 0x5A4C47FF
                            : lit ? away < 0.28f ? 0xFFE08AFF : 0xF27A26FF : 0x261F20FF);
                }
            }
        }
        return d;
    }

    private static Drawing oval(int width, int height, int light, int dark) {
        Drawing d = new Drawing(width, height, width / 2, height / 2);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                float dx = (x + 0.5f) / width * 2f - 1f;
                float dy = (y + 0.5f) / height * 2f - 1f;
                if (dx * dx + dy * dy <= 1f) {
                    d.set(x, y, dx * 0.5f + dy * 0.8f > 0.25f ? dark : light);
                }
            }
        }
        return d;
    }

    @Override
    public void dispose() {
        sheet.dispose();
    }
}
