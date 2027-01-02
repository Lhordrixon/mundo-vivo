package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.Fire;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * O tempo que faz: a neve e a cor das folhas por cima do mapa, as nuvens, a
 * chuva e a noite com as luzes acesas. Só lê o {@link Climate}.
 *
 * <p>O mapa fica pintado uma vez só, na cor de verão. Um programa na placa de
 * vídeo o cobre de neve e muda a folhagem na hora de desenhar, lendo uma
 * imagem pequena com um pixel por tile. Repintar o mapa a cada estação
 * custaria um segundo inteiro. Ver docs/decisoes/0022-mundo-que-muda.md.
 */
public final class SkyRenderer implements Disposable {

    /** De quantos em quantos quadros um pedaço do clima vai para a placa, e em quantos pedaços. */
    private static final int STRIPS = 16;

    private static final int CLOUD_LOOKS = 3;
    private static final int CLOUD_WIDTH = 120;
    private static final int CLOUD_HEIGHT = 64;
    private static final int GLOW = 96;
    /** Quantos pixels do clarão cabem num do mundo: grosso como o resto, virava uma cruz de quadrados. */
    private static final float GLOW_FINE = 4f;

    /** De mais longe que isto, em unidades por pixel, não se vê gota. */
    private static final float DROPS_FROM = 0.9f;
    private static final int DROP_CELL = 28;
    private static final float DROP_SECONDS = 0.55f;
    private static final float FLAKE_SECONDS = 3.2f;

    /** De perto a nuvem sai da frente; de longe ela aparece quase inteira. */
    private static final float CLOUD_GONE = 0.35f;
    private static final float CLOUD_WHOLE = 0.9f;

    private static final Color NIGHT = new Color(0.58f, 0.64f, 0.90f, 1f);
    /** Rosado, e não laranja: a neve no poente alaranjado parecia lama. */
    private static final Color SUNSET = new Color(1f, 0.86f, 0.80f, 1f);
    /** A noite sobre a gente, que se tem de ver; o resto do escuro cai só no chão, na planta e na casa. */
    private static final Color NIGHT_ON_PEOPLE = new Color(0.82f, 0.86f, 0.98f, 1f);
    private static final Color NIGHT_ON_GROUND = new Color(0.58f, 0.63f, 0.83f, 1f);

    private static final String VERTEX = "attribute vec4 a_position;\n"
            + "attribute vec4 a_color;\n"
            + "attribute vec2 a_texCoord0;\n"
            + "uniform mat4 u_projTrans;\n"
            + "uniform vec2 u_size;\n"
            + "varying vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "varying vec2 v_place;\n"
            + "void main() {\n"
            + "  v_color = a_color;\n"
            + "  v_color.a = v_color.a * (255.0 / 254.0);\n"
            + "  v_texCoords = a_texCoord0;\n"
            + "  v_place = vec2(a_position.x / u_size.x, 1.0 - a_position.y / u_size.y);\n"
            + "  gl_Position = u_projTrans * a_position;\n"
            + "}\n";

