package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.Monsters;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;

/**
 * Desenha os monstros e as lendárias por cima do mapa: o gesto de cada um,
 * a entrada das lendárias (o céu muda de cor e a tela treme), o que eles
 * soltam (brasa, neve, pétala, terra) e o corpo que fica.
 */
public final class MonsterRenderer {

    /** A que altura a dragoa voa, em pixels do desenho. */
    private static final int FLIGHT = 26;
    private static final float STILL_SECONDS = 0.25f;
    private static final float STRIDE_TILES = 0.42f;

    private static final Color EMBER_SKY = new Color(0.55f, 0.10f, 0.05f, 1f);
    private static final Color TIDE_SKY = new Color(0.10f, 0.30f, 0.55f, 1f);
    private static final Color BLOOM_SKY = new Color(1f, 0.92f, 0.55f, 1f);

    private final Simulation simulation;
    private final Monsters monsters;
    private final CreaturePool pool;
    private final MonsterSprites sprites;
    private final Particles particles;
    private final Corpses corpses = new Corpses();
    private final float worldPixelHeight;

    private final long[] seenId = new long[Monsters.CAPACITY];
    private final float[] lastX = new float[Monsters.CAPACITY];
    private final float[] lastY = new float[Monsters.CAPACITY];
    private final float[] walked = new float[Monsters.CAPACITY];
    private final float[] movedAt = new float[Monsters.CAPACITY];
    private final float[] lastAct = new float[Monsters.CAPACITY];
    private final boolean[] facesLeft = new boolean[Monsters.CAPACITY];
    private final Figure[] lastFigure = new Figure[Monsters.CAPACITY];
    private final Monsters.Kind[] lastKind = new Monsters.Kind[Monsters.CAPACITY];
    private final int[] lastMode = new int[Monsters.CAPACITY];
    private final int[] lastSize = new int[Monsters.CAPACITY];
    private final Color tint = new Color();

    private long poked = -1L;
    private long pokedAt;
    private float sparkle;
    /** O que houve neste quadro, para quem toca o som: chegou alguém, alguém bateu, alguém caiu. */
    private Monsters.Kind arrived;
    private Monsters.Kind struck;
    private Monsters.Kind fell;
    private int seenArrivals;

    public MonsterRenderer(Simulation simulation, Icons icons, EffectRenderer effects, float worldPixelHeight) {
        this.simulation = simulation;
        this.monsters = simulation.monsters();
        this.pool = monsters.pool();
        this.sprites = icons.monsters();
        this.particles = effects.particles();
        this.worldPixelHeight = worldPixelHeight;
        this.seenArrivals = monsters.arrivals();
        java.util.Arrays.fill(seenId, -1L);
    }

    /** O dedo tocou neste: ele pula. */
    public void poke(Creature c) {
        poked = c.id;
        pokedAt = System.nanoTime();
    }

    /** Quem chegou desde o último quadro, ou nulo. Perguntar apaga. */
    public Monsters.Kind takeArrival() {
        Monsters.Kind kind = arrived;
        arrived = null;
        return kind;
    }

    /** Quem bateu, soprou ou saiu do chão à vista, desde o último quadro. Perguntar apaga. */
    public Monsters.Kind takeStrike() {
        Monsters.Kind kind = struck;
        struck = null;
        return kind;
    }

    /** Quem caiu à vista desde o último quadro. Perguntar apaga. */
    public Monsters.Kind takeFall() {
        Monsters.Kind kind = fell;
        fell = null;
        return kind;
    }

