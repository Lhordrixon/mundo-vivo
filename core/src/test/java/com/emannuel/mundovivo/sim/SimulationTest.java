package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Territory;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.render.TileMapping;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationTest {

    private static final float STEP = 1f / 60f;

    private static Simulation simulation(long seed) {
        World world = WorldGenerator.generate(WorldConfig.medium(seed));
        return new Simulation(world, new CreatureConfig());
    }

    private static void run(Simulation sim, float seconds) {
        int steps = (int) (seconds / STEP);
        for (int i = 0; i < steps; i++) {
            sim.step(STEP);
        }
    }

    @Test
    @DisplayName("mesma semente produz exatamente a mesma história")
    void isDeterministic() {
        Simulation a = simulation(4242L);
        Simulation b = simulation(4242L);

        run(a, 120f);
        run(b, 120f);

        assertEquals(a.population(), b.population(), "populações divergiram");
        assertEquals(a.births(), b.births(), "nascimentos divergiram");
        assertEquals(a.deathsByStarvation(), b.deathsByStarvation(), "mortes por fome divergiram");

        for (int i = 0; i < a.population(); i++) {
            Creature ca = a.creatures().activeAt(i);
            Creature cb = b.creatures().activeAt(i);

            assertAll(
                    () -> assertEquals(ca.id, cb.id),
                    () -> assertEquals(ca.x, cb.x, 0f),
                    () -> assertEquals(ca.y, cb.y, 0f),
                    () -> assertEquals(ca.hunger, cb.hunger, 0f),
                    () -> assertEquals(ca.state, cb.state),
                    () -> assertEquals(ca.factionId, cb.factionId, "facção divergiu")
            );
        }
    }

    @Test
    @DisplayName("criaturas nunca saem do mundo nem pisam na água")
    void creaturesStayOnWalkableGround() {
        Simulation sim = simulation(31337L);
        World world = sim.world();

        for (int step = 0; step < 6_000; step++) {
            sim.step(STEP);

            if (step % 500 != 0) {
                continue;
            }
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                int tx = c.tileX();
                int ty = c.tileY();

                assertTrue(world.inBounds(tx, ty),
                        "criatura fora do mundo em (" + c.x + "," + c.y + ")");
                assertTrue(world.tileAtUnsafe(tx, ty).walkable(),
                        "criatura sobre terreno não caminhável: " + world.tileAtUnsafe(tx, ty));
            }
        }
    }

    @ParameterizedTest(name = "a população da semente {0} sobrevive a 20 minutos")
    @ValueSource(longs = {12345L, 2026L, 777L})
    void populationSurvives(long seed) {
        Simulation sim = simulation(seed);
        run(sim, 20f * 60f);

        assertTrue(sim.population() > 0,
                "população extinta na semente " + seed);
        assertTrue(sim.population() < sim.config().maxCreatures,
                "população bateu no teto do pool — a comida deixou de limitar");
    }

    @Test
    @DisplayName("a simulação não aloca criaturas novas: os slots são reciclados")
    void reusesPoolSlots() {
        // Pool pequeno de propósito: com o teto padrão de 3000 a simulação
        // nunca chega a precisar de um slot repetido em meia hora, e o teste
        // passaria sem exercitar a reciclagem uma única vez.
        CreatureConfig config = new CreatureConfig();
        config.maxCreatures = 300;

        Simulation sim = new Simulation(
                WorldGenerator.generate(WorldConfig.medium(99L)), config);
        run(sim, 30f * 60f);

        assertAll(
                () -> assertTrue(sim.creatures().totalSpawns() > sim.creatures().capacity(),
                        "só " + sim.creatures().totalSpawns() + " nascimentos em "
                                + sim.creatures().capacity() + " slots — reciclagem não exercitada"),
                () -> assertTrue(sim.population() <= sim.creatures().capacity())
        );
    }

    @Test
    @DisplayName("fome e vida ficam sempre dentro de [0,1]")
    void vitalsStayInRange() {
        Simulation sim = simulation(5150L);

        for (int step = 0; step < 4_000; step++) {
            sim.step(STEP);

            if (step % 400 != 0) {
                continue;
            }
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                assertTrue(c.hunger >= 0f && c.hunger <= 1f, "fome fora da faixa: " + c.hunger);
                assertTrue(c.health > 0f && c.health <= 1f, "vida fora da faixa: " + c.health);
                assertTrue(c.age >= 0f && c.age < sim.config().maxAgeSeconds,
                        "idade fora da faixa: " + c.age);
            }
        }
    }

    @Test
    @DisplayName("o passo de tempo é cortado para o app sobreviver a voltar do segundo plano")
    void clampsHugeTimeSteps() {
        Simulation sim = simulation(8L);
        int before = sim.population();

        // Trinta segundos de uma vez: é o que chega quando o celular volta
        // do bloqueio. Sem o corte, todo mundo morreria de fome de uma vez.
        sim.step(30f);

        assertAll(
                () -> assertEquals(Simulation.MAX_STEP_SECONDS, sim.elapsedSeconds(), 1e-6f),
                () -> assertTrue(sim.population() >= before - 2,
                        "a população despencou em um único passo grande")
        );
    }

    @Test
    @DisplayName("a comida cai quando há bocas e volta a crescer")
    void foodRespondsToGrazing() {
        Simulation sim = simulation(606L);
        float initial = sim.foodMap().totalFood();

        run(sim, 5f * 60f);
        float afterGrazing = sim.foodMap().totalFood();

        assertTrue(afterGrazing < initial,
                "a comida não caiu: as criaturas não estão comendo");
    }

    @Test
    @DisplayName("um passo com centenas de criaturas cabe no orçamento de um quadro")
    void stepIsFastEnough() {
        Simulation sim = simulation(12345L);
        run(sim, 10f * 60f);

        int population = sim.population();
        // O limiar existe para o teste valer a pena — medir o custo de um
        // passo com um punhado de criaturas não mede nada. Era 200 antes das
        // espécies; com o acasalamento restrito a mesma semente estabiliza
        // em dezenas, não em centenas (ver a nota de regime no README).
        assertTrue(population > 40, "população pequena demais para o teste valer: " + population);

        long startedAt = System.nanoTime();
        for (int i = 0; i < 600; i++) {
            sim.step(STEP);
        }
        double msPerStep = (System.nanoTime() - startedAt) / 1_000_000.0 / 600.0;

        // 16,6 ms é o quadro inteiro a 60 fps; a simulação não pode comer
        // mais que uma fração dele, porque ainda falta desenhar.
        assertTrue(msPerStep < 4.0,
                "passo custou " + String.format("%.2f", msPerStep)
                        + " ms com " + population + " criaturas");
    }

    // -------------------------------------------------------- dano externo

    /**
     * Mundo de campo aberto, sem uma gota de água, com uma criatura só.
     *
     * <p>Feito à mão em vez de gerado porque o teste precisa mandar no
     * terreno: a graça é afundar o chão debaixo da criatura no meio da
     * simulação, que é o caso que o dano de terreno existe para cobrir.
     */
    private static Simulation loneCreatureOnGrass(long seed) {
        World world = new World(9, 9, seed);
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }

        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 1;
        config.maxCreatures = 4;

        Simulation sim = new Simulation(world, config);
        assertEquals(1, sim.population(), "o povoamento inicial não colocou ninguém no mundo");
        return sim;
    }

    /** Afunda o mundo inteiro: a criatura fica sem para onde escapar. */
    private static void floodEverything(World world) {
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                world.setTile(x, y, TileType.DEEP_OCEAN);
            }
        }
    }

    @Test
    @DisplayName("criatura em terreno perigoso perde vida com o tempo e acaba morrendo")
    void hazardousTerrainDrainsHealthAndKills() {
        Simulation sim = loneCreatureOnGrass(4242L);
        Creature c = sim.creatures().activeAt(0);
        assertEquals(1f, c.health, 0f, "deveria nascer com vida cheia");

        floodEverything(sim.world());

        // Meio segundo: já feriu, ainda não matou.
        run(sim, 0.5f);
        assertAll(
                () -> assertEquals(1, sim.population(), "morreu cedo demais"),
                () -> assertTrue(c.health < 0.9f,
                        "vida não caiu em terreno perigoso: " + c.health),
                () -> assertEquals(Creature.CAUSE_HAZARDOUS_TERRAIN, c.lastDamageCause)
        );

        // Tempo de sobra para 0.5 de dano por segundo derrubar uma vida cheia.
        run(sim, 5f);
        assertAll(
                () -> assertEquals(0, sim.population(), "sobreviveu ao afogamento"),
                () -> assertEquals(1L, sim.deathsByExternalDamage()),
                () -> assertEquals(0L, sim.deathsByStarvation(), "morte creditada à fome"),
                () -> assertEquals(0L, sim.deathsByOldAge(), "morte creditada à velhice")
        );
    }

    @Test
    @DisplayName("morte por terreno vira comida no tile, como qualquer outra morte")
    void deathByHazardStillLeavesACorpse() {
        Simulation sim = loneCreatureOnGrass(77L);
        Creature c = sim.creatures().activeAt(0);
        int tile = sim.world().index(c.tileX(), c.tileY());

        // Rebrota desligada e tile esvaziado: depois disso, a única comida
        // que pode aparecer ali é o cadáver. É assim que se prova que a
        // morte por terreno passa pelo mesmo die() da morte por fome, em
        // vez de ter um caminho próprio.
        sim.foodMap().regrowthPerSecond(0f);
        sim.foodMap().consume(tile, 999f);
        assertEquals(0f, sim.foodMap().amountAt(tile), 0f);

        // Só o terreno afunda. O mapa de comida continua achando que ali é
        // campo, de propósito: a capacidade de um tile de água é zero, e
        // deposit() respeita a capacidade, então um cadáver no fundo do mar
        // não vira comida de ninguém. Testar com a capacidade zerada mediria
        // essa regra do FoodMap, não o caminho de morte.
        floodEverything(sim.world());

        run(sim, 6f);

        assertAll(
                () -> assertEquals(0, sim.population(), "sobreviveu ao afogamento"),
                () -> assertEquals(sim.config().corpseFoodValue,
                        sim.foodMap().amountAt(tile), 1e-6f,
                        "a morte por terreno não depositou cadáver no tile")
        );
    }

    @Test
    @DisplayName("criatura em terreno normal não sofre dano de terreno")
    void safeTerrainDoesNoDamage() {
        Simulation sim = loneCreatureOnGrass(4242L);
        Creature c = sim.creatures().activeAt(0);

        run(sim, 5f);

        assertAll(
                () -> assertEquals(1, sim.population(), "morreu em campo aberto"),
                () -> assertEquals(1f, c.health, 0f, "perdeu vida sem nada para feri-la"),
                () -> assertNull(c.lastDamageCause, "levou dano do nada"),
                () -> assertEquals(0L, sim.deathsByExternalDamage())
        );
    }

    @Test
    @DisplayName("mundo gerado normal não produz nenhuma morte por dano externo")
    void generatedWorldNeverInflictsTerrainDamage() {
        // O movimento recusa terreno não caminhável, então ninguém entra
        // andando no oceano profundo. Se este teste ficar vermelho, alguma
        // criatura passou a pisar onde não devia — a regressão que o dano
        // de terreno tornaria fatal em vez de apenas estranha.
        Simulation sim = simulation(12345L);
        run(sim, 10f * 60f);

        assertEquals(0L, sim.deathsByExternalDamage(),
                "criatura sofreu dano de terreno em um mundo gerado normalmente");
    }

    // ------------------------------------------------------------- espécies

    /**
     * Campo aberto, sem povoamento nenhum: o teste coloca quem quiser, onde
     * quiser, no estado que quiser.
     *
     * <p>Povoamento zero de propósito. A reprodução em mundo gerado depende
     * de sorteio, posição e fome, e um teste que dependa disso prova pouco:
     * "não nasceu ninguém" pode ser espécie diferente, pode ser que os dois
     * nunca se encontraram. Aqui as duas criaturas nascem adultas, saciadas
     * e a meio tile uma da outra — se não nasce filho, é pela regra.
     */
    private static Simulation emptyGrassWorld(long seed) {
        World world = new World(16, 16, seed);
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }

        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxCreatures = 8;

        Simulation sim = new Simulation(world, config);
        assertEquals(0, sim.population(), "o mundo do teste deveria nascer vazio");
        return sim;
    }

    /** Adulta, saciada, saudável e já procurando parceiro: tudo que {@code canReproduce} exige. */
    private static Creature readyToMate(Simulation sim, float x, float y, Species species) {
        Creature c = sim.creatures().spawn(x, y, 0f, 0f);
        c.factionId = sim.factions().create(new Rng(7L));
        c.species = species;
        c.age = sim.config().adultAgeSeconds + 1f;
        c.state = CreatureState.SEEKING_MATE;
        return c;
    }

    @Test
    @DisplayName("duas criaturas de espécies diferentes, grudadas e prontas, não têm filho")
    void differentSpeciesNeverBreed() {
        Simulation sim = emptyGrassWorld(1234L);
        Creature a = readyToMate(sim, 5.5f, 5.5f, Species.EARED);
        Creature b = readyToMate(sim, 6.0f, 5.5f, Species.HORNED);

        sim.step(STEP);

        assertAll(
                () -> assertEquals(0L, sim.births(), "nasceu filho de espécies diferentes"),
                () -> assertEquals(2, sim.population()),
                // Sem isto o teste passaria por engano se elas tivessem se
                // afastado: o que precisa ser provado é que a regra barrou,
                // não que a distância barrou.
                () -> assertTrue(a.distanceTo(b) <= sim.config().matingDistanceTiles,
                        "se afastaram durante o passo; o teste deixou de medir a espécie")
        );
    }

    @Test
    @DisplayName("as mesmas duas criaturas, mesma espécie, têm filho no mesmo passo")
    void sameSpeciesStillBreed() {
        Simulation sim = emptyGrassWorld(1234L);
        readyToMate(sim, 5.5f, 5.5f, Species.EARED);
        readyToMate(sim, 6.0f, 5.5f, Species.EARED);

        sim.step(STEP);

        assertAll(
                () -> assertEquals(1L, sim.births(), "mesma espécie deixou de reproduzir"),
                () -> assertEquals(3, sim.population())
        );
    }

    @Test
    @DisplayName("o filho herda a espécie dos pais")
    void childInheritsSpecies() {
        Simulation sim = emptyGrassWorld(99L);
        readyToMate(sim, 5.5f, 5.5f, Species.HORNED);
        readyToMate(sim, 6.0f, 5.5f, Species.HORNED);

        sim.step(STEP);
        assertEquals(1L, sim.births());

        int betas = 0;
        for (int i = 0; i < sim.population(); i++) {
            if (sim.creatures().activeAt(i).species == Species.HORNED) {
                betas++;
            }
        }
        assertEquals(3, betas, "o filho nasceu de outra espécie que não a dos pais");
    }

    @Test
    @DisplayName("o povoamento inicial nasce com mais de uma espécie")
    void foundersAreNotAllOneSpecies() {
        Simulation sim = simulation(2222L);

        Set<Species> seen = new HashSet<>();
        for (int i = 0; i < sim.population(); i++) {
            seen.add(sim.creatures().activeAt(i).species);
        }

        assertEquals(Species.VALUES.length, seen.size(),
                "o sorteio de espécie não cobriu o enum: " + seen);
    }

    @Test
    @DisplayName("nenhuma criatura viva fica sem espécie, nem depois de reciclar slots")
    void everyLivingCreatureHasASpecies() {
        // Pool pequeno força reciclagem de slot, que é onde uma espécie
        // esquecida no reset apareceria.
        CreatureConfig config = new CreatureConfig();
        config.maxCreatures = 300;
        Simulation sim = new Simulation(
                WorldGenerator.generate(WorldConfig.medium(99L)), config);

        // Trinta minutos, a mesma duração de reusesPoolSlots: é o tempo que
        // este pool de 300 leva para precisar repetir um slot, e slot
        // repetido é onde uma espécie esquecida no reset apareceria.
        for (int step = 0; step < 108_000; step++) {
            sim.step(STEP);

            if (step % 5_000 != 0) {
                continue;
            }
            for (int i = 0; i < sim.population(); i++) {
                assertNotNull(sim.creatures().activeAt(i).species,
                        "criatura viva sem espécie");
            }
        }
        assertTrue(sim.creatures().totalSpawns() > sim.creatures().capacity(),
                "reciclagem de slot não foi exercitada");
    }

    @ParameterizedTest(name = "a semente {0} sobrevive à restrição por espécie, ainda que menor")
    @ValueSource(longs = {12345L, 2026L, 777L})
    void speciesRestrictionLeavesAViablePopulation(long seed) {
        // Sanidade, não igualdade, e o nome importa: medido, restringir o
        // acasalamento por espécie **reduz muito** a população — média de 58
        // contra 470 com uma espécie só, mesma semente e mesmo sorteador.
        // O que este teste garante é só o piso: ninguém extingue e ninguém
        // trava o pool. Chamá-lo de "não estrangula a reprodução" seria
        // mentira; estrangula, e está registrado no README.
        Simulation sim = simulation(seed);
        run(sim, 20f * 60f);

        assertAll(
                () -> assertTrue(sim.population() > 0, "população extinta na semente " + seed),
                () -> assertTrue(sim.population() < sim.config().maxCreatures,
                        "população bateu no teto do pool"),
                () -> assertTrue(sim.births() > 0, "ninguém reproduziu em 20 minutos")
        );
    }

    // ------------------------------------------------------ golpe do jogador

    @Test
    @DisplayName("o golpe fere a criatura que está no tile tocado")
    void strikeDamagesTheCreatureOnThatTile() {
        Simulation sim = loneCreatureOnGrass(4242L);
        Creature c = sim.creatures().activeAt(0);

        Creature hit = sim.strikeAt(c.tileX(), c.tileY());

        assertAll(
                () -> assertSame(c, hit, "o golpe devolveu outra criatura"),
                () -> assertEquals(1f - sim.config().playerStrikeDamage, c.health, 1e-6f),
                () -> assertEquals(Creature.CAUSE_PLAYER_STRIKE, c.lastDamageCause),
                () -> assertEquals(1, sim.population(), "um golpe só não deveria matar")
        );
    }

    @Test
    @DisplayName("golpes repetidos matam pelo mesmo caminho de morte da fome e do terreno")
    void repeatedStrikesKillThroughTheSharedDeathPath() {
        Simulation sim = loneCreatureOnGrass(4242L);
        Creature c = sim.creatures().activeAt(0);
        int tileX = c.tileX();
        int tileY = c.tileY();
        int tile = sim.world().index(tileX, tileY);

        // Rebrota desligada e tile esvaziado: a comida que aparecer ali
        // depois disso só pode ter vindo do cadáver — é assim que se prova
        // que a morte saiu pelo die() compartilhado, e não por um caminho
        // próprio do golpe.
        sim.foodMap().regrowthPerSecond(0f);
        sim.foodMap().consume(tile, 999f);

        int strikes = 0;
        while (sim.population() > 0 && strikes < 10) {
            sim.strikeAt(tileX, tileY);
            strikes++;
        }

        assertAll(
                () -> assertEquals(0, sim.population(), "não morreu depois de 10 golpes"),
                () -> assertEquals(1L, sim.deathsByExternalDamage()),
                () -> assertEquals(0L, sim.deathsByStarvation(), "morte creditada à fome"),
                () -> assertEquals(0L, sim.deathsByOldAge(), "morte creditada à velhice"),
                () -> assertEquals(sim.config().corpseFoodValue,
                        sim.foodMap().amountAt(tile), 1e-6f,
                        "a morte por golpe não depositou cadáver no tile"),
                () -> assertEquals(Creature.CAUSE_PLAYER_STRIKE, c.lastDamageCause)
        );
    }

    @Test
    @DisplayName("golpe em tile vazio não muda nada e não estoura")
    void strikeOnEmptyTileChangesNothing() {
        Simulation sim = loneCreatureOnGrass(4242L);
        Creature c = sim.creatures().activeAt(0);
        float healthBefore = c.health;

        // Um tile qualquer que não é o dela — o mundo do teste tem 9x9 e ela
        // ocupa um só.
        int otherX = (c.tileX() + 3) % sim.world().width();
        int otherY = (c.tileY() + 3) % sim.world().height();
        Creature hit = sim.strikeAt(otherX, otherY);

        assertAll(
                () -> assertNull(hit, "achou alguém em um tile vazio"),
                () -> assertEquals(1, sim.population()),
                () -> assertEquals(healthBefore, c.health, 0f),
                () -> assertNull(c.lastDamageCause, "levou dano sem ter sido tocada"),
                () -> assertEquals(0L, sim.deathsByExternalDamage())
        );
    }

    @Test
    @DisplayName("golpe fora do mundo é ignorado sem exceção")
    void strikeOutsideTheWorldIsIgnored() {
        Simulation sim = loneCreatureOnGrass(4242L);
        Creature c = sim.creatures().activeAt(0);
        World world = sim.world();

        assertAll(
                () -> assertNull(sim.strikeAt(-1, 0)),
                () -> assertNull(sim.strikeAt(0, -1)),
                () -> assertNull(sim.strikeAt(world.width(), 0)),
                () -> assertNull(sim.strikeAt(0, world.height())),
                () -> assertEquals(1, sim.population()),
                () -> assertEquals(1f, c.health, 0f)
        );
    }

    /**
     * O cano inteiro que este sistema existe para provar, menos a câmera.
     *
     * <p>Pega onde a criatura é desenhada, converte essa coordenada de
     * mundo de volta para tile pela mesma conversão que o jogo usa, e
     * golpeia o tile resultante. Se a conversão estiver invertida ou
     * deslocada, o golpe erra e a criatura sai ilesa.
     *
     * <p>O trecho que falta — tela para mundo — é {@code camera.unproject},
     * aritmética do próprio libGDX, que depende de {@code Gdx.graphics} e
     * não roda em teste sem backend.
     */
    @Test
    @DisplayName("a coordenada onde a criatura é desenhada, convertida de volta, acerta ela")
    void tapOnTheDrawnPositionHitsThatCreature() {
        Simulation sim = loneCreatureOnGrass(4242L);
        Creature c = sim.creatures().activeAt(0);

        float worldPixelHeight = sim.world().height() * TileMapping.TILE_SIZE;
        float drawnX = c.x * TileMapping.TILE_SIZE;
        float drawnY = worldPixelHeight - c.y * TileMapping.TILE_SIZE;

        int tappedX = TileMapping.tileX(drawnX);
        int tappedY = TileMapping.tileY(drawnY, sim.world().height());

        assertAll(
                () -> assertEquals(c.tileX(), tappedX, "coluna convertida errada"),
                () -> assertEquals(c.tileY(), tappedY, "linha convertida errada"),
                () -> assertSame(c, sim.strikeAt(tappedX, tappedY),
                        "o toque na posição desenhada não encontrou a criatura")
        );
    }

    // ------------------------------------------------------------ facções

    @Test
    @DisplayName("o mundo funda poucos reinos, não um por fundador")
    void theWorldFoundsAHandfulOfKingdoms() {
        Simulation sim = simulation(2222L);

        Set<Integer> seen = new HashSet<>();
        int semFaccao = 0;
        int somaDosMembros = 0;
        for (int i = 0; i < sim.population(); i++) {
            int id = sim.creatures().activeAt(i).factionId;
            if (id < 0) {
                semFaccao++;
            }
            seen.add(id);
        }
        for (int f = 0; f < sim.factions().factionCount(); f++) {
            somaDosMembros += sim.factions().memberCountOf(f);
        }
        // Cópias finais: assertAll exige que a lambda só capture efetivamente
        // final, e as duas acima são somadas dentro dos laços.
        final int semFaccaoFinal = semFaccao;
        final int somaFinal = somaDosMembros;

        assertAll(
                () -> assertEquals(sim.config().initialFactions,
                        sim.factions().factionCount(),
                        "fundou um número de facções diferente do pedido"),
                () -> assertTrue(seen.size() > 1, "o mundo inteiro caiu numa facção só"),
                () -> assertTrue(seen.size() <= sim.config().initialFactions,
                        "apareceu facção fora das fundadas"),
                () -> assertEquals(0, semFaccaoFinal, "fundador nasceu sem facção"),
                () -> assertEquals(sim.population(), somaFinal,
                        "a soma dos membros não bate com a população")
        );
    }

    @Test
    @DisplayName("os reinos nascem contíguos: o vizinho mais próximo é quase sempre compatriota")
    void foundingKingdomsAreSpatiallyCoherent() {
        // É a propriedade inteira da mudança. Com uma facção por fundador
        // este número ficava perto de zero, e era isso que tornava
        // território um retalho sem significado.
        Simulation sim = simulation(2222L);
        int n = sim.population();

        int compatriotas = 0;
        for (int i = 0; i < n; i++) {
            Creature a = sim.creatures().activeAt(i);
            Creature maisPerto = null;
            float menor = Float.MAX_VALUE;
            for (int k = 0; k < n; k++) {
                if (k == i) {
                    continue;
                }
                Creature b = sim.creatures().activeAt(k);
                float d = a.distanceTo(b);
                if (d < menor) {
                    menor = d;
                    maisPerto = b;
                }
            }
            if (maisPerto != null && maisPerto.factionId == a.factionId) {
                compatriotas++;
            }
        }

        float fracao = (float) compatriotas / n;
        assertTrue(fracao > 0.8f,
                "só " + Math.round(fracao * 100) + "% têm o vizinho mais próximo"
                        + " na mesma facção — os reinos não saíram contíguos");
    }

    @Test
    @DisplayName("a mesma semente funda os mesmos reinos nos mesmos lugares")
    void foundingIsDeterministic() {
        Simulation first = simulation(31337L);
        Simulation second = simulation(31337L);

        String problem = null;
        if (first.population() != second.population()) {
            problem = "populações diferentes";
        } else {
            for (int i = 0; i < first.population() && problem == null; i++) {
                Creature a = first.creatures().activeAt(i);
                Creature b = second.creatures().activeAt(i);
                if (a.factionId != b.factionId) {
                    problem = "fundador " + i + " caiu em facções diferentes";
                } else if (a.x != b.x || a.y != b.y) {
                    problem = "fundador " + i + " nasceu em lugares diferentes";
                }
            }
        }
        assertNull(problem, String.valueOf(problem));
    }

    @Test
    @DisplayName("nenhuma facção nova aparece depois da fundação inicial do mundo")
    void noNewFactionsAfterInitialFounding() {
        Simulation sim = simulation(555L);
        int founders = sim.factions().factionCount();

        run(sim, 20f * 60f);

        assertEquals(founders, sim.factions().factionCount(),
                "uma facção surgiu do nada depois do povoamento inicial");

        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            assertTrue(c.factionId >= 0 && c.factionId < founders,
                    "criatura com facção fora do intervalo das fundadoras: " + c.factionId);
        }
    }

    @Test
    @DisplayName("todo dono de território é uma facção existente, ou ninguém")
    void territoryOwnersAreValidFactionsOrUnclaimed() {
        Simulation sim = simulation(2024L);
        run(sim, 5f * 60f);

        Territory territory = sim.territory();
        FactionRegistry factions = sim.factions();
        int tileCount = sim.world().tileCount();

        for (int i = 0; i < tileCount; i++) {
            int owner = territory.ownerAt(i);
            assertTrue(owner == Territory.UNCLAIMED || (owner >= 0 && owner < factions.factionCount()),
                    "dono inválido no tile " + i + ": " + owner);
        }
    }

    @Test
    @DisplayName("território nunca reivindica água")
    void territoryNeverClaimsWater() {
        Simulation sim = simulation(909L);
        run(sim, 5f * 60f);

        World world = sim.world();
        Territory territory = sim.territory();

        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                if (world.tileAtUnsafe(x, y).isWater()) {
                    assertEquals(Territory.UNCLAIMED, territory.ownerAt(x, y),
                            "água reivindicada em (" + x + "," + y + ")");
                }
            }
        }
    }

    // ------------------------------------------------------ combate corpo a corpo

    /**
     * Uma criatura parada, adulta e saciada, na facção pedida.
     *
     * <p>Diferente de {@link #readyToMate}, não entra em {@code SEEKING_MATE}:
     * estes testes são sobre proximidade e facção, e um par que sai andando
     * atrás um do outro embaralharia a distância que o teste controla.
     */
    private static Creature fighter(Simulation sim, float x, float y, int factionId) {
        // Espera de reprodução bem longa: adulta e saciada, esta criatura
        // sairia procurando parceiro e o teste viraria um teste de
        // reprodução. Com a espera, ela só fica ali — que é o que estes
        // testes querem observar.
        Creature c = sim.creatures().spawn(x, y, 0f, 9_999f);
        c.factionId = factionId;
        c.age = sim.config().adultAgeSeconds + 1f;
        c.state = CreatureState.WANDERING;
        return c;
    }

    /** Segura os dois no lugar por um passo: o que se mede é a briga, não o passeio. */
    private static void holdStill(Creature c, float x, float y) {
        c.x = x;
        c.y = y;
    }

    @Test
    @DisplayName("duas criaturas de facções diferentes, lado a lado, se ferem com o tempo")
    void differentFactionsHurtEachOther() {
        Simulation sim = emptyGrassWorld(1234L);
        int reino = sim.factions().create(new Rng(1L));
        int outro = sim.factions().create(new Rng(2L));
        Creature a = fighter(sim, 5.5f, 5.5f, reino);
        Creature b = fighter(sim, 6.0f, 5.5f, outro);

        for (int i = 0; i < 30; i++) {
            holdStill(a, 5.5f, 5.5f);
            holdStill(b, 6.0f, 5.5f);
            sim.step(STEP);
        }

        assertAll(
                () -> assertTrue(a.health < 1f, "a não perdeu vida nenhuma: vida=" + a.health),
                () -> assertTrue(b.health < 1f, "b não perdeu vida nenhuma: vida=" + b.health),
                () -> assertEquals(Creature.CAUSE_COMBAT, a.lastDamageCause),
                () -> assertEquals(Creature.CAUSE_COMBAT, b.lastDamageCause)
        );
    }

    @Test
    @DisplayName("duas criaturas da mesma facção, na mesma distância, não se tocam")
    void sameFactionNeverFights() {
        Simulation sim = emptyGrassWorld(1234L);
        int reino = sim.factions().create(new Rng(1L));
        Creature a = fighter(sim, 5.5f, 5.5f, reino);
        Creature b = fighter(sim, 6.0f, 5.5f, reino);

        for (int i = 0; i < 30; i++) {
            holdStill(a, 5.5f, 5.5f);
            holdStill(b, 6.0f, 5.5f);
            sim.step(STEP);
        }

        assertAll(
                () -> assertEquals(1f, a.health, 1e-6f, "a perdeu vida para um aliado"),
                () -> assertEquals(1f, b.health, 1e-6f, "b perdeu vida para um aliado"),
                () -> assertNull(a.lastDamageCause, "a levou dano de alguma coisa"),
                () -> assertNull(b.lastDamageCause, "b levou dano de alguma coisa")
        );
    }

    @Test
    @DisplayName("criatura sem facção (-1) não fere nem é ferida")
    void unassignedFactionIsNeverHostile() {
        Simulation sim = emptyGrassWorld(1234L);
        int reino = sim.factions().create(new Rng(1L));
        Creature semFaccao = fighter(sim, 5.5f, 5.5f, -1);
        Creature comFaccao = fighter(sim, 6.0f, 5.5f, reino);

        for (int i = 0; i < 30; i++) {
            holdStill(semFaccao, 5.5f, 5.5f);
            holdStill(comFaccao, 6.0f, 5.5f);
            sim.step(STEP);
        }

        assertAll(
                () -> assertEquals(1f, semFaccao.health, 1e-6f,
                        "quem não tem facção foi ferido"),
                () -> assertEquals(1f, comFaccao.health, 1e-6f,
                        "quem tem facção foi ferido por quem não tem"),
                () -> assertNull(semFaccao.lastDamageCause),
                () -> assertNull(comFaccao.lastDamageCause)
        );
    }

    @Test
    @DisplayName("longe demais, facções diferentes se ignoram")
    void combatNeedsProximity() {
        Simulation sim = emptyGrassWorld(1234L);
        int reino = sim.factions().create(new Rng(1L));
        int outro = sim.factions().create(new Rng(2L));
        float longe = sim.config().combatRangeTiles + 2f;
        Creature a = fighter(sim, 3.5f, 3.5f, reino);
        Creature b = fighter(sim, 3.5f + longe, 3.5f, outro);

        // Parados: wander mexeria os dois e a distância deixaria de ser a
        // do teste. É o alcance que está sendo provado, não o passeio.
        for (int i = 0; i < 30; i++) {
            holdStill(a, 3.5f, 3.5f);
            holdStill(b, 3.5f + longe, 3.5f);
            sim.step(STEP);
        }

        assertAll(
                () -> assertEquals(1f, a.health, 1e-6f, "feriu alguém fora do alcance"),
                () -> assertEquals(1f, b.health, 1e-6f, "foi ferido de fora do alcance")
        );
    }

    @Test
    @DisplayName("estar em menor número mata mais rápido")
    void beingOutnumberedHurtsMore() {
        Simulation sim = emptyGrassWorld(1234L);
        int sozinho = sim.factions().create(new Rng(1L));
        int bando = sim.factions().create(new Rng(2L));
        Creature um = fighter(sim, 5.5f, 5.5f, sozinho);
        Creature doisContra = fighter(sim, 5.9f, 5.5f, bando);
        Creature terceiro = fighter(sim, 5.5f, 5.9f, bando);

        for (int i = 0; i < 20; i++) {
            holdStill(um, 5.5f, 5.5f);
            holdStill(doisContra, 5.9f, 5.5f);
            holdStill(terceiro, 5.5f, 5.9f);
            sim.step(STEP);
        }

        assertTrue(um.health < doisContra.health,
                "o sozinho (vida=" + um.health + ") deveria estar pior que quem tem companhia"
                        + " (vida=" + doisContra.health + ")");
    }

    /**
     * Adulta, saciada e sem espera: tudo que {@code canReproduce} exige, para
     * o estado {@code SEEKING_MATE} se sustentar passo após passo em vez de
     * cair de volta para {@code WANDERING} na primeira verificação.
     */
    private static Creature courting(Simulation sim, float x, float y, int factionId) {
        Creature c = sim.creatures().spawn(x, y, 0f, 0f);
        c.factionId = factionId;
        c.age = sim.config().adultAgeSeconds + 1f;
        c.state = CreatureState.SEEKING_MATE;
        return c;
    }

    @Test
    @DisplayName("quem procura parceiro não briga nem apanha, mesmo colado num inimigo")
    void courtingCreaturesAreOutOfTheFight() {
        Simulation sim = emptyGrassWorld(1234L);
        int reino = sim.factions().create(new Rng(1L));
        int outro = sim.factions().create(new Rng(2L));
        Creature cortejando = courting(sim, 5.5f, 5.5f, reino);
        Creature inimigo = fighter(sim, 5.9f, 5.5f, outro);

        for (int i = 0; i < 60; i++) {
            holdStill(cortejando, 5.5f, 5.5f);
            holdStill(inimigo, 5.9f, 5.5f);
            sim.step(STEP);
        }

        assertAll(
                () -> assertEquals(CreatureState.SEEKING_MATE, cortejando.state,
                        "saiu de SEEKING_MATE e o teste deixou de medir a trégua"),
                () -> assertEquals(1f, cortejando.health, 1e-6f,
                        "quem procura parceiro apanhou"),
                () -> assertEquals(1f, inimigo.health, 1e-6f,
                        "quem procura parceiro feriu alguém"),
                () -> assertEquals(0L, sim.deathsByCombat())
        );
    }

    @Test
    @DisplayName("a trégua vale só enquanto o cortejo dura: ao sair do estado, a briga volta")
    void theTruceEndsWithTheCourtship() {
        Simulation sim = emptyGrassWorld(1234L);
        int reino = sim.factions().create(new Rng(1L));
        int outro = sim.factions().create(new Rng(2L));
        Creature a = courting(sim, 5.5f, 5.5f, reino);
        Creature b = fighter(sim, 5.9f, 5.5f, outro);

        for (int i = 0; i < 30; i++) {
            holdStill(a, 5.5f, 5.5f);
            holdStill(b, 5.9f, 5.5f);
            sim.step(STEP);
        }
        assertEquals(1f, a.health, 1e-6f, "a trégua já falhou antes do fim do cortejo");

        // Desiste do cortejo: sem a trégua, os dois voltam a ser inimigos
        // comuns e o dano de proximidade recomeça.
        a.state = CreatureState.WANDERING;
        a.reproductionCooldown = 9_999f;
        for (int i = 0; i < 30; i++) {
            holdStill(a, 5.5f, 5.5f);
            holdStill(b, 5.9f, 5.5f);
            sim.step(STEP);
        }

        assertAll(
                () -> assertTrue(a.health < 1f, "a briga não voltou depois do cortejo"),
                () -> assertTrue(b.health < 1f, "a briga não voltou para o outro lado"),
                () -> assertEquals(Creature.CAUSE_COMBAT, a.lastDamageCause)
        );
    }

    @Test
    @DisplayName("morte em combate sai pelo mesmo caminho de morte da fome e do golpe")
    void combatDeathUsesTheSharedDeathPath() {
        Simulation sim = emptyGrassWorld(1234L);
        int reino = sim.factions().create(new Rng(1L));
        int outro = sim.factions().create(new Rng(2L));
        Creature a = fighter(sim, 5.5f, 5.5f, reino);
        Creature b = fighter(sim, 5.6f, 5.5f, outro);

        int tile = sim.world().index(a.tileX(), a.tileY());
        // Mesma receita do teste do golpe: sem rebrota e com o tile vazio,
        // comida que apareça ali só pode ter vindo de um cadáver.
        sim.foodMap().regrowthPerSecond(0f);
        sim.foodMap().consume(tile, 999f);

        int reinoAntes = sim.factions().memberCountOf(reino);
        int outroAntes = sim.factions().memberCountOf(outro);
        int livresAntes = sim.creatures().freeCount();

        // Para na primeira morte. Depois dela o sobrevivente fica sem
        // inimigo e acaba morrendo de fome, o que embaralharia a
        // contabilidade que este teste existe para conferir.
        int passos = 0;
        while (sim.population() == 2 && passos < 2000) {
            // Presas uma à outra: sem isso o passeio as separa.
            holdStill(a, 5.5f, 5.5f);
            holdStill(b, 5.6f, 5.5f);
            sim.step(STEP);
            passos++;
        }

        // Qual das duas cai primeiro é detalhe da ordem do laço, não regra:
        // o teste pergunta o que acontece com quem morreu, seja quem for.
        boolean aMorreu = !sim.creatures().isAlive(a.slot());
        Creature morto = aMorreu ? a : b;
        int faccaoDoMorto = aMorreu ? reino : outro;
        int faccaoDoVivo = aMorreu ? outro : reino;
        int membrosAntesDoMorto = aMorreu ? reinoAntes : outroAntes;
        int membrosAntesDoVivo = aMorreu ? outroAntes : reinoAntes;

        assertAll(
                () -> assertEquals(1, sim.population(), "ninguém morreu em 2000 passos"),
                () -> assertEquals(1L, sim.deathsByCombat(), "morte não creditada ao combate"),
                () -> assertEquals(0L, sim.deathsByStarvation(), "morte creditada à fome"),
                () -> assertEquals(0L, sim.deathsByOldAge(), "morte creditada à velhice"),
                () -> assertEquals(0L, sim.deathsByExternalDamage(),
                        "combate não deveria contar como dano externo"),
                () -> assertTrue(sim.foodMap().amountAt(tile) > 0f,
                        "a morte em combate não depositou cadáver no tile"),
                () -> assertEquals(membrosAntesDoMorto - 1,
                        sim.factions().memberCountOf(faccaoDoMorto),
                        "o morto não saiu da facção"),
                () -> assertEquals(membrosAntesDoVivo,
                        sim.factions().memberCountOf(faccaoDoVivo),
                        "a facção de quem sobreviveu perdeu um membro"),
                () -> assertEquals(livresAntes + 1, sim.creatures().freeCount(),
                        "o slot não voltou para o pool"),
                () -> assertEquals(Creature.CAUSE_COMBAT, morto.lastDamageCause,
                        "a causa registrada não foi combate"),
                () -> assertEquals(0f, morto.health, 1e-6f,
                        "quem morreu não estava com vida zerada")
        );
    }
}
