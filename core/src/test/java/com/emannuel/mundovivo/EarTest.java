package com.emannuel.mundovivo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.Synth.Voice;
import com.emannuel.mundovivo.sim.Forces;
import com.emannuel.mundovivo.sim.PlayerPowers;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.WorldSave;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

class EarTest {

    private static final float STEP = 0.05f;

    private final Simulation simulation = new Simulation(
            WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
    private final Ear ear = new Ear();
    private final Map<Voice, Integer> heard = new EnumMap<>(Voice.class);
    private float loudest;
    private float lastPan;

    @BeforeEach
    void enter() {
        ear.enter(simulation);
    }

    private void note(Voice voice, float volume, float pan, float pitch) {
        assertTrue(volume > 0f && volume <= 1f && Math.abs(pan) <= 1f && pitch >= 0.5f && pitch <= 2f,
                voice + " fora do que o aparelho aceita: " + volume + ", " + pan + ", " + pitch);
        heard.merge(voice, 1, Integer::sum);
        loudest = Math.max(loudest, volume);
        lastPan = pan;
    }

    private void listen(float seconds, boolean paused) {
        for (float t = 0f; t < seconds; t += STEP) {
            if (!paused) {
                simulation.step(STEP);
            }
            ear.listen(STEP, paused, this::note);
        }
    }

    private int count(Voice voice) {
        return heard.getOrDefault(voice, 0);
    }

    /** O canto do mapa em que a tela de {@code 2 * half} tiles tem mais disto. */
    private void standOnMost(TileType wanted, float half) {
        World world = simulation.world();
        int best = -1;
        for (int y = (int) half; y < world.height() - half; y += 2) {
            for (int x = (int) half; x < world.width() - half; x += 2) {
                int count = 0;
                for (int dy = -4; dy <= 4; dy++) {
                    for (int dx = -4; dx <= 4; dx++) {
                        count += world.tileAt(x + dx, y + dy) == wanted ? 1 : 0;
                    }
                }
                if (count > best) {
                    best = count;
                    ear.stand(x, y, half, half * 0.5f);
                }
            }
        }
    }

    @Test
    @DisplayName("no mar se ouve o mar; na mata, os pássaros")
    void placesSoundLikeThemselves() {
        standOnMost(TileType.DEEP_OCEAN, 8f);
        listen(10f, true);
        float atSea = ear.loudnessOf(Voice.SEA);
        int birdsAtSea = count(Voice.BIRD_LOW) + count(Voice.BIRD_HIGH) + count(Voice.BIRD_TRILL);

        standOnMost(TileType.FOREST, 8f);
        listen(30f, true);
        int birds = count(Voice.BIRD_LOW) + count(Voice.BIRD_HIGH) + count(Voice.BIRD_TRILL) - birdsAtSea;

        assertTrue(atSea > 0.9f, "mar em alto-mar: " + atSea);
        assertEquals(0, birdsAtSea);
        assertTrue(ear.loudnessOf(Voice.SEA) < 0.5f * atSea);
        assertTrue(birds > 5, "pássaros em 30 s de mata: " + birds);
    }

    @Test
    @DisplayName("de perto se ouve o trabalho; pausado ou de longe, não")
    void workIsHeardOnlyFromUpClose() {
        float middleX = simulation.world().width() / 2f;
        float middleY = simulation.world().height() / 2f;
        ear.stand(middleX, middleY, 100f, 60f);
        listen(120f, false);
        assertEquals(0, count(Voice.CHOP) + count(Voice.HAMMER) + count(Voice.SCYTHE) + count(Voice.PICK));

        Creature someone = simulation.creatures().activeAt(0);
        ear.stand(someone.x, someone.y, 20f, 20f);
        listen(30f, true);
        assertEquals(0, count(Voice.CHOP) + count(Voice.HAMMER) + count(Voice.SCYTHE) + count(Voice.PICK));

        ear.stand(middleX, middleY, 30f, 30f);
        listen(180f, false);
        assertTrue(count(Voice.CHOP) > 0, "ninguém ouviu cortar lenha: " + heard);
        assertTrue(count(Voice.CHOP) + count(Voice.HAMMER) + count(Voice.SCYTHE) + count(Voice.PICK) < 180 * 2,
                "vira martelada sem fim: " + heard);
    }

    @Test
    @DisplayName("o meteoro estronda uma vez, do lado em que caiu, e o de antes não soa ao abrir o mundo")
    void meteorIsHeardOnceAndFromItsSide() {
        float x = simulation.world().width() / 2f;
        float y = simulation.world().height() / 2f;
        ear.stand(x - 8f, y, 16f, 10f);
        new PlayerPowers(simulation).unleash(Forces.Kind.METEOR, (int) x, (int) y);
        for (float t = 0f; t < Forces.FALL_SECONDS + 1f; t += STEP) {
            simulation.step(STEP);
            ear.listen(STEP, false, (voice, volume, pan, pitch) -> {
                if (voice == Voice.BOOM) {
                    note(voice, volume, pan, pitch);
                }
            });
        }
        assertEquals(1, count(Voice.BOOM));
        assertTrue(lastPan > 0.2f, "caiu à direita e soou em " + lastPan);
        assertTrue(ear.loudnessOf(Voice.RUMBLE) > 0f);

        ear.enter(simulation);
        assertEquals(0f, ear.loudnessOf(Voice.RUMBLE));
        listen(2f, true);
        assertEquals(1, count(Voice.BOOM));
    }

    @Test
    @DisplayName("ouvir não muda o mundo")
    void listeningChangesNothing() {
        Simulation deaf = new Simulation(WorldGenerator.generate(WorldConfig.small(7L)), new CreatureConfig());
        ear.stand(simulation.world().width() / 2f, simulation.world().height() / 2f, 25f, 25f);
        for (float t = 0f; t < 120f; t += STEP) {
            deaf.step(STEP);
        }
        listen(120f, false);
        assertTrue(loudest > 0f);
        assertArrayEquals(WorldSave.toBytes(deaf), WorldSave.toBytes(simulation));
    }
}
