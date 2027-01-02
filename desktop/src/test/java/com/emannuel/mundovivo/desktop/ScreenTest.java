package com.emannuel.mundovivo.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.utils.ScreenUtils;
import com.emannuel.mundovivo.render.ChroniclePanel;
import com.emannuel.mundovivo.render.ControlBar;
import com.emannuel.mundovivo.render.CreatureRenderer;
import com.emannuel.mundovivo.render.LabelRenderer;
import com.emannuel.mundovivo.render.SkyRenderer;
import com.emannuel.mundovivo.render.TerritoryRenderer;
import com.emannuel.mundovivo.render.TileMapping;
import com.emannuel.mundovivo.render.View;
import com.emannuel.mundovivo.render.VillageRenderer;
import com.emannuel.mundovivo.render.WorldPlate;
import com.emannuel.mundovivo.render.WorldRenderer;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.faction.Territory;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Desenha o jogo de verdade e confere os pixels.
 *
 * <p>Os testes de {@code core} rodam sem tela, e por isso nenhum viu que o
 * terreno saía de cabeça para baixo. Este abre uma janela, desenha num
 * buffer e lê de volta. Precisa de um monitor: na CI, um virtual
 * ({@code xvfb-run}); num Linux sem nenhum, é pulado.
 */
class ScreenTest {

    private static final int TILE = (int) TileMapping.TILE_SIZE;

    private static World world;
    private static Simulation simulation;

    /** Cor lida no centro de cada tile, na ordem de {@link World#index}. */
    private static int[] terrainOnly;
    private static int[] withTerritory;

    /** O que se lê no peito de cada pessoa, com e sem ela, na ordem do pool. */
    private static int[] behindPeople;
    private static boolean[] lostInTheCrowd;
    private static int[] people;

    /** Um céu que não pinta nada: para conferir o mapa e a gente na cor de sempre. */
    private static SkyRenderer plainSky;

    /** Por tela testada: descrição do primeiro botão fora do lugar, ou vazio. */
    private static final StringBuilder buttonProblems = new StringBuilder();

    @BeforeAll
    static void drawOnce() {
        String os = System.getProperty("os.name").toLowerCase();
        assumeTrue(!os.contains("mac"), "no macOS a janela exige a primeira thread");
        assumeTrue(!os.contains("linux") || System.getenv("DISPLAY") != null, "sem tela");

        world = WorldGenerator.generate(WorldConfig.small(7L));
        simulation = new Simulation(world, new CreatureConfig());

        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setInitialVisible(false);
        config.disableAudio(true);
        new Lwjgl3Application(new ApplicationAdapter() {
            @Override
            public void create() {
                WorldRenderer terrain = new WorldRenderer(simulation);
                plainSky = new SkyRenderer(simulation);
                plainSky.forgetSeasons();
                VillageRenderer villages = new VillageRenderer(simulation);
                CreatureRenderer creatures = new CreatureRenderer(terrain, villages, simulation);
                TerritoryRenderer territory = new TerritoryRenderer(simulation);
                terrainOnly = draw(terrain, null, null);
                withTerritory = draw(terrain, territory, null);
                behindPeople = atPeople;
                draw(terrain, null, creatures);
                people = atPeople;
                lostInTheCrowd = new boolean[simulation.population()];
                for (int i = 0; i < lostInTheCrowd.length; i++) {
                    lostInTheCrowd[i] = creatures.isHidden(simulation.creatures().activeAt(i));
                }
                drawTheSky();
                territory.dispose();
                checkButtons(1280, 720, 1f);
                checkButtons(2400, 1080, 2.6f);
                checkButtons(1280, 720, 2f);
                checkButtons(800, 480, 1.5f);
                villages.dispose();
                terrain.dispose();
                Gdx.app.exit();
            }
        }, config);
    }

    /** O mesmo mundo no verão, no inverno e na noite de inverno: a luz média de cada um. */
    private static float summerLight;
    private static float winterLight;
    private static float nightLight;
    private static boolean paintsSeasons;

