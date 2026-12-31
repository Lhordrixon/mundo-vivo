package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector3;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;

/**
 * A ficha de uma criatura, gente ou bicho: idade, fome, saúde e o que ela faz
 * agora. Anda pela tela ao lado dela e muda enquanto ela vive.
 */
public final class CreatureCard {

    private static final Color HUNGER = new Color(1f, 0.62f, 0.25f, 1f);
    private static final Color HEALTH = new Color(0.45f, 0.88f, 0.50f, 1f);
    private static final Color ROOM = new Color(1f, 1f, 1f, 0.14f);

    private static final float NAME_SIZE = 1.05f;
    private static final float TEXT_SIZE = 0.85f;
    private static final float WIDTH = 210f;

    /** Quanto a ficha de quem morreu ainda fica, para dar tempo de ler. */
    private static final float AFTER_DEATH_SECONDS = 4f;

    private Simulation simulation;
    private ChronicleText text;

    /** Quem ela acompanha; nulo com a ficha fechada. */
    private Creature creature;
    private long id;
    private boolean person;
    private boolean dead;
    private float secondsLeft;

    /** O que valia por último: quem morre devolve o lugar, e outro o ocupa. */
    private float x;
    private float y;
    private String name;
    private String who;
    private String now;

    private float left;
    private float bottom;
    private float width;
    private float height;
    private final Vector3 point = new Vector3();

    public void show(Simulation next) {
        simulation = next;
        text = new ChronicleText(next);
        close();
    }

    /** @param seconds por quanto tempo; infinito para até alguém fechar */
    public void follow(Creature chosen, float seconds) {
        creature = chosen;
        id = chosen.id;
        person = chosen.species.isPerson();
        dead = false;
        secondsLeft = seconds;
        read();
    }

    public void close() {
        creature = null;
    }

    public boolean isOpen() {
        return creature != null;
    }

    /** A pessoa viva da ficha, ou nulo: bicho não tem página. */
    public Creature person() {
        return isOpen() && person && !dead ? creature : null;
    }

    /** O ponto, com Y para cima, cai na ficha? */
    public boolean contains(float pointX, float pointY) {
        return isOpen() && pointX >= left && pointX <= left + width && pointY >= bottom && pointY <= bottom + height;
    }

    private void read() {
        x = creature.x;
        y = creature.y;
        boolean adult = person ? creature.isAdult(simulation.config())
                : creature.age >= simulation.config().adultAgeSeconds;
        String age = (adult ? "Adulto, " : person ? "Criança, " : "Filhote, ") + ChronicleText.duration((int) creature.age);
        if (person) {
            name = FactionRegistry.personName(simulation.world().seed(), id);
            who = ChronicleText.speciesOf(creature.species)
                    + (creature.factionId >= 0 ? " de " + simulation.factions().nameOf(creature.factionId) : "");
        } else {
            name = creature.species == Species.DEER ? "Cervo" : "Lobo";
            who = null;
        }
        now = age + ". " + capital(person ? text.doing(creature) : animalDoing(creature));
    }

    private static String capital(String sentence) {
        return Character.toUpperCase(sentence.charAt(0)) + sentence.substring(1);
    }

    private static String animalDoing(Creature c) {
        switch (c.state) {
            case EATING:       return "come";
            case SEEKING_FOOD: return "procura comida";
            case SEEKING_MATE: return "procura par";
            case FLEEING:      return "foge";
            case HUNTING:      return "caça";
            default:           return "passeia";
        }
    }

    private boolean isAlive() {
        CreaturePool pool = person ? simulation.creatures() : simulation.wildlife().animals();
        for (int i = 0; i < pool.activeCount(); i++) {
            if (pool.activeAt(i) == creature) {
                return creature.id == id;
            }
        }
        return false;
    }

