package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.faction.Chronicle;

/**
 * A crônica na tela: uma página à esquerda, sobre uma pessoa, um reino ou o
 * mundo, que rola com o dedo.
 *
 * <p>Os botões no alto trocam de página e fecham; o de pessoa e o de reino só
 * aparecem depois de tocar em um. As frases vêm de
 * {@link ChronicleText} e são refeitas uma vez por segundo de jogo, porque
 * o mundo segue enquanto a pessoa lê.
 */
public final class ChroniclePanel {

    /** Os botões do alto, da esquerda para a direita. */
    public enum Tab {
        PERSON("Pessoa"), KINGDOM("Reino"), WORLD("História"), NUMBERS("Números"), CLOSE("Fechar");

        private final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private static final Tab[] TABS = Tab.values();

    private static final Color PAPER = new Color(0.07f, 0.08f, 0.12f, 0.94f);
    static final Color INK = new Color(0.93f, 0.93f, 0.90f, 1f);
    static final Color HEADING = new Color(1f, 0.85f, 0.35f, 1f);

    private static final Color BAR = new Color(0.55f, 0.62f, 0.72f, 1f);
    private static final Color BAR_ROOM = new Color(1f, 1f, 1f, 0.12f);

    private static final float TITLE_SIZE = 1.25f;
    private static final float TEXT_SIZE = 0.95f;
    private static final float TAB_SIZE = 0.85f;

    /** Parte da tela que a página pode tomar: o mundo continua à vista. */
    private static final float MAX_WIDTH = 0.46f;

    private Simulation simulation;
    private ChronicleText text;

    /** Nulo com a página fechada. */
    private Tab tab;
    /** A última linha da história já anunciada. */
    private int announced = Chronicle.NONE;
    private int seenVersion;
    private long personId = Chronicle.NONE;
    private int kingdomId = Chronicle.NONE;

    private ChronicleText.Page page;

    /** A fluidez medida neste aparelho, para a página do mundo; nula sem medida. */
    private String deviceNote;
    private float[] heights = new float[0];
    private float contentHeight;
    private float builtAt;
    private float scroll;

    private float left;
    private float bottom;
    private float width;
    private float height;
    private float gap;
    private float tabHeight;

    // ----------------------------------------------------------- abrir e fechar

    /** Outro mundo: nada do anterior vale mais. */
    public void show(Simulation next) {
        simulation = next;
        text = new ChronicleText(next);
        announced = text.newestLine();
        seenVersion = next.chronicle().version();
        personId = Chronicle.NONE;
        kingdomId = Chronicle.NONE;
        close();
    }

    public void openPerson(Creature person) {
        personId = person.id;
        kingdomId = person.factionId;
        turnTo(Tab.PERSON);
    }

    public void openKingdom(int kingdom) {
        personId = Chronicle.NONE;
        kingdomId = kingdom;
        turnTo(Tab.KINGDOM);
    }

    public void openWorld() {
        personId = Chronicle.NONE;
        kingdomId = Chronicle.NONE;
        turnTo(Tab.WORLD);
    }

    public void openNumbers() {
        personId = Chronicle.NONE;
        kingdomId = Chronicle.NONE;
        turnTo(Tab.NUMBERS);
    }

    /** O que houve de grande entre os reinos desde a última pergunta, ou nulo. */
    public String news() {
        if (seenVersion == simulation.chronicle().version()) {
            return null;
        }
        seenVersion = simulation.chronicle().version();
        String news = text.newsAfter(announced);
        announced = text.newestLine();
        return news;
    }

    public void setDeviceNote(String note) {
        deviceNote = note;
    }

    public void close() {
        tab = null;
        page = null;
    }

    public boolean isOpen() {
        return tab != null;
    }

    private void turnTo(Tab next) {
        tab = next;
        page = null;
        scroll = 0f;
    }

    /** Quantos botões aparecem agora, e o que cabe a cada um. */
    private float tabWidth() {
        int shown = 0;
        for (Tab each : TABS) {
            shown += isUsable(each) ? 1 : 0;
        }
        return width / shown;
    }

