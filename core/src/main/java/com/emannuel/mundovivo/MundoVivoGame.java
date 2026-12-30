package com.emannuel.mundovivo;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.emannuel.mundovivo.render.CameraController;
import com.emannuel.mundovivo.render.ControlBar;
import com.emannuel.mundovivo.render.CreatureRenderer;
import com.emannuel.mundovivo.render.LabelRenderer;
import com.emannuel.mundovivo.render.TerritoryRenderer;
import com.emannuel.mundovivo.render.WaterRenderer;
import com.emannuel.mundovivo.render.WorldRenderer;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import java.io.IOException;

/**
 * Ponto de entrada do jogo, comum a Android e desktop.
 *
 * <p>Estado atual: sistemas 1 a 3 — grade e geração de mundo, câmera
 * navegável, e criaturas autônomas que procuram comida, comem, procuram
 * parceiro, se reproduzem e morrem.
 *
 * <p>O mundo é salvo sozinho quando o app sai da frente (no celular) ou a
 * janela fecha (no PC), e volta na próxima abertura. Ver {@link WorldStorage}.
 *
 * <p>A {@link ControlBar} pausa, muda a velocidade, mostra ou esconde os
 * reinos e cria outro mundo. Este último pede confirmação: há um mundo
 * salvo a perder.
 *
 * <p>Toque simples fere a criatura tocada. É o primeiro poder do jogador, e
 * é aqui que as três peças se encontram: a câmera converte tela em mundo, o
 * {@link WorldRenderer} converte mundo em tile, e a simulação resolve o
 * resto. Sem seleção de poder, sem espera, sem custo — um poder só, para
 * provar o caminho inteiro antes de existir interface para escolher outro.
 */
public final class MundoVivoGame extends ApplicationAdapter {

    private SpriteBatch batch;
    private OrthographicCamera camera;
    private CameraController controller;
    private WorldRenderer worldRenderer;
    private WaterRenderer waterRenderer;
    private TerritoryRenderer territoryRenderer;
    private CreatureRenderer creatureRenderer;
    private Simulation simulation;
    private LabelRenderer labels;
    private WorldStorage storage;

    /** Quanto tempo um aviso fica na tela, e quanto vale a confirmação. */
    private static final float MESSAGE_SECONDS = 4f;

    /** Tempo mínimo entre pedir e confirmar um mundo novo. */
    private static final float READING_SECONDS = 0.6f;

    /** Quanto de um quadro de 16,6 ms a simulação pode usar antes de parar. */
    private static final long SIMULATION_BUDGET_NANOS = 10_000_000L;

    /** Menor botão confortável para o dedo, em dp. */
    private static final float TOUCH_TARGET_DP = 48f;

    private final GameSpeed speed = new GameSpeed();
    private final ControlBar controls = new ControlBar();
    private boolean showKingdoms = true;

    private String message;
    private float messageSecondsLeft;
    private float confirmSecondsLeft;

    /** Em volta do mapa também é mar. */
    private static final Color SEA = new Color(TileType.DEEP_OCEAN.colorRgba8888());

    /** O enquadramento inicial só acontece uma vez; girar a tela não deve resetar o zoom. */
    private boolean framed;

    /**
     * Reaproveitado a cada toque em vez de alocado: {@code unproject}
     * escreve no vetor que recebe, e o resto do jogo evita lixo por quadro
     * pelo mesmo motivo.
     */
    private final Vector3 touchPoint = new Vector3();

    /** Projeção em pixels de tela, para os textos. */
    private final Matrix4 screen = new Matrix4();

    @Override
    public void create() {
        batch = new SpriteBatch();
        camera = new OrthographicCamera();

        labels = new LabelRenderer();
        storage = new WorldStorage(Gdx.files.local("").file());

        openWorld();

        controller = new CameraController(
                camera, worldRenderer.worldPixelWidth(), worldRenderer.worldPixelHeight());
        controller.onTap(this::onTap);
        refreshControls();

        Gdx.input.setInputProcessor(new InputMultiplexer(new GestureDetector(controller), controller));
    }

