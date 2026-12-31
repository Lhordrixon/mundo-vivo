package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;

/**
 * Conta o que há no mundo, para a placa e para a página de números. Só lê:
 * nada aqui muda a simulação.
 */
public final class WorldNumbers {

    /**
     * Quantos segundos de mundo valem um ano. Com dois, quem morre de velho
     * passa dos oitenta, e se é adulto aos onze.
     */
    static final float YEAR_SECONDS = 2f;

    private final Simulation simulation;

    /** Quanta gente de cada povo, na ordem de {@link Species#PEOPLE}. */
    final int[] heads = new int[Species.PEOPLE.length];
    int kingdoms;
    int villages;
    int tents;
    int woodHouses;
    int stoneHouses;
    int mills;
    int fields;
    int trees;

    /** Tiles de terra, e quantos deles estão com neve ou debaixo de chuva. */
    int land;
    int snowy;
    int rainy;
    int tallHouses;
    int forges;
    int adults;
    int ironBearers;

    private static final int IRON_AGE = 3;

    WorldNumbers(Simulation simulation) {
        this.simulation = simulation;
        count();
    }

    /** O nome do mundo sai da semente: o mesmo mundo tem sempre o mesmo. */
    public static String worldName(long seed) {
        return "Mundo de " + FactionRegistry.villageName(Villages.scramble((int) (seed ^ seed >>> 32), 0));
    }

    public static int year(float seconds) {
        return (int) (seconds / YEAR_SECONDS);
    }

    int year() {
        return year(simulation.elapsedSeconds());
    }

    int people() {
        return simulation.population();
    }

    /** Refaz a conta. Percorre o mapa: uma vez por segundo basta. */
    void count() {
        java.util.Arrays.fill(heads, 0);
        adults = 0;
        ironBearers = 0;
        for (int i = 0, n = simulation.population(); i < n; i++) {
            Creature c = simulation.creatures().activeAt(i);
            adults += c.isAdult(simulation.config()) ? 1 : 0;
            ironBearers += c.hasIron() ? 1 : 0;
            heads[c.species.people]++;
        }
        kingdoms = 0;
        for (int f = 0; f < simulation.factions().factionCount(); f++) {
            kingdoms += simulation.factions().isExtinct(f) ? 0 : 1;
        }
        Villages places = simulation.villages();
        villages = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            villages += places.exists(v) ? 1 : 0;
        }
        tents = 0;
        woodHouses = 0;
        stoneHouses = 0;
        tallHouses = 0;
        forges = 0;
        mills = 0;
        fields = 0;
        trees = 0;
        land = 0;
        snowy = 0;
        rainy = 0;
        Climate climate = simulation.climate();
        int width = simulation.world().width();
        for (int tile = 0, n = simulation.world().tileCount(); tile < n; tile++) {
            if (places.villageAt(tile) != Villages.NONE) {
                switch (places.levelOf(tile)) {
                    case Villages.TENT:       tents++; break;
                    case Villages.WOOD_HOUSE: woodHouses++; break;
                    default:
                        stoneHouses += places.isStone(tile) ? 1 : 0;
                        tallHouses += places.isStone(tile) ? 0 : 1;
                        break;
                }
            }
            Works.Place place = simulation.works().placeAt(tile);
            mills += (place == Works.Place.MILL || place == Works.Place.WATERMILL) && simulation.works().villageOfSite(tile) == Villages.NONE ? 1 : 0;
            forges += place == Works.Place.FORGE && simulation.works().villageOfSite(tile) == Villages.NONE ? 1 : 0;
            fields += place == Works.Place.FIELD ? 1 : 0;
            if (simulation.world().tileAtUnsafe(tile % width, tile / width).isLand()) {
                land++;
                snowy += climate.snowAt(tile) >= 25 ? 1 : 0;
                rainy += climate.isUnderCloud(tile % width, tile / width)
                        && !climate.snowsAt(tile % width, tile / width) ? 1 : 0;
            }
            trees += simulation.flora().kindAt(tile) == FloraMap.Kind.TREE ? 1 : 0;
        }
    }

    /**
     * A era sai do que está de pé, e não do relógio: vale o ferro, se
     * um adulto em cada três o leva; senão, o material de pelo menos metade
     * das casas. Se um incêndio ou uma guerra levam as de pedra,
     * o mundo volta atrás.
     */
    String era() {
        int houses = tents + woodHouses + stoneHouses + tallHouses;
        if (people() == 0) {
            return "Mundo sem gente";
        }
        if (houses == 0) {
            return "Era dos Andarilhos";
        }
        return IRON_AGE * ironBearers >= adults && ironBearers > 0 ? "Era do Ferro"
                : 2 * stoneHouses >= houses ? "Era da Pedra"
                : 2 * tallHouses >= houses ? "Era das Casas Altas"
                : 2 * tents <= houses ? "Era da Madeira" : "Era das Tendas";
    }
}