    /**
     * Quem é desenhado na cor de {@link #nature} recebe a estação; o resto sai
     * como no programa de sempre. Na imagem do clima: neve, folha que cai,
     * terra molhada e o tom que cada árvore toma no outono.
     */
    private static final String FRAGMENT = "#ifdef GL_ES\n"
            + "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n"
            + "#endif\n"
            + "varying vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "varying vec2 v_place;\n"
            + "uniform sampler2D u_texture;\n"
            + "uniform sampler2D u_climate;\n"
            + "uniform vec2 u_size;\n"
            + "uniform float u_autumn;\n"
            + "uniform float u_bare;\n"
            + "uniform vec3 u_night;\n"
            + "void main() {\n"
            + "  vec4 c = texture2D(u_texture, v_texCoords);\n"
            + "  if (v_color.b > 0.01 || v_color.r < 0.99) {\n"
            + "    gl_FragColor = c * v_color;\n"
            + "    return;\n"
            + "  }\n"
            // O clima em quadradinhos do tamanho do desenho: nada de mancha borrada.
            + "  vec2 grain = u_size * 0.5;\n"
            + "  vec4 sky = texture2D(u_climate, (floor(v_place * grain) + 0.5) / grain);\n"
            + "  float light = dot(c.rgb, vec3(0.30, 0.59, 0.11));\n"
            + "  float green = smoothstep(0.02, 0.10, c.g - max(c.r, c.b)) * (1.0 - smoothstep(0.42, 0.60, light));\n"
            + "  float leaf = clamp((c.g - max(c.r, c.b) - 0.06) * 9.0, 0.0, 1.0) * sky.g;\n"
            + "  vec3 fall = light * mix(vec3(1.62, 0.90, 0.56), vec3(1.44, 1.06, 0.50), sky.a); // ferrugem e oliva: laranja vivo é do fogo\n"
            + "  fall = mix(fall, light * vec3(1.42, 1.06, 0.60), smoothstep(0.36, 0.52, light));\n"
            + "  c.rgb = mix(c.rgb, fall, leaf * u_autumn);\n"
            + "  c.rgb = mix(c.rgb, light * vec3(0.98, 0.80, 0.60), leaf * u_bare);\n"
            + "  float dry = step(c.b, max(c.g, c.r) + 0.06);\n"
            + "  c.rgb *= (1.0 - 0.16 * sky.b * dry) * v_color.g;\n"
            // A neve pega primeiro onde bate luz: o alto da copa, a ponta do capim.
            + "  float cover = smoothstep(0.0, 0.30, sky.r * 1.35 - 0.62 * (1.0 - light)) * step(0.02, sky.r) * dry;\n"
            + "  cover *= smoothstep(0.16, 0.44, light);\n"
            // Casa fica com a cara dela embaixo da neve: só o alto branqueia.
            + "  cover *= 0.55 * smoothstep(0.25, 0.55, light);\n"
            + "  vec3 white = min(vec3(0.60, 0.68, 0.80) + 0.55 * light, vec3(0.97, 0.98, 1.0));\n"
            // A copa guarda o verde por baixo da neve, e a pedra cinza também branqueia: mata branca sobre branco sumia.
            + "  float stone = step(max(c.b - c.r, 0.0), 0.16) * step(0.05, c.r);\n"
            // Na mata a neve só polvilha: copa da cor do chão nevado parecia piso rachado, e a gente andava "por cima".
            + "  float wood = step(0.94, sky.g);\n"
            + "  float ground = max(dry, 0.75 * stone) * (1.0 - 0.92 * green) * (1.0 - wood * (0.78 - 0.5 * smoothstep(0.50, 0.70, light)));\n"
            // No chão a mancha cresce inteira, com a beira roída e um fio de geada em volta.
            + "  float edge = sky.r + 0.018 * (fract(52.98 * fract(dot(floor(v_place * grain), vec2(0.0671, 0.0058)))) - 0.5);\n"
            + "  cover = v_color.g < 0.98 ? floor(cover * 4.0 + 0.5) / 4.0 : ground * (0.45 * step(0.21, edge) + 0.55 * step(0.26, edge));\n"
            // Chão branco puro era o ponto mais claro da tela, e a gente sumia nele; azul, sumia o povo azul: neve quase cinza.
            + "  c.rgb = mix(c.rgb, v_color.g < 0.98 ? white : vec3(0.50, 0.55, 0.64) + 0.46 * light, cover * (v_color.g < 0.98 ? 0.92 : 0.90 * (0.45 + 0.55 * smoothstep(0.20, 0.42, light))));\n"
            + "  gl_FragColor = vec4(c.rgb * u_night, c.a * v_color.a);\n"
            + "}\n";

    private final Simulation simulation;
    private final Climate climate;
    private final World world;
    private final float worldWidth;
    private final float worldHeight;

    private final Sheet sheet = new Sheet();
    private final Sheet.Piece[] clouds = new Sheet.Piece[CLOUD_LOOKS];
    private final Sheet.Piece[] shadows = new Sheet.Piece[CLOUD_LOOKS];
    private final Sheet.Piece glow;
    private final Sheet.Piece white;

