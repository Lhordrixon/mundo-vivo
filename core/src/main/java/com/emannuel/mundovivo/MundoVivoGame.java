package com.emannuel.mundovivo;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.emannuel.mundovivo.Synth.Voice;
import com.emannuel.mundovivo.render.CameraController;
import com.emannuel.mundovivo.render.ChroniclePanel;
import com.emannuel.mundovivo.render.ControlBar;
import com.emannuel.mundovivo.render.CreatureCard;
import com.emannuel.mundovivo.render.CreatureRenderer;
import com.emannuel.mundovivo.render.DamTouch;
import com.emannuel.mundovivo.render.EffectRenderer;
import com.emannuel.mundovivo.render.ForceRenderer;
import com.emannuel.mundovivo.render.MonsterRenderer;
import com.emannuel.mundovivo.render.Icons;
import com.emannuel.mundovivo.render.LabelRenderer;
import com.emannuel.mundovivo.render.NewsScreen;
import com.emannuel.mundovivo.render.SkyRenderer;
import com.emannuel.mundovivo.render.TerritoryRenderer;
import com.emannuel.mundovivo.render.TouchReply;
import com.emannuel.mundovivo.render.View;
import com.emannuel.mundovivo.render.VillageRenderer;
import com.emannuel.mundovivo.render.WaterRenderer;
import com.emannuel.mundovivo.render.WorldNumbers;
import com.emannuel.mundovivo.render.Toll;
import com.emannuel.mundovivo.render.WorldPlate;
import com.emannuel.mundovivo.render.WorldRenderer;
import com.emannuel.mundovivo.sim.Forces;
import com.emannuel.mundovivo.sim.Monsters;
import com.emannuel.mundovivo.render.SpellRenderer;
import com.emannuel.mundovivo.render.GroundMarks;
import com.emannuel.mundovivo.sim.Summons;
import com.emannuel.mundovivo.sim.Spells;
import com.emannuel.mundovivo.sim.PlayerPowers;
import com.emannuel.mundovivo.sim.Waters;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.render.ChronicleText;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.WorldSave;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Territory;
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
 * reinos e abre o menu, com os mundos salvos ({@link WorldMenu}) e as leis
 * deste. Embaixo ficam os poderes: a pessoa escolhe um e toca no mapa. O que
 * cada poder faz com o mundo está em {@link PlayerPowers}; aqui mora o caminho
 * do dedo até o tile.
 */
public final class MundoVivoGame extends ApplicationAdapter {

    private SpriteBatch batch;
    private OrthographicCamera camera;
    /** Quanto o dedo anda na fileira de poderes até deixar de ser toque. */
    private static final float SLIDE_DP = 8f;

    private CameraController controller;
    private GestureDetector gestures;
    private WorldRenderer worldRenderer;
    private SkyRenderer sky;
    private WaterRenderer waterRenderer;
    private TerritoryRenderer territoryRenderer;
    private VillageRenderer villageRenderer;
    private CreatureRenderer creatureRenderer;
    private EffectRenderer effects;
    private TouchReply reply;
    private NewsScreen news;
    private ForceRenderer forces;
    private MonsterRenderer monsterRenderer;
    private final GroundMarks marks = new GroundMarks();
    private SpellRenderer spellRenderer;
    private com.emannuel.mundovivo.render.LifeRenderer lifeRenderer;
    private int seenFeasts;
    private int seenBurials;
    private int seenGates;
    private int seenMixes;
    private int seenImpacts;
    private int seenGroundChanges;
    private Icons icons;
    private Simulation simulation;
    private PlayerPowers powers;
    private LabelRenderer labels;
    private ChroniclePanel chronicle;
    private final CreatureCard card = new CreatureCard();
    private WorldPlate plate;
    private WorldStorage storage;
    private SoundPlayer sounds;
    private final Ear ear = new Ear();

    /** Quanto tempo um aviso fica na tela, e quanto vale a confirmação. */
    private static final float MESSAGE_SECONDS = 4f;

    /**
     * De quanto em quanto se salva com o jogo aberto. Passado o primeiro
     * tempo, espera uma hora em que o tranco não se note (pausa ou página
     * aberta); passado o segundo, salva de qualquer jeito.
     */
    private static final float SAVE_WHEN_QUIET_SECONDS = 90f;
    private static final float SAVE_ANYWAY_SECONDS = 300f;

    /** Depois do golpe, por quanto tempo nenhuma notícia de outro canto tapa a vila. */
    private static final float QUIET_SECONDS = 40f;
    private float quietUntil = -1f;

    /** Quanto de um quadro de 16,6 ms a simulação pode usar antes de parar. */
    private static final long SIMULATION_BUDGET_NANOS = 10_000_000L;

    /** Altura de um botão com desenho e nome, em dp. O dedo pede 48. */
    private static final float BUTTON_DP = 48f;

    /** O que a pessoa escolheu para este aparelho, em qualquer mundo. */
    private static final String CHOICES = "mundo-vivo";
    private static final String SOUND_ON = "som";
    private static final String NEWS_SEEN = "novidades";

    /** De quanto em quanto o arraste dá uma pincelada: menos que o pincel, sem vãos. */
    private static final float SMALLEST_STEP_TILES = 0.7f;
    private static final float STEP_PER_REACH = 0.75f;

    /** Folga para acertar uma pessoa com o dedo, sem engolir a terra em volta. */
    private static final float FINGER_DP = 20f;
    private static final float MAX_FINGER_TILES = 2f;

    private final GameSpeed speed = new GameSpeed();
    private final ControlBar controls = new ControlBar();
    private boolean showKingdoms = true;

    /** O poder escolhido, ou {@code null} para só olhar e mover o mapa. */
    private ControlBar.Button power;

    /** O grupo de poderes aberto, ou {@code null}. */
    private ControlBar.Button group;

    /** O pincel, que continua do mesmo tamanho de um poder para o outro. */
    private PlayerPowers.Size size = PlayerPowers.Size.MEDIUM;

    /** Guerra e paz pedem dois reinos: o primeiro já tocado, ou nenhum. */
    private int firstKingdom = Territory.UNCLAIMED;

    private WorldMenu menu;
    private float sinceSave;

    /** A última gravação com o jogo aberto, que pode ainda estar em curso. */
    private Thread writing;

    private static final String HINT_READ = "Mundo novo. Toque em alguém para conhecer, ou abra os poderes";
    private static final String HINT_EMPTY = "Ninguém vive mais aqui. Crie gente, ou abra outro mundo no menu";
    private static final String HINT_CHOOSE = "Escolha um poder";
    private static final String HINT_CREATE = "Toque ou arraste no chão para criar. Dois dedos movem o mapa";
    private static final String HINT_MONSTER = "Toque no mapa para chamar o monstro. Os seus raios o ferem";
    private static final String HINT_LEGEND = "Toque no mapa para chamar a lendária. Só uma por vez, e ela vai embora sozinha";
    private static final String HINT_PAINT = "Arraste um dedo para pintar. Dois dedos movem o mapa";
    private static final String HINT_HEAL = "Toque em quem está ferido para curar";
    private static final String HINT_PLANT = "Arraste um dedo para plantar mudas. Dois dedos movem o mapa";
    private static final String HINT_FIRE = "Toque em mata, capim ou casa. A chuva apaga";
    private static final String HINT_LIGHTNING = "Toque no mapa para soltar um raio";
    private static final String HINT_RAIN = "Toque no mapa para fazer chover";
    private static final String HINT_HEALING_RAIN = "Toque no mapa: sara aos poucos quem ficar embaixo";
    private static final String HINT_METEOR = "Toque onde ele vai cair. Quem vê o clarão corre";
    private static final String HINT_TORNADO = "Toque para soltar. Depois ele anda sozinho";
    private static final String HINT_QUAKE = "Toque no centro. Casa de pedra cai mais";
    private static final String HINT_VOLCANO = "Toque para erguer um, ou para acordar o que dorme";
    private static final String HINT_ERASE_GROUND = "Arraste: o chão volta a ser o do começo do mundo";
    private static final String HINT_DEMOLISH = "Arraste sobre casas e lavouras. Não fere ninguém";
    private static final String HINT_ERASE_ONE = "Toque em quem vai sumir. Com o pincel maior, some quem estiver embaixo";
    private static final String HINT_ERASE_LIFE = "Some toda gente e todo bicho embaixo do dedo. Pincel 1 tira um só";
    private static final String HINT_DAM = "Segure o dedo num rio para ver aonde a água iria";
    private static final String HINT_DAM_HELD = "Solte no rio para erguer, ou fora dele para desistir";
    private static final String HINT_DAM_SHOWN = "Toque de novo ali para erguer, ou fora para desistir";
    private static final String HINT_WAR = "Toque no reino que vai atacar";
    private static final String HINT_PEACE = "Toque em um dos dois reinos";

    /** Os pincéis, na ordem dos botões de terreno. */
    private static final PlayerPowers.Brush[] BRUSHES = PlayerPowers.Brush.values();

    private final DamHand damHand = new DamHand();

    private String message;
    private float messageSecondsLeft;
    /** Quantas placas de largura tem a faixa dos avisos. */
    private static final float NOTICE_WIDTH = 1.25f;

    /** Em volta do mapa também é mar. */
    private static final Color SEA = new Color(WorldRenderer.seaColor());

    /** O enquadramento inicial só acontece uma vez; girar a tela não deve resetar o zoom. */
    private boolean framed;

    /**
     * Reaproveitado a cada toque em vez de alocado: {@code unproject}
     * escreve no vetor que recebe, e o resto do jogo evita lixo por quadro
     * pelo mesmo motivo.
     */
    private final Vector3 touchPoint = new Vector3();

    private final View view = new View();

    private final FrameMeter meter = new FrameMeter();
    private boolean seenLight = true;

    /** Quando o jogo começou a abrir; zero depois da primeira imagem. */
    private long openingSince;

    /** Projeção em pixels de tela, para os textos. */
    private final Matrix4 screen = new Matrix4();

