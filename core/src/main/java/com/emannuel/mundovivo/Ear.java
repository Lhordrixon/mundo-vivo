package com.emannuel.mundovivo;

import com.emannuel.mundovivo.Synth.Voice;
import com.emannuel.mundovivo.render.Trade;
import com.emannuel.mundovivo.sim.Arrows;
import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.Fire;
import com.emannuel.mundovivo.sim.Forces;
import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.util.Arrays;

/**
 * O que se ouve de onde a câmera está. Todo som tem uma causa à vista: o mar
 * soa porque há mar na tela, e o machado, porque alguém corta lenha ali. De
 * longe sobram o mar e o vento; de perto aparece a vida.
 *
 * <p>Só lê a simulação, e sorteia com sorteador próprio: ouvir não muda o
 * mundo. Não usa libGDX. Nada aloca depois da construção.
 */
final class Ear {

    /** Quem toca o que foi ouvido. */
    interface Stage {
        /**
         * @param pan   de -1, à esquerda, a 1, à direita
         * @param pitch 1 é o tom gravado
         */
        void play(Voice voice, float volume, float pan, float pitch);
    }

    /** De quanto em quanto se olha em volta. */
    private static final float LOOK_SECONDS = 0.25f;

    /** Com menos tiles que isto na largura da tela, ouve-se tudo; com mais que aquilo, nada de pequeno. */
    private static final float CLOSE_TILES = 45f;
    private static final float FAR_TILES = 150f;

    /** Quantos pontos da tela são olhados para saber que lugar é este. */
    private static final int COLUMNS = 16;
    private static final int ROWS = 10;

    /** Por segundo, com a tela toda de mata: cantos de pássaro. Ao amanhecer, mais; no outono, menos. */
    private static final float SONGS = 0.5f;
    private static final float DAWN_UNTIL = 0.12f;
    private static final float DAWN_SONGS = 1.8f;
    /** Por segundo, de noite, com a tela toda de mata: a coruja. */
    private static final float HOOTS = 0.06f;
    /** Os grilos nunca passam disto, e somem quando o tempo corre: a noite de 10x dura seis segundos. */
    private static final float CRICKETS_MOST = 0.8f;
    private static final int CRICKETS_UNTIL_PACE = 5;
    /**
     * O trabalho soa na batida que se vê. Ouve-se inteiro quem está mais
     * perto do meio da tela; dos outros, uma batida de vez em quando, baixa.
     * E nunca duas em menos que isto: vila cheia não vira martelada sem fim.
     */
    private static final float WORK_GAP_SECONDS = 0.22f;
    private static final float OTHERS_HEARD = 0.12f;
    /** Por olhada, a chance de se ouvir um dos que conversam, e um dos que fogem. */
    private static final float TALK_HEARD = 0.10f;
    private static final float FLIGHT_HEARD = 0.45f;

    /** Cada canto e cada batida tem mais de uma gravação: a mesma não volta logo em seguida. */
    private static final Voice[] SONG = {Voice.BIRD_LOW, Voice.BIRD_HIGH, Voice.BIRD_TRILL, Voice.BIRD_TWO,
            Voice.BIRD_WARBLE, Voice.BIRD_RISE, Voice.BIRD_COO};
    private static final Voice[] CHOPS = {Voice.CHOP, Voice.CHOP_SPLIT};
    private static final Voice[] PICKS = {Voice.PICK, Voice.PICK_CHIP};
    private static final Voice[] HAMMERS = {Voice.HAMMER, Voice.HAMMER_PEG};
    private static final Voice[] SCYTHES = {Voice.SCYTHE, Voice.SCYTHE_SHORT};
    private static final Voice[] ANVILS = {Voice.ANVIL};
    private static final Voice[] HOES = {Voice.TUFT};
    private static final float BLOW_HEARD = 0.35f;
    private static final float HOWL_HEARD = 0.5f;

    private final float[] target = new float[Voice.VALUES.length];
    private final float[] loudness = new float[Voice.VALUES.length];
    private final Rng rng = new Rng(20261231L);

    private Simulation simulation;
    private float[] health = new float[0];
    private float untilLook;
    private int impacts;
    private int lastLine;
    private int pace = 1;
    private int lastSong = -1;
    private float heardUntil;
    private float sinceWork;

    private float centerX;
    private float centerY;
    private float halfWidth = 1f;
    private float halfHeight = 1f;
    private float closeness;

