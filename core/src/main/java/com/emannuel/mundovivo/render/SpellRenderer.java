package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.render.SpellSprites.Sign;
import com.emannuel.mundovivo.sim.Forces;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.Spells;
import com.emannuel.mundovivo.sim.Summons;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;

/**
 * O que se vê dos poderes: a marca que fica no chão, o que cada bênção e
 * maldição faz no ar enquanto dura, o estouro de quando são soltas, os
 * invocados e o tremor da tela. Nada se cria por quadro.
 */
public final class SpellRenderer {

    private static final int SIGNS = 512;
    private static final float FLY = 16f;
    private static final float HOP_SECONDS = 0.32f;

    private final Simulation simulation;
    private final Spells spells;
    private final Summons summons;
    private final SpellSprites sprites;
    private final Particles particles;
    private final GroundMarks marks;
    private final float worldPixelHeight;
    private final Color tint = new Color();

    private final Sheet.Piece[] signPieces = new Sheet.Piece[SIGNS];
    private final float[] signX = new float[SIGNS];
    private final float[] signY = new float[SIGNS];
    private final float[] signSpeedX = new float[SIGNS];
    private final float[] signSpeedY = new float[SIGNS];
    private final float[] signAge = new float[SIGNS];
    private final float[] signLife = new float[SIGNS];
    private int nextSign;

    private final float[] lastAct = new float[Summons.CAPACITY];
    private final float[] hop = new float[Summons.CAPACITY];
    private Summons.Kind acted;
    private float every;
    private float clock;
    private float shakeLeft;
    private float shakeAll;
    private float shakeForce;

    public SpellRenderer(Simulation simulation, Icons icons, EffectRenderer effects, GroundMarks marks, float worldPixelHeight) {
        this.simulation = simulation;
        this.spells = simulation.spells();
        this.summons = simulation.summons();
        this.sprites = icons.spells();
        this.particles = effects.particles();
        this.marks = marks;
        this.worldPixelHeight = worldPixelHeight;
        java.util.Arrays.fill(lastAct, 100f);
    }

    private float px(float tileX) {
        return tileX * TileMapping.TILE_SIZE;
    }

    private float py(float tileY) {
        return worldPixelHeight - tileY * TileMapping.TILE_SIZE;
    }

    // ------------------------------------------------------------- o tremor

    /** A tela treme tanto quanto a força do poder: de quase nada (0,3) a um bom tranco (3). */
    public void shake(float force) {
        if (force * 0.25f >= shakeForce * shakeLeft / Math.max(0.01f, shakeAll)) {
            shakeForce = Math.min(3.5f, force);
            shakeAll = 0.18f + 0.12f * shakeForce;
            shakeLeft = shakeAll;
        }
    }

    /** O desvio da câmera agora, em unidades de mundo. */
    public float tremor(float delta) {
        if (shakeLeft <= 0f) {
            return 0f;
        }
        shakeLeft -= delta;
        clock += delta;
        return (float) Math.sin(clock * 70f) * shakeForce * Math.max(0f, shakeLeft / shakeAll);
    }

    // -------------------------------------------------------------- o chão

    /** As marcas: por baixo de gente, casa e bicho. */
    public void renderGround(SpriteBatch batch, View view) {
        float now = simulation.elapsedSeconds();
        for (int i = 0; i < GroundMarks.MOST; i++) {
            float strength = marks.strength(i, now);
            if (strength <= 0f) {
                continue;
            }
            float x = px(marks.xAt(i));
            float y = py(marks.yAt(i));
            int scale = marks.scaleAt(i);
            if (!view.shows(x, y, GroundMarks.ART_WIDTH * scale)) {
                continue;
            }
            Color.rgba8888ToColor(tint, marks.tintAt(i));
            tint.a *= 0.9f * strength;
            batch.setColor(tint);
            sprites.mark(marks.markAt(i)).draw(batch, x, y, scale);
        }
        batch.setColor(Color.WHITE);
    }

    // ------------------------------------------------------------ os sinais

