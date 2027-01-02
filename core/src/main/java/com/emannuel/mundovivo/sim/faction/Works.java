package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.Forces;
import com.emannuel.mundovivo.sim.Waters;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * O que cada vila tem além das casas: a fogueira, o depósito, as lavouras, o
 * moinho, o que está guardado e a obra da vez.
 *
 * <p>Aqui a vila só decide e guarda. Quem corta, planta, carrega e martela é
 * gente, uma por uma: {@code sim/Labour}. Nada aparece feito: uma tenda só
 * vira casa quando alguém trouxe a madeira e alguém a ergueu.
 *
 * <p>Nenhum sorteio passa por aqui, e nada aloca por segundo. Os números e o
 * porquê: docs/decisoes/0019-vila-que-trabalha.md.
 */
public final class Works {

    /** O que há num tile. Novas só no fim: o número vai no save. */
    public enum Place {
        NONE, FIRE, DEPOT, MILL, FIELD, FORGE, WATERMILL;

        static final Place[] VALUES = values();
    }

    /** O que se carrega e se guarda. Novas só no fim. */
    public enum Good {
        NONE, WOOD, STONE, GRAIN, MEAL, ORE, IRON,
        /** Ferramenta de pedra lascada. */
        FLINT;

        public static final Good[] VALUES = values();
    }

    /** Quanto cabe de cada coisa, na ordem de {@link Good}. */
    private static final int[] ROOM = {0, 40, 30, 60, 120, 12, 12, 12};

    /** Uma lavoura são 3 por 2 tiles, e a vila tem até três. */
    static final int PLOT_WIDTH = 3;
    static final int PLOT_HEIGHT = 2;
    public static final int PLOT_TILES = PLOT_WIDTH * PLOT_HEIGHT;
    public static final int MAX_PLOTS = 3;
    private static final int FIRST_PLOT_HOUSES = 3;
    private static final int HOUSES_PER_PLOT = 4;
    private static final float FERTILE = 0.3f;

    /** Lavoura madura, e quanto cresce por segundo depois de semeada. */
    public static final int RIPE = 100;
    private static final int CROP_GROWTH = 3;
    private static final int RAIN_GROWTH = 25;

    /** Refeições de um punhado de grão: inteiro, ou moído. */
    private static final int MEALS_PER_GRAIN = 1;
    private static final int MEALS_PER_FLOUR = 2;

    /** Com a roda parada e menos refeições que isto, a vila come o grão sem moer. */
    private static final int RAW_MEALS = 10;

    /** Quanto o moinho leva para moer um punhado. */
    private static final int MILLING_SECONDS = 3;

    /** Uma lenha dura isto. */
    private static final int FIREWOOD_SECONDS = 20;
    private static final int DEPOT_SECONDS = 20;

    static final int HOUSE_WOOD = 6;
    /** A lenha da noite: a obra não a toca, ou a fogueira se apagava quando mais se precisa dela. */
    private static final int NIGHT_WOOD = 2;
    static final int HOUSE_STONE = 6;
    /** A casa alta de madeira, dos orelhudos, no lugar da de pedra. */
    static final int TALL_HOUSE_WOOD = 10;
    static final int MILL_WOOD = 10;
    static final int FORGE_WOOD = 4;
    static final int FORGE_STONE = 6;

    /** Pedra guardada para as casas grandes; e a que basta para as ferramentas. */
    private static final int STONE_GOAL = 16;
    private static final int STONE_FOR_TOOLS = 4;
    /** Com isto guardado, a vila para de buscar minério. */
    private static final int ORE_GOAL = 6;
    private static final int IRON_GOAL = 6;

    /** Segundos de martelo, somando os de todo mundo. */
    private static final float HOUSE_LABOUR = 14f;
    private static final float MILL_LABOUR = 24f;
    private static final float DEPOT_LABOUR = 12f;
    private static final float FORGE_LABOUR = 20f;

    /** Folga de fogueira, depósito e moinho: dos lados, e à frente, para nada os tapar. */
    private static final int SIDE_ROOM = 2;
    private static final int FRONT_ROOM = 2;
    /** O telhado tem três tiles de altura: mais perto que isto, a fogueira atrás dele parece incêndio. */
    private static final int FIRE_ROOM = 4;

