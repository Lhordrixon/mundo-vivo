package com.emannuel.mundovivo;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.emannuel.mundovivo.render.CameraController;
import com.emannuel.mundovivo.render.CreatureRenderer;
import com.emannuel.mundovivo.render.LabelRenderer;
import com.emannuel.mundovivo.render.TerritoryRenderer;
import com.emannuel.mundovivo.render.WorldRenderer;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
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
 * <p>Segurar o dedo cria outro mundo, mas só na segunda vez seguida: a
 * primeira avisa. Sem o aviso, um gesto distraído apagaria o mundo salvo.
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
    private TerritoryRenderer territoryRenderer;
    private CreatureRenderer creatureRenderer;
    private Simulation simulation;
    private LabelRenderer labels;
    private WorldStorage storage;

    /** Quanto tempo um aviso fica na tela, e quanto vale a confirmação. */
    private static final float MESSAGE_SECONDS = 4f;

    private String message;
    private float messageSecondsLeft;
    private float confirmSecondsLeft;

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
        controller.onLongPress(this::askToRegenerate);
        controller.onTap(this::strikeAt);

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
        territoryRenderer = new TerritoryRenderer(simulation);
        creatureRenderer = new CreatureRenderer(worldRenderer);
    }

    private void disposeRenderers() {
        if (worldRenderer != null) {
            worldRenderer.dispose();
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

    /** Primeiro toque longo avisa; o segundo, com o aviso na tela, confirma. */
    private void askToRegenerate() {
        if (confirmSecondsLeft > 0f) {
            confirmSecondsLeft = 0f;
            regenerate();
            say("Mundo novo");
        } else {
            confirmSecondsLeft = MESSAGE_SECONDS;
            say("Segure de novo para trocar este mundo por outro");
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
        if (!framed) {
            controller.fitWorld();
            framed = true;
        }
    }

    @Override
    public void render() {
        float delta = Gdx.graphics.getDeltaTime();
        simulation.step(delta);
        messageSecondsLeft -= delta;
        confirmSecondsLeft -= delta;

        ScreenUtils.clear(0.04f, 0.06f, 0.09f, 1f);

        controller.update();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        worldRenderer.render(batch);
        territoryRenderer.render(batch);
        creatureRenderer.render(batch, simulation);

        // Daqui em diante em pixels de tela: a letra não cresce com o zoom.
        batch.setProjectionMatrix(screen.setToOrtho2D(
                0f, 0f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight()));
        territoryRenderer.renderNames(batch, camera, labels, delta);
        if (messageSecondsLeft > 0f) {
            labels.draw(batch, message,
                    Gdx.graphics.getWidth() * 0.5f, Gdx.graphics.getHeight() * 0.12f);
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