    private void sign(Sign sign, float x, float y, float speedX, float speedY, float seconds) {
        int i = nextSign;
        nextSign = (nextSign + 1) % SIGNS;
        signPieces[i] = sprites.sign(sign);
        signX[i] = x;
        signY[i] = y;
        signSpeedX[i] = speedX;
        signSpeedY[i] = speedY;
        signAge[i] = 0f;
        signLife[i] = seconds;
    }

    private void renderSigns(SpriteBatch batch, View view, float scale, float delta) {
        for (int i = 0; i < SIGNS; i++) {
            if (signLife[i] <= 0f) {
                continue;
            }
            signAge[i] += delta;
            if (signAge[i] >= signLife[i]) {
                signLife[i] = 0f;
                continue;
            }
            signX[i] += signSpeedX[i] * delta;
            signY[i] += signSpeedY[i] * delta;
            if (view.shows(signX[i], signY[i], 16f)) {
                batch.setColor(1f, 1f, 1f, Math.min(1f, 3f * (1f - signAge[i] / signLife[i])));
                signPieces[i].draw(batch, (float) Math.floor(signX[i]), (float) Math.floor(signY[i]), scale);
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** Um punhado de sinais que salta de um ponto e se espalha. */
    private void burst(Sign sign, float x, float y, int count, float reach, float up) {
        for (int i = 0; i < count; i++) {
            double angle = particles.any() * Math.PI * 2d;
            float out = reach * (0.2f + 0.8f * particles.any());
            sign(sign, x + (float) Math.cos(angle) * out * 0.5f, y + (float) Math.sin(angle) * out * 0.5f,
                    (float) Math.cos(angle) * out * 0.6f, up * (0.5f + particles.any()), 0.9f + particles.any() * 0.8f);
        }
    }

    // ------------------------------------------------------- soltar um poder

    /** Faíscas de duas cores que saltam de um tile: para os poderes antigos. */
    public void sparks(int first, int second, int tileX, int tileY, float height, int count, float speed, float seconds) {
        particles.burst(first, second, px(tileX + 0.5f), py(tileY + 0.5f), height, count, speed, seconds);
    }

    /** O estouro de quando o jogador solta: marca no chão, sinais e pó. */
    public void cast(Spells.Kind kind, int tileX, int tileY) {
        float now = simulation.elapsedSeconds();
        float x = px(tileX + 0.5f);
        float y = py(tileY + 0.5f);
        float reach = kind.reach * TileMapping.TILE_SIZE;
        float stay = kind.seconds + 50f;
        switch (kind) {
            case FARTURA:
                marks.add(GroundMarks.Mark.BLESSING, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                burst(Sign.GRAIN, x, y, 60, reach, 26f);
                particles.burst(Palette.FIRE_2, Palette.FIRE_3, x, y, 4f, 60, 70f, 1.2f);
                break;
            case BERCO:
                marks.add(GroundMarks.Mark.BLESSING, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                burst(Sign.HEART, x, y, 18, reach, 22f);
                particles.burst(Palette.PINK, Palette.WHITE, x, y, 4f, 40, 50f, 1.2f);
                break;
            case ESCUDO:
                marks.add(GroundMarks.Mark.BLESSING, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                particles.burst(Palette.SEA_4, Palette.FIRE_3, x, y, 4f, 80, 90f, 1f);
                break;
            case PRIMAVERA:
                marks.add(GroundMarks.Mark.LIFE, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                marks.add(GroundMarks.Mark.BLESSING, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                burst(Sign.PETAL, x, y, 70, reach, 18f);
                particles.burst(Palette.LEAF_4, Palette.PINK, x, y, 4f, 70, 80f, 1.4f);
                break;
            case VIGOR:
                marks.add(GroundMarks.Mark.BLESSING, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                burst(Sign.ARROW, x, y, 16, reach, 30f);
                particles.burst(Palette.LEAF_4, Palette.FIRE_3, x, y, 4f, 50, 70f, 1f);
                break;
            case MUTIRAO:
                marks.add(GroundMarks.Mark.BLESSING, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                particles.burst(Palette.EARTH_3, Palette.SAND_2, x, y, 2f, 90, 80f, 1.1f);
                particles.burst(Palette.FIRE_3, Palette.WHITE, x, y, 10f, 30, 60f, 0.8f);
                break;
            case PESTE:
                marks.add(GroundMarks.Mark.CURSE, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                burst(Sign.BUBBLE, x, y, 24, reach, 14f);
                particles.burst(Palette.PURPLE_3, Palette.LEAF_3, x, y, 4f, 60, 50f, 1.4f);
                break;
            case SECA:
                marks.add(GroundMarks.Mark.CRACK, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                marks.add(GroundMarks.Mark.CURSE, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                particles.burst(Palette.SAND_1, Palette.FIRE_1, x, y, 2f, 110, 90f, 1.5f);
                break;
            case GAFANHOTOS:
                marks.add(GroundMarks.Mark.CURSE, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                particles.burst(Palette.LEAF_1, Palette.INK, x, y, 10f, 80, 60f, 1.2f);
                break;
            case SONO:
                marks.add(GroundMarks.Mark.CURSE, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                burst(Sign.Z, x, y, 14, reach, 16f);
                particles.burst(Palette.PURPLE_2, Palette.SEA_4, x, y, 6f, 50, 50f, 1.4f);
                break;
            case NEVASCA:
                marks.add(GroundMarks.Mark.ICE, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                burst(Sign.FLAKE, x, y, 50, reach, -10f);
                particles.burst(Palette.WHITE, Palette.SEA_4, x, y, 10f, 90, 90f, 1.4f);
                break;
            default: // granizo
                marks.add(GroundMarks.Mark.ICE, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                marks.add(GroundMarks.Mark.CURSE, tileX + 0.5f, tileY + 0.5f, kind.reach, now, stay, 0xFFFFFFFF);
                particles.burst(Palette.WHITE, Palette.GREY_3, x, y, 20f, 70, 70f, 1f);
                break;
        }
        shake(kind.seconds > 0f || kind == Spells.Kind.SECA ? 1.2f : 0.7f);
    }

    /** Uma mistura aconteceu: o estouro dela, maior que o de um poder só. */
    public void mix(Spells.Mix mix, int tile) {
        int width = simulation.world().width();
        float tx = tile % width + 0.5f;
        float ty = tile / width + 0.5f;
        float x = px(tx);
        float y = py(ty);
        float now = simulation.elapsedSeconds();
        switch (mix) {
            case NEVOA:
                particles.burst(Palette.WHITE, Palette.GREY_3, x, y, 6f, 160, 120f, 2f);
                marks.add(GroundMarks.Mark.PUDDLE, tx, ty, 5, now, 90f, 0xFFFFFFFF);
                break;
            case MINERIO:
                particles.burst(Palette.FIRE_3, Palette.SEA_4, x, y, 6f, 120, 110f, 1.3f);
                marks.add(GroundMarks.Mark.SCORCH, tx, ty, 2, now, 120f, 0xFFFFFFFF);
                break;
            case TROMBA:
                burst(Sign.FISH, x, y, 60, 9f * TileMapping.TILE_SIZE, -30f);
                particles.burst(Palette.SEA_3, Palette.SEA_4, x, y, 30f, 200, 150f, 1.8f);
                marks.add(GroundMarks.Mark.PUDDLE, tx, ty, 7, now, 100f, 0xFFFFFFFF);
                break;
            case REDEMOINHO:
                particles.burst(Palette.FIRE_1, Palette.FIRE_3, x, y, 20f, 200, 140f, 1.6f);
                marks.add(GroundMarks.Mark.SCORCH, tx, ty, 4, now, 140f, 0xFFFFFFFF);
                break;
            case ONDA:
                particles.burst(Palette.SEA_4, Palette.WHITE, x, y, 10f, 260, 190f, 2f);
                marks.add(GroundMarks.Mark.PUDDLE, tx, ty, 9, now, 80f, 0xFFFFFFFF);
                break;
            case PONTE_DE_GELO:
                burst(Sign.FLAKE, x, y, 60, 7f * TileMapping.TILE_SIZE, 6f);
                particles.burst(Palette.WHITE, Palette.SEA_4, x, y, 6f, 160, 120f, 1.6f);
                break;
            case IMUNIDADE:
                burst(Sign.HEART, x, y, 30, 5f * TileMapping.TILE_SIZE, 24f);
                particles.burst(Palette.LEAF_4, Palette.WHITE, x, y, 6f, 140, 110f, 1.6f);
                marks.add(GroundMarks.Mark.BLESSING, tx, ty, 4, now, Spells.IMMUNE_SECONDS, 0xA7D94AFF);
                break;
            case ASSADO:
                burst(Sign.GRAIN, x, y, 70, 5f * TileMapping.TILE_SIZE, 20f);
                particles.burst(Palette.FIRE_1, Palette.EARTH_2, x, y, 10f, 160, 110f, 1.4f);
                marks.add(GroundMarks.Mark.SCORCH, tx, ty, 3, now, 120f, 0xFFFFFFFF);
                break;
            case PEDREIRA:
                particles.burst(Palette.GREY_2, Palette.GREY_3, x, y, 10f, 200, 140f, 1.5f);
                particles.burst(Palette.FIRE_3, Palette.WHITE, x, y, 16f, 60, 120f, 0.9f);
                marks.add(GroundMarks.Mark.CRACK, tx, ty, 3, now, 150f, 0xFFFFFFFF);
                break;
            default: // bosque
                burst(Sign.PETAL, x, y, 90, 7f * TileMapping.TILE_SIZE, 20f);
                particles.burst(Palette.LEAF_4, Palette.PINK, x, y, 6f, 200, 130f, 1.8f);
                marks.add(GroundMarks.Mark.LIFE, tx, ty, 6, now, 120f, 0xFFFFFFFF);
                break;
        }
        shake(2.4f);
    }

    /** O invocado chega: a marca dele e um clarão. */
    public void call(Summons.Kind kind, int tileX, int tileY) {
        marks.add(GroundMarks.Mark.SUMMON, tileX + 0.5f, tileY + 0.5f, 3, simulation.elapsedSeconds(), kind.seconds, 0xFFFFFFFF);
        particles.burst(Palette.SEA_4, Palette.WHITE, px(tileX + 0.5f), py(tileY + 0.5f), 8f, 110, 100f, 1.2f);
        shake(1.5f);
    }

    /** Quem agiu à vista desde a última pergunta, para o som; ou nulo. */
    public Summons.Kind takeAct() {
        Summons.Kind kind = acted;
        acted = null;
        return kind;
    }

    /** O invocado tocado dá um pulo. */
    public void poke(int slot) {
        hop[slot] = HOP_SECONDS;
    }

    // -------------------------------------------------------------- no ar

    /** O que dura no lugar, os invocados e os sinais: por cima de gente e casa. */
    public void render(SpriteBatch batch, View view, float minScale, float delta) {
        float scale = Math.max(1f, minScale * CreatureRenderer.FAR_SCALE);
        float now = simulation.elapsedSeconds();
        every += delta;
        boolean beat = every >= 0.08f;
        if (beat) {
            every = 0f;
        }
        for (int slot = 0; slot < Spells.CAPACITY; slot++) {
            if (!spells.isActive(slot)) {
                continue;
            }
            float x = px(spells.xOf(slot));
            float y = py(spells.yOf(slot));
            float reach = (Spells.reachOf(spells.kindOf(slot)) + 0.5f) * TileMapping.TILE_SIZE;
            if (view.shows(x, y, reach + 40f)) {
                zone(batch, slot, x, y, reach, now, beat, scale);
            }
        }
        // O tornado que pegou fogo: as labaredas sobem em volta dele.
        Forces forces = simulation.forces();
        for (int slot = 0; beat && slot < Forces.CAPACITY; slot++) {
            if (forces.isActive(slot) && forces.kindOf(slot) == Forces.Kind.TORNADO && spells.whirls(slot)) {
                float x = px(forces.xOf(slot));
                float y = py(forces.yOf(slot));
                for (int i = 0; i < 7; i++) {
                    double angle = particles.any() * Math.PI * 2d;
                    float high = particles.any() * 44f;
                    float out = 4f + high * 0.3f;
                    particles.add(particles.any() < 0.3f ? Palette.FIRE_3 : particles.any() < 0.5f ? Palette.FIRE_1 : Palette.RED_3,
                            x + (float) Math.cos(angle) * out, y + (float) Math.sin(angle) * out * 0.4f, high,
                            (float) -Math.sin(angle) * 40f, (float) Math.cos(angle) * 16f, 30f, 0f, particles.any() < 0.4f ? 2f : 1f, 0.6f);
                }
            }
        }
        for (int slot = 0; slot < Summons.CAPACITY; slot++) {
            if (summons.isActive(slot)) {
                summoned(batch, view, slot, now, scale, beat, delta);
            } else {
                lastAct[slot] = 100f;
            }
        }
        renderSigns(batch, view, scale, delta);
        batch.setColor(Color.WHITE);
    }

    private float inX(float x, float reach) {
        return x + particles.around() * reach * 0.75f;
    }

    private void zone(SpriteBatch batch, int slot, float x, float y, float reach, float now, boolean beat, float scale) {
        int kind = spells.kindOf(slot);
        float fade = Math.min(1f, Math.min(spells.ageOf(slot) * 2f, spells.secondsLeft(slot) * 0.5f));
        if (kind == Spells.FOG) {
            batch.setColor(1f, 1f, 1f, 0.6f * fade);
            for (int i = 0; i < 11; i++) {
                float a = i * 2.4f;
                float out = reach * (0.1f + 0.8f * ((i * 0.618034f) % 1f));
                float drift = (float) Math.sin(now * 0.3f + i) * 8f;
                sprites.fog().draw(batch, (float) Math.floor(x + Math.cos(a) * out + drift),
                        (float) Math.floor(y + Math.sin(a) * out * 0.8f + 6f), 2f);
            }
            batch.setColor(Color.WHITE);
            return;
        }
        if (kind == Spells.IMMUNE) {
            if (beat && particles.any() < 0.15f) {
                sign(Sign.HEART, inX(x, reach), inX(y, reach), 0f, 10f, 1.4f);
            }
            return;
        }
        switch (Spells.Kind.VALUES[kind]) {
            case ESCUDO:
                // A redoma, do tamanho do chão que guarda, e o brilho que sobe da beira.
                batch.setColor(1f, 1f, 1f, (0.78f + 0.12f * (float) Math.sin(now * 3f)) * fade);
                sprites.dome().draw(batch, (float) Math.floor(x), (float) Math.floor(y), 2f);
                batch.setColor(Color.WHITE);
                if (beat) {
                    double angle = particles.any() * Math.PI * 2d;
                    particles.add(particles.any() < 0.5f ? Palette.FIRE_3 : Palette.SEA_4, x + (float) Math.cos(angle) * reach,
                            y + (float) Math.sin(angle) * reach * 0.3f, 0f, 0f, 0f, 26f, -6f, 1f, 1.1f);
                }
                break;
            case VIGOR:
                if (beat && particles.any() < 0.5f) {
                    sign(Sign.ARROW, inX(x, reach), inX(y, reach), 0f, 26f, 0.9f);
                }
                break;
            case PESTE:
                if (beat) {
                    particles.add(particles.any() < 0.5f ? Palette.PURPLE_2 : Palette.LEAF_3, inX(x, reach), inX(y, reach),
                            1f, particles.around() * 3f, 0f, 9f, -3f, 2f, 1.6f);
                    if (particles.any() < 0.3f) {
                        sign(Sign.BUBBLE, inX(x, reach), inX(y, reach), 0f, 9f, 1.5f);
                    }
                }
                break;
            case SECA:
                if (beat) {
                    for (int i = 0; i < 2; i++) {
                        particles.add(particles.any() < 0.5f ? Palette.SAND_1 : Palette.FIRE_1, inX(x, reach), inX(y, reach),
                                0f, 8f, 0f, 16f, -4f, 1f, 1.2f);
                    }
                }
                break;
            case GAFANHOTOS:
                batch.setColor(0.16f, 0.22f, 0.10f, fade);
                for (int i = 0; i < 70; i++) {
                    float a = i * 2.399f + now * (1.5f + (i % 5) * 0.5f) * (i % 2 == 0 ? 1f : -1f);
                    float out = reach * (0.1f + 0.9f * ((i * 0.618034f) % 1f));
                    float high = 3f + (i % 7) * 2f + (float) Math.sin(now * 9f + i) * 2f;
                    sprites.sign(Sign.LOCUST).draw(batch, (float) Math.floor(x + Math.cos(a) * out),
                            (float) Math.floor(y + Math.sin(a) * out * 0.8f + high), 1f);
                }
                batch.setColor(Color.WHITE);
                break;
            case SONO:
                if (beat) {
                    sleepers(x, y, reach);
                }
                break;
            case NEVASCA:
                if (beat) {
                    for (int i = 0; i < 8; i++) {
                        particles.add(particles.any() < 0.7f ? Palette.WHITE : Palette.SEA_4, inX(x, reach) + 24f, inX(y, reach),
                                40f + particles.any() * 20f, -34f, 0f, -44f, 0f, particles.any() < 0.3f ? 2f : 1f, 1.3f);
                    }
                    if (particles.any() < 0.4f) {
                        sign(Sign.FLAKE, inX(x, reach) + 20f, inX(y, reach) + 40f, -30f, -34f, 1.2f);
                    }
                }
                break;
            case GRANIZO:
                batch.setColor(1f, 1f, 1f, 0.92f * fade);
                for (int i = 0; i < 3; i++) {
                    float sway = (float) Math.sin(now * 0.8f + i * 2f) * 3f;
                    sprites.storm().draw(batch, (float) Math.floor(x + (i - 1) * reach * 0.8f + sway),
                            (float) Math.floor(y + reach + 14f + (i == 1 ? 7f : 0f)), 1f);
                }
                batch.setColor(Color.WHITE);
                if (beat) {
                    for (int i = 0; i < 6; i++) {
                        particles.add(Palette.WHITE, inX(x, reach), inX(y, reach), 46f, 0f, 0f, -150f, 60f, 2f, 0.55f);
                    }
                    sign(Sign.STONE, inX(x, reach), inX(y, reach), 0f, 0f, 0.8f);
                }
                break;
            default: // os que agem de uma vez não ficam no ar
                break;
        }
    }

    /** Um Z sobe de cada um que o sono segura. */
    private void sleepers(float x, float y, float reach) {
        CreaturePool people = simulation.creatures();
        for (int i = 0; i < people.activeCount(); i++) {
            Creature c = people.activeAt(i);
            float cx = px(c.x);
            float cy = py(c.y);
            if ((cx - x) * (cx - x) + (cy - y) * (cy - y) <= reach * reach && particles.any() < 0.06f) {
                sign(Sign.Z, cx + 4f, cy + 18f, 3f, 9f, 1.4f);
            }
        }
        if (particles.any() < 0.1f) {
            sign(Sign.Z, inX(x, reach), inX(y, reach), 3f, 9f, 1.4f);
        }
    }

    private void summoned(SpriteBatch batch, View view, int slot, float now, float scale, boolean beat, float delta) {
        Summons.Kind kind = summons.kindOf(slot);
        Figure figure = sprites.figure(kind);
        float x = px(summons.xOf(slot));
        float y = py(summons.yOf(slot));
        float since = summons.sinceAct(slot);
        boolean acted = since < lastAct[slot];
        lastAct[slot] = since;
        if (!view.shows(x, y, 90f * scale)) {
            return;
        }
        boolean left = summons.facesLeft(slot);
        float age = summons.ageOf(slot);
        float rest = summons.secondsLeft(slot);
        boolean coming = age < Summons.COME_SECONDS;
        boolean going = rest < Summons.COME_SECONDS;
        Figure.Gesture gesture = Figure.Gesture.STAND;
        float frame = (now + slot * 0.3f) / 0.5f;
        if (coming || going) {
            float part = coming ? age / Summons.COME_SECONDS : rest / Summons.COME_SECONDS;
            if (kind != Summons.Kind.BALEIAO) {
                gesture = part < 0.66f ? Figure.Gesture.DIE : Figure.Gesture.STAND;
                frame = part < 0.33f ? 1f : 0f;
            }
            if (beat) {
                particles.add(Palette.SEA_4, x + particles.around() * 8f, y, particles.any() * 20f, 0f, 0f, 26f, -8f, 1f, 0.7f);
                particles.add(Palette.WHITE, x + particles.around() * 8f, y, particles.any() * 20f, 0f, 0f, 20f, -8f, 1f, 0.6f);
            }
        } else if (since < Summons.ACT_SECONDS && kind != Summons.Kind.VAGALUMES) {
            gesture = Figure.Gesture.ACT;
            frame = Math.min(2f, since / (Summons.ACT_SECONDS / 3f));
        } else if (summons.isMoving(slot) || kind.flies) {
            gesture = Figure.Gesture.WALK;
            frame = now / (kind == Summons.Kind.ABELHAO ? 0.07f : 0.16f) + slot;
        }
        float lift = kind.flies ? FLY + (kind == Summons.Kind.AGUACEIRA ? 10f : 0f) + Math.round(2f * (float) Math.sin(now * 2f + slot)) : 0f;
        if (hop[slot] > 0f) {
            hop[slot] -= delta;
            lift += 6f * (float) Math.sin(Math.PI * Math.max(0f, hop[slot]) / HOP_SECONDS);
        }
        if (kind == Summons.Kind.BALEIAO) {
            float part = coming ? age / Summons.COME_SECONDS : going ? rest / Summons.COME_SECONDS : 1f;
            int sunk = Math.round((1f - part) * figure.tall);
            figure.drawSunk(batch, gesture, (int) frame, x, y, scale, left, Color.WHITE, sunk);
        } else {
            batch.setColor(0f, 0f, 0f, 0.28f);
            figure.shadow().draw(batch, x, y, scale);
            figure.draw(batch, gesture, (int) frame, x, y + lift * scale, scale, left, Color.WHITE, Color.WHITE);
        }
        if (acted) {
            this.acted = kind;
            act(kind, x, y, left);
        }
        if (!beat) {
            return;
        }
        switch (kind) {
            case AGUACEIRA:
                for (int i = 0; i < 3; i++) {
                    particles.add(particles.any() < 0.5f ? Palette.SEA_3 : Palette.SEA_4, x + particles.around() * 16f,
                            y + particles.around() * 6f, lift * scale, 0f, 0f, -60f, 40f, 1f, 0.5f);
                }
                break;
            case VAGALUMES:
                particles.add(Palette.FIRE_3, x + particles.around() * 12f, y + particles.around() * 6f, lift * scale + particles.any() * 8f,
                        particles.around() * 6f, 0f, 4f, 0f, 1f, 0.7f);
                break;
            case ABELHAO:
                if (particles.any() < 0.6f) {
                    particles.add(particles.any() < 0.5f ? Palette.FIRE_3 : Palette.PINK, x + particles.around() * 6f, y,
                            lift * scale, particles.around() * 8f, 0f, -14f, 20f, 1f, 0.9f);
                }
                break;
            default:
                break;
        }
    }

    /** O gesto de cada um, na hora em que ele age. */
    private void act(Summons.Kind kind, float x, float y, boolean left) {
        float ahead = left ? -12f : 12f;
        switch (kind) {
            case SENTINELA:
                particles.burst(Palette.FIRE_3, Palette.WHITE, x + ahead, y + 8f, 8f, 26, 70f, 0.6f);
                shake(0.8f);
                break;
            case OBREIRO:
                particles.burst(Palette.EARTH_3, Palette.SAND_2, x + ahead, y, 4f, 22, 50f, 0.7f);
                shake(0.4f);
                break;
            case BALEIAO:
                particles.burst(Palette.SEA_4, Palette.WHITE, x, y + 14f, 16f, 40, 50f, 1f);
                break;
            case VAGALUMES:
                sign(Sign.HEART, x, y + 14f, 0f, 12f, 1f);
                break;
            case ABELHAO:
                sign(Sign.PETAL, x + particles.around() * 8f, y, 0f, 6f, 1.2f);
                break;
            default:
                break;
        }
    }
}
