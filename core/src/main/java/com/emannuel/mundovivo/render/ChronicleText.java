package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.Laws;
import com.emannuel.mundovivo.sim.Monsters;
import com.emannuel.mundovivo.sim.Spells;
import com.emannuel.mundovivo.sim.Summons;
import com.emannuel.mundovivo.sim.PlayerPowers;
import com.emannuel.mundovivo.sim.Crafts;
import com.emannuel.mundovivo.sim.Journeys;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.Tales;
import com.emannuel.mundovivo.sim.Waters;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.creature.Tool;
import com.emannuel.mundovivo.sim.faction.Aid;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Crowns;
import com.emannuel.mundovivo.sim.faction.Politics;
import com.emannuel.mundovivo.sim.genetics.Phenotype;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Treaties;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Transforma a {@link Chronicle} em frases: a página de uma pessoa, de um
 * reino ou do mundo.
 *
 * <p>Não usa libGDX, para ser testada sem tela. Aloca texto à vontade: só
 * roda quando há uma página aberta, no máximo uma vez por segundo.
 */
public final class ChronicleText {

    /** Uma página pronta para desenhar. */
    public static final class Page {
        public final String title;
        public final List<Line> lines = new ArrayList<>();

        public Page(String title) {
            this.title = title;
        }

        public void say(String text) {
            lines.add(new Line(text, false));
        }

        public void heading(String text) {
            lines.add(new Line(text, true));
        }

        private void number(String name, String value) {
            lines.add(new Line(name, value, 0f, false, Chronicle.NONE));
        }

        private void number(String name, int value) {
            number(name, Integer.toString(value));
        }

        /** Uma linha que abre a página de alguém. */
        private void link(String text, long person) {
            lines.add(new Line(text, person));
        }

        /**
         * Um botão da largura da página.
         *
         * @param detail uma linha menor embaixo; nula, sem ela
         */
        public void button(String text, String detail, Runnable tap) {
            lines.add(new Line(text, detail, null, 0f, tap));
        }

        /** Um botão com uma chave: {@code position} de 0, desligada, a 1. */
        private void toggle(String text, String detail, String state, float position, Runnable tap) {
            lines.add(new Line(text, detail, state, position, tap));
        }

        /** Uma nota de 1 a 10, com barra. */
        private void grade(String name, int value) {
            lines.add(new Line(name, value + " de 10", value / 10f, true, Chronicle.NONE));
        }

        /** Uma parte de um inteiro, com barra. */
        private void share(String name, float value) {
            lines.add(new Line(name, ChronicleText.percent(value), value, true, Chronicle.NONE));
        }

        /** Um número que é parte de um todo: ganha uma barra. */
        private void part(String name, long value, long whole, int kingdom) {
            lines.add(new Line(name, Long.toString(value), whole == 0L ? 0f : (float) value / whole,
                    kingdom == Chronicle.NONE, kingdom));
        }
    }

    public static final class Line {
        public final String text;
        public final boolean heading;

        /** O número, escrito à direita; nulo numa linha de texto. */
        final String value;

        /** A parte do todo, de 0 a 1, desenhada como barra; zero, sem barra. */
        final float share;

        /** Parte do número de cima: fica mais para dentro. */
        final boolean isPart;

        /** De que reino é a cor da barra, ou {@link Chronicle#NONE}. */
        final int kingdom;

        /** De quem é a página que o toque abre, ou {@link Chronicle#NONE}. */
        public final long person;

        /** O que o toque faz, se a linha é um botão; e a linha menor embaixo do nome dele. */
        public final Runnable tap;
        final String detail;

        Line(String text, boolean heading) {
            this(text, heading, null, 0f, false, Chronicle.NONE, Chronicle.NONE);
        }

        Line(String text, long person) {
            this(text, false, null, 0f, false, Chronicle.NONE, person);
        }

        Line(String text, String value, float share, boolean isPart, int kingdom) {
            this(text, false, value, share, isPart, kingdom, Chronicle.NONE);
        }

        private Line(String text, boolean heading, String value, float share, boolean isPart, int kingdom,
                     long person) {
            this.text = text;
            this.heading = heading;
            this.person = person;
            this.value = value;
            this.share = share;
            this.isPart = isPart;
            this.kingdom = kingdom;
            this.tap = null;
            this.detail = null;
        }

        private Line(String text, String detail, String state, float position, Runnable tap) {
            this.text = text;
            this.detail = detail;
            this.value = state;
            this.share = position;
            this.tap = tap;
            this.heading = false;
            this.isPart = false;
            this.kingdom = Chronicle.NONE;
            this.person = Chronicle.NONE;
        }
    }

    /** Linhas demais ninguém lê, e cada uma custa medir e desenhar. */
    static final int MAX_HISTORY_LINES = 80;
    static final int MAX_LIFE_LINES = 20;
    private static final int MAX_CHILDREN = 12;
    private static final int MAX_WITNESSED = 14;
    private static final int MAX_KINGS = 6;

    private final Simulation simulation;
    private final Chronicle chronicle;
    private final World world;
    private final WorldNumbers numbers;

    public ChronicleText(Simulation simulation) {
        this.simulation = simulation;
        this.chronicle = simulation.chronicle();
        this.world = simulation.world();
        this.numbers = new WorldNumbers(simulation);
    }

    // ---------------------------------------------------------------- páginas

    /** A vida de alguém, esteja viva ou não. */
    public Page personPage(long id) {
        Page page = new Page(nameOf(id));
        Creature c = livingCreature(id);
        if (c != null) {
            page.say(speciesOf(c.species) + (c.factionId >= 0 ? ", de " + kingdom(c.factionId) : ", sem reino"));
            page.say((c.isAdult(simulation.config()) ? "Adulto" : "Criança") + ", " + duration((int) c.age));
            page.say("Agora: " + doing(c) + (c.soldier && c.state != CreatureState.MARCHING
                    ? ", chamado para a guerra" : ""));
            addTool(page, c);
            page.say("Fome: " + percent(c.hunger) + ". Saúde: " + percent(c.health));
            addCrown(page, c);
        }

        List<Long> children = new ArrayList<>();
        int victims = 0;
        Entry birth = null;
        Entry death = null;
        List<Entry> events = new ArrayList<>();
        for (int i = 0; i < chronicle.lifeCount(); i++) {
            Entry entry = chronicle.life(i);
            if (!entry.involves(id)) {
                continue;
            }
            if (entry.kind == Chronicle.Kind.BIRTH) {
                if (entry.person == id) {
                    birth = entry;
                } else {
                    children.add(entry.person);
                }
            } else if (entry.person == id) {
                death = entry;
            } else {
                victims++;
            }
            events.add(entry);
        }
        for (int i = 0; i < chronicle.historyCount(); i++) {
            Entry entry = chronicle.history(i);
            // Quem começou a casa está em toda coroação dela, mas não a viveu.
            if (entry.kind == Chronicle.Kind.KING_CROWNED ? entry.person == id || entry.second == id
                    : entry.involves(id)) {
                events.add(entry);
            }
        }
        events.sort((a, b) -> Float.compare(b.time, a.time)); // a mais nova primeiro

        if (c == null && death != null) {
            page.say("Viveu " + duration(death.amount)
                    + (death.kingdom >= 0 ? " em " + kingdom(death.kingdom) : "") + " e morreu "
                    + deathCause(death) + " no ano " + WorldNumbers.year(death.time) + ".");
        }
        addFamily(page, id, c, birth, children);
        page.heading("O que viveu");
        if (victims > 0) {
            page.say("Mortes que causou em luta: " + victims);
        }
        for (Entry event : events) {
            page.say(dated(event));
        }
        if (birth == null) {
            // Só o livro cheio esquece. Pela idade sozinha não se sabe: no barco de pesca ninguém envelhece.
            page.say(chronicle.hasForgottenLives() && c != null && simulation.elapsedSeconds() - c.age > chronicle.startedAt() + 1f
                    ? "A crônica já esqueceu o nascimento."
                    : "Já estava aqui quando a crônica começou.");
        }
        addWitnessed(page, c, death, events);
        return page;
    }

    /** O que tem na mão, quanto ainda dura, e o que sabe fazer com ela. */
    private void addTool(Page page, Creature c) {
        if (!c.isAdult(simulation.config())) {
            return;
        }
        if (c.tool == Tool.NONE) {
            page.say("Não tem ferramenta: usa galho e pedra do chão.");
        } else {
            page.say(c.hasIron() ? "Ferramenta de ferro: trabalha bem mais depressa, fere mais e aguenta mais."
                    : "Ferramenta de pedra: trabalha um pouco mais depressa.");
            page.share("Quanto ainda dura", c.edge / c.tool.edge);
        }
        if (c.craft <= 0f) {
            return;
        }
        String learned = c.taughtBy == Chronicle.NONE ? "sem ninguém que ensinasse" : "com " + nameOf(c.taughtBy);
        if (c.craft >= 1f) {
            page.say("Sabe fazer ferramentas. Aprendeu " + learned + ".");
        } else {
            page.share("Aprende a fazer ferramentas, " + learned, c.craft);
        }
    }

    /** Se reina ou se é quem vem depois, e do que é capaz. */
    private void addCrown(Page page, Creature c) {
        Crowns crowns = simulation.crowns();
        if (c.factionId < 0) {
            return;
        }
        if (crowns.isKing(c)) {
            page.say("Reina em " + kingdom(c.factionId) + " há "
                    + duration((int) (simulation.elapsedSeconds() - crowns.reignsSince(c.factionId)))
                    + ". É da casa de " + nameOf(crowns.houseOf(c.factionId)) + ".");
            addSkills(page, c.factionId);
        } else if (crowns.heirOf(c.factionId, simulation.creatures(), simulation.config()) == c) {
            page.say("Se quem reina em " + kingdom(c.factionId) + " morrer agora, herda a coroa.");
        }
    }

    private void addSkills(Page page, int kingdom) {
        Crowns crowns = simulation.crowns();
        page.grade("Liderança: as vilas são mais leais", (int) crowns.skillOf(kingdom, Phenotype.LEADERSHIP));
        page.grade("Diplomacia: mais paciência, mais aliados", (int) crowns.skillOf(kingdom, Phenotype.DIPLOMACY));
        page.grade("Guerra: o reino apanha menos", (int) crowns.skillOf(kingdom, Phenotype.WAR));
    }

    /** De quem nasceu e quem nasceu dela, cada um com a sua página. */
    private void addFamily(Page page, long id, Creature c, Entry birth, List<Long> children) {
        long first = c != null ? c.firstParent : birth != null ? birth.second : Chronicle.NONE;
        long second = c != null ? c.secondParent : birth != null ? birth.third : Chronicle.NONE;
        if (first == Chronicle.NONE && second == Chronicle.NONE && children.isEmpty()) {
            return;
        }
        page.heading("Família");
        addParent(page, first);
        addParent(page, second);
        int siblings = 0;
        for (int i = 0; i < simulation.population(); i++) {
            Creature other = simulation.creatures().activeAt(i);
            siblings += other.id != id && (first != Chronicle.NONE && isParent(first, other)
                    || second != Chronicle.NONE && isParent(second, other)) ? 1 : 0;
        }
        if (siblings > 0) {
            page.say(count(siblings, "irmão vivo", "irmãos vivos"));
        }
        if (!children.isEmpty()) {
            page.say("Teve " + count(children.size(), "filho", "filhos")
                    + (children.size() > MAX_CHILDREN ? ". Os mais novos:" : ":"));
        }
        for (int i = 0; i < children.size() && i < MAX_CHILDREN; i++) {
            page.link(nameOf(children.get(i)) + ", " + fate(children.get(i)), children.get(i));
        }
    }

    private static boolean isParent(long parent, Creature c) {
        return c.firstParent == parent || c.secondParent == parent;
    }