    /** Um mundo novo na tela: o silêncio volta, e o que já houve nele não soa. */
    void enter(Simulation simulation) {
        this.simulation = simulation;
        if (health.length != simulation.creatures().capacity()) {
            health = new float[simulation.creatures().capacity()];
        }
        Arrays.fill(health, 0f);
        Arrays.fill(loudness, 0f);
        Arrays.fill(target, 0f);
        untilLook = 0f;
        impacts = simulation.forces().impacts();
        lastLine = newestLine();
        heardUntil = simulation.elapsedSeconds();
    }

    /** O pedaço do mundo na tela, em tiles. */
    void stand(float centerX, float centerY, float halfWidth, float halfHeight) {
        this.centerX = centerX;
        this.centerY = centerY;
        this.halfWidth = halfWidth;
        this.halfHeight = halfHeight;
        closeness = clamp((FAR_TILES - 2f * halfWidth) / (FAR_TILES - CLOSE_TILES));
    }

    /** Quantas vezes mais depressa o mundo anda: 1, 3 ou 10. */
    void pace(int multiplier) {
        pace = multiplier;
    }

    /**
     * Um som que vem de um lugar do mundo e não da vida dele, como o raio do jogador:
     * mais fraco de longe e de fora da tela, e do lado em que caiu.
     */
    void at(Stage stage, Voice voice, float x, float y, float volume, float pitch) {
        playAt(stage, voice, x, y, volume * (0.45f + 0.55f * closeness), pitch);
    }

    /** De 0 a 1, o volume de um som contínuo agora. */
    float loudnessOf(Voice voice) {
        return loudness[voice.ordinal()];
    }

    /** @param still com o jogo pausado, o lugar soa e ninguém trabalha nem luta */
    void listen(float delta, boolean still, Stage stage) {
        untilLook -= delta;
        if (untilLook <= 0f) {
            untilLook = LOOK_SECONDS;
            lookAround(stage);
            hearForces(stage);
            if (!still) {
                hearPeople(stage);
                hearNews(stage);
            }
        }
        if (!still) {
            sinceWork += delta;
            hearWork(stage);
        }
        float step = Math.min(1f, delta * 2.5f);
        for (int i = 0; i < loudness.length; i++) {
            loudness[i] += (target[i] - loudness[i]) * step;
        }
    }

