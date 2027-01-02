package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureGrid;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.creature.Tool;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.ecology.FoodMap;
import com.emannuel.mundovivo.sim.ecology.TrailMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Crowns;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.genetics.Inheritance;
import com.emannuel.mundovivo.sim.genetics.Genome;
import com.emannuel.mundovivo.sim.genetics.Phenotype;
import com.emannuel.mundovivo.sim.faction.Territory;
import com.emannuel.mundovivo.sim.faction.Politics;
import com.emannuel.mundovivo.sim.faction.Relations;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * O mundo vivo: terreno, comida e criaturas avançando no tempo.
 *
 * <p>Esta classe é o coração do jogo e não conhece libGDX. Ela pode ser
 * rodada por mil passos dentro de um teste, sem tela, sem emulador e sem
 * placa de vídeo — que é como o comportamento das criaturas foi calibrado.
 *
 * <p><b>Determinismo.</b> Todo sorteio passa por um único {@link Rng}
 * semeado a partir da semente do mundo, e a ordem de percurso das criaturas
 * é fixa. Mesma semente e mesma sequência de {@code dt} produzem
 * exatamente a mesma história. Sem isso, um bug de população só reproduz
 * por sorte.
 *
 * <p><b>Tempo.</b> Tudo é medido em segundos, nunca em quadros. A
 * simulação precisa se comportar igual a 30 e a 60 quadros por segundo.
 */
public final class Simulation {

    /**
     * Teto para o passo de tempo.
     *
     * <p>Quando o app volta do segundo plano, o {@code dt} do primeiro
     * quadro pode ser de vários segundos. Sem o teto, toda criatura
     * teleporta, morre de fome de uma vez e o mundo esvazia entre dois
     * quadros. Melhor a simulação andar em câmera lenta por um instante do
     * que dar um salto.
     */
    public static final float MAX_STEP_SECONDS = 0.1f;

    /**
     * Intervalo entre atualizações das vilas e do território.
     *
     * <p>Uma casa não sobe em 16 ms, e a atualização percorre o mapa
     * inteiro. {@link Villages} conta o tempo nestas batidas de um segundo.
     */
    public static final float TERRITORY_RECOMPUTE_INTERVAL_SECONDS = 1f;

    /** Até aqui da vila a pessoa se sente em casa e passeia à vontade. */
    private static final int HOME_TILES = 12;

    /** Mais longe que isso, a chance de o próximo passeio ser rumo a ela. */
    private static final float HOMESICKNESS = 0.5f;
    private static final int HOMEWARD_TILES = 5;

    /** De até onde a gente volta para defender a vila. */
    private static final int DEFENSE_TILES = 24;

    /** Até onde corre quem larga a vila que está caindo: fora do alcance do cerco. */
    private static final float EXILE_TILES = 11f;

    /** Na marcha se aguenta mais fome, e de até onde se parte para cima. */
    private static final float SOLDIER_HUNGER = 0.7f;
    private static final float CHARGE_TILES = 5f;
    /** Quanto mais depressa se corre na carga, e abaixo de quanta vida o soldado larga a luta. */
    static final float CHARGE_PACE = 1.6f;
    public static final float WOUNDED_HEALTH = 0.3f;
    private long woundedBack;

    /** Quem foge da água ou da montanha vai a esta fração da velocidade. */
    private static final float ESCAPE_SPEED = 0.6f;

    /** Quem foge do fogo corre. */
    private static final float PANIC_SPEED = 1.3f;

    /** Carga pesa, e caminho batido ajuda. */
    private static final float LOADED_SPEED = 0.8f;
    private static final float TRAIL_SPEED = 1.2f;
    private static final float ROAD_SPEED = 1.35f;

    /** A vau e na neve funda se anda devagar; com caminho batido no rio, há uma ponte. */
    static final float RIVER_SPEED = 0.45f;
    static final float SNOW_SPEED = 0.8f;

    /** Dormindo, a fome demora mais e a ferida sara mais. */
    private static final float SLEEPING_HUNGER = 0.3f;
    private static final float SLEEPING_HEALING = 1.5f;

    /** De noite, quem está mais longe da vila que isto ainda volta antes de dormir. */
    private static final int BED_TILES = 9;

    /** O desvio que se aceita para pegar um caminho: 40 graus, e só longe do destino. */
    private static final float TURN_COS = 0.766f;
    private static final float TURN_SIN = 0.643f;
    private static final float TRAIL_FROM_TILES = 2.5f;
    private static final int TRAIL_PULL = 3;

    /** À toa em casa, às vezes a pessoa vai para perto do fogo, e lá se cura melhor. */
    private static final float FIRESIDE = 0.2f;
    private static final float GOES_HOME = 0.15f;
    private static final int WELL_FED = 15;
    private static final int FIRE_TILES = 3;
    private static final float FIRE_HEALING = 2.5f;

    /** De até onde vale sair do caminho para colher fruta. */
    private static final int BERRY_TILES = 4;

    /** Até onde quem está ilhado procura terra firme. */
    private static final int ESCAPE_RADIUS_TILES = 16;

    private final World world;
    private final FoodMap foodMap;
    private final FloraMap flora;
    private final Wildlife wildlife;
    private final Monsters monsters;
    private final Spells spells;
    private final Customs customs;
    private final Boats boats;
    private final Summons summons;
    private final TrailMap trails;
    private final Works works;
    private final Labour labour;
    private final Fire fire;
    private final Climate climate;
    private final Waters waters;
    private final Crafts crafts;
    private final Tales tales;
    private final Journeys journeys;
    private final Forces forces;
    private final Arrows arrows;
    private final Laws laws = new Laws();
    /** As duas leis que o passo de cada um consulta. */
    private boolean hungerOn = true;
    private boolean ageingOn = true;
    private final CreaturePool pool;
    private final CreatureConfig config;
    private final Rng rng;
    private final FactionRegistry factions = new FactionRegistry();
    private final Chronicle chronicle = new Chronicle();
    private final Territory territory;
    /** Só vale durante o passo: cada um começa refazendo-a. */
    private final CreatureGrid grid;
    private final Relations relations = new Relations();
    private final Villages villages;
    private final Crowns crowns;
    private final Wars wars;
    private final Politics politics;

    private float elapsedSeconds;
    private float awayX;
    private float awayY;
    private float timeSinceTerritoryRecompute;

    /** A versão das vilas para a qual os quintais foram limpos. */
    private int yardsVersion = -1;

    private long births;
    /**
     * Candidatos sorteados por centro de facção. Mais candidatos espalham
     * melhor e custam mais sorteios; uma dúzia já separa bem sem pesar no
     * povoamento, que roda uma vez por mundo.
     */
    private static final int CENTRE_CANDIDATES = 12;

    /** Tentativas de achar terra firme para um candidato antes de desistir dele. */
    private static final int CENTRE_PLACEMENT_ATTEMPTS = 200;

    private long deathsByStarvation;
    private long deathsByOldAge;
    private long deathsByExternalDamage;
    private long deathsByCombat;
    private long deathsByWolf;
    private long deathsByFire;

    /** Quanto o ferro pesa num golpe, e quanto do golpe ainda passa por ele. */
    private static final float IRON_FORCE = 1.35f;
    private static final float IRON_ARMOR = 0.75f;

    /** Quem atirou a flecha que está ferindo alguém agora. */
    private long archer;
    private int archerFaction;

    /**
     * Rascunho de genoma, usado entre montar a herança e entregá-la ao
     * recém-nascido.
     *
     * <p>Um array só, para a simulação inteira, alocado aqui e nunca mais.
     * Um genoma novo por nascimento seria lixo a cada parto, e nascimento
     * é coisa de laço quente.
     */
    private final int[] genomaDeNascimento = new int[Genome.BLOCKS];

    public Simulation(World world, CreatureConfig config) {
        config.validate();

        this.world = world;
        this.config = config;
        this.foodMap = new FoodMap(world);
        this.pool = new CreaturePool(config.maxCreatures);
        this.territory = new Territory(world, chronicle);
        this.grid = new CreatureGrid(world.width(), world.height(), config.maxCreatures);
        this.villages = new Villages(world, chronicle, relations);
        this.crowns = new Crowns(villages, factions, chronicle);
        this.wars = new Wars(world, chronicle, relations, villages, factions, territory, crowns);
        this.politics = new Politics(villages, wars, relations, factions, chronicle, crowns);
        this.works = new Works(world, villages, territory);
        this.trails = new TrailMap(world);
        // Semente derivada da do mundo: dois mundos iguais geram a mesma
        // história, e mundos diferentes não compartilham a sequência.
        this.rng = new Rng(world.seed() ^ 0x5EED_1EAFL);

        spawnInitialPopulation();
        relations.peoples().update(pool, factions.factionCount());
        for (int f = 0; f < factions.factionCount(); f++) {
            chronicle.write(Chronicle.Kind.KINGDOM_FOUNDED, Chronicle.Cause.WORLD_BEGAN, f, capitalTile(f));
        }
        // Cada reino começa com uma vila, e a terra em volta dela já é dele.
        villages.foundCapitals(pool, factions.factionCount(), elapsedSeconds);
        territory.update(villages);
        this.flora = new FloraMap(world);
        this.wildlife = new Wildlife(this, new CreaturePool(Math.max(1, config.maxAnimals)));
        this.crafts = new Crafts(this);
        this.labour = new Labour(this);
        this.fire = new Fire(this);
        this.climate = new Climate(world, foodMap);
        climate.begin(elapsedSeconds);
        this.forces = new Forces(this);
        this.villages.waitWhere(tile -> forces.isEmber(tile % world.width() + 0.5f, tile / world.width() + 0.5f));
        this.monsters = new Monsters(this);
        this.spells = new Spells(this);
        this.summons = new Summons(this);
        this.customs = new Customs(this);
        this.boats = new Boats(this);
        this.waters = new Waters(this);
        waters.begin();
        this.tales = new Tales(this);
        this.journeys = new Journeys(this);
        climate.follow(waters);
        works.follow(waters);
        this.arrows = new Arrows(this);
        world.rememberGround();
        bringNature();
    }

    /**
     * Mata e bichos de um mundo que ainda não os tem: o novo, e o salvo antes
     * de eles existirem. Com um sorteador só para isto, a história da gente
     * de um mundo salvo não muda por eles chegarem.
     */
    private void bringNature() {
        Rng nature = new Rng(world.seed() ^ 0xB105_F0E5L);
        flora.populate(nature);
        clearYards();
        if (config.maxAnimals > 0) {
            wildlife.populate(nature);
        }
    }

    public World world() {
        return world;
    }

    public FoodMap foodMap() {
        return foodMap;
    }

    /** Árvores, arbustos, pedras e minério. */
    public FloraMap flora() {
        return flora;
    }

    /** Os bichos. A gente está em {@link #creatures()}. */
    /** Os monstros e as lendárias. */
    public Monsters monsters() {
        return monsters;
    }

    /** As bênçãos, as maldições e as misturas. */
    public Spells spells() {
        return spells;
    }

    /** Quantos soldados feridos já largaram uma batalha para sarar em casa. */
    public long woundedBack() {
        return woundedBack;
    }

    /** A festa, o enterro, a muralha, a ponte e a praça de cada vila. */
    public Customs customs() {
        return customs;
    }

    /** Os barcos, os cais e os faróis. */
    public Boats boats() {
        return boats;
    }

    /** Os seres que o jogador chama para trabalhar por ele. */
    public Summons summons() {
        return summons;
    }

    CreatureGrid grid() {
        return grid;
    }

    public Wildlife wildlife() {
        return wildlife;
    }

    public CreaturePool creatures() {
        return pool;
    }

    public CreatureConfig config() {
        return config;
    }

    public FactionRegistry factions() {
        return factions;
    }

    public Territory territory() {
        return territory;
    }

    public Villages villages() {
        return villages;
    }

    /** O que as vilas têm além de casas, e o que guardam. */
    public Works works() {
        return works;
    }

    /** Quem está fazendo o quê. */
    public Labour labour() {
        return labour;
    }

    /** O que está pegando fogo, e a cinza do que já queimou. */
    public Fire fire() {
        return fire;
    }

    /** Dia e noite, estações, chuva e neve. */
    public Waters waters() {
        return waters;
    }

    /** O que as vilas sabem do rio, e a marca da cheia nas casas. */
    public Tales tales() {
        return tales;
    }

    /** Quem faz as ferramentas de cada vila, e quem aprende. */
    public Crafts crafts() {
        return crafts;
    }

    /** Quem vai de uma vila a outra. */
    public Journeys journeys() {
        return journeys;
    }

    public Climate climate() {
        return climate;
    }

    /** Meteoro, tornado, terremoto, vulcão, lava e chuva de cura. */
    public Forces forces() {
        return forces;
    }

    /** As flechas que estão no ar. */
    public Arrows arrows() {
        return arrows;
    }

    /** O que vale neste mundo. Quem muda é {@link PlayerPowers#changeLaw}. */
    public Laws laws() {
        return laws;
    }

    /** Os caminhos que surgem de tanto passarem. */
    public TrailMap trails() {
        return trails;
    }

    public Wars wars() {
        return wars;
    }

    /** Quem reina em cada reino. */
    public Crowns crowns() {
        return crowns;
    }

    /** A lealdade das vilas. */
    public Politics politics() {
        return politics;
    }

    public Relations relations() {
        return relations;
    }

    /** O registro do que houve no mundo. Só para ler: nada aqui decide por ele. */
    public Chronicle chronicle() {
        return chronicle;
    }

    public float elapsedSeconds() {
        return elapsedSeconds;
    }

    public int population() {
        return pool.activeCount();
    }

    public long births() {
        return births;
    }

    public long deathsByStarvation() {
        return deathsByStarvation;
    }

    public long deathsByOldAge() {
        return deathsByOldAge;
    }

    /**
     * Mortes por dano que não veio da fome — hoje só terreno perigoso;
     * amanhã, combate e desastre, sem precisar de contador novo.
     */
    public long deathsByExternalDamage() {
        return deathsByExternalDamage;
    }

    /**
     * Mortes em combate corpo a corpo.
     *
     * <p>Contada à parte de {@link #deathsByExternalDamage} de propósito:
     * aquela conta o que o mundo e o jogador fazem à criatura, esta conta o
     * que as criaturas fazem umas às outras. Somá-las apagaria justamente a
     * distinção que a causa do dano existe para preservar.
     */
    public long deathsByCombat() {
        return deathsByCombat;
    }

    /** Gente morta por lobo. */
    public long deathsByWolf() {
        return deathsByWolf;
    }