    private static void drawTheSky() {
        Simulation year = new Simulation(WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
        WorldRenderer terrain = new WorldRenderer(year);
        SkyRenderer sky = new SkyRenderer(year);
        paintsSeasons = sky.paintsSeasons();
        summerLight = lightAt(year, terrain, sky, 100f);
        winterLight = lightAt(year, terrain, sky, 335f);
        nightLight = lightAt(year, terrain, sky, 350f);
        sky.dispose();
        terrain.dispose();
    }

    private static float lightAt(Simulation year, WorldRenderer terrain, SkyRenderer sky, float seconds) {
        while (year.elapsedSeconds() < seconds) {
            year.step(0.05f);
        }
        SpriteBatch batch = new SpriteBatch();
        for (int i = 0; i < 20; i++) {
            batch.begin();
            sky.begin(batch, 0f); // o clima vai para a placa em pedaços
            sky.end(batch);
            batch.end();
        }
        float light = 0f;
        for (int color : draw(terrain, null, null, sky)) {
            light += (color >>> 24) + (color >>> 16 & 0xFF) + (color >>> 8 & 0xFF);
        }
        batch.dispose();
        return light;
    }

    private static void checkButtons(int width, int height, float density) {
        LabelRenderer labels = new LabelRenderer();
        labels.resize(height);
        ControlBar bar = new ControlBar();
        bar.layout(labels, width, height, 48f * density);
        bar.showSize(com.emannuel.mundovivo.sim.PlayerPowers.Size.HUGE);
        String screen = width + "x" + height + ": ";
        bar.hold(ControlBar.Button.EARED);
        for (ControlBar.Button button : ControlBar.Button.values()) {
            if (button.isPower() || button.isGroup()) {
                bar.unfold(false);
                bar.open(button.group());
                if (bar.at(bar.centerX(button), bar.centerY(button)) == button) {
                    buttonProblems.append(screen).append(button).append(" aparece com a barra recolhida. ");
                }
            }
            bar.showMore(true);
            bar.unfold(true);
            bar.open(button == ControlBar.Button.BACK ? ControlBar.Button.PEOPLE : button.group());
            // A fileira que não cabe corre com o dedo: o botão vem para o meio da tela antes de ser procurado.
            boolean runs = bar.canScroll(width / 2f, bar.centerY(button));
            if (runs) {
                bar.scroll(bar.centerX(button) - width / 2f);
                if (bar.centerX(button) < 0f || bar.centerX(button) > width) {
                    buttonProblems.append(screen).append(button).append(" não vem para a tela. ");
                }
            }
            // Um botão por cima de outro também cai aqui.
            if (bar.at(bar.centerX(button), bar.centerY(button)) != button) {
                buttonProblems.append(screen).append(button).append(" não se acha no centro. ");
            }
            if (!runs && (bar.at(0f, bar.centerY(button)) != null || bar.at(width, bar.centerY(button)) != null)) {
                buttonProblems.append(screen).append(button).append(": a fileira encosta na borda. ");
            }
        }
        bar.open(null);
        bar.unfold(false);
        bar.showMore(false);
        for (int x = 0; x < width * 2 / 3; x += 10) { // recolhida, a barra só ocupa o canto
            if (bar.at(x, 30f) != null) {
                buttonProblems.append(screen).append("recolhida, a barra ainda ocupa o pé da tela em ").append(x).append(". ");
                break;
            }
        }
        bar.hold(null);
        bar.showSize(null);
        WorldPlate plate = new WorldPlate();
        plate.layout(labels, bar, height, 48f * density);
        for (ControlBar.Button button : ControlBar.Button.values()) {
            if (bar.isVisible(button) && plate.contains(bar.centerX(button) - 20f, bar.centerY(button))) {
                buttonProblems.append(screen).append("a placa do mundo tapa ").append(button).append(". ");
            }
        }
        ChroniclePanel panel = new ChroniclePanel();
        panel.show(simulation);
        panel.layout(labels, bar, height, 48f * density);
        panel.openPerson(simulation.creatures().activeAt(0));
        for (ControlBar.Button button : ControlBar.Button.values()) {
            if (bar.isVisible(button) && panel.contains(bar.centerX(button), bar.centerY(button))) {
                buttonProblems.append(screen).append("a crônica tapa ").append(button).append(". ");
            }
        }
        panel.openWorld();
        if (panel.isUsable(ChroniclePanel.Tab.PERSON) || panel.isUsable(ChroniclePanel.Tab.KINGDOM)) {
            buttonProblems.append(screen).append("há aba de pessoa ou reino sem nenhum escolhido. ");
        }
        panel.openPerson(simulation.creatures().activeAt(0));
        checkTabs(panel, screen);
        panel.setWorlds(() -> new com.emannuel.mundovivo.render.ChronicleText.Page("Mundos"));
        panel.openMenu();
        checkTabs(panel, screen);
        if (bar.at(width / 2f, height / 2f + 20f) != null) {
            buttonProblems.append(screen).append("os botões tapam o meio do mapa. ");
        }
        if (bar.at(width / 2f, bar.top() + 1f) != null) {
            buttonProblems.append(screen).append("pega toque acima dela. ");
        }
        labels.dispose();
    }

    /** Passa por todas as abas que dá para usar; a última fecha a página. */
    private static void checkTabs(ChroniclePanel panel, String screen) {
        int found = 0;
        for (ChroniclePanel.Tab tab : ChroniclePanel.Tab.values()) {
            if (!panel.isUsable(tab)) {
                continue;
            }
            found++;
            if (!panel.contains(panel.tabCenterX(tab), panel.tabCenterY())) {
                buttonProblems.append(screen).append(tab).append(" fora da página. ");
            }
            panel.tap(panel.tabCenterX(tab), panel.tabCenterY());
        }
        if (panel.isOpen() || found < 3) {
            buttonProblems.append(screen).append("a página não fecha, ou faltam abas. ");
        }
    }

    /** O que o último desenho mostrou no peito de cada pessoa. */
    private static int[] atPeople;

    private static int[] draw(WorldRenderer terrain, TerritoryRenderer territory,
                              CreatureRenderer creatures) {
        return draw(terrain, territory, creatures, null);
    }

    /** @param weather o céu do mundo desenhado, com a noite; nulo desenha o mapa na cor de sempre */
    private static int[] draw(WorldRenderer terrain, TerritoryRenderer territory,
                              CreatureRenderer creatures, SkyRenderer weather) {
        SkyRenderer sky = weather == null ? plainSky : weather;
        int width = world.width() * TILE;
        int height = world.height() * TILE;
        OrthographicCamera camera = new OrthographicCamera();
        camera.setToOrtho(false, width, height);
        View view = new View().look(camera);

        SpriteBatch batch = new SpriteBatch();
        FrameBuffer buffer = new FrameBuffer(Pixmap.Format.RGBA8888, width, height, false);
        buffer.begin();
        ScreenUtils.clear(0f, 0f, 0f, 1f);
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        if (weather != null) {
            sky.begin(batch, 0f);
        }
        terrain.render(batch, view, sky);
        if (territory != null) {
            territory.render(batch, view, 1f);
        }
        if (creatures != null) {
            creatures.render(batch, view, sky, 1f);
        }
        if (weather != null) {
            sky.end(batch);
            sky.renderNight(batch, view, 1f, creatures);
        }
        batch.end();
        // A linha 0 lida da GPU é a base da tela: o mesmo sentido do Y de
        // mundo, que é o que TileMapping espera.
        Pixmap pixels = Pixmap.createFromFrameBuffer(0, 0, width, height);
        buffer.end();

        int[] colors = new int[world.tileCount()];
        for (int py = TILE / 2; py < height; py += TILE) {
            for (int px = TILE / 2; px < width; px += TILE) {
                int x = TileMapping.tileX(px);
                int y = TileMapping.tileY(py, world.height());
                colors[world.index(x, y)] = pixels.getPixel(px, py) | 0xFF;
            }
        }
        atPeople = new int[simulation.population()];
        for (int i = 0; i < atPeople.length; i++) {
            Creature c = simulation.creatures().activeAt(i);
            // O peito, da criança ao adulto: um ponto só pode ter a cor do que está atrás.
            for (int up = 4; up <= 9; up++) {
                atPeople[i] = 31 * atPeople[i] + pixels.getPixel((int) (c.x * TILE), (int) (height - c.y * TILE) + up);
            }
        }
        pixels.dispose();
        buffer.dispose();
        batch.dispose();
        return colors;
    }

    @Test
    @DisplayName("a neve clareia o mapa, e a noite o escurece")
    void seasonsAndNightAreDrawn() {
        assertTrue(paintsSeasons, "o programa das estações não compilou");
        assertTrue(winterLight > 1.05f * summerLight, "inverno " + winterLight + ", verão " + summerLight);
        assertTrue(nightLight < 0.75f * winterLight, "noite " + nightLight + ", dia " + winterLight);
    }

    @Test
    @DisplayName("os botões cabem na tela, e o toque acha cada um")
    void buttonsFitAndAreFound() {
        assertEquals("", buttonProblems.toString());
    }

    @Test
    @DisplayName("cada tile aparece onde o toque o encontra")
    void terrainIsDrawnWhereTouchFindsIt() {
        int wrong = 0;
        int wrongIfFlipped = 0;
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                boolean blue = looksLikeWater(terrainOnly[world.index(x, y)]);
                wrong += blue != world.tileAt(x, y).isWater() ? 1 : 0;
                wrongIfFlipped += blue != world.tileAt(x, world.height() - 1 - y).isWater() ? 1 : 0;
            }
        }
        // Copa e espuma passam da beirada da água, então a costa não conta.
        assertTrue(wrong < world.tileCount() / 50, wrong + " tiles com terra onde o jogo tem água, ou o contrário");
        assertTrue(wrongIfFlipped > 10 * wrong, "mapa simétrico demais para provar que não está de cabeça para baixo");
    }

    /** Só a água é bem mais azul que vermelha e que verde: neve e mata fria não chegam lá. */
    private static boolean looksLikeWater(int rgba) {
        int blue = rgba >>> 8 & 0xFF;
        return blue - (rgba >>> 24) > 0x30 && blue > (rgba >>> 16 & 0xFF) + 8;
    }

    @Test
    @DisplayName("a cor do reino cobre a terra dele, e só ela")
    void territoryTintsExactlyTheOwnedLand() {
        int wrong = 0;
        for (int i = 0; i < world.tileCount(); i++) {
            boolean owned = simulation.territory().ownerAt(i) != Territory.UNCLAIMED;
            boolean tinted = withTerritory[i] != terrainOnly[i];
            if (owned != tinted) {
                wrong++;
            }
        }
        assertEquals(0, wrong, "tiles pintados sem dono, ou com dono e sem pintar");
    }

    /** Quem está atrás de uma casa, ou dentro dela, não se vê: é o certo. */
    private static boolean isBehindAHouse(Creature c) {
        for (int y = c.tileY(); y <= Math.min(world.height() - 1, c.tileY() + 4); y++) {
            for (int x = Math.max(0, c.tileX() - 3); x <= Math.min(world.width() - 1, c.tileX() + 3); x++) {
                if (simulation.villages().villageAt(world.index(x, y)) != Villages.NONE) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    @DisplayName("cada criatura aparece onde está; de longe, a roda mostra um e guarda os outros")
    void creaturesAreDrawnOnTheirTile() {
        int hidden = 0;
        int lost = 0;
        int alone = 0;
        for (int i = 0; i < simulation.population(); i++) {
            Creature c = simulation.creatures().activeAt(i);
            if (lostInTheCrowd[i]) {
                lost++;
                alone += hasSomeoneShownNear(c) ? 0 : 1;
            } else if (people[i] == behindPeople[i] && !isBehindAHouse(c)) {
                hidden++;
            }
        }
        assertEquals(0, hidden, "criaturas que não apareceram");
        assertEquals(0, alone, "escondidos sem ninguém à vista no mesmo pedaço de chão");
        assertTrue(lost < simulation.population() / 2, "a roda escondeu gente demais: " + lost);
    }

    /** Quem a roda esconde tem alguém desenhado a menos de três tiles. */
    private static boolean hasSomeoneShownNear(Creature c) {
        for (int i = 0; i < simulation.population(); i++) {
            Creature other = simulation.creatures().activeAt(i);
            if (!lostInTheCrowd[i] && Math.abs(other.tileX() - c.tileX()) < 3 && Math.abs(other.tileY() - c.tileY()) < 3) {
                return true;
            }
        }
        return false;
    }
}