    /** De quanto em quanto tempo a vila procura lugar para uma lavoura. */
    private static final int PLAN_SECONDS = 8;
    private static final int PLACE_REACH = 9;

    private final World world;
    private final Villages villages;
    private final Territory territory;
    private Waters waters;

    private final byte[] place;
    private final byte[] owner;
    /** Lavoura: 0 é terra nua, {@link #RIPE} é madura. Moinho e forja: 0 é obra, 1 é pronto. */
    private final byte[] grown;

    private final int[] name = new int[Villages.CAPACITY];
    private final boolean[] known = new boolean[Villages.CAPACITY];
    private final int[] fire = new int[Villages.CAPACITY];
    private final int[] depot = new int[Villages.CAPACITY];
    private final int[] mill = new int[Villages.CAPACITY];
    private final int[] forge = new int[Villages.CAPACITY];
    private final int[] plots = new int[Villages.CAPACITY * MAX_PLOTS];
    private final int[] site = new int[Villages.CAPACITY];
    private final float[] siteLabour = new float[Villages.CAPACITY];
    private final int[] stock = new int[Villages.CAPACITY * Good.VALUES.length];

    private int seconds;
    private int version;

    public Works(World world, Villages villages, Territory territory) {
        this.world = world;
        this.villages = villages;
        this.territory = territory;
        place = new byte[world.tileCount()];
        owner = new byte[world.tileCount()];
        grown = new byte[world.tileCount()];
        Arrays.fill(plots, Villages.NONE);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            forget(v);
        }
        villages.keepClearOf(this);
    }

    // --------------------------------------------------------------- consultas

    public Place placeAt(int tile) {
        return Place.VALUES[place[tile]];
    }

    /** De que vila é o que há no tile; só vale onde {@link #placeAt} não é NONE. */
    public int villageAt(int tile) {
        return owner[tile];
    }

    /** O quanto a lavoura do tile cresceu; 0 é terra por semear. */
    public int growthAt(int tile) {
        return grown[tile];
    }

    public int stockOf(int village, Good good) {
        return stock[village * Good.VALUES.length + good.ordinal()];
    }

    /** Quanto cabe no depósito. */
    public static int roomFor(Good good) {
        return ROOM[good.ordinal()];
    }

    public int fireOf(int village) {
        return fire[village];
    }

    public int depotOf(int village) {
        return depot[village];
    }

    /** O moinho pronto da vila, ou {@link Villages#NONE}. */
    public int millOf(int village) {
        return mill[village] != Villages.NONE && grown[mill[village]] > 0 ? mill[village] : Villages.NONE;
    }

    /** O moinho de roda da vila, pronto, ou {@link Villages#NONE} se ela não tem ou se o dela é de vento. */
    public int waterMillOf(int village) {
        int tile = millOf(village);
        return tile != Villages.NONE && place[tile] == Place.WATERMILL.ordinal() ? tile : Villages.NONE;
    }

    /** O que falta para o moinho dar farinha. */
    public enum MillState { NO_MILL, WORKING, NO_WATER, NO_GRAIN, NO_ROOM, NOBODY }

    /** Há força para moer: vento sempre há, e água, só com vazão que chegue. */
    public boolean isMillTurning(int village) {
        int wheel = waterMillOf(village);
        return millOf(village) != Villages.NONE
                && (wheel == Villages.NONE || waters.flowBeside(wheel) >= Waters.WHEEL);
    }

    /** Farinha pede força, grão, lugar no depósito e alguém na vila. */
    public MillState millStateOf(int village) {
        if (millOf(village) == Villages.NONE) {
            return MillState.NO_MILL;
        }
        if (!isMillTurning(village)) {
            return MillState.NO_WATER;
        }
        if (villages.residentsOf(village) == 0) {
            return MillState.NOBODY;
        }
        if (stockOf(village, Good.GRAIN) == 0) {
            return MillState.NO_GRAIN;
        }
        return stockOf(village, Good.MEAL) + MEALS_PER_FLOUR > roomFor(Good.MEAL)
                ? MillState.NO_ROOM : MillState.WORKING;
    }

    /** Sai farinha agora. */
    public boolean isMilling(int village) {
        return millStateOf(village) == MillState.WORKING;
    }

    /** A oficina pronta da vila, que com minério vira forja, ou {@link Villages#NONE}. */
    public int forgeOf(int village) {
        return forge[village] != Villages.NONE && grown[forge[village]] > 0 ? forge[village] : Villages.NONE;
    }

    /** Vila que já passou das tendas, e tem lenha para a forja, quer minério. */
    public boolean wantsOre(int village) {
        return villages.stageOf(village) > Villages.TENT && stockOf(village, Good.WOOD) >= FORGE_WOOD
                && stockOf(village, Good.ORE) < ORE_GOAL && stockOf(village, Good.IRON) < IRON_GOAL;
    }

    private boolean wantsForge(int village) {
        return forge[village] == Villages.NONE && villages.stageOf(village) > Villages.TENT;
    }

    /** Há no depósito uma ferramenta, de pedra ou de ferro. */
    public boolean hasTool(int village) {
        return stockOf(village, Good.IRON) + stockOf(village, Good.FLINT) > 0;
    }

    /** Fogo aceso: há lenha, e gente para cuidar dele. Sem depósito, queima-se o que sobrou dele. */
    public boolean isLit(int village) {
        return fire[village] != Villages.NONE && (depot[village] == Villages.NONE || stockOf(village, Good.WOOD) > 0)
                && villages.residentsOf(village) > 0;
    }

    /** O tile da casa ou do moinho que estão erguendo, ou {@link Villages#NONE}. */
    public int siteOf(int village) {
        return site[village];
    }

    /** De que vila é a obra do tile, ou {@link Villages#NONE} se não há obra nele. */
    public int villageOfSite(int tile) {
        int v = isWorkshop(tile) ? owner[tile] : villages.villageAt(tile);
        return v != Villages.NONE && site[v] == tile ? v : Villages.NONE;
    }

    /** Quem diz quanta água empurra cada roda. */
    public void follow(Waters waters) {
        this.waters = waters;
    }

    /** Moinho ou forja: o que se ergue e não é casa. */
    private boolean isWorkshop(int tile) {
        return place[tile] == Place.MILL.ordinal() || place[tile] == Place.FORGE.ordinal()
                || place[tile] == Place.WATERMILL.ordinal() || place[tile] == Place.DEPOT.ordinal();
    }

    /** O canto de uma das lavouras da vila, ou {@link Villages#NONE}. */
    public int plotOf(int village, int index) {
        return plots[village * MAX_PLOTS + index];
    }

    /**
     * Quanta pedra a vila quer guardada. Para a oficina e as ferramentas,
     * pouca; muita, só a de chifrudos quando não há mais tenda. A casa
     * grande dos orelhudos é de madeira.
     */
    public int stoneGoalOf(int village) {
        if (buildsInStone(village) && villages.lowestHouse(village, 1) == Villages.NONE) {
            return STONE_GOAL;
        }
        return wantsForge(village) ? FORGE_STONE : forgeOf(village) != Villages.NONE ? STONE_FOR_TOOLS : 0;
    }

    private boolean buildsInStone(int village) {
        Species people = villages.peopleOf(village);
        return people == Species.HORNED || people == Species.DELVER;
    }

    /** Muda quando algo é posto ou tirado do mapa. */
    public int version() {
        return version;
    }

    // --------------------------------------------------------------- mudanças

    /** Alguém pôs algo no depósito. O que não cabe se perde. */
    public void store(int village, Good good, int amount) {
        if (good == Good.GRAIN && millOf(village) == Villages.NONE) {
            good = Good.MEAL;
            amount *= MEALS_PER_GRAIN;
        }
        meet(village);
        int slot = village * Good.VALUES.length + good.ordinal();
        stock[slot] = Math.min(ROOM[good.ordinal()], stock[slot] + amount);
    }

    /** Só o que é de vila conhecida vai no save: quem ganha a primeira lenha já conta. */
    private void meet(int v) {
        known[v] = true;
        name[v] = villages.nameSeedOf(v);
    }

    /** Alguém tira do depósito para levar embora. @return se havia tudo isso */
    public boolean takeOut(int village, Good good, int amount) {
        return spend(village, good, amount);
    }

    private boolean spend(int village, Good good, int amount) {
        if (stockOf(village, good) < amount) {
            return false;
        }
        stock[village * Good.VALUES.length + good.ordinal()] -= amount;
        return true;
    }

    /** O reino tem refeição guardada no depósito deste tile. */
    public boolean hasMeal(int tile, int factionId) {
        return place[tile] == Place.DEPOT.ordinal() && villages.factionOf(owner[tile]) == factionId
                && stockOf(owner[tile], Good.MEAL) > 0;
    }

    public void eatMeal(int tile) {
        spend(owner[tile], Good.MEAL, 1);
    }

    public void sow(int tile) {
        if (place[tile] == Place.FIELD.ordinal() && grown[tile] == 0) {
            grown[tile] = 1;
        }
    }

    /** A lavoura já plantada fica madura de uma vez. */
    public void ripen(int tile) {
        if (place[tile] == Place.FIELD.ordinal() && grown[tile] > 0) {
            grown[tile] = (byte) RIPE;
        }
    }

    /** A lavoura murcha: volta a ser broto. */
    public void wither(int tile) {
        if (place[tile] == Place.FIELD.ordinal() && grown[tile] > 1) {
            grown[tile] = 1;
        }
    }

    public boolean isRipe(int tile) {
        return place[tile] == Place.FIELD.ordinal() && grown[tile] >= RIPE;
    }

    /** @return se havia o que colher */
    public boolean reap(int tile) {
        if (place[tile] != Place.FIELD.ordinal() || grown[tile] < RIPE) {
            return false;
        }
        grown[tile] = 0;
        return true;
    }

    /** Alguém trabalhou na obra da vila por este tempo. */
    public void hammer(int village, float seconds) {
        int tile = site[village];
        siteLabour[village] -= seconds;
        if (tile == Villages.NONE || siteLabour[village] > 0f) {
            return;
        }
        if (isWorkshop(tile)) {
            grown[tile] = 1;
        } else {
            villages.raiseHouse(tile);
        }
        site[village] = Villages.NONE;
    }

    /** Um raio, ou o chão que mudou: o que não aguenta some. */
    public void strike(int tile) {
        strike(tile, 0);
    }

    /** A casa do depósito caiu, mas não virou cinza: metade se tira dos escombros, e espera o depósito novo. */
    public void crush(int tile) {
        strike(tile, 2);
    }

    private void strike(int tile, int part) {
        if (place[tile] == Place.NONE.ordinal()) {
            return;
        }
        int v = owner[tile];
        if (tile == depot[v]) {
            depot[v] = Villages.NONE;
            for (int good = v * Good.VALUES.length; good < (v + 1) * Good.VALUES.length; good++) {
                stock[good] = part == 0 ? 0 : stock[good] / part;
            }
        } else if (tile == fire[v]) {
            fire[v] = Villages.NONE;
        } else if (tile == mill[v]) {
            mill[v] = Villages.NONE;
        } else if (tile == forge[v]) {
            forge[v] = Villages.NONE;
        }
        if (tile == site[v]) {
            site[v] = Villages.NONE;
        }
        take(tile);
    }

    /** O fogo passou: a lavoura volta a ser terra nua, e o que é de madeira some. */
    public void burn(int tile) {
        if (place[tile] == Place.FIELD.ordinal()) {
            grown[tile] = 0;
        } else if (place[tile] != Place.FIRE.ordinal()) {
            strike(tile);
        }
    }

    /** O tipo do chão mudou. */
    public void retile(int tile) {
        TileType type = world.tileAtUnsafe(tile % world.width(), tile / world.width());
        if (!type.isFirm() || place[tile] == Place.FIELD.ordinal() && type.fertility() < FERTILE) {
            strike(tile);
        }
    }

    public void water(int tile) {
        if (place[tile] == Place.FIELD.ordinal() && grown[tile] > 0) {
            grown[tile] = (byte) Math.min(RIPE, grown[tile] + RAIN_GROWTH);
        }
    }

    // ------------------------------------------------------------- um segundo

    /** Chamar depois de as vilas e a terra se atualizarem. */
    public void update(Climate climate, Rng rng) {
        seconds++;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (known[v] && (!villages.exists(v) || villages.nameSeedOf(v) != name[v])) {
                abandon(v);
            }
            if (villages.exists(v)) {
                meet(v);
                if (villages.residentsOf(v) > 0) {
                    live(v, climate, rng);
                }
            }
        }
    }

    private void live(int v, Climate climate, Rng rng) {
        if (fire[v] == Villages.NONE) {
            int open = openSpot(v);
            fire[v] = put(open != Villages.NONE ? open : spotNear(v, villages.centerOf(v), 2), v, Place.FIRE);
        }
        // Vila nova ergue o depósito na hora; a que perdeu o dela leva um tempo para se ajeitar.
        if (depot[v] == Villages.NONE && (villages.housesOf(v) < 3 || (seconds + v) % DEPOT_SECONDS == 0)) {
            depot[v] = put(spotNear(v, villages.centerOf(v), 2), v, Place.DEPOT);
            if (depot[v] != Villages.NONE && villages.housesOf(v) >= 3 && (site[v] == Villages.NONE || !isWorkshop(site[v]))) {
                // Já guarda comida desde o primeiro dia, mas a coberta se ergue com andaime e martelo.
                begin(v, depot[v], DEPOT_LABOUR);
            }
        }
        if ((seconds + v) % FIREWOOD_SECONDS == 0 && isLit(v) && stockOf(v, Good.WOOD) > 0) {
            spend(v, Good.WOOD, 1);
        }
        if (seconds % MILLING_SECONDS == 0) {
            if (isMilling(v)) {
                spend(v, Good.GRAIN, 1);
                store(v, Good.MEAL, MEALS_PER_FLOUR);
            } else if (millStateOf(v) == MillState.NO_WATER && stockOf(v, Good.MEAL) < RAW_MEALS
                    && spend(v, Good.GRAIN, 1)) {
                store(v, Good.MEAL, MEALS_PER_GRAIN);
            }
        }
        growCrops(v, climate, rng);
        if ((seconds + v) % PLAN_SECONDS == 0) {
            planPlot(v);
        }
        planSite(v);
    }

    private void growCrops(int v, Climate climate, Rng rng) {
        for (int i = 0; i < MAX_PLOTS; i++) {
            int corner = plots[v * MAX_PLOTS + i];
            for (int t = 0; corner != Villages.NONE && t < PLOT_TILES; t++) {
                int tile = plotTile(corner, t);
                if (isFieldOf(v, tile) && grown[tile] > 0) {
                    grown[tile] = (byte) Math.min(RIPE, grown[tile] + climate.growthOf(tile, CROP_GROWTH, rng));
                }
            }
        }
    }

    /** O tile de número {@code index}, de 0 a 5, de uma lavoura. */
    public int plotTile(int corner, int index) {
        return corner + index % PLOT_WIDTH + index / PLOT_WIDTH * world.width();
    }

    public boolean isFieldOf(int v, int tile) {
        return place[tile] == Place.FIELD.ordinal() && owner[tile] == v;
    }

    /** Escolhe a próxima obra, se há material: o moinho cedo, e a casa mais simples primeiro. */
    private void planSite(int v) {
        if (site[v] != Villages.NONE) {
            if (isWorkshop(site[v]) || villages.villageAt(site[v]) == v) {
                return;
            }
            site[v] = Villages.NONE; // a casa caiu com a obra
        }
        if (mill[v] == Villages.NONE && plots[v * MAX_PLOTS] != Villages.NONE && villages.stageOf(v) > 0) {
            if (stockOf(v, Good.WOOD) >= MILL_WOOD + NIGHT_WOOD) {
                // Com um rio que dê conta por perto, o moinho é de roda; sem ele, de vento.
                int spot = spotNear(v, plots[v * MAX_PLOTS], 1, true);
                Place what = spot == Villages.NONE ? Place.MILL : Place.WATERMILL;
                if (spot == Villages.NONE) {
                    spot = spotNear(v, plots[v * MAX_PLOTS], 1, false);
                }
                if (spot != Villages.NONE) {
                    spend(v, Good.WOOD, MILL_WOOD);
                    mill[v] = put(spot, v, what);
                    begin(v, spot, MILL_LABOUR);
                }
                return;
            }
        }
        if (wantsForge(v) && stockOf(v, Good.WOOD) >= FORGE_WOOD + NIGHT_WOOD && stockOf(v, Good.STONE) >= FORGE_STONE) {
            int spot = spotNear(v, villages.centerOf(v), 2);
            if (spot != Villages.NONE) {
                spend(v, Good.WOOD, FORGE_WOOD);
                spend(v, Good.STONE, FORGE_STONE);
                forge[v] = put(spot, v, Place.FORGE);
                begin(v, spot, FORGE_LABOUR);
                return;
            }
        }
        int house = villages.lowestHouse(v, Villages.BIG_HOUSE);
        if (house == Villages.NONE) {
            return;
        }
        boolean tent = villages.levelOf(house) == Villages.TENT;
        int part = villages.standsOnRuins(house) ? 2 : 1;
        // Só chifrudo e toupeiro usam pedra na casa grande; os outros, madeira.
        boolean tall = !tent && !buildsInStone(v);
        Good what = tent || tall ? Good.WOOD : Good.STONE;
        int cost = (tent ? HOUSE_WOOD : tall ? TALL_HOUSE_WOOD : HOUSE_STONE) / part;
        if (stockOf(v, what) >= cost + (what == Good.WOOD ? NIGHT_WOOD : 0) && spend(v, what, cost)) {
            begin(v, house, HOUSE_LABOUR / part);
        }
    }

    /** Quanto do depósito já está de pé, de 0 a 1: menos de 1 só enquanto ele é a obra da vila. */
    public float depotRaised(int village) {
        return depot[village] == Villages.NONE || site[village] != depot[village] ? 1f
                : Math.max(0f, Math.min(1f, 1f - siteLabour[village] / DEPOT_LABOUR));
    }

    private void begin(int v, int tile, float labour) {
        site[v] = tile;
        siteLabour[v] = labour;
    }

    private void planPlot(int v) {
        for (int i = 0; i < MAX_PLOTS; i++) {
            if (!hasField(v, plots[v * MAX_PLOTS + i])) {
                plots[v * MAX_PLOTS + i] = Villages.NONE;
            }
        }
        int wanted = villages.housesOf(v) < FIRST_PLOT_HOUSES ? 0
                : Math.min(MAX_PLOTS, 1 + (villages.housesOf(v) - FIRST_PLOT_HOUSES) / HOUSES_PER_PLOT);
        for (int i = 0; i < wanted; i++) {
            if (plots[v * MAX_PLOTS + i] != Villages.NONE) {
                continue;
            }
            int corner = plotNear(v);
            plots[v * MAX_PLOTS + i] = corner;
            for (int t = 0; corner != Villages.NONE && t < PLOT_TILES; t++) {
                put(plotTile(corner, t), v, Place.FIELD);
            }
            return;
        }
    }

    /** Sobrou algum tile da lavoura deste canto? O jogador pode ter levado todos. */
    private boolean hasField(int v, int corner) {
        for (int t = 0; corner != Villages.NONE && t < PLOT_TILES; t++) {
            if (isFieldOf(v, plotTile(corner, t))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Um lugar livre no anel mais perto de {@code from}, de preferência para
     * baixo, onde a casa não o tapa.
     *
     * @param nearest o anel em que começa a procurar; 0 procura uma lavoura inteira
     */
    /** A lavoura começa fora do miolo da vila; se em volta não há terra boa, chega mais perto. */
    private static final int FIELD_FROM = 6;
    private static final int FIELD_CLOSE = 3;

    private int plotNear(int v) {
        int spot = spotNear(v, villages.centerOf(v), -FIELD_FROM, false);
        return spot != Villages.NONE ? spot : spotNear(v, villages.centerOf(v), -FIELD_CLOSE, false);
    }

    private int spotNear(int v, int from, int nearest) {
        return spotNear(v, from, nearest, false);
    }

    /** Onde a fogueira fica à vista: perto da casa principal, sem casa logo à frente. */
    private int openSpot(int v) {
        int centerX = villages.centerOf(v) % world.width();
        int centerY = villages.centerOf(v) / world.width();
        for (int dy = 2; dy <= 4; dy++) {
            for (int side = 0; side < 7; side++) {
                int x = centerX + ((side & 1) == 0 ? side / 2 : -(side + 1) / 2);
                int y = centerY + dy;
                if (!fits(v, x, y, true)) {
                    continue;
                }
                boolean open = true;
                for (int row = y + 1; row <= Math.min(world.height() - 1, y + FIRE_ROOM) && open; row++) {
                    for (int column = Math.max(0, x - SIDE_ROOM); column <= Math.min(world.width() - 1, x + SIDE_ROOM); column++) {
                        open &= villages.villageAt(world.index(column, row)) == Villages.NONE;
                    }
                }
                if (open) {
                    return world.index(x, y);
                }
            }
        }
        return Villages.NONE;
    }

    /**
     * @param nearest a que distância começa a procura; negativo, procura uma lavoura inteira
     * @param byWater só serve encostado num rio que gire uma roda
     */
    private int spotNear(int v, int from, int nearest, boolean byWater) {
        boolean plot = nearest < 0;
        int centerX = from % world.width();
        int centerY = from / world.width();
        for (int r = Math.abs(nearest); r <= PLACE_REACH; r++) {
            int best = Villages.NONE;
            int bestRoll = 0;
            for (int dy = -r; dy <= r; dy++) {
                int stride = Math.abs(dy) == r ? 1 : 2 * r;
                for (int dx = -r; dx <= r; dx += stride) {
                    int x = centerX + dx;
                    int y = centerY + dy;
                    if (!(plot ? plotFits(v, x, y) : fits(v, x, y, true))
                            || byWater && waters.flowBeside(world.index(x, y)) < Waters.WHEEL) {
                        continue;
                    }
                    int roll = (Villages.scramble(villages.nameSeedOf(v), world.index(x, y)) >>> 2)
                            + (dy > 0 ? 1 << 29 : 0);
                    if (best == Villages.NONE || roll > bestRoll) {
                        best = world.index(x, y);
                        bestRoll = roll;
                    }
                }
            }
            if (best != Villages.NONE) {
                return best;
            }
        }
        return Villages.NONE;
    }

    private boolean plotFits(int v, int left, int top) {
        for (int y = top; y < top + PLOT_HEIGHT; y++) {
            for (int x = left; x < left + PLOT_WIDTH; x++) {
                if (!fits(v, x, y, false) || world.tileAtUnsafe(x, y).fertility() < FERTILE) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Terra firme do reino, sem casa encostada e sem outra obra por perto. */
    private boolean fits(int v, int x, int y, boolean apart) {
        if (!world.inBounds(x, y) || !world.tileAtUnsafe(x, y).isFirm()
                || territory.ownerAt(x, y) != villages.factionOf(v)) {
            return false;
        }
        int side = apart ? SIDE_ROOM : 1;
        for (int dx = -side; dx <= side; dx++) {
            if (world.inBounds(x + dx, y) && villages.ruins().levelAt(world.index(x + dx, y)) != 0) {
                return false; // ali vai voltar a casa que caiu
            }
        }
        if (apart && nearPit(x, y)) {
            return false;
        }
        for (int row = Math.max(0, y - 1); row <= Math.min(world.height() - 1, y + (apart ? FRONT_ROOM : 1)); row++) {
            for (int column = Math.max(0, x - side); column <= Math.min(world.width() - 1, x + side); column++) {
                int tile = world.index(column, row);
                if (villages.villageAt(tile) != Villages.NONE
                        || place[tile] != 0 && (apart || place[tile] != Place.FIELD.ordinal())) {
                    return false;
                }
            }
        }
        return place[world.index(x, y)] == 0;
    }

    /** Encostado numa cratera ninguém constrói. */
    private boolean nearPit(int x, int y) {
        for (int row = Math.max(0, y - 2); row <= Math.min(world.height() - 1, y + 2); row++) {
            for (int column = Math.max(0, x - 2); column <= Math.min(world.width() - 1, x + 2); column++) {
                if (world.tileAtUnsafe(column, row) == TileType.ROCK
                        && world.rawElevation()[world.index(column, row)] == Forces.PIT_HEIGHT) {
                    return true;
                }
            }
        }
        return false;
    }

    /** O moinho tapa quem está atrás dele. */
    boolean isTall(int tile) {
        return place[tile] == Place.MILL.ordinal() || place[tile] == Place.WATERMILL.ordinal();
    }

    /** Aqui já houve casa: ela volta, a não ser que uma obra tenha tomado o próprio chão dela. */
    boolean tookThePlace(int x, int y) {
        for (int column = Math.max(0, x - 1); column <= Math.min(world.width() - 1, x + 1); column++) {
            int what = place[world.index(column, y)];
            if (what != 0 && (column == x || what != Place.FIELD.ordinal())) {
                return true;
            }
        }
        return false;
    }

    /** Uma casa aqui encostaria numa obra, ou a taparia. */
    boolean crowds(int x, int y) {
        for (int row = Math.max(0, y - FIRE_ROOM); row <= Math.min(world.height() - 1, y + 1); row++) {
            for (int column = Math.max(0, x - SIDE_ROOM); column <= Math.min(world.width() - 1, x + SIDE_ROOM); column++) {
                int what = place[world.index(column, row)];
                if (row < y - FRONT_ROOM && what != Place.FIRE.ordinal()) {
                    continue;
                }
                if (what != 0 && (what != Place.FIELD.ordinal() || Math.abs(column - x) <= 1 && row >= y - 1)) {
                    return true;
                }
            }
        }
        return false;
    }

    private int put(int tile, int v, Place what) {
        if (tile != Villages.NONE) {
            place[tile] = (byte) what.ordinal();
            owner[tile] = (byte) v;
            grown[tile] = 0;
            version++;
        }
        return tile;
    }

    private void take(int tile) {
        place[tile] = 0;
        grown[tile] = 0;
        version++;
    }

    /** A vila acabou: o que era dela volta a ser mato. */
    private void abandon(int v) {
        for (int tile = 0; tile < place.length; tile++) {
            if (place[tile] != 0 && owner[tile] == v) {
                take(tile);
            }
        }
        forget(v);
    }

    private void forget(int v) {
        known[v] = false;
        name[v] = 0;
        fire[v] = Villages.NONE;
        depot[v] = Villages.NONE;
        mill[v] = Villages.NONE;
        forge[v] = Villages.NONE;
        site[v] = Villages.NONE;
        siteLabour[v] = 0f;
        Arrays.fill(plots, v * MAX_PLOTS, (v + 1) * MAX_PLOTS, Villages.NONE);
        Arrays.fill(stock, v * Good.VALUES.length, (v + 1) * Good.VALUES.length, 0);
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(seconds);
        out.write(place);
        out.write(owner);
        out.write(grown);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            out.writeBoolean(known[v]);
            if (!known[v]) {
                continue;
            }
            out.writeInt(name[v]);
            out.writeInt(fire[v]);
            out.writeInt(depot[v]);
            out.writeInt(mill[v]);
            out.writeInt(forge[v]);
            out.writeInt(site[v]);
            out.writeFloat(siteLabour[v]);
            for (int i = 0; i < MAX_PLOTS; i++) {
                out.writeInt(plots[v * MAX_PLOTS + i]);
            }
            for (int g = 1; g < Good.VALUES.length; g++) {
                out.writeByte(stock[v * Good.VALUES.length + g]);
            }
        }
    }

    /** @param saveVersion a do save: antes da 15 não havia forja, minério nem ferro */
    public void readFrom(DataInput in, int saveVersion) throws IOException {
        int goods = saveVersion >= 18 ? Good.VALUES.length
                : saveVersion >= 15 ? Good.FLINT.ordinal() : Good.ORE.ordinal();
        version++;
        seconds = in.readInt();
        in.readFully(place);
        in.readFully(owner);
        in.readFully(grown);
        for (int tile = 0; tile < place.length; tile++) {
            require(place[tile] >= 0 && place[tile] < Place.VALUES.length && grown[tile] >= 0 && grown[tile] <= RIPE
                    && owner[tile] >= 0 && owner[tile] < Villages.CAPACITY);
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            known[v] = in.readBoolean();
            if (!known[v]) {
                continue;
            }
            name[v] = in.readInt();
            fire[v] = readTile(in);
            depot[v] = readTile(in);
            mill[v] = readTile(in);
            forge[v] = saveVersion >= 15 ? readTile(in) : Villages.NONE;
            site[v] = readTile(in);
            siteLabour[v] = in.readFloat();
            for (int i = 0; i < MAX_PLOTS; i++) {
                int corner = readTile(in);
                require(corner == Villages.NONE || corner % world.width() + PLOT_WIDTH <= world.width()
                        && corner / world.width() + PLOT_HEIGHT <= world.height());
                plots[v * MAX_PLOTS + i] = corner;
            }
            for (int g = 1; g < Good.VALUES.length; g++) {
                int amount = g < goods ? in.readByte() : 0;
                require(amount >= 0 && amount <= ROOM[g]);
                stock[v * Good.VALUES.length + g] = amount;
            }
        }
    }

    private int readTile(DataInput in) throws IOException {
        int tile = in.readInt();
        require(tile >= Villages.NONE && tile < place.length);
        return tile;
    }

    private static void require(boolean condition) throws IOException {
        if (!condition) {
            throw new IOException("obra impossível no save");
        }
    }
}