    /** Gente morta queimada. */
    public long deathsByFire() {
        return deathsByFire;
    }

    /** Toda morte de gente, por qualquer causa. */
    public long deaths() {
        return deathsByStarvation + deathsByOldAge + deathsByExternalDamage + deathsByCombat
                + deathsByWolf + deathsByFire;
    }

    // ------------------------------------------------------------------ passo

    /**
     * Avança a simulação.
     *
     * @param deltaSeconds tempo decorrido; valores acima de
     *                     {@link #MAX_STEP_SECONDS} são cortados
     */
    public void step(float deltaSeconds) {
        if (deltaSeconds <= 0f) {
            return;
        }
        float dt = Math.min(deltaSeconds, MAX_STEP_SECONDS);
        clearYards(); // o jogador pode ter derrubado algo em pausa
        elapsedSeconds += dt;
        chronicle.setTime(elapsedSeconds);
        relations.setTime(elapsedSeconds);
        crowns.setTime(elapsedSeconds);
        wars.setTime(elapsedSeconds);
        politics.setTime(elapsedSeconds);
        climate.setTime(elapsedSeconds);

        foodMap.regrow(dt * laws.growthPace());

        grid.rebuild(pool);

        // De trás para frente: mortes removem por troca com o último e
        // nascimentos entram no fim. Nesse sentido, nenhum dos dois casos
        // faz uma criatura ser pulada ou processada duas vezes.
        fire.findHomes();
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            stepCreature(pool.activeAt(i), dt);
        }
        arrows.step(dt);
        wildlife.step(dt);
        monsters.step(dt);
        forces.step(dt);
        spells.step(dt);
        summons.step(dt);
        customs.step(dt);
        boats.step(dt);