    @Override
    public void create() {
        openingSince = System.nanoTime();
        batch = new SpriteBatch();
        camera = new OrthographicCamera();

        labels = new LabelRenderer();
        icons = new Icons();
        news = new NewsScreen(icons);
        chronicle = new ChroniclePanel();
        plate = new WorldPlate();
        storage = new WorldStorage(Gdx.files.local("").file());
        menu = new WorldMenu(storage, new WorldMenu.Actions() {
            @Override
            public void open(int slot) {
                switchTo(slot);
            }

            @Override
            public void create() {
                startAnotherWorld();
            }

            @Override
            public void delete(int slot) {
                changeFiles(() -> storage.delete(slot));
            }

            @Override
            public void restoreDeleted() {
                changeFiles(storage::restoreDeleted);
            }

            @Override
            public void news() {
                openNews();
            }
        });
        chronicle.setWorlds(() -> menu.page(simulation));

        openWorld();

        controller = new CameraController(
                camera, worldRenderer.worldPixelWidth(), worldRenderer.worldPixelHeight());
        controller.onTap(this::onTap);
        controller.onDrag(this::onDrag);
        gestures = new GestureDetector(controller);
        sounds = new SoundPlayer(Gdx.app.getPreferences(CHOICES).getBoolean(SOUND_ON, true));
        refreshControls();
        if (Gdx.app.getPreferences(CHOICES).getInteger(NEWS_SEEN, 0) < NewsScreen.EDITION) {
            openNews();
        }

        Gdx.input.setInputProcessor(new InputMultiplexer(new ButtonPress(), damHand, gestures, controller));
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
                show(storage.load(new CreatureConfig()), "mundo carregado");
                say(simulation.population() > 0 ? "Seu mundo voltou. Toque ou arraste no chão, e alguém nasce ali" : HINT_EMPTY);
                return;
            } catch (IOException e) {
                Gdx.app.error("MundoVivo", "não consegui abrir o mundo salvo", e);
                say("Não consegui abrir o mundo salvo. Criei outro");
                setUnreadableAside();
            }
        }
        if (message == null) {
            say(HINT_READ);
        }
        createWorld(System.nanoTime());
    }

    private void openNews() {
        chronicle.close();
        news.open();
        Preferences choices = Gdx.app.getPreferences(CHOICES);
        choices.putInteger(NEWS_SEEN, NewsScreen.EDITION);
        choices.flush();
        Gdx.app.log("MundoVivo", "novidades abertas");
    }

    /** O botão afunda assim que o dedo encosta, antes de se saber se é toque ou arraste. */
    private final class ButtonPress extends InputAdapter {
        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            if (!news.isOpen()) {
                controls.press(buttonAt(screenX, screenY));
            }
            onRow = pointer == 0 && !news.isOpen() && controls.canScroll(screenX, Gdx.graphics.getHeight() - screenY);
            slid = false;
            startX = screenX;
            lastX = screenX;
            return false;
        }

        // A fileira de poderes que não cabe na tela corre com o dedo.
        private boolean onRow;
        private boolean slid;
        private int startX;
        private int lastX;

        @Override
        public boolean touchDragged(int screenX, int screenY, int pointer) {
            if (!onRow || pointer != 0) {
                return false;
            }
            if (!slid && Math.abs(screenX - startX) > SLIDE_DP * Gdx.graphics.getDensity()) {
                slid = true;
                controls.press(null);
                gestures.cancel(); // já não é toque
            }
            if (slid) {
                controls.scroll(lastX - screenX);
            }
            lastX = screenX;
            return true;
        }

        @Override
        public boolean touchUp(int screenX, int screenY, int pointer, int button) {
            controls.press(null);
            boolean consumed = slid && pointer == 0;
            onRow = false;
            slid = false;
            return consumed;
        }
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
        powers = new PlayerPowers(next);
        chronicle.show(next);
        card.show(next);
        plate.show(next);
        toll = new Toll(next);
        ear.enter(next);
        World world = next.world();
        buildRenderers();

        meter.restart();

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
        worldRenderer = new WorldRenderer(simulation);
        sky = new SkyRenderer(simulation);
        waterRenderer = new WaterRenderer(simulation);
        damHand.startOver();
        territoryRenderer = new TerritoryRenderer(simulation);
        villageRenderer = new VillageRenderer(simulation);
        creatureRenderer = new CreatureRenderer(worldRenderer, villageRenderer, simulation);
        effects = new EffectRenderer(icons, worldRenderer.worldPixelHeight());
        creatureRenderer.shedInto(effects);
        forces = new ForceRenderer(simulation);
        creatureRenderer.fear(forces);
        monsterRenderer = new MonsterRenderer(simulation, icons, effects, worldRenderer.worldPixelHeight());
        seenGroundChanges = simulation.monsters().changes();
        marks.clear();
        spellRenderer = new SpellRenderer(simulation, icons, effects, marks, worldRenderer.worldPixelHeight());
        lifeRenderer = creatureRenderer.life(icons);
        seenFeasts = simulation.customs().feasts();
        seenBurials = simulation.customs().burials();
        seenGates = simulation.customs().gatesFallen();
        seenMixes = simulation.spells().mixes();
        seenImpacts = simulation.forces().impacts();
        reply = new TouchReply(simulation, worldRenderer, villageRenderer, creatureRenderer, effects);
        shownLife = newestLife();
    }

    /** Pixels de tela por pixel de boneco, no mínimo: 1 no PC, 2 num celular. */
    private static int creaturePixelSize() {
        return Math.max(1, Math.round(Gdx.graphics.getDensity() / 1.5f));
    }

    private void disposeRenderers() {
        if (worldRenderer != null) {
            worldRenderer.dispose();
            waterRenderer.dispose();
            sky.dispose();
        }
        if (territoryRenderer != null) {
            territoryRenderer.dispose();
        }
        if (creatureRenderer != null) {
            villageRenderer.dispose();
            effects.dispose();
            forces.dispose();
        }
    }

    private void say(String text) {
        message = text;
        messageSecondsLeft = MESSAGE_SECONDS;
    }

    // ------------------------------------------------------------- os mundos

    private interface FileWork {
        void run() throws IOException;
    }

    /** Guarda o mundo aberto e traz o do lugar escolhido. Se algo falha, fica tudo como estava. */
    private void switchTo(int slot) {
        if (!save()) {
            return;
        }
        try {
            Simulation other = storage.load(slot, new CreatureConfig());
            storage.choose(slot);
            show(other, "mundo carregado");
            say(simulation.population() > 0 ? "Aberto: " + WorldNumbers.worldName(other.world().seed()) : HINT_EMPTY);
            arrive();
        } catch (IOException e) {
            Gdx.app.error("MundoVivo", "não consegui abrir o mundo do lugar " + slot, e);
            say("Não consegui abrir esse mundo. Ele continua guardado");
        }
    }

    /** O mundo aberto fica salvo no lugar dele, e o novo vai para um vazio. */
    private void startAnotherWorld() {
        if (!save()) {
            return;
        }
        try {
            storage.choose(storage.freeSlot());
        } catch (IOException e) {
            Gdx.app.error("MundoVivo", "não consegui anotar o mundo novo", e);
            say("Não consegui criar outro mundo");
            return;
        }
        createWorld(System.nanoTime());
        arrive();
        save(); // já ocupa o lugar dele, mesmo se o jogo cair
        say(HINT_READ);
    }

    private void changeFiles(FileWork work) {
        try {
            work.run();
        } catch (IOException e) {
            Gdx.app.error("MundoVivo", "não consegui mexer nos mundos salvos", e);
            say("Não consegui. Os mundos continuam como estavam");
        }
        menu.refresh();
    }

    /** @return se deu certo; se não, a pessoa já foi avisada */
    private boolean save() {
        sinceSave = 0f;
        waitForWriting();
        try {
            storage.save(simulation);
            Gdx.app.log("MundoVivo", "mundo salvo: seed=" + simulation.world().seed()
                    + " populacao=" + simulation.population());
            return true;
        } catch (IOException e) {
            Gdx.app.error("MundoVivo", "não consegui salvar o mundo", e);
            say("Não consegui salvar o mundo");
            return false;
        } finally {
            menu.refresh();
        }
    }

    /** Copia o mundo agora, entre dois passos, e grava a cópia sem segurar o jogo. */
    private void saveFromTimeToTime(float delta) {
        sinceSave += delta;
        boolean quiet = speed.paused() || chronicle.isOpen();
        if (sinceSave < (quiet ? SAVE_WHEN_QUIET_SECONDS : SAVE_ANYWAY_SECONDS)) {
            return;
        }
        sinceSave = 0f;
        byte[] world = WorldSave.toBytes(simulation);
        int slot = storage.current();
        writing = new Thread(() -> {
            try {
                storage.write(slot, world);
                Gdx.app.log("MundoVivo", "mundo salvo com o jogo aberto: " + world.length + " bytes");
            } catch (IOException e) {
                Gdx.app.error("MundoVivo", "não consegui salvar com o jogo aberto", e);
            }
        }, "salvar o mundo");
        writing.start();
    }

    /** Uma cópia de antes não pode cair por cima de um save de agora. */
    private void waitForWriting() {
        if (writing == null) {
            return;
        }
        try {
            writing.join();
            writing = null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Todo toque simples entra aqui: primeiro os botões, depois o mundo. */
    private void onTap(float screenX, float screenY) {
        if (news.isOpen()) {
            sounds.play(news.tap(screenX, Gdx.graphics.getHeight() - screenY) ? Voice.HELLO : Voice.CLICK);
            if (!news.isOpen()) {
                Gdx.app.log("MundoVivo", "novidades fechadas");
            }
            return;
        }
        if (chronicle.contains(screenX, Gdx.graphics.getHeight() - screenY)) {
            chronicle.tap(screenX, Gdx.graphics.getHeight() - screenY);
            return;
        }
        if (power == null && card.contains(screenX, Gdx.graphics.getHeight() - screenY)) {
            Creature person = card.person();
            if (person != null) {
                messageSecondsLeft = 0f;
                letGo();
                card.close();
                chronicle.openPerson(person);
                Gdx.app.log("MundoVivo", "crônica aberta: pessoa " + person.id);
            }
            return;
        }
        if (!chronicle.isOpen() && plate.contains(screenX, Gdx.graphics.getHeight() - screenY)) {
            messageSecondsLeft = 0f;
            letGo();
            chronicle.openNumbers();
            Gdx.app.log("MundoVivo", "crônica aberta: números");
            return;
        }
        if (controls.page(screenX, Gdx.graphics.getHeight() - screenY)) {
            sounds.play(Voice.CLICK);
            return;
        }
        ControlBar.Button button = buttonAt(screenX, screenY);
        if (button == null) {
            usePower(screenX, screenY);
            return;
        }
        sounds.play(Voice.CLICK);
        firstKingdom = Territory.UNCLAIMED;
        if (button.isGroup() || button.isPower() || button == ControlBar.Button.MENU) {
            card.close();
        }
        if (button == ControlBar.Button.POWERS) {
            unfold(!controls.isUnfolded());
            chronicle.close();
        } else if (button == ControlBar.Button.BACK) {
            group = null;
        } else if (button == ControlBar.Button.RELEASE) {
            letGo();
        } else if (button == ControlBar.Button.SIZE) {
            size = size.next();
            Gdx.app.log("MundoVivo", "pincel de " + size.width());
        } else if (button.isGroup()) {
            group = button;
            power = group.first();
            Gdx.app.log("MundoVivo", "grupo aberto: " + group);
            chronicle.close();
            messageSecondsLeft = 0f; // a dica vale mais que o aviso
        } else if (button.isPower()) {
            power = button == power ? null : button; // tocar de novo solta
            Gdx.app.log("MundoVivo", "poder na mão: " + power);
            messageSecondsLeft = 0f;
        } else {
            pressGameButton(button);
        }
        refreshControls();
    }

    /** Por quanto tempo se vê a ficha de quem acaba de ser criado. */
    private static final float NEWBORN_SECONDS = 6f;
    /** Quanto do mundo se vê ao chegar, em tiles de altura: uma vila inteira, e só ela. */
    private static final float ARRIVAL_TILES = 18f;
    /** Até onde a vila vizinha ainda entra no quadro da chegada, em tiles. */
    private static final float NEIGHBOUR_TILES = 22f;

    /**
     * Quem abre um mundo cai no meio de uma vila com gente e com folga em
     * volta, com a mão livre e a tela limpa: primeiro se olha a vila.
     */
    private void arrive() {
        chronicle.close();
        letGo();
        Villages villages = simulation.villages();
        int home = Villages.NONE;
        float best = 0f;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && (home == Villages.NONE || roomOf(v) > best)) {
                home = v;
                best = roomOf(v);
            }
        }
        if (home != Villages.NONE) {
            frame(home);
        } else if (simulation.population() > 0) {
            Creature someone = simulation.creatures().activeAt(0);
            lookAt(someone.x, someone.y);
        } else {
            controller.fillScreen();
        }
    }

    /** Telhado sobe isto acima do tile da casa, e os botões do alto cobrem isto da tela, em tiles. */
    private static final float ROOF_TILES = 2.5f;
    private static final float UNDER_BUTTONS_TILES = 1.2f;
    /** Até onde uma casa ainda é desta vila, no quadro da chegada. */
    private static final int FRAME_TILES = 11;

    /** Põe no meio do quadro as casas, e não o tile do meio da vila: a da praia ficava no alto, com a tela cheia de mar. */
    private void frame(int home) {
        Villages villages = simulation.villages();
        int width = simulation.world().width();
        int centerX = villages.centerOf(home) % width;
        int centerY = villages.centerOf(home) / width;
        int left = centerX;
        int right = centerX;
        int top = centerY;
        int bottom = centerY;
        for (int y = centerY - FRAME_TILES; y <= centerY + FRAME_TILES; y++) {
            for (int x = centerX - FRAME_TILES; x <= centerX + FRAME_TILES; x++) {
                if (simulation.world().inBounds(x, y) && (villages.villageAt(y * width + x) == home
                        || simulation.works().placeAt(y * width + x) != Works.Place.NONE && simulation.works().villageAt(y * width + x) == home)) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        lookAt((left + right) * 0.5f + 0.5f, (top - ROOF_TILES - UNDER_BUTTONS_TILES + bottom) * 0.5f + 0.5f);
    }

    /** Quanto do quadro da chegada seria mar, de 0 a 1. */
    private float seaAround(int v) {
        int width = simulation.world().width();
        int center = simulation.villages().centerOf(v);
        int sea = 0;
        int seen = 0;
        for (int dy = -9; dy <= 9; dy++) {
            for (int dx = -18; dx <= 18; dx++) {
                int x = center % width + dx;
                int y = center / width + dy;
                seen++;
                sea += !simulation.world().inBounds(x, y) || simulation.world().tileAtUnsafe(x, y).isWater() ? 1 : 0;
            }
        }
        return sea / (float) seen;
    }

    /** A gente da vila, menos metade da que mora nas vizinhas que apareceriam junto. */
    private float roomOf(int v) {
        Villages villages = simulation.villages();
        int width = simulation.world().width();
        int center = villages.centerOf(v);
        float room = villages.residentsOf(v) * (1f - 0.8f * seaAround(v)); // mar vazio não conta história
        for (int other = 0; other < Villages.CAPACITY; other++) {
            if (other != v && villages.exists(other)
                    && Math.abs(villages.centerOf(other) % width - center % width) < NEIGHBOUR_TILES
                    && Math.abs(villages.centerOf(other) / width - center / width) < NEIGHBOUR_TILES * 0.7f) {
                room -= villages.residentsOf(other) * 0.5f;
            }
        }
        return room;
    }

    private void lookAt(float tileX, float tileY) {
        controller.closeUp(tileX * WorldRenderer.TILE_SIZE, (simulation.world().height() - tileY) * WorldRenderer.TILE_SIZE,
                ARRIVAL_TILES * WorldRenderer.TILE_SIZE);
    }

    /** Fecha o grupo e solta o poder: a página vai ocupar o lugar deles. */
    private void letGo() {
        group = null;
        power = null;
        unfold(false);
    }

    /** Abre a fileira dos poderes onde ela parou, ou a recolhe. */
    private void unfold(boolean open) {
        controls.unfold(open);
        showMore(false);
        Gdx.app.log("MundoVivo", "poderes à mostra: " + open);
        refreshControls();
    }

    private void showMore(boolean value) {
        more = value;
        controls.showMore(value);
    }

    private boolean more;

    /** O que o último meteoro levou. */
    private Toll toll;

    /** Por quanto tempo se lê a dica de um poder que acaba de ser pego. Usado o poder, ela some. */
    private static final float HINT_SECONDS = 6f;
    private float hintSecondsLeft;
    private ControlBar.Button hinted;

    /** O que dizer do poder na mão agora, ou nada: quem já leu não precisa ler de novo. */
    private String currentHint(float delta) {
        ControlBar.Button now = power != null ? power : group;
        hintSecondsLeft = now != hinted ? HINT_SECONDS : hintSecondsLeft - delta;
        hinted = now;
        return now != null && (hintSecondsLeft > 0f || firstKingdom != Territory.UNCLAIMED) || damHand.isShowing() ? hint() : null;
    }

    private void pressGameButton(ControlBar.Button button) {
        switch (button) {
            case PAUSE:
                speed.togglePause();
                break;
            case SPEED:
                speed.run(speed.multiplier() == 1 ? 3 : speed.multiplier() == 3 ? 10 : 1);
                break;
            case MORE:
                showMore(!more);
                break;
            case KINGDOMS:
                showKingdoms = !showKingdoms;
                break;
            case SOUND:
                turnSound(!sounds.isOn());
                break;
            case MENU:
                if (chronicle.isMenuOpen()) {
                    chronicle.close();
                } else {
                    letGo();
                    messageSecondsLeft = 0f;
                    menu.refresh();
                    chronicle.openMenu();
                }
                Gdx.app.log("MundoVivo", "menu aberto: " + chronicle.isMenuOpen());
                break;
            default:
                throw new IllegalStateException("botão desconhecido: " + button);
        }
    }

    private void turnSound(boolean on) {
        sounds.turn(on);
        sounds.play(Voice.CLICK); // desligado, não toca
        Preferences choices = Gdx.app.getPreferences(CHOICES);
        choices.putBoolean(SOUND_ON, on);
        choices.flush();
        Gdx.app.log("MundoVivo", "som ligado: " + on);
    }

    /** O toque vem com Y para baixo; os botões usam Y para cima. */
    private ControlBar.Button buttonAt(float screenX, float screenY) {
        return controls.at(screenX, Gdx.graphics.getHeight() - screenY);
    }

    private void refreshControls() {
        if (power != ControlBar.Button.DAM) {
            damHand.letGo();
        }
        controls.setText(ControlBar.Button.PAUSE, speed.paused() ? "Continuar" : "Pausar");
        controls.setOn(ControlBar.Button.PAUSE, speed.paused());
        controls.setText(ControlBar.Button.SPEED, speed.multiplier() + "x");
        controls.setOn(ControlBar.Button.MORE, more);
        controls.setOn(ControlBar.Button.POWERS, controls.isUnfolded());
        controls.hold(power);
        controls.setOn(ControlBar.Button.KINGDOMS, showKingdoms);
        controls.setOn(ControlBar.Button.SOUND, sounds.isOn());
        for (ControlBar.Button button : ControlBar.Button.values()) {
            if (button.isPower() || button.isGroup()) {
                controls.setOn(button, button == power || button == group);
            }
        }
        controls.open(group);
        controls.showSize(power != null && power.isDragged() ? size : null);
    }

    /** O que o dedo faz agora, escrito acima da barra; nulo sem poder. */
    private String hint() {
        if (power == null) {
            return HINT_CHOOSE;
        }
        if (power.species != null) {
            return HINT_CREATE;
        }
        if (power.monster != null) {
            return power.monster.isLegend() ? HINT_LEGEND : HINT_MONSTER;
        }
        if (power.spell != null) {
            return ChronicleText.spellHint(power.spell);
        }
        if (power.summon != null) {
            return "Toque " + (power.summon == Summons.Kind.BALEIAO ? "no mar" : "no mapa") + " para chamar. "
                    + ChronicleText.summonWay(power.summon);
        }
        switch (power) {
            case HEAL:      return HINT_HEAL;
            case PLANT:     return HINT_PLANT;
            case RAIN:      return HINT_RAIN;
            case LIGHTNING: return HINT_LIGHTNING;
            case FIRE:      return HINT_FIRE;
            case HEALING_RAIN: return HINT_HEALING_RAIN;
            case METEOR:    return HINT_METEOR;
            case TORNADO:   return HINT_TORNADO;
            case QUAKE:     return HINT_QUAKE;
            case VOLCANO:   return HINT_VOLCANO;
            case ERASE_GROUND: return HINT_ERASE_GROUND;
            case DEMOLISH:  return HINT_DEMOLISH;
            case ERASE_LIFE: return size == PlayerPowers.Size.ONE ? HINT_ERASE_ONE : HINT_ERASE_LIFE;
            case DAM:       return !damHand.isShowing() ? HINT_DAM
                    : damHand.isHeld() ? HINT_DAM_HELD : HINT_DAM_SHOWN;
            case WAR:       return firstKingdom < 0 ? HINT_WAR
                    : "Agora toque em quem " + simulation.factions().nameOf(firstKingdom) + " vai atacar";
            case PEACE:     return firstKingdom < 0 ? HINT_PEACE
                    : "Agora toque em quem fará as pazes com " + simulation.factions().nameOf(firstKingdom);
            default:        return HINT_PAINT;
        }
    }

    /**
     * Avança o mundo na velocidade escolhida, sem deixar o jogo engasgar:
     * com gente demais, ele anda menos do que o pedido em vez de travar.
     */
    private void advance(float delta) {
        if (news.isOpen()) {
            return; // o mundo espera
        }
        // Em aparelho lento cada quadro cobre mais tempo que o maior passo: sem dividi-lo, o mundo inteiro andava em câmera lenta.
        int slices = GameSpeed.slices(delta, Simulation.MAX_STEP_SECONDS);
        float slice = GameSpeed.slice(delta, Simulation.MAX_STEP_SECONDS);
        // Na velocidade normal vale alcançar o relógio, mas nunca com mais de um terço do quadro.
        long budget = speed.multiplier() == 1 ? Math.max(SIMULATION_BUDGET_NANOS, (long) (delta * 0.33e9f)) : SIMULATION_BUDGET_NANOS;
        long start = System.nanoTime();
        for (int i = speed.stepsPerFrame() * slices; i > 0; i--) {
            simulation.step(slice);
            if (System.nanoTime() - start > budget) {
                break;
            }
        }
    }

    /**
     * Usa o poder escolhido no ponto tocado, em pixels de tela.
     *
     * <p>Tocar fora do mapa não faz nada, e não é erro.
     */
    private void usePower(float screenX, float screenY) {
        toTile(screenX, screenY);
        int x = (int) Math.floor(touchPoint.x);
        int y = (int) Math.floor(touchPoint.y);
        answer();
        if (controls.isUnfolded() || more) {
            unfold(false); // o dedo foi para o mundo: a barra sai da frente
        }
        if (power == null) {
            inspect(x, y);
            return;
        }
        apply(x, y);
    }

    /** Grosso para os grandes, fino para os miúdos. */
    private static float voiceOf(Species species) {
        switch (species) {
            case BEAR: case BISON: case SHARK: return 0.42f;
            case WOLF: case BOAR: case DELVER: return 0.55f;
            case HORNED: case TURTLE: return 0.62f;
            case GILLED: case SHEEP: return 0.82f;
            case FEATHERED: return 1.35f;
            case CAPPED: return 1.18f;
            case GULL: case FALCON: return 1.6f;
            case RABBIT: case FISH: return 1.9f;
            default: return 1f;
        }
    }

    /** Tudo o que o dedo toca responde na hora, com ou sem poder na mão. */
    private void answer() {
        Creature near = nearer(personAt(touchPoint.x, touchPoint.y),
                nearestIn(simulation.wildlife().animals(), touchPoint.x, touchPoint.y));
        Creature monster = simulation.monsters().nearest(touchPoint.x, touchPoint.y - 1f, 2.6f);
        if (monster != null) {
            monsterRenderer.poke(monster);
            sounds.play(Voice.CALL, 1f, 0f, 0.32f);
            return;
        }
        int summoned = simulation.summons().nearest(touchPoint.x, touchPoint.y - 1f, 2.4f);
        if (summoned >= 0) {
            spellRenderer.poke(summoned);
            sounds.play(Voice.SUMMON, 0.6f, 0f, 1.5f);
            if (power == null) {
                Summons.Kind kind = simulation.summons().kindOf(summoned);
                say(ChronicleText.summonName(kind) + ". " + ChronicleText.summonWay(kind));
            }
            return;
        }
        TouchReply.What what = reply.touch(touchPoint.x, touchPoint.y, near);
        // Cada um tem o seu tom de voz, e a criança fala mais fino.
        float pitch = near == null ? 1f
                : (0.86f + 0.07f * (near.id % 5)) * (near.isAdult(simulation.config()) ? 1f : 1.5f);
        switch (what) {
            case PERSON: sounds.play(Voice.HELLO, 1f, 0f, pitch * voiceOf(near.species)); break;
            case ANIMAL: sounds.play(Voice.CALL, 1f, 0f, pitch * voiceOf(near.species)); break;
            case HOUSE:  sounds.play(Voice.KNOCK); break;
            case PLANT:  sounds.play(Voice.LEAVES); break;
            case STONE:  sounds.play(Voice.CHIP); break;
            case WATER:  sounds.play(Voice.SPLASH); break;
            case GROUND: sounds.play(Voice.TUFT); break;
            default:     break;
        }
    }

    /** A cor do anel e dos torrões: a do que o dedo faz. */
    private static final Color GOOD = new Color(1f, 0.93f, 0.55f, 1f);
    private static final Color HARM = new Color(1f, 0.36f, 0.30f, 1f);
    private static final Color LEAF = new Color(0.45f, 0.80f, 0.35f, 1f);
    private static final Color EARTH = new Color(0.62f, 0.47f, 0.33f, 1f);
    /** Na ordem de {@link #BRUSHES}. */
    private static final Color[] SPLASHES = {
            new Color(0.70f, 0.90f, 1f, 1f), new Color(0.96f, 0.87f, 0.60f, 1f), LEAF,
            new Color(0.25f, 0.60f, 0.28f, 1f), new Color(0.66f, 0.62f, 0.60f, 1f), new Color(1f, 1f, 1f, 1f)};

    /** O poder da mão, num tile, com o anel de onde caiu. Fora do mapa não faz nada. */
    private void apply(int x, int y) {
        if (!simulation.world().inBounds(x, y)) {
            return;
        }
        boolean harms = power.group() == ControlBar.Button.DANGER || power.group() == ControlBar.Button.ERASE
                || power.group() == ControlBar.Button.CURSES || power == ControlBar.Button.WAR;
        if (power != ControlBar.Button.DAM && power != ControlBar.Button.ERASE_LIFE) {
            effects.start(EffectRenderer.Effect.MARK, x, y,
                    power.spell != null ? power.spell.reach : power.isDragged() ? size.reach : 0, harms ? HARM : GOOD);
        }
        long before = simulation.deaths();
        use(x, y);
        mourn(before);
    }

    /** Conta de quem o dedo acabou de matar: com nome, se foi um só. */
    private void mourn(long deathsBefore) {
        long dead = simulation.deaths() - deathsBefore;
        if (dead <= 0) {
            return;
        }
        sounds.play(Voice.FALL);
        say(dead > 1 ? "Morreram " + dead : "Morre "
                + FactionRegistry.personName(simulation.world().seed(), simulation.chronicle().life(0).person));
        Gdx.app.log("MundoVivo", "mortos pelo dedo: " + dead);
    }

    /** O número da última linha do caderno das vidas já mostrada no mapa. */
    private int shownLife;

    private int newestLife() {
        return simulation.chronicle().lifeCount() == 0 ? 0 : simulation.chronicle().life(0).id;
    }

    /** Fumaça onde alguém morreu desde o quadro passado, qualquer que seja a causa. */
    private void showDeaths() {
        int width = simulation.world().width();
        for (int i = 0; i < simulation.chronicle().lifeCount(); i++) {
            Chronicle.Entry entry = simulation.chronicle().life(i);
            if (entry.id <= shownLife) {
                break;
            }
            if (entry.kind == Chronicle.Kind.DEATH) {
                effects.start(EffectRenderer.Effect.PUFF, entry.tile % width, entry.tile / width);
            }
        }
        shownLife = newestLife();
    }

    private int ringX;
    private int ringY;

    /** Bicho não entra no caderno das vidas: a fumaça dele sai daqui. */
    private int removeLife(int x, int y, boolean tapped) {
        // Num arraste, um anel de cada vez: empilhados, tapam quem está embaixo.
        if (tapped || Math.hypot(x - ringX, y - ringY) > size.reach + 1) {
            effects.start(EffectRenderer.Effect.MARK, x, y, size.reach, HARM);
            ringX = x;
            ringY = y;
        }
        CreaturePool animals = simulation.wildlife().animals();
        for (int i = 0; i < animals.activeCount(); i++) {
            Creature c = animals.activeAt(i);
            if (PlayerPowers.isUnder(size, c.tileX() - x, c.tileY() - y)) {
                effects.start(EffectRenderer.Effect.PUFF, c.tileX(), c.tileY());
            }
        }
        int gone = powers.removeLifeAt(x, y, size);
        if (gone > 0) {
            impact(GroundMarks.Mark.BRUSH, x, y, size.reach + 1, 30f, 0.5f, Color.rgba8888(HARM));
        }
        return gone;
    }

    private void use(int x, int y) {
        if (power.monster != null) {
            if (powers.summon(power.monster, x, y) == null) {
                say(power.monster.isLegend() ? "Já há uma lendária no mundo, ou aqui ela não tem lugar: espere, ou tente outro chão"
                        : "Aqui ele não tem lugar, ou já há monstros demais");
            } else {
                effects.start(EffectRenderer.Effect.CREATION, x, y);
                impact(GroundMarks.Mark.CRACK, x, y, power.monster.isLegend() ? 4 : 2, 120f, power.monster.isLegend() ? 3f : 2f);
                say(ChronicleText.monsterName(power.monster) + ": " + ChronicleText.monsterWay(power.monster));
            }
            return;
        }
        if (power.spell != null) {
            cast(power.spell, x, y);
            return;
        }
        if (power.summon != null) {
            call(power.summon, x, y);
            return;
        }
        if (power.species != null) {
            if (power.species.isPerson()) {
                create(x, y, power.species);
            } else {
                createAnimal(x, y, power.species);
            }
            return;
        }
        switch (power) {
            case HEAL:
                int healed = powers.healAt(x, y);
                say(healed == 0 ? "Ninguém ferido aqui" : healed == 1 ? "1 ferido curado" : healed + " feridos curados");
                effects.start(EffectRenderer.Effect.HEALING, x, y);
                if (healed > 0) {
                    sounds.play(Voice.HEAL);
                    impact(GroundMarks.Mark.BLESSING, x, y, 1, 40f, 0.3f);
                }
                break;
            case PLANT:
                if (plant(x, y) == 0) {
                    say("Aqui não pega muda: procure chão livre, fora da areia, da pedra e da vila");
                }
                break;
            case FIRE:
                if (powers.igniteAt(x, y)) {
                    effects.start(EffectRenderer.Effect.CREATION, x, y);
                    spellRenderer.sparks(0xF08A2CFF, 0xFDF08AFF, x, y, 4f, 40, 50f, 0.9f);
                    sounds.play(Voice.SHOWER, 0.5f, 0f, 0.6f);
                    impact(GroundMarks.Mark.SCORCH, x, y, 1, 90f, 0.5f);
                } else {
                    say("Aqui não há o que queimar");
                }
                break;
            case LIGHTNING:
                powers.lightningAt(x, y);
                worldRenderer.terrainChanged(x, y, PlayerPowers.LIGHTNING_REACH);
                effects.start(EffectRenderer.Effect.LIGHTNING, x, y);
                spellRenderer.sparks(0xFDF08AFF, 0xEEF1F2FF, x, y, 4f, 60, 90f, 0.7f);
                ear.at(sounds, Voice.THUNDER, x, y, 1f, 0.92f + 0.04f * (x % 5));
                impact(GroundMarks.Mark.SCORCH, x, y, PlayerPowers.LIGHTNING_REACH, 110f, 1.6f);
                break;
            case RAIN:
                powers.rainAt(x, y);
                worldRenderer.terrainChanged(x, y, PlayerPowers.RAIN_REACH);
                effects.start(EffectRenderer.Effect.RAIN, x, y);
                sounds.play(Voice.SHOWER);
                impact(GroundMarks.Mark.PUDDLE, x, y, PlayerPowers.RAIN_REACH - 1, 60f, 0.4f);
                break;
            case HEALING_RAIN:
                if (unleash(Forces.Kind.HEALING_RAIN, x, y, 0)) {
                    sounds.play(Voice.BLESS, 0.8f, 0f, 1.2f);
                    impact(GroundMarks.Mark.BLESSING, x, y, 5, 80f, 0.5f);
                }
                break;
            case METEOR:
                if (unleash(Forces.Kind.METEOR, x, y, 0)) {
                    sounds.play(Voice.FALL, 1f, 0f, 0.4f);
                }
                break;
            case TORNADO:
                if (unleash(Forces.Kind.TORNADO, x, y, 0)) {
                    effects.start(EffectRenderer.Effect.DUST, x, y, 3, EARTH);
                    sounds.play(Voice.SHOWER, 0.9f, 0f, 0.5f);
                    impact(GroundMarks.Mark.CRACK, x, y, 2, 100f, 1.2f);
                }
                break;
            case QUAKE:
                if (unleash(Forces.Kind.QUAKE, x, y, Forces.CRACK_TILES + 1)) {
                    effects.start(EffectRenderer.Effect.DUST, x, y, 4, EARTH);
                    sounds.play(Voice.BOOM, 0.9f, 0f, 0.6f);
                    impact(GroundMarks.Mark.CRACK, x, y, Forces.CRACK_TILES + 1, 160f, 2.6f);
                }
                break;
            case VOLCANO:
                if (unleash(Forces.Kind.VOLCANO, x, y, Forces.CONE_TILES + 1)) {
                    spellRenderer.sparks(0xEC5F45FF, 0xF9C233FF, x, y, 12f, 160, 120f, 1.4f);
                    sounds.play(Voice.BOOM, 1f, 0f, 0.5f);
                    impact(GroundMarks.Mark.SCORCH, x, y, Forces.CONE_TILES + 2, 180f, 3f);
                }
                break;
            case DAM:
                break; // quem ergue é o soltar do dedo, em DamHand
            case WAR:
            case PEACE:
                pickKingdom(x, y);
                break;
            case ERASE_LIFE:
                if (size == PlayerPowers.Size.ONE) {
                    eraseOne();
                } else if (removeLife(x, y, true) == 0) {
                    say("Não há ninguém aqui");
                } else {
                    sounds.play(Voice.BRUSH);
                }
                break;
            case DEMOLISH:
                if (demolish(x, y) == 0) {
                    say("Não há construção aqui");
                }
                break;
            default:
                stroke(x, y);
                break;
        }
    }

    /** Quem está embaixo do dedo sai do mundo: gente, ou, se não há, bicho. */
    private void eraseOne() {
        Creature found = personAt(touchPoint.x, touchPoint.y);
        if (found == null) {
            found = nearestIn(simulation.wildlife().animals(), touchPoint.x, touchPoint.y);
        }
        if (found == null) {
            say("Não há ninguém aqui");
        } else {
            effects.start(EffectRenderer.Effect.MARK, found.tileX(), found.tileY(), 0, HARM);
            if (!found.species.isPerson()) {
                effects.start(EffectRenderer.Effect.PUFF, found.tileX(), found.tileY());
            }
            powers.remove(found);
            sounds.play(Voice.BRUSH);
        }
    }

    private int demolish(int x, int y) {
        int gone = powers.demolishAt(x, y, size);
        if (gone > 0) {
            worldRenderer.terrainChanged(x, y, size.reach + 1);
            effects.start(EffectRenderer.Effect.DUST, x, y, size.reach, EARTH);
            sounds.play(Voice.BRUSH);
            sounds.play(Voice.KNOCK, 0.9f, 0f, 0.6f);
            impact(GroundMarks.Mark.CRACK, x, y, size.reach + 1, 80f, 0.8f);
        }
        return gone;
    }

    /** O primeiro toque escolhe um reino; o segundo, o outro, e então acontece. */
    private void pickKingdom(int x, int y) {
        Creature person = personAt(touchPoint.x, touchPoint.y);
        int kingdom = person != null ? person.factionId : simulation.territory().ownerAt(x, y);
        messageSecondsLeft = 0f;
        if (kingdom < 0 || simulation.factions().isExtinct(kingdom)) {
            say("Aqui não é terra de nenhum reino");
            return;
        }
        if (firstKingdom < 0 || simulation.factions().isExtinct(firstKingdom)) {
            firstKingdom = kingdom;
            return;
        }
        String first = simulation.factions().nameOf(firstKingdom);
        if (kingdom == firstKingdom) {
            say("Esse é o mesmo reino: " + first);
            return;
        }
        String second = simulation.factions().nameOf(kingdom);
        boolean war = power == ControlBar.Button.WAR;
        say(war ? declareWar(firstKingdom, kingdom, first, second)
                : makePeace(firstKingdom, kingdom, first, second));
        spellRenderer.sparks(war ? 0xB8323AFF : 0xF9C233FF, 0xEEF1F2FF, x, y, 8f, 70, 80f, 1.1f);
        sounds.play(war ? Voice.HORN : Voice.BLESS, 0.9f, 0f, war ? 0.8f : 1.1f);
        impact(war ? GroundMarks.Mark.CURSE : GroundMarks.Mark.BLESSING, x, y, 3, 80f, war ? 1.4f : 0.5f);
        Gdx.app.log("MundoVivo", power + " entre " + firstKingdom + " e " + kingdom + ": " + message);
        firstKingdom = Territory.UNCLAIMED;
    }

    private String declareWar(int attacker, int defender, String first, String second) {
        switch (powers.declareWar(attacker, defender)) {
            case MARCHES: return first + " junta um exército contra " + second;
            case WAITS:   return "Guerra. " + first + " marcha quando tiver gente livre";
            case NO_PATH: return "Guerra, mas " + first + " não chega a pé até " + second;
            default:      return "A lei da guerra está desligada: ligue no menu, em Leis";
        }
    }

    private String makePeace(int a, int b, String first, String second) {
        switch (powers.makePeace(a, b)) {
            case WAR_ENDED: return "Acabou a guerra entre " + first + " e " + second;
            case TRUCE:     return first + " e " + second + " estão em trégua por 150 anos";
            default:        return first + " e " + second + " já são aliados";
        }
    }

    /** O chão que um monstro mudou aparece já; e cada chegada, pancada e queda tem o seu som. */
    private void followMonsters() {
        Monsters monsters = simulation.monsters();
        int width = simulation.world().width();
        int changes = monsters.changes();
        if (changes - seenGroundChanges > Monsters.REMEMBERED) {
            // Mudou mais chão do que a lista guarda (uma onda, um mar que gela): redesenha tudo.
            worldRenderer.terrainChanged(width / 2, simulation.world().height() / 2, width);
        }
        for (int i = Math.max(seenGroundChanges, changes - Monsters.REMEMBERED); i < changes; i++) {
            worldRenderer.terrainChanged(monsters.changedTile(i) % width, monsters.changedTile(i) / width, 1);
        }
        seenGroundChanges = changes;
        Monsters.Kind arrived = monsterRenderer.takeArrival();
        if (arrived != null) {
            if (arrived.isLegend()) {
                sounds.play(Voice.HORN, 1f, 0f, 0.5f);
                sounds.play(Voice.THUNDER, 0.8f, 0f, 0.6f);
            } else {
                sounds.play(Voice.HOWL, 0.8f, 0f, 0.45f);
            }
        }
        Monsters.Kind struck = monsterRenderer.takeStrike();
        if (struck != null) {
            switch (struck) {
                case TROLHO: case MINHOCAO: sounds.play(Voice.BOOM, 0.7f, 0f, 0.8f); break;
                case CINZARRA: sounds.play(Voice.THUNDER, 0.7f, 0f, 1.5f); break;
                case MAREGAO: case GOSMAO: sounds.play(Voice.SPLASH, 0.9f, 0f, 0.5f); break;
                case RAIZUDO: sounds.play(Voice.LEAVES, 1f, 0f, 0.6f); break;
                case GEADAO: sounds.play(Voice.SHOWER, 0.6f, 0f, 1.6f); break;
                default: break;
            }
        }
        if (monsterRenderer.takeFall() != null) {
            sounds.play(Voice.FALL, 1f, 0f, 0.5f);
        }
    }

    /** @param reach até onde o chão muda já no toque */
    private boolean unleash(Forces.Kind force, int x, int y, int reach) {
        if (!powers.unleash(force, x, y)) {
            say("Já há forças demais soltas: espere uma acabar");
            return false;
        }
        hintSecondsLeft = 0f; // já se sabe usar: o conselho sai da frente do golpe
        if (reach > 0) {
            worldRenderer.terrainChanged(x, y, reach);
        }
        return true;
    }

    /** O que todo poder deixa: a marca no chão, que some com o tempo do mundo, e o tranco na tela. */
    private void impact(GroundMarks.Mark mark, int x, int y, int reach, float seconds, float force) {
        impact(mark, x, y, reach, seconds, force, 0xFFFFFFFF);
    }

    private void impact(GroundMarks.Mark mark, int x, int y, int reach, float seconds, float force, int tint) {
        // Na água não fica queimado nem rachadura: fica a ondulação.
        if ((mark == GroundMarks.Mark.SCORCH || mark == GroundMarks.Mark.CRACK) && simulation.world().inBounds(x, y)
                && simulation.world().tileAt(x, y).isWater()) {
            mark = GroundMarks.Mark.PUDDLE;
        }
        marks.add(mark, x + 0.5f, y + 0.5f, reach, simulation.elapsedSeconds(), seconds, tint);
        spellRenderer.shake(force);
    }

    /** Solta uma bênção ou uma maldição, e diz o que houve. */
    private void cast(Spells.Kind kind, int x, int y) {
        int changed = powers.cast(kind, x, y);
        if (changed <= 0) {
            switch (kind) {
                case BERCO:   say("Não há gente aqui: toque onde mora alguém"); break;
                case MUTIRAO: say("Não há casa aqui para melhorar: toque numa vila"); break;
                case PESTE:   say("Aqui a peste não pega: a chuva de cura deixou o lugar imune"); break;
                case FARTURA: say("Aqui não cresce comida: toque em terra"); break;
                case PRIMAVERA: case SECA: say("Aqui não há chão para mudar: toque em terra"); break;
                default:      say("Já há poderes demais soltos: espere um acabar"); break;
            }
            return;
        }
        worldRenderer.terrainChanged(x, y, kind.reach + 1);
        spellRenderer.cast(kind, x, y);
        sounds.play(kind.isBlessing() ? Voice.BLESS : Voice.CURSE, 1f, 0f, 0.85f + 0.06f * (kind.ordinal() % 6));
        say(ChronicleText.spellName(kind) + ": " + ChronicleText.spellDone(kind, changed));
        Gdx.app.log("MundoVivo", "poder " + kind + " em " + x + "," + y + ": " + changed);
    }

    /** Chama um ajudante, que trabalha um tempo e vai embora. */
    private void call(Summons.Kind kind, int x, int y) {
        if (!powers.call(kind, x, y)) {
            say(simulation.summons().count() >= Summons.CAPACITY ? "Já há ajudantes demais: espere um ir embora"
                    : kind == Summons.Kind.BALEIAO ? "O Baleião só vive no mar: toque na água funda"
                    : "Aqui ele não fica de pé: toque em terra firme");
            return;
        }
        spellRenderer.call(kind, x, y);
        sounds.play(Voice.SUMMON, 1f, 0f, 0.8f + 0.08f * kind.ordinal());
        say(ChronicleText.summonName(kind) + ": " + ChronicleText.summonWay(kind));
        Gdx.app.log("MundoVivo", "invocado " + kind + " em " + x + "," + y);
    }

    /** O que os poderes fizeram sozinhos desde o último quadro: a mistura, o meteoro que caiu, o ajudante que agiu. */
    /** A festa tem música, o enterro tem sino e o portão que cai faz estrondo: só o que está na tela se ouve. */
    private void followLife() {
        boolean light = simulation.climate().daylight() >= 1f;
        // A gravação do emulador começa aqui: de manhã, e com a estação longe de virar, para o minuto caber numa só.
        if (light && !seenLight && simulation.climate().seasonProgress() < 0.4f) {
            Gdx.app.log("MundoVivo", "dia claro");
        }
        seenLight = light;
        com.emannuel.mundovivo.sim.Customs customs = simulation.customs();
        int width = simulation.world().width();
        if (customs.feasts() != seenFeasts) {
            seenFeasts = customs.feasts();
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (customs.feastLeft(v) >= com.emannuel.mundovivo.sim.Customs.FEAST_SECONDS - 1.5f && isOnScreen(simulation.villages().centerOf(v))) {
                    sounds.play(Voice.FEAST);
                    Gdx.app.log("MundoVivo", "festa em " + simulation.villages().nameOf(v));
                    break;
                }
            }
        }
        if (customs.burials() != seenBurials) {
            seenBurials = customs.burials();
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (customs.plotOf(v) >= 0 && isOnScreen(customs.plotOf(v))) {
                    sounds.play(Voice.TOLL, 0.7f, 0f, 1f);
                    break;
                }
            }
        }
        if (customs.gatesFallen() != seenGates) {
            seenGates = customs.gatesFallen();
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (customs.isWalled(v) && !customs.gateStands(v) && isOnScreen(customs.gateTile(v))) {
                    int gate = customs.gateTile(v);
                    spellRenderer.sparks(0x7A4630FF, 0xA3A5B5FF, gate % width, gate / width, 6f, 60, 70f, 1f);
                    spellRenderer.shake(1.6f);
                    sounds.play(Voice.CURSE, 0.8f, 0f, 1.6f);
                    break;
                }
            }
        }
    }

    private boolean isOnScreen(int tile) {
        if (tile < 0) {
            return false;
        }
        int width = simulation.world().width();
        return view.shows((tile % width + 0.5f) * WorldRenderer.TILE_SIZE,
                worldRenderer.worldPixelHeight() - (tile / width + 0.5f) * WorldRenderer.TILE_SIZE, 0f);
    }

    private void followSpells() {
        Spells spells = simulation.spells();
        int width = simulation.world().width();
        if (spells.mixes() != seenMixes) {
            seenMixes = spells.mixes();
            Spells.Mix mix = spells.lastMix();
            int tile = spells.lastMixTile();
            worldRenderer.terrainChanged(tile % width, tile / width, 12);
            spellRenderer.mix(mix, tile);
            sounds.play(Voice.MIX);
            say("Mistura! " + ChronicleText.mixName(mix) + ": " + ChronicleText.mixTold(mix));
            Gdx.app.log("MundoVivo", "mistura " + mix + " em " + tile % width + "," + tile / width);
        }
        Forces all = simulation.forces();
        if (all.impacts() != seenImpacts) {
            seenImpacts = all.impacts();
            if (simulation.world().tileAtUnsafe(all.lastImpact() % width, all.lastImpact() / width).isWater()) {
                impact(GroundMarks.Mark.PUDDLE, all.lastImpact() % width, all.lastImpact() / width, 5, 20f, 3f);
            }
        }
        for (int slot = 0; slot < Forces.CAPACITY; slot++) {
            if (all.isActive(slot) && all.kindOf(slot) == Forces.Kind.TORNADO) {
                marks.add(GroundMarks.Mark.CRACK, all.xOf(slot), all.yOf(slot), 2, simulation.elapsedSeconds(), 90f, 0xFFFFFFFF);
            }
        }
        Summons.Kind acted = spellRenderer.takeAct();
        if (acted != null) {
            switch (acted) {
                case SENTINELA: sounds.play(Voice.CLASH, 0.8f, 0f, 0.7f); break;
                case OBREIRO:   sounds.play(Voice.HAMMER, 0.8f, 0f, 0.8f); break;
                case BALEIAO:   sounds.play(Voice.SPLASH, 0.8f, 0f, 0.5f); break;
                case VAGALUMES: sounds.play(Voice.HEAL, 0.5f, 0f, 1.4f); break;
                default: break;
            }
        }
    }

    /**
     * Sem poder na mão, tocar é perguntar: numa pessoa, abre a vida dela;
     * na terra de um reino, a dele; no resto, a história do mundo.
     */
    private void inspect(int x, int y) {
        Creature monster = simulation.monsters().nearest(touchPoint.x, touchPoint.y - 1f, 2.6f);
        if (monster != null) {
            Monsters.Kind kind = simulation.monsters().kindOf(monster);
            say(ChronicleText.monsterName(kind) + ": " + ChronicleText.monsterWay(kind));
            return;
        }
        messageSecondsLeft = 0f; // o aviso cairia em cima da página
        letGo();
        Creature near = nearer(personAt(touchPoint.x, touchPoint.y),
                nearestIn(simulation.wildlife().animals(), touchPoint.x, touchPoint.y));
        if (near != null) {
            chronicle.close();
            card.follow(near, Float.POSITIVE_INFINITY);
            Gdx.app.log("MundoVivo", "ficha aberta: " + near.species + " " + near.id);
            return;
        }
        if (card.isOpen()) {
            card.close(); // o toque fora só guarda a ficha
            return;
        }
        int water = waterAt(x, y);
        if (water != Waters.NONE) {
            chronicle.openWater(water);
            Gdx.app.log("MundoVivo", "crônica aberta: água " + water);
            return;
        }
        int village = villageAt(x, y);
        if (village != Villages.NONE) {
            chronicle.openVillage(village);
            Gdx.app.log("MundoVivo", "crônica aberta: vila " + village);
            return;
        }
        int owner = simulation.world().inBounds(x, y)
                ? simulation.territory().ownerAt(x, y) : Territory.UNCLAIMED;
        if (owner != Territory.UNCLAIMED) {
            chronicle.openKingdom(owner);
            Gdx.app.log("MundoVivo", "crônica aberta: reino " + owner);
        } else {
            chronicle.openWorld();
            Gdx.app.log("MundoVivo", "crônica aberta: mundo");
        }
    }

    /** De que vila é a casa, o depósito, a fogueira ou a forja tocada, ou {@link Villages#NONE}. */
    private int villageAt(int x, int y) {
        World world = simulation.world();
        for (int foot = y; foot <= y + 1; foot++) {
            if (!world.inBounds(x, foot)) {
                continue;
            }
            int tile = world.index(x, foot);
            Works.Place place = simulation.works().placeAt(tile);
            if (simulation.villages().villageAt(tile) != Villages.NONE) {
                return simulation.villages().villageAt(tile);
            }
            if (place != Works.Place.NONE && place != Works.Place.FIELD) {
                return simulation.works().villageAt(tile);
            }
        }
        return Villages.NONE;
    }

    /** O moinho, a barragem ou o rio tocado, ou {@link Waters#NONE}. O moinho é mais alto que o tile dele. */
    private int waterAt(int x, int y) {
        World world = simulation.world();
        for (int foot = y; foot <= y + 1; foot++) {
            if (world.inBounds(x, foot)) {
                Works.Place place = simulation.works().placeAt(world.index(x, foot));
                if ((place == Works.Place.WATERMILL || place == Works.Place.MILL)) {
                    return world.index(x, foot);
                }
            }
        }
        return world.inBounds(x, y) && (world.tileAt(x, y) == TileType.DAM || world.tileAt(x, y) == TileType.RIVER)
                ? world.index(x, y) : Waters.NONE;
    }

    /** Leva o dedo ao {@link DamTouch}, e faz o que ele decidir. */
    private final class DamHand extends InputAdapter {

        private DamTouch touch;

        void startOver() {
            touch = new DamTouch(simulation.world().width());
        }

        boolean isShowing() {
            return touch.isShowing();
        }

        boolean isHeld() {
            return touch.isHeld();
        }

        void letGo() {
            touch.cancel();
        }

        private int riverUnder(int screenX, int screenY) {
            toTile(screenX, screenY);
            int x = (int) Math.floor(touchPoint.x);
            int y = (int) Math.floor(touchPoint.y);
            return simulation.waters().riverNear(x, y, DamTouch.FINGER_TILES);
        }

        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            if (pointer > 0) {
                letGo(); // dois dedos movem o mapa
                return false;
            }
            float up = Gdx.graphics.getHeight() - screenY;
            if (power != ControlBar.Button.DAM || buttonAt(screenX, screenY) != null
                    || chronicle.contains(screenX, up) || !chronicle.isOpen() && plate.contains(screenX, up)) {
                return false;
            }
            touch.press(riverUnder(screenX, screenY), System.nanoTime());
            messageSecondsLeft = 0f;
            if (!isHeld()) {
                say("Aqui não há rio com água");
            }
            return false;
        }

        @Override
        public boolean touchDragged(int screenX, int screenY, int pointer) {
            if (isHeld() && pointer == 0) {
                touch.drag(riverUnder(screenX, screenY));
            }
            return false;
        }

        @Override
        public boolean touchUp(int screenX, int screenY, int pointer, int button) {
            int river = pointer > 0 ? Waters.NONE : touch.release(System.nanoTime());
            if (river != Waters.NONE) {
                raise(river);
            }
            return false;
        }

        private void raise(int river) {
            int width = simulation.world().width();
            if (powers.raiseDamAt(river % width, river / width)) {
                int middle = simulation.waters().plan(river).tile;
                worldRenderer.terrainChanged(middle % width, middle / width, 2);
                effects.start(EffectRenderer.Effect.CREATION, middle % width, middle / width);
                effects.start(EffectRenderer.Effect.DUST, middle % width, middle / width, 2, EARTH);
                sounds.play(Voice.BRUSH);
                sounds.play(Voice.KNOCK, 1f, 0f, 0.5f);
                impact(GroundMarks.Mark.PUDDLE, middle % width, middle / width, 2, 90f, 1f);
                say("Barragem erguida. Solte o poder e toque nela para abrir a comporta");
                Gdx.app.log("MundoVivo", "barragem em " + middle % width + "," + middle / width);
            } else {
                say(ChronicleText.planSentence(simulation.waters().plan(river)));
            }
        }

        void render() {
            if (isShowing()) {
                Waters.Plan plan = simulation.waters().plan(touch.shown());
                if (plan.refusal == Waters.Refusal.NONE) {
                    waterRenderer.renderPlan(batch, plan, camera.zoom * creaturePixelSize());
                }
            }
        }

        /** O que vai acontecer, ou nulo sem plano à vista. */
        String sentence() {
            return isShowing() ? ChronicleText.planSentence(simulation.waters().plan(touch.shown())) : null;
        }
    }

    /** A pessoa sob o dedo, ou {@code null}. O ponto vem em tiles. */
    private Creature personAt(float x, float y) {
        return nearestIn(simulation.creatures(), x, y);
    }

    /** Dos dois, o mais perto do dedo; qualquer um pode faltar. */
    private Creature nearer(Creature one, Creature other) {
        if (one == null || other == null) {
            return one == null ? other : one;
        }
        return Math.hypot(one.x - touchPoint.x, one.y - 0.4f - touchPoint.y)
                <= Math.hypot(other.x - touchPoint.x, other.y - 0.4f - touchPoint.y) ? one : other;
    }

    private Creature nearestIn(CreaturePool pool, float x, float y) {
        float reach = FINGER_DP * Gdx.graphics.getDensity() * camera.zoom / WorldRenderer.TILE_SIZE;
        float best = Math.max(0.8f, Math.min(MAX_FINGER_TILES, reach));
        Creature found = null;
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            if (creatureRenderer.isIndoors(c) || creatureRenderer.isHidden(c)) {
                continue; // o dedo na casa abre a casa, e não quem não se vê
            }
            // O ponto da criatura é o pé; o dedo mira o corpo, logo acima.
            float distance = (float) Math.hypot(c.x - x, c.y - 0.4f - y);
            if (distance < best) {
                best = distance;
                found = c;
            }
        }
        return found;
    }

    private void create(int x, int y, Species species) {
        Creature born = powers.createAt(x, y, species);
        if (born != null) {
            say("Nasce " + FactionRegistry.personName(simulation.world().seed(), born.id) + ", de "
                    + simulation.factions().nameOf(born.factionId));
            Gdx.app.log("MundoVivo", "nasceu pessoa " + born.id);
            effects.start(EffectRenderer.Effect.BIRTH, x, y);
            card.follow(born, NEWBORN_SECONDS);
            sounds.play(Voice.CREATE);
            impact(GroundMarks.Mark.LIFE, x, y, 1, 40f, 0.3f);
        } else if (simulation.creatures().isFull()) {
            say("O mundo está cheio: não cabe mais ninguém");
        } else {
            say("Aqui ninguém fica de pé: toque em terra firme");
        }
    }

    private void createAnimal(int x, int y, Species species) {
        Creature born = powers.createAnimalAt(x, y, species);
        if (born != null) {
            effects.start(EffectRenderer.Effect.BIRTH, x, y);
            card.follow(born, NEWBORN_SECONDS);
            sounds.play(Voice.CREATE);
            impact(GroundMarks.Mark.LIFE, x, y, 1, 40f, 0.3f);
        } else if (simulation.wildlife().lives(species, simulation.world().tileAt(x, y))) {
            say("Já há bichos demais no mundo");
        } else {
            say(ChronicleText.speciesOf(species) + " não vive aqui: toque "
                    + (species == Species.SHARK || species == Species.FISH ? "no mar" : "em terra firme"));
        }
    }

    private int plant(int x, int y) {
        int planted = powers.plantAt(x, y, size);
        if (planted > 0) {
            worldRenderer.terrainChanged(x, y, size.reach);
            effects.start(EffectRenderer.Effect.DUST, x, y, size.reach, LEAF);
            sounds.play(Voice.BRUSH);
            impact(GroundMarks.Mark.LIFE, x, y, size.reach, 40f, 0.25f);
        }
        return planted;
    }

    /** Uma pincelada do que está na mão, num toque ou no meio de um arraste. */
    private void stroke(int x, int y) {
        switch (power) {
            case PLANT:
                plant(x, y);
                break;
            case DEMOLISH:
                demolish(x, y);
                break;
            case ERASE_LIFE:
                if (removeLife(x, y, false) > 0) {
                    sounds.play(Voice.BRUSH);
                }
                break;
            case ERASE_GROUND:
                powers.eraseGroundAt(x, y, size);
                effects.start(EffectRenderer.Effect.DUST, x, y, size.reach, EARTH);
                worldRenderer.terrainChanged(x, y, size.reach + 1);
                sounds.play(Voice.BRUSH);
                impact(GroundMarks.Mark.BRUSH, x, y, size.reach + 1, 25f, 0.25f, Color.rgba8888(EARTH));
                break;
            default:
                int brush = power.ordinal() - ControlBar.Button.SEA.ordinal();
                powers.paintAt(x, y, BRUSHES[brush], size);
                effects.start(EffectRenderer.Effect.DUST, x, y, size.reach, SPLASHES[brush]);
                worldRenderer.terrainChanged(x, y, size.reach);
                sounds.play(Voice.BRUSH);
                impact(GroundMarks.Mark.BRUSH, x, y, size.reach + 1, 25f, brush == 0 || brush == 4 ? 0.5f : 0.25f,
                        Color.rgba8888(SPLASHES[brush]));
                break;
        }
    }

    /** A página rola; com um pincel na mão, um dedo pinta; dois movem o mapa. */
    private boolean onDrag(float startX, float startY, float fromX, float fromY, float toX, float toY) {
        if (news.isOpen()) {
            news.scroll(fromY - toY);
            return true;
        }
        if (chronicle.contains(startX, Gdx.graphics.getHeight() - startY)) {
            chronicle.scroll(fromY - toY);
            return true;
        }
        if (damHand.isHeld()) {
            return true;
        }
        if (power == null || buttonAt(startX, startY) != null) {
            return false;
        }
        if (!power.isDragged()) {
            return power.spacing() > 0f && scatter(startX, startY, toX, toY);
        }
        toTile(fromX, fromY);
        float x = touchPoint.x;
        float y = touchPoint.y;
        toTile(toX, toY);
        float dx = touchPoint.x - x;
        float dy = touchPoint.y - y;
        float step = Math.max(SMALLEST_STEP_TILES, size.reach * STEP_PER_REACH);
        long before = simulation.deaths();
        int strokes = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy) / step));
        for (int i = 1; i <= strokes; i++) {
            stroke((int) Math.floor(x + dx * i / strokes), (int) Math.floor(y + dy * i / strokes));
        }
        mourn(before);
        return true;
    }

    /** De onde veio o último arraste e onde o poder caiu por último, em tiles. */
    private float dragStartX;
    private float dragStartY;
    private float lastDropX;
    private float lastDropY;

    /** Solta o poder da mão ao longo do arraste, um a cada tantos tiles, a começar de onde o dedo desceu. */
    private boolean scatter(float startX, float startY, float toX, float toY) {
        if (startX != dragStartX || startY != dragStartY) {
            dragStartX = startX;
            dragStartY = startY;
            toTile(startX, startY);
            lastDropX = touchPoint.x;
            lastDropY = touchPoint.y;
            apply((int) Math.floor(lastDropX), (int) Math.floor(lastDropY));
        }
        toTile(toX, toY);
        float dx = touchPoint.x - lastDropX;
        float dy = touchPoint.y - lastDropY;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        float step = power.spacing();
        for (float gone = step; gone <= distance; gone += step) {
            lastDropX += dx * step / distance;
            lastDropY += dy * step / distance;
            apply((int) Math.floor(lastDropX), (int) Math.floor(lastDropY));
        }
        return true;
    }

    /**
     * Converte pixels de tela em coordenada de mapa, com fração, e a deixa
     * em {@link #touchPoint}. A câmera desfaz arraste e zoom; o resto desfaz
     * a inversão vertical do desenho, como {@code TileMapping.tileY}.
     */
    private void toTile(float screenX, float screenY) {
        camera.unproject(touchPoint.set(screenX, screenY, 0f));
        touchPoint.x /= WorldRenderer.TILE_SIZE;
        touchPoint.y = simulation.world().height() - touchPoint.y / WorldRenderer.TILE_SIZE;
    }

    @Override
    public void resize(int width, int height) {
        if (width == 0 || height == 0) {
            return;
        }
        controller.resize(width, height);
        labels.resize(height);
        controls.layout(labels, width, height, BUTTON_DP * Gdx.graphics.getDensity());
        chronicle.layout(labels, controls, height, BUTTON_DP * Gdx.graphics.getDensity());
        plate.layout(labels, controls, height, BUTTON_DP * Gdx.graphics.getDensity());
        news.layout(labels, width, height, BUTTON_DP * Gdx.graphics.getDensity());
        if (!framed) {
            framed = true;
            arrive();
        }
    }

    @Override
    public void render() {
        float delta = Gdx.graphics.getDeltaTime();
        long before = System.nanoTime();
        advance(delta);
        if (meter.count(delta, System.nanoTime() - before)) {
            chronicle.setDeviceNote(meter.sentence());
            Gdx.app.log("MundoVivo", meter.record() + ", " + simulation.population() + " pessoas");
        }
        messageSecondsLeft -= delta;
        saveFromTimeToTime(delta);
        String headline = chronicle.news();
        // Com a página aberta, a notícia já entra na história dela.
        if (headline != null && !news.isOpen() && !chronicle.isOpen() && messageSecondsLeft <= 0f) {
            // O balanço, no fim, conta o que o meteoro levou; e enquanto a vila se refaz, a notícia de longe fica só na crônica.
            if (!toll.isCounting() && simulation.elapsedSeconds() > quietUntil) {
                say(headline);
            }
            Gdx.app.log("MundoVivo", "notícia: " + headline);
        }

        ScreenUtils.clear(SEA);

        controller.makeRoom(controls.isUnfolded() ? controls.top() * 0.35f : 0f);
        controller.update();
        int impact = forces.newImpact();
        if (impact >= 0) {
            worldRenderer.terrainChanged(impact % simulation.world().width(),
                    impact / simulation.world().width(), 5);
            spellRenderer.shake(3.5f);
            toll.start(impact);
            quietUntil = simulation.elapsedSeconds() + QUIET_SECONDS;
        }
        String counted = toll.update();
        if (counted != null) {
            say(counted);
            Gdx.app.log("MundoVivo", "balanço: " + counted);
        }
        view.look(camera);
        ear.stand(camera.position.x / WorldRenderer.TILE_SIZE,
                simulation.world().height() - camera.position.y / WorldRenderer.TILE_SIZE,
                camera.viewportWidth * camera.zoom * 0.5f / WorldRenderer.TILE_SIZE,
                camera.viewportHeight * camera.zoom * 0.5f / WorldRenderer.TILE_SIZE);
        ear.pace(speed.multiplier());
        ear.listen(delta, speed.paused(), sounds);
        sounds.update(delta, ear);
        followMonsters();
        followSpells();
        followLife();
        float tremor = forces.tremor(view) + monsterRenderer.tremor(view) + spellRenderer.tremor(delta);
        if (tremor != 0f) {
            camera.position.x += tremor;
            camera.update();
        }
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        sky.begin(batch, delta);
        worldRenderer.render(batch, view, sky);
        waterRenderer.render(batch, camera, delta);
        if (showKingdoms) {
            territoryRenderer.render(batch, view, camera.zoom * creaturePixelSize());
        }
        forces.renderGround(batch, view);
        spellRenderer.renderGround(batch, view);
        float lifeScale = Math.max(1f, camera.zoom * creaturePixelSize() * CreatureRenderer.FAR_SCALE);
        creatureRenderer.renderFields(batch, view, sky);
        lifeRenderer.renderGround(batch, view, lifeScale);
        creatureRenderer.watch(card.person());
        creatureRenderer.render(batch, view, sky, camera.zoom * creaturePixelSize());
        villageRenderer.renderFire(batch, view, camera.zoom * creaturePixelSize());
        lifeRenderer.renderFront(batch, view, lifeScale, camera.zoom * creaturePixelSize());
        monsterRenderer.render(batch, view, camera.zoom * creaturePixelSize(), delta);
        sky.renderWeather(batch, view, camera.zoom);
        sky.renderClouds(batch, view, camera.zoom);
        sky.end(batch);
        villageRenderer.renderArmies(batch, view, camera.zoom * creaturePixelSize(), creatureRenderer);
        villageRenderer.renderArrows(batch, view, camera.zoom * creaturePixelSize());
        villageRenderer.renderSieges(batch, camera.zoom * creaturePixelSize());
        forces.render(batch, view, camera.zoom * creaturePixelSize(), delta);
        spellRenderer.render(batch, view, camera.zoom * creaturePixelSize(), delta);
        showDeaths();
        effects.render(batch, camera.zoom * creaturePixelSize(), delta);
        effects.renderParticles(batch, view, delta);
        reply.render(batch, labels, camera.zoom * creaturePixelSize() * CreatureRenderer.FAR_SCALE, delta);
        sky.renderNight(batch, view, camera.zoom * creaturePixelSize(), creatureRenderer);
        forces.renderLight(batch, view, camera.zoom * creaturePixelSize());
        monsterRenderer.renderSky(batch, view);
        damHand.render();
        chronicle.renderMarker(batch, labels, camera.zoom * creaturePixelSize());
        card.update(delta);
        card.renderMarker(batch, labels, camera.zoom * creaturePixelSize());

        if (tremor != 0f) {
            camera.position.x -= tremor; // o nome dos reinos não treme
            camera.update();
        }

        // Daqui em diante em pixels de tela: a letra não cresce com o zoom.
        batch.setProjectionMatrix(screen.setToOrtho2D(
                0f, 0f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight()));
        labels.keepClear(controls.top(), plate.bottom());
        if (showKingdoms) {
            villageRenderer.renderNames(batch, camera, labels, camera.zoom * creaturePixelSize());
            territoryRenderer.renderNames(batch, camera, labels, villageRenderer.flags(), view, delta);
        }
        if (!chronicle.isOpen()) {
            plate.render(batch, labels, icons);
        }
        if (!chronicle.isOpen()) {
            card.render(batch, camera, labels, controls, power == null);
        }
        chronicle.render(batch, labels, villageRenderer.flags());
        controls.render(batch, labels, icons);
        // Debaixo da placa, no canto: no alto do meio, a faixa tapava os telhados da vila.
        String tip = currentHint(delta);
        String text = messageSecondsLeft > 0f ? message : tip;
        if (text != null || damHand.isShowing()) {
            labels.drawStrip(batch, text == null ? damHand.sentence() : damHand.isShowing() ? text + "\n" + damHand.sentence() : text,
                    plate.left(), plate.left() + (plate.right() - plate.left()) * NOTICE_WIDTH, plate.bottom());
        }
        if (news.isOpen()) {
            news.render(batch, labels, delta);
        }
        batch.end();
        if (openingSince != 0L) {
            Gdx.app.log("MundoVivo", "abertura: " + (System.nanoTime() - openingSince) / 1_000_000L
                    + " ms ate a primeira imagem");
            openingSince = 0L;
        }
    }

    /** O app saiu da frente, ou a janela está fechando: é a hora de salvar. */
    @Override
    public void pause() {
        save();
    }

    /** O Android pode ter jogado as texturas fora enquanto o app dormia. */
    @Override
    public void resume() {
        buildRenderers();
        meter.restart();
    }

    @Override
    public void dispose() {
        disposeRenderers();
        if (sounds != null) {
            sounds.dispose();
        }
        if (labels != null) {
            labels.dispose();
            icons.dispose();
        }
        if (batch != null) {
            batch.dispose();
        }
    }
}