    /** O programa; nulo se o aparelho não o aceitou, e então o mapa fica sempre na cor de verão. */
    private ShaderProgram program;
    private final Texture climateMap;
    private final Pixmap strip;
    private int nextStrip;
    private final Color nature = new Color(1f, 1f, 0f, 1f);
    private float seconds;

    public SkyRenderer(Simulation simulation) {
        this.simulation = simulation;
        this.climate = simulation.climate();
        this.world = simulation.world();
        this.worldWidth = world.width() * TileMapping.TILE_SIZE;
        this.worldHeight = world.height() * TileMapping.TILE_SIZE;
        for (int i = 0; i < CLOUD_LOOKS; i++) {
            clouds[i] = sheet.add(cloud(i, false));
            shadows[i] = sheet.add(cloud(i, true));
        }
        glow = sheet.add(glowDrawing());
        Drawing dot = new Drawing(1, 1, 0, 0);
        dot.set(0, 0, 0xFFFFFFFF);
        white = sheet.add(dot);
        sheet.build();

        Pixmap whole = new Pixmap(world.width(), world.height(), Pixmap.Format.RGBA8888);
        whole.setBlending(Pixmap.Blending.None);
        climateMap = new Texture(whole);
        climateMap.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        whole.dispose();
        strip = new Pixmap(world.width(), (world.height() + STRIPS - 1) / STRIPS, Pixmap.Format.RGBA8888);
        strip.setBlending(Pixmap.Blending.None);
        for (int i = 0; i < STRIPS; i++) {
            sendStrip();
        }

        program = new ShaderProgram(VERTEX, FRAGMENT);
        if (!program.isCompiled()) {
            Gdx.app.error("MundoVivo", "sem as cores das estações: " + program.getLog());
            program.dispose();
            program = null;
        }
    }

    /** O aparelho aceitou o programa das estações? */
    public boolean paintsSeasons() {
        return program != null;
    }

    /** Desenha dali em diante na cor de sempre, sem estação. */
    public void forgetSeasons() {
        if (program != null) {
            program.dispose();
            program = null;
        }
    }

    // --------------------------------------------------------- estação no mapa

    private void sendStrip() {
        int top = nextStrip * strip.getHeight();
        int rows = Math.min(strip.getHeight(), world.height() - top);
        nextStrip = (nextStrip + 1) % STRIPS;
        if (rows <= 0) {
            return;
        }
        for (int row = 0; row < strip.getHeight(); row++) {
            int y = Math.min(world.height() - 1, top + row);
            for (int x = 0; x < world.width(); x++) {
                int tile = world.index(x, y);
                TileType type = world.tileAtUnsafe(x, y);
                boolean falls = type == TileType.FOREST || type == TileType.GRASSLAND || type == TileType.SWAMP;
                int hue = Villages.scramble(tile, 31) >>> 8 & 0xFF;
                int snow = snowAround(x, y);
                // Desigual em manchas largas, nunca de tile em tile: neve não cai de régua nem em quadradinhos.
                int uneven = snow == 0 ? 0 : Math.max(0, Math.min(100, snow + drift(x, y)));
                // A selva não perde a folha, mas também amadurece: verde vivo no meio do outono parecia defeito.
                strip.drawPixel(x, row, uneven * 255 / 100 << 24 | (type == TileType.FOREST ? 255 : falls ? 225 : type == TileType.JUNGLE ? 150 : 0) << 16
                        | (type.isWater() ? 0 : climate.wetAt(tile) * 255 / 100) << 8 | hue);
            }
        }
        climateMap.draw(strip, 0, Math.min(top, world.height() - strip.getHeight()));
    }

    /** A neve daqui com a de em volta: o que cada tile tem sozinho desenha quadrados. */
    private int snowAround(int x, int y) {
        int sum = 0;
        int count = 0;
        for (int dy = -2; dy <= 2; dy += 2) {
            for (int dx = -2; dx <= 2; dx += 2) {
                if (world.inBounds(x + dx, y + dy) && !world.tileAtUnsafe(x + dx, y + dy).isWater()) {
                    sum += climate.snowAt(world.index(x + dx, y + dy));
                    count++;
                }
            }
        }
        return count == 0 ? 0 : sum / count;
    }