    /**
     * Traz o mundo salvo ou, se não houver um que preste, cria outro.
     *
     * <p>Nada aqui pode derrubar o jogo: um arquivo estragado que fechasse o
     * app fecharia de novo a cada abertura, para sempre.
     */
    private void openWorld() {
        if (storage.exists()) {
            try {
                Simulation saved = storage.load(new CreatureConfig());
                if (saved.population() > 0) {
                    show(saved, "mundo carregado");
                    say("Seu mundo voltou de onde parou");
                    return;
                }
                // Todos morreram: não há mais o que acontecer nele.
                Gdx.app.log("MundoVivo", "mundo salvo sem ninguém vivo; criando outro");
            } catch (IOException e) {
                Gdx.app.error("MundoVivo", "não consegui abrir o mundo salvo", e);
                say("Não consegui abrir o mundo salvo. Criei outro");
                setUnreadableAside();
            }
        }
        createWorld(System.nanoTime());
    }

    private void setUnreadableAside() {
        try {
            storage.setAside();
        } catch (IOException e) {
            Gdx.app.error("MundoVivo", "não consegui guardar o save estragado", e);
        }
    }

    private void createWorld(long seed) {
        World world = WorldGenerator.generate(WorldConfig.medium(seed));
        show(new Simulation(world, new CreatureConfig()), "mundo criado");
    }

    private void show(Simulation next, String how) {
        simulation = next;
        World world = next.world();
        buildRenderers();

        Gdx.app.log("MundoVivo", how + ": " + world.width() + "x" + world.height()
                + " seed=" + world.seed()
                + " terra=" + Math.round(world.landFraction() * 100f) + "%"
                + " populacao=" + simulation.population());
    }

    /** Troca o desenho pelo do mundo atual, liberando o anterior. */
    private void buildRenderers() {
        // As texturas antigas precisam ser liberadas explicitamente: elas
        // vivem na GPU e o coletor de lixo do Java não as alcança.
        disposeRenderers();
        worldRenderer = new WorldRenderer(simulation.world());
        waterRenderer = new WaterRenderer(simulation.world());
        territoryRenderer = new TerritoryRenderer(simulation);
        creatureRenderer = new CreatureRenderer(worldRenderer, simulation);
    }

    /** Pixels de tela por pixel de boneco, no mínimo: 1 no PC, 2 num celular. */
    private static int creaturePixelSize() {
        return Math.max(1, Math.round(Gdx.graphics.getDensity() / 1.5f));
    }

    private void disposeRenderers() {
        if (worldRenderer != null) {
            worldRenderer.dispose();
            waterRenderer.dispose();
        }
        if (territoryRenderer != null) {
            territoryRenderer.dispose();
        }
        if (creatureRenderer != null) {
            creatureRenderer.dispose();
        }
    }

    private void say(String text) {
        message = text;
        messageSecondsLeft = MESSAGE_SECONDS;
    }

    /**
     * O primeiro toque em "Mundo novo" avisa; o segundo, com o aviso na
     * tela, confirma. Um toque duplo sem querer não vale: o segundo precisa
     * de tempo para a pessoa ter lido.
     */
    private void askToRegenerate() {
        if (confirmSecondsLeft <= 0f) {
            confirmSecondsLeft = MESSAGE_SECONDS;
            say("Toque de novo em Mundo novo para apagar este");
        } else if (confirmSecondsLeft < MESSAGE_SECONDS - READING_SECONDS) {
            confirmSecondsLeft = 0f;
            regenerate();
            say("Mundo novo");
        }
    }

    /** Todo toque simples entra aqui: primeiro os botões, depois o mundo. */
    private void onTap(float screenX, float screenY) {
        // O toque vem com Y para baixo; os botões usam Y para cima.
        ControlBar.Button button = controls.at(screenX, Gdx.graphics.getHeight() - screenY);
        if (button == null) {
            strikeAt(screenX, screenY);
            return;
        }
        switch (button) {
            case PAUSE:
                speed.togglePause();
                break;
            case SPEED:
                speed.next();
                break;
            case KINGDOMS:
                showKingdoms = !showKingdoms;
                break;
            case NEW_WORLD:
                askToRegenerate();
                break;
            default:
                throw new IllegalStateException("botão desconhecido: " + button);
        }
        refreshControls();
    }