    private void lookAround(Stage stage) {
        World world = simulation.world();
        Climate climate = simulation.climate();
        int water = 0;
        int woods = 0;
        int heights = 0;
        int rain = 0;
        int clouds = 0;
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                int x = (int) Math.floor(centerX + halfWidth * (2f * (column + 0.5f) / COLUMNS - 1f));
                int y = (int) Math.floor(centerY + halfHeight * (2f * (row + 0.5f) / ROWS - 1f));
                if (!world.inBounds(x, y)) {
                    water++; // em volta do mapa também é mar
                    continue;
                }
                TileType tile = world.tileAtUnsafe(x, y);
                water += tile.isWater() ? 1 : 0;
                woods += tile == TileType.FOREST || tile == TileType.JUNGLE || tile == TileType.TAIGA ? 1 : 0;
                heights += tile == TileType.MOUNTAIN || tile == TileType.SNOW_PEAK || tile == TileType.SNOW
                        || tile == TileType.TUNDRA ? 1 : 0;
                boolean cloud = climate.isUnderCloud(x, y);
                clouds += cloud ? 1 : 0;
                rain += cloud && !climate.snowsAt(x, y) ? 1 : 0;
            }
        }
        float points = ROWS * COLUMNS;
        float day = climate.daylight();
        boolean winter = climate.season() == Climate.Season.WINTER;
        aim(Voice.SEA, water / points * (0.35f + 0.65f * closeness));
        Climate.Season season = climate.season();
        // O vento tem causa na tela: serra, nuvem que passa, inverno, ou ver o mundo lá de cima.
        // Dia limpo na planície, de perto, é sem vento.
        aim(Voice.WIND, 0.55f * heights / points + 0.40f * clouds / points + (winter ? 0.14f : 0f)
                + (0.10f + 0.06f * day) * (1f - closeness));
        aim(Voice.RAIN, 2f * rain / points * (0.35f + 0.65f * closeness));
        float summer = season == Climate.Season.SUMMER ? 1f : season == Climate.Season.SPRING ? 0.7f : 0.5f;
        aim(Voice.CRICKETS, winter || pace >= CRICKETS_UNTIL_PACE ? 0f
                : CRICKETS_MOST * summer * (1f - day) * closeness * (1f - water / points) / Math.max(1f, 0.5f * pace));
        aim(Voice.FIRE, (float) Math.sqrt(burningInView() / 30f) * (0.3f + 0.7f * closeness));
        float chorus = (climate.hour() < DAWN_UNTIL ? DAWN_SONGS : 1f)
                * (season == Climate.Season.SPRING ? 1.3f : season == Climate.Season.AUTUMN ? 0.6f : 1f);
        if (!winter && rng.chance(SONGS * chorus * LOOK_SECONDS * day * closeness * woods / points)) {
            int song = rng.nextInt(SONG.length - 1);
            song += song >= lastSong && lastSong >= 0 ? 1 : 0; // nunca o mesmo canto duas vezes seguidas
            lastSong = song;
            stage.play(SONG[song], closeness * rng.range(0.35f, 1f), rng.range(-0.8f, 0.8f), rng.range(0.86f, 1.2f));
        }
        if (!winter && rng.chance(HOOTS * LOOK_SECONDS * (1f - day) * closeness * woods / points)) {
            stage.play(Voice.BIRD_COO, 0.7f * closeness, rng.range(-0.8f, 0.8f), rng.range(0.5f, 0.58f));
        }
    }

    private void aim(Voice voice, float loud) {
        target[voice.ordinal()] = clamp(loud);
    }

    private int burningInView() {
        Fire fire = simulation.fire();
        int width = simulation.world().width();
        int count = 0;
        for (int i = 0, n = fire.count(); i < n; i++) {
            count += sees(fire.burningAt(i) % width, fire.burningAt(i) / width, 2f) ? 1 : 0;
        }
        return count;
    }

    private void hearForces(Stage stage) {
        Forces forces = simulation.forces();
        float rumble = 0f;
        float gale = 0f;
        for (int i = 0; i < Forces.CAPACITY; i++) {
            if (!forces.isActive(i)) {
                continue;
            }
            float near = nearness(forces.xOf(i), forces.yOf(i));
            switch (forces.kindOf(i)) {
                case TORNADO:      gale = Math.max(gale, near); rumble = Math.max(rumble, 0.4f * near); break;
                case QUAKE:        rumble = Math.max(rumble, near); break;
                case VOLCANO:      rumble = Math.max(rumble, 0.8f * near); break;
                case METEOR:       rumble = Math.max(rumble, 0.5f * near); break;
                case HEALING_RAIN: aim(Voice.RAIN, Math.max(target[Voice.RAIN.ordinal()], 0.6f * near)); break;
                default:           break;
            }
        }
        aim(Voice.RUMBLE, rumble);
        aim(Voice.WIND, Math.max(target[Voice.WIND.ordinal()], gale));
        if (forces.impacts() != impacts) {
            impacts = forces.impacts();
            int width = simulation.world().width();
            playAt(stage, Voice.BOOM, forces.lastImpact() % width, forces.lastImpact() / width,
                    0.4f + 0.6f * closeness, 1f);
        }
    }

    /** As ferramentas que bateram desde o quadro passado. */
    private void hearWork(Stage stage) {
        float from = heardUntil;
        float now = simulation.elapsedSeconds();
        heardUntil = now;
        if (closeness == 0f || now <= from) {
            return;
        }
        Labour labour = simulation.labour();
        CreaturePool pool = simulation.creatures();
        Creature nearest = null;
        Creature other = null;
        float best = Float.MAX_VALUE;
        int striking = 0;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (!labour.isAtWork(c) || !sees(c.x, c.y, 0f)) {
                continue;
            }
            Labour.Job job = labour.jobOf(c);
            if (soundOf(job) == null) {
                continue;
            }
            float away = Math.abs(c.x - centerX) + Math.abs(c.y - centerY);
            if (away < best) {
                best = away;
                nearest = c;
            }
            if (Trade.strikes(job, c.slot(), from, now) && rng.nextInt(++striking) == 0) {
                other = c;
            }
        }
        if (striking == 0 || sinceWork < WORK_GAP_SECONDS) {
            return;
        }
        boolean first = Trade.strikes(labour.jobOf(nearest), nearest.slot(), from, now);
        Creature worker = first ? nearest : rng.chance(OTHERS_HEARD) ? other : null;
        if (worker != null) {
            sinceWork = 0f;
            Voice[] ways = soundOf(labour.jobOf(worker));
            playAt(stage, ways[rng.nextInt(ways.length)], worker.x, worker.y,
                    (first ? rng.range(0.5f, 0.75f) : rng.range(0.2f, 0.35f)) * closeness, rng.range(0.9f, 1.12f));
        }
    }

    /** A luta, a conversa, a fuga e o uivo de quem está na tela. */
    private void hearPeople(Stage stage) {
        CreaturePool pool = simulation.creatures();
        int hurt = 0;
        int talking = 0;
        int fleeing = 0;
        Creature victim = null;
        Creature talker = null;
        Creature runner = null;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            float before = health[c.slot()];
            health[c.slot()] = c.health;
            if (closeness == 0f || !sees(c.x, c.y, 0f)) {
                continue;
            }
            // De todos, um só, com a mesma chance para cada: não precisa de lista.
            if (c.health < before && Creature.CAUSE_COMBAT.equals(c.lastDamageCause) && rng.nextInt(++hurt) == 0) {
                victim = c;
            }
            if (simulation.isTalking(c)) {
                talker = rng.nextInt(++talking) == 0 ? c : talker;
            } else if (simulation.isFleeing(c)) {
                runner = rng.nextInt(++fleeing) == 0 ? c : runner;
            }
            if (c.reload > Arrows.RELOAD_SECONDS - LOOK_SECONDS) {
                playAt(stage, Voice.BOW, c.x, c.y, closeness, rng.range(0.9f, 1.15f));
            }
        }
        if (victim != null && rng.chance(BLOW_HEARD * hurt)) {
            playAt(stage, victim.soldier ? Voice.CLASH_IRON : Voice.CLASH, victim.x, victim.y,
                    rng.range(0.6f, 0.85f) * closeness, rng.range(0.82f, 1.2f));
        }
        if (runner != null && rng.chance(FLIGHT_HEARD)) {
            playAt(stage, Voice.HELLO, runner.x, runner.y, rng.range(0.45f, 0.7f) * closeness, rng.range(1.35f, 1.75f));
        } else if (talker != null && rng.chance(TALK_HEARD)) {
            playAt(stage, Voice.HELLO, talker.x, talker.y, rng.range(0.15f, 0.28f) * closeness, rng.range(0.75f, 1.1f));
        }
        CreaturePool animals = simulation.wildlife().animals();
        if (simulation.climate().daylight() < 0.3f && animals.activeCount() > 0) {
            Creature animal = animals.activeAt(rng.nextInt(animals.activeCount()));
            if (animal.species == Species.WOLF && sees(animal.x, animal.y, 0f) && rng.chance(HOWL_HEARD)) {
                playAt(stage, Voice.HOWL, animal.x, animal.y, 0.8f * closeness, rng.range(0.9f, 1.1f));
            }
        }
    }

    private static Voice[] soundOf(Labour.Job job) {
        switch (job) {
            case CHOP:  return CHOPS;
            case MINE:  return PICKS;
            case BUILD: return HAMMERS;
            case FORGE: return ANVILS;
            case SOW:   return HOES;
            case REAP:  return SCYTHES;
            default:    return null;
        }
    }

    /** O exército que parte de uma vila à vista toca a trompa. */
    private void hearNews(Stage stage) {
        Chronicle chronicle = simulation.chronicle();
        int width = simulation.world().width();
        for (int i = 0; i < chronicle.historyCount() && chronicle.history(i).id > lastLine; i++) {
            Chronicle.Entry fact = chronicle.history(i);
            if (fact.kind == Chronicle.Kind.MARCH_BEGAN && sees(fact.tile % width, fact.tile / width, 8f)) {
                playAt(stage, Voice.HORN, fact.tile % width, fact.tile / width, 0.3f + 0.5f * closeness, 1f);
                break; // duas trompas juntas viram barulho
            }
        }
        lastLine = newestLine();
    }

    private int newestLine() {
        Chronicle chronicle = simulation.chronicle();
        return chronicle.historyCount() == 0 ? Chronicle.NONE : chronicle.history(0).id;
    }

    private boolean sees(float x, float y, float margin) {
        return Math.abs(x - centerX) <= halfWidth + margin && Math.abs(y - centerY) <= halfHeight + margin;
    }

    /** 1 no meio da tela, e 0 a uma tela dela. De longe tudo fica mais fraco. */
    private float nearness(float x, float y) {
        float away = Math.max(Math.abs(x - centerX) / halfWidth, Math.abs(y - centerY) / halfHeight);
        return clamp(2f - away) * (0.35f + 0.65f * closeness);
    }

    private void playAt(Stage stage, Voice voice, float x, float y, float volume, float pitch) {
        float side = (x - centerX) / halfWidth;
        float away = Math.max(Math.abs(side), Math.abs(y - centerY) / halfHeight);
        float heard = volume * clamp(1.15f - 0.5f * away);
        if (heard > 0.02f) {
            stage.play(voice, clamp(heard), Math.max(-0.8f, Math.min(0.8f, 0.8f * side)), pitch);
        }
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