    private static final int DRIFT_TILES = 5;

    /** Onde o vento junta ou varre a neve: de -32 a 31, mudando devagar de um lugar para o outro. */
    private static int drift(int x, int y) {
        int column = x / DRIFT_TILES;
        int row = y / DRIFT_TILES;
        float across = (float) (x % DRIFT_TILES) / DRIFT_TILES;
        float down = (float) (y % DRIFT_TILES) / DRIFT_TILES;
        float top = corner(column, row) * (1f - across) + corner(column + 1, row) * across;
        float bottom = corner(column, row + 1) * (1f - across) + corner(column + 1, row + 1) * across;
        return Math.round(top * (1f - down) + bottom * down) - 32;
    }

    private static int corner(int column, int row) {
        return Villages.scramble(row * 4096 + column, 37) >>> 10 & 63;
    }

    /** Daqui até {@link #end}, o que for desenhado na cor de {@link #nature} sente a estação. */
    public void begin(SpriteBatch batch, float deltaSeconds) {
        seconds = (seconds + deltaSeconds) % 3600f;
        batch.flush();
        sendStrip();
        if (program == null) {
            return;
        }
        climateMap.bind(1);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        batch.setShader(program);
        program.setUniformi("u_climate", 1);
        program.setUniformf("u_size", worldWidth, worldHeight);
        program.setUniformf("u_autumn", autumn());
        program.setUniformf("u_bare", bare());
        float dark = Math.max(0f, 1f - 2f * climate.daylight());
        program.setUniformf("u_night", 1f - (1f - NIGHT_ON_GROUND.r) * dark, 1f - (1f - NIGHT_ON_GROUND.g) * dark,
                1f - (1f - NIGHT_ON_GROUND.b) * dark);
    }

    public void end(SpriteBatch batch) {
        if (program != null) {
            batch.setShader(null);
        }
    }

    /** O mesmo que {@link #nature(float)}, um pouco mais claro ou escuro: nem toda casa tem a mesma tinta. */
    Color nature(float alpha, float light) {
        nature(alpha);
        nature.g = light;
        if (program == null) {
            nature.r = light;
            nature.b = light;
        }
        return nature;
    }

    /** A cor de chão que escurece à noite mas não pega neve: o trigo maduro, que tem de ser dourado para se ver colher. */
    Color snowless(float light) {
        float dark = program == null ? 0f : Math.max(0f, 1f - 2f * climate.daylight());
        nature.r = light * (1f - (1f - NIGHT_ON_GROUND.r) * dark);
        nature.g = light * (1f - (1f - NIGHT_ON_GROUND.g) * dark);
        nature.b = light * (1f - (1f - NIGHT_ON_GROUND.b) * dark);
        nature.a = 1f;
        return nature;
    }

    /** A cor com que se desenha terra, planta e casa para elas sentirem a estação. */
    Color nature(float alpha) {
        nature.r = 1f;
        nature.g = 1f;
        nature.b = program == null ? 1f : 0f;
        nature.a = alpha;
        return nature;
    }

    /** A folha amarela ao longo do outono e volta a ser verde na primavera. */
    private float autumn() {
        switch (climate.season()) {
            case AUTUMN: return 0.72f * Math.min(1f, climate.seasonProgress() * 4f);
            case WINTER: return 0.72f * Math.max(FADED, 1f - climate.seasonProgress());
            case SPRING: return 0.72f * FADED * Math.max(0f, 1f - climate.seasonProgress() * 4f);
            default:     return 0f;
        }
    }

    /** O que sobra do amarelo no fundo do inverno: a mata que reverdecia antes da neve parecia primavera. */
    private static final float FADED = 0.5f;

    private float bare() {
        switch (climate.season()) {
            case WINTER: return 0.22f * Math.min(1f, climate.seasonProgress() * 5f);
            case SPRING: return 0.22f * Math.max(0f, 1f - climate.seasonProgress() * 4f);
            default:     return 0f;
        }
    }

    // ----------------------------------------------------------- nuvem e chuva