    private void addParent(Page page, long parent) {
        if (parent == Chronicle.NONE) {
            return;
        }
        page.link("Nasceu de " + nameOf(parent) + ", " + fate(parent), parent);
        Creature alive = livingCreature(parent);
        Entry birth = alive != null ? null : chronicle.find(chronicle.birthOf(parent));
        long first = alive != null ? alive.firstParent : birth != null ? birth.second : Chronicle.NONE;
        long second = alive != null ? alive.secondParent : birth != null ? birth.third : Chronicle.NONE;
        if (first != Chronicle.NONE && second != Chronicle.NONE) {
            page.say("    que nasceu de " + nameOf(first) + " e " + nameOf(second));
        }
    }

    /** Se vive, e onde reina; ou quando e de que morreu. */
    private String fate(long id) {
        Creature alive = livingCreature(id);
        if (alive != null) {
            return simulation.crowns().isKing(alive) ? "que reina em " + kingdom(alive.factionId)
                    : alive.isAdult(simulation.config()) ? "que vive" : "ainda criança";
        }
        for (int i = 0; i < chronicle.lifeCount(); i++) {
            Entry entry = chronicle.life(i);
            if (entry.kind == Chronicle.Kind.DEATH && entry.person == id) {
                return "que morreu " + deathCause(entry) + " no ano " + WorldNumbers.year(entry.time);
            }
        }
        return "que já morreu";
    }

    /** O que o reino passou enquanto a pessoa vivia: a vida dela tem um tempo e um lugar. */
    private void addWitnessed(Page page, Creature c, Entry death, List<Entry> already) {
        int kingdom = c != null ? c.factionId : death != null ? death.kingdom : Chronicle.NONE;
        if (kingdom < 0) {
            return;
        }
        float until = c != null ? simulation.elapsedSeconds() : death.time;
        float from = until - (c != null ? c.age : death.amount);
        int shown = 0;
        for (int i = 0; i < chronicle.historyCount() && shown < MAX_WITNESSED; i++) {
            Entry entry = chronicle.history(i);
            if (entry.time >= from && entry.time <= until && entry.involvesKingdom(kingdom)
                    && isWorthTelling(entry.kind) && !already.contains(entry)) {
                if (shown++ == 0) {
                    page.heading("No tempo dela, em " + kingdom(kingdom));
                }
                page.say(dated(entry));
            }
        }
    }

    private static boolean isWorthTelling(Chronicle.Kind kind) {
        switch (kind) {
            case KINGDOM_FOUNDED:
            case KINGDOM_FELL:
            case VILLAGE_TAKEN:
            case VILLAGE_ENDED:
            case WAR_BEGAN:
            case WAR_ENDED:
            case ALLIANCE_MADE:
            case KING_CROWNED:
            case CAPITAL_MOVED:
            case WILDFIRE:
            case DISASTER:
            case FIRST_IRON:
            case MONSTER_CAME:
            case MONSTER_FELL:
            case MONSTER_LEFT:
            case MIX:
                return true;
            default:
                return false;
        }
    }

    public Page kingdomPage(int id) {
        FactionRegistry factions = simulation.factions();
        Page page = new Page(kingdom(id));
        if (factions.isExtinct(id)) {
            page.say("Este reino acabou.");
        } else {
            page.say(count(factions.memberCountOf(id), "pessoa", "pessoas") + ", "
                    + count(simulation.villages().countOf(id), "vila", "vilas") + ", "
                    + simulation.territory().tileCountOf(id) + " de terra");
        }
        if (!factions.isExtinct(id)) {
            page.say(wayOf(simulation.relations().peoples().of(id)));
        }
        int ally = simulation.relations().allyOf(id);
        if (ally >= 0) {
            page.say("Aliado de " + kingdom(ally) + " contra " + kingdom(simulation.relations().commonEnemyOf(id)));
        }
        for (int other = 0; other < factions.factionCount(); other++) {
            if (chronicle.atWar(id, other)) {
                page.say("Em guerra com " + kingdom(other));
            } else if (simulation.relations().atTruce(id, other) && !factions.isExtinct(other)
                    && !simulation.relations().allied(id, other)
                    && simulation.wars().treaties().between(id, other) == Treaties.NONE) { // o tratado diz isso embaixo
                page.say("Em trégua com " + kingdom(other));
            }
        }
        addMarches(page, id);
        String stock = stockOf(id);
        if (stock != null) {
            page.say(stock);
        }
        for (int other = 0; other < factions.factionCount(); other++) {
            if (other != id && !factions.isExtinct(id) && !factions.isExtinct(other)
                    && simulation.relations().wary(id, other)) {
                page.say("Estranha reino de outro povo: a gente dos dois briga ao se encontrar.");
                break;
            }
        }
        page.say("Nasceram " + chronicle.birthsOf(id) + ". " + deathsOf(id));
        addTreaties(page, id);
        addKings(page, id);
        addLoyalty(page, id);

        page.heading("História");
        addHistory(page, id);
        page.heading("Últimos nascimentos e mortes");
        int shown = 0;
        for (int i = 0; i < chronicle.lifeCount() && shown < MAX_LIFE_LINES; i++) {
            Entry entry = chronicle.life(i);
            if (entry.involvesKingdom(id)) {
                page.say(dated(entry));
                shown++;
            }
        }
        if (shown == 0) {
            page.say("Nada ainda.");
        }
        return page;
    }

    /** Quem reina, do que é capaz, quem vem depois e quem já reinou. */
    private void addKings(Page page, int id) {
        Crowns crowns = simulation.crowns();
        long king = crowns.kingOf(id);
        page.heading("Coroa");
        if (king != Chronicle.NONE) {
            page.link(nameOf(king) + " reina há "
                    + duration((int) (simulation.elapsedSeconds() - crowns.reignsSince(id)))
                    + ", da casa de " + nameOf(crowns.houseOf(id)), king);
            addSkills(page, id);
            Creature heir = crowns.heirOf(id, simulation.creatures(), simulation.config());
            if (heir != null) {
                page.link("Herdaria agora: " + nameOf(heir.id), heir.id);
            } else {
                page.say("Sem herdeiro: se morrer agora, reina quem melhor lidera, e começa outra casa.");
            }
        } else {
            page.say("Ninguém reina agora.");
        }
        int shown = 0;
        for (int i = 0; i < chronicle.historyCount() && shown < MAX_KINGS; i++) {
            Entry entry = chronicle.history(i);
            if (entry.kind == Chronicle.Kind.KING_CROWNED && entry.kingdom == id && entry.second != Chronicle.NONE) {
                if (shown++ == 0) {
                    page.say("Já reinaram:");
                }
                page.link(nameOf(entry.second) + ", por " + duration(entry.amount) + ", até o ano "
                        + WorldNumbers.year(entry.time), entry.second);
            }
        }
    }

    // ------------------------------------------------------------------- vila

    /** @param v uma vila que existe */
    public Page villagePage(int v) {
        Villages villages = simulation.villages();
        Works works = simulation.works();
        Page page = new Page(villages.nameOf(v));
        page.say("Vila de " + kingdom(villages.factionOf(v)) + ", com " + count(villages.residentsOf(v), "morador", "moradores")
                + " e " + count(villages.housesOf(v), "casa", "casas") + ", desde o ano "
                + WorldNumbers.year(villages.foundedAt(v)) + ".");
        if (simulation.journeys().hardshipOf(v) != Journeys.Hardship.NONE) {
            page.heading("Falta comida");
            page.say(hardship(simulation.journeys().hardshipOf(v))
                    + " Por isso ninguém corta lenha nem constrói: só se cuida da lavoura.");
        }
        page.heading("No depósito");
        page.part("Refeições", works.stockOf(v, Works.Good.MEAL), Works.roomFor(Works.Good.MEAL), Chronicle.NONE);
        page.part("Grão", works.stockOf(v, Works.Good.GRAIN), Works.roomFor(Works.Good.GRAIN), Chronicle.NONE);
        page.part("Madeira", works.stockOf(v, Works.Good.WOOD), Works.roomFor(Works.Good.WOOD), Chronicle.NONE);
        page.part("Pedra", works.stockOf(v, Works.Good.STONE), Works.roomFor(Works.Good.STONE), Chronicle.NONE);
        if (works.millOf(v) != Villages.NONE) {
            page.say("Moinho. " + millSentence(works.millStateOf(v)));
        }
        addWorkshop(page, v);
        addTravellers(page, villages.nameSeedOf(v));
        addTrades(page, villages.nameSeedOf(v));
        addMarks(page, v);
        addTales(page, v);
        return page;
    }