    private float tabLeft(Tab which) {
        float x = left;
        for (Tab each : TABS) {
            if (each == which) {
                break;
            }
            x += isUsable(each) ? tabWidth() : 0f;
        }
        return x;
    }

    /** Só há página de pessoa depois de tocar numa, e assim por diante. */
    public boolean isUsable(Tab which) {
        return which == Tab.PERSON ? personId != Chronicle.NONE
                : which != Tab.KINGDOM || kingdomId != Chronicle.NONE;
    }

    // ------------------------------------------------------------------- toque

    /** Chamar depois de {@link ControlBar#layout}. */
    public void layout(LabelRenderer labels, ControlBar controls, float screenHeight, float buttonHeight) {
        gap = labels.scaled(6f);
        left = gap;
        bottom = controls.top() + gap;
        width = Math.min(controls.gameRowLeft() - 2f * gap, controls.screenWidth() * MAX_WIDTH);
        height = screenHeight - gap - bottom;
        tabHeight = buttonHeight * 0.9f;
        page = null; // as linhas quebram em outro lugar
    }

    /** O ponto, com Y para cima, cai na página aberta? */
    public boolean contains(float x, float y) {
        return isOpen() && x >= left && x <= left + width && y >= bottom && y <= bottom + height;
    }

    public void tap(float x, float y) {
        if (y < bottom + height - tabHeight) {
            return;
        }
        Tab touched = tab;
        for (Tab each : TABS) {
            if (isUsable(each) && x >= tabLeft(each)) {
                touched = each;
            }
        }
        if (touched == Tab.CLOSE) {
            close();
        } else if (touched != tab) {
            turnTo(touched);
        }
    }

    public float tabCenterX(Tab which) {
        return tabLeft(which) + tabWidth() / 2f;
    }

    public float tabCenterY() {
        return bottom + height - tabHeight / 2f;
    }

    /** @param pixels quanto o dedo subiu */
    public void scroll(float pixels) {
        scroll = Math.max(0f, Math.min(scroll + pixels, contentHeight - textHeight()));
    }

    private float textHeight() {
        return height - tabHeight - 2f * gap;
    }

    // ----------------------------------------------------------------- desenho

    /** Uma seta sobre a pessoa da página, em unidades de mundo. */
    public void renderMarker(SpriteBatch batch, LabelRenderer labels, float minScale) {
        if (!isOpen() || personId == Chronicle.NONE) {
            return;
        }
        Creature person = text.livingCreature(personId);
        if (person == null) {
            return;
        }
        float scale = Math.max(1f, minScale);
        float x = person.x * TileMapping.TILE_SIZE;
        float y = (simulation.world().height() - person.y) * TileMapping.TILE_SIZE + 19f * scale;
        for (int row = 0; row < 5; row++) {
            labels.fill(batch, Color.BLACK, x - (row + 2f) * scale, y + (row - 1f) * scale,
                    (2f * row + 4f) * scale, 2f * scale);
        }
        for (int row = 0; row < 4; row++) {
            labels.fill(batch, HEADING, x - (row + 1f) * scale, y + row * scale,
                    (2f * row + 2f) * scale, scale);
        }
    }