        timeSinceTerritoryRecompute += dt;
        if (timeSinceTerritoryRecompute >= TERRITORY_RECOMPUTE_INTERVAL_SECONDS) {
            climate.update(fire, forces);
            forces.update();
            // Antes das vilas: a que perde a última casa no fogo some já nesta volta.
            fire.update();
            relations.peoples().update(pool, factions.factionCount());
            for (int i = 0; i < pool.activeCount(); i++) {
                int site = raises(pool.activeAt(i));
                if (site >= 0) {
                    villages.lendHand(site);
                }
            }
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (villages.exists(v) && forces.grieves(villages.centerOf(v))) {
                    villages.grieve(v);
                }
                for (int k = 0; k < Villages.SITES && villages.exists(v); k++) {
                    int site = villages.siteOf(v, k);
                    if (site != Villages.NONE && fire.isBeside(site)) {
                        villages.holdBack(site);
                    }
                }
            }
            villages.update(pool, config, territory, elapsedSeconds);
            territory.update(villages);
            waters.update();
            works.update(climate, rng);
            crafts.update();
            tales.update();
            crowns.update(pool, config);
            wars.update(pool, config, works);
            politics.update(pool, rng);
            journeys.update();
            chronicle.closeWars(factions);
            clearYards();
            villages.ruins().update(flora, villages);
            growFlora();
            trails.update();
            // Subtrai em vez de zerar: um dt levemente maior que o
            // intervalo não faz o próximo recálculo esperar um intervalo
            // inteiro de novo, só o que sobrou.
            timeSinceTerritoryRecompute -= TERRITORY_RECOMPUTE_INTERVAL_SECONDS;
        }
        clearYards(); // e a gente, ter erguido
    }

    /** Uma volta da mata por segundo no ritmo normal; na metade dele, uma a cada dois. */
    private void growFlora() {
        float pace = laws.growthPace();
        int rounds = pace >= 1f ? (int) pace : pace > 0f && (int) elapsedSeconds % 2 == 0 ? 1 : 0;
        for (int i = 0; i < rounds; i++) {
            flora.update(rng, climate);
        }
    }

    /** Leva as leis a quem as consulta por conta própria. */
    private void applyLaws() {
        hungerOn = laws.isOn(Laws.Law.HUNGER);
        ageingOn = laws.isOn(Laws.Law.AGEING);
        relations.allowWar(laws.isOn(Laws.Law.WAR));
        relations.allowWariness(laws.isOn(Laws.Law.WARINESS));
        villages.allowExpansion(laws.isOn(Laws.Law.EXPANSION));
        politics.allow(laws.isOn(Laws.Law.REVOLT), laws.isOn(Laws.Law.ALLIANCE));
    }

    void setLaw(Laws.Law law, int level) {
        laws.set(law, level);
        applyLaws();
        chronicle.lawChanged(law.ordinal(), level);
        if (law == Laws.Law.WAR && level == 0) {
            wars.standDown();
        }
    }

    /** Criança cresce mesmo com a velhice desligada; o adulto para na idade que tem. */
    boolean grows(Creature c) {
        return ageingOn || c.age < config.adultAgeSeconds;
    }

    /**
     * Sem a lei, a fome que já havia passa. Se só parasse de subir, quem
     * nasceu com fome demais para ter filhos ficaria assim para sempre, e o
     * povo se acabaria.
     */
    float sated(float hunger, float dt) {
        return Math.max(0f, hunger - config.hungerPerSecond * dt);
    }

    boolean hungerOn() {
        return hungerOn;
    }

    /** Os quintais de um tile de casa: ele, os dos lados e dois à frente, que a tapariam. */
    private static final int YARD_SIDE = 1;
    private static final int YARD_FRONT = 2;

    /**
     * Refaz os quintais, se algo foi erguido ou caiu. Um mundo reaberto os
     * refaz ao abrir: por isso eles não podem ficar velhos em nenhum passo,
     * nem entre um poder e outro com o jogo em pausa.
     */
    void clearYards() {
        // Os dois contadores só sobem: a soma muda quando qualquer um muda.
        if (yardsVersion == villages.version() + works.version()) {
            return;
        }
        yardsVersion = villages.version() + works.version();
        flora.forgetYards();
        for (int tile = 0; tile < world.tileCount(); tile++) {
            Works.Place place = works.placeAt(tile);
            int village = place == Works.Place.NONE ? villages.villageAt(tile) : works.villageAt(tile);
            if (village == Villages.NONE) {
                continue;
            }
            boolean narrow = place == Works.Place.FIELD;
            int side = narrow ? 0 : YARD_SIDE;
            int front = narrow ? 1 : YARD_FRONT;
            int x = tile % world.width();
            int y = tile / world.width();
            for (int dy = 0; dy <= front; dy++) {
                for (int dx = -side; dx <= side; dx++) {
                    if (world.inBounds(x + dx, y + dy) && flora.addYard(world.index(x + dx, y + dy))) {
                        works.store(village, Works.Good.WOOD, 1);
                    }
                }
            }
        }
    }

    /** Quanto mais depressa saram os chapeludos, o passo de quem nada, e até onde se olha para dar lugar a um povo. */
    private static final float CAPPED_HEALING = 3f;
    private static final float SWIMMING_SPEED = 1.35f;
    private static final int PLACE_LOOK = 14;

    private void stepCreature(Creature c, float dt) {
        if (boats.carries(c)) {
            // A bordo o tempo passa sem nada acontecer: a travessia é curta.
            boats.hold(c);
            return;
        }
        if (grows(c)) {
            c.age += dt;
        }
        c.reproductionCooldown -= dt;
        // Traço, não constante: o metabolismo desta criatura veio do genoma
        // dela. Cai para config.hungerPerSecond quando o fenótipo ainda não
        // foi calculado, que é o caso de quem nasce por spawn direto nos
        // testes.
        boolean asleep = c.state == CreatureState.SLEEPING || spells.sleeps(c);
        if (hungerOn) {
            c.hunger += (c.metabolicRate > 0f ? c.metabolicRate : config.hungerPerSecond)
                    * c.species.appetite * (asleep ? SLEEPING_HUNGER : 1f) * dt;
        } else {
            c.hunger = sated(c.hunger, dt);
        }

        if (hungerOn && c.hunger >= 1f) {
            c.hunger = 1f;
            c.applyDamage(config.starvationDamagePerSecond * dt, Creature.CAUSE_STARVATION);
        } else if (c.hunger <= config.hungerFullThreshold && c.health < 1f && c.health > 0f) {
            c.health = Math.min(1f, c.health + config.healthRegenPerSecond
                    * (c.species == Species.CAPPED ? CAPPED_HEALING : 1f)
                    * (isByTheFire(c) ? FIRE_HEALING : asleep ? SLEEPING_HEALING : 1f) * dt);
        }

        // Dano do terreno. Depois da fome de propósito: quem está afundando
        // e faminto ao mesmo tempo morre creditado ao terreno, que é o golpe
        // mais forte e o mais recente. Em jogo normal isto nunca dispara —
        // o movimento recusa terreno não caminhável, então ninguém entra
        // andando no oceano profundo. Dispara quando o chão muda debaixo de
        // alguém, que é para onde os poderes de deus e os desastres vão.
        if (tileUnder(c).hazardous() && !(c.species == Species.FEATHERED && tileUnder(c).isWater())) {
            hurtByGround(c, tileUnder(c), dt);
        }

        // Combate corpo a corpo. Depois do terreno pela mesma razão que o
        // terreno vem depois da fome: quem morre com as duas coisas
        // acontecendo é creditado à mais recente.
        //
        // Cada criatura toma o dano no próprio passo, em vez de bater na
        // outra. Os dois jeitos dão a mesma troca simétrica, mas este não
        // mexe na vida de ninguém que o laço ainda vai visitar — a morte
        // continua sendo resolvida logo abaixo, para a criatura da vez,
        // pelo caminho que já existia.
        float blows = blowsAround(c);
        if (blows > 0f) {
            c.applyDamage(blows * config.combatDamagePerSecond * frailtyOf(c) * dt, Creature.CAUSE_COMBAT);
        }

        c.applyDamage(wildlife.bitesOn(c) * 0.5f * dt, wildlife.biterCause());
        fire.scorch(c, dt);
        if (monsters.freezes(c) || spells.sleeps(c)) {
            // Gelado no lugar, ou dormindo em pé: não foge, não trabalha, não luta.
            resolveDeathFromDamage(c);
            return;
        }

        if (resolveDeathFromDamage(c)) {
            return;
        }
        // Com um meteoro a cair ali, a velhice espera: quem morria dela naquela hora parecia morto pelo golpe.
        if (c.age >= (c.maxAgeSeconds > 0f ? c.maxAgeSeconds : config.maxAgeSeconds) && !forces.holdsTheOld(c)) {
            c.lastDamageCause = null; // a ferida de anos atrás não foi o que levou
            deathsByOldAge++;
            die(c, Chronicle.Cause.OLD_AGE);
            return;
        }

        if (!canStand(c.species, tileUnder(c))) {
            escape(c, dt);
            return;
        }
        if (isInDanger(c) || isLosingHome(c)) {
            c.work = Math.max(0f, c.work);
            flee(c, dt);
            return;
        }
        if (c.species.isArcher()) {
            shootIfAtWar(c, dt);
        }
        if (canHelp(c)) {
            int spot = fire.callFor(c);
            if (spot >= 0) {
                if (c.state != CreatureState.WANDERING) { // larga o serviço, o namoro ou a cama
                    c.state = CreatureState.WANDERING;
                    c.targetTile = -1;
                    c.targetMateSlot = -1;
                    c.work = 0f;
                }
                if (world.index(c.tileX(), c.tileY()) == spot) {
                    fire.douse(c, dt);
                } else {
                    c.work = 0f;
                    moveToTile(c, spot, dt * RUNS_TO_HELP);
                }
                return;
            }
        }
        if (comesToSee(c) && c.hunger < TOO_HUNGRY_TO_STARE) { // com fome, vai comer
            int rim = forces.rimFor(c);
            if (rim != -1 && !raisesRuin(c)) { // acabado o luto, a obra chama antes da curiosidade
                if (c.state == CreatureState.WANDERING) {
                    c.work = 0f; // a prosa acabou, e o balde vai para o chão: guardado, ele ficava virado na mão até o fim
                }
                if (c.state == CreatureState.SLEEPING) {
                    c.state = CreatureState.WANDERING; // com um estrondo desses ninguém dorme
                }
                if (rim >= 0) {
                    moveToTile(c, rim, dt * RUNS_TO_HELP);
                }
                return;
            }
        }

        switch (c.state) {
            case WANDERING:    stepWandering(c, dt); break;
            case SEEKING_FOOD: stepSeekingFood(c, dt); break;
            case EATING:       stepEating(c, dt); break;
            case SEEKING_MATE: stepSeekingMate(c, dt); break;
            case MARCHING:     stepMarching(c, dt); break;
            case WORKING:      labour.stepWorking(c, dt); break;
            case CARRYING:     labour.stepCarrying(c, dt); break;
            case TRAVELLING:   journeys.step(c, dt); break;
            case SLEEPING:     stepSleeping(c, blows > 0f); break;
            default: throw new IllegalStateException("estado desconhecido: " + c.state);
        }
    }

    /** Três em cada quatro largam o que faziam para ver a cratera. Quem carrega, luta ou viaja segue. */
    /** Casa do vizinho em chamas: metade dos adultos larga o que faz e vai jogar água. */
    private static final float TOO_HUNGRY_TO_HELP = 0.75f;
    private static final float RUNS_TO_HELP = 1.6f;
    private static final float TOO_HUNGRY_TO_STARE = 0.75f;

    boolean canHelp(Creature c) {
        return (c.id & 1L) != 0L && c.isAdult(config) && c.hunger < TOO_HUNGRY_TO_HELP && c.cargo == Works.Good.NONE && comesToSee(c);
    }

    /** Está na beira de uma cratera nova, a olhar. Só olha: para o desenho. */
    public boolean staresAtCrater(Creature c) {
        return comesToSee(c) && c.hunger < TOO_HUNGRY_TO_STARE && forces.rimFor(c) == -2 && !raisesRuin(c);
    }

    private boolean comesToSee(Creature c) {
        return c.species.isPerson() && !c.soldier && ((c.id & 3L) != 0L || (c.id & 7L) == 0L)
                && (c.state == CreatureState.WANDERING || c.state == CreatureState.WORKING || c.state == CreatureState.SEEKING_MATE
                        || c.state == CreatureState.SLEEPING)
                && !boats.carries(c) && journeys.of(c) == Journeys.NONE;
    }

    /**
     * Onde cada povo põe o pé. Além do chão de todos: o guelrudo nada no
     * raso, o toupeiro passa por dentro da montanha, e o plumado voa por
     * cima de tudo menos lava.
     */
    static boolean canStand(Species species, TileType type) {
        return type.walkable() || species == Species.GILLED && type == TileType.SHALLOW_WATER
                || species == Species.DELVER && (type == TileType.MOUNTAIN || type == TileType.SNOW_PEAK)
                || species == Species.FEATHERED && type != TileType.LAVA;
    }

    /** Água funda afoga; lava queima, e bem mais depressa. */
    void hurtByGround(Creature c, TileType ground, float dt) {
        boolean lava = ground == TileType.LAVA;
        c.applyDamage((lava ? Forces.LAVA_DAMAGE : config.hazardDamagePerSecond) * dt,
                lava ? Creature.CAUSE_LAVA : Creature.CAUSE_HAZARDOUS_TERRAIN);
    }

    /** Fogo, lava, tornado ou meteoro por perto. Para onde fugir fica em {@link #awayX()}. */
    boolean isInDanger(Creature c) {
        skirting = false;
        if (fire.threatens(c)) {
            awayX = fire.awayX();
            awayY = fire.awayY();
            skirting = skirts(c);
            return true;
        }
        if (forces.threatens(c)) {
            awayX = forces.awayX();
            awayY = forces.awayY();
            return true;
        }
        if (monsters.threatens(c)) {
            awayX = monsters.awayX();
            awayY = monsters.awayY();
            return true;
        }
        return false;
    }

    private boolean skirting;

    /** Com o balde na mão, contorna o fogo em vez de recuar dele: recuando, tornava a ir, e não saía do vaivém. */
    private boolean skirts(Creature c) {
        int spot = canHelp(c) ? fire.callFor(c) : -1;
        if (spot < 0) {
            return false;
        }
        float goX = spot % world.width() + 0.5f - c.x;
        float goY = spot / world.width() + 0.5f - c.y;
        float side = awayX * goY - awayY * goX;
        float turn = Math.abs(side) < 0.1f ? (c.id & 2L) == 0L ? 1f : -1f : Math.signum(side);
        float x = awayX * OUT_OF_THE_HEAT - awayY * turn;
        float y = awayY * OUT_OF_THE_HEAT + awayX * turn;
        float length = (float) Math.sqrt(x * x + y * y);
        awayX = x / length;
        awayY = y / length;
        return true;
    }

    private static final float OUT_OF_THE_HEAT = 0.6f;

    /** A vila dela está caindo, e ela não é soldado: corre para fora em vez de morrer ali. */
    private boolean isLosingHome(Creature c) {
        int home = c.factionId < 0 || c.soldier ? Villages.NONE
                : villages.fallingNear(c.factionId, c.x, c.y, EXILE_TILES);
        if (home == Villages.NONE) {
            return false;
        }
        int center = villages.centerOf(home);
        float dx = c.x - (center % world.width() + 0.5f);
        float dy = c.y - (center / world.width() + 0.5f);
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        // Bem no meio não há lado de fora: cada um escolhe o seu.
        awayX = distance > 0.1f ? dx / distance : c.id % 2 == 0 ? 1f : -1f;
        awayY = distance > 0.1f ? dy / distance : 0f;
        return true;
    }

    float awayX() {
        return awayX;
    }

    float awayY() {
        return awayY;
    }

    /** Quantos tiles à frente quem foge procura a saída do muro. */
    private static final float FLEES_FOR = 5f;
    private static final float CORNERED_TILES = 0.6f;

    /** Larga o que fazia e corre; barrado pela água ou pela montanha, vai pela beira. */
    private void flee(Creature c, float dt) {
        if (c.state != CreatureState.CARRYING) {
            c.state = CreatureState.WANDERING;
        }
        c.work = 0f;
        float speed = c.speedTilesPerSecond > 0f ? c.speedTilesPerSecond : config.speedTilesPerSecond;
        float x = awayX * speed * PANIC_SPEED * dt;
        float y = awayY * speed * PANIC_SPEED * dt;
        float fromX = c.x;
        float fromY = c.y;
        if (customs.findWay(fromX, fromY, fromX + awayX * FLEES_FOR, fromY + awayY * FLEES_FOR, attacked(c))) {
            float dx = customs.wayX() - fromX;
            float dy = customs.wayY() - fromY;
            float way = Math.max(0.01f, (float) Math.sqrt(dx * dx + dy * dy));
            x = dx / way * speed * PANIC_SPEED * dt;
            y = dy / way * speed * PANIC_SPEED * dt;
        }
        // Encurralado na beira da água, corre ao longo dela, sempre para o mesmo lado; sem saída, encolhe-se e fica.
        float ahead = CORNERED_TILES / Math.max(0.001f, (float) Math.sqrt(x * x + y * y));
        float turn = (c.id & 2L) == 0L ? 1f : -1f;
        if (isOpenTo(c, (int) (fromX + x * ahead), (int) (fromY + y * ahead))) {
            moveTo(c, fromX + x, fromY + y);
        } else if (isOpenTo(c, (int) (fromX - y * turn * ahead), (int) (fromY + x * turn * ahead))) {
            moveTo(c, fromX - y * turn, fromY + x * turn);
        }
        c.targetTile = -1;
        c.targetMateSlot = -1;
    }

    private void stepWandering(Creature c, float dt) {
        if (c.work < 0f) {
            c.work = Math.min(0f, c.work + dt);
            if (c.work < 0f && !c.soldier && c.hunger < TOO_HUNGRY_TO_TALK && !seesRuin(c)) {
                if (c.targetTile >= 0 && moveToTile(c, c.targetTile, dt)) {
                    c.targetTile = -1;
                }
                return; // a conversa ainda não acabou
            }
            c.work = 0f;
            c.targetTile = -1;
        } else if (c.work > 0f) { // o balde ainda na mão, a ver o vapor subir
            c.work = Math.max(0f, c.work - dt);
            if (c.work > 0f && !c.soldier && c.hunger < config.hungerSeekThreshold) {
                return;
            }
            c.work = 0f;
            c.targetTile = -1;
        }
        if (c.hunger >= config.hungerSeekThreshold && !(c.hunger < TOO_HUNGRY_TO_STARE && isBusyWithRuin(c))) {
            c.state = CreatureState.SEEKING_FOOD;
            c.targetTile = -1;
            return;
        }
        if (c.soldier) {
            c.state = CreatureState.MARCHING;
            c.targetTile = -1;
            Labour.drop(c);
            return;
        }
        if (journeys.of(c) != Journeys.NONE) {
            c.state = CreatureState.TRAVELLING;
            c.targetTile = -1;
            return;
        }
        if (c.cargo != Works.Good.NONE) {
            c.state = CreatureState.CARRYING;
            c.targetTile = -1;
            return;
        }
        if (c.canReproduce(config)) {
            c.state = CreatureState.SEEKING_MATE;
            c.targetMateSlot = -1;
            return;
        }
        wander(c, dt);
    }

    private void stepSeekingFood(Creature c, float dt) {
        if (c.targetTile < 0) {
            c.targetTile = berriesNear(c.tileX(), c.tileY());
        }
        if (c.targetTile < 0) {
            c.targetTile = labour.mealFor(c);
            if (c.targetTile < 0 && labour.reapsToEat(c)) {
                return;
            }
        }
        if (c.targetTile < 0 || !foodMap.isEdible(c.targetTile) && !flora.isRipe(c.targetTile)
                && !works.hasMeal(c.targetTile, c.factionId)) {
            int going = c.targetTile;
            c.targetTile = findFoodNear(c.tileX(), c.tileY(), visionOf(c), c.species);
            if (c.targetTile < 0) {
                // Nada comestível por perto: vai até o fim do passeio que já
                // fazia. Um rumo novo a cada passo é tremer no mesmo lugar.
                c.targetTile = going;
                wander(c, dt);
                return;
            }
        }
        if (moveToTile(c, c.targetTile, dt)) {
            c.state = CreatureState.EATING;
        }
    }

    private void stepEating(Creature c, float dt) {
        int tile = currentTile(c);
        boolean berries = flora.isRipe(tile);
        boolean meal = works.hasMeal(tile, c.factionId);
        float eaten = berries || meal ? config.eatingRate * dt : foodMap.consume(tile, config.eatingRate * dt);
        c.hunger = Math.max(0f, c.hunger - eaten * config.hungerReliefPerFood);

        if (berries || meal) {
            if (c.hunger <= config.hungerFullThreshold) {
                if (berries) {
                    flora.pick(tile);
                } else {
                    works.eatMeal(tile);
                }
                c.state = CreatureState.WANDERING;
                c.targetTile = -1;
            }
        } else if (c.hunger <= config.hungerFullThreshold || !foodMap.isEdible(tile)) {
            c.state = CreatureState.WANDERING;
            c.targetTile = -1;
        }
    }

    private void stepSeekingMate(Creature c, float dt) {
        if (c.hunger >= config.hungerSeekThreshold) {
            c.state = CreatureState.SEEKING_FOOD;
            c.targetTile = -1;
            c.targetMateSlot = -1;
            return;
        }
        if (!c.canReproduce(config)) {
            c.state = CreatureState.WANDERING;
            c.targetMateSlot = -1;
            return;
        }

        Creature mate = resolveMate(c);
        if (mate == null) {
            wander(c, dt);
            return;
        }
        if (c.distanceTo(mate) <= config.matingDistanceTiles) {
            reproduce(c, mate);
        } else {
            moveToward(c, mate.x, mate.y, dt);
        }
    }

    /** Desce o caminho da marcha, tile a tile; no destino, vai ao inimigo mais perto. */
    private void stepMarching(Creature c, float dt) {
        int march = c.soldier ? wars.marchOf(c.factionId) : Wars.NONE;
        if (march == Wars.NONE) {
            c.state = CreatureState.WANDERING;
            c.targetTile = -1;
            return;
        }
        if (c.hunger >= SOLDIER_HUNGER) {
            c.state = CreatureState.SEEKING_FOOD;
            c.targetTile = -1;
            return;
        }
        if (c.health < WOUNDED_HEALTH) {
            // Ferido demais para lutar: larga a marcha e volta para casa, onde sara.
            c.soldier = false;
            c.state = CreatureState.WANDERING;
            c.targetTile = -1;
            woundedBack++;
            return;
        }
        int tile = currentTile(c);
        // Param em volta do destino, e não todos no mesmo ponto.
        if (wars.stepsToGoal(march, tile) <= 2 + c.id % 3) {
            c.targetTile = -1;
            if (wars.phaseOf(march) == Wars.Phase.MARCHING) {
                Creature enemy = nearestHostile(c, CHARGE_TILES);
                // Quem tem arco para longe; quem tem clava chega perto.
                float close = c.species.isArcher() ? Arrows.REACH * 0.8f : config.combatRangeTiles * 0.7f;
                if (enemy != null && c.distanceTo(enemy) > close) {
                    // A carga: os últimos passos até o inimigo são corridos.
                    moveToward(c, enemy.x, enemy.y, dt * (c.species.isArcher() ? 1f : CHARGE_PACE));
                }
            }
            return;
        }
        if (c.targetTile < 0 || moveToTile(c, c.targetTile, dt)) {
            c.targetTile = wars.nextTile(march, tile);
            if (c.targetTile < 0) {
                c.targetTile = randomWalkableNear(c.tileX(), c.tileY(), 2);
            }
        }
    }

    // ------------------------------------------------------------ comportamento

    private void wander(Creature c, float dt) {
        // Quem passeia olha para a obra uma vez por segundo, cada um na sua hora: por uma casa caída larga o passeio.
        if (c.targetTile >= 0 && c.work == 0f && (int) (elapsedSeconds + (c.id & 15L) / 16f) != (int) (elapsedSeconds + (c.id & 15L) / 16f - dt)
                && (!climate.isBedtime(c.id) || raisesRuin(c))) {
            int fallen = houseToRaise(c);
            if (fallen >= 0) {
                c.targetTile = fallen;
            }
        }
        // Caiu a tarde: quem passeia larga o passeio e vai para casa. Terminando a volta antes, chegava com o dia.
        if (c.targetTile >= 0 && c.work == 0f && turnsIn(c)
                && (int) (elapsedSeconds + (c.id & 15L) / 16f) != (int) (elapsedSeconds + (c.id & 15L) / 16f - dt)
                && !boats.carries(c) && !raisesRuin(c)) {
            int house = houseNearby(c);
            if (house >= 0) {
                c.targetTile = house;
            }
        }
        if (c.targetTile < 0 || moveToTile(c, c.targetTile, dt)) {
            // Com casa no chão, quem ainda está de pé adia o sono: a obra parava ao anoitecer.
            boolean bedtime = c.state == CreatureState.WANDERING && climate.isBedtime(c.id) && !raisesRuin(c);
            if (bedtime && lieDown(c)) {
                return;
            }
            if (c.state == CreatureState.WANDERING && !bedtime) {
                // Casa caída é de todos: quem está à toa larga o resto e vai erguer.
                int fallen = houseToRaise(c);
                if (fallen >= 0) {
                    c.targetTile = fallen;
                    return;
                }
                // O cortejo, a festa, a praça e a balsa chamam antes do trabalho.
                int call = customs.callFor(c);
                if (call < 0) {
                    call = boats.callFor(c);
                }
                if (call >= 0) {
                    c.targetTile = call;
                    return;
                }
                if (boats.carries(c) || labour.takeJob(c) || stopsToTalk(c)) {
                    return;
                }
            }
            int home = turnsIn(c) ? houseNearby(c) : -1;
            if (home >= 0) { // já em casa, espera ali a hora de deitar
                c.targetTile = home;
                return;
            }
            home = tileTowardsHome(c);
            if (home < 0 && c.state == CreatureState.WANDERING) {
                home = tileInTheVillage(c);
            }
            if (home >= 0 && !goesStraight(c, home) && rng.chance(0.5f)) {
                home = -1; // no caminho há serra ou mar: dá uma volta e tenta de outro lugar
            }
            c.targetTile = home >= 0 ? home : strollNear(c);
            if (c.targetTile < 0 && (!canStand(c.species, tileUnder(c)) || c.species == Species.FEATHERED && !tileUnder(c).walkable())) {
                escape(c, dt); // quem voa não fica parado em cima do mar; quem nada no raso está em casa
            }
        }
    }

    /** Até onde se vai ajudar a erguer uma casa. */
    private static final float HELP_TILES = 18f;

    private static final int[] RAISING_X = {-1, 1, -2, 2, -2, 2, -1, 1};
    private static final int[] RAISING_Y = {1, 1, 1, 1, 0, 0, 2, 2};

    /** Na casa nova, um adulto à toa em cada quatro, e só quem já está perto: mais que isso, falta gente nas divisas. */
    private static final float NEW_HOUSE_TILES = 12f;

    /** A vila desta pessoa tem casa no chão: a prosa fica para depois. */
    private boolean seesRuin(Creature c) {
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        return v != Villages.NONE && villages.hasFallenHouse(v);
    }

    private static final int FEW_HANDS = 24;

    /** A casa em obra que toca a esta pessoa, ou nada. Na caída ajudam três adultos à toa em cada quatro. */
    private int siteFor(Creature c) {
        if (!isAtLeisure(c) || !c.isAdult(config)) {
            return Villages.NONE;
        }
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        if (v == Villages.NONE) {
            return Villages.NONE;
        }
        // Em vila pequena ajudam todos, e numa casa de cada vez: espalhados, nenhuma tinha ninguém.
        boolean few = villages.residentsOf(v) < FEW_HANDS;
        if ((c.id & 3L) == 3L && !few) {
            return Villages.NONE;
        }
        // Com várias obras, cada um tem a sua; acabada ela, passa à seguinte. A do meio da vila leva mais gente.
        int first = few ? 0 : (int) ((c.id >> 4 & 0x7fffffff) % (Villages.SITES + 1));
        for (int k = 0; k < Villages.SITES; k++) {
            int site = villages.siteOf(v, (first + k) % Villages.SITES);
            if (site != Villages.NONE) {
                return villages.ruins().levelAt(site) == 0 && (c.id & 3L) != 2L ? Villages.NONE : site;
            }
        }
        return Villages.NONE;
    }

    /** Bate na casa caída, ou está a caminho dela: um pouco de fome espera, para a obra não parar mal começa. */
    private boolean isBusyWithRuin(Creature c) {
        int site = siteFor(c);
        return site != Villages.NONE && villages.ruins().levelAt(site) > 0
                && (isRaisingSpot(site, currentTile(c)) || c.targetTile >= 0 && isRaisingSpot(site, c.targetTile));
    }

    private boolean raisesRuin(Creature c) {
        int site = siteFor(c);
        return site != Villages.NONE && villages.ruins().levelAt(site) > 0 && houseToRaise(c) >= 0;
    }

    /** Aonde vai quem ajuda numa casa em obra, ou -1. */
    private int houseToRaise(Creature c) {
        int site = siteFor(c);
        boolean fallen = site != Villages.NONE && villages.ruins().levelAt(site) > 0;
        if (site == Villages.NONE) {
            return -1;
        }
        // Quem já tem lugar fica nele: atrás de um melhor a cada segundo, ninguém parava para bater.
        int here = currentTile(c);
        if (isRaisingSpot(site, here) && canWorkAt(c, site, c.tileX(), c.tileY())) {
            return here;
        }
        if (c.targetTile >= 0 && isRaisingSpot(site, c.targetTile)
                && canWorkAt(c, site, c.targetTile % world.width(), c.targetTile / world.width())) {
            return c.targetTile;
        }
        // Dos lados e à frente: quem trabalha atrás da obra ninguém vê.
        // Nem na porta da casa ao lado, nem em cima da brasa: aí vale o lugar seguinte.
        // Na primeira volta, só os lugares que outra casa não tapa.
        for (int turn = 0; turn < 2 * RAISING_X.length; turn++) {
            int spot = (int) ((c.id >> (fallen ? 0 : 3)) + turn & 7L);
            int x = site % world.width() + RAISING_X[spot];
            int y = site / world.width() + RAISING_Y[spot];
            if (canWorkAt(c, site, x, y) && (turn >= RAISING_X.length || !villages.isHidden(world.index(x, y)))) {
                return Math.hypot(c.x - x - 0.5f, c.y - y - 0.5f) <= (fallen ? HELP_TILES : NEW_HOUSE_TILES) ? world.index(x, y) : -1;
            }
        }
        return -1;
    }

    /** A caminho do serviço, com casa no chão ali perto: o serviço espera. Olha uma vez por segundo. */
    boolean dropsWorkForARuin(Creature c, float dt) {
        int v = (int) (elapsedSeconds + (c.id & 15L) / 16f) == (int) (elapsedSeconds + (c.id & 15L) / 16f - dt) ? Villages.NONE
                : villages.nearestOf(c.factionId, c.x, c.y);
        if (v == Villages.NONE || !villages.hasFallenHouse(v)) {
            return false;
        }
        int before = c.targetTile;
        c.state = CreatureState.WANDERING;
        int spot = raisesRuin(c) ? houseToRaise(c) : -1;
        if (spot < 0 || Math.hypot(c.x - spot % world.width() - 0.5f, c.y - spot / world.width() - 0.5f) > NEW_HOUSE_TILES) {
            c.state = CreatureState.WORKING;
            c.targetTile = before;
            return false;
        }
        c.targetTile = spot;
        return true;
    }

    private boolean canWorkAt(Creature c, int site, int x, int y) {
        return world.inBounds(x, y) && world.tileAtUnsafe(x, y).isFirm() && works.placeAt(world.index(x, y)) == Works.Place.NONE
                && !villages.isDoorstep(world.index(x, y)) // nem dentro do rio, nem em cima da fogueira ou da horta
                && !forces.isEmber(x + 0.5f, y + 0.5f) && !isTaken(x, y, c) && !isBeyondWall(site, x, y);
    }

    /** Junto de uma casa caída da vila desta pessoa: quem só olha deixa o lugar a quem bate. */
    boolean isForBuilders(Creature c, int x, int y) {
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        for (int k = 0; v != Villages.NONE && k < Villages.SITES; k++) {
            int site = villages.siteOf(v, k);
            if (site != Villages.NONE && Math.abs(x - site % world.width()) <= 2 && Math.abs(y - site / world.width() - 1) <= 1) {
                return true;
            }
        }
        return false;
    }

    private boolean isRaisingSpot(int site, int tile) {
        int x = tile % world.width() - site % world.width();
        int y = tile / world.width() - site / world.width();
        for (int i = 0; i < RAISING_X.length; i++) {
            if (x == RAISING_X[i] && y == RAISING_Y[i]) {
                return true;
            }
        }
        return false;
    }

    /** Entre a obra e este lugar passa a muralha: quem bate de fora não ergue nada. */
    private boolean isBeyondWall(int site, int x, int y) {
        int fromX = site % world.width();
        int fromY = site / world.width();
        int steps = Math.max(Math.abs(x - fromX), Math.abs(y - fromY));
        for (int i = 1; i <= steps; i++) {
            if (customs.isStone(world.index(fromX + Math.round((x - fromX) * i / (float) steps), fromY + Math.round((y - fromY) * i / (float) steps)))) {
                return true;
            }
        }
        return false;
    }

    /** Já há alguém de pé neste lugar: dois no mesmo ponto viram um monte em que não se vê quem faz o quê. */
    boolean isTaken(int x, int y, Creature except) {
        for (int s = grid.firstIn(grid.columnOf(x + 0.5f), grid.rowOf(y + 0.5f)); s != CreatureGrid.NONE; s = grid.after(s)) {
            Creature one = pool.bySlot(s);
            if (one != except && one.tileX() == x && one.tileY() == y && one.factionId == except.factionId) {
                return true;
            }
        }
        return false;
    }

    /** Num dos lugares de trabalho de uma casa em obra da sua vila: está a erguê-la. Quem só passa perto não conta. */
    public int raises(Creature c) {
        int site = siteFor(c);
        return site != Villages.NONE && c.targetTile == currentTile(c) && isRaisingSpot(site, c.targetTile) ? site : -1;
    }

    /** De quantos em quantos encontros sai conversa, e quanto ela dura, em segundos. */
    private static final float TALK = 0.9f;
    /** A fome de sempre espera o fim da prosa: quem saía no meio deixava o outro falando sozinho. */
    private static final float TOO_HUNGRY_TO_TALK = 0.7f;
    private static final float FED_TO_TALK = 0.42f;
    private static final float SHORTEST_TALK = 5f;
    private static final float LONGEST_TALK = 8f;
    /** Ombro a ombro não se conversa: entre um e outro cabe um passo. */
    private static final float TALK_FROM_TILES = 1f;
    /** De até onde um chama o outro para a prosa, e quanto tempo se dá para chegarem. */
    private static final float TALK_TO_TILES = 5f;
    private static final float TO_MEET_SECONDS = 1.5f;

    /**
     * Sem trabalho, e com um vizinho também à toa ao lado: os dois param e
     * conversam. O tempo que falta fica em {@code work}, em negativo.
     */
    private boolean stopsToTalk(Creature c) {
        if (!hasTimeToTalk(c)) {
            return false;
        }
        Creature other = null;
        float best = TALK_TO_TILES;
        int lastColumn = grid.columnOf(c.x + best);
        int lastRow = grid.rowOf(c.y + best);
        for (int row = grid.rowOf(c.y - best); row <= lastRow; row++) {
            for (int column = grid.columnOf(c.x - best); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature one = pool.bySlot(s);
                    float distance = c.distanceTo(one);
                    if (one.factionId == c.factionId && Math.abs(one.x - c.x) >= TALK_FROM_TILES
                            && hasTimeToTalk(one)
                            && !villages.isDoorstep(world.index(one.tileX(), one.tileY()))
                            && (distance < best || distance == best && other != null && one.id < other.id)) {
                        best = distance;
                        other = one;
                    }
                }
            }
        }
        if (other == null || !rng.chance(TALK)) {
            return false;
        }
        int middle = world.index((c.tileX() + other.tileX()) / 2, (c.tileY() + other.tileY()) / 2);
        if (canMeet(c, other, middle)) {
            meet(c, other, middle, TO_MEET_SECONDS);
            return true;
        }
        int fire = plazaFireNear(c); // em vila apertada não há canto à vista: a prosa é ao pé da fogueira
        for (int dy = PLAZA_TILES_Y; fire != Villages.NONE && dy >= -1; dy--) {
            for (int dx = -PLAZA_TILES_X; dx <= PLAZA_TILES_X; dx++) {
                int x = fire % world.width() + dx;
                int y = fire / world.width() + dy;
                if (world.inBounds(x, y) && !isTakenByTalk(x, y) && canMeet(c, other, world.index(x, y))) {
                    meet(c, other, world.index(x, y), TO_PLAZA_SECONDS);
                    return true;
                }
            }
        }
        return false;
    }

    /** Até onde se vai para conversar na praça, o que se usa dela, e quanto tempo se dá para chegar lá. */
    private static final float TO_PLAZA_TILES = 9f;
    private static final int PLAZA_TILES_X = 4;
    private static final int PLAZA_TILES_Y = 3;
    private static final float TO_PLAZA_SECONDS = 4f;

    private int plazaFireNear(Creature c) {
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        int fire = v == Villages.NONE ? Villages.NONE : works.fireOf(v);
        return fire != Villages.NONE && Math.abs(fire % world.width() - c.x) <= TO_PLAZA_TILES
                && Math.abs(fire / world.width() - c.y) <= TO_PLAZA_TILES ? fire : Villages.NONE;
    }

    /** Outra dupla já conversa aqui, ou vem vindo para cá. */
    private boolean isTakenByTalk(int x, int y) {
        int reach = (int) TO_PLAZA_TILES + PLAZA_TILES_X;
        int lastColumn = grid.columnOf(x + reach);
        int lastRow = grid.rowOf(y + reach);
        for (int row = grid.rowOf(y - reach); row <= lastRow; row++) {
            for (int column = grid.columnOf(x - reach); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature one = pool.bySlot(s);
                    if (!isTalking(one)) {
                        continue;
                    }
                    int spot = one.targetTile >= 0 ? one.targetTile : world.index(one.tileX(), one.tileY());
                    if (Math.abs(spot % world.width() - x) <= 2 && Math.abs(spot / world.width() - y) <= 1) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Um de cada lado de um tile livre, na mesma linha: de frente um para o outro, e à vista. */
    private boolean canMeet(Creature c, Creature other, int middle) {
        int x = middle % world.width();
        int y = middle / world.width();
        int side = c.x < other.x ? 1 : -1;
        return isGoodForTalk(x - 1, y) && isGoodForTalk(x, y) && isGoodForTalk(x + 1, y) // nem casa no meio dos dois
                && goesStraight(c, world.index(x - side, y)) && goesStraight(other, world.index(x + side, y));
    }

    private void meet(Creature c, Creature other, int middle, float toMeet) {
        int side = c.x < other.x ? 1 : -1;
        c.work = -rng.range(SHORTEST_TALK, LONGEST_TALK) - toMeet;
        other.work = c.work;
        c.targetTile = middle - side;
        other.targetTile = middle + side;
    }

    private boolean isGoodForTalk(int x, int y) {
        return world.inBounds(x, y) && world.tileAtUnsafe(x, y).isFirm() && isInSight(world.index(x, y));
    }

    /** Chão sem nada em cima, e sem casa à frente nem encostada que o tape: ela é mais larga que o tile dela. */
    boolean isInSight(int tile) {
        int x = tile % world.width();
        return (x == 0 || villages.villageAt(tile - 1) == Villages.NONE) && (x == world.width() - 1 || villages.villageAt(tile + 1) == Villages.NONE)
                && villages.villageAt(tile) == Villages.NONE && works.placeAt(tile) == Works.Place.NONE
                && !villages.isDoorstep(tile) && !villages.isHidden(tile) && !customs.isStone(tile)
                && (tile < world.width() || works.placeAt(tile - world.width()) != Works.Place.FIRE); // colado à fogueira, parecia estar dentro dela
    }

    /** Quem já pode ter um filho, ou logo poderá, não gasta essa hora em prosa: sem isto a vila minguava. */
    private boolean hasTimeToTalk(Creature c) {
        return isAtLeisure(c) && c.hunger <= FED_TO_TALK && (!c.isAdult(config) || c.reproductionCooldown > LONGEST_TALK)
                && !seesRuin(c);
    }

    private boolean isAtLeisure(Creature c) {
        return c.state == CreatureState.WANDERING && c.work == 0f && c.factionId >= 0 && !c.soldier
                && c.cargo == Works.Good.NONE && tileUnder(c).isFirm() && journeys.of(c) == Journeys.NONE
                && !boats.carries(c) && customs.moodOf(c) == Customs.IDLE && !crafts.isOnCall(c);
    }

    /** Parada, de conversa com quem está ao lado. */
    public boolean isTalking(Creature c) {
        return c.state == CreatureState.WANDERING && c.work < 0f;
    }

    /** Correndo de um perigo agora mesmo. Só olha: para o desenho. */
    public boolean isFleeing(Creature c) {
        return c.health > 0f && !spells.sleeps(c) && canStand(c.species, tileUnder(c)) && (isInDanger(c) && !skirting || isLosingHome(c));
    }

    /** Quantos passeios em cada um o guelrudo dá na água e o toupeiro na serra: no resto, vive na vila como os outros. */
    private static final float HOME_ELEMENT = 0.3f;

    /** Um lugar qualquer por perto. Quem nada ou cava também passeia onde os outros não vão. */
    private int strollNear(Creature c) {
        if ((c.species == Species.GILLED || c.species == Species.DELVER) && rng.chance(HOME_ELEMENT)) {
            for (int attempt = 0; attempt < 4; attempt++) {
                int x = c.tileX() + rng.range(-5, 5);
                int y = c.tileY() + rng.range(-5, 5);
                if (world.inBounds(x, y) && !world.tileAtUnsafe(x, y).walkable()
                        && canStand(c.species, world.tileAtUnsafe(x, y))) {
                    return world.index(x, y);
                }
            }
        }
        if (c.species == Species.FEATHERED && rng.chance(LONG_FLIGHT)) {
            int far = randomWalkableNear(c.tileX(), c.tileY(), LONG_FLIGHT_TILES);
            if (far >= 0) {
                return far; // em linha reta, por cima do que houver
            }
        }
        int spot = -1;
        for (int attempt = 0; attempt < 3; attempt++) {
            spot = randomWalkableNear(c.tileX(), c.tileY(), 5);
            if (spot < 0 || !villages.isHidden(spot) && goesStraight(c, spot)) {
                break; // passeia-se à vista, e não atrás das casas
            }
        }
        return spot;
    }

    private boolean goesStraight(Creature c, int tile) {
        return goesStraight(c.tileX(), c.tileY(), tile % world.width() - c.tileX(), tile / world.width() - c.tileY(), c.species);
    }

    /** Dá para ir daqui até lá em linha reta, sem topar com mar ou serra. */
    private boolean goesStraight(int fromX, int fromY, int dx, int dy, Species species) {
        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        for (int i = 1; i < steps; i++) {
            if (!canStand(species, world.tileAtUnsafe(fromX + Math.round(dx * i / (float) steps), fromY + Math.round(dy * i / (float) steps)))) {
                return false;
            }
        }
        return true;
    }

    /** De quantos em quantos passeios o plumado faz um longo, e até onde vai. */
    private static final float LONG_FLIGHT = 0.3f;
    private static final int LONG_FLIGHT_TILES = 15;

    /** À toa, sem fome, e já escurece: é hora de se recolher. Quem tem fome fica perto da comida. */
    private boolean turnsIn(Creature c) {
        return c.state == CreatureState.WANDERING && !c.soldier && climate.isLate(c.id)
                && c.hunger < TURNS_IN_FED * config.hungerSeekThreshold;
    }

    private static final float TURNS_IN_FED = 0.6f;

    /** A casa desta pessoa, se fica perto, dá para ir em linha reta e ninguém cerca a vila; senão -1. */
    private int houseNearby(Creature c) {
        int home = c.factionId < 0 ? Villages.NONE : villages.nearestOf(c.factionId, c.x, c.y);
        if (home == Villages.NONE || isUnderAttack(home) || villages.squaredDistance(home, c.x, c.y) > BED_TILES * BED_TILES) {
            return -1;
        }
        int house = villages.houseFor(home, c.id);
        return labour.isClear(c, house) ? house : -1;
    }

    /** Em casa, deita; perto dela, toma o rumo de casa. @return se a pessoa já decidiu */
    private boolean lieDown(Creature c) {
        int home = c.factionId < 0 ? Villages.NONE : villages.nearestOf(c.factionId, c.x, c.y);
        if (home == Villages.NONE || isUnderAttack(home)) {
            return false;
        }
        float distance = (float) Math.sqrt(villages.squaredDistance(home, c.x, c.y));
        if (distance > HOME_TILES) {
            return false;
        }
        if (distance > BED_TILES) {
            c.targetTile = tileTowards(c, home, distance);
            return c.targetTile >= 0;
        }
        // Dorme dentro de casa, na sua; só quem não consegue chegar lá dorme ao relento.
        int house = villages.houseFor(home, c.id);
        if (house != world.index(c.tileX(), c.tileY()) && c.targetTile != house && labour.isClear(c, house)) {
            c.targetTile = house;
            return true;
        }
        c.state = CreatureState.SLEEPING;
        c.targetTile = -1;
        return true;
    }

    private void stepSleeping(Creature c, boolean attacked) {
        if (!climate.isBedtime(c.id) || c.hunger >= config.hungerSeekThreshold || c.soldier || attacked
                || c.canReproduce(config) || wildlife.bitesOn(c) > 0f || !tileUnder(c).isFirm()) {
            c.state = CreatureState.WANDERING;
        }
    }

    /**
     * Quem passeia longe da vila do seu reino às vezes toma o rumo dela. É o
     * que faz a gente viver junto das casas, e não espalhada pelo mapa.
     *
     * @return um tile no caminho, ou -1 para passear sem rumo
     */
    private int tileTowardsHome(Creature c) {
        int home = c.factionId < 0 ? Villages.NONE : villages.nearestOf(c.factionId, c.x, c.y);
        if (home == Villages.NONE) {
            return -1;
        }
        float distance = (float) Math.sqrt(villages.squaredDistance(home, c.x, c.y));
        // Vila que vê o inimigo chegar chama os seus: quem está por perto vai.
        boolean called = isUnderAttack(home) && !villages.isFalling(home) && distance > 2f && distance <= DEFENSE_TILES;
        if (!isUnderAttack(home)) {
            int ally = allyInNeed(c);
            if (ally != Villages.NONE) {
                distance = (float) Math.sqrt(villages.squaredDistance(ally, c.x, c.y));
                return distance <= 2f ? -1 : tileTowards(c, ally, distance);
            }
        }
        if (!called && (distance <= HOME_TILES || !rng.chance(HOMESICKNESS))) {
            return -1;
        }
        return tileTowards(c, home, distance);
    }

    /** Às vezes, a porta da própria casa ou um lugar em volta da fogueira acesa; ou -1. */
    private int tileInTheVillage(Creature c) {
        int home = c.factionId < 0 ? Villages.NONE : villages.nearestOf(c.factionId, c.x, c.y);
        if (home == Villages.NONE || villages.squaredDistance(home, c.x, c.y) > HOME_TILES * HOME_TILES) {
            return -1;
        }
        if (rng.chance(GOES_HOME)) {
            int house = villages.houseFor(home, c.id);
            return labour.isClear(c, house) ? house : -1;
        }
        // Sem comida guardada ninguém fica parado: a roda em volta do fogo acaba com o capim dali.
        if (!works.isLit(home) || works.stockOf(home, Works.Good.MEAL) < WELL_FED || !rng.chance(FIRESIDE)) {
            return -1;
        }
        int fire = works.fireOf(home);
        return randomWalkableNear(fire % world.width(), fire / world.width(), 2);
    }

    private boolean isByTheFire(Creature c) {
        int home = c.factionId < 0 ? Villages.NONE : villages.nearestOf(c.factionId, c.x, c.y);
        if (home == Villages.NONE || !works.isLit(home)) {
            return false;
        }
        int fire = works.fireOf(home);
        return Math.abs(fire % world.width() - c.tileX()) <= FIRE_TILES
                && Math.abs(fire / world.width() - c.tileY()) <= FIRE_TILES;
    }

    /** A vila do aliado que está sob ataque aqui perto, ou {@link Villages#NONE}. */
    private int allyInNeed(Creature c) {
        int ally = relations.allyOf(c.factionId);
        int village = ally < 0 ? Villages.NONE : villages.nearestOf(ally, c.x, c.y);
        return village != Villages.NONE && isUnderAttack(village)
                && villages.squaredDistance(village, c.x, c.y) <= DEFENSE_TILES * DEFENSE_TILES
                ? village : Villages.NONE;
    }

    private boolean isUnderAttack(int village) {
        return wars.isThreatened(village) || villages.isUnderSiege(village);
    }

    private int tileTowards(Creature c, int village, float distance) {
        int center = villages.centerOf(village);
        float step = Math.min(1f, HOMEWARD_TILES / distance);
        int x = c.tileX() + Math.round((center % world.width() - c.tileX()) * step);
        int y = c.tileY() + Math.round((center / world.width() - c.tileY()) * step);
        return world.tileAtUnsafe(x, y).walkable() ? world.index(x, y) : -1;
    }

    private void reproduce(Creature a, Creature b) {
        a.reproductionCooldown = config.reproductionCooldownSeconds;
        b.reproductionCooldown = config.reproductionCooldownSeconds;
        a.hunger = Math.min(1f, a.hunger + config.reproductionHungerCost);
        b.hunger = Math.min(1f, b.hunger + config.reproductionHungerCost);
        a.state = CreatureState.WANDERING;
        b.state = CreatureState.WANDERING;
        a.targetMateSlot = -1;
        b.targetMateSlot = -1;

        int tile = randomWalkableNear((int) a.x, (int) a.y, 2);
        if (tile < 0) {
            return;
        }
        float x = tile % world.width() + 0.5f;
        float y = tile / world.width() + 0.5f;

        // Herança: blocos inteiros de cada pai, depois mutação. Nesta ordem,
        // porque mutar antes de cruzar mutaria o genoma de um dos pais.
        Inheritance.cross(a.genome, b.genome, genomaDeNascimento, rng);
        Inheritance.mutate(genomaDeNascimento, config.mutationRatePerBlock, rng);

        // Pool cheio devolve null: é o teto de população, não um erro.
        Creature child = pool.spawn(x, y, config.newbornHunger, 0f, genomaDeNascimento);
        if (child != null) {
            births++;
            Phenotype.apply(child, config);
            // Herda a facção de um dos pais, sorteado. Os dois quase sempre
            // são da mesma facção — a busca por parceiro tende a achar
            // vizinhos, e vizinhos descendem de gente próxima — mas nada
            // aqui impede um casal de facções diferentes, e não há um jeito
            // óbvio de "misturar" dois ids em um terceiro, então o filho
            // simplesmente puxa um dos dois com metade de chance cada.
            int childFaction = rng.chance(0.5f) ? a.factionId : b.factionId;
            if (childFaction < 0) {
                // Só um dos pais tem reino: o filho é de lá.
                childFaction = Math.max(a.factionId, b.factionId);
            }
            child.factionId = childFaction;
            grid.place(child); // depois do reino: a grade anota de quem é cada quadrado
            if (childFaction >= 0) {
                factions.join(childFaction);
            }
            // Espécie não sorteia: os dois pais têm sempre a mesma, porque
            // resolveMate não deixa espécies diferentes formarem par. Herdar
            // de "um dos dois" e herdar de a são a mesma coisa aqui — e
            // escrever um sorteio sugeriria que podem divergir.
            child.species = a.species;
            child.firstParent = a.id;
            child.secondParent = b.id;
            int motherLine = chronicle.birthOf(a.id);
            Chronicle.Entry entry = tell(Chronicle.Kind.BIRTH, Chronicle.Cause.PARENTS, child);
            entry.because = motherLine;
            entry.second = a.id;
            entry.third = b.id;
        }
    }

    // ------------------------------------------------- portas para PlayerPowers

    Rng rng() {
        return rng;
    }

    /** Fere fora do passo, com a morte resolvida pelo caminho de sempre. */
    void hurt(Creature c, float damage, String cause) {
        c.applyDamage(damage, cause);
        resolveDeathFromDamage(c);
    }

    /** Muda o chão de um tile, e tudo que dependia dele acompanha. */
    void changeGround(int tile, TileType type) {
        int x = tile % world.width();
        int y = tile / world.width();
        TileType before = world.tileAtUnsafe(x, y);
        clearYards();
        world.setTile(x, y, type);
        foodMap.retile(x, y, type);
        flora.retile(tile, rng);
        climate.retile(tile);
        works.retile(tile);
        trails.clear(tile);
        fire.retile(tile);
        villages.ruins().clear(tile);
        forces.retile(tile, before);
        waters.retile(tile);
    }

    /** O tile volta a ser como nasceu, sem marca do que houve ali. */
    void eraseGround(int tile) {
        forces.calmAt(tile);
        world.rawElevation()[tile] = world.bornElevationAt(tile);
        TileType born = world.bornTypeAt(tile);
        if (born != world.tileAtUnsafe(tile % world.width(), tile / world.width())) {
            changeGround(tile, born);
            return;
        }
        trails.clear(tile);
        fire.retile(tile);
        villages.ruins().clear(tile);
    }

    /** O vento leva a criatura, se ali dá para pôr o pé. */
    void carry(Creature c, float x, float y) {
        if (!world.inBounds((int) Math.floor(x), (int) Math.floor(y))
                || !(c.species.isPerson() ? canStand(c.species, world.tileAtUnsafe((int) x, (int) y))
                : wildlife.lives(c.species, world.tileAtUnsafe((int) x, (int) y)))) {
            return;
        }
        c.x = x;
        c.y = y;
        c.targetTile = -1;
        (c.species.isPerson() ? grid : wildlife.grid()).place(c);
    }

    /** A vida já chegou a zero por uma força da natureza, contada na linha {@code because}. */
    void dieOf(Creature c, int because) {
        if (c.species.isPerson()) {
            resolveDeathFromDamage(c, because);
        } else {
            die(c, causeOf(c), because);
        }
    }

    /** O mesmo caminho de morte, para os bichos: dano ou velhice. */
    boolean resolveDeath(Creature animal) {
        if (animal.health <= 0f) {
            die(animal, causeOf(animal));
            return true;
        }
        if (animal.age >= animal.maxAgeSeconds) {
            die(animal, Chronicle.Cause.OLD_AGE);
            return true;
        }
        return false;
    }

    /** Gente sem pais: genoma sorteado inteiro. Falta dar idade, espécie e reino. */
    Creature spawnFounder(int x, int y, float hunger) {
        Inheritance.random(genomaDeNascimento, rng);
        Creature c = pool.spawn(x + 0.5f, y + 0.5f, hunger, 0f, genomaDeNascimento);
        if (c != null) {
            Phenotype.apply(c, config);
        }
        return c;
    }

    /** Quem o jogador cria também nasceu: entra na conta que se vê na tela. */
    void countBirth() {
        births++;
    }

    /** Funda um reino que já conta com o fundador. */
    int foundKingdom() {
        return factions.create(rng);
    }

    /**
     * Mata a criatura se a vida chegou a zero, e credita a morte à causa do
     * último dano.
     *
     * <p>O único lugar do jogo que transforma vida zerada em morte. Fome,
     * terreno, raio do jogador e combate passam todos por aqui: a
     * estatística é que se separa, não o caminho.
     *
     * @return {@code true} se a criatura morreu nesta chamada
     */
    private boolean resolveDeathFromDamage(Creature c) {
        return resolveDeathFromDamage(c, Chronicle.NONE);
    }

    private boolean resolveDeathFromDamage(Creature c, int because) {
        if (c.health > 0f) {
            return false;
        }
        Chronicle.Cause cause = causeOf(c);
        switch (cause) {
            case HUNGER: deathsByStarvation++; break;
            case COMBAT:
            case ARROW:  deathsByCombat++; break;
            case BEAST:
            case WOLF:   deathsByWolf++; break;
            case FIRE:   deathsByFire++; break;
            default:     deathsByExternalDamage++; break;
        }
        die(c, cause, because);
        return true;
    }

    /** O último dano, como causa da crônica. */
    private static Chronicle.Cause causeOf(Creature c) {
        if (c.lastDamageCause == null) {
            return Chronicle.Cause.UNKNOWN;
        }
        switch (c.lastDamageCause) {
            case Creature.CAUSE_STARVATION:        return Chronicle.Cause.HUNGER;
            case Creature.CAUSE_COMBAT:            return Chronicle.Cause.COMBAT;
            case Creature.CAUSE_ARROW:             return Chronicle.Cause.ARROW;
            case Creature.CAUSE_WOLF:              return Chronicle.Cause.WOLF;
            case Creature.CAUSE_BEAST:             return Chronicle.Cause.BEAST;
            case Creature.CAUSE_MONSTER:           return Chronicle.Cause.MONSTER;
            case Creature.CAUSE_PLAGUE:
            case Creature.CAUSE_HAIL:              return Chronicle.Cause.CURSE;
            case Creature.CAUSE_FIRE:              return Chronicle.Cause.FIRE;
            case Creature.CAUSE_LIGHTNING:         return Chronicle.Cause.LIGHTNING;
            case Creature.CAUSE_HAZARDOUS_TERRAIN: return Chronicle.Cause.DROWNING;
            case Creature.CAUSE_METEOR:            return Chronicle.Cause.METEOR;
            case Creature.CAUSE_TORNADO:           return Chronicle.Cause.TORNADO;
            case Creature.CAUSE_QUAKE:             return Chronicle.Cause.QUAKE;
            case Creature.CAUSE_LAVA:              return Chronicle.Cause.LAVA;
            case Creature.CAUSE_PLAYER:            return Chronicle.Cause.PLAYER;
            default:                               return Chronicle.Cause.UNKNOWN;
        }
    }

    private void die(Creature c, Chronicle.Cause cause) {
        die(c, cause, Chronicle.NONE);
    }

    private void die(Creature c, Chronicle.Cause cause, int because) {
        if (cause == Chronicle.Cause.LAVA) {
            because = forces.blameFor(c);
        }
        if (c.species == Species.MONSTER) {
            monsters.bury(c, cause);
            return;
        }
        if (!c.species.isPerson()) {
            foodMap.deposit(currentTile(c), config.corpseFoodValue);
            wildlife.bury(c, cause);
            return;
        }
        boats.forget(c);
        customs.mourn(c);
        Chronicle.Entry death = tell(Chronicle.Kind.DEATH, cause, c);
        death.amount = (int) c.age;
        death.because = because;
        int deathLine = death.id;
        crowns.mourn(c, deathLine);
        crafts.mourn(c, deathLine);
        if (cause == Chronicle.Cause.COMBAT) {
            Creature killer = nearestHostile(c, config.combatRangeTiles);
            if (killer != null) {
                blame(c, death, killer.id, killer.factionId);
                if (c.hasIron() && !killer.hasIron() && killer.isAdult(config)) {
                    killer.hold(c.tool, c.edge);
                    c.hold(Tool.NONE, 0f);
                }
            }
        } else if (cause == Chronicle.Cause.ARROW) {
            blame(c, death, archer, archerFaction);
        } else if (cause == Chronicle.Cause.HUNGER && c.factionId >= 0) {
            wars.mournStarved(c.factionId, deathLine);
            politics.mournStarved(c.factionId, c.x, c.y, deathLine);
        }
        foodMap.deposit(currentTile(c), config.corpseFoodValue);
        if (c.species == Species.CAPPED) {
            flora.plant(currentTile(c), Labour.SAPLING);
        }
        if (c.tool != Tool.NONE && c.factionId >= 0) {
            leaveTool(c);
        }
        if (c.factionId >= 0) {
            factions.leave(c.factionId);
            if (factions.isExtinct(c.factionId)) {
                tell(Chronicle.Kind.KINGDOM_FELL, cause, c).because = deathLine;
            }
        }
        grid.remove(c);
        pool.despawn(c);
    }

    private void blame(Creature dead, Chronicle.Entry death, long killer, int killerFaction) {
        int line = death.id;
        death.second = killer;
        death.other = killerFaction;
        chronicle.countCombatDeath(death);
        if (dead.factionId >= 0) {
            wars.mournCombat(dead.factionId, killerFaction, line);
        }
    }

    /** A ferramenta de quem morre em casa volta para o depósito; a de quem morre longe se perde. */
    private void leaveTool(Creature c) {
        int home = villages.nearestOf(c.factionId, c.x, c.y);
        if (home != Villages.NONE && works.depotOf(home) != Villages.NONE
                && villages.squaredDistance(home, c.x, c.y) <= HOME_TILES * HOME_TILES) {
            labour.leaveTool(home, c);
        }
    }

    /** Escreve na crônica algo que houve com {@code c}, onde ela está. */
    Chronicle.Entry tell(Chronicle.Kind kind, Chronicle.Cause cause, Creature c) {
        Chronicle.Entry entry = chronicle.write(kind, cause, c.factionId, currentTile(c));
        entry.person = c.id;
        entry.village = villages.nameSeedNear(c.x, c.y);
        return entry;
    }

    /** O tile de alguém do reino: onde ele começa. */
    private int capitalTile(int factionId) {
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            if (pool.activeAt(i).factionId == factionId) {
                return currentTile(pool.activeAt(i));
            }
        }
        return 0;
    }

    /** O inimigo mais perto, até {@code best} tiles, ou {@code null}. */
    private Creature nearestHostile(Creature c, float best) {
        Creature nearest = null;
        int lastColumn = grid.columnOf(c.x + best);
        int lastRow = grid.rowOf(c.y + best);
        for (int row = grid.rowOf(c.y - best); row <= lastRow; row++) {
            for (int column = grid.columnOf(c.x - best); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature other = pool.bySlot(s);
                    float distance = c.distanceTo(other);
                    // Empate não pode depender da ordem da grade: vale a lista de vivos.
                    if (canFight(c, other) && (distance < best || distance == best
                            && (nearest == null || pool.indexOf(other) > pool.indexOf(nearest)))
                            && quarrel(c.factionId, other.factionId)) {
                        best = distance;
                        nearest = other;
                    }
                }
            }
        }
        return nearest;
    }

    /** A pessoa mais perto de um bicho, até {@code best} tiles, ou {@code null}. */
    Creature nearestPerson(Creature animal, float best) {
        Creature found = null;
        int lastColumn = grid.columnOf(animal.x + best);
        int lastRow = grid.rowOf(animal.y + best);
        for (int row = grid.rowOf(animal.y - best); row <= lastRow; row++) {
            for (int column = grid.columnOf(animal.x - best); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature person = pool.bySlot(s);
                    float distance = animal.distanceTo(person);
                    if (distance < best || distance == best && found != null && person.id < found.id) {
                        best = distance;
                        found = person;
                    }
                }
            }
        }
        return found;
    }

    /** Quantos adultos estão perto o bastante para bater em um lobo. */
    int adultsNear(Creature animal, float reach) {
        int adults = 0;
        int lastColumn = grid.columnOf(animal.x + reach);
        int lastRow = grid.rowOf(animal.y + reach);
        for (int row = grid.rowOf(animal.y - reach); row <= lastRow; row++) {
            for (int column = grid.columnOf(animal.x - reach); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature person = pool.bySlot(s);
                    if (person.isAdult(config) && animal.distanceTo(person) <= reach) {
                        adults++;
                    }
                }
            }
        }
        return adults;
    }

    private static boolean canFight(Creature c, Creature other) {
        return other.factionId >= 0 && other.factionId != c.factionId
                && other.state != CreatureState.SEEKING_MATE;
    }

    /**
     * Gente dos dois reinos se fere ao se encontrar? Em guerra, sempre. Sem
     * guerra, só se são de povos diferentes: quem é do mesmo povo passa um
     * pelo outro em paz.
     */
    private boolean quarrel(int a, int b) {
        return relations.hostile(a, b) && (relations.wary(a, b) || chronicle.atWar(a, b));
    }

    /** Ferro ao bater. */
    private static float forceOf(Creature c) {
        return c.hasIron() ? IRON_FORCE : 1f;
    }

    /** Quanto de cada golpe passa: a arte de guerra do rei, o corpo do povo e o ferro que se veste. */
    private float frailtyOf(Creature c) {
        return crowns.armorOf(c.factionId) / c.species.toughness * (c.hasIron() ? IRON_ARMOR : 1f);
    }

    /** Atira no inimigo mais perto, se os reinos estão em guerra. Quem ama, dorme ou é criança não atira. */
    private void shootIfAtWar(Creature c, float dt) {
        c.reload -= dt;
        if (c.reload > 0f || c.factionId < 0 || c.state == CreatureState.SEEKING_MATE
                || c.state == CreatureState.SLEEPING || !c.isAdult(config) || forces.stillsTheWar(c)) {
            return;
        }
        Creature enemy = chronicle.hasWar(c.factionId) ? nearestHostile(c, Arrows.REACH) : null;
        if (enemy != null && chronicle.atWar(c.factionId, enemy.factionId)
                && arrows.shoot(c, enemy, forceOf(c))) {
            c.reload = Arrows.RELOAD_SECONDS;
        } else {
            c.reload = Arrows.LOOK_SECONDS;
        }
    }

    /** Uma flecha acertou. Quem não tem arco larga o que faz e vai atrás de quem atirou. */
    void pierce(Creature c, float damage, long shooter, int shooterFaction, float fromX, float fromY) {
        archer = shooter;
        archerFaction = shooterFaction;
        c.applyDamage(damage * frailtyOf(c), Creature.CAUSE_ARROW);
        if (resolveDeathFromDamage(c) || c.species.isArcher() || !c.isAdult(config)) {
            return;
        }
        if (c.state == CreatureState.SLEEPING || c.state == CreatureState.WORKING
                || c.state == CreatureState.WANDERING) {
            c.state = CreatureState.WANDERING;
            c.work = 0f;
            c.targetTile = world.index((int) fromX, (int) fromY);
        }
    }

    /**
     * A força somada de quem está de outra facção ao alcance de combate: um
     * por pessoa, mais ou menos conforme o povo e o ferro.
     *
     * <p>Facção -1 não briga com ninguém, dos dois lados: é o valor de um
     * slot que ainda não recebeu facção, não uma facção que difere de
     * todas. Tratá-lo como inimigo faria uma criatura recém-nascida ser
     * hostil ao mundo inteiro por um instante.
     *
     * <p>Quem está procurando parceiro não briga, dos dois lados: a busca
     * por parceiro filtra por espécie e não por facção, e sem essa trégua
     * todo cortejo entre reinos viraria duelo. A medição da trégua está em
     * docs/decisoes/0006-poucos-reinos-contiguos.md.
     *
     * <p>Roda para toda criatura em todo passo, então só olha os quadrados
     * da {@link CreatureGrid} que o alcance toca, e compara distância ao
     * quadrado para não tirar raiz.
     */
    private float blowsAround(Creature c) {
        if (c.factionId < 0 || c.state == CreatureState.SEEKING_MATE || forces.stillsTheWar(c)) {
            return 0;
        }
        float range = config.combatRangeTiles;
        float rangeSquared = range * range;
        float blows = 0f;

        int lastColumn = grid.columnOf(c.x + range);
        int lastRow = grid.rowOf(c.y + range);
        for (int row = grid.rowOf(c.y - range); row <= lastRow; row++) {
            for (int column = grid.columnOf(c.x - range); column <= lastColumn; column++) {
                if (!grid.mayHoldOthers(column, row, c.factionId)) {
                    continue; // só gente do próprio reino: é quase todo quadrado
                }
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature other = pool.bySlot(s);
                    float dx = other.x - c.x;
                    float dy = other.y - c.y;
                    if (canFight(c, other) && dx * dx + dy * dy <= rangeSquared
                            && quarrel(c.factionId, other.factionId)) {
                        blows += other.species.striking * forceOf(other);
                    }
                }
            }
        }
        return blows;
    }

    /**
     * Encontra um parceiro para {@code c}.
     *
     * <p>Reaproveita o alvo anterior enquanto ele continuar vivo, disponível
     * e por perto; só varre a lista de novo quando o alvo se perde.
     *
     * <p>A varredura é linear sobre todas as criaturas vivas. É barata
     * porque só quem procura parceiro varre, e a maioria não procura: ver
     * docs/divida-tecnica.md.
     */
    private Creature resolveMate(Creature c) {
        if (c.targetMateSlot >= 0 && pool.isAlive(c.targetMateSlot)) {
            Creature previous = pool.bySlot(c.targetMateSlot);
            if (previous != c
                    && previous.species == c.species
                    && previous.state == CreatureState.SEEKING_MATE
                    && c.distanceTo(previous) <= config.mateSearchRadiusTiles) {
                return previous;
            }
        }

        Creature best = null;
        float bestDistance = Float.MAX_VALUE;

        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature other = pool.activeAt(i);
            if (other == c
                    || other.species != c.species
                    || other.state != CreatureState.SEEKING_MATE) {
                continue;
            }
            float distance = c.distanceTo(other);
            if (distance < bestDistance && distance <= config.mateSearchRadiusTiles) {
                best = other;
                bestDistance = distance;
            }
        }

        c.targetMateSlot = best == null ? -1 : best.slot();
        return best;
    }

    // ---------------------------------------------------------------- movimento

    /** @return {@code true} quando a criatura chegou ao centro do tile */
    boolean moveToTile(Creature c, int tile, float dt) {
        float targetX = tile % world.width() + 0.5f;
        float targetY = tile / world.width() + 0.5f;
        return moveToward(c, targetX, targetY, dt);
    }

    private boolean moveToward(Creature c, float targetX, float targetY, float dt) {
        float dx = targetX - c.x;
        float dy = targetY - c.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);

        if (distance <= config.arrivalDistanceTiles) {
            return true;
        }

        float stride =
                (c.speedTilesPerSecond > 0f ? c.speedTilesPerSecond
                        : config.speedTilesPerSecond) * dt
                        * (c.cargo == Works.Good.NONE ? 1f : LOADED_SPEED)
                        * c.species.pace * paceOf(c);
        if (customs.findWay(c.x, c.y, targetX, targetY, attacked(c))) {
            dx = customs.wayX() - c.x;
            dy = customs.wayY() - c.y;
            float way = (float) Math.sqrt(dx * dx + dy * dy);
            float part = stride >= way ? 1f : stride / way;
            moveTo(c, c.x + dx * part, c.y + dy * part);
            return false;
        }
        if (stride >= distance) {
            moveTo(c, targetX, targetY);
            return true;
        }
        dx /= distance;
        dy /= distance;
        if (distance > TRAIL_FROM_TILES && !(c.species.isPerson() && forces.isEmber(c.x + dx, c.y + dy))) {
            // Um caminho batido quase no rumo atrai: é assim que ele se firma.
            int ahead = wearAhead(c, dx, dy);
            int left = wearAhead(c, dx * TURN_COS - dy * TURN_SIN, dy * TURN_COS + dx * TURN_SIN);
            int right = wearAhead(c, dx * TURN_COS + dy * TURN_SIN, dy * TURN_COS - dx * TURN_SIN);
            if (Math.max(left, right) > ahead + TRAIL_PULL) {
                float sin = left >= right ? TURN_SIN : -TURN_SIN;
                float straight = dx;
                dx = dx * TURN_COS - dy * sin;
                dy = dy * TURN_COS + straight * sin;
            }
        }
        moveTo(c, c.x + dx * stride, c.y + dy * stride);
        return false;
    }

    /** A vila contra a qual este soldado marcha, ou {@link Villages#NONE}. */
    private int attacked(Creature c) {
        if (!c.soldier || c.factionId < 0) {
            return Villages.NONE;
        }
        int march = wars.marchOf(c.factionId);
        return march == Wars.NONE || wars.isRelief(march) ? Villages.NONE : wars.targetOf(march);
    }

    /** Quem nada não se atrasa na água, e quem voa, em chão nenhum. */
    private float paceOf(Creature c) {
        if (c.species == Species.GILLED && tileUnder(c).isWater()) {
            return SWIMMING_SPEED;
        }
        float ground = c.species == Species.FEATHERED ? Math.max(1f, paceAt(currentTile(c))) : paceAt(currentTile(c));
        return ground * spells.paceOf(c);
    }

    /** O chão ajuda ou atrapalha: caminho e ponte, rio a vau, neve funda. */
    private float paceAt(int tile) {
        boolean river = world.tileAtUnsafe(tile % world.width(), tile / world.width()) == TileType.RIVER;
        if (trails.levelAt(tile) == 2) {
            return river ? 1f : trails.isRoad(tile) ? ROAD_SPEED : TRAIL_SPEED;
        }
        return river ? waters.isWet(tile) ? RIVER_SPEED : 1f : climate.isDeepSnow(tile) ? SNOW_SPEED : 1f;
    }

    /** O quanto está gasto o chão um tile adiante; -1 onde não se anda. */
    private int wearAhead(Creature c, float dx, float dy) {
        int x = (int) (c.x + dx);
        int y = (int) (c.y + dy);
        return world.inBounds(x, y) && world.tileAtUnsafe(x, y).walkable()
                ? trails.wearAt(world.index(x, y)) : -TRAIL_PULL;
    }

    private boolean isOpenTo(Creature c, int tileX, int tileY) {
        return world.inBounds(tileX, tileY) && canStand(c.species, world.tileAtUnsafe(tileX, tileY))
                && (tileX == c.tileX() && tileY == c.tileY() || !customs.bars(c, tileX, tileY));
    }

    /** Desliza só quem perde pouco do passo: menos que isto, está de frente para a parede. */
    private static final float SLIDES = 0.3f;

    /**
     * Move a criatura, desde que o destino seja terreno caminhável.
     *
     * <p>Sem esta checagem as criaturas atravessariam o oceano em linha
     * reta ao perseguir um alvo do outro lado. Quando o passo é barrado, o
     * destino é descartado para que o próximo passo escolha outro caminho —
     * é o que evita que fiquem presas empurrando a costa para sempre.
     */
    private void moveTo(Creature c, float x, float y) {
        if (c.species.isPerson() && forces.turnsAside(c, x, y)) {
            x = forces.awayX();
            y = forces.awayY();
        }
        int tileX = (int) x;
        int tileY = (int) y;

        if (!isOpenTo(c, tileX, tileY)) {
            // Só a quina atrapalha: desliza por ela em vez de empacar.
            float byX = Math.abs(x - c.x);
            float byY = Math.abs(y - c.y);
            if (byX > byY * SLIDES && tileY != c.tileY() && isOpenTo(c, tileX, c.tileY())) {
                y = c.y;
                tileY = c.tileY();
            } else if (byY > byX * SLIDES && tileX != c.tileX() && isOpenTo(c, c.tileX(), tileY)) {
                x = c.x;
                tileX = c.tileX();
            } else {
                c.targetTile = -1;
                c.targetMateSlot = -1;
                return;
            }
        }
        if (tileX != c.tileX() || tileY != c.tileY()) {
            trails.tread(world.index(tileX, tileY));
        }
        c.x = x;
        c.y = y;
        grid.place(c);
    }

    /** Leva a criatura junto com o barco: o lugar dela é o do barco. */
    void ferry(Creature c, float x, float y) {
        c.x = x;
        c.y = y;
        grid.place(c);
    }

    /**
     * O chão virou água ou montanha embaixo da criatura: ela larga tudo e
     * vai, devagar, para a terra mais próxima. Se não houver nenhuma por
     * perto, fica onde está. Só um poder do jogador põe alguém nisso.
     */
    private void escape(Creature c, float dt) {
        escape(c, dt, grid);
    }

    void escape(Creature c, float dt, CreatureGrid grid) {
        c.targetTile = -1;
        c.targetMateSlot = -1;
        int shore = nearestWalkable(c.tileX(), c.tileY());
        if (shore < 0) {
            return;
        }
        float dx = shore % world.width() + 0.5f - c.x;
        float dy = shore / world.width() + 0.5f - c.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        float speed = c.speedTilesPerSecond > 0f ? c.speedTilesPerSecond : config.speedTilesPerSecond;
        float step = Math.min(1f, speed * ESCAPE_SPEED * dt / distance);
        c.x += dx * step;
        c.y += dy * step;
        grid.place(c);
    }

    /** O tile caminhável mais perto, em linha reta, ou -1 se não há por perto. */
    private int nearestWalkable(int centerX, int centerY) {
        int best = -1;
        int bestDistance = Integer.MAX_VALUE;
        // Um anel de raio r ainda pode ganhar enquanto r² for menor que o melhor.
        for (int r = 1; r <= ESCAPE_RADIUS_TILES && r * r < bestDistance; r++) {
            for (int dy = -r; dy <= r; dy++) {
                int stride = Math.abs(dy) == r ? 1 : 2 * r;
                for (int dx = -r; dx <= r; dx += stride) {
                    int x = centerX + dx;
                    int y = centerY + dy;
                    int distance = dx * dx + dy * dy;
                    if (distance < bestDistance && world.inBounds(x, y)
                            && world.tileAtUnsafe(x, y).walkable()) {
                        bestDistance = distance;
                        best = world.index(x, y);
                    }
                }
            }
        }
        return best;
    }

    private int currentTile(Creature c) {
        int x = clamp(c.tileX(), 0, world.width() - 1);
        int y = clamp(c.tileY(), 0, world.height() - 1);
        return world.index(x, y);
    }

    /** Terreno sob a criatura. Passa por {@link #currentTile} para
     *  herdar o mesmo corte de limites, em vez de repetir o clamp. */
    private TileType tileUnder(Creature c) {
        int tile = currentTile(c);
        return world.tileAtUnsafe(tile % world.width(), tile / world.width());
    }

    // ------------------------------------------------------------------ buscas

    /**
     * Procura comida em anéis quadrados crescentes ao redor do ponto.
     *
     * <p>Anéis, e não um quadrado inteiro varrido de uma vez, porque assim
     * o primeiro acerto é sempre o mais próximo e a busca termina cedo — no
     * caso comum, com comida ao redor, ela para no primeiro ou no segundo
     * anel e nunca chega perto do custo do raio inteiro.
     */
    /**
     * Raio de visão desta criatura, em tiles inteiros.
     *
     * <p>Pelo menos 1: um raio zero faria a criatura só enxergar o tile em
     * que já está, e o fenótipo nunca chega tão baixo — mas um arredondamento
     * infeliz num config futuro poderia.
     */
    private int visionOf(Creature c) {
        float raio = c.visionRadiusTiles > 0f ? c.visionRadiusTiles : config.searchRadiusTiles;
        return Math.max(1, Math.round(raio));
    }

    private int findFoodNear(int centerX, int centerY, int radius, Species species) {
        if (isEdibleTile(centerX, centerY, species == Species.GILLED)) {
            return world.index(centerX, centerY);
        }
        for (int r = 1; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                int found = edibleFrom(centerX, centerY, dx, -r, species);
                if (found >= 0) return found;
                found = edibleFrom(centerX, centerY, dx, r, species);
                if (found >= 0) return found;
            }
            for (int dy = -r + 1; dy <= r - 1; dy++) {
                int found = edibleFrom(centerX, centerY, -r, dy, species);
                if (found >= 0) return found;
                found = edibleFrom(centerX, centerY, r, dy, species);
                if (found >= 0) return found;
            }
        }
        return -1;
    }

    /** O que se come ali, se dá para ir em linha reta: o capim do outro lado do rio prendia quem tinha fome na margem. */
    private int edibleFrom(int fromX, int fromY, int dx, int dy, Species species) {
        return isEdibleTile(fromX + dx, fromY + dy, species == Species.GILLED) && goesStraight(fromX, fromY, dx, dy, species)
                ? world.index(fromX + dx, fromY + dy) : -1;
    }

    /** O arbusto com fruta mais perto, a poucos passos, ou -1. */
    private int berriesNear(int centerX, int centerY) {
        int best = -1;
        int bestDistance = BERRY_TILES * BERRY_TILES + 1;
        for (int y = Math.max(0, centerY - BERRY_TILES); y <= Math.min(world.height() - 1, centerY + BERRY_TILES); y++) {
            for (int x = Math.max(0, centerX - BERRY_TILES); x <= Math.min(world.width() - 1, centerX + BERRY_TILES); x++) {
                int distance = (x - centerX) * (x - centerX) + (y - centerY) * (y - centerY);
                if (distance < bestDistance && flora.isRipe(world.index(x, y))
                        && world.tileAtUnsafe(x, y).walkable() && !isOffLimits(world.index(x, y))) {
                    bestDistance = distance;
                    best = world.index(x, y);
                }
            }
        }
        return best;
    }

    private boolean isEdibleTile(int x, int y, boolean swims) {
        if (!world.inBounds(x, y) || !world.tileAtUnsafe(x, y).walkable()
                && !(swims && world.tileAtUnsafe(x, y) == TileType.SHALLOW_WATER)) {
            return false;
        }
        // Lavoura não é capim: quem tem fome espera a colheita.
        return foodMap.isEdible(world.index(x, y)) && works.placeAt(world.index(x, y)) != Works.Place.FIELD
                && !isOffLimits(world.index(x, y));
    }

    /** Embaixo de uma muralha ou na brasa de uma cratera não se come nem se passeia. */
    private boolean isOffLimits(int tile) {
        // Na fundação do mundo ainda não há costumes nem forças.
        return customs != null && customs.isStone(tile)
                || forces != null && forces.isEmber(tile % world.width() + 0.5f, tile / world.width() + 0.5f);
    }

    /** Tile caminhável sorteado perto do ponto, ou -1 se não houver nenhum. */
    int randomWalkableNear(int centerX, int centerY, int radius) {
        for (int attempt = 0; attempt < 12; attempt++) {
            int x = centerX + rng.range(-radius, radius);
            int y = centerY + rng.range(-radius, radius);
            if (world.inBounds(x, y) && world.tileAtUnsafe(x, y).isFirm() && !isOffLimits(world.index(x, y))) {
                return world.index(x, y);
            }
        }
        return -1;
    }

    // ------------------------------------------------------------- povoamento

    private void spawnInitialPopulation() {
        if (config.initialPopulation <= 0) {
            return;
        }

        int[] centreX = new int[config.initialFactions];
        int[] centreY = new int[config.initialFactions];
        int[] centreFaction = new int[config.initialFactions];
        int centres = placeFactionCentres(centreX, centreY, centreFaction);
        if (centres == 0) {
            return; // mundo sem terra firme: não há onde fundar nada
        }

        Species[] peoples = settlePeoples(centreX, centreY, centres);
        int spawned = 0;
        // A mesma gente em cada reino: um começo pequeno demais se acaba no primeiro minuto.
        int[] settled = new int[centres];
        int share = (config.initialPopulation + centres - 1) / centres;
        // Teto de tentativas: um mundo quase todo submerso não deve travar
        // o jogo procurando terra que não existe.
        int maxAttempts = config.initialPopulation * 200;

        for (int attempt = 0; attempt < maxAttempts && spawned < config.initialPopulation; attempt++) {
            int x = rng.nextInt(world.width());
            int y = rng.nextInt(world.height());

            if (!world.tileAtUnsafe(x, y).isFirm()) {
                continue;
            }
            // A facção é a do centro mais próximo: quem nasce vizinho de
            // alguém nasce compatriota dele. Ver placeFactionCentres.
            int centre = nearestCentre(x, y, centreX, centreY, centres);
            if (settled[centre] >= share) {
                continue;
            }
            settled[centre]++;
            // Idades e fomes iniciais espalhadas de propósito: uma população
            // inteira nascida no mesmo instante morreria de velhice junta e
            // o mundo pulsaria em ondas em vez de se estabilizar.
            // Fundador não tem de quem herdar: genoma sorteado inteiro. É
            // daqui que sai toda a variação genética do mundo — tudo que
            // nascer depois é recombinação disto, mais mutação.
            Creature c = spawnFounder(x, y, 0f);
            if (c == null) {
                break;
            }
            c.hunger = rng.range(0f, 0.35f);
            c.age = rng.range(0f, config.adultAgeSeconds * 1.5f);
            c.factionId = centreFaction[centre];
            factions.join(c.factionId);
            // Daqui em diante ninguém mais escolhe espécie: todo nascimento herda.
            c.species = peoples[centre];
            spawned++;
        }
    }

    /**
     * Um povo por reino, até acabarem os povos: o da água fica com o lugar
     * que tem mais raso em volta, o de baixo da terra com o que tem mais
     * serra, e os outros com o que sobrar, em ordem sorteada.
     */
    private Species[] settlePeoples(int[] centreX, int[] centreY, int centres) {
        Species[] peoples = new Species[centres];
        int first = rng.nextInt(Species.PEOPLE.length);
        if (centres >= 4) {
            giveBestPlace(Species.GILLED, peoples, centreX, centreY);
            giveBestPlace(Species.DELVER, peoples, centreX, centreY);
        }
        int next = first;
        for (int i = 0; i < centres; i++) {
            while (peoples[i] == null) {
                Species candidate = Species.PEOPLE[next++ % Species.PEOPLE.length];
                boolean placed = false;
                for (int j = 0; j < centres && next - first <= Species.PEOPLE.length; j++) {
                    placed |= peoples[j] == candidate;
                }
                peoples[i] = placed ? null : candidate;
            }
        }
        return peoples;
    }

    private void giveBestPlace(Species species, Species[] peoples, int[] centreX, int[] centreY) {
        int best = -1;
        int most = -1;
        for (int i = 0; i < peoples.length; i++) {
            int liked = 0;
            for (int dy = -PLACE_LOOK; dy <= PLACE_LOOK; dy++) {
                for (int dx = -PLACE_LOOK; dx <= PLACE_LOOK; dx++) {
                    int x = centreX[i] + dx;
                    int y = centreY[i] + dy;
                    TileType type = world.inBounds(x, y) ? world.tileAtUnsafe(x, y) : TileType.GRASSLAND;
                    liked += !type.walkable() && canStand(species, type) ? 1 : 0;
                }
            }
            if (peoples[i] == null && liked > most) {
                most = liked;
                best = i;
            }
        }
        peoples[best] = species;
    }

    /**
     * Escolhe onde ficam as capitais dos reinos e funda as facções.
     *
     * <p>Para cada centro, sorteia {@value #CENTRE_CANDIDATES} tiles
     * caminháveis e fica com o mais longe dos já escolhidos (melhor
     * candidato de Mitchell). Cada fundador entra no reino do centro mais
     * próximo em linha reta, o que dá regiões contíguas (Voronoi). Por quê:
     * docs/decisoes/0006-poucos-reinos-contiguos.md.
     *
     * @return quantos centros foram realmente colocados
     */
    private int placeFactionCentres(int[] centreX, int[] centreY, int[] centreFaction) {
        int wanted = Math.min(config.initialFactions, config.initialPopulation);
        int placed = 0;

        for (int i = 0; i < wanted; i++) {
            int bestX = -1;
            int bestY = -1;
            long bestSpacing = -1L;

            for (int candidate = 0; candidate < CENTRE_CANDIDATES; candidate++) {
                int x = -1;
                int y = -1;
                for (int attempt = 0; attempt < CENTRE_PLACEMENT_ATTEMPTS; attempt++) {
                    int tryX = rng.nextInt(world.width());
                    int tryY = rng.nextInt(world.height());
                    if (world.tileAtUnsafe(tryX, tryY).isFirm()) {
                        x = tryX;
                        y = tryY;
                        break;
                    }
                }
                if (x < 0) {
                    continue;
                }
                long spacing = spacingFrom(x, y, centreX, centreY, placed);
                if (spacing > bestSpacing) {
                    bestSpacing = spacing;
                    bestX = x;
                    bestY = y;
                }
            }

            if (bestX < 0) {
                break; // não achou terra firme; os centros já postos servem
            }
            centreX[placed] = bestX;
            centreY[placed] = bestY;
            centreFaction[placed] = factions.create(rng);
            // create() já conta o fundador que ainda não existe; o povoamento
            // chama join() para cada criatura, então descontamos aqui para a
            // contagem de membros bater com a população de verdade.
            factions.leave(centreFaction[placed]);
            placed++;
        }
        return placed;
    }

    /** Distância ao quadrado até o centro já escolhido mais próximo. */
    private static long spacingFrom(int x, int y, int[] centreX, int[] centreY, int placed) {
        if (placed == 0) {
            return Long.MAX_VALUE;
        }
        long nearest = Long.MAX_VALUE;
        for (int i = 0; i < placed; i++) {
            long dx = x - centreX[i];
            long dy = y - centreY[i];
            nearest = Math.min(nearest, dx * dx + dy * dy);
        }
        return nearest;
    }

    private static int nearestCentre(int x, int y, int[] centreX, int[] centreY, int centres) {
        int best = 0;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < centres; i++) {
            long dx = x - centreX[i];
            long dy = y - centreY[i];
            long distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    // ------------------------------------------------------ salvar e carregar

    /**
     * Escreve tudo que não dá para recalcular. O formato e a conferência do
     * arquivo são de {@link WorldSave}; por quê cada parte está aqui:
     * docs/decisoes/0010-formato-do-save.md.
     */
    void writeTo(java.io.DataOutput out) throws java.io.IOException {
        out.writeFloat(elapsedSeconds);
        out.writeFloat(timeSinceTerritoryRecompute);
        out.writeLong(births);
        out.writeLong(deathsByStarvation);
        out.writeLong(deathsByOldAge);
        out.writeLong(deathsByExternalDamage);
        out.writeLong(deathsByCombat);
        out.writeLong(rng.state());
        out.writeFloat(foodMap.regrowthPerSecond());
        for (float amount : foodMap.rawAmount()) {
            out.writeFloat(amount);
        }
        factions.writeTo(out);
        pool.writeTo(out);
        territory.writeTo(out);
        villages.writeTo(out);
        chronicle.writeTo(out, factions.factionCount());
        relations.writeTo(out);
        wars.writeTo(out);
        politics.writeTo(out);
        crowns.writeTo(out);
        out.writeLong(deathsByWolf);
        flora.writeTo(out);
        wildlife.writeTo(out);
        works.writeTo(out);
        trails.writeTo(out);
        out.writeLong(deathsByFire);
        fire.writeTo(out);
        climate.writeTo(out);
        forces.writeTo(out);
        laws.writeTo(out);
        writeBornGround(out);
        relations.peoples().writeTo(out, factions.factionCount());
        arrows.writeTo(out);
        waters.writeTo(out);
        waters.writeLines(out);
        trails.writeLoads(out);
        tales.writeTo(out);
        journeys.writeTo(out);
        crafts.writeTo(out);
        wars.treaties().writeTo(out);
        monsters.writeTo(out);
        spells.writeTo(out);
        summons.writeTo(out);
        customs.writeTo(out);
        boats.writeTo(out);
    }

    /** Só o que mudou desde o começo: quase todo tile é o mesmo. */
    private void writeBornGround(java.io.DataOutput out) throws java.io.IOException {
        int changed = 0;
        for (int tile = 0; tile < world.tileCount(); tile++) {
            changed += isAsBorn(tile) ? 0 : 1;
        }
        out.writeInt(changed);
        for (int tile = 0; tile < world.tileCount(); tile++) {
            if (!isAsBorn(tile)) {
                out.writeInt(tile);
                out.writeByte(world.bornTypeAt(tile).ordinal());
                out.writeFloat(world.bornElevationAt(tile));
            }
        }
    }

    private boolean isAsBorn(int tile) {
        return world.bornTypeAt(tile) == world.tileAtUnsafe(tile % world.width(), tile / world.width())
                && world.bornElevationAt(tile) == world.rawElevation()[tile];
    }

    private void readBornGround(java.io.DataInput in) throws java.io.IOException {
        for (int left = in.readInt(); left > 0; left--) {
            int tile = in.readInt();
            TileType type = TileType.byId(in.readByte());
            float height = in.readFloat();
            if (tile < 0 || tile >= world.tileCount() || type == TileType.LAVA || Float.isNaN(height)) {
                throw new java.io.IOException("chão do começo impossível no save: tile " + tile);
            }
            world.setBorn(tile, type, height);
        }
    }

    /**
     * Refaz uma simulação salva, na mesma ordem de {@link #writeTo}.
     *
     * <p>Não povoa e não sorteia nada: o sorteador volta ao estado em que
     * parou, e o mundo segue como se nunca tivesse sido fechado.
     *
     * @param version a versão do save; antes da 3 não havia vilas, e cada
     *                reino funda a sua agora; antes da 4, crônica, que
     *                começa em branco
     */
    Simulation(World world, CreatureConfig config, java.io.DataInput in, int version)
            throws java.io.IOException {
        config.validate();
        this.world = world;
        this.config = config;
        this.foodMap = new FoodMap(world);
        this.territory = new Territory(world, chronicle);
        this.villages = new Villages(world, chronicle, relations);
        this.crowns = new Crowns(villages, factions, chronicle);
        this.wars = new Wars(world, chronicle, relations, villages, factions, territory, crowns);
        this.politics = new Politics(villages, wars, relations, factions, chronicle, crowns);
        this.works = new Works(world, villages, territory);
        this.trails = new TrailMap(world);

        this.elapsedSeconds = in.readFloat();
        this.timeSinceTerritoryRecompute = in.readFloat();
        this.births = in.readLong();
        this.deathsByStarvation = in.readLong();
        this.deathsByOldAge = in.readLong();
        this.deathsByExternalDamage = in.readLong();
        this.deathsByCombat = in.readLong();
        this.rng = new Rng(in.readLong());
        foodMap.regrowthPerSecond(in.readFloat());
        float[] amount = foodMap.rawAmount();
        for (int i = 0; i < amount.length; i++) {
            amount[i] = in.readFloat();
        }
        factions.readFrom(in, version);
        politics.startNow(elapsedSeconds);
        this.pool = CreaturePool.readFrom(in, version, world.tileCount(), factions.factionCount());
        this.grid = new CreatureGrid(world.width(), world.height(), pool.capacity());

        // Os traços saem do genoma, então não vão no arquivo.
        for (int i = 0; i < pool.activeCount(); i++) {
            Phenotype.apply(pool.activeAt(i), config);
        }
        relations.peoples().update(pool, factions.factionCount());
        readKingdoms(in, version);
        if (version < 15) {
            villages.guessBuilders(pool);
        }
        this.flora = new FloraMap(world);
        if (version >= 8) {
            this.deathsByWolf = in.readLong();
            flora.readFrom(in);
            this.wildlife = Wildlife.readFrom(in, version, this);
            if (version >= 9) {
                works.readFrom(in, version);
                trails.readFrom(in);
            }
            if (version < 25) {
                villages.spreadOut(territory);
            }
            clearYards();
        } else {
            this.wildlife = new Wildlife(this, new CreaturePool(Math.max(1, config.maxAnimals)));
            bringNature();
        }
        this.crafts = new Crafts(this);
        this.labour = new Labour(this);
        this.fire = new Fire(this);
        if (version >= 10) {
            this.deathsByFire = in.readLong();
            fire.readFrom(in, version);
        }
        this.climate = new Climate(world, foodMap);
        if (version >= 12) {
            climate.readFrom(in, elapsedSeconds);
        } else {
            climate.begin(elapsedSeconds);
        }
        this.forces = new Forces(this);
        this.villages.waitWhere(tile -> forces.isEmber(tile % world.width() + 0.5f, tile / world.width() + 0.5f));
        if (version >= 13) {
            forces.readFrom(in, version);
        }
        world.rememberGround();
        if (version >= 14) {
            laws.readFrom(in);
            readBornGround(in);
        }
        this.arrows = new Arrows(this);
        if (version >= 15) {
            relations.peoples().readFrom(in, factions.factionCount());
            arrows.readFrom(in, factions.factionCount());
        }
        this.waters = new Waters(this);
        if (version >= 16) {
            waters.readFrom(in);
        } else {
            waters.begin();
        }
        this.tales = new Tales(this);
        this.journeys = new Journeys(this);
        if (version >= 17) {
            waters.readLines(in);
            trails.readLoads(in);
            tales.readFrom(in);
            journeys.readFrom(in);
        }
        if (version >= 18) {
            crafts.readFrom(in);
        }
        if (version >= 20) {
            wars.treaties().readFrom(in, elapsedSeconds);
        }
        if (version >= 22) {
            this.monsters = Monsters.readFrom(in, version, this);
        } else {
            this.monsters = new Monsters(this);
            monsters.startFrom(elapsedSeconds);
        }
        this.spells = new Spells(this);
        this.summons = new Summons(this);
        if (version >= 23) {
            spells.readFrom(in);
            summons.readFrom(in);
        } else {
            spells.startFrom(elapsedSeconds, forces.impacts());
            summons.startFrom(elapsedSeconds);
        }
        this.customs = new Customs(this);
        this.boats = new Boats(this);
        if (version >= 24) {
            customs.readFrom(in, version);
            boats.readFrom(in);
        } else {
            customs.startFrom();
        }
        climate.follow(waters);
        works.follow(waters);
        applyLaws();
    }

    private void readKingdoms(java.io.DataInput in, int version) throws java.io.IOException {
        if (version >= 3) {
            territory.readFrom(in, factions.factionCount());
            villages.readFrom(in, version, factions.factionCount());
            if (version >= 4) {
                chronicle.readFrom(in, version, elapsedSeconds, world.tileCount(), factions.factionCount());
                if (version >= 6) {
                    relations.readFrom(in, version, elapsedSeconds, factions.factionCount());
                    wars.readFrom(in, version, elapsedSeconds);
                }
                if (version >= 7) {
                    politics.readFrom(in, version);
                }
                if (version >= 11) {
                    crowns.readFrom(in, elapsedSeconds);
                } else {
                    chronicle.recallParents(pool);
                }
            } else {
                chronicle.startNow(elapsedSeconds);
            }
            return;
        }
        chronicle.startNow(elapsedSeconds);
        if (version == 2) {
            territory.skipVersion2(in, factions.factionCount());
        }
        villages.foundCapitals(pool, factions.factionCount(), elapsedSeconds);
        territory.update(villages);
    }
}