    /** Quem faz ferramentas, o que está na bancada, e por que ela parou. */
    private void addWorkshop(Page page, int v) {
        Works works = simulation.works();
        Crafts crafts = simulation.crafts();
        if (works.forgeOf(v) == Villages.NONE) {
            return;
        }
        page.heading("Na oficina");
        page.say("Guardadas: " + count(works.stockOf(v, Works.Good.IRON), "ferramenta", "ferramentas") + " de ferro e "
                + works.stockOf(v, Works.Good.FLINT) + " de pedra.");
        page.say(bench(v));
        Creature master = crafts.masterAt(v);
        Creature pupil = master == null ? null : crafts.apprenticeAt(v);
        if (master != null) {
            page.link(nameOf(master.id) + " está na bancada", master.id);
        }
        if (pupil != null) {
            page.link(nameOf(pupil.id) + " acompanha e aprende", pupil.id);
        }
        CreaturePool pool = simulation.creatures();
        boolean any = false;
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            if (c.craft >= 1f && c.factionId == simulation.villages().factionOf(v)
                    && simulation.villages().homeOf(c.factionId, c.x, c.y) == v) {
                any = true;
                if (c != master) {
                    page.link(nameOf(c.id) + " sabe fazer ferramentas", c.id);
                }
            }
        }
        if (!any) {
            page.say("Ninguém aqui sabe o ofício inteiro. Quem tenta sozinho erra mais e demora mais.");
        }
    }

    private String bench(int v) {
        Crafts crafts = simulation.crafts();
        String piece = crafts.pieceOf(v) == Works.Good.NONE ? "" : (crafts.pieceOf(v) == Works.Good.IRON
                ? "uma ferramenta de ferro, " : "uma ferramenta de pedra, ") + percent(crafts.progressOf(v)) + " pronta";
        switch (crafts.stateOf(v)) {
            case WORKING:     return piece.isEmpty() ? "Tem gente na bancada." : "Na bancada, " + piece + ".";
            case ENOUGH:      return "A bancada para: há ferramentas de sobra.";
            case NO_MATERIAL: return "A bancada para: falta pedra; ou, para o ferro, minério e lenha.";
            default:          return piece.isEmpty() ? "A bancada espera por quem a use."
                    : "Na bancada, " + piece + ", à espera de quem a termine.";
        }
    }

    private static String hardship(Journeys.Hardship why) {
        return why == Journeys.Hardship.NO_PATH ? "Há mais em outra vila amiga, mas nenhum caminho a pé até lá."
                : why == Journeys.Hardship.NOT_WORTH ? "Há mais em outra vila amiga, mas o caminho custa mais do que ela oferece."
                : "Nenhuma vila amiga tem mais.";
    }

    private void addTravellers(Page page, int name) {
        CreaturePool pool = simulation.creatures();
        boolean any = false;
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            int journey = simulation.journeys().of(c);
            if (journey == Journeys.NONE || simulation.journeys().homeNameOf(journey) != name
                    && simulation.journeys().goalNameOf(journey) != name) {
                continue;
            }
            if (!any) {
                page.heading("Na estrada");
                any = true;
            }
            page.link(nameOf(c.id) + " " + travelling(c, journey), c.id);
        }
    }

    private void addTrades(Page page, int name) {
        Journeys journeys = simulation.journeys();
        boolean any = false;
        for (int p = 0; p < journeys.pairCount(); p++) {
            int partner = journeys.partnerIn(p, name);
            if (partner == 0) {
                continue;
            }
            if (!any) {
                page.heading("Viagens com outras vilas");
                any = true;
            }
            page.say(FactionRegistry.villageName(partner) + ": " + count(journeys.tripsOf(p), "viagem", "viagens")
                    + (journeys.tripsOf(p) < Journeys.TRIPS_FOR_TRADE ? ""
                    : ". Trocam comida desde o ano " + WorldNumbers.year(journeys.tradeSince(p))));
        }
    }

    private void addMarks(Page page, int v) {
        Tales tales = simulation.tales();
        int houses = 0;
        int last = Tales.NONE;
        for (int i = 0; i < tales.markCount(); i++) {
            if (simulation.villages().villageAt(tales.markedTile(i)) == v) {
                houses++;
                last = last == Tales.NONE || tales.markedAt(i) > tales.markedAt(last) ? i : last;
            }
        }
        if (houses > 0) {
            page.heading("Marca da cheia");
            page.say(count(houses, "casa tem", "casas têm") + " na parede a marca de até onde a água subiu no ano "
                    + WorldNumbers.year(tales.markedAt(last)) + ". Ela veio do rio, " + where(tales.markDamTile(last)) + ".");
        }
    }

    private String where(int tile) {
        int near = simulation.villages().nameSeedNear(tile % world.width(), tile / world.width());
        return near == 0 ? "longe das vilas" : "perto de " + FactionRegistry.villageName(near);
    }

    /** O que a vila sabe do rio, e como soube. Outra pode contar diferente, e o jogo não diz quem tem razão. */
    private void addTales(Page page, int v) {
        page.heading("O que se conta aqui sobre o rio");
        boolean any = false;
        for (int i = 0; i < Tales.PER_VILLAGE; i++) {
            if (simulation.tales().eventOf(v, i) != Tales.NONE) {
                page.say(tale(v, i));
                any = true;
            }
        }
        if (!any) {
            page.say("Nada. Ninguém daqui viu, ouviu nem achou coisa estranha.");
        }
    }

    private String tale(int v, int i) {
        Tales tales = simulation.tales();
        int then = WorldNumbers.year(tales.happenedAt(v, i));
        int since = WorldNumbers.year(tales.learnedAt(v, i));
        String who = nameOf(tales.tellerOf(v, i));
        String place = where(tales.tileOf(v, i));
        switch (tales.wayOf(v, i)) {
            case HEARD:
                String source = FactionRegistry.villageName(tales.sourceOf(v, i));
                return "Ano " + since + ": " + who + " chegou de " + source + " e contou que, no ano " + then + ", "
                        + (tales.viewOf(v, i) == Tales.View.RAISED ? "a terra se ergueu no meio do rio, " + place
                        : tales.viewOf(v, i) == Tales.View.DRY ? "o rio de lá secou sem ninguém ver por quê"
                        : tales.viewOf(v, i) == Tales.View.FELL ? "a terra que tapava o rio cedeu, " + place
                        : "a água subiu até as casas") + ".";
            case FOUND:
                return "Ano " + since + ": " + who + (tales.viewOf(v, i) == Tales.View.FLOOD
                        ? " viu em outra vila a marca da água nas paredes. Ninguém daqui sabe como foi."
                        : " achou terra erguida no meio do rio, " + place + ". Ninguém daqui sabe desde quando.");
            default:
                switch (tales.viewOf(v, i)) {
                    case RAISED: return "Ano " + then + ": " + who + " viu a terra se erguer no meio do rio, " + place + ".";
                    case DRY:    return "Ano " + then + ": o rio daqui secou. Ninguém daqui viu por quê.";
                    case FELL:   return "Ano " + then + ": " + who + " viu a terra do rio ceder, " + place + ".";
                    default:     return "Ano " + then + ": a água subiu até as casas.";
                }
        }
    }

    // ------------------------------------------------------------------- água

    private static final String[] GATE_STATES = {"Fechada", "Um fio", "Metade", "Aberta"};

    /** O que se toca na água: um moinho de roda, uma barragem ou um ponto do rio. */
    public Page waterPage(int tile) {
        Works works = simulation.works();
        Works.Place place = works.placeAt(tile);
        if (place == Works.Place.WATERMILL || place == Works.Place.MILL) {
            return millPage(works.villageAt(tile));
        }
        int dam = simulation.waters().damNear(tile);
        return dam != Waters.NONE ? damPage(dam) : riverPage(tile);
    }

    /** Força e farinha em linhas separadas: a roda pode girar sem moer nada. */
    private Page millPage(int v) {
        Works works = simulation.works();
        boolean wheel = works.waterMillOf(v) != Villages.NONE;
        Page page = new Page((wheel ? "Moinho de roda de " : "Moinho de vento de ") + simulation.villages().nameOf(v));
        page.heading("Força");
        if (wheel) {
            int flow = simulation.waters().flowBeside(works.waterMillOf(v));
            page.part("Água que bate na roda", flow, Math.max(flow, 2 * Waters.WHEEL), Chronicle.NONE);
            page.say(flow >= Waters.WHEEL ? "Precisa de " + Waters.WHEEL + ": a roda gira."
                    : "Precisa de " + Waters.WHEEL + ": a roda está parada.");
        } else {
            page.say("O vento gira as pás. Não depende do rio.");
        }
        page.heading("Farinha");
        page.say(millSentence(works.millStateOf(v)));
        page.part("Grão no depósito", works.stockOf(v, Works.Good.GRAIN), Works.roomFor(Works.Good.GRAIN), Chronicle.NONE);
        page.part("Refeições prontas", works.stockOf(v, Works.Good.MEAL), Works.roomFor(Works.Good.MEAL), Chronicle.NONE);
        page.say("Moído, um punhado de grão dá duas refeições. Sem moer, dá uma.");
        return page;
    }

    private static String millSentence(Works.MillState state) {
        switch (state) {
            case WORKING:  return "Está moendo.";
            case NO_WATER: return "Parada: falta água na roda. A farinha pronta continua no depósito,"
                    + " e o grão é comido sem moer.";
            case NO_GRAIN: return "Parada: não há grão para moer.";
            case NO_ROOM:  return "Parada: não cabe mais refeição no depósito.";
            case NOBODY:   return "Parada: não há ninguém na vila.";
            default:       return "O moinho ainda está em obra.";
        }
    }

    private Page damPage(int dam) {
        Waters waters = simulation.waters();
        PlayerPowers powers = new PlayerPowers(simulation);
        Page page = new Page("Barragem");
        page.part("Água guardada", waters.storedIn(dam), Waters.RESERVOIR, Chronicle.NONE);
        page.say("A cada " + Waters.INTERVAL_SECONDS + " segundos:");
        page.number("Chega", waters.enteringAt(dam));
        page.number("Segue pelo rio", waters.leavingAt(dam));
        if (waters.newMouthOf(dam) != Waters.NONE || waters.spillingAt(dam) > 0) {
            page.number("Vai pelo leito novo", waters.spillingAt(dam));
        }
        int gate = waters.gateOf(dam);
        int passes = Waters.passing(gate);
        page.toggle("Comporta", passes < 0 ? "Passa tudo, e a represa esvazia"
                        : passes == 0 ? "Nada passa. Cheia, a água procura outra saída"
                        : "Passam até " + passes + ". Uma roda precisa de " + Waters.WHEEL,
                GATE_STATES[gate], gate / (Waters.GATES - 1f), () -> powers.turnGate(dam));
        page.button("Derrubar a barragem", "O rio volta ao leito antigo", () -> powers.breakDam(dam));
        addDrinkers(page, waters.damTile(dam));
        return page;
    }

    private Page riverPage(int tile) {
        Waters waters = simulation.waters();
        int flow = waters.flowAt(tile);
        Page page = new Page(waters.isPond(tile) ? "Água parada" : flow > 0 ? "Rio" : "Leito seco");
        if (flow > 0) {
            page.part("Água que passa", flow, Math.max(flow, 4 * Waters.WHEEL), Chronicle.NONE);
            page.say("É o que passa por aqui a cada " + Waters.INTERVAL_SECONDS + " segundos. Uma roda de moinho gira com "
                    + Waters.WHEEL + ".");
        } else if (!waters.isPond(tile)) {
            page.say("A água não chega mais até aqui. Dá para atravessar sem se molhar.");
        }
        addDrinkers(page, tile);
        return page;
    }

    /** Quem tira água antes deste ponto, e quem depende do que passa por ele. */
    private void addDrinkers(Page page, int tile) {
        for (int below = 0; below < 2; below++) {
            boolean any = false;
            for (int v = 0; v < Villages.CAPACITY; v++) {
                int intake = simulation.villages().exists(v) ? simulation.waters().intakeOf(v) : Waters.NONE;
                if (intake == Waters.NONE || !simulation.waters().leadsTo(below == 0 ? intake : tile, below == 0 ? tile : intake)
                        || below == 1 && simulation.waters().leadsTo(intake, tile)) {
                    continue;
                }
                if (!any) {
                    page.heading(below == 0 ? "Bebem daqui para cima" : "Dependem da água daqui");
                    any = true;
                }
                int kingdom = simulation.villages().factionOf(v);
                page.part(simulation.villages().nameOf(v) + ", de " + kingdom(kingdom),
                        simulation.waters().drunkBy(v), 10, kingdom);
                if (simulation.works().waterMillOf(v) != Villages.NONE) {
                    page.say(simulation.works().isMillTurning(v) ? "A roda do moinho gira" : "A roda do moinho está parada");
                }
            }
        }
    }

    /** O que a barragem faria, em uma linha para ler com o dedo na tela. */
    public static String planSentence(Waters.Plan plan) {
        switch (plan.refusal) {
            case NO_RIVER: return "Só num rio com água";
            case ALREADY:  return "Aqui já há uma barragem ou a represa dela";
            case TOO_MANY: return "O mundo não aguenta mais barragens: derrube uma";
            default:       break;
        }
        String text = plan.routeCount > 0 ? "A água abre um leito novo, e o rio abaixo seca" : "A represa enche e passa por cima do muro";
        if (plan.buildings > 0) {
            text += ". No caminho: " + count(plan.buildings, "construção", "construções");
        }
        return plan.wheels == 0 || plan.routeCount == 0 ? text
                : text + ". " + (plan.wheels == 1 ? "Para 1 roda" : "Param " + plan.wheels + " rodas");
    }

    private void addLoyalty(Page page, int id) {
        Villages villages = simulation.villages();
        int capital = villages.capitalOf(id);
        if (capital == Villages.NONE) {
            return;
        }
        page.heading("Lealdade das vilas");
        page.part(villages.nameOf(capital) + ", a capital", Math.round(simulation.politics().loyaltyOf(capital)),
                100, id);
        boolean unhappy = false;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (v != capital && villages.exists(v) && villages.factionOf(v) == id) {
                int loyalty = Math.round(simulation.politics().loyaltyOf(v));
                boolean low = loyalty <= Politics.BREAKING_POINT;
                unhappy |= low;
                page.part(villages.nameOf(v) + (low ? ", por um fio" : ""), loyalty, 100, id);
            }
        }
        page.say("Cai com fome, soldado que não volta, distância da capital em reino grande e coroa que mudou há pouco."
                + (!simulation.laws().isOn(Laws.Law.REVOLT) ? " A lei das revoltas está desligada: nenhuma rompe."
                : unhappy ? " Com " + (int) Politics.BREAKING_POINT + " ou menos a vila rompe, se tem gente para isso,"
                + " o reino não marcha e já se passaram 450 anos da última divisão." : ""));
    }

    /** O que está guardado nos depósitos do reino, ou nulo se não há nada. */
    private String stockOf(int kingdom) {
        int wood = 0;
        int stone = 0;
        int food = 0;
        int iron = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (simulation.villages().exists(v) && simulation.villages().factionOf(v) == kingdom) {
                wood += simulation.works().stockOf(v, Works.Good.WOOD);
                stone += simulation.works().stockOf(v, Works.Good.STONE);
                iron += simulation.works().stockOf(v, Works.Good.IRON);
                food += simulation.works().stockOf(v, Works.Good.GRAIN) + simulation.works().stockOf(v, Works.Good.MEAL);
            }
        }
        int bearers = 0;
        for (int i = 0; i < simulation.population(); i++) {
            Creature c = simulation.creatures().activeAt(i);
            bearers += c.hasIron() && c.factionId == kingdom ? 1 : 0;
        }
        return wood + stone + food + iron + bearers == 0 ? null
                : "Guardado nas vilas: " + wood + " de madeira, " + stone + " de pedra e " + food + " de comida"
                + (iron + bearers == 0 ? "" : ". De ferro: " + iron + " no depósito, e "
                + count(bearers, "pessoa leva", "pessoas levam"));
    }

    /** As marchas que saem do reino e as que vêm contra ele. */
    private void addMarches(Page page, int id) {
        Wars wars = simulation.wars();
        for (int m = 0; m < Wars.CAPACITY; m++) {
            boolean attacks = wars.attackerOf(m) == id;
            if (wars.attackerOf(m) == Wars.NONE || !attacks && wars.defenderOf(m) != id
                    && wars.callerOf(m) != id) {
                continue;
            }
            String army = count(wars.aliveIn(m), "soldado", "soldados");
            if (wars.phaseOf(m) == Wars.Phase.RETURNING) {
                if (attacks) {
                    page.say(army + " de volta para casa");
                }
            } else {
                String village = simulation.villages().nameOf(wars.targetOf(m));
                if (wars.callerOf(m) != Wars.NONE) {
                    page.say(army + (attacks ? "" : " de " + kingdom(wars.attackerOf(m))) + " em ajuda a "
                            + kingdom(wars.callerOf(m)) + (wars.isRelief(m) ? ", para defender " : ", para tomar ")
                            + village);
                    continue;
                }
                page.say(army + (attacks ? " contra " + village + ", de " + kingdom(wars.defenderOf(m))
                        : " de " + kingdom(wars.attackerOf(m)) + " contra " + village));
                int ally = simulation.relations().allyOf(id);
                String why = whyNot(wars.answerOf(m, attacks));
                // Se ele já veio em outra luta deste reino, a linha daquela marcha conta.
                if (ally != Wars.NONE && why != null
                        && (wars.marchOf(ally) == Wars.NONE || wars.callerOf(wars.marchOf(ally)) != id)) {
                    page.say(kingdom(ally) + ", aliado, não vem: " + why);
                }
            }
        }
    }

    /** O que o reino prometeu, a quem, até quando, quem garante, e quem ainda cumpre. */
    private void addTreaties(Page page, int id) {
        Treaties treaties = simulation.wars().treaties();
        int shown = 0;
        for (int t = 0; t < Treaties.CAPACITY; t++) {
            if (!treaties.exists(t) || treaties.debtorOf(t) != id && treaties.creditorOf(t) != id) {
                continue;
            }
            if (shown++ == 0) {
                page.heading("Tratados");
            }
            boolean owes = treaties.debtorOf(t) == id;
            int other = owes ? treaties.creditorOf(t) : treaties.debtorOf(t);
            String text = "Paz com " + kingdom(other) + " até o ano "
                    + WorldNumbers.year(treaties.signedAt(t) + Treaties.TERM_SECONDS) + ". "
                    + guarantee(treaties.guarantorOf(t)) + ".";
            if (treaties.paidIn(t) < treaties.owedIn(t)) {
                text += (owes ? " Entregou " : " Recebeu ") + treaties.paidIn(t) + " dos " + treaties.owedIn(t)
                        + " de comida; o resto, até o ano " + WorldNumbers.year(treaties.signedAt(t) + Treaties.PAY_SECONDS) + ".";
            } else if (treaties.owedIn(t) > 0) {
                text += owes ? " A comida que devia já foi entregue." : " A comida que esperava já chegou.";
            }
            long signer = treaties.signerOf(t, id);
            long king = simulation.crowns().kingOf(id);
            if (signer != Chronicle.NONE && king != Chronicle.NONE && signer != king) {
                text += " Quem assinou foi " + nameOf(signer) + "; hoje quem cumpre é " + nameOf(king) + ".";
            }
            page.say(text);
        }
    }

    private String guarantee(int guarantor) {
        return guarantor == Treaties.NONE ? "Ninguém garante" : kingdom(guarantor) + " garante";
    }

    /** Por que o aliado não vem; nulo se vem, ou se ainda não respondeu. */
    private static String whyNot(Aid.Answer answer) {
        switch (answer) {
            case BUSY:       return refusal(Cause.BUSY);
            case THREATENED: return refusal(Cause.THREATENED);
            case AT_PEACE:   return refusal(Cause.PEACE);
            case TOO_FAR:    return refusal(Cause.DISTANCE);
            case FEW:        return refusal(Cause.FEW);
            case NO_FOOD:    return refusal(Cause.HUNGER);
            default:         return null;
        }
    }

    private static String refusal(Cause cause) {
        switch (cause) {
            case BUSY:       return "o exército dele já marcha para outro lugar";
            case THREATENED: return "há inimigo contra ele também";
            case PEACE:      return "está em trégua com o outro lado";
            case DISTANCE:   return "a pé, chegaria depois do fim";
            case FEW:        return "tem pouca gente para mandar";
            case HUNGER:     return "falta comida guardada para a viagem";
            default:         return "causa desconhecida";
        }
    }

    /** O que se pediu ao aliado: {@code A a tomar a vila, de B}, ou {@code A a defender a vila contra B}. */
    private String favour(int caller, int foe, Entry e) {
        return kingdom(caller) + (e.second == Wars.DEFENDS ? " a defender " + village(e) + " contra " + kingdom(foe)
                : " a tomar " + village(e) + ", de " + kingdom(foe));
    }

    /** O que cada estação faz, na ordem de {@link Climate.Season}. */
    private static final String[] SEASON_MEANS = {
        "A neve derrete, e a comida cresce depressa.",
        "É quando a terra fria mais dá comida.",
        "As folhas mudam de cor, e a comida cresce no ritmo de sempre.",
        "Neva na terra fria e na amena, e a comida cresce devagar.",
    };

    static String season(Climate.Season season) {
        switch (season) {
            case SPRING: return "primavera";
            case SUMMER: return "verão";
            case AUTUMN: return "outono";
            default:     return "inverno";
        }
    }

    /**
     * O mundo em números, com causas de morte e reinos em barras.
     *
     * @param note uma linha a mais, no fim; nula, sem ela
     */
    public Page numbersPage(String note) {
        numbers.count();
        Page page = new Page("Ano " + numbers.year() + ": " + numbers.era());
        page.number("Tempo de jogo", playedTime(simulation.elapsedSeconds()));

        page.heading("O tempo agora");
        Climate climate = simulation.climate();
        Climate.Season season = climate.season();
        page.say((climate.daylight() < 0.5f ? "É noite de " : "É dia de ") + season(season) + ". "
                + SEASON_MEANS[season.ordinal()]);
        page.number("Anos até mudar de estação", 1 + (int) ((1f - climate.seasonProgress())
                * Climate.SEASON_SECONDS / WorldNumbers.YEAR_SECONDS));
        page.part("Terra com neve, em %", 100L * numbers.snowy / Math.max(1, numbers.land), 100, Chronicle.NONE);
        page.part("Terra debaixo de chuva, em %", 100L * numbers.rainy / Math.max(1, numbers.land), 100, Chronicle.NONE);

        int people = simulation.population();
        page.heading("Gente");
        page.number("Pessoas vivas", people);
        for (Species species : Species.PEOPLE) {
            page.part(speciesOf(species) + "s", numbers.heads[species.people], people, Chronicle.NONE);
        }
        page.part("Levam ferro", numbers.ironBearers, people, Chronicle.NONE);
        page.number("Nasceram", Long.toString(simulation.births()));
        long dead = simulation.deaths();
        page.number("Morreram", Long.toString(dead));
        page.part("de velhice", simulation.deathsByOldAge(), dead, Chronicle.NONE);
        page.part("de fome", simulation.deathsByStarvation(), dead, Chronicle.NONE);
        page.part("em luta", simulation.deathsByCombat(), dead, Chronicle.NONE);
        page.part("por lobos e outros bichos", simulation.deathsByWolf(), dead, Chronicle.NONE);
        page.part("no fogo", simulation.deathsByFire(), dead, Chronicle.NONE);
        page.part("por desastre, água ou sua mão", simulation.deathsByExternalDamage(), dead, Chronicle.NONE);

        page.heading("Reinos");
        FactionRegistry factions = simulation.factions();
        for (int f = 0; f < factions.factionCount(); f++) {
            if (!factions.isExtinct(f)) {
                page.part(kingdom(f), factions.memberCountOf(f), people, f);
            }
        }
        page.number("Já acabaram", factions.factionCount() - numbers.kingdoms);

        page.heading("Construções");
        page.number("Vilas", numbers.villages);
        page.number("Tendas", numbers.tents);
        page.number("Casas de madeira", numbers.woodHouses);
        page.number("Casas altas de madeira", numbers.tallHouses);
        page.number("Casas de pedra", numbers.stoneHouses);
        page.number("Moinhos", numbers.mills);
        page.number("Oficinas", numbers.forges);
        page.number("Lavouras, em pedaços de chão", numbers.fields);

        page.heading("Natureza");
        page.number("Árvores", numbers.trees);
        page.number("Cervos", simulation.wildlife().count(Species.DEER));
        page.number("Lobos", simulation.wildlife().count(Species.WOLF));
        for (Species species : Species.VALUES) {
            if (species.isAnimal() && species != Species.DEER && species != Species.WOLF) {
                page.number(pluralOf(species), simulation.wildlife().count(species));
            }
        }
        page.number("Chão em chamas", simulation.fire().count());
        if (note != null) {
            page.heading("Este aparelho");
            page.say(note);
        }
        return page;
    }

    /** As leis do mundo, cada uma com a sua chave. */
    public Page lawsPage() {
        Page page = new Page("Leis deste mundo");
        page.say("Toque para mudar. Vale na hora, só neste mundo, e dá para voltar atrás.");
        PlayerPowers powers = new PlayerPowers(simulation);
        for (Laws.Law law : LAW_ORDER) {
            int level = simulation.laws().levelOf(law);
            page.toggle(lawName(law), lawMeans(law, level), lawState(law, level),
                    (float) level / (Laws.levelsOf(law) - 1), () -> powers.changeLaw(law));
        }
        return page;
    }

    /** Primeiro as que mexem com cada pessoa, depois os reinos e a natureza. */
    private static final Laws.Law[] LAW_ORDER = {
        Laws.Law.HUNGER, Laws.Law.AGEING, Laws.Law.WAR, Laws.Law.WARINESS, Laws.Law.REVOLT, Laws.Law.ALLIANCE,
        Laws.Law.EXPANSION, Laws.Law.DISASTERS, Laws.Law.ANIMAL_BIRTHS, Laws.Law.GROWTH,
    };

    private static final String[] GROWTH_STATES = {"Parada", "Devagar", "Normal", "Depressa"};

    private static String lawState(Laws.Law law, int level) {
        return law == Laws.Law.GROWTH ? GROWTH_STATES[level] : level == 0 ? "Desligada" : "Ligada";
    }

    private static String lawName(Laws.Law law) {
        switch (law) {
            case HUNGER:        return "Fome";
            case AGEING:        return "Velhice";
            case WAR:           return "Guerra";
            case WARINESS:      return "Povos se estranham";
            case REVOLT:        return "Revoltas e divisões";
            case ALLIANCE:      return "Alianças";
            case EXPANSION:     return "Vilas novas";
            case DISASTERS:     return "Desastres sozinhos";
            case ANIMAL_BIRTHS: return "Filhotes de bicho";
            default:            return "Capim e mata";
        }
    }

    /** O que acontece no mundo com a lei como está. */
    private static String lawMeans(Laws.Law law, int level) {
        boolean on = level != 0;
        switch (law) {
            case HUNGER:
                return on ? "Gente e bicho precisam comer." : "Todos vivem satisfeitos, e ninguém morre de fome.";
            case AGEING:
                return on ? "Adulto envelhece e um dia morre." : "Adulto para na idade que tem. Criança ainda cresce.";
            case WAR:
                return on ? "Reinos marcham, lutam e tomam vilas." : "Os exércitos voltaram para casa. Ninguém luta.";
            case WARINESS:
                return on ? "Povos diferentes brigam ao se encontrar, e perdoam menos."
                        : "Povo não conta: só há luta entre reinos em guerra.";
            case REVOLT:
                return on ? "Vila infeliz ou longe demais deixa o reino." : "Nenhuma vila deixa o reino dela.";
            case ALLIANCE:
                return on ? "Reinos feridos pelo mesmo vizinho se unem." : "Nenhuma aliança nova. As que existem duram.";
            case EXPANSION:
                return on ? "Um reino funda vila onde a gente dele se junta." : "Só funda vila o reino que não tem nenhuma.";
            case DISASTERS:
                return on ? "Às vezes a natureza age sem você, e vulcão que dorme acorda."
                        : "Só acontece o que você soltar. Vulcão que dorme não acorda.";
            case ANIMAL_BIRTHS:
                return on ? "Cervos e lobos têm filhotes." : "Nenhum cervo ou lobo nasce mais.";
            default:
                return level == 0 ? "Nada cresce: a comida do chão acaba e não volta."
                        : level == 1 ? "Crescem na metade do ritmo." : level == 2 ? "Crescem no ritmo de sempre."
                        : "Crescem no dobro do ritmo.";
        }
    }

    private static String playedTime(float seconds) {
        int minutes = (int) (seconds / 60f);
        return minutes < 60 ? minutes + " min" : minutes / 60 + " h " + minutes % 60 + " min";
    }

    public Page worldPage() {
        Page page = new Page("História do mundo");
        addHistory(page, Chronicle.NONE);
        return page;
    }

    /** O que na história do mundo não é novidade: coroa que passa na família, e ofício que vai e vem. */
    private static boolean isOrdinary(Entry e) {
        return e.kind == Chronicle.Kind.KING_CROWNED && e.cause != Cause.CHOSEN
                || e.kind == Chronicle.Kind.CRAFT_LEARNED || e.kind == Chronicle.Kind.CRAFT_LOST;
    }

    /** As linhas do caderno da história; de um reino, ou de todos. */
    private void addHistory(Page page, int kingdom) {
        int shown = 0;
        for (int i = 0; i < chronicle.historyCount() && shown < MAX_HISTORY_LINES; i++) {
            Entry entry = chronicle.history(i);
            if (kingdom == Chronicle.NONE ? !isOrdinary(entry) : entry.involvesKingdom(kingdom)) {
                page.say(dated(entry));
                shown++;
            }
        }
        if (chronicle.startedAt() > 0f) {
            page.say(date(chronicle.startedAt()) + "  A crônica começa aqui: antes, o jogo não anotava.");
        }
    }

    // ----------------------------------------------------------------- frases

    private String dated(Entry entry) {
        return date(entry.time) + "  " + sentence(entry);
    }

    /** Um fato, com quem, onde e por quê. */
    String sentence(Entry e) {
        switch (e.kind) {
            case KINGDOM_FOUNDED:
                return e.other != Chronicle.NONE ? breakAway(e) : e.cause == Cause.PLAYER
                        ? nameOf(e.person) + ", que você criou, funda " + kingdom(e.kingdom) + " " + place(e) + "."
                        : kingdom(e.kingdom) + " surge com o mundo, " + place(e) + ".";
            case KINGDOM_FELL:
                return "Fim de " + kingdom(e.kingdom) + ": " + nameOf(e.person)
                        + ", a última pessoa, morre " + deathCause(e) + ", " + place(e) + ".";
            case VILLAGE_FOUNDED:
                return kingdom(e.kingdom) + (e.cause == Cause.RUINS ? " reergue " + village(e) + " das ruínas" : " funda "
                        + village(e) + " " + terrain(e.tile)) + ": "
                        + (e.amount == 1 ? "alguém morava ali." : e.amount + " pessoas viviam juntas ali.");
            case VILLAGE_TAKEN:
                return kingdom(e.kingdom) + " toma " + village(e) + " de " + kingdom(e.other)
                        + ": havia " + (e.otherAmount > 0 ? count(e.otherAmount, "inimigo", "inimigos")
                        + " a mais que defensores." : "mais inimigos que defensores.")
                        + (e.amount > 0 ? " Terra tomada: " + e.amount + "." : "");
            case VILLAGE_ENDED:
                return village(e) + ", de " + kingdom(e.kingdom) + ", acaba: " + villageEnd(e) + ".";
            case VILLAGE_DESERTED:
                return village(e) + ", de " + kingdom(e.kingdom) + ", fica vazia e perde casas: "
                        + lastResident(e) + ".";
            case LAND_TAKEN:
                return kingdom(e.kingdom) + " fica com " + e.amount + " de terra que era de "
                        + kingdom(e.other) + ": " + landLoss(e) + ".";
            case WAR_BEGAN:
                return e.cause == Cause.COMBAT
                        ? "Guerra entre " + sides(e) + ". Começou quando " + nameOf(e.person) + ", de "
                        + kingdom(e.kingdom) + ", morreu em luta com " + nameOf(e.second) + ", " + place(e) + "."
                        : kingdom(e.kingdom) + " declara guerra a " + kingdom(e.other) + ": " + motive(e) + ".";
            case WAR_ENDED:
                return (e.cause == Cause.FALL ? "Acaba a guerra entre " : "Paz entre ") + sides(e)
                        + ": " + peaceReason(e) + "."
                        + " Mortos: " + e.amount + " de " + kingdom(e.kingdom) + " e "
                        + e.otherAmount + " de " + kingdom(e.other) + ".";
            case MARCH_BEGAN:
                if (e.cause == Cause.ALLY) {
                    return count(e.amount, "pessoa", "pessoas") + " de " + kingdom(e.kingdom)
                            + (e.amount == 1 ? " marcha" : " marcham") + " para ajudar "
                            + favour(e.otherAmount, e.other, e) + ".";
                }
                return count(e.amount, "pessoa", "pessoas") + " de " + kingdom(e.kingdom)
                        + (e.amount == 1 ? " marcha" : " marcham") + " para tomar " + village(e)
                        + ", de " + kingdom(e.other) + ": " + urge(e.cause) + ".";
            case ALLY_REFUSED:
                return kingdom(e.kingdom) + " não vai ajudar " + favour(e.other, e.amount, e) + ": "
                        + refusal(e.cause) + ".";
            case TREATY_SIGNED:
                return sides(e) + " assinam um tratado de " + TREATY_YEARS + " anos"
                        + (e.cause == Cause.PLAYER ? ", por sua vontade" : "") + ". "
                        + (e.amount == 0 ? "" : kingdom(e.kingdom) + " matou mais, e devolve " + e.amount
                        + " de comida. ") + guarantee(e.otherAmount) + ".";
            case TREATY_ENDED:
                return "Acaba o prazo do tratado entre " + sides(e) + ". Foi cumprido até o fim.";
            case DEBT_PAID:
                return kingdom(e.kingdom) + " acaba de entregar a " + kingdom(e.other) + " os " + e.amount
                        + " de comida do tratado.";
            case TREATY_BROKEN:
                if (e.cause == Cause.UNPAID) {
                    return "Cai o tratado entre " + sides(e) + ": " + kingdom(e.kingdom) + " devia " + e.amount
                            + " de comida e entregou " + e.otherAmount + " no prazo.";
                }
                return kingdom(e.kingdom) + " rompe o tratado com " + kingdom(e.other) + ": " + urge(e.cause) + ". "
                        + (e.amount == Chronicle.NONE ? "Ninguém o garantia." : kingdom(e.amount)
                        + ", que o garantia, é chamado.");
            case GUARANTOR_CHANGED:
                String now = e.otherAmount == Chronicle.NONE ? "ninguém garante" : kingdom(e.otherAmount) + " garante";
                if (e.amount == Chronicle.NONE) {
                    return "Agora " + now + " o tratado entre " + sides(e) + ".";
                }
                return kingdom(e.amount) + (e.cause == Cause.FALL ? " deixou de existir" : " entrou em guerra")
                        + " e já não garante o tratado entre " + sides(e) + ". Agora " + now + ".";
            case MARCH_ENDED:
                Entry left = chronicle.find(e.because);
                if (left != null && left.kind == Chronicle.Kind.MARCH_BEGAN && left.cause == Cause.ALLY) {
                    return "A ajuda de " + kingdom(e.kingdom) + " a " + kingdom(left.otherAmount) + ", em "
                            + village(e) + ", acaba: " + helpEnd(e, left) + ".";
                }
                return "A marcha de " + kingdom(e.kingdom) + " contra " + village(e) + " desiste: "
                        + defeat(e) + ".";
            case ALLIANCE_MADE:
                return sides(e) + " se aliam contra " + kingdom(e.amount)
                        + ", que feriu os dois e tem bem mais gente que cada um.";
            case ALLIANCE_ENDED:
                return "Acaba a aliança entre " + sides(e) + " contra " + kingdom(e.amount) + ": "
                        + allianceEnd(e) + ".";
            case ANIMALS_GONE:
                return "Morre " + (e.cause == Cause.WOLF ? "caçado " : e.cause == Cause.HUNGER ? "de fome "
                        : e.cause == Cause.PLAYER ? "por sua mão " : "")
                        + "o último " + speciesOf(Species.VALUES[e.amount]).toLowerCase(java.util.Locale.ROOT)
                        + " do mundo, " + place(e) + ".";
            case WILDFIRE:
                return "Um incêndio que " + (e.cause == Cause.METEOR ? "um meteoro" : e.cause == Cause.LAVA ? "a lava"
                        : e.cause == Cause.MONSTER ? "um monstro" : "você")
                        + " acendeu queima " + burnt(e) + ", " + place(e) + ".";
            case DISASTER:
                return disaster(e) + " " + place(e) + ": " + toll(e) + ".";
            case MONSTER_CAME:
                return (e.cause == Cause.PLAYER ? "Você chama: " : "") + monsterComes(e) + monsterPlace(e) + ". "
                        + MONSTER_WAYS[e.amount];
            case MONSTER_FELL:
                return monsterFalls(e) + ", " + place(e) + monsterEnd(e) + ".";
            case MONSTER_LEFT:
                return MONSTER_LEAVES[e.amount] + ".";
            case MIX:
                return "Mistura, " + MIX_NAMES[e.amount] + ": " + MIX_TOLD[e.amount] + ", " + place(e) + ".";
            case TRUCE_IMPOSED:
                return "Você põe " + sides(e) + " em trégua por " + IMPOSED_YEARS + " anos.";
            case DAM_RAISED:
                return "Você ergue uma barragem no rio, " + place(e) + ".";
            case DAM_FELL:
                return (e.cause == Cause.PLAYER ? "Você derruba" : "Cai") + " a barragem " + place(e)
                        + ", e o rio volta ao leito antigo."
                        + (e.amount == 0 ? "" : " A água guardada, " + e.amount + ", desce de uma vez"
                        + (e.otherAmount == 0 ? "." : " e deixa marca em " + count(e.otherAmount, "casa", "casas") + "."));
            case WHEEL_STOPPED:
                return "Para a roda do moinho de " + village(e) + ": " + waterBlame(e) + ".";
            case WHEEL_TURNS:
                return "Volta a girar a roda do moinho de " + village(e) + ": a água chegou de novo.";
            case BRIDGE_BUILT:
                return nameOf(e.person) + " ergue uma ponte " + terrain(e.tile) + ", no caminho de " + village(e) + " a "
                        + FactionRegistry.villageName(e.amount) + ".";
            case BRIDGE_FELL:
                return (e.cause == Cause.LIGHTNING ? "Um raio seu derruba" : "Você derruba") + " a ponte " + place(e) + ".";
            case ROAD_MADE:
                return "De tanto uso, o caminho de " + village(e) + " a " + FactionRegistry.villageName(e.amount)
                        + " vira estrada: " + e.otherAmount + " passos.";
            case TRADE_BEGAN:
                return village(e) + " e " + FactionRegistry.villageName(e.amount) + " passam a trocar comida"
                        + (chronicle.find(e.because) == null ? "." : ": a roda de " + village(e) + " parou, e o grão se mói na outra.");
            case FAMILY_MOVED:
                return nameOf(e.person) + (e.otherAmount > 1 ? " e a família, " + e.otherAmount + " pessoas, deixam "
                        : " deixa ") + FactionRegistry.villageName(e.amount) + " e " + (e.otherAmount > 1 ? "vão" : "vai")
                        + " morar em " + village(e) + ": faltava comida" + wheelToo(e) + ".";
            case VILLAGE_SPARES:
                return "Falta comida em " + village(e) + wheelToo(e) + ". "
                        + (e.cause == Cause.NO_PATH ? "Há mais em outra vila, mas nenhum caminho a pé"
                        : e.cause == Cause.NOT_WORTH ? "Há mais em outra vila, mas o caminho custa mais do que ela oferece"
                        : "Nenhuma vila amiga tem mais") + ". Quem mora ali fica, e só cuida da lavoura.";
            case FIRST_IRON:
                return kingdom(e.kingdom) + " forja o primeiro ferro dele, em " + village(e)
                        + ". Quem o leva trabalha mais depressa e luta melhor.";
            case CRAFT_LEARNED:
                return nameOf(e.person) + " aprende a fazer ferramentas" + (e.cause == Cause.TAUGHT ? " com " + nameOf(e.second)
                        : " por conta própria") + ". Em " + village(e) + ", ninguém mais sabia.";
            case CRAFT_LOST:
                return village(e) + " não tem mais quem saiba fazer ferramentas: " + nameOf(e.person)
                        + (e.cause == Cause.DEPARTURE ? " foi morar em outra vila"
                        : chronicle.find(e.because) == null ? " morreu"
                        : " morreu " + deathCause(chronicle.find(e.because))) + " sem ter ensinado tudo a ninguém.";
            case LAW_CHANGED:
                return lawChange(e);
            case KING_CROWNED:
                return coronation(e);
            case CAPITAL_MOVED:
                Entry loss = chronicle.find(e.because);
                return village(e) + " passa a ser a capital de " + kingdom(e.kingdom) + ": "
                        + FactionRegistry.villageName(e.amount) + (e.cause != Cause.SIEGE ? " acabou"
                        : " foi tomada" + (loss == null ? "" : " por " + kingdom(loss.kingdom))) + ".";
            case BIRTH:
                return e.cause == Cause.PLAYER
                        ? "Você cria " + nameOf(e.person) + " " + place(e) + "."
                        : "Nasce " + nameOf(e.person) + " " + place(e) + ". Pais: "
                        + nameOf(e.second) + " e " + nameOf(e.third) + ".";
            case DEATH:
                return "Morre " + nameOf(e.person) + " " + deathCause(e) + ", " + place(e)
                        + ", com " + duration(e.amount) + ".";
            default:
                throw new IllegalStateException("fato sem frase: " + e.kind);
        }
    }

    /** Quem passa a reinar, no lugar de quem, e por que foi essa pessoa. */
    private String coronation(Entry e) {
        String who = nameOf(e.person);
        if (e.second == Chronicle.NONE) {
            return who + " passa a reinar em " + kingdom(e.kingdom) + ": é quem melhor lidera ali.";
        }
        Entry death = chronicle.find(e.because);
        String end = nameOf(e.second) + (death == null ? " morreu" : " morreu " + deathCause(death))
                + ", depois de reinar por " + duration(e.amount);
        if (e.cause == Cause.CHOSEN) {
            return who + ", quem melhor lidera em " + kingdom(e.kingdom) + ", passa a reinar e começa outra casa. "
                    + end + ", sem família que herdasse.";
        }
        return who + ", " + (e.cause == Cause.CHILD ? "filho" : "irmão") + " de " + nameOf(e.second)
                + ", herda a coroa de " + kingdom(e.kingdom) + ". " + end + ".";
    }

    private static final int IMPOSED_YEARS = WorldNumbers.year(Wars.IMPOSED_TRUCE_SECONDS);
    private static final int TREATY_YEARS = WorldNumbers.year(Treaties.TERM_SECONDS);

    private static String lawChange(Entry e) {
        Laws.Law law = Laws.Law.VALUES[e.amount];
        String name = lawName(law).toLowerCase(Locale.ROOT);
        return law == Laws.Law.GROWTH
                ? "Você muda o ritmo de " + name + " para: " + GROWTH_STATES[e.otherAmount].toLowerCase(Locale.ROOT) + "."
                : (e.otherAmount == 0 ? "Você desliga a lei: " : "Você liga a lei: ") + name + ".";
    }

    private static String disaster(Entry e) {
        if (e.second == Chronicle.BY_PLAYER) {
            switch (e.cause) {
                case METEOR:  return "Um meteoro seu cai";
                case TORNADO: return "Um tornado seu passa";
                case QUAKE:   return "A terra treme por sua mão";
                default:      return "Um vulcão entra em erupção por sua mão";
            }
        }
        switch (e.cause) {
            case METEOR:  return "Um meteoro cai";
            case TORNADO: return "Um tornado passa";
            case QUAKE:   return "A terra treme";
            default:      return "Um vulcão entra em erupção";
        }
    }

    /** O que o desastre levou até agora. */
    private static String toll(Entry e) {
        String dead = count(e.amount, "pessoa morre", "pessoas morrem");
        String houses = count(e.otherAmount, "casa cai", "casas caem");
        return e.amount + e.otherAmount == 0 ? "ninguém morre, e nenhuma casa cai"
                : e.otherAmount == 0 ? dead : e.amount == 0 ? houses : dead + ", e " + houses;
    }

    private static String burnt(Entry e) {
        String trees = count(e.amount, "árvore", "árvores");
        String houses = count(e.otherAmount, "casa", "casas");
        return e.otherAmount == 0 ? trees : e.amount == 0 ? houses : trees + " e " + houses;
    }

    /** Um reino que nasce de outro. */
    private String breakAway(Entry e) {
        if (e.cause == Cause.DISTANCE) {
            return kingdom(e.other) + " se divide: " + village(e) + " ficava "
                    + (e.otherAmount > 0 ? "a " + e.otherAmount + " passos da capital"
                    : "sem caminho a pé até a capital")
                    + ". " + e.amount + " pessoas formam " + kingdom(e.kingdom) + ".";
        }
        String why;
        if (e.cause == Cause.LOSSES) {
            Entry retreat = chronicle.find(e.because);
            why = "gente demais dali morreu marchando"
                    + (retreat == null ? "" : " contra " + village(retreat));
        } else {
            why = "a fome matou gente demais ali";
        }
        return "Revolta em " + village(e) + ": " + why + ". " + e.amount + " pessoas de "
                + count(e.otherAmount, "vila", "vilas") + " deixam " + kingdom(e.other)
                + " e formam " + kingdom(e.kingdom) + ".";
    }

    private String allianceEnd(Entry e) {
        if (e.cause == Cause.PLAYER) {
            return "você pôs um contra o outro";
        }
        if (e.cause == Cause.THREAT_OVER) {
            return "juntos, os dois já têm bem mais gente que ele";
        }
        Entry fall = chronicle.find(e.because);
        return fall == null ? "um dos três reinos deixou de existir"
                : kingdom(fall.kingdom) + " deixou de existir";
    }

    /**
     * A notícia mais nova entre os reinos, curta, para o aviso na tela.
     *
     * @param after só o que foi escrito depois desta linha
     * @return nulo, se não houve nada desse tamanho
     */
    public String newsAfter(int after) {
        for (int i = 0; i < chronicle.historyCount() && chronicle.history(i).id > after; i++) {
            Entry e = chronicle.history(i);
            switch (e.kind) {
                case KINGDOM_FOUNDED:
                    if (e.other != Chronicle.NONE) {
                        return (e.cause == Cause.DISTANCE ? "Divisão: " : "Revolta: ") + kingdom(e.kingdom)
                                + " nasce de " + kingdom(e.other);
                    }
                    break;
                case KINGDOM_FELL:
                    return "Fim do reino de " + kingdom(e.kingdom);
                case ANIMALS_GONE:
                    return "Morreu o último " + speciesOf(Species.VALUES[e.amount]).toLowerCase(java.util.Locale.ROOT);
                case WILDFIRE:
                    return "O fogo se apagou. Queimou " + burnt(e);
                case MONSTER_CAME:
                    return monsterComes(e) + monsterPlace(e);
                case MONSTER_FELL:
                    return monsterFalls(e) + ", " + place(e);
                case MONSTER_LEFT:
                    return MONSTER_LEAVES[e.amount];
                case MIX:
                    return "Mistura: " + MIX_NAMES[e.amount];
                case DISASTER:
                    if (e.second != Chronicle.BY_PLAYER) {
                        return disaster(e) + " " + place(e);
                    }
                    break;
                case KING_CROWNED:
                    if (e.cause == Cause.CHOSEN && e.second != Chronicle.NONE) {
                        return "Outra família reina em " + kingdom(e.kingdom) + ": " + nameOf(e.person);
                    }
                    break;
                case CAPITAL_MOVED:
                    return kingdom(e.kingdom) + " perde a capital. Agora é " + village(e);
                case WHEEL_STOPPED:
                    return "Com pouca água, para a roda do moinho de " + village(e);
                case ROAD_MADE:
                    return "Uma estrada nova liga " + village(e) + " a " + FactionRegistry.villageName(e.amount);
                case FIRST_IRON:
                    return "Primeiro ferro de " + kingdom(e.kingdom) + ", em " + village(e);
                case MARCH_BEGAN:
                    if (e.cause == Cause.ALLY) {
                        return kingdom(e.kingdom) + " vai ajudar " + favour(e.otherAmount, e.other, e);
                    }
                    break;
                case TREATY_BROKEN:
                    return e.cause == Cause.UNPAID
                            ? kingdom(e.kingdom) + " não paga " + kingdom(e.other) + ", e o tratado cai"
                            : kingdom(e.kingdom) + " rompe o tratado com " + kingdom(e.other);
                case ALLIANCE_MADE:
                    return "Aliança: " + sides(e) + " contra " + kingdom(e.amount);
                default:
                    break;
            }
        }
        return null;
    }

    /** O número da linha mais nova da história, ou -1. */
    public int newestLine() {
        return chronicle.historyCount() == 0 ? Chronicle.NONE : chronicle.history(0).id;
    }

    /** Por que faltou água numa roda: só o que ficou provado. */
    private String waterBlame(Entry e) {
        Entry why = chronicle.find(e.because);
        if (why != null && why.kind == Chronicle.Kind.DAM_RAISED) {
            return "a barragem que você ergueu no ano " + WorldNumbers.year(why.time) + " segura a água";
        }
        if (why != null) {
            return "o leito que a trazia secou quando a barragem caiu";
        }
        if (e.cause == Cause.THIRST) {
            return e.amount == e.village ? "a própria vila bebe do rio acima dela, e o que sobra é pouco"
                    : "a gente de " + FactionRegistry.villageName(e.amount) + " bebe do rio antes, e o que sobra é pouco";
        }
        return e.cause == Cause.WATER ? "algo tapou o rio, e a água não chega" : "a água não chega, e não se sabe por quê";
    }

    /** A roda parada entra na conta só quando havia grão à espera dela. */
    private String wheelToo(Entry e) {
        Entry stop = chronicle.find(e.because);
        return stop == null ? "" : ", com a roda do moinho parada desde o ano " + WorldNumbers.year(stop.time);
    }

    /** Por que o reino decidiu atacar, com o que ele mediu. */
    private String motive(Entry e) {
        switch (e.cause) {
            case LAND:
                return "são " + count(e.amount, "pessoa", "pessoas") + " em só " + e.otherAmount + " de terra";
            case HUNGER:
                return "a fome matou gente sua há pouco";
            case STRENGTH:
                return "tem " + count(e.amount, "pessoa", "pessoas") + ", e o vizinho, " + e.otherAmount;
            case PLAYER:
                return "você mandou";
            case ALLY:
                return "vai ajudar " + kingdom(e.amount) + ", seu aliado";
            case REVENGE:
                Entry harm = chronicle.find(e.because);
                if (harm == null) {
                    return "quer vingança";
                }
                return harm.kind == Chronicle.Kind.VILLAGE_TAKEN
                        ? "quer vingar " + village(harm) + ", que perdeu"
                        : "quer vingar os seus, como " + nameOf(harm.person) + ", que morreu em luta";
            default:
                return "causa desconhecida";
        }
    }

    private static String urge(Cause cause) {
        switch (cause) {
            case LAND:     return "falta terra";
            case HUNGER:   return "há fome no reino";
            case STRENGTH: return "têm muito mais gente";
            case REVENGE:  return "querem vingança";
            case PLAYER:   return "você mandou";
            default:       return "causa desconhecida";
        }
    }

    private String peaceReason(Entry e) {
        Entry end = chronicle.find(e.because);
        switch (e.cause) {
            case FALL:        return "um dos reinos deixou de existir";
            case PEACE:       return "60 anos sem mortes em luta";
            case VICTORY:     return kingdom(e.kingdom) + " tomou "
                    + (end == null ? "a vila que queria" : village(end));
            case LOSSES:      return kingdom(e.kingdom) + " perdeu gente demais e recuou";
            case DELAY:       return "a marcha de " + kingdom(e.kingdom) + " demorou demais e voltou";
            case PLAYER:      return "você quis assim";
            case RELIEVED:
            case TOO_LATE:
            case RECALLED:    return "acabou a luta em que " + kingdom(e.kingdom) + " foi ajudar um aliado";
            case LOST_TARGET: return "a vila que " + kingdom(e.kingdom) + " queria já não existe ou mudou de dono";
            default:          return "causa desconhecida";
        }
    }

    /** Como acabou a ajuda a um aliado. */
    private String helpEnd(Entry e, Entry left) {
        switch (e.cause) {
            case TOO_LATE:    return "chegou tarde, a vila já tinha caído";
            case VICTORY:     return "juntos, tomaram a vila";
            case RELIEVED:    return "o ataque acabou, e a vila segue de pé";
            case RECALLED:    return "quem chamou já não precisa, ou deixou de ser aliado";
            case LOST_TARGET: return left.second == Wars.DEFENDS ? "lutaram, mas a vila caiu" : defeat(e);
            default:          return defeat(e);
        }
    }

    private static String defeat(Entry e) {
        switch (e.cause) {
            case LOSSES:      return "de " + e.otherAmount + " que partiram, "
                    + (e.amount == 0 ? "ninguém seguiu de pé" : e.amount + " seguiam de pé");
            case DELAY:       return "demorou demais";
            case PLAYER:      return "você mandou parar";
            case LOST_TARGET: return "a vila acabou ou mudou de dono antes";
            default:          return "causa desconhecida";
        }
    }

    private String sides(Entry e) {
        return kingdom(e.kingdom) + " e " + kingdom(e.other);
    }

    private String deathCause(Entry e) {
        switch (e.cause) {
            case HUNGER:    return "de fome";
            case OLD_AGE:   return "de velhice";
            case LIGHTNING: return "por um raio seu";
            case DROWNING:  return "na água funda";
            case PLAYER:    return "por sua mão";
            case WOLF:      return "em ataque de lobos";
            case BEAST:     return "em ataque de um bicho bravo";
            case MONSTER:   return "pego por um monstro";
            case CURSE:     return "de uma maldição sua";
            case FIRE:      return "no fogo";
            case METEOR:    return "por um meteoro";
            case TORNADO:   return "num tornado";
            case QUAKE:     return "num terremoto";
            case LAVA:      return "na lava";
            case ARROW:
                return "com uma flecha de " + nameOf(e.second)
                        + (e.other >= 0 ? ", de " + kingdom(e.other) : "");
            case COMBAT:
                return e.second == Chronicle.NONE ? "em luta"
                        : "em luta com " + nameOf(e.second)
                        + (e.other >= 0 ? ", de " + kingdom(e.other) : "");
            default:        return "sem causa anotada";
        }
    }

    /** Por que a terra ficou sem quem a segurasse. */
    private String landLoss(Entry e) {
        if (e.village == 0) {
            return "a vila que a segurava deixou de alcançá-la, por causa desconhecida";
        }
        Entry reason = chronicle.find(e.because);
        if (reason != null && reason.kind == Chronicle.Kind.VILLAGE_ENDED) {
            return village(e) + " acabou";
        }
        if (e.cause == Cause.HUNGER || e.cause == Cause.LOSSES || e.cause == Cause.DISTANCE) {
            return village(e) + " deixou o reino";
        }
        switch (e.cause) {
            case SIEGE:     return village(e) + " foi tomada";
            case EMPTINESS: return village(e) + " ficou vazia e perdeu casas";
            case LIGHTNING: return "um raio seu derrubou uma casa de " + village(e);
            case PLAYER:    return "você derrubou uma casa de " + village(e);
            case FIRE:      return "o fogo queimou uma casa de " + village(e);
            case METEOR:
            case TORNADO:
            case QUAKE:
            case LAVA:      return force(e.cause) + " derrubou uma casa de " + village(e);
            case TERRAIN:   return "o chão de uma casa de " + village(e) + " virou água ou montanha";
            default:        return "causa desconhecida";
        }
    }

    private static String force(Cause cause) {
        return cause == Cause.METEOR ? "um meteoro" : cause == Cause.TORNADO ? "um tornado"
                : cause == Cause.QUAKE ? "um terremoto" : "a lava";
    }

    /** O que houve com quem morava por último na vila. */
    private String lastResident(Entry e) {
        if (e.person == Chronicle.NONE) {
            return "não se sabe quem morava lá";
        }
        String who = nameOf(e.person) + ", o último morador, ";
        Entry death = chronicle.find(e.because);
        if (death != null && death.kind == Chronicle.Kind.DEATH) {
            return who + "morreu " + deathCause(death);
        }
        return who + (e.because == Chronicle.NONE ? "foi embora" : "morreu");
    }

    private String villageEnd(Entry e) {
        switch (e.cause) {
            case EMPTINESS:
                Entry reason = chronicle.find(e.because);
                return reason != null && reason.kind == Chronicle.Kind.VILLAGE_DESERTED
                        ? "ninguém voltou desde o ano " + WorldNumbers.year(reason.time)
                        : e.person == Chronicle.NONE ? "não morava mais ninguém lá" : lastResident(e);
            case LIGHTNING: return "um raio seu derrubou a última casa";
            case PLAYER:    return "você derrubou a última casa";
            case FIRE:      return "o fogo queimou a última casa";
            case METEOR:
            case TORNADO:
            case QUAKE:
            case LAVA:      return force(e.cause) + " derrubou a última casa";
            case TERRAIN:   return "o chão embaixo dela virou água ou montanha";
            default:        return "causa desconhecida";
        }
    }

    private String deathsOf(int id) {
        int total = chronicle.deathsOf(id);
        if (total == 0) {
            return "Ninguém morreu.";
        }
        StringBuilder text = new StringBuilder("Morreram ").append(total).append(": ");
        int hunger = chronicle.deathsOf(id, Cause.HUNGER);
        int age = chronicle.deathsOf(id, Cause.OLD_AGE);
        int arrows = chronicle.deathsOf(id, Cause.ARROW);
        int combat = chronicle.deathsOf(id, Cause.COMBAT) + arrows;
        text.append(age).append(" de velhice, ").append(combat).append(arrows > 0 ? " em luta (" + arrows + " com flecha), " : " em luta, ")
                .append(hunger).append(" de fome");
        int wolf = chronicle.deathsOf(id, Cause.WOLF);
        if (wolf > 0) {
            text.append(", ").append(wolf).append(" por lobos");
        }
        int beasts = chronicle.deathsOf(id, Cause.BEAST);
        if (beasts > 0) {
            text.append(", ").append(beasts).append(" por outros bichos");
        }
        int monsters = chronicle.deathsOf(id, Cause.MONSTER);
        if (monsters > 0) {
            text.append(", ").append(monsters).append(" por monstros");
        }
        int curses = chronicle.deathsOf(id, Cause.CURSE);
        if (curses > 0) {
            text.append(", ").append(curses).append(" por maldições suas");
        }
        int fire = chronicle.deathsOf(id, Cause.FIRE);
        if (fire > 0) {
            text.append(", ").append(fire).append(" no fogo");
        }
        int nature = chronicle.deathsOf(id, Cause.METEOR) + chronicle.deathsOf(id, Cause.TORNADO)
                + chronicle.deathsOf(id, Cause.QUAKE) + chronicle.deathsOf(id, Cause.LAVA);
        if (nature > 0) {
            text.append(", ").append(nature).append(" em desastres");
        }
        int rest = total - hunger - age - combat - wolf - fire - nature;
        if (rest > 0) {
            text.append(", ").append(rest).append(" por raio, na água ou por sua mão");
        }
        return text.append('.').toString();
    }

    // --------------------------------------------------------- nomes e lugares

    String nameOf(long id) {
        return FactionRegistry.personName(world.seed(), id);
    }

    private String kingdom(int id) {
        return id < 0 ? "ninguém" : simulation.factions().nameOf(id);
    }

    private static String village(Entry e) {
        return FactionRegistry.villageName(e.village);
    }

    private String place(Entry e) {
        return e.village != 0 ? "perto de " + village(e) : terrain(e.tile);
    }

    /** O chão como está hoje: se alguém pintou por cima, vale o novo. */
    private String terrain(int tile) {
        switch (world.tileAt(tile % world.width(), tile / world.width())) {
            case DEEP_OCEAN:
            case OCEAN:         return "no mar";
            case SHALLOW_WATER: return "na água rasa";
            case RIVER:         return "no rio";
            case LAVA:          return "na lava";
            case BEACH:         return "na praia";
            case DESERT:        return "no deserto";
            case SAVANNA:       return "na savana";
            case GRASSLAND:     return "no campo";
            case FOREST:        return "na floresta";
            case JUNGLE:        return "na selva";
            case SWAMP:         return "no pântano";
            case TAIGA:         return "entre os pinheiros";
            case TUNDRA:        return "na tundra";
            case SNOW:          return "na neve";
            default:            return "na montanha";
        }
    }

    private static final String[] SPECIES_NAMES = {"Orelhudo", "Chifrudo", "Cervo", "Lobo", "Guelrudo", "Toupeiro",
            "Plumado", "Chapeludo", "Lanudo", "Bisonho", "Ursão", "Gaivão",
            "Rasante", "Sáltico", "Javardo", "Cascudo", "Barbatão", "Prateado", "Monstro"};

    private static final String[] MONSTER_NAMES = {"Trolho", "Minhocão", "Brasido", "Geadão", "Raizudo", "Gosmão",
            "Cinzarra", "Maregão", "Galhaflor"};

    /** O jeito de cada um, numa frase: o que ninguém mais faz. */
    private static final String[] MONSTER_WAYS = {
        "De dia é rochedo; quando escurece, acorda e derruba casas.",
        "Anda por baixo da terra e sai do chão debaixo de quem passa.",
        "Onde pisa, pega fogo. A chuva o apaga, e ele vira pedra.",
        "A água gela debaixo dele e vira ponte; quem chega perto fica parado de frio.",
        "Planta mata por onde passa, e só bate em quem corta árvore.",
        "Come o que acha no chão. Morto, vira dois menores.",
        "Voa em roda e sopra fogo em linha.",
        "Onde ele sobe, a maré sobe junto e cobre a praia.",
        "Onde pisa, o fogo se apaga, a terra seca enverdece e quem está ferido sara.",
    };

    private static final String[] MONSTER_COMES = {
        "Um trolho desce a serra", "Um minhocão cava por baixo da terra", "Um brasido sai das cinzas",
        "Um geadão vem do frio", "Um raizudo se solta da mata", "Um gosmão escorre do brejo",
        "A Cinzarra vem pelo céu", "O Maregão sobe do mar", "O Galhaflor aparece",
    };

    private static final String[] MONSTER_LEAVES = {
        "O trolho afunda na terra e vira morro", "O minhocão cava para o fundo e não volta", "O brasido se apaga sozinho",
        "O geadão derrete no lugar", "O raizudo cria raiz e fica", "O gosmão escorre para dentro do chão",
        "A Cinzarra vai embora pelo céu", "O Maregão volta ao fundo, e a maré desce", "O Galhaflor some na mata",
    };

    private static final String[] SPELL_NAMES = {"Fartura", "Berço", "Escudo", "Primavera", "Vigor", "Mutirão",
        "Peste", "Seca", "Gafanhotos", "Sono", "Nevasca", "Granizo"};

    private static final String[] SPELL_HINTS = {
        "Toque: a comida, as frutas e a lavoura dali ficam cheias",
        "Toque em gente: sara, mata a fome e logo tem filhos",
        "Toque: ali o fogo não pega e monstro nenhum fere, por um tempo",
        "Toque: a neve derrete, a areia vira capim e nascem mudas",
        "Toque: quem estiver ali anda mais depressa por um tempo",
        "Toque numa vila: as casas dali sobem um degrau",
        "Toque: quem ficar ali vai perdendo a vida",
        "Toque: a comida some e o capim vira areia",
        "Toque: uma nuvem que anda sozinha e come a comida e a lavoura",
        "Toque: quem estiver ali dorme em pé por um tempo",
        "Toque: neve funda, fogo apagado, e o mar gela",
        "Toque: pedras de gelo ferem, apagam o fogo e estragam a lavoura",
    };

    private static final String[] SUMMON_NAMES = {"Sentinela", "Aguaceira", "Vagalumes", "Baleião", "Obreiro", "Abelhão"};

    private static final String[] SUMMON_WAYS = {
        "Vai atrás de monstro e bate nele", "Procura fogo e chove em cima", "Procuram quem está ferido e curam",
        "Só no mar: traz cardume e afasta os barbatões", "Vai de casa em casa e deixa cada uma melhor",
        "Por onde voa a fruta amadurece e a comida volta",
    };

    private static final String[] MIX_NAMES = {"Névoa", "Minério de raio", "Tromba d'água", "Redemoinho de fogo", "Onda",
        "Ponte de gelo", "Imunidade", "Gafanhoto assado", "Pedreira", "Bosque em flor"};

    private static final String[] MIX_RECIPES = {"Chuva + Fogo", "Raio + Areia", "Tornado + Mar", "Tornado + Fogo",
        "Meteoro + Mar", "Nevasca + Mar", "Chuva de cura + Peste", "Fogo + Gafanhotos", "Raio + Trolho de pedra",
        "Primavera + Cinza"};

    private static final String[] MIX_TOLD = {
        "a chuva no fogo levantou uma névoa, e ali nada pega fogo por um tempo",
        "o raio na areia deixou minério",
        "o tornado no mar fez chover peixe, e quem estava perto comeu",
        "o tornado pegou o fogo e o leva consigo",
        "o meteoro no mar levantou uma onda que cobre a beira",
        "a nevasca gelou o mar, e dá para atravessar a pé",
        "a chuva de cura acabou com a peste, e ali ela não pega mais",
        "o fogo assou os gafanhotos, e viraram comida",
        "o raio partiu o trolho de pedra, e ficou uma pedreira",
        "a primavera na cinza trouxe a mata de volta",
    };

    public static String spellName(Spells.Kind kind) {
        return SPELL_NAMES[kind.ordinal()];
    }

    /** O que a bênção ou a maldição faz, para quem está com ela na mão. */
    public static String spellHint(Spells.Kind kind) {
        return SPELL_HINTS[kind.ordinal()];
    }

    /** O que acabou de acontecer, com a conta do que mudou. */
    public static String spellDone(Spells.Kind kind, int changed) {
        switch (kind) {
            case FARTURA:    return "a terra dali está cheia";
            case BERCO:      return changed == 1 ? "1 pessoa sã e farta" : changed + " pessoas sãs e fartas";
            case ESCUDO:     return "ali não entra fogo nem golpe de monstro";
            case PRIMAVERA:  return "o chão dali reverdece";
            case VIGOR:      return "quem está ali corre";
            case MUTIRAO:    return changed == 1 ? "1 casa melhorou" : changed + " casas melhoraram";
            case PESTE:      return "quem ficar ali adoece";
            case SECA:       return "a comida dali secou";
            case GAFANHOTOS: return "a nuvem sai atrás de comida";
            case SONO:       return "quem está ali dorme em pé";
            case NEVASCA:    return "a neve cobre tudo ali";
            default:         return "caem pedras de gelo";
        }
    }

    public static String summonName(Summons.Kind kind) {
        return SUMMON_NAMES[kind.ordinal()];
    }

    public static String summonWay(Summons.Kind kind) {
        return SUMMON_WAYS[kind.ordinal()];
    }

    public static String mixName(Spells.Mix mix) {
        return MIX_NAMES[mix.ordinal()];
    }

    /** Do que ela se faz: "Chuva + Fogo". */
    public static String mixRecipe(Spells.Mix mix) {
        return MIX_RECIPES[mix.ordinal()];
    }

    /** O que aconteceu, em letra minúscula: vai depois do nome. */
    public static String mixTold(Spells.Mix mix) {
        return MIX_TOLD[mix.ordinal()];
    }

    public static String monsterName(Monsters.Kind kind) {
        return MONSTER_NAMES[kind.ordinal()];
    }

    /** A frase do jeito dele, para a ficha e para a tela de novidades. */
    public static String monsterWay(Monsters.Kind kind) {
        return MONSTER_WAYS[kind.ordinal()];
    }

    /** Onde ele chegou. Do que sobe do mar só se diz a vila, se houver uma perto: "no mar" já está dito. */
    private String monsterPlace(Entry e) {
        if (e.amount == Monsters.Kind.MAREGAO.ordinal() && e.village == 0) {
            return "";
        }
        return ", " + place(e);
    }

    private static String monsterComes(Entry e) {
        return MONSTER_COMES[e.amount];
    }

    private static String monsterFalls(Entry e) {
        boolean legend = e.amount >= Monsters.Kind.MONSTERS;
        return "Cai " + (legend ? e.amount == Monsters.Kind.CINZARRA.ordinal() ? "a " : "o " : "o ")
                + (legend ? MONSTER_NAMES[e.amount] : MONSTER_NAMES[e.amount].toLowerCase(java.util.Locale.ROOT));
    }

    private static String monsterEnd(Entry e) {
        switch (e.cause) {
            case LIGHTNING: return ", por um raio seu";
            case PLAYER:    return ", por sua mão";
            case FIRE:      return ", no fogo";
            case LAVA:      return ", na lava";
            case COMBAT:    return ", pela mão da gente dali";
            case DROWNING:  return ", apagado pela água: ficou a pedra";
            case METEOR:    return ", debaixo de um meteoro";
            default:        return "";
        }
    }

    public static String speciesOf(Species species) {
        return SPECIES_NAMES[species.ordinal()];
    }

    private static String pluralOf(Species species) {
        String name = speciesOf(species);
        return name.endsWith("ão") ? name.substring(0, name.length() - 2) + "ões" : name + "s";
    }

    /** O jeito de cada povo, em uma linha. */
    private static String wayOf(Species species) {
        switch (species) {
            case EARED:
                return "Orelhudos: atiram de longe, plantam e cortam lenha depressa, moram entre as árvores"
                        + " em casa alta de madeira, que pega fogo.";
            case HORNED:
                return "Chifrudos: lutam de perto e aguentam mais, quebram pedra e constroem depressa,"
                        + " e a casa de pedra deles não queima.";
            case GILLED:
                return "Guelrudos: nadam, comem do que há no raso e moram em casa sobre estacas, até dentro da água."
                        + " Recebem bem qualquer vizinho.";
            case DELVER:
                return "Toupeiros: passam por dentro das montanhas e quebram pedra mais depressa que todos."
                        + " Moram debaixo da terra, não fazem aliança e não começam guerra.";
            case FEATHERED:
                return "Plumados: voam por cima da água e das serras, atiram de longe e moram em ninhos no alto de"
                        + " troncos. Vão à guerra por pouco.";
            default:
                return "Chapeludos: plantam mais que todos e saram depressa. Moram em cogumelos, não desconfiam de"
                        + " ninguém, e onde um morre nasce uma árvore.";
        }
    }

    String doing(Creature c) {
        switch (simulation.labour().jobOf(c)) {
            case CHOP:  return "corta lenha para a vila";
            case MINE:  return "quebra pedra para a vila";
            case SOW:   return "planta na lavoura";
            case ARM:   return "vai pegar uma ferramenta no depósito";
            case FORGE: return "faz uma ferramenta na oficina";
            case LEARN: return "acompanha quem faz ferramentas, e aprende";
            case REAP:  return "colhe a lavoura";
            case BUILD: return "ergue uma construção";
            case CARRY: return "leva " + goods(c.cargo) + " para o depósito";
            default:    break;
        }
        if (simulation.fire().threatens(c)) {
            return "foge do fogo";
        }
        int journey = simulation.journeys().of(c);
        if (journey != Journeys.NONE) {
            return travelling(c, journey);
        }
        switch (c.state) {
            case SEEKING_FOOD: return "procura comida";
            case SLEEPING:     return "dorme";
            case EATING:       return "come";
            case SEEKING_MATE: return "procura par";
            case MARCHING:     return "marcha para a guerra";
            default:           return "passeia";
        }
    }

    private String travelling(Creature c, int journey) {
        Journeys journeys = simulation.journeys();
        String goal = FactionRegistry.villageName(journeys.goalNameOf(journey));
        String home = FactionRegistry.villageName(journeys.homeNameOf(journey));
        String load = c.cargo == Works.Good.NONE ? "" : " com " + c.cargoAmount + " de " + goods(c.cargo);
        if (c.state != CreatureState.TRAVELLING) {
            return "parou no meio da viagem a " + goal + " para comer";
        }
        switch (journeys.legOf(journey)) {
            case FETCHING:    return "busca no depósito o que vai levar a " + goal;
            case RETURNING:   return "volta de " + goal + " para " + home + load;
            case TURNED_BACK: return "volta para " + home + load + ": o caminho até " + goal + " fechou";
            case STRANDED:    return "espera em terra firme" + load + ": não há caminho até " + goal + " nem até " + home;
            default:          break;
        }
        if (load.isEmpty() && journeys.errandOf(journey) != Journeys.Errand.MOVE) {
            return "vai a " + goal + " de mãos vazias: comeu no caminho o que levava";
        }
        switch (journeys.errandOf(journey)) {
            case MOVE: return "vai morar em " + goal + ": falta comida em " + home;
            case MILL: return "leva " + c.cargoAmount + " de grão para moer em " + goal;
            case PAY:  return "leva " + c.cargoAmount + " de " + goods(c.cargo) + " a " + goal
                    + ", de outro reino: é o que o tratado manda devolver";
            default:   return "leva " + c.cargoAmount + " de " + goods(c.cargo) + " para " + goal + ", que tem pouco";
        }
    }

    private static String goods(Works.Good good) {
        switch (good) {
            case WOOD:  return "madeira";
            case STONE: return "pedra";
            case GRAIN: return "grão";
            case ORE:   return "minério";
            default:    return "comida";
        }
    }

    Creature livingCreature(long id) {
        CreaturePool pool = simulation.creatures();
        for (int i = 0; i < pool.activeCount(); i++) {
            if (pool.activeAt(i).id == id) {
                return pool.activeAt(i);
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- números

    private static String count(int amount, String one, String many) {
        return amount + " " + (amount == 1 ? one : many);
    }

    private static String percent(float fraction) {
        return Math.round(fraction * 100f) + "%";
    }

    /** Uma idade. */
    static String duration(int seconds) {
        int years = WorldNumbers.year(seconds);
        return years == 0 ? "menos de 1 ano" : count(years, "ano", "anos");
    }

    /** O ano do mundo em que algo foi, para abrir uma linha. */
    static String date(float seconds) {
        return "Ano " + WorldNumbers.year(seconds);
    }
}
