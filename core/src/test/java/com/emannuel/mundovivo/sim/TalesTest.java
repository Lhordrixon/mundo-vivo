package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** O que a água deixa: por que a roda parou, a marca na casa e o que cada vila conta. */
class TalesTest {

    private static final float STEP = 1f / 30f;
    private static final int WIDTH = 60;
    private static final int RIVER_ROW = 20;

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < Math.round(seconds / STEP); i++) {
            sim.step(STEP);
        }
    }

    /**
     * Um vale com um rio reto até o mar, e doze pessoas à beira dele. No
     * vale raso a barragem manda o rio por outro lado; no fundo, a água
     * passa por cima dela assim que o lago enche.
     */
    private static Simulation valley(float wall) {
        World world = new World(WIDTH, 40, 5L);
        for (int y = 0; y < 40; y++) {
            for (int x = 0; x < WIDTH; x++) {
                boolean river = y == RIVER_ROW && x >= 8;
                world.setTile(x, y, x >= 56 ? TileType.SHALLOW_WATER : river ? TileType.RIVER : TileType.GRASSLAND);
                world.setElevation(x, y, 0.6f - 0.002f * x + wall * Math.min(4, Math.abs(y - RIVER_ROW)));
            }
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        config.maxAgeSeconds = 100_000f;
        Simulation sim = Calm.of(new Simulation(world, config));
        PlayerPowers powers = new PlayerPowers(sim);
        for (int i = 0; i < 12; i++) {
            powers.createAt(35 + i % 4, 24 + i / 4 % 4, Species.EARED);
        }
        return sim;
    }

    private static Simulation milling() {
        return milling(0.03f);
    }

    private static Simulation milling(float wall) {
        Simulation sim = valley(wall);
        while (sim.works().waterMillOf(0) == Villages.NONE && sim.elapsedSeconds() < 900f) {
            sim.step(STEP);
        }
        assertNotEquals(Villages.NONE, sim.works().waterMillOf(0));
        run(sim, 3f);
        return sim;
    }

    private static Chronicle.Entry last(Simulation sim, Chronicle.Kind kind) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            if (sim.chronicle().history(i).kind == kind) {
                return sim.chronicle().history(i);
            }
        }
        return null;
    }

    private static int tale(Simulation sim, int v, Tales.View view) {
        for (int i = 0; i < Tales.PER_VILLAGE; i++) {
            if (sim.tales().eventOf(v, i) != Tales.NONE && sim.tales().viewOf(v, i) == view) {
                return i;
            }
        }
        return Tales.NONE;
    }

    @Test
    @DisplayName("a roda que a barragem secou aponta para a linha da barragem; quando a água volta, para a da queda")
    void theWheelBlamesTheDam() {
        Simulation sim = milling(0.01f);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.raiseDamAt(20, RIVER_ROW);
        int raised = last(sim, Chronicle.Kind.DAM_RAISED).id;
        for (int second = 0; second < 300 && sim.tales().stoppedLineOf(0) == Tales.NONE; second++) {
            run(sim, 1f);
        }
        Chronicle.Entry stop = last(sim, Chronicle.Kind.WHEEL_STOPPED);
        assertNotNull(stop, "a roda parou e ninguém escreveu; girando: " + sim.works().isMillTurning(0) + ", " + sim.works().millStateOf(0) + ", água " + sim.waters().flowBeside(Math.max(0, sim.works().waterMillOf(0))) + " aos " + sim.elapsedSeconds());
        assertEquals(Chronicle.Cause.WATER, stop.cause);
        assertEquals(raised, stop.because);
        assertEquals(stop.id, sim.tales().stoppedLineOf(0));

        powers.breakDam(sim.waters().damAt(RIVER_ROW * WIDTH + 20));
        int fell = last(sim, Chronicle.Kind.DAM_FELL).id;
        assertEquals(raised, last(sim, Chronicle.Kind.DAM_FELL).because);
        run(sim, 20f);
        assertEquals(fell, last(sim, Chronicle.Kind.WHEEL_TURNS).because);
        assertEquals(Tales.NONE, sim.tales().stoppedLineOf(0));
    }

    @Test
    @DisplayName("moinho já destruído quando a água faltou: a água não leva a culpa")
    void aBrokenWheelIsNotTheDamsFault() {
        Simulation sim = milling();
        PlayerPowers powers = new PlayerPowers(sim);
        int mill = sim.works().waterMillOf(0);
        powers.demolishAt(mill % WIDTH, mill / WIDTH, PlayerPowers.Size.ONE);
        assertEquals(Villages.NONE, sim.works().waterMillOf(0));
        powers.raiseDamAt(20, RIVER_ROW);
        run(sim, 60f);
        assertNull(last(sim, Chronicle.Kind.WHEEL_STOPPED));
        assertEquals(Tales.NONE, sim.tales().stoppedLineOf(0));
    }

    @Test
    @DisplayName("quem estava longe não viu a barragem subir, só o rio secar; quem estava perto viu")
    void onlyThoseNearSaw() {
        Simulation far = milling();
        new PlayerPowers(far).raiseDamAt(12, RIVER_ROW);
        assertEquals(Tales.NONE, tale(far, 0, Tales.View.RAISED), "soube sem ninguém ver");

        Simulation near = milling();
        Creature someone = near.creatures().activeAt(0);
        new PlayerPowers(near).raiseDamAt(30, RIVER_ROW);
        int i = tale(near, 0, Tales.View.RAISED);
        assertNotEquals(Tales.NONE, i, someone.x + "," + someone.y);
        assertEquals(Tales.Way.SAW, near.tales().wayOf(0, i));
        assertTrue(near.tales().tellerOf(0, i) >= 0);
        assertEquals(0, near.tales().sourceOf(0, i));
    }

    @Test
    @DisplayName("a cheia marca a casa, com lugar e data; a marca fica depois que o rio volta, e vai no save")
    void theFloodLeavesAMark() throws IOException {
        Simulation sim = milling();
        int house = -1;
        for (int tile = 0; tile < WIDTH * 40 && house < 0; tile++) {
            house = sim.villages().villageAt(tile) == 0 ? tile : -1;
        }
        // Um braço do rio passa ao lado da casa.
        int x = house % WIDTH;
        PlayerPowers powers = new PlayerPowers(sim);
        int dam = -1;
        for (int at = 30; at < 50 && sim.tales().markCount() == 0; at++) {
            if (!powers.raiseDamAt(at, RIVER_ROW)) {
                continue;
            }
            dam = RIVER_ROW * WIDTH + at;
            run(sim, 60f);
            if (sim.waters().damAt(dam) != Waters.NONE) {
                powers.breakDam(sim.waters().damAt(dam));
            }
        }
        Chronicle.Entry fell = last(sim, Chronicle.Kind.DAM_FELL);
        if (sim.tales().markCount() == 0) {
            throw new AssertionError("nenhuma casa marcada; casa em " + x + "," + house / WIDTH + " guardava " + fell.amount);
        }
        assertEquals(dam, sim.tales().markDamTile(0));
        assertEquals(sim.tales().markCount(), fell.otherAmount);
        assertNotEquals(Villages.NONE, sim.villages().villageAt(sim.tales().markedTile(0)));
        assertNotEquals(Tales.NONE, tale(sim, 0, Tales.View.FLOOD));
        float when = sim.tales().markedAt(0);
        run(sim, 120f);
        assertTrue(sim.tales().markCount() > 0, "a marca sumiu");
        assertEquals(when, sim.tales().markedAt(0));
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        assertEquals(sim.tales().markCount(), again.tales().markCount());
        assertEquals(when, again.tales().markedAt(0));
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("quem chega conta o que se sabia ao partir, e a outra vila diz de quem ouviu; o que veio depois, não")
    void whatIsToldIsWhatWasKnown() {
        Simulation sim = milling();
        Villages villages = sim.villages();
        // A segunda vila é a mesma tabela em outro lugar: basta existir para guardar o que ouve.
        PlayerPowers powers = new PlayerPowers(sim);
        for (int i = 0; i < 12; i++) {
            powers.createAt(12 + i % 4, 5 + i / 4, Species.EARED);
        }
        for (int s = 0; s < 120 && !villages.exists(1); s++) {
            run(sim, 1f);
        }
        assertTrue(villages.exists(1), "não nasceu a segunda vila");
        Tales tales = sim.tales();
        float left = sim.elapsedSeconds();
        tales.learn(0, 900, Tales.View.RAISED, Tales.Way.SAW, left, 1234, 7, 0);
        run(sim, 2f);
        tales.learn(0, 901, Tales.View.FELL, Tales.Way.SAW, sim.elapsedSeconds(), 1234, 7, 0);
        tales.tell(0, villages.nameSeedOf(0), left, 1, 55);
        int heard = tale(sim, 1, Tales.View.RAISED);
        assertNotEquals(Tales.NONE, heard);
        assertEquals(Tales.Way.HEARD, tales.wayOf(1, heard));
        assertEquals(55, tales.tellerOf(1, heard));
        assertEquals(villages.nameSeedOf(0), tales.sourceOf(1, heard));
        assertEquals(Tales.NONE, tale(sim, 1, Tales.View.FELL), "contou o que aconteceu depois de sair");
        assertFalse(tales.learn(1, 900, Tales.View.RAISED, Tales.Way.FOUND, 0f, 1234, 9, 0), "achou o que já sabia");
        // As duas contam o mesmo fato de jeitos diferentes.
        assertEquals(Tales.Way.SAW, tales.wayOf(0, tale(sim, 0, Tales.View.RAISED)));
    }

    @Test
    @DisplayName("sem barragem nenhuma, a roda que para no limite culpa quem bebe do rio, e isso se escreve uma vez só")
    void thirstUpstreamStopsTheWheelAndIsToldOnce() {
        Simulation sim = milling();
        int mine = sim.villages().nameSeedOf(0);
        PlayerPowers powers = new PlayerPowers(sim);
        // Duas vilas novas rio acima, uma em cada margem, que não param de receber gente: com a do moinho,
        // são três a beber, e isso tira a força da roda. Cabem ali só nestes lugares: vila não nasce colada em vila.
        int[][] above = {{20, 12}, {8, 26}};
        for (int i = 0; i < 16; i++) {
            powers.createAt(above[i % 2][0] + i / 2 % 2, above[i % 2][1] + i / 8, Species.EARED);
        }
        for (int i = 0; i < 700 && sim.tales().stoppedLineOf(0) == Tales.NONE; i++) {
            powers.createAt(above[i % 2][0] + i / 2 % 3, above[i % 2][1] + i / 6 % 2, Species.EARED);
            run(sim, 1f);
        }
        int drinking = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            drinking += sim.villages().exists(v) && sim.waters().intakeOf(v) != Waters.NONE ? 1 : 0;
        }
        assertTrue(drinking >= 3, "a cena não se montou: só " + drinking + " vilas bebem do rio");
        run(sim, 60f);
        int told = 0;
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            Chronicle.Entry entry = sim.chronicle().history(i);
            if (entry.kind == Chronicle.Kind.WHEEL_STOPPED) {
                told++;
                assertEquals(Chronicle.Cause.THIRST, entry.cause);
                assertEquals(mine, entry.village);
                assertNotEquals(0, entry.amount, "não diz que vila bebeu");
            }
            assertNotEquals(Chronicle.Kind.WHEEL_TURNS, entry.kind);
        }
        assertEquals(1, told);
    }
}