    /** Quanto a tela treme agora, em unidades de mundo: a lendária chegando, o trolho batendo, o minhocão saindo. */
    public float tremor(View view) {
        float most = 0f;
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            Monsters.Kind kind = monsters.kindOf(c);
            float x = c.x * TileMapping.TILE_SIZE;
            float y = worldPixelHeight - c.y * TileMapping.TILE_SIZE;
            if (!view.shows(x, y, 80f)) {
                continue;
            }
            float since = monsters.sinceAct(c);
            if (kind.isLegend() && monsters.modeOf(c) == Monsters.ARRIVING) {
                most = Math.max(most, 2.5f * Math.max(0f, 1f - monsters.inMode(c) / Monsters.ENTRANCE_SECONDS));
            } else if ((kind == Monsters.Kind.TROLHO || kind == Monsters.Kind.MINHOCAO || kind == Monsters.Kind.CINZARRA)
                    && since < 0.4f) {
                most = Math.max(most, (kind == Monsters.Kind.CINZARRA ? 1f : 1.6f) * (1f - since / 0.4f));
            }
        }
        return most == 0f ? 0f : most * (float) Math.sin(System.nanoTime() / 1e9 * 70.0);
    }

    public void render(SpriteBatch batch, View view, float minScale, float delta) {
        float now = simulation.elapsedSeconds();
        float scale = Math.max(1f, minScale * CreatureRenderer.FAR_SCALE);
        if (monsters.arrivals() != seenArrivals) {
            seenArrivals = monsters.arrivals();
            int slot = monsters.lastArrival();
            if (pool.isAlive(slot)) {
                arrived = monsters.kindOf(pool.bySlot(slot));
            }
        }
        for (int slot = 0; slot < Monsters.CAPACITY; slot++) {
            if (seenId[slot] >= 0 && (!pool.isAlive(slot) || pool.bySlot(slot).id != seenId[slot])) {
                bury(slot, view, now);
                seenId[slot] = -1L;
            }
        }
        corpses.render(batch, view, now, scale);
        sparkle += delta;
        boolean sparks = sparkle >= 0.07f;
        if (sparks) {
            sparkle = 0f;
        }
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            observe(c, now);
            if (!monsters.isHushed(c)) {
                draw(batch, view, c, now, scale, sparks);
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** O céu da lendária: tinge a tela enquanto ela chega, e um resto fica enquanto ela está. */
    public void renderSky(SpriteBatch batch, View view) {
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            Monsters.Kind kind = monsters.kindOf(c);
            if (!kind.isLegend()) {
                continue;
            }
            int mode = monsters.modeOf(c);
            float in = monsters.inMode(c);
            float strength = mode == Monsters.ARRIVING
                    ? in < Monsters.ENTRANCE_SECONDS ? 0.34f * pulse(in / Monsters.ENTRANCE_SECONDS)
                    : Math.max(0.12f, 0.34f - (in - Monsters.ENTRANCE_SECONDS) * 0.08f)
                    : mode == Monsters.LEAVING ? 0.10f * Math.max(0f, 1f - in / Monsters.ENTRANCE_SECONDS)
                    : 0.10f;
            Color sky = kind == Monsters.Kind.CINZARRA ? EMBER_SKY : kind == Monsters.Kind.MAREGAO ? TIDE_SKY : BLOOM_SKY;
            strength *= 0.5f * nearness(view, c);
            if (strength < 0.004f) {
                continue;
            }
            tint.set(sky.r, sky.g, sky.b, strength);
            batch.setColor(tint);
            batch.draw(sprites.white().region(), view.left(), view.bottom(), view.right() - view.left(), view.top() - view.bottom());
        }
        batch.setColor(Color.WHITE);
    }

    /** O céu dela é dela: cheio quando está na tela, e nada a dez tiles da beira. De longe, a tela amarelava sem motivo à vista. */
    private float nearness(View view, Creature c) {
        float x = c.x * TileMapping.TILE_SIZE;
        float y = worldPixelHeight - c.y * TileMapping.TILE_SIZE;
        float off = Math.max(Math.max(view.left() - x, x - view.right()), Math.max(view.bottom() - y, y - view.top()));
        return Math.max(0f, Math.min(1f, 1f - off / (10f * TileMapping.TILE_SIZE)));
    }

    /** Sobe depressa e fica. */
    private static float pulse(float t) {
        return Math.min(1f, t * 3f);
    }

    private void observe(Creature c, float now) {
        int slot = c.slot();
        if (seenId[slot] != c.id) {
            seenId[slot] = c.id;
            walked[slot] = 0f;
            movedAt[slot] = -1000f;
            facesLeft[slot] = (c.id & 1L) == 0L;
            lastAct[slot] = Float.MAX_VALUE;
        } else {
            float dx = c.x - lastX[slot];
            float dy = c.y - lastY[slot];
            if (dx != 0f || dy != 0f) {
                walked[slot] += (float) Math.sqrt(dx * dx + dy * dy);
                movedAt[slot] = now;
            }
            if (Math.abs(dx) > Math.abs(dy) * 0.2f) {
                facesLeft[slot] = dx < 0f;
            }
        }
        lastX[slot] = c.x;
        lastY[slot] = c.y;
        lastKind[slot] = monsters.kindOf(c);
        lastMode[slot] = monsters.modeOf(c);
        lastSize[slot] = monsters.sizeOf(c);
        lastFigure[slot] = sprites.figure(lastKind[slot], lastSize[slot], lastMode[slot] == Monsters.HIDDEN);
    }

    /** O que fica de quem sumiu: corpo, poça ou só espuma. Quem foi embora vivo não deixa nada. */
    private void bury(int slot, View view, float now) {
        float x = lastX[slot] * TileMapping.TILE_SIZE;
        float y = worldPixelHeight - lastY[slot] * TileMapping.TILE_SIZE;
        Monsters.Kind kind = lastKind[slot];
        if (lastMode[slot] == Monsters.LEAVING) {
            return; // foi embora vivo
        }
        if (view.shows(x, y, 60f)) {
            fell = kind;
        }
        switch (kind) {
            case GOSMAO:
                particles.burst(Palette.PURPLE_3, Palette.PINK, x, y, 4f, 26, 34f, 0.9f);
                if (lastSize[slot] > 1) {
                    return;
                }
                break;
            case BRASIDO:
                particles.burst(Palette.GREY_2, Palette.GREY_3, x, y, 8f, 30, 30f, 1.2f);
                return; // ficou a pedra, no chão
            case MAREGAO:
                particles.burst(Palette.SEA_4, Palette.WHITE, x, y, 6f, 50, 60f, 1.2f);
                return;
            default:
                particles.burst(Palette.EARTH_3, Palette.SAND_1, x, y, 4f, 18, 26f, 0.8f);
                break;
        }
        corpses.add(false, lastFigure[slot], Color.WHITE, x, y, facesLeft[slot], now, null, null);
    }

    private void draw(SpriteBatch batch, View view, Creature c, float now, float scale, boolean sparks) {
        int slot = c.slot();
        Monsters.Kind kind = lastKind[slot];
        int mode = lastMode[slot];
        Figure figure = lastFigure[slot];
        float x = c.x * TileMapping.TILE_SIZE;
        float y = worldPixelHeight - c.y * TileMapping.TILE_SIZE;
        float since = monsters.sinceAct(c);
        boolean seen = view.shows(x, y, 120f * scale);
        if (since < lastAct[slot] && seen) {
            struck = kind;
            strike(kind, x, y, facesLeft[slot]);
        }
        lastAct[slot] = since;
        if (!seen) {
            return;
        }
        boolean moving = now - movedAt[slot] < STILL_SECONDS;
        boolean acts = since < Monsters.ACT_SECONDS;
        Figure.Gesture gesture = Figure.Gesture.STAND;
        float frame = (now + slot * 0.31f) / 0.6f;
        if (acts && kind != Monsters.Kind.GALHAFLOR) {
            gesture = Figure.Gesture.ACT;
            frame = Math.min(2f, since / (Monsters.ACT_SECONDS / 3f));
        }
        float lift = 0f;
        float alpha = 1f;
        int sunk = 0;
        boolean shadow = true;
        switch (kind) {
            case TROLHO:
                if (mode == Monsters.HIDDEN) {
                    gesture = Figure.Gesture.STAND;
                    frame = 0f;
                } else if (!acts && moving) {
                    gesture = Figure.Gesture.WALK;
                    frame = walked[slot] / STRIDE_TILES;
                }
                break;
            case MINHOCAO:
                shadow = false;
                if (mode == Monsters.HIDDEN) {
                    gesture = Figure.Gesture.WALK;
                    frame = walked[slot] / 0.3f;
                    if (sparks && moving) {
                        particles.add(Palette.EARTH_3, x + particles.around() * 8f, y, 2f, particles.around() * 6f, 0f, 14f, 60f, 1f, 0.5f);
                    }
                } else if (monsters.inMode(c) < 0.6f) {
                    gesture = Figure.Gesture.ACT;
                    frame = Math.min(2f, monsters.inMode(c) / 0.2f);
                }
                break;
            case GOSMAO:
                if (!acts && moving) {
                    gesture = Figure.Gesture.WALK;
                    frame = (now + slot * 0.2f) / 0.22f;
                }
                break;
            case CINZARRA:
                lift = FLIGHT + Math.round(3f * (float) Math.sin(now * 1.3f));
                if (!acts) {
                    gesture = Figure.Gesture.WALK;
                    frame = now / 0.16f;
                }
                if (sparks) {
                    particles.add(particles.any() < 0.5f ? Palette.GREY_2 : Palette.FIRE_1, x + particles.around() * 30f,
                            y + particles.around() * 8f, lift * 0.8f, particles.around() * 5f, 0f, -6f, 30f, 1f, 1.6f);
                }
                break;
            case MAREGAO:
                shadow = false;
                if (!acts) {
                    gesture = Figure.Gesture.WALK;
                    frame = now / 0.26f;
                }
                if (mode == Monsters.ARRIVING) {
                    sunk = Math.round(figure.tall * Math.max(0f, 1f - monsters.inMode(c) / Monsters.ENTRANCE_SECONDS));
                } else if (mode == Monsters.LEAVING) {
                    sunk = Math.round(figure.tall * Math.min(1f, monsters.inMode(c) / Monsters.ENTRANCE_SECONDS));
                }
                if (sparks && (mode != Monsters.ROAMING || moving)) {
                    particles.add(particles.any() < 0.5f ? Palette.WHITE : Palette.SEA_4, x + particles.around() * 44f, y, 1f,
                            particles.around() * 10f, 0f, 16f + (mode != Monsters.ROAMING ? 30f : 0f), 80f, 1f, 0.7f);
                }
                break;
            case GALHAFLOR:
                if (mode == Monsters.ARRIVING) {
                    alpha = Math.min(1f, monsters.inMode(c) / Monsters.ENTRANCE_SECONDS);
                } else if (mode == Monsters.LEAVING) {
                    alpha = Math.max(0f, 1f - monsters.inMode(c) / Monsters.ENTRANCE_SECONDS);
                }
                if (moving) {
                    gesture = Figure.Gesture.WALK;
                    frame = walked[slot] / 0.7f;
                } else if (since < 3f) {
                    gesture = Figure.Gesture.ACT;
                    frame = since / 0.5f;
                }
                if (sparks) {
                    particles.add(particles.any() < 0.5f ? Palette.PINK : particles.any() < 0.5f ? Palette.FIRE_3 : Palette.LEAF_4,
                            x + particles.around() * 40f, y + particles.around() * 14f, 4f + particles.any() * 50f,
                            particles.around() * 4f, 0f, -5f, 6f, 1f, 2.2f);
                }
                break;
            default: // brasido, geadão e raizudo: andam com as pernas
                if (!acts && moving) {
                    gesture = Figure.Gesture.WALK;
                    frame = walked[slot] / STRIDE_TILES;
                }
                if (sparks && kind == Monsters.Kind.BRASIDO) {
                    particles.add(particles.any() < 0.5f ? Palette.FIRE_2 : Palette.FIRE_1, x + particles.around() * 5f, y, 20f,
                            particles.around() * 4f, 0f, 22f, -8f, 1f, 0.7f);
                } else if (sparks && kind == Monsters.Kind.GEADAO) {
                    particles.add(particles.any() < 0.5f ? Palette.WHITE : Palette.SEA_4, x + particles.around() * 18f,
                            y + particles.around() * 6f, 26f * particles.any(), particles.around() * 5f, 0f, -4f, 10f, 1f, 1.4f);
                }
                break;
        }
        if (!kind.isLegend() && mode == Monsters.LEAVING) {
            // Cansou: afunda no chão, e a terra salta em volta.
            sunk = Math.round(figure.tall * Math.min(1f, monsters.inMode(c) / 2f));
            gesture = Figure.Gesture.STAND;
            shadow = false;
            if (sparks) {
                particles.add(Palette.EARTH_3, x + particles.around() * 10f, y, 1f, particles.around() * 8f, 0f, 18f, 70f, 1f, 0.5f);
            }
        }
        if (shadow) {
            tint.set(1f, 1f, 1f, alpha);
            batch.setColor(tint);
            figure.shadow().draw(batch, x, y, scale * (kind.isLegend() ? 2f : 1f));
        }
        float top = y + lift * scale;
        if (c.id == poked) {
            top += CreatureRenderer.hop(pokedAt) * scale;
        }
        if (sunk > 0) {
            figure.drawSunk(batch, gesture, (int) frame, x, top, scale, facesLeft[slot], Color.WHITE, sunk);
            return;
        }
        // Quem leva golpe pisca de branco para vermelho: a vida que falta aparece no corpo.
        float hurt = 1f - c.health;
        float night = 1f - simulation.climate().daylight(); // escurece com o chão: claro como gente, era uma lanterna no escuro
        tint.set(1f - 0.30f * night, (1f - 0.27f * night) * (1f - 0.35f * hurt), (1f - 0.14f * night) * (1f - 0.35f * hurt), alpha);
        figure.draw(batch, gesture, (int) frame, x, top, scale, facesLeft[slot], tint, Color.WHITE);
    }

    /** O que salta quando ele bate, sopra ou sai do chão. */
    private void strike(Monsters.Kind kind, float x, float y, boolean left) {
        float ahead = left ? -1f : 1f;
        switch (kind) {
            case TROLHO:
                particles.burst(Palette.GREY_3, Palette.EARTH_3, x + ahead * 12f, y, 2f, 22, 40f, 0.7f);
                break;
            case MINHOCAO:
                particles.burst(Palette.EARTH_3, Palette.EARTH_2, x, y, 2f, 40, 54f, 0.9f);
                break;
            case BRASIDO:
                particles.burst(Palette.FIRE_2, Palette.FIRE_1, x, y, 10f, 16, 30f, 0.6f);
                break;
            case GEADAO:
                for (int i = 0; i < 22; i++) {
                    particles.add(i % 2 == 0 ? Palette.WHITE : Palette.SEA_4, x + ahead * 12f, y, 16f, ahead * (20f + particles.any() * 40f),
                            particles.around() * 8f, particles.around() * 6f, 4f, particles.any() < 0.3f ? 2f : 1f, 0.9f);
                }
                break;
            case RAIZUDO:
                particles.burst(Palette.LEAF_3, Palette.LEAF_4, x + ahead * 14f, y, 14f, 18, 30f, 0.8f);
                break;
            case GOSMAO:
                particles.burst(Palette.PURPLE_3, Palette.PINK, x, y, 4f, 10, 22f, 0.5f);
                break;
            case CINZARRA:
                for (int i = 0; i < 60; i++) {
                    float far = 16f + particles.any() * 46f;
                    particles.add(i % 3 == 0 ? Palette.FIRE_3 : i % 3 == 1 ? Palette.FIRE_2 : Palette.FIRE_1, x + ahead * 30f, y - 8f,
                            FLIGHT * 0.8f, ahead * far, particles.around() * 8f, -18f - particles.any() * 14f, 20f,
                            particles.any() < 0.4f ? 2f : 1f, 0.9f);
                }
                break;
            case MAREGAO:
                particles.burst(Palette.SEA_4, Palette.WHITE, x + ahead * 30f, y, 4f, 34, 50f, 0.9f);
                break;
            default:
                break;
        }
    }
}
