package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.emannuel.mundovivo.sim.Journeys;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.faction.Chronicle;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * A página à esquerda, que rola com o dedo: a crônica de uma pessoa, de um
 * reino ou do mundo, ou o menu, com os mundos salvos e as leis deste.
 *
 * <p>Os botões no alto trocam de página e fecham; o de pessoa e o de reino só
 * aparecem depois de tocar em um. As frases vêm de
 * {@link ChronicleText} e são refeitas uma vez por segundo de jogo, porque
 * o mundo segue enquanto a pessoa lê.
 */
public final class ChroniclePanel {

    /** Os botões do alto, da esquerda para a direita. */
    public enum Tab {
        PERSON("Pessoa"), VILLAGE("Vila"), KINGDOM("Reino"), WATER("Água"), WORLD("História"), NUMBERS("Números"),
        WORLDS("Mundos"), LAWS("Leis"), CLOSE("Fechar");

        private final String label;

        Tab(String label) {
            this.label = label;
        }

        private boolean isMenu() {
            return this == WORLDS || this == LAWS;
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

    /** Folga de uma linha que se toca, e da que volta: o dedo precisa de altura. */
    private static final float LINK_ROOM = 3f;
    private static final float BACK_ROOM = 4f;
    private static final float AFTER_LINKS = 0.9f;

    /** Um botão da página, e a chave dele. */
    private static final float BUTTON_ROOM = 5f;
    private static final float DETAIL_SIZE = 0.8f;
    private static final Color DETAIL = new Color(0.74f, 0.77f, 0.82f, 1f);
    private static final float SWITCH_WIDTH = 7f;
    private static final String WIDEST_STATE = "Desligada";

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
    /** A vila tocada, e o nome dela em número: o lugar dela pode ser de outra depois. */
    private int villageId = Chronicle.NONE;
    private int villageName;
    /** O tile de rio, barragem ou moinho tocado. */
    private int waterTile = Chronicle.NONE;

    /** Por quem se passou, de parente em parente, até a página aberta. */
    private final List<Long> trail = new ArrayList<>();

    private ChronicleText.Page page;

    /** Monta a página dos mundos salvos, que é assunto do jogo. */
    private Supplier<ChronicleText.Page> worlds;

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
        waterTile = Chronicle.NONE;
        villageId = Chronicle.NONE;
        close();
    }

    public void openPerson(Creature person) {
        waterTile = Chronicle.NONE;
        villageId = Chronicle.NONE;
        trail.clear();
        personId = person.id;
        kingdomId = person.factionId;
        turnTo(Tab.PERSON);
    }

    /** A página de alguém citado na página aberta, viva ou não. */
    private void follow(long person) {
        if (tab == Tab.PERSON) {
            trail.add(personId);
        } else {
            trail.clear();
        }
        show(person);
    }

    private void show(long person) {
        personId = person;
        Creature alive = text.livingCreature(person);
        if (alive != null && alive.factionId >= 0) {
            kingdomId = alive.factionId;
        }
        turnTo(Tab.PERSON);
    }

    public void openVillage(int village) {
        waterTile = Chronicle.NONE;
        personId = Chronicle.NONE;
        villageId = village;
        villageName = simulation.villages().nameSeedOf(village);
        kingdomId = simulation.villages().factionOf(village);
        turnTo(Tab.VILLAGE);
    }

    private boolean isVillageStanding() {
        return villageId != Chronicle.NONE && simulation.villages().exists(villageId)
                && simulation.villages().nameSeedOf(villageId) == villageName;
    }

    public void openKingdom(int kingdom) {
        waterTile = Chronicle.NONE;
        villageId = Chronicle.NONE;
        personId = Chronicle.NONE;
        kingdomId = kingdom;
        turnTo(Tab.KINGDOM);
    }

    /** @param tile de um rio, de uma barragem ou de um moinho */
    public void openWater(int tile) {
        personId = Chronicle.NONE;
        kingdomId = Chronicle.NONE;
        waterTile = tile;
        villageId = Chronicle.NONE;
        turnTo(Tab.WATER);
    }

    public void openWorld() {
        waterTile = Chronicle.NONE;
        villageId = Chronicle.NONE;
        personId = Chronicle.NONE;
        kingdomId = Chronicle.NONE;
        turnTo(Tab.WORLD);
    }

