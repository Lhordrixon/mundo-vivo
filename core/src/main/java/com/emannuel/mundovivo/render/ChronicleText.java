package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.World;

import java.util.ArrayList;
import java.util.List;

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

        Page(String title) {
            this.title = title;
        }

        private void say(String text) {
            lines.add(new Line(text, false));
        }

        private void heading(String text) {
            lines.add(new Line(text, true));
        }

        private void number(String name, String value) {
            lines.add(new Line(name, value, 0f, false, Chronicle.NONE));
        }

        private void number(String name, int value) {
            number(name, Integer.toString(value));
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

        Line(String text, boolean heading) {
            this.text = text;
            this.heading = heading;
            this.value = null;
            this.share = 0f;
            this.isPart = false;
            this.kingdom = Chronicle.NONE;
        }

        Line(String text, String value, float share, boolean isPart, int kingdom) {
            this.text = text;
            this.heading = false;
            this.value = value;
            this.share = share;
            this.isPart = isPart;
            this.kingdom = kingdom;
        }
    }

    /** Linhas demais ninguém lê, e cada uma custa medir e desenhar. */
    static final int MAX_HISTORY_LINES = 80;
    static final int MAX_LIFE_LINES = 20;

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
            page.say("Fome: " + percent(c.hunger) + ". Saúde: " + percent(c.health));
        }

        int children = 0;
        int victims = 0;
        Entry birth = null;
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
                    children++;
                }
            } else if (entry.person != id) {
                victims++;
            }
            events.add(entry);
        }
        for (int i = 0; i < chronicle.historyCount(); i++) {
            if (chronicle.history(i).involves(id)) {
                events.add(chronicle.history(i));
            }
        }
        events.sort((a, b) -> Float.compare(b.time, a.time)); // a mais nova primeiro

        if (children > 0) {
            page.say("Filhos: " + children);
        }
        if (victims > 0) {
            page.say("Mortes que causou em luta: " + victims);
        }
        page.heading("O que houve");
        for (Entry event : events) {
            page.say(dated(event));
        }
        if (birth == null) {
            page.say(c != null && simulation.elapsedSeconds() - c.age > chronicle.startedAt() + 1f
                    ? "A crônica já esqueceu o nascimento."
                    : "Já estava aqui quando a crônica começou.");
        }
        return page;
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
        int ally = simulation.relations().allyOf(id);
        if (ally >= 0) {
            page.say("Aliado de " + kingdom(ally) + " contra " + kingdom(simulation.relations().commonEnemyOf(id)));
        }
        for (int other = 0; other < factions.factionCount(); other++) {
            if (chronicle.atWar(id, other)) {
                page.say("Em guerra com " + kingdom(other));
            } else if (simulation.relations().atTruce(id, other) && !factions.isExtinct(other)) {
                page.say("Em trégua com " + kingdom(other));
            }
        }
        addMarches(page, id);
        String stock = stockOf(id);
        if (stock != null) {
            page.say(stock);
        }
        page.say("Nasceram " + chronicle.birthsOf(id) + ". " + deathsOf(id));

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

    /** O que está guardado nos depósitos do reino, ou nulo se não há nada. */
    private String stockOf(int kingdom) {
        int wood = 0;
        int stone = 0;
        int food = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (simulation.villages().exists(v) && simulation.villages().factionOf(v) == kingdom) {
                wood += simulation.works().stockOf(v, Works.Good.WOOD);
                stone += simulation.works().stockOf(v, Works.Good.STONE);
                food += simulation.works().stockOf(v, Works.Good.GRAIN) + simulation.works().stockOf(v, Works.Good.MEAL);
            }
        }
        return wood + stone + food == 0 ? null
                : "Guardado nas vilas: " + wood + " de madeira, " + stone + " de pedra e " + food + " de comida";
    }

    /** As marchas que saem do reino e as que vêm contra ele. */
    private void addMarches(Page page, int id) {
        Wars wars = simulation.wars();
        for (int m = 0; m < Wars.CAPACITY; m++) {
            boolean attacks = wars.attackerOf(m) == id;
            if (wars.attackerOf(m) == Wars.NONE || !attacks && wars.defenderOf(m) != id) {
                continue;
            }
            String army = count(wars.aliveIn(m), "soldado", "soldados");
            if (wars.phaseOf(m) == Wars.Phase.RETURNING) {
                if (attacks) {
                    page.say(army + " de volta para casa");
                }
            } else {
                String village = simulation.villages().nameOf(wars.targetOf(m));
                page.say(army + (attacks ? " contra " + village + ", de " + kingdom(wars.defenderOf(m))
                        : " de " + kingdom(wars.attackerOf(m)) + " contra " + village));
            }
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

        int people = simulation.population();
        page.heading("Gente");
        page.number("Pessoas vivas", people);
        page.part("Orelhudos", numbers.eared, people, Chronicle.NONE);
        page.part("Chifrudos", numbers.horned, people, Chronicle.NONE);
        page.number("Nasceram", Long.toString(simulation.births()));
        long dead = simulation.deaths();
        page.number("Morreram", Long.toString(dead));
        page.part("de velhice", simulation.deathsByOldAge(), dead, Chronicle.NONE);
        page.part("de fome", simulation.deathsByStarvation(), dead, Chronicle.NONE);
        page.part("em luta", simulation.deathsByCombat(), dead, Chronicle.NONE);
        page.part("por lobos", simulation.deathsByWolf(), dead, Chronicle.NONE);
        page.part("no fogo", simulation.deathsByFire(), dead, Chronicle.NONE);
        page.part("por raio ou água", simulation.deathsByExternalDamage(), dead, Chronicle.NONE);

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
        page.number("Casas de pedra", numbers.stoneHouses);
        page.number("Moinhos", numbers.mills);
        page.number("Lavouras, em pedaços de chão", numbers.fields);

        page.heading("Natureza");
        page.number("Árvores", numbers.trees);
        page.number("Cervos", simulation.wildlife().count(Species.DEER));
        page.number("Lobos", simulation.wildlife().count(Species.WOLF));
        page.number("Chão em chamas", simulation.fire().count());
        if (note != null) {
            page.heading("Este aparelho");
            page.say(note);
        }
        return page;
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

    /** As linhas do caderno da história; de um reino, ou de todos. */
    private void addHistory(Page page, int kingdom) {
        int shown = 0;
        for (int i = 0; i < chronicle.historyCount() && shown < MAX_HISTORY_LINES; i++) {
            Entry entry = chronicle.history(i);
            if (kingdom == Chronicle.NONE || entry.involvesKingdom(kingdom)) {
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
                return kingdom(e.kingdom) + " funda " + village(e) + " " + terrain(e.tile) + ": "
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
                return count(e.amount, "pessoa", "pessoas") + " de " + kingdom(e.kingdom)
                        + (e.amount == 1 ? " marcha" : " marcham") + " para tomar " + village(e)
                        + ", de " + kingdom(e.other) + ": " + urge(e.cause) + ".";
            case MARCH_ENDED:
                return "A marcha de " + kingdom(e.kingdom) + " contra " + village(e) + " desiste: "
                        + defeat(e) + ".";
            case ALLIANCE_MADE:
                return sides(e) + " se aliam contra " + kingdom(e.amount)
                        + ", que feriu os dois e tem bem mais gente que cada um.";
            case ALLIANCE_ENDED:
                return "Acaba a aliança entre " + sides(e) + " contra " + kingdom(e.amount) + ": "
                        + allianceEnd(e) + ".";
            case ANIMALS_GONE:
                return "Morre " + (e.cause == Cause.WOLF ? "caçado " : e.cause == Cause.HUNGER ? "de fome " : "")
                        + "o último " + (e.amount == Species.WOLF.ordinal() ? "lobo" : "cervo")
                        + " do mundo, " + place(e) + ".";
            case WILDFIRE:
                return "Um incêndio que você acendeu queima " + burnt(e) + ", " + place(e) + ".";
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
                    return "Morreu o último " + (e.amount == Species.WOLF.ordinal() ? "lobo" : "cervo");
                case WILDFIRE:
                    return "O fogo se apagou. Queimou " + burnt(e);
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

    /** Por que o reino decidiu atacar, com o que ele mediu. */
    private String motive(Entry e) {
        switch (e.cause) {
            case LAND:
                return "são " + count(e.amount, "pessoa", "pessoas") + " em só " + e.otherAmount + " de terra";
            case HUNGER:
                return "a fome matou gente sua há pouco";
            case STRENGTH:
                return "tem " + count(e.amount, "pessoa", "pessoas") + ", e o vizinho, " + e.otherAmount;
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
            case LOST_TARGET: return "a vila que " + kingdom(e.kingdom) + " queria já não existe ou mudou de dono";
            default:          return "causa desconhecida";
        }
    }

    private static String defeat(Entry e) {
        switch (e.cause) {
            case LOSSES:      return "de " + e.otherAmount + " que partiram, "
                    + (e.amount == 0 ? "ninguém seguiu de pé" : e.amount + " seguiam de pé");
            case DELAY:       return "demorou demais";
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
            case WOLF:      return "em ataque de lobos";
            case FIRE:      return "no fogo";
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
            case FIRE:      return "o fogo queimou uma casa de " + village(e);
            case TERRAIN:   return "o chão de uma casa de " + village(e) + " virou água ou montanha";
            default:        return "causa desconhecida";
        }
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
            case FIRE:      return "o fogo queimou a última casa";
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
        int combat = chronicle.deathsOf(id, Cause.COMBAT);
        text.append(age).append(" de velhice, ").append(combat).append(" em luta, ")
                .append(hunger).append(" de fome");
        int wolf = chronicle.deathsOf(id, Cause.WOLF);
        if (wolf > 0) {
            text.append(", ").append(wolf).append(" por lobos");
        }
        int fire = chronicle.deathsOf(id, Cause.FIRE);
        if (fire > 0) {
            text.append(", ").append(fire).append(" no fogo");
        }
        int rest = total - hunger - age - combat - wolf - fire;
        if (rest > 0) {
            text.append(", ").append(rest).append(" por raio ou água");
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

    private static String speciesOf(Species species) {
        return species == Species.EARED ? "Orelhudo" : "Chifrudo";
    }

    private String doing(Creature c) {
        switch (simulation.labour().jobOf(c)) {
            case CHOP:  return "corta lenha para a vila";
            case MINE:  return "quebra pedra para a vila";
            case SOW:   return "planta na lavoura";
            case REAP:  return "colhe a lavoura";
            case BUILD: return "ergue uma construção";
            case CARRY: return "leva " + goods(c.cargo) + " para o depósito";
            default:    break;
        }
        if (simulation.fire().threatens(c)) {
            return "foge do fogo";
        }
        switch (c.state) {
            case SEEKING_FOOD: return "procura comida";
            case EATING:       return "come";
            case SEEKING_MATE: return "procura par";
            case MARCHING:     return "marcha para a guerra";
            default:           return "passeia";
        }
    }

    private static String goods(Works.Good good) {
        switch (good) {
            case WOOD:  return "madeira";
            case STONE: return "pedra";
            case GRAIN: return "grão";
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