    /** A sombra das nuvens, a chuva e a neve caindo. Chamar depois das criaturas. */
    public void renderWeather(SpriteBatch batch, View view, float zoom) {
        for (int i = 0; i < Climate.MOST_CLOUDS; i++) {
            if (climate.hasCloud(i)) {
                // De perto a beira da mancha vira degrau no meio da vila: ali ela quase some.
                batch.setColor(1f, 1f, 1f, (zoom < CLOUD_GONE ? 0.09f : 0.20f) * climate.cloudStrength(i));
                drawCloud(batch, view, shadows[i % CLOUD_LOOKS], i, 0f);
            }
        }
        if (zoom <= DROPS_FROM) {
            drawDrops(batch, view);
        }
        batch.setColor(Color.WHITE);
    }

    /** As nuvens, por cima de tudo que está no chão. */
    public void renderClouds(SpriteBatch batch, View view, float zoom) {
        float whole = Math.max(0f, Math.min(1f, (zoom - CLOUD_GONE) / (CLOUD_WHOLE - CLOUD_GONE)));
        for (int i = 0; i < Climate.MOST_CLOUDS && whole > 0f; i++) {
            if (climate.hasCloud(i)) {
                batch.setColor(1f, 1f, 1f, 0.62f * whole * climate.cloudStrength(i));
                drawCloud(batch, view, clouds[i % CLOUD_LOOKS], i, 7f * TileMapping.TILE_SIZE);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void drawCloud(SpriteBatch batch, View view, Sheet.Piece piece, int i, float lift) {
        float scale = climate.cloudReach(i) * 2f * TileMapping.TILE_SIZE / CLOUD_WIDTH;
        float x = climate.cloudX(i) * TileMapping.TILE_SIZE;
        float y = worldHeight - climate.cloudY(i) * TileMapping.TILE_SIZE + lift;
        if (view.shows(x, y, CLOUD_WIDTH * scale)) {
            piece.draw(batch, x, y, scale);
        }
    }

    private void drawDrops(SpriteBatch batch, View view) {
        int left = (int) Math.floor(Math.max(0f, view.left()) / DROP_CELL);
        int right = (int) Math.floor(Math.min(worldWidth - 1f, view.right()) / DROP_CELL);
        int bottom = (int) Math.floor(Math.max(0f, view.bottom()) / DROP_CELL);
        int top = (int) Math.floor(Math.min(worldHeight - 1f, view.top()) / DROP_CELL);
        for (int row = bottom; row <= top; row++) {
            for (int column = left; column <= right; column++) {
                int tileX = Math.min(world.width() - 1, (int) ((column + 0.5f) * DROP_CELL / TileMapping.TILE_SIZE));
                int tileY = Math.max(0, world.height() - 1
                        - (int) ((row + 0.5f) * DROP_CELL / TileMapping.TILE_SIZE));
                if (!climate.isUnderCloud(tileX, tileY)) {
                    continue;
                }
                boolean snows = climate.snowsAt(tileX, tileY);
                for (int k = 0; k < 4; k++) {
                    drawDrop(batch, column, row, k, snows);
                }
            }
        }
    }

    /** Cada gota cai, some e recomeça em outro ponto do mesmo quadrado. */
    private void drawDrop(SpriteBatch batch, int column, int row, int k, boolean snows) {
        float time = seconds / (snows ? FLAKE_SECONDS : DROP_SECONDS) + FloraArt.unit(column, row, k);
        int turn = (int) time;
        float fall = time - turn;
        float x = (column + FloraArt.unit(column * 7 + k, row, turn)) * DROP_CELL;
        float ground = (row + FloraArt.unit(column, row * 5 + k, turn + 9)) * DROP_CELL;
        if (snows) {
            batch.setColor(1f, 1f, 1f, 0.95f * Math.min(1f, 4f * (1f - fall)));
            float sway = (float) Math.sin(fall * 7f + k) * 3f;
            white.draw(batch, (float) Math.floor(x + sway), (float) Math.floor(ground + (1f - fall) * 26f), 1.5f);
        } else if (fall < 0.8f) {
            batch.setColor(0.72f, 0.86f, 1f, 0.34f);
            float drop = (1f - fall / 0.8f) * 44f;
            batch.draw(white.region(), (float) Math.floor(x + drop * 0.2f), ground + drop, 0.8f, 5f);
        } else {
            batch.setColor(0.80f, 0.92f, 1f, 0.55f); // o respingo
            batch.draw(white.region(), (float) Math.floor(x) - 1f, ground, 3f, 1f);
        }
    }

    // ------------------------------------------------------------------- noite

    /** Escurece tudo que já foi desenhado e acende as luzes. Os textos vêm depois. */
    public void renderNight(SpriteBatch batch, View view, float minScale, CreatureRenderer people) {
        float day = climate.daylight();
        if (day >= 1f) {
            return;
        }
        // Do dia ao poente, e do poente à noite: o meio do caminho é cor de fogo.
        Color from = day > 0.5f ? Color.WHITE : SUNSET;
        Color to = day > 0.5f ? SUNSET : program == null ? NIGHT : NIGHT_ON_PEOPLE;
        float t = day > 0.5f ? (1f - day) * 2f : 1f - day * 2f;
        batch.setColor(from.r + (to.r - from.r) * t, from.g + (to.g - from.g) * t, from.b + (to.b - from.b) * t, 1f);
        batch.setBlendFunction(GL20.GL_DST_COLOR, GL20.GL_ZERO);
        batch.draw(white.region(), view.left(), view.bottom(), view.right() - view.left(), view.top() - view.bottom());
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        lightUp(batch, view, (1f - day) * (1f - day), Math.max(1f, minScale * VillageRenderer.FAR));
        if (people != null && minScale <= 1f) {
            lightPeople(batch, view, (1f - day) * (1f - day), people);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private void lightUp(SpriteBatch batch, View view, float strength, float scale) {
        Villages villages = simulation.villages();
        Works works = simulation.works();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && works.isLit(v)) {
                // Na neve, que já é branca, a mesma luz estourava.
                float white = 1f - 0.55f * Math.min(1f, climate.snowAt(works.fireOf(v)) / (float) Climate.FULL);
                light(batch, view, works.fireOf(v), 0.5f * white * strength, 3.4f * scale, 2f);
            }
            for (int k = 0; k < Villages.SITES && villages.exists(v); k++) {
                int site = villages.siteOf(v, k);
                if (site != Villages.NONE && villages.ruins().raisedAt(site) > 0) {
                    light(batch, view, site, 0.32f * strength, 2.6f * scale, 4f); // obra de noite é à luz de tocha: sem ela, a casa voltava no escuro
                }
            }
            if (villages.exists(v) && simulation.crafts().isForging(v)) {
                light(batch, view, works.forgeOf(v), 0.55f * strength, 2.2f * scale, 1f);
            }
        }
        for (int tile = 0, n = world.tileCount(); tile < n; tile++) {
            int v = villages.villageAt(tile);
            if (v != Villages.NONE && villages.residentsOf(v) > 0
                    && ((tile * 7 & 3) != 0 || villages.levelOf(tile) == Villages.TENT)) { // a casa refeita, apagada, parecia abandonada
                light(batch, view, tile, 0.30f * strength, 1.1f * scale, 3f);
                light(batch, view, tile, 0.85f * strength, 0.34f * scale, 1f); // a porta acesa: há gente em casa
            }
            float glow = simulation.forces().glowAt(tile);
            if (glow > 0f && (tile & 1) == 0) {
                light(batch, view, tile, 0.26f * glow * strength, 2.2f * scale, 0f);
            }
        }
        Fire fire = simulation.fire();
        for (int i = 0; i < fire.count(); i++) {
            // Fogo junto de fogo não soma luz sem fim: vira um clarão só, e não uma mancha branca.
            light(batch, view, fire.burningAt(i), 0.30f * strength / (1f + 0.8f * fireBeside(fire, fire.burningAt(i))), 3f * scale, 3f);
        }
    }

    /** Um claro em cada pessoa à vista: a roupa escurecida sumia no chão escuro, e a noite parecia vazia. */
    private void lightPeople(SpriteBatch batch, View view, float strength, CreatureRenderer people) {
        CreaturePool pool = simulation.creatures();
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            float x = c.x * TileMapping.TILE_SIZE;
            float y = worldHeight - c.y * TileMapping.TILE_SIZE + 4f;
            if (view.shows(x, y, 8f) && people.isPlain(c)) {
                batch.setColor(1f, 0.84f, 0.62f, PERSON_LIGHT * strength);
                glow.draw(batch, x, y, 0.9f / GLOW_FINE);
            }
        }
    }

    private static final float PERSON_LIGHT = 0.07f;

    private int fireBeside(Fire fire, int tile) {
        int width = world.width();
        int beside = 0;
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                int x = tile % width + dx;
                int y = tile / width + dy;
                beside += (dx != 0 || dy != 0) && world.inBounds(x, y) && fire.isBurning(y * width + x) ? 1 : 0;
            }
        }
        return beside;
    }

