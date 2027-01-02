package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * As vilas: onde ficam, de quem são e quantas casas têm.
 *
 * <p>Uma vez por segundo, {@link #update} olha quem mora perto de cada uma
 * e decide quatro coisas, sempre por causa de gente:
 *
 * <ul>
 *   <li>gente do mesmo reino junta, longe das outras vilas, <b>funda</b>;</li>
 *   <li>com moradores bastantes, a vila <b>ergue</b> mais uma casa;</li>
 *   <li>sem morador nenhum, ela <b>perde</b> uma casa de cada vez;</li>
 *   <li>cercada por mais inimigos do que defensores, é <b>tomada</b>.</li>
 * </ul>
 *
 * <p>A terra de um reino é a que cerca as vilas dele: quem cuida disso é
 * {@link Territory}. Nada aqui sorteia pelo sorteador da simulação: a mesma
 * gente nos mesmos lugares dá as mesmas vilas. Os prazos e o porquê estão
 * em docs/decisoes/0013-vilas-seguram-a-terra.md.
 *
 * <p>Uma vila é um número, de 0 a {@link #CAPACITY}; os dados ficam em
 * arrays, e o número de uma vila que acabou é reaproveitado.
 */
public final class Villages {

    /** Quantas vilas cabem no mundo ao mesmo tempo. */
    public static final int CAPACITY = 64;

    /** Nenhuma vila, ou nenhum reino. */
    public static final int NONE = -1;

    public static final int MAX_HOUSES = 14;

    /** Antes de as casas melhorarem uma a uma, era pela conta delas que mudavam todas. */
    private static final int OLD_WOOD_HOUSES = 4;
    private static final int OLD_STONE_HOUSES = 9;

    /** O que uma casa é. Quem a melhora é a gente: ver {@link Works}. */
    public static final int TENT = 0;
    public static final int WOOD_HOUSE = 1;
    /** A maior: de pedra se quem ergueu foi chifrudo, de madeira alta se foi orelhudo. */
    public static final int BIG_HOUSE = 2;

    /**
     * Menor distância entre duas vilas, em tiles. É maior que o alcance da
     * maior vila: por isso ninguém funda na terra dos outros.
     */
    static final int SPACING_TILES = 18;

    /** Até onde alguém conta como morador da vila mais próxima do seu reino. */
    static final int RESIDENT_TILES = 16;

    /** Gente junta para fundar, e o que é "junta". */
    static final int FOUNDERS = 5;
    static final int FIRST_VILLAGE_FOUNDERS = 2;
    static final int GATHERING_TILES = 8;

    static final int RESIDENTS_PER_HOUSE = 2;
    /** Mais uma obra ao mesmo tempo a cada tantos moradores. */
    private static final int RESIDENTS_PER_SITE = 4;
    static final int BUILD_SECONDS = 12;
    static final int REBUILD_SECONDS = 14;
    /** Antes do andaime, a ruína fica à vista: primeiro se olha o que caiu. */
    static final int RUBBLE_SECONDS = 4;
    static final int DECLINE_SECONDS = 25;

    /** Inimigos a mais que defensores, a que distância do centro e por quanto tempo. */
    static final int BESIEGERS = 2;
    static final int SIEGE_TILES = 7;
    static final int SIEGE_SECONDS = 12;
    /** Com o cerco apertando há tantos segundos, os moradores veem que perderam. */
    static final int HOPELESS_SECONDS = 4;

    /** Até onde um fato aconteceu "perto" de uma vila. */
    private static final int PLACE_TILES = 20;

    /** Até onde do centro cabe uma casa. */
    private static final int HOUSE_REACH = 7;
    /** A casa caída pode estar mais longe: se caiu a principal, o centro da vila mudou de lugar. */
    private static final int RUIN_REACH = 11;
    /** Entre uma casa e outra cabe uma rua. Só quando a terra aperta elas encostam mais. */
    private static final int STREET_TILES = 2;
    private static final int TIGHT_TILES = 1;
    private static final int SETTLED_HOUSES = 5;
    private static final int HALL_WIDE = 5;
    private static final int HALL_TALL = 3;

    private final World world;
    private final Chronicle chronicle;
    private final Relations relations;

    /** As obras de cada vila, {@link #SITES} vagas por vila: várias casas caídas sobem ao mesmo tempo. */
    public static final int SITES = 4;
    private final int[] rebuilding = new int[CAPACITY * SITES];
    private final int[] faction = new int[CAPACITY];
    private final int[] center = new int[CAPACITY];
    private final int[] houses = new int[CAPACITY];
    private final float[] foundedAt = new float[CAPACITY];
    private final int[] nameSeed = new int[CAPACITY];
    private final int[] buildSeconds = new int[CAPACITY];
    private final int[] declineSeconds = new int[CAPACITY];
    private final int[] siegeSeconds = new int[CAPACITY];
    private final int[] besieger = new int[CAPACITY];
    /** Há alguma vila caindo? Conta de uma vez por segundo. */
    private boolean anyFalling;

    /** É a capital do reino. Só deixa de ser se for tomada ou acabar. */
    private final boolean[] seat = new boolean[CAPACITY];

    /**
     * Como cada vila esvaziou: quem foi visto lá por último, se já se sabe o
     * que houve com essa pessoa, o quê, e as linhas da crônica que dizem isso.
     */
    private final long[] lastResident = new long[CAPACITY];
    private final boolean[] emptied = new boolean[CAPACITY];
    private final Chronicle.Cause[] emptiedBy = new Chronicle.Cause[CAPACITY];
    private final int[] emptiedBecause = new int[CAPACITY];
    private final int[] deserted = new int[CAPACITY];

    /**
     * O que cada vila perdeu desde a última conta da terra, para a terra que
     * mudar de dono saber por quê. {@code lossFaction} é {@link #NONE} se nada.
     */
    private final int[] lossFaction = new int[CAPACITY];
    private final int[] lossTile = new int[CAPACITY];
    private final int[] lossName = new int[CAPACITY];
    private final Chronicle.Cause[] lossCause = new Chronicle.Cause[CAPACITY];
    private final int[] lossBecause = new int[CAPACITY];

    /** De que vila é a casa de cada tile, ou {@link #NONE}. */
    private final byte[] houseOwner;
    private final byte[] houseLevel;
    /** O povo de quem ergueu a casa do tile, e o de cada vila. */
    private final byte[] builtBy;
    private final byte[] people = new byte[CAPACITY];
    private final int[] heads = new int[CAPACITY * Species.PEOPLE.length];
    private Works works;
    private final Ruins ruins;

    /** Contagens do segundo atual. */
    private final int[] residents = new int[CAPACITY];
    private final int[] guards = new int[CAPACITY];
    private final int[] foes = new int[CAPACITY];
    private final int[] foeVotes = new int[CAPACITY];
    private final int[] foeLeader = new int[CAPACITY];

    private int founded;
    private boolean mayExpand = true;
    private int version;

    public Villages(World world, Chronicle chronicle, Relations relations) {
        this.world = world;
        this.chronicle = chronicle;
        this.relations = relations;
        this.ruins = new Ruins(world.width(), world.tileCount());
        this.houseOwner = new byte[world.tileCount()];
        this.houseLevel = new byte[world.tileCount()];
        this.builtBy = new byte[world.tileCount()];
        Arrays.fill(houseOwner, (byte) NONE);
        Arrays.fill(faction, NONE);
        Arrays.fill(besieger, NONE);
        Arrays.fill(lossFaction, NONE);
        for (int v = 0; v < CAPACITY; v++) {
            forgetResidents(v);
        }
    }

    // --------------------------------------------------------------- consultas

    public boolean exists(int village) {
        return houses[village] > 0;
    }

    public int factionOf(int village) {
        return faction[village];
    }

    /** O tile da casa principal. */
    public int centerOf(int village) {
        return center[village];
    }

    public int housesOf(int village) {
        return houses[village];
    }

    public int residentsOf(int village) {
        return residents[village];
    }

    /** Gente do reino e do aliado dele a até 7 tiles do centro, na conta do último segundo. */
    int guardsOf(int village) {
        return guards[village];
    }

    /** O nome, em número: é o que distingue duas vilas que usaram o mesmo lugar. */
    public int nameSeedOf(int village) {
        return nameSeed[village];
    }

    /** Mais inimigos que defensores em volta: falta pouco para cair. */
    public boolean isUnderSiege(int village) {
        return siegeSeconds[village] > 0;
    }

    /** Os de casa já são menos que os de fora há segundos: ficar é morrer. */
    public boolean isFalling(int village) {
        return siegeSeconds[village] >= HOPELESS_SECONDS;
    }

    /** A vila do reino que está caindo a até tantos tiles do ponto, ou {@link #NONE}. */
    public int fallingNear(int factionId, float x, float y, float tiles) {
        if (!anyFalling) {
            return NONE; // quase sempre: a pergunta é feita por pessoa e por passo
        }
        for (int v = 0; v < CAPACITY; v++) {
            if (faction[v] == factionId && exists(v) && isFalling(v) && squaredDistance(v, x, y) <= tiles * tiles) {
                return v;
            }
        }
        return NONE;
    }

    private void lookForFalling() {
        anyFalling = false;
        for (int v = 0; v < CAPACITY; v++) {
            anyFalling |= exists(v) && isFalling(v);
        }
    }

    /** Em que segundo do mundo a vila foi fundada. */
    public float foundedAt(int village) {
        return foundedAt[village];
    }

    /** O que é a casa principal: {@link #TENT}, {@link #WOOD_HOUSE} ou {@link #BIG_HOUSE}. */
    public int stageOf(int village) {
        return houseLevel[center[village]];
    }

    /** O que é a casa do tile. */
    public int levelOf(int tile) {
        return houseLevel[tile];
    }

    /** A casa mais simples da vila, entre as piores que {@code level}, e a mais perto do centro. */
    int lowestHouse(int village, int level) {
        int width = world.width();
        int from = center[village];
        int best = NONE;
        int bestScore = Integer.MAX_VALUE;
        for (int y = Math.max(0, from / width - 2 * HOUSE_REACH);
                y <= Math.min(world.height() - 1, from / width + 2 * HOUSE_REACH); y++) {
            for (int x = Math.max(0, from % width - 2 * HOUSE_REACH);
                    x <= Math.min(width - 1, from % width + 2 * HOUSE_REACH); x++) {
                int tile = world.index(x, y);
                if (houseOwner[tile] != village || houseLevel[tile] >= level) {
                    continue;
                }
                int dx = x - from % width;
                int dy = y - from / width;
                int score = houseLevel[tile] * 10_000 + dx * dx + dy * dy;
                if (score < bestScore) {
                    bestScore = score;
                    best = tile;
                }
            }
        }
        return best;
    }

    /** Uma casa da vila, sempre a mesma para o mesmo número enquanto as casas não mudam. */
    public int houseFor(int village, long number) {
        int left = (int) (number % houses[village]);
        int width = world.width();
        int from = center[village];
        for (int y = Math.max(0, from / width - 2 * HOUSE_REACH);
                y <= Math.min(world.height() - 1, from / width + 2 * HOUSE_REACH); y++) {
            for (int x = Math.max(0, from % width - 2 * HOUSE_REACH);
                    x <= Math.min(width - 1, from % width + 2 * HOUSE_REACH); x++) {
                if (houseOwner[world.index(x, y)] == village && left-- == 0) {
                    return world.index(x, y);
                }
            }
        }
        return from;
    }

    /** O que sobrou das casas que caíram. */
    public Ruins ruins() {
        return ruins;
    }

    /** A casa do tile já foi mais do que é: a ruína embaixo dela poupa material. */
    boolean standsOnRuins(int tile) {
        return ruins.levelAt(tile) > houseLevel[tile];
    }

    /** De que povo era quem ergueu a casa do tile: a vila tomada guarda as casas de antes. */
    public Species builtBy(int tile) {
        return Species.PEOPLE[builtBy[tile]];
    }

    /** A casa do tile é de pedra ou de terra: não pega fogo. */
    public boolean isStone(int tile) {
        return houseLevel[tile] == BIG_HOUSE && builtBy(tile) == Species.HORNED
                || houseOwner[tile] != NONE && builtBy(tile) == Species.DELVER;
    }

    /** O povo da maior parte de quem mora na vila. */
    public Species peopleOf(int village) {
        return Species.PEOPLE[people[village]];
    }

    /** O reino forjou ferro nesta vila: a primeira vez vai para a crônica. */
    public void tellIron(int v) {
        if (faction[v] != NONE && !relations.peoples().knowsIron(faction[v])) { // a vila pode acabar com a peça na bancada
            relations.peoples().learnIron(faction[v]);
            chronicle.write(Chronicle.Kind.FIRST_IRON, Chronicle.Cause.FORGE, faction[v], center[v]).village =
                    nameSeed[v];
        }
    }

    /** Num save de antes de os povos construírem cada um do seu jeito, as casas ficam sendo de quem mora nelas. */
    public void guessBuilders(CreaturePool pool) {
        countPeople(pool);
        for (int tile = 0; tile < houseOwner.length; tile++) {
            if (houseOwner[tile] != NONE) {
                builtBy[tile] = people[houseOwner[tile]];
            }
        }
    }

    /** A tenda vira casa, e a casa, casa grande. */
    public void raiseHouse(int tile) {
        if (houseOwner[tile] != NONE && houseLevel[tile] < BIG_HOUSE) {
            houseLevel[tile]++;
            if (!isOnWater(tile)) {
                builtBy[tile] = people[houseOwner[tile]]; // sobre a água só fica a palafita que já havia
            }
            version++; // outro povo pode ter reformado a casa, e o quintal dela muda
            if (!standsOnRuins(tile)) {
                ruins.clear(tile);
            }
        }
    }

    /** As obras ocupam lugar: casa nova não vai em cima nem encostada. */
    void keepClearOf(Works works) {
        this.works = works;
    }

    /** Monta o texto a cada chamada: guarde, em vez de pedir por quadro. */
    public String nameOf(int village) {
        return FactionRegistry.villageName(nameSeed[village]);
    }

    /** A vila da casa que está no tile, ou {@link #NONE}. */
    public int villageAt(int tile) {
        return houseOwner[tile];
    }

    public int countOf(int factionId) {
        int total = 0;
        for (int v = 0; v < CAPACITY; v++) {
            if (exists(v) && faction[v] == factionId) {
                total++;
            }
        }
        return total;
    }

    /** Muda quando alguma casa ou algum dono muda: é quando redesenhar. */
    public int version() {
        return version;
    }

    /** A vila do reino mais perto do ponto, em linha reta, ou {@link #NONE}. */
    public int nearestOf(int factionId, float x, float y) {
        int best = NONE;
        float bestDistance = Float.MAX_VALUE;
        for (int v = 0; v < CAPACITY; v++) {
            if (exists(v) && faction[v] == factionId) {
                float distance = squaredDistance(v, x, y);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = v;
                }
            }
        }
        return best;
    }

    /** A vila do reino em que mora quem está no ponto, ou {@link #NONE}. */
    public int homeOf(int factionId, float x, float y) {
        int home = nearestOf(factionId, x, y);
        return home != NONE && squaredDistance(home, x, y) <= RESIDENT_TILES * RESIDENT_TILES ? home : NONE;
    }

    /** A capital do reino, ou {@link #NONE} se ele não tem vila. */
    public int capitalOf(int factionId) {
        for (int v = 0; v < CAPACITY; v++) {
            if (seat[v] && faction[v] == factionId && exists(v)) {
                return v;
            }
        }
        return NONE;
    }

    /** A capital {@code v} se perdeu: o reino, se ainda tem vila, escolhe outra e isso é escrito. */
    private void moveCapital(int v, int kingdom, Chronicle.Cause cause, int because) {
        seat[v] = false;
        int next = largestOf(kingdom);
        if (next != NONE) {
            seat[next] = true;
            Chronicle.Entry entry = chronicle.write(Chronicle.Kind.CAPITAL_MOVED, cause, kingdom, center[next]);
            entry.village = nameSeed[next];
            entry.amount = nameSeed[v];
            entry.because = because;
        }
    }

    /** O tile de um ponto do mundo. */
    int tileAt(float x, float y) {
        return world.index(Math.max(0, Math.min(world.width() - 1, (int) x)),
                Math.max(0, Math.min(world.height() - 1, (int) y)));
    }

    /** A vila com mais casas do reino, e entre iguais a mais antiga; ou {@link #NONE}. */
    private int largestOf(int factionId) {
        int best = NONE;
        for (int v = 0; v < CAPACITY; v++) {
            if (exists(v) && faction[v] == factionId && (best == NONE || houses[v] > houses[best]
                    || houses[v] == houses[best] && foundedAt[v] < foundedAt[best])) {
                best = v;
            }
        }
        return best;
    }

    float squaredDistanceBetween(int a, int b) {
        return squaredDistance(a, center[b] % world.width() + 0.5f, center[b] / world.width() + 0.5f);
    }

    /** O nome, em número, da vila a até 20 tiles do ponto; zero, se não há. */
    public int nameSeedNear(float x, float y) {
        int seed = 0;
        float best = PLACE_TILES * PLACE_TILES;
        for (int v = 0; v < CAPACITY; v++) {
            if (exists(v) && squaredDistance(v, x, y) < best) {
                best = squaredDistance(v, x, y);
                seed = nameSeed[v];
            }
        }
        return seed;
    }

    /** Distância ao quadrado do ponto ao meio da casa principal, em tiles. */
    public float squaredDistance(int village, float x, float y) {
        float dx = center[village] % world.width() + 0.5f - x;
        float dy = center[village] / world.width() + 0.5f - y;
        return dx * dx + dy * dy;
    }

    // --------------------------------------------------------------- um segundo

    /** Sem expansão, só funda vila quem não tem nenhuma. */
    public void allowExpansion(boolean allowed) {
        mayExpand = allowed;
    }

    /** Avança as vilas em um segundo. */
    public void update(CreaturePool pool, CreatureConfig config, Territory territory, float now) {
        dropLostHouses();
        countPeople(pool);
        for (int v = 0; v < CAPACITY; v++) {
            if (exists(v)) {
                noticeEmptiness(v);
                pressSiege(v);
                growOrDecline(v, territory, now);
            }
        }
        siteCount = 0;
        lookForFalling();
        foundWherePeopleGather(pool, config, now);
        java.util.Arrays.fill(grieving, false);
    }

    /** Casa não fica de pé na água nem dentro da montanha. */
    private void dropLostHouses() {
        int width = world.width();
        for (int tile = 0; tile < houseOwner.length; tile++) {
            if (houseOwner[tile] != NONE && !world.tileAtUnsafe(tile % width, tile / width).isFirm()
                    && !(isOnWater(tile) && builtBy(tile) == Species.GILLED)) {
                destroyHouse(tile, Chronicle.Cause.TERRAIN);
            }
        }
    }

    /** A casa está em cima do raso: uma palafita dos guelrudos. */
    public boolean isOnWater(int tile) {
        return world.tileAtUnsafe(tile % world.width(), tile / world.width()) == TileType.SHALLOW_WATER;
    }

    private void countPeople(CreaturePool pool) {
        Arrays.fill(residents, 0);
        Arrays.fill(heads, 0);
        Arrays.fill(guards, 0);
        Arrays.fill(foes, 0);
        Arrays.fill(foeVotes, 0);
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.factionId < 0) {
                continue;
            }
            int home = homeOf(c.factionId, c.x, c.y);
            if (home != NONE) {
                heads[home * Species.PEOPLE.length + c.species.people]++;
                if (residents[home]++ == 0) {
                    lastResident[home] = c.id;
                    emptied[home] = false;
                    deserted[home] = NONE;
                }
            }
            for (int v = 0; v < CAPACITY; v++) {
                if (exists(v) && squaredDistance(v, c.x, c.y) <= SIEGE_TILES * SIEGE_TILES) {
                    if (c.factionId == faction[v] || relations.allied(c.factionId, faction[v])) {
                        guards[v]++;
                    } else if (relations.hostile(c.factionId, faction[v])) {
                        foes[v]++;
                        voteForLeader(v, relations.bannerOf(c.factionId));
                    }
                }
            }
        }
        for (int v = 0; v < CAPACITY; v++) {
            people[v] = Peoples.most(heads, v, people[v]);
        }
    }

    /** No segundo em que a vila fica vazia, descobre o que houve com o último morador. */
    private void noticeEmptiness(int v) {
        if (residents[v] > 0 || emptied[v] || lastResident[v] == NONE) {
            return;
        }
        emptied[v] = true;
        Chronicle.Entry death = chronicle.justDied(lastResident[v]);
        emptiedBy[v] = death == null ? Chronicle.Cause.DEPARTURE : death.cause;
        emptiedBecause[v] = death == null ? NONE : death.id;
    }

    /** Vila nova, ou de dono novo: ainda não se viu ninguém morando nela. */
    private void forgetResidents(int v) {
        lastResident[v] = NONE;
        emptied[v] = false;
        emptiedBy[v] = Chronicle.Cause.UNKNOWN;
        emptiedBecause[v] = NONE;
        deserted[v] = NONE;
    }

    /** Voto da maioria: com mais de um inimigo no cerco, toma o mais numeroso. */
    private void voteForLeader(int v, int factionId) {
        if (foeVotes[v] == 0) {
            foeLeader[v] = factionId;
            foeVotes[v] = 1;
        } else {
            foeVotes[v] += foeLeader[v] == factionId ? 1 : -1;
        }
    }

    private void pressSiege(int v) {
        if (foes[v] - guards[v] < BESIEGERS || foeVotes[v] == 0) {
            siegeSeconds[v] = 0;
            besieger[v] = NONE;
            return;
        }
        if (besieger[v] != foeLeader[v]) {
            besieger[v] = foeLeader[v];
            siegeSeconds[v] = 0;
        }
        if (++siegeSeconds[v] >= SIEGE_SECONDS) {
            Chronicle.Entry entry = chronicle.write(Chronicle.Kind.VILLAGE_TAKEN,
                    Chronicle.Cause.SIEGE, besieger[v], center[v]);
            entry.other = faction[v];
            entry.village = nameSeed[v];
            entry.otherAmount = foes[v] - guards[v];
            noteLoss(v, Chronicle.Cause.SIEGE, entry.id);
            forgetResidents(v);
            int old = faction[v];
            faction[v] = besieger[v];
            if (seat[v]) {
                moveCapital(v, old, Chronicle.Cause.SIEGE, entry.id);
            }
            seat[v] = capitalOf(besieger[v]) == NONE;
            siegeSeconds[v] = 0;
            besieger[v] = NONE;
            residents[v] = foes[v];
            version++;
        }
    }

    /** A vila passa para o reino que ela mesma ajudou a fundar. */
    void secede(int v, int newFaction, Chronicle.Cause cause, int because) {
        noteLoss(v, cause, because);
        faction[v] = newFaction;
        seat[v] = capitalOf(newFaction) == NONE;
        siegeSeconds[v] = 0;
        besieger[v] = NONE;
        version++;
    }

    /** As obras em que alguém trabalha neste segundo, e quantos em cada uma; valem só até a próxima conta. */
    private final int[] sites = new int[CAPACITY];
    private final int[] hands = new int[CAPACITY];
    private int siteCount;
    private static final int SLOW_SECONDS = 5;
    /** E a casa caída, que todo mundo olha, menos ainda: andaime que sobe sozinho parece truque. */
    private static final int FALLEN_ALONE_SECONDS = 25;
    /** Com esta gente na obra, a casa caída sobe no dobro da pressa. */
    private static final int MANY_HANDS = 3;

    /** Mais uma pessoa a erguer a casa deste tile. Chamar antes de {@link #update}. */
    public void lendHand(int site) {
        for (int i = 0; i < siteCount; i++) {
            if (sites[i] == site) {
                hands[i]++;
                return;
            }
        }
        if (siteCount < sites.length) {
            sites[siteCount] = site;
            hands[siteCount++] = 1;
        }
    }

    /** O fogo está em cima desta obra: ela espera. Chamar depois de {@link #lendHand} e antes de {@link #update}. */
    public void holdBack(int site) {
        lendHand(site);
        for (int i = 0; i < siteCount; i++) {
            if (sites[i] == site) {
                hands[i] = -1;
            }
        }
    }

    private int handsAt(int site) {
        for (int i = 0; i < siteCount; i++) {
            if (sites[i] == site) {
                return hands[i];
            }
        }
        return 0;
    }

    /** As vilas que choram o que um meteoro acabou de levar. Como as mãos na obra, vale só até a próxima conta. */
    private final boolean[] grieving = new boolean[CAPACITY];

    /** Nesta vila ninguém ergue nada por enquanto: primeiro o susto e o luto. Chamar antes de {@link #update}. */
    public void grieve(int v) {
        grieving[v] = true;
    }

    /** O chão bem na frente da porta de uma casa, ou a própria casa: ali ninguém para. */
    public boolean isDoorstep(int tile) {
        return houseOwner[tile] != NONE || tile >= world.width() && houseOwner[tile - world.width()] != NONE;
    }

    /** Atrás de uma casa, ou de uma obra: quem para aqui some da vista. */
    public boolean isHidden(int tile) {
        int x = tile % world.width();
        int y = tile / world.width();
        for (int row = y + 1; row <= Math.min(world.height() - 1, y + HIDES_TILES); row++) {
            for (int column = Math.max(0, x - 1); column <= Math.min(world.width() - 1, x + 1); column++) {
                int front = world.index(column, row);
                if (houseOwner[front] != NONE || ruins.raisedAt(front) > RUBBLE_SECONDS || works != null && works.isTall(front)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A altura de uma casa desenhada, menos a de uma pessoa. */
    private static final int HIDES_TILES = 2;

    private void growOrDecline(int v, Territory territory, float now) {
        if (residents[v] == 0) {
            buildSeconds[v] = 0;
            if (++declineSeconds[v] >= DECLINE_SECONDS) {
                declineSeconds[v] = 0;
                if (deserted[v] == NONE && houses[v] > 1) {
                    tellDesertion(v);
                }
                destroyHouse(farthestHouse(v), Chronicle.Cause.EMPTINESS);
            }
            return;
        }
        declineSeconds[v] = 0;
        int wanted = Math.min(MAX_HOUSES, 1 + residents[v] / RESIDENTS_PER_HOUSE);
        // Casa que caiu, quem ficou reergue, mesmo sendo poucos, e depressa: o
        // lugar está escolhido, e parte do material, ali.
        boolean ruined = houses[v] < Math.min(MAX_HOUSES, 1 + 2 * residents[v]) && ruinFor(v, territory, 0) != NONE;
        clearSites(v);
        if (houses[v] >= wanted && !ruined || siegeSeconds[v] > 0) {
            buildSeconds[v] = 0;
            return;
        }
        if (ruined) {
            buildSeconds[v] = 0;
            raiseRuins(v, territory, now);
            return;
        }
        if (grieving[v] || smouldering) {
            return; // com ruína ainda em brasa, a vila espera por ela em vez de ir para outro canto
        }
        // O lugar já está escolhido, e a gente já se junta ali.
        int spot = nextSpot(v, territory);
        rebuilding[v * SITES] = spot;
        if (spot != NONE && handsAt(spot) <= 0 && (int) now % SLOW_SECONDS != 0) {
            return; // como na caída: sem gente na obra, ela quase não anda
        }
        if (++buildSeconds[v] >= BUILD_SECONDS) {
            buildSeconds[v] = 0;
            clearSites(v);
            if (spot >= 0) {
                addHouse(v, spot);
            }
        }
    }

    /** As casas caídas sobem juntas, a começar pelas do meio da vila: uma obra para cada punhado de gente. */
    private void raiseRuins(int v, Territory territory, float now) {
        int most = Math.min(SITES, 1 + residents[v] / RESIDENTS_PER_SITE);
        for (int k = 0; k < most; k++) {
            int site = ruinFor(v, territory, k);
            if (site == NONE) {
                break;
            }
            if (grieving[v]) {
                // Acabado o luto, tira-se o entulho e os andaimes sobem, um logo depois do outro.
                ruins.raise(site, Math.max(ruins.raisedAt(site), RUBBLE_SECONDS - 1 - k));
            }
            rebuilding[v * SITES + k] = site;
        }
        for (int k = 0; k < most && !grieving[v]; k++) {
            int site = rebuilding[v * SITES + k];
            if (site == NONE) {
                break;
            }
            int helping = handsAt(site);
            if (helping < 0) {
                continue; // arde encostado: primeiro o balde, depois o martelo
            }
            if (helping == 0 && (int) now % FALLEN_ALONE_SECONDS != 0) {
                continue;
            }
            ruins.raise(site, ruins.raisedAt(site) + (helping >= MANY_HANDS ? 2 : 1));
            if (ruins.raisedAt(site) >= REBUILD_SECONDS) {
                ruins.raise(site, 0);
                rebuilding[v * SITES + k] = NONE;
                addHouse(v, site);
            }
        }
        if (grieving[v]) {
            clearSites(v);
        }
    }

    private void clearSites(int v) {
        Arrays.fill(rebuilding, v * SITES, (v + 1) * SITES, NONE);
    }

    private static final float GRIEF_TILES = 26f;

    private boolean isNearGrief(float x, float y) {
        for (int v = 0; v < CAPACITY; v++) {
            if (grieving[v] && exists(v) && squaredDistance(v, x, y) < GRIEF_TILES * GRIEF_TILES) {
                return true;
            }
        }
        return false;
    }

    private void foundWherePeopleGather(CreaturePool pool, CreatureConfig config, float now) {
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.factionId < 0 || !c.isAdult(config)) {
                continue;
            }
            if (!mayExpand && countOf(c.factionId) > 0) {
                continue;
            }
            if (!world.tileAtUnsafe(c.tileX(), c.tileY()).isFirm()) {
                continue;
            }
            int tile = world.index(c.tileX(), c.tileY());
            if (isNearGrief(c.x, c.y)) {
                continue; // quem acabou de fugir do meteoro não funda vila na mata ao lado
            }
            boolean room = roomAround(c.x, c.y);
            // Quem está entre as ruínas recomeça nelas: o lugar que conta é o da ruína, não o dele.
            if (!room && (!ruins.areNear(tile) || ruins.nearest(tile, this) == NONE)) {
                continue;
            }
            int needed = nearestOf(c.factionId, c.x, c.y) == NONE ? FIRST_VILLAGE_FOUNDERS : FOUNDERS;
            int people = gatheredAround(pool, c);
            if (people < needed) {
                continue;
            }
            int ruin = ruins.nearest(tile, this);
            // Se nenhuma ruína serve de chão, a vila nasce ao lado e fica com o nome assim mesmo.
            int heir = ruin != NONE ? ruin : ruins.nearestToInherit(tile, this);
            int v = found(c.factionId, ruin != NONE ? ruin : tile, now);
            if (v == NONE) {
                return; // não cabe mais vila nenhuma no mundo
            }
            if (heir != NONE) {
                nameSeed[v] = ruins.nameAt(heir);
            }
            tellFounding(v, heir == NONE ? Chronicle.Cause.GATHERING : Chronicle.Cause.RUINS, c, people);
        }
    }

    /** Dá para recomeçar nesta ruína: chão firme, longe de outra vila, e um nome que ninguém usa. */
    boolean canRaise(int ruin) {
        int x = ruin % world.width();
        int y = ruin / world.width();
        return world.tileAtUnsafe(x, y).isFirm() && roomAround(x + 0.5f, y + 0.5f) && !isNamed(ruins.nameAt(ruin));
    }

    boolean isNamed(int name) {
        for (int v = 0; v < CAPACITY; v++) {
            if (exists(v) && nameSeed[v] == name) {
                return true;
            }
        }
        return false;
    }

    private boolean roomAround(float x, float y) {
        for (int v = 0; v < CAPACITY; v++) {
            if (exists(v) && squaredDistance(v, x, y) < SPACING_TILES * SPACING_TILES) {
                return false;
            }
        }
        return true;
    }

    /** Gente do mesmo reino em volta, contando a própria criatura. */
    private static int gatheredAround(CreaturePool pool, Creature c) {
        int people = 0;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature other = pool.activeAt(i);
            if (other.factionId == c.factionId
                    && Math.abs(other.x - c.x) <= GATHERING_TILES
                    && Math.abs(other.y - c.y) <= GATHERING_TILES) {
                people++;
            }
        }
        return people;
    }

    /**
     * Dá a cada reino vivo uma vila, onde ele tem mais gente junta. É o
     * começo de um mundo novo, e de um salvo antes de haver vilas.
     */
    public void foundCapitals(CreaturePool pool, int factionCount, float now) {
        for (int f = 0; f < factionCount; f++) {
            Creature best = null;
            int most = 0;
            for (int i = 0, n = pool.activeCount(); i < n; i++) {
                Creature c = pool.activeAt(i);
                if (c.factionId == f && world.tileAt(c.tileX(), c.tileY()).isFirm()) {
                    int people = gatheredAround(pool, c);
                    if (people > most) {
                        most = people;
                        best = c;
                    }
                }
            }
            if (best != null) {
                int v = found(f, world.index(best.tileX(), best.tileY()), now);
                if (v != NONE) {
                    tellFounding(v, Chronicle.Cause.WORLD_BEGAN, best, most);
                }
            }
        }
    }

    private void tellFounding(int v, Chronicle.Cause cause, Creature founder, int people) {
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.VILLAGE_FOUNDED, cause, faction[v], center[v]);
        entry.person = founder.id;
        entry.village = nameSeed[v];
        entry.amount = people;
        if (cause == Chronicle.Cause.WORLD_BEGAN) {
            entry.because = chronicle.foundingOf(faction[v]);
        }
    }

    private void tellDesertion(int v) {
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.VILLAGE_DESERTED,
                emptiedBy[v], faction[v], center[v]);
        entry.person = lastResident[v];
        entry.village = nameSeed[v];
        entry.because = emptiedBecause[v];
        deserted[v] = entry.id;
    }

    // ------------------------------------------------------------------- perdas

    private void noteLoss(int v, Chronicle.Cause cause, int because) {
        lossFaction[v] = faction[v];
        lossTile[v] = center[v];
        lossName[v] = nameSeed[v];
        lossCause[v] = cause;
        lossBecause[v] = because;
    }

    /**
     * A vila do reino, mais perto do tile, que perdeu casa ou dono desde a
     * última conta da terra, ou {@link #NONE}.
     */
    int lossNear(int factionId, int tile) {
        int best = NONE;
        int bestDistance = 0;
        for (int v = 0; v < CAPACITY; v++) {
            if (lossFaction[v] != factionId) {
                continue;
            }
            int dx = tile % world.width() - lossTile[v] % world.width();
            int dy = tile / world.width() - lossTile[v] / world.width();
            if (best == NONE || dx * dx + dy * dy < bestDistance) {
                best = v;
                bestDistance = dx * dx + dy * dy;
            }
        }
        return best;
    }

    /** A vila era deste reino na última conta da terra, e foi tomada ou se separou dele. */
    boolean leftKingdom(int v, int old) {
        return exists(v) && lossFaction[v] == old && faction[v] != old && lossName[v] == nameSeed[v];
    }

    Chronicle.Cause lossCauseOf(int loss) {
        return lossCause[loss];
    }

    int lossNameOf(int loss) {
        return lossName[loss];
    }

    int lossBecauseOf(int loss) {
        return lossBecause[loss];
    }

    /** A conta da terra foi feita: o que se perdeu daqui em diante é outra coisa. */
    void forgetLosses() {
        Arrays.fill(lossFaction, NONE);
    }

    // ------------------------------------------------------------------- casas

    /** @return a vila nova, ou {@link #NONE} se o mundo já tem o máximo */
    int found(int factionId, int tile, float now) {
        for (int v = 0; v < CAPACITY; v++) {
            if (exists(v)) {
                continue;
            }
            seat[v] = capitalOf(factionId) == NONE;
            people[v] = (byte) relations.peoples().of(factionId).people;
            faction[v] = factionId;
            center[v] = tile;
            foundedAt[v] = now;
            nameSeed[v] = scramble((int) world.seed() ^ (int) (world.seed() >>> 32), ++founded);
            buildSeconds[v] = 0;
            clearSites(v);
            declineSeconds[v] = 0;
            siegeSeconds[v] = 0;
            besieger[v] = NONE;
            residents[v] = 0;
            forgetResidents(v);
            addHouse(v, tile);
            return v;
        }
        return NONE;
    }

    private void addHouse(int v, int tile) {
        houseOwner[tile] = (byte) v;
        houseLevel[tile] = TENT;
        builtBy[tile] = people[v];
        houses[v]++;
        version++;
    }

    /**
     * Derruba a casa do tile, se houver. Se era a principal, outra toma o
     * lugar dela; se era a última, a vila acaba.
     *
     * @param cause o que a derrubou: vai para a crônica se a vila acabar
     * @return {@code true} se havia casa
     */
    public boolean destroyHouse(int tile, Chronicle.Cause cause) {
        return destroyHouse(tile, cause, NONE);
    }

    /** @param because a linha da crônica do que a derrubou, ou {@link #NONE} */
    public boolean destroyHouse(int tile, Chronicle.Cause cause, int because) {
        int v = houseOwner[tile];
        if (v == NONE) {
            return false;
        }
        houseOwner[tile] = (byte) NONE;
        houses[v]--;
        version++;
        if (cause != Chronicle.Cause.TERRAIN) {
            int left = isStone(tile) ? BIG_HOUSE : Math.min(WOOD_HOUSE, houseLevel[tile]);
            if (left == TENT && houses[v] > 0 && cause != Chronicle.Cause.EMPTINESS && cause != Chronicle.Cause.SIEGE) {
                left = WOOD_HOUSE; // a vila ficou: a tenda caída marca onde se ergue de novo
            }
            ruins.leave(tile, Math.max(left, ruins.levelAt(tile)), nameSeed[v]);
        }
        noteLoss(v, cause, cause == Chronicle.Cause.EMPTINESS ? deserted[v] : because);
        if (houses[v] == 0) {
            Chronicle.Entry entry = chronicle.write(Chronicle.Kind.VILLAGE_ENDED, cause, faction[v], tile);
            entry.village = nameSeed[v];
            entry.because = because;
            if (cause == Chronicle.Cause.EMPTINESS) {
                entry.person = lastResident[v];
                entry.because = deserted[v] != NONE ? deserted[v] : emptiedBecause[v];
            }
            lossBecause[v] = entry.id;
            int old = faction[v];
            faction[v] = NONE;
            if (seat[v]) {
                moveCapital(v, old, cause, entry.id);
            }
        } else if (center[v] == tile) {
            center[v] = nearestHouse(v, tile);
        }
        return true;
    }

    private int nearestHouse(int v, int from) {
        return pickHouse(v, from, -1);
    }

    private int farthestHouse(int v) {
        return pickHouse(v, center[v], 1);
    }

    /** A casa da vila mais longe ({@code sign} 1) ou mais perto (-1) do tile. */
    private int pickHouse(int v, int from, int sign) {
        int width = world.width();
        int best = NONE;
        int bestDistance = 0;
        for (int tile = 0; tile < houseOwner.length; tile++) {
            if (houseOwner[tile] != v) {
                continue;
            }
            int dx = tile % width - from % width;
            int dy = tile / width - from / width;
            int distance = sign * (dx * dx + dy * dy);
            if (best == NONE || distance > bestDistance) {
                best = tile;
                bestDistance = distance;
            }
        }
        return best;
    }

    /**
     * O lugar da próxima casa: uma ruína, se há; senão, o anel livre mais
     * perto do centro e, nele, um canto qualquer, para a vila não crescer em
     * fila.
     */
    private int nextSpot(int v, Territory territory) {
        // A casa tem três tiles de largura: a rua de verdade pede mais um. Faltando chão, o vão encolhe aos poucos.
        int roomy = nextSpot(v, territory, STREET_TILES + 1, STREET_TILES + 1);
        if (roomy == NONE) {
            roomy = nextSpot(v, territory, STREET_TILES, STREET_TILES + 1);
        }
        if (roomy == NONE) {
            roomy = nextSpot(v, territory, STREET_TILES, STREET_TILES);
        }
        // Só a vila nova se aperta: a que já tem casas para de crescer quando acaba o vão.
        return roomy != NONE || houses[v] >= SETTLED_HOUSES ? roomy : nextSpot(v, territory, TIGHT_TILES, TIGHT_TILES);
    }

    /** @param behind vão de cima para baixo: a casa é alta, e de perto demais uma tapa a porta da outra */
    private int nextSpot(int v, Territory territory, int apart, int behind) {
        int centerX = center[v] % world.width();
        int centerY = center[v] / world.width();
        int ruin = ruinFor(v, territory, 0);
        if (ruin != NONE) {
            return ruin;
        }
        boolean gilled = Species.PEOPLE[people[v]] == Species.GILLED;
        for (int r = apart + 1; r <= HOUSE_REACH; r++) {
            int best = NONE;
            int bestRoll = 0;
            for (int dy = -r; dy <= r; dy++) {
                int stride = Math.abs(dy) == r ? 1 : 2 * r;
                for (int dx = -r; dx <= r; dx += stride) {
                    int x = centerX + dx;
                    int y = centerY + dy;
                    if (Math.abs(dx) < (apart >= STREET_TILES ? HALL_WIDE : HALL_WIDE - 1) && Math.abs(dy) < HALL_TALL) {
                        continue; // em volta da casa principal fica o largo
                    }
                    if (!hasRoomForHouse(x, y, faction[v], territory, apart, behind) && !(gilled && hasRoomForStilts(x, y, territory))) {
                        continue;
                    }
                    int roll = scramble(nameSeed[v], world.index(x, y));
                    if (gilled && isOnWater(world.index(x, y))) {
                        roll |= 0x40000000; // a água primeiro
                        roll &= Integer.MAX_VALUE;
                    }
                    if (best == NONE || roll > bestRoll) {
                        best = world.index(x, y);
                        bestRoll = roll;
                    }
                }
            }
            if (best != NONE) {
                return best;
            }
        }
        return NONE;
    }

    /** Onde a vila ergue uma casa agora, numa ruína ou em terra livre, ou {@link #NONE}: uma por vaga. Refeito a cada segundo. */
    public int siteOf(int v, int slot) {
        return faction[v] < 0 ? NONE : rebuilding[v * SITES + slot];
    }

    /** Há quantos segundos se trabalha nesta obra. */
    private int workedAt(int v, int site) {
        return ruins.levelAt(site) != 0 ? ruins.raisedAt(site) : buildSeconds[v];
    }

    /** Quanto da casa já subiu, de 0 a 1. */
    public float raisedPart(int v, int site) {
        return Math.max(0f, Math.min(1f, (workedAt(v, site) - RUBBLE_SECONDS) / (float) (REBUILD_SECONDS - RUBBLE_SECONDS)));
    }

    /** A vila está a reerguer o que caiu. */
    public boolean hasFallenHouse(int v) {
        int site = rebuilding[v * SITES];
        return site != NONE && ruins.levelAt(site) > 0;
    }

    /** O entulho já saiu e o andaime está de pé. */
    public boolean isScaffolded(int v, int site) {
        return workedAt(v, site) >= RUBBLE_SECONDS;
    }

    /** A casa caída ainda tem entulho por tirar. */
    public boolean isRubble(int site) {
        return ruins.levelAt(site) != 0 && ruins.raisedAt(site) < RUBBLE_SECONDS;
    }

    /** Duas obras não se encostam: a segunda espera a primeira acabar. */
    private boolean isClearOfSites(int v, int x, int y, int slots) {
        for (int k = 0; k < slots; k++) {
            int other = rebuilding[v * SITES + k];
            if (other != NONE && Math.abs(other % world.width() - x) <= TIGHT_TILES
                    && Math.abs(other / world.width() - y) <= TIGHT_TILES) {
                return false;
            }
        }
        return true;
    }

    /** A ruína mais perto do meio da vila em que dá para erguer, fora as que já são obra nas vagas de antes de {@code slot}. */
    private int ruinFor(int v, Territory territory, int slot) {
        int best = NONE;
        smouldering = false;
        int bestDistance = Integer.MAX_VALUE;
        for (int dy = -RUIN_REACH; dy <= RUIN_REACH; dy++) {
            for (int dx = -RUIN_REACH; dx <= RUIN_REACH; dx++) {
                int x = center[v] % world.width() + dx;
                int y = center[v] / world.width() + dy;
                if (dx * dx + dy * dy < bestDistance && world.inBounds(x, y)
                        && ruins.levelAt(world.index(x, y)) != 0 && isClearOfSites(v, x, y, slot)
                        && hasRoomAgain(x, y, faction[v], territory)) {
                    if (embers.test(world.index(x, y))) {
                        smouldering = true;
                        continue;
                    }
                    best = world.index(x, y);
                    bestDistance = dx * dx + dy * dy;
                }
            }
        }
        return best;
    }

    /** Na última busca havia ruína em que não se pisa ainda, de tão quente. */
    private boolean smouldering;
    private java.util.function.IntPredicate embers = tile -> false;

    /** Diz onde o chão ainda queima o pé: ali nenhuma obra começa. */
    public void waitWhere(java.util.function.IntPredicate burning) {
        embers = burning;
    }

    /** A palafita: no raso, com terra do reino encostada, e com vão entre uma e outra. */
    private boolean hasRoomForStilts(int x, int y, Territory territory) {
        if (!world.inBounds(x, y) || !isOnWater(world.index(x, y)) || embers.test(world.index(x, y))) {
            return false;
        }
        boolean shore = false;
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                if (!world.inBounds(x + dx, y + dy)) {
                    continue;
                }
                if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && houseOwner[world.index(x + dx, y + dy)] != NONE) {
                    return false;
                }
                shore |= territory.ownerAt(x + dx, y + dy) >= 0;
            }
        }
        return shore;
    }

    /**
     * Num mundo salvo de antes das ruas, as casas ficavam coladas: as que têm
     * vizinha encostada se mudam para onde há vão, com o tamanho que tinham. A
     * principal não sai do lugar, nem as que não têm para onde ir.
     */
    public void spreadOut(Territory territory) {
        for (int tile = 0; tile < houseOwner.length; tile++) {
            int v = houseOwner[tile];
            if (v == NONE || tile == center[v] || isOnWater(tile) || !isCrowded(tile, v)) {
                continue;
            }
            houseOwner[tile] = (byte) NONE;
            int spot = nextSpot(v, territory, STREET_TILES, STREET_TILES);
            if (spot == NONE) {
                spot = nextSpot(v, territory, TIGHT_TILES, TIGHT_TILES);
            }
            int to = spot == NONE ? tile : spot;
            houseOwner[to] = (byte) v;
            houseLevel[to] = houseLevel[tile];
            builtBy[to] = builtBy[tile];
            version++;
        }
    }

    /** Há uma casa encostada nesta, ou ela está no largo em volta da principal? */
    private boolean isCrowded(int tile, int v) {
        int x = tile % world.width();
        int y = tile / world.width();
        for (int dy = -STREET_TILES; dy <= STREET_TILES; dy++) {
            for (int dx = -STREET_TILES; dx <= STREET_TILES; dx++) {
                if ((dx != 0 || dy != 0) && world.inBounds(x + dx, y + dy) && houseOwner[world.index(x + dx, y + dy)] != NONE) {
                    return true;
                }
            }
        }
        return Math.abs(x - center[v] % world.width()) < HALL_WIDE && Math.abs(y - center[v] / world.width()) < HALL_TALL;
    }

    /** A casa que caiu já cabia ali, com a roça e o depósito ao lado: só não volta se lhe tomaram o chão. */
    private boolean hasRoomAgain(int x, int y, int factionId, Territory territory) {
        int owner = territory.ownerAt(x, y); // sem as casas que caíram a terra encolhe: a que não é de ninguém ainda serve
        return world.tileAtUnsafe(x, y).isFirm() && (owner == factionId || owner == Territory.UNCLAIMED)
                && (works == null || !works.tookThePlace(x, y)) && isFarFromHouses(x, y, TIGHT_TILES, TIGHT_TILES);
    }

    /** Onde há muralha de pé ou subindo, e a beira dela. */
    public interface Walls {
        boolean crowds(int x, int y);
    }

    private Walls walls;

    public void setWalls(Walls walls) {
        this.walls = walls;
    }

    private boolean hasRoomForHouse(int x, int y, int factionId, Territory territory, int apart, int behind) {
        if (!world.inBounds(x, y) || !world.tileAtUnsafe(x, y).isFirm() || embers.test(world.index(x, y))
                || territory.ownerAt(x, y) != factionId || works != null && works.crowds(x, y)
                || walls != null && walls.crowds(x, y)) {
            return false;
        }
        return isFarFromHouses(x, y, apart, behind);
    }

    private boolean isFarFromHouses(int x, int y, int apart, int behind) {
        for (int dy = -behind; dy <= behind; dy++) {
            for (int dx = -apart; dx <= apart; dx++) {
                if (world.inBounds(x + dx, y + dy) && houseOwner[world.index(x + dx, y + dy)] != NONE) {
                    return false;
                }
            }
        }
        return true;
    }

    public static int scramble(int seed, int value) {
        int h = seed + value * 0x9E3779B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        h = (h ^ h >>> 13) * 0xC2B2AE35;
        return h ^ h >>> 16;
    }

    // ------------------------------------------------------ salvar e carregar

    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(founded);
        for (int v = 0; v < CAPACITY; v++) {
            out.writeByte(houses[v]);
            if (houses[v] == 0) {
                continue;
            }
            out.writeInt(faction[v]);
            out.writeInt(center[v]);
            out.writeFloat(foundedAt[v]);
            out.writeInt(nameSeed[v]);
            out.writeByte(buildSeconds[v]);
            for (int k = 0; k < SITES; k++) {
                out.writeInt(rebuilding[v * SITES + k]);
            }
            out.writeByte(declineSeconds[v]);
            out.writeByte(siegeSeconds[v]);
            out.writeInt(besieger[v]);
            out.writeInt(residents[v]);
            out.writeLong(lastResident[v]);
            out.writeBoolean(emptied[v]);
            out.writeByte(emptiedBy[v].ordinal());
            out.writeInt(emptiedBecause[v]);
            out.writeInt(deserted[v]);
            out.writeBoolean(seat[v]);
            out.writeByte(people[v]);
            for (int tile = 0; tile < houseOwner.length; tile++) {
                if (houseOwner[tile] == v) {
                    out.writeInt(tile);
                    out.writeByte(houseLevel[tile]);
                    out.writeByte(builtBy[tile]);
                }
            }
        }
        for (int v = 0; v < CAPACITY; v++) {
            out.writeInt(lossFaction[v]);
            if (lossFaction[v] != NONE) {
                out.writeInt(lossTile[v]);
                out.writeInt(lossName[v]);
                out.writeByte(lossCause[v].ordinal());
                out.writeInt(lossBecause[v]);
            }
        }
        ruins.writeTo(out);
    }

    /** @param version a do save: antes da 5, não se guardava quem saiu nem o que se perdeu */
    public void readFrom(DataInput in, int version, int factionCount) throws IOException {
        this.version++;
        founded = in.readInt();
        for (int v = 0; v < CAPACITY; v++) {
            houses[v] = in.readByte();
            if (houses[v] == 0) {
                continue;
            }
            require(houses[v] > 0 && houses[v] <= MAX_HOUSES, "casas " + houses[v]);
            faction[v] = in.readInt();
            require(faction[v] >= 0 && faction[v] < factionCount, "reino " + faction[v]);
            center[v] = in.readInt();
            foundedAt[v] = in.readFloat();
            nameSeed[v] = in.readInt();
            buildSeconds[v] = in.readByte();
            clearSites(v);
            for (int k = 0; k < (version >= 28 ? SITES : version >= 27 ? 1 : 0); k++) {
                int site = in.readInt();
                require(site >= NONE && site < houseOwner.length, "obra em " + site);
                rebuilding[v * SITES + k] = site;
            }
            declineSeconds[v] = in.readByte();
            siegeSeconds[v] = in.readByte();
            besieger[v] = in.readInt();
            require(besieger[v] >= NONE && besieger[v] < factionCount, "cerco de " + besieger[v]);
            residents[v] = in.readInt();
            if (version >= 5) {
                lastResident[v] = in.readLong();
                emptied[v] = in.readBoolean();
                emptiedBy[v] = Chronicle.Cause.VALUES[in.readByte()];
                emptiedBecause[v] = in.readInt();
                deserted[v] = in.readInt();
            }
            seat[v] = version >= 11 && in.readBoolean();
            people[v] = version >= 15 ? readPeople(in) : 0;
            for (int i = 0; i < houses[v]; i++) {
                int tile = in.readInt();
                require(tile >= 0 && tile < houseOwner.length && houseOwner[tile] == NONE, "casa em " + tile);
                houseOwner[tile] = (byte) v;
                houseLevel[tile] = version >= 9 ? in.readByte()
                        : (byte) (houses[v] >= OLD_STONE_HOUSES ? BIG_HOUSE
                        : houses[v] >= OLD_WOOD_HOUSES ? WOOD_HOUSE : TENT);
                require(houseLevel[tile] >= TENT && houseLevel[tile] <= BIG_HOUSE, "casa " + houseLevel[tile]);
                builtBy[tile] = version >= 15 ? readPeople(in) : 0;
            }
            require(center[v] >= 0 && center[v] < houseOwner.length && houseOwner[center[v]] == v,
                    "centro em " + center[v]);
        }
        for (int f = 0; version < 11 && f < factionCount; f++) {
            int capital = largestOf(f);
            if (capital != NONE) {
                seat[capital] = true;
            }
        }
        for (int v = 0; version >= 5 && v < CAPACITY; v++) {
            lossFaction[v] = in.readInt();
            if (lossFaction[v] != NONE) {
                lossTile[v] = in.readInt();
                lossName[v] = in.readInt();
                lossCause[v] = Chronicle.Cause.VALUES[in.readByte()];
                lossBecause[v] = in.readInt();
            }
        }
        if (version >= 13) {
            ruins.readFrom(in, version);
        }
        lookForFalling();
    }

    private static byte readPeople(DataInput in) throws IOException {
        byte who = in.readByte();
        require(who >= 0 && who < Species.PEOPLE.length, "povo " + who);
        return who;
    }

    private static void require(boolean condition, String what) throws IOException {
        if (!condition) {
            throw new IOException("vila impossível no save: " + what);
        }
    }
}