    /** Uma vez por quadro, antes de desenhar. */
    public void update(float deltaSeconds) {
        if (!isOpen()) {
            return;
        }
        secondsLeft -= deltaSeconds;
        if (!dead && isAlive()) {
            read();
        } else if (!dead) {
            dead = true;
            now = "Morreu";
            secondsLeft = Math.min(secondsLeft, AFTER_DEATH_SECONDS);
        }
        if (secondsLeft <= 0f) {
            close();
        }
    }

    /** A seta em cima da cabeça dela, no mapa. */
    public void renderMarker(SpriteBatch batch, LabelRenderer labels, float minScale) {
        if (isOpen() && !dead) {
            float scale = Math.max(1f, minScale);
            ChroniclePanel.arrow(batch, labels, x * TileMapping.TILE_SIZE,
                    (simulation.world().height() - y) * TileMapping.TILE_SIZE + 19f * scale, scale);
        }
    }

    /** @param canOpen se um toque na ficha abre a história: com um poder na mão, o toque é do poder */
    public void render(SpriteBatch batch, Camera camera, LabelRenderer labels, ControlBar controls, boolean canOpen) {
        if (!isOpen()) {
            return;
        }
        float gap = labels.scaled(7f);
        float line = labels.capHeight(TEXT_SIZE) + 1.3f * gap;
        boolean link = canOpen && person() != null;
        width = labels.scaled(WIDTH);
        float inside = width - 2f * gap;
        float nowHeight = labels.heightOf(now, TEXT_SIZE, inside);
        height = 2f * gap + labels.capHeight(NAME_SIZE) + gap + (who == null ? 0f : line) + nowHeight
                + (dead ? 0f : gap + 2f * line) + (link ? line : 0f);

        point.set(x * TileMapping.TILE_SIZE, (simulation.world().height() - y) * TileMapping.TILE_SIZE, 0f);
        camera.project(point);
        float away = labels.scaled(30f);
        left = point.x + away + width > controls.screenWidth() - gap ? point.x - away - width : point.x + away;
        left = Math.max(gap, Math.min(controls.screenWidth() - gap - width, left));
        float lowest = controls.top() + 2f * labels.lineHeight();
        bottom = Math.max(lowest, Math.min(controls.gameRowBottom() - gap - height, point.y - height / 3f));

        labels.drawPlate(batch, left, bottom, width, height, false);
        float textLeft = left + gap;
        float top = bottom + height - gap;
        labels.drawLeft(batch, name, ChroniclePanel.HEADING, NAME_SIZE, textLeft, top);
        top -= labels.capHeight(NAME_SIZE) + gap;
        if (who != null) {
            labels.drawLeft(batch, who, ChroniclePanel.INK, TEXT_SIZE, textLeft, top);
            top -= line;
        }
        labels.drawWrapped(batch, now, ChroniclePanel.INK, TEXT_SIZE, textLeft, top, inside);
        top -= nowHeight + gap;
        if (!dead) {
            bar(batch, labels, "Fome", creature.hunger, HUNGER, textLeft, top, inside);
            bar(batch, labels, "Saúde", creature.health, HEALTH, textLeft, top - line, inside);
            top -= 2f * line;
        }
        if (link) {
            labels.drawLeft(batch, "Toque aqui para ler a história", ChroniclePanel.HEADING, 0.75f, textLeft, top);
        }
    }

    private static void bar(SpriteBatch batch, LabelRenderer labels, String what, float amount, Color color,
                            float left, float top, float width) {
        float tall = labels.capHeight(TEXT_SIZE);
        float barLeft = left + 0.27f * width;
        float barWidth = 0.52f * width;
        float full = Math.max(0f, Math.min(1f, amount));
        labels.drawLeft(batch, what, ChroniclePanel.INK, TEXT_SIZE, left, top);
        labels.fill(batch, ROOM, barLeft, top - tall, barWidth, tall);
        labels.fill(batch, color, barLeft, top - tall, barWidth * full, tall);
        labels.drawLeft(batch, Math.round(100f * full) + "%", ChroniclePanel.INK, TEXT_SIZE, barLeft + barWidth + 0.03f * width, top);
    }
}