    private void light(SpriteBatch batch, View view, int tile, float alpha, float scale, float lift) {
        float x = (tile % world.width() + 0.5f) * TileMapping.TILE_SIZE;
        float y = worldHeight - (tile / world.width() + 0.5f) * TileMapping.TILE_SIZE + lift;
        if (view.shows(x, y, GLOW / GLOW_FINE * scale)) {
            batch.setColor(1f, 0.72f, 0.36f, alpha);
            glow.draw(batch, x, y, scale / GLOW_FINE);
        }
    }

    // ---------------------------------------------------------------- desenhos

    /** Um clarão redondo que se apaga para fora. */
    private static Drawing glowDrawing() {
        Drawing d = new Drawing(GLOW + 1, GLOW + 1, GLOW / 2, GLOW / 2);
        for (int y = 0; y <= GLOW; y++) {
            for (int x = 0; x <= GLOW; x++) {
                float away = (float) Math.hypot(x - GLOW / 2f, y - GLOW / 2f) / (GLOW / 2f);
                float step = Math.max(0f, 1f - away) * 5.5f;
                d.set(x, y, 0xFFFFFF00 | Math.min(255, (int) (step * step * 9f + step * 6f)));
            }
        }
        return d;
    }

    /** Um monte de bolas brancas, com a barriga cinza; ou só a mancha escura dela no chão. */
    static Drawing cloud(int look, boolean shadow) {
        Drawing d = new Drawing(CLOUD_WIDTH, CLOUD_HEIGHT, CLOUD_WIDTH / 2, CLOUD_HEIGHT / 2);
        int puffs = 15;
        for (int y = 1; y < CLOUD_HEIGHT - 1; y++) {
            for (int x = 1; x < CLOUD_WIDTH - 1; x++) {
                float best = -9f;
                float light = 0f;
                for (int i = 0; i < puffs; i++) {
                    float along = (i + 0.5f) / puffs * 2f - 1f;
                    float px = CLOUD_WIDTH / 2f + along * 44f;
                    float py = CLOUD_HEIGHT / 2f + (FloraArt.unit(look, i, 71) - 0.5f) * 30f * (1f - along * along);
                    float r = (9f + 8f * FloraArt.unit(look, i, 72)) * (1.15f - 0.5f * along * along);
                    float dx = (x - px) / r;
                    float dy = (y - py) / (r * 0.82f);
                    float in = 1f - dx * dx - dy * dy;
                    if (in > 0f && in + py * 0.03f > best) {
                        best = in + py * 0.03f;
                        light = -0.45f * dx - 0.75f * dy;
                    }
                }
                if (best > -9f) {
                    light -= (y - CLOUD_HEIGHT / 2f) / CLOUD_HEIGHT * 1.2f;
                    d.set(x, y, shadow ? 0x10182CFF : light > 0.45f ? 0xFFFFFFFF : light > 0.05f ? 0xE6EDF4FF
                            : light > -0.4f ? 0xC3CEDCFF : 0x9CAABFFF);
                }
            }
        }
        return d;
    }

    @Override
    public void dispose() {
        sheet.dispose();
        climateMap.dispose();
        strip.dispose();
        if (program != null) {
            program.dispose();
        }
    }
}