    /** A página, em pixels de tela. */
    public void render(SpriteBatch batch, LabelRenderer labels) {
        if (!isOpen()) {
            return;
        }
        refresh(labels);
        labels.fill(batch, PAPER, left, bottom, width, height);
        float tabWidth = tabWidth();
        for (Tab each : TABS) {
            if (!isUsable(each)) {
                continue;
            }
            float tabLeft = tabLeft(each);
            labels.drawPlate(batch, tabLeft, bottom + height - tabHeight, tabWidth, tabHeight, each == tab);
            batch.setColor(Color.WHITE);
            labels.drawPlain(batch, each.label, TAB_SIZE, tabLeft + tabWidth / 2f,
                    bottom + height - tabHeight / 2f + labels.capHeight(TAB_SIZE) / 2f);
        }

        // Só o miolo rola: o que passa da beira é cortado.
        batch.flush();
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        HdpiUtils.glScissor(Math.round(left), Math.round(bottom + gap),
                Math.round(width), Math.round(textHeight()));
        float top = bottom + gap + textHeight() + scroll;
        drawIfVisible(batch, labels, page.title, HEADING, TITLE_SIZE, top, heights[0]);
        top -= heights[0];
        for (int i = 0; i < page.lines.size(); i++) {
            ChronicleText.Line line = page.lines.get(i);
            if (line.value != null) {
                drawNumber(batch, labels, line, top, heights[i + 1]);
            } else {
                drawIfVisible(batch, labels, line.text, line.heading ? HEADING : INK, TEXT_SIZE,
                        line.heading ? top - gap : top, heights[i + 1]);
            }
            top -= heights[i + 1];
        }
        batch.flush();
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        drawScrollBar(batch, labels);
    }

    private void drawIfVisible(SpriteBatch batch, LabelRenderer labels, String line, Color color,
                               float size, float top, float lineHeight) {
        if (top >= bottom && top - lineHeight <= bottom + height) {
            labels.drawWrapped(batch, line, color, size, left + 2f * gap, top, width - 5f * gap);
        }
    }

    /** O nome à esquerda, o número à direita e, se for parte de um todo, a barra embaixo. */
    private void drawNumber(SpriteBatch batch, LabelRenderer labels, ChronicleText.Line line,
                            float top, float lineHeight) {
        if (top < bottom || top - lineHeight > bottom + height) {
            return;
        }
        float room = width - 5f * gap;
        float from = left + 2f * gap;
        labels.drawLeft(batch, line.text, INK, TEXT_SIZE, line.isPart ? from + 2f * gap : from, top);
        labels.drawLeft(batch, line.value, INK, TEXT_SIZE,
                from + room - labels.widthOf(line.value, TEXT_SIZE), top);
        if (line.share > 0f) {
            float barTop = top - labels.capHeight(TEXT_SIZE) - 0.9f * gap;
            labels.fill(batch, BAR_ROOM, from, barTop - 0.7f * gap, room, 0.7f * gap);
            labels.fill(batch, line.kingdom == Chronicle.NONE ? BAR
                            : KingdomColor.of(simulation.factions(), line.kingdom),
                    from, barTop - 0.7f * gap, Math.max(gap * 0.5f, room * line.share), 0.7f * gap);
        }
    }

    /** Diz que há mais embaixo: sem ela, ninguém descobre que a página rola. */
    private void drawScrollBar(SpriteBatch batch, LabelRenderer labels) {
        float room = textHeight();
        if (contentHeight <= room) {
            return;
        }
        float bar = Math.max(4f * gap, room * room / contentHeight);
        float travelled = scroll / (contentHeight - room);
        labels.fill(batch, INK, left + width - 1.5f * gap,
                bottom + gap + (room - bar) * (1f - travelled), gap * 0.7f, bar);
    }

    private void refresh(LabelRenderer labels) {
        float now = simulation.elapsedSeconds();
        if (page != null && now - builtAt < 1f) {
            return;
        }
        builtAt = now;
        page = tab == Tab.PERSON ? text.personPage(personId)
                : tab == Tab.KINGDOM ? text.kingdomPage(kingdomId)
                : tab == Tab.NUMBERS ? text.numbersPage(deviceNote) : text.worldPage();
        heights = new float[page.lines.size() + 1];
        heights[0] = labels.heightOf(page.title, TITLE_SIZE, width - 5f * gap) + 2f * gap;
        contentHeight = heights[0];
        for (int i = 0; i < page.lines.size(); i++) {
            ChronicleText.Line line = page.lines.get(i);
            heights[i + 1] = labels.heightOf(line.text, TEXT_SIZE, width - 5f * gap)
                    + (line.heading ? 2.5f : line.share > 0f ? 2.4f : 1.3f) * gap;
            contentHeight += heights[i + 1];
        }
        scroll(0f);
    }
}
