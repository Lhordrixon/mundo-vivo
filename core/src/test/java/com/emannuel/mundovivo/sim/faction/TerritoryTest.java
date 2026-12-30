package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TerritoryTest {

    private static World flatLand(int width, int height) {
        World world = new World(width, height, 1L);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }
        return world;
    }

    @Test
    @DisplayName("antes da fundação, todo tile está sem dono")
    void startsFullyUnclaimed() {
        World world = flatLand(4, 4);
        Territory territory = new Territory(world);

        for (int i = 0; i < world.tileCount(); i++) {
            assertEquals(Territory.UNCLAIMED, territory.ownerAt(i));
        }
    }

    @Test
    @DisplayName("sem nenhuma criatura viva, a partilha deixa tudo sem dono")
    void recomputeWithNoCreaturesClaimsNothing() {
        World world = flatLand(6, 6);
        Territory territory = new Territory(world);
        CreaturePool pool = new CreaturePool(4);

        territory.divide(pool);

        for (int i = 0; i < world.tileCount(); i++) {
            assertEquals(Territory.UNCLAIMED, territory.ownerAt(i));
        }
    }

    @Test
    @DisplayName("uma única criatura reivindica toda a terra que consegue alcançar")
    void singleCreatureClaimsAllReachableLand() {
        World world = flatLand(5, 3);
        Territory territory = new Territory(world);
        CreaturePool pool = new CreaturePool(4);

        Creature c = pool.spawn(2.5f, 1.5f, 0f, 0f);
        c.factionId = 7;

        territory.divide(pool);

        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                assertEquals(7, territory.ownerAt(x, y), "tile (" + x + "," + y + ") sem dono");
            }
        }
        assertEquals(world.tileCount(), territory.tileCountOf(7));
    }

    @Test
    @DisplayName("um corredor reto se divide exatamente na metade entre duas facções")
    void straightCorridorSplitsAtTheMidpoint() {
        World world = flatLand(10, 1);
        Territory territory = new Territory(world);
        CreaturePool pool = new CreaturePool(4);

        Creature a = pool.spawn(0.5f, 0.5f, 0f, 0f);
        a.factionId = 0;
        Creature b = pool.spawn(9.5f, 0.5f, 0f, 0f);
        b.factionId = 1;

        territory.divide(pool);

        // Tiles 0..4 estão a 4 passos ou menos de A e a 5 ou mais de B;
        // 5..9 é o espelho. Sem empate em nenhum tile.
        for (int x = 0; x <= 4; x++) {
            assertEquals(0, territory.ownerAt(x, 0), "tile " + x + " deveria ser da facção 0");
        }
        for (int x = 5; x <= 9; x++) {
            assertEquals(1, territory.ownerAt(x, 0), "tile " + x + " deveria ser da facção 1");
        }
        assertAll(
                () -> assertEquals(5, territory.tileCountOf(0)),
                () -> assertEquals(5, territory.tileCountOf(1))
        );
    }

    @Test
    @DisplayName("água nunca é reivindicada, mesmo cercada de território dos dois lados")
    void waterIsNeverClaimed() {
        World world = flatLand(5, 1);
        world.setTile(2, 0, TileType.OCEAN);
        Territory territory = new Territory(world);
        CreaturePool pool = new CreaturePool(4);

        Creature a = pool.spawn(0.5f, 0.5f, 0f, 0f);
        a.factionId = 0;
        Creature b = pool.spawn(4.5f, 0.5f, 0f, 0f);
        b.factionId = 1;

        territory.divide(pool);

        assertAll(
                () -> assertEquals(Territory.UNCLAIMED, territory.ownerAt(2, 0)),
                () -> assertEquals(0, territory.ownerAt(0, 0)),
                () -> assertEquals(0, territory.ownerAt(1, 0)),
                () -> assertEquals(1, territory.ownerAt(3, 0)),
                () -> assertEquals(1, territory.ownerAt(4, 0))
        );
    }

    /**
     * Uma língua de água separa duas margens; o território de cada lado
     * precisa contornar a água para alcançar os tiles do canto oposto — e,
     * nesses dois tiles de canto, a distância pelo grafo empata, e o
     * critério de desempate é quem apareceu primeiro na lista de ativos.
     *
     * <pre>
     *   (0,0)(1,0)(2,0)     y=0: terra
     *   (0,1) água (2,1)    y=1: A à esquerda, água no meio, B à direita
     *   (0,2)(1,2)(2,2)     y=2: terra
     * </pre>
     *
     * <p>Distância real de (1,0) e de (1,2) até A e até B é 2 dos dois
     * lados (contornando por cima ou por baixo da água). A busca alcança
     * esses dois tiles pelo lado de A primeiro porque A é semeado antes de
     * B na lista de ativos do pool — não por estar geometricamente mais
     * perto, que não está.
     */
    @Test
    @DisplayName("território contorna água e empates vão para quem entrou primeiro no pool")
    void territoryRoutesAroundWaterAndBreaksTiesByPoolOrder() {
        World world = flatLand(3, 3);
        world.setTile(1, 1, TileType.OCEAN);
        Territory territory = new Territory(world);
        CreaturePool pool = new CreaturePool(4);

        Creature a = pool.spawn(0.5f, 1.5f, 0f, 0f);
        a.factionId = 0;
        Creature b = pool.spawn(2.5f, 1.5f, 0f, 0f);
        b.factionId = 1;

        territory.divide(pool);

        assertAll(
                () -> assertEquals(0, territory.ownerAt(0, 0)),
                () -> assertEquals(0, territory.ownerAt(0, 1)),
                () -> assertEquals(0, territory.ownerAt(0, 2)),
                () -> assertEquals(0, territory.ownerAt(1, 0), "empate deveria ir para A, semeado primeiro"),
                () -> assertEquals(0, territory.ownerAt(1, 2), "empate deveria ir para A, semeado primeiro"),
                () -> assertEquals(Territory.UNCLAIMED, territory.ownerAt(1, 1)),
                () -> assertEquals(1, territory.ownerAt(2, 0)),
                () -> assertEquals(1, territory.ownerAt(2, 1)),
                () -> assertEquals(1, territory.ownerAt(2, 2))
        );
        assertAll(
                () -> assertEquals(5, territory.tileCountOf(0)),
                () -> assertEquals(3, territory.tileCountOf(1))
        );
    }

    @Test
    @DisplayName("repartir de novo esquece o resultado anterior")
    void recomputeForgetsThePreviousResult() {
        World world = flatLand(4, 1);
        Territory territory = new Territory(world);
        CreaturePool pool = new CreaturePool(4);

        Creature a = pool.spawn(0.5f, 0.5f, 0f, 0f);
        a.factionId = 3;
        territory.divide(pool);
        assertEquals(3, territory.ownerAt(3, 0));

        pool.despawn(a);
        Creature b = pool.spawn(0.5f, 0.5f, 0f, 0f);
        b.factionId = 9;
        territory.divide(pool);

        assertEquals(9, territory.ownerAt(3, 0));
    }

    @Test
    @DisplayName("o nome do reino cai em terra dele, mesmo com o meio na água")
    void centralTileIsAlwaysOwned() {
        // Um anel de terra em volta de um lago: o meio exato é água.
        World world = flatLand(9, 9);
        for (int y = 2; y <= 6; y++) {
            for (int x = 2; x <= 6; x++) {
                world.setTile(x, y, TileType.OCEAN);
            }
        }
        Territory territory = new Territory(world);
        CreaturePool pool = new CreaturePool(2);
        pool.spawn(0.5f, 0.5f, 0f, 0f).factionId = 3;
        territory.divide(pool);

        int tile = territory.centralTileOf(3);
        assertEquals(3, territory.ownerAt(tile));
        // Dos tiles do anel, os mais perto do meio estão a 3 dele.
        int dx = tile % 9 - 4;
        int dy = tile / 9 - 4;
        assertEquals(9, dx * dx + dy * dy);
    }

    @Test
    @DisplayName("reino sem terra não tem lugar para o nome")
    void landlessKingdomHasNoCentralTile() {
        Territory territory = new Territory(flatLand(4, 4));

        assertEquals(-1, territory.centralTileOf(0));
    }

    @Test
    @DisplayName("a versão muda a cada atualização, e só nela")
    void versionChangesOnUpdate() {
        Territory territory = new Territory(flatLand(4, 4));
        int before = territory.version();
        territory.tileCountOf(0);
        assertEquals(before, territory.version());

        territory.update(new CreaturePool(1));
        assertEquals(before + 1, territory.version());
    }

    // ------------------------------------------------------------- memória

    /** Corredor de 40 tiles, facção 0 na ponta esquerda e 1 na direita. */
    private static final class Corridor {
        final World world = flatLand(40, 1);
        final Territory territory = new Territory(world);
        final CreaturePool pool = new CreaturePool(4);
        final Creature left = pool.spawn(10.5f, 0.5f, 0f, 0f);
        final Creature right = pool.spawn(29.5f, 0.5f, 0f, 0f);

        Corridor() {
            left.factionId = 0;
            right.factionId = 1;
            territory.divide(pool); // divisa entre 19 e 20
        }

        void seconds(int count) {
            for (int i = 0; i < count; i++) {
                territory.update(pool);
            }
        }
    }

    @Test
    @DisplayName("a fronteira não anda porque alguém andou")
    void bordersDoNotFollowFootsteps() {
        Corridor c = new Corridor();
        for (int i = 0; i < 60; i++) {
            c.left.x = 14.5f + i % 5;
            c.right.x = 24.5f + i % 7;
            c.seconds(1);
        }
        assertAll(
                () -> assertEquals(20, c.territory.tileCountOf(0)),
                () -> assertEquals(20, c.territory.tileCountOf(1)),
                () -> assertEquals(0, c.territory.ownerAt(19, 0)),
                () -> assertEquals(1, c.territory.ownerAt(20, 0))
        );
    }

    @Test
    @DisplayName("invasor não toma terra enquanto há um defensor por perto")
    void defendedLandIsNotTaken() {
        Corridor c = new Corridor();
        c.right.x = 25.5f;
        c.left.x = 21.5f; // dentro da terra do outro
        c.seconds(Territory.TAKE_SECONDS * 5);
        assertEquals(1, c.territory.ownerAt(20, 0));
        assertEquals(1, c.territory.ownerAt(21, 0));
    }

    @Test
    @DisplayName("morto o defensor, a divisa avança um tile por vez, só até o alcance")
    void undefendedLandFallsTileByTile() {
        Corridor c = new Corridor();
        c.pool.despawn(c.right);
        c.left.x = 19.5f;

        c.seconds(Territory.TAKE_SECONDS - 1);
        assertEquals(20, c.territory.tileCountOf(0));
        c.seconds(1);
        assertEquals(21, c.territory.tileCountOf(0));

        c.seconds(Territory.ABANDON_SECONDS - Territory.TAKE_SECONDS - 1);
        assertEquals(20 + Territory.REACH_TILES, c.territory.tileCountOf(0));
        assertEquals(1, c.territory.ownerAt(39, 0), "o resto ainda é do reino morto");
    }

    @Test
    @DisplayName("terra sem ninguém volta a ficar sem dono, mas só depois do prazo")
    void emptyLandIsAbandonedAfterTheDeadline() {
        Corridor c = new Corridor();
        c.pool.despawn(c.right);

        c.seconds(Territory.ABANDON_SECONDS - 1);
        assertEquals(20, c.territory.tileCountOf(1));
        c.seconds(1);
        assertEquals(0, c.territory.tileCountOf(1));
        assertEquals(20, c.territory.tileCountOf(0), "quem tem gente não perde nada");
    }

    @Test
    @DisplayName("terra sem dono é de quem fica, não de quem passa")
    void unclaimedLandNeedsStaying() {
        World world = flatLand(40, 1);
        Territory territory = new Territory(world);
        CreaturePool pool = new CreaturePool(2);
        Creature c = pool.spawn(0.5f, 0.5f, 0f, 0f);
        c.factionId = 0;
        for (int x = 0; x < 40; x++) {
            c.x = x + 0.5f;
            territory.update(pool);
        }
        assertEquals(0, territory.tileCountOf(0), "passar não ocupa");

        c.x = 20.5f;
        for (int i = 0; i < Territory.CLAIM_SECONDS; i++) {
            territory.update(pool);
        }
        assertEquals(2 * Territory.REACH_TILES + 1, territory.tileCountOf(0));
    }

    @Test
    @DisplayName("terra que vira água deixa de ter dono")
    void floodedLandLosesItsOwner() {
        Corridor c = new Corridor();
        c.world.setTile(5, 0, TileType.DEEP_OCEAN);
        c.seconds(1);
        assertEquals(Territory.UNCLAIMED, c.territory.ownerAt(5, 0));
    }

    @Test
    @DisplayName("criatura sem reino não ocupa nada e não quebra o jogo")
    void kinglessCreatureClaimsNothing() {
        Territory territory = new Territory(flatLand(5, 5));
        CreaturePool pool = new CreaturePool(1);
        pool.spawn(2.5f, 2.5f, 0f, 0f);
        for (int i = 0; i < Territory.CLAIM_SECONDS + 1; i++) {
            territory.update(pool);
        }
        for (int i = 0; i < 25; i++) {
            assertEquals(Territory.UNCLAIMED, territory.ownerAt(i));
        }
    }
}