    public void openNumbers() {
        waterTile = Chronicle.NONE;
        villageId = Chronicle.NONE;
        personId = Chronicle.NONE;
        kingdomId = Chronicle.NONE;
        turnTo(Tab.NUMBERS);
    }

    /** @param worlds monta a página dos mundos salvos */
    public void setWorlds(Supplier<ChronicleText.Page> worlds) {
        this.worlds = worlds;
    }

    public void openMenu() {
        waterTile = Chronicle.NONE;
        villageId = Chronicle.NONE;
        personId = Chronicle.NONE;
        kingdomId = Chronicle.NONE;
        turnTo(Tab.WORLDS);
    }

    public boolean isMenuOpen() {
        return isOpen() && tab.isMenu();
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

    /** Só há página de pessoa depois de tocar numa; e as do menu não se misturam com as da crônica. */
    public boolean isUsable(Tab which) {
        if (which != Tab.CLOSE && which.isMenu() != isMenuOpen()) {
            return false;
        }
        if (which == Tab.VILLAGE) {
            return isVillageStanding();
        }
        if (which == Tab.WATER) {
            return waterTile != Chronicle.NONE;
        }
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
            tapPage(y);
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

    /** O miolo da página: voltar, trocar a bandeira ou abrir a página de alguém. */
    private void tapPage(float y) {
        if (page == null || y < bottom + gap || y > bottom + gap + textHeight()) {
            return;
        }
        float top = bottom + gap + textHeight() + scroll - heights[0];
        if (y > top) {
            if (canGoBack()) {
                show(trail.remove(trail.size() - 1));
            } else if (tab == Tab.KINGDOM) {
                simulation.factions().changeFlag(kingdomId);
            }
            return;
        }
        for (int i = 0; i < page.lines.size() && y <= top; i++) {
            top -= heights[i + 1];
            if (y > top && page.lines.get(i).person != Chronicle.NONE) {
                follow(page.lines.get(i).person);
                return;
            }
            if (y > top && page.lines.get(i).tap != null) {
                Runnable tap = page.lines.get(i).tap;
                page = null; // o que a página diz pode ter mudado
                tap.run();
                return;
            }
        }
    }

    private boolean canGoBack() {
        return tab == Tab.PERSON && !trail.isEmpty();
    }

    /** O meio da linha {@code index} da página, em pixels de tela, com Y para cima. */
    public float lineCenterY(int index) {
        float top = bottom + gap + textHeight() + scroll;
        for (int i = 0; i <= index; i++) {
            top -= heights[i];
        }
        return top - heights[index + 1] / 2f;
    }

    /** A página aberta, ou nulo. */
    public ChronicleText.Page page() {
        return page;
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
        renderRoute(batch, labels, person, scale);
        float x = person.x * TileMapping.TILE_SIZE;
        float y = (simulation.world().height() - person.y) * TileMapping.TILE_SIZE + 19f * scale;
        arrow(batch, labels, x, y, scale);
    }

    /** Uma seta para baixo, com a ponta no ponto dado: quem está embaixo é quem se olha. */
    static void arrow(SpriteBatch batch, LabelRenderer labels, float x, float y, float scale) {
        for (int row = 0; row < 5; row++) {
            labels.fill(batch, Color.BLACK, x - (row + 2f) * scale, y + (row - 1f) * scale,
                    (2f * row + 4f) * scale, 2f * scale);
        }
        for (int row = 0; row < 4; row++) {
            labels.fill(batch, HEADING, x - (row + 1f) * scale, y + row * scale,
                    (2f * row + 2f) * scale, scale);
        }
    }

    /** Por onde a pessoa vai passar, se está de viagem: um ponto a cada passo. */
    private void renderRoute(SpriteBatch batch, LabelRenderer labels, Creature person, float scale) {
        int journey = simulation.journeys().of(person);
        for (int i = 0; journey != Journeys.NONE && i < simulation.journeys().stepsLeftOf(journey); i++) {
            int tile = simulation.journeys().tileAhead(journey, i);
            float x = (tile % simulation.world().width() + 0.5f) * TileMapping.TILE_SIZE;
            float y = (simulation.world().height() - tile / simulation.world().width() - 0.5f) * TileMapping.TILE_SIZE;
            labels.fill(batch, Color.BLACK, x - 1.5f * scale, y - 1.5f * scale, 3f * scale, 3f * scale);
            labels.fill(batch, HEADING, x - scale, y - scale, 2f * scale, 2f * scale);
        }
    }

    /** A página, em pixels de tela. */
    public void render(SpriteBatch batch, LabelRenderer labels, Flags flags) {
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
        if (tab == Tab.KINGDOM && top - heights[0] <= bottom + height) {
            drawFlag(batch, labels, flags, top);
        } else {
            drawIfVisible(batch, labels, page.title, HEADING, TITLE_SIZE, top, heights[0]);
        }
        if (canGoBack()) {
            drawIfVisible(batch, labels, "< Voltar a " + text.nameOf(trail.get(trail.size() - 1)), INK, TEXT_SIZE,
                    top - heights[0] + BACK_ROOM * gap, heights[0]);
        }
        top -= heights[0];
        for (int i = 0; i < page.lines.size(); i++) {
            ChronicleText.Line line = page.lines.get(i);
            if (line.tap != null) {
                drawButton(batch, labels, line, top, heights[i + 1]);
            } else if (line.person != Chronicle.NONE) {
                drawLink(batch, labels, line, top);
            } else if (line.value != null) {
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

    /** A bandeira, que o toque troca, e o nome do reino ao lado. */
    private void drawFlag(SpriteBatch batch, LabelRenderer labels, Flags flags, float top) {
        float pixel = flagPixel(labels);
        float frame = Flags.WIDTH * pixel + 2f * gap;
        float flagHeight = Flags.HEIGHT * pixel;
        labels.drawPlate(batch, left + gap, top - flagHeight - 2f * gap, frame, flagHeight + 2f * gap, false);
        flags.draw(batch, kingdomId, Math.round(left + 2f * gap), Math.round(top - flagHeight - gap), pixel);
        batch.setColor(Color.WHITE);
        float textLeft = left + frame + 3f * gap;
        labels.drawLeft(batch, page.title, HEADING, TITLE_SIZE, textLeft, top - gap);
        labels.drawLeft(batch, "Toque na bandeira para trocar", INK, 0.8f, textLeft,
                top - gap - labels.capHeight(TITLE_SIZE) - 1.8f * gap);
    }

    private static float flagPixel(LabelRenderer labels) {
        return Math.max(2f, Math.round(labels.scaled(3.4f)));
    }

    /** O nome, o que quer dizer e, se é uma chave, em que ponto ela está. */
    private void drawButton(SpriteBatch batch, LabelRenderer labels, ChronicleText.Line line,
                            float top, float lineHeight) {
        if (top < bottom || top - lineHeight > bottom + height) {
            return;
        }
        float plateHeight = lineHeight - gap;
        labels.drawPlate(batch, left + gap, top - plateHeight, width - 3.5f * gap, plateHeight, false);
        float room = buttonTextWidth(labels, line);
        float textTop = top - BUTTON_ROOM * gap / 3f;
        labels.drawWrapped(batch, line.text, INK, TEXT_SIZE, left + 2.5f * gap, textTop, room);
        if (line.detail != null) {
            labels.drawWrapped(batch, line.detail, DETAIL, DETAIL_SIZE, left + 2.5f * gap,
                    textTop - labels.heightOf(line.text, TEXT_SIZE, room) - gap, room);
        }
        float middle = top - plateHeight / 2f;
        if (line.value == null) {
            labels.drawLeft(batch, ">", HEADING, TEXT_SIZE, left + width - 5f * gap,
                    middle + labels.capHeight(TEXT_SIZE) / 2f);
            return;
        }
        // A palavra diz o que a chave mostra: cor e posição não bastam.
        float stateWidth = stateWidth(labels);
        float center = left + width - 3.5f * gap - stateWidth / 2f;
        float track = SWITCH_WIDTH * gap;
        float knob = 2.2f * gap;
        labels.fill(batch, line.share > 0f ? HEADING : BAR, center - track / 2f, middle + 0.2f * gap, track, knob);
        labels.fill(batch, PAPER, center - track / 2f + 0.3f * gap, middle + 0.5f * gap, track - 0.6f * gap, knob - 0.6f * gap);
        labels.fill(batch, line.share > 0f ? HEADING : BAR,
                center - track / 2f + (track - knob) * line.share, middle + 0.2f * gap, knob, knob);
        batch.setColor(Color.WHITE);
        labels.drawPlain(batch, line.value, DETAIL_SIZE, center, middle - 0.8f * gap);
    }

    private static float stateWidth(LabelRenderer labels) {
        return labels.widthOf(WIDEST_STATE, DETAIL_SIZE);
    }

    private float buttonTextWidth(LabelRenderer labels, ChronicleText.Line line) {
        return width - 7f * gap - (line.value == null ? gap : stateWidth(labels) + 1.5f * gap);
    }

    private float buttonHeight(LabelRenderer labels, ChronicleText.Line line) {
        float room = buttonTextWidth(labels, line);
        float text = labels.heightOf(line.text, TEXT_SIZE, room)
                + (line.detail == null ? 0f : gap + labels.heightOf(line.detail, DETAIL_SIZE, room));
        return Math.max(tabHeight * 0.85f, text + BUTTON_ROOM * gap * 0.8f) + gap;
    }

    /** Uma faixa clara e uma seta: dá para tocar. */
    private void drawLink(SpriteBatch batch, LabelRenderer labels, ChronicleText.Line line,
                          float top) {
        float lineHeight = labels.heightOf(line.text, TEXT_SIZE, linkWidth()) + LINK_ROOM * gap;
        if (top < bottom || top - lineHeight > bottom + height) {
            return;
        }
        labels.fill(batch, BAR_ROOM, left + gap, top - lineHeight + 0.3f * gap, width - 3.5f * gap,
                lineHeight - 0.6f * gap);
        float middle = top - lineHeight / 2f;
        labels.drawWrapped(batch, line.text, INK, TEXT_SIZE, left + 2f * gap,
                top - LINK_ROOM * gap / 2f, linkWidth());
        labels.drawLeft(batch, ">", HEADING, TEXT_SIZE, left + width - 5f * gap,
                middle + labels.capHeight(TEXT_SIZE) / 2f);
    }

    private float linkWidth() {
        return width - 8f * gap;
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
        if (tab == Tab.VILLAGE && !isVillageStanding()) {
            openKingdom(kingdomId); // acabou enquanto se lia
        }
        page = tab == Tab.PERSON ? text.personPage(personId)
                : tab == Tab.KINGDOM ? text.kingdomPage(kingdomId)
                : tab == Tab.VILLAGE ? text.villagePage(villageId)
                : tab == Tab.WATER ? text.waterPage(waterTile)
                : tab == Tab.NUMBERS ? text.numbersPage(deviceNote)
                : tab == Tab.LAWS ? text.lawsPage()
                : tab == Tab.WORLDS ? worlds.get() : text.worldPage();
        heights = new float[page.lines.size() + 1];
        heights[0] = tab == Tab.KINGDOM ? Flags.HEIGHT * flagPixel(labels) + 4f * gap
                : labels.heightOf(page.title, TITLE_SIZE, width - 5f * gap) + 2f * gap
                + (canGoBack() ? BACK_ROOM * gap : 0f);
        contentHeight = heights[0];
        for (int i = 0; i < page.lines.size(); i++) {
            ChronicleText.Line line = page.lines.get(i);
            if (line.tap != null) {
                heights[i + 1] = buttonHeight(labels, line);
                contentHeight += heights[i + 1];
                continue;
            }
            boolean link = line.person != Chronicle.NONE;
            // A última de uma lista de toque se afasta do texto que vem depois.
            boolean last = link && i + 1 < page.lines.size() && page.lines.get(i + 1).person == Chronicle.NONE;
            heights[i + 1] = labels.heightOf(line.text, TEXT_SIZE, link ? linkWidth() : width - 5f * gap)
                    + (last ? LINK_ROOM + AFTER_LINKS : link ? LINK_ROOM : line.heading ? 2.5f : line.share > 0f ? 2.4f : 1.3f) * gap;
            contentHeight += heights[i + 1];
        }
        scroll(0f);
    }
}