    private void refreshControls() {
        controls.setText(ControlBar.Button.PAUSE, speed.paused() ? "Continuar" : "Pausar");
        controls.setText(ControlBar.Button.SPEED, "Velocidade " + speed.multiplier() + "x");
        controls.setText(ControlBar.Button.KINGDOMS, showKingdoms ? "Reinos: sim" : "Reinos: não");
    }

    /**
     * Avança o mundo na velocidade escolhida, sem deixar o jogo engasgar:
     * com gente demais, ele anda menos do que o pedido em vez de travar.
     */
    private void advance(float delta) {
        long start = System.nanoTime();
        for (int i = speed.stepsPerFrame(); i > 0; i--) {
            simulation.step(delta);
            if (System.nanoTime() - start > SIMULATION_BUDGET_NANOS) {
                break;
            }
        }
    }

    /**
     * Fere a criatura no tile tocado, se houver alguma.
     *
     * <p>O caminho completo do dedo até a simulação: a coordenada chega em
     * pixels de tela, a câmera a converte para coordenada de mundo levando
     * em conta arraste e zoom atuais, o renderizador a converte para tile
     * desfazendo a inversão vertical do desenho, e a simulação procura
     * quem está ali.
     *
     * <p>Toque no vazio, no mar ou fora do mundo não faz nada — e não é
     * erro. Errar o alvo é parte de mirar.
     *
     * @param screenX coordenada X do toque, em pixels de tela
     * @param screenY coordenada Y do toque, em pixels de tela
     */
    private void strikeAt(float screenX, float screenY) {
        touchPoint.set(screenX, screenY, 0f);
        camera.unproject(touchPoint);

        simulation.strikeAt(
                worldRenderer.tileX(touchPoint.x),
                worldRenderer.tileY(touchPoint.y));
    }

    /** Descarta o mundo atual e gera outro com uma semente nova. */
    public void regenerate() {
        createWorld(System.nanoTime());

        // A câmera é reaproveitada porque o tamanho do mundo não muda entre
        // gerações. Se um dia o jogador puder escolher o tamanho do mapa,
        // este é o ponto que precisa recriar o CameraController.
    }

    @Override
    public void resize(int width, int height) {
        if (width == 0 || height == 0) {
            return;
        }
        controller.resize(width, height);
        labels.resize(height);
        controls.layout(labels, width, TOUCH_TARGET_DP * Gdx.graphics.getDensity());
        if (!framed) {
            controller.fillScreen();
            framed = true;
        }
    }

    @Override
    public void render() {
        float delta = Gdx.graphics.getDeltaTime();
        advance(delta);
        messageSecondsLeft -= delta;
        confirmSecondsLeft -= delta;

        ScreenUtils.clear(SEA);

        controller.update();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        worldRenderer.render(batch);
        waterRenderer.render(batch, camera, delta);
        if (showKingdoms) {
            territoryRenderer.render(batch, camera.zoom * creaturePixelSize());
        }
        creatureRenderer.render(batch, camera.zoom * creaturePixelSize());

        // Daqui em diante em pixels de tela: a letra não cresce com o zoom.
        batch.setProjectionMatrix(screen.setToOrtho2D(
                0f, 0f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight()));
        if (showKingdoms) {
            territoryRenderer.renderNames(batch, camera, labels, delta);
        }
        controls.render(batch, labels);
        if (messageSecondsLeft > 0f) {
            labels.draw(batch, message,
                    Gdx.graphics.getWidth() * 0.5f, controls.top() + labels.lineHeight());
        }
        batch.end();
    }

    /** O app saiu da frente, ou a janela está fechando: é a hora de salvar. */
    @Override
    public void pause() {
        try {
            storage.save(simulation);
            Gdx.app.log("MundoVivo", "mundo salvo: seed=" + simulation.world().seed()
                    + " populacao=" + simulation.population());
        } catch (IOException e) {
            Gdx.app.error("MundoVivo", "não consegui salvar o mundo", e);
            say("Não consegui salvar o mundo");
        }
    }

    /** O Android pode ter jogado as texturas fora enquanto o app dormia. */
    @Override
    public void resume() {
        buildRenderers();
    }

    @Override
    public void dispose() {
        disposeRenderers();
        if (labels != null) {
            labels.dispose();
        }
        if (batch != null) {
            batch.dispose();
        }
    }
}
