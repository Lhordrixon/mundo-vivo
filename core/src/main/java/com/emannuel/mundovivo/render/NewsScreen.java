package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.emannuel.mundovivo.sim.Monsters;
import com.emannuel.mundovivo.sim.creature.Species;

import java.util.ArrayList;
import java.util.List;

/**
 * A tela de novidades: o nome do lançamento e, para cada coisa nova, o desenho
 * dela se mexendo. Abre sozinha na primeira vez depois de atualizar e mora no
 * menu. Tocar num quadro faz pular o que há nele.
 */
public final class NewsScreen {

    /** Sobe a cada etapa publicada: quem já viu a de antes vê de novo. */
    public static final int EDITION = 3;

    public static final String TITLE = "Era das Lendas";
    private static final String CLOSE = "Jogar";

    private static final Color SHADE = new Color(0.07f, 0.05f, 0.09f, 0.88f);
    private static final Color GOLD = new Color(Palette.FIRE_3);
    private static final Color PALE = new Color(Palette.SAND_2);
    private static final Color CLOTH = new Color(Palette.RED_3);
    private static final Color OTHER_CLOTH = new Color(Palette.SEA_3);
    private static final Color WATER = new Color(Palette.SEA_3);
    private static final Color DEEP = new Color(Palette.SEA_2);
    private static final Color GRASS = new Color(Palette.LEAF_3);
    private static final Color GRASS_EDGE = new Color(Palette.LEAF_2);

    /** Desenha uma novidade em pé no ponto dado. */
    private interface Act {
        void draw(SpriteBatch batch, float x, float y, float pixel, float time, float hop);
    }

    /** Um quadro: o nome, uma linha, e o desenho. O cabeçalho de uma seção não tem desenho. */
    private static final class Card {
        final String name;
        final String line;
        final int tall;
        final Act act;
        /** Pisa na água, e não no capim. */
        boolean sea;
        long touchedAt;
        float left;
        float top;

        Card(String name, String line, int tall, Act act) {
            this.name = name;
            this.line = line;
            this.tall = tall;
            this.act = act;
        }
    }

    private final List<Card> cards = new ArrayList<>();
    private final Icons icons;
    private boolean open;
    private float time;
    private float scroll;
    private float contentHeight;

    private float screenWidth;
    private float screenHeight;
    private float gap;
    private float headHeight;
    private float footHeight;
    private float cardWidth;
    private float cardHeight;
    private float sectionHeight;
    private float buttonWidth;

    public NewsScreen(Icons icons) {
        this.icons = icons;
        section("Três lendárias: raras, enormes, e o mundo muda onde passam");
        monster(Monsters.Kind.CINZARRA, "Vem do céu e sopra fogo", AIR);
        monster(Monsters.Kind.MAREGAO, "Sobe do mar e traz a maré", SEA);
        monster(Monsters.Kind.GALHAFLOR, "Onde pisa, nasce mata", GROUND);
        section("Seis monstros, cada um com a sua mania");
        monster(Monsters.Kind.TROLHO, "Pedra de dia, quebra casa de noite", GROUND);
        monster(Monsters.Kind.MINHOCAO, "Sai do chão e engole", GROUND);
        monster(Monsters.Kind.BRASIDO, "Queima onde pisa; chuva o apaga", GROUND);
        monster(Monsters.Kind.GEADAO, "Gela o mar e anda por cima", GROUND);
        monster(Monsters.Kind.RAIZUDO, "Planta mata, bate em lenhador", GROUND);
        monster(Monsters.Kind.GOSMAO, "Morto, vira dois menores", GROUND);
        section("Quatro povos novos, cada um com a sua casa e o seu jeito");
        people(Species.GILLED, "Nada, e mora em cima da água", CLOTH);
        people(Species.DELVER, "Passa por dentro da montanha", OTHER_CLOTH);
        people(Species.FEATHERED, "Voa por cima do mar", CLOTH);
        people(Species.CAPPED, "Planta, e acolhe todo mundo", OTHER_CLOTH);
        section("Dez bichos novos");
        animal(Species.SHEEP, "Rebanho manso", GROUND);
        animal(Species.BISON, "Manada que revida", GROUND);
        animal(Species.RABBIT, "Anda aos pulos", GROUND);
        animal(Species.BOAR, "Não foge: investe", GROUND);
        animal(Species.BEAR, "Caça sozinho", GROUND);
        animal(Species.TURTLE, "Fecha-se no casco", GROUND);
        animal(Species.SHARK, "Ronda e salta no bote", SEA);
        animal(Species.FISH, "Cardume que pula", SEA);
        animal(Species.GULL, "Bando na beira do mar", AIR);
        animal(Species.FALCON, "Plana alto e mergulha", AIR);
        section("Tudo redesenhado, ponto a ponto");
        being("Orelhudo", "Novo corpo, novo andar", icons.people().figure(Species.EARED, false, false), CLOTH);
        being("Chifrudo", "Chifres que se veem de longe", icons.people().figure(Species.HORNED, false, true), OTHER_CLOTH);
        being("Cervo", "O macho tem galhada", icons.animals().figure(Species.DEER, false, true), CLOTH);
        being("Lobo", "Corre, arma o bote e morde", icons.animals().figure(Species.WOLF, false, false), CLOTH);
        section("O mundo sente o seu dedo");
        cards.add(new Card("Toque em alguém", "Dá um pulo e responde", 22, (batch, x, y, pixel, now, hop) -> {
            float jump = Math.max(hop, CreatureRenderer.hopAt(now % 1.6f));
            stand(batch, icons.people().figure(Species.EARED, true, false), x, y, pixel, now, jump, CLOTH);
        }));
        cards.add(new Card("Toque na árvore", "Ela treme e solta folhas", 34, (batch, x, y, pixel, now, hop) -> {
            float t = now % 1.6f;
            float shake = t < 0.5f ? Math.round(2f * Math.sin(t * 40f) * (1f - 2f * t)) : 0f;
            batch.setColor(Color.WHITE);
            icons.tree().draw(batch, x + shake * pixel, y + hop * pixel, pixel);
        }));
        cards.add(new Card("Quem cai fica no chão", "Tomba, e some devagar", 20, (batch, x, y, pixel, now, hop) -> {
            float t = now % 3f;
            Figure fallen = icons.people().figure(Species.HORNED, false, false);
            fallen.draw(batch, t < 1.2f ? Figure.Gesture.STAND : Figure.Gesture.DIE,
                    t < 1.2f ? (int) (t / 0.4f) : t < 1.5f ? 0 : 1, x, y + hop * pixel, pixel, false, Color.WHITE, OTHER_CLOTH);
        }));
    }

    private static final int GROUND = 0;
    private static final int SEA = 1;
    private static final int AIR = 2;

    /** Alguém de um povo, andando na frente da casa dele. */
    private void people(Species species, String line, Color cloth) {
        Figure figure = icons.people().figure(species, false, false);
        cards.add(new Card(ChronicleText.speciesOf(species), line, 32, (batch, x, y, pixel, now, hop) -> {
            icons.drawHouse(batch, species, (float) Math.floor(x - 14f * pixel), y, pixel, cloth);
            stand(batch, figure, (float) Math.floor(x + 16f * pixel), y, pixel, now, hop, cloth);
        }));
    }

    private void animal(Species species, String line, int home) {
        Figure figure = icons.animals().figure(species, false, false);
        Card card = new Card(ChronicleText.speciesOf(species), line, home == AIR ? 26 : Math.max(20, figure.tall),
                (batch, x, y, pixel, now, hop) -> {
                    if (home == GROUND) {
                        stand(batch, figure, x, y, pixel, now, hop, Color.WHITE);
                        return;
                    }
                    batch.setColor(Color.WHITE);
                    float up = 0f;
                    if (home == AIR) {
                        figure.shadow().draw(batch, x, y, pixel);
                        up = 9f + Math.round(2f * (float) Math.sin(now * 2f));
                    }
                    boolean acts = now % 3f > 2.4f;
                    figure.draw(batch, acts ? Figure.Gesture.ACT : Figure.Gesture.WALK,
                            (int) (acts ? (now % 3f - 2.4f) / 0.2f : now / 0.16f), x, y + (up + hop) * pixel, pixel, false,
                            Color.WHITE, Color.WHITE);
                });
        card.sea = home == SEA;
        cards.add(card);
    }

    /** Um monstro ou uma lendária: anda, age, e de novo. A que voa, voa; a do mar sai da água. */
    private void monster(Monsters.Kind kind, String line, int home) {
        Figure figure = icons.monsters().figure(kind);
        int room = Math.max(figure.tall + (home == AIR ? 14 : 0), Math.round(figure.wide * 0.62f));
        Card card = new Card(ChronicleText.monsterName(kind), line, room, (batch, x, y, pixel, now, hop) -> {
            float t = now % 5f;
            Figure.Gesture gesture = t < 3f ? Figure.Gesture.WALK : t < 3.6f ? Figure.Gesture.STAND : Figure.Gesture.ACT;
            float pace = kind == Monsters.Kind.CINZARRA ? 0.16f : kind.isLegend() ? 0.26f : 0.2f;
            int frame = (int) (gesture == Figure.Gesture.ACT ? Math.min(2f, (t - 3.6f) / 0.25f) : t / pace);
            float up = 0f;
            batch.setColor(Color.WHITE);
            if (home != SEA) {
                figure.shadow().draw(batch, x, y, pixel);
            }
            if (home == AIR) {
                up = 12f + Math.round(2f * (float) Math.sin(now * 1.5f));
            }
            figure.draw(batch, gesture, frame, x, y + (up + hop) * pixel, pixel, false, Color.WHITE, Color.WHITE);
        });
        card.sea = home == SEA;
        cards.add(card);
    }

    private void section(String name) {
        cards.add(new Card(name, null, 0, null));
    }

    /** Um ser que anda, para, age e anda de novo. */
    private void being(String name, String line, Figure figure, Color cloth) {
        cards.add(new Card(name, line, figure.tall, (batch, x, y, pixel, now, hop) ->
                stand(batch, figure, x, y, pixel, now, hop, cloth)));
    }

    private static void stand(SpriteBatch batch, Figure figure, float x, float y, float pixel, float now, float hop,
                              Color cloth) {
        float t = now % 5f;
        Figure.Gesture gesture = t < 2.4f ? Figure.Gesture.WALK : t < 3.2f ? Figure.Gesture.STAND : Figure.Gesture.ACT;
        batch.setColor(Color.WHITE);
        figure.shadow().draw(batch, x, y, pixel);
        figure.draw(batch, gesture, (int) (t / 0.16f), x, y + hop * pixel, pixel, false, Color.WHITE, cloth);
    }

    // ----------------------------------------------------------- abrir e fechar

    public void open() {
        open = true;
        time = 0f;
        scroll = 0f;
    }

    public void close() {
        open = false;
    }

    public boolean isOpen() {
        return open;
    }

    // ------------------------------------------------------------------ medidas

    public void layout(LabelRenderer labels, float width, float height, float button) {
        screenWidth = width;
        screenHeight = height;
        gap = labels.scaled(8f);
        headHeight = labels.capHeight(2f) + labels.capHeight(1f) + 4f * gap;
        footHeight = button + 2f * gap;
        buttonWidth = labels.widthOf(CLOSE, 1.3f) + 12f * gap;
        sectionHeight = labels.capHeight(1.1f) + 3f * gap;
        float room = width - 4f * gap;
        int most = 0;
        int inSection = 0;
        for (Card card : cards) {
            inSection = card.act == null ? 0 : inSection + 1;
            most = Math.max(most, inSection);
        }
        int columns = Math.max(2, Math.min(most, (int) (room / labels.scaled(168f))));
        cardWidth = (room - (columns - 1) * gap) / columns;
        cardHeight = labels.scaled(150f);
        float top = 0f;
        int column = 0;
        for (Card card : cards) {
            if (card.act == null) {
                if (column > 0) {
                    top += cardHeight + gap;
                    column = 0;
                }
                card.left = 2f * gap;
                card.top = top;
                top += sectionHeight;
                continue;
            }
            card.left = 2f * gap + column * (cardWidth + gap);
            card.top = top;
            if (++column == columns) {
                column = 0;
                top += cardHeight + gap;
            }
        }
        contentHeight = top + (column > 0 ? cardHeight + gap : 0f);
    }

    private float middleTop() {
        return screenHeight - headHeight;
    }

    private float middleHeight() {
        return middleTop() - footHeight;
    }

    /** @param pixels quanto o dedo subiu */
    public void scroll(float pixels) {
        scroll = Math.max(0f, Math.min(scroll + pixels, contentHeight - middleHeight()));
    }

    /** O ponto com Y para cima. @return se tocou num quadro */
    public boolean tap(float x, float y) {
        if (y <= footHeight) {
            if (Math.abs(x - screenWidth / 2f) <= buttonWidth / 2f + gap) {
                close();
            }
            return false;
        }
        for (Card card : cards) {
            float top = middleTop() + scroll - card.top;
            if (card.act != null && y < middleTop() && x >= card.left && x <= card.left + cardWidth && y <= top
                    && y >= top - cardHeight) {
                card.touchedAt = System.nanoTime();
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ desenho

    public void render(SpriteBatch batch, LabelRenderer labels, float delta) {
        time += delta;
        labels.fill(batch, SHADE, 0f, 0f, screenWidth, screenHeight);

        batch.flush();
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        HdpiUtils.glScissor(0, Math.round(footHeight), Math.round(screenWidth), Math.round(middleHeight()));
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            float top = middleTop() + scroll - card.top;
            if (top - cardHeight > middleTop() || top < footHeight) {
                continue;
            }
            if (card.act == null) {
                labels.drawLeft(batch, card.name, PALE, 1.1f, card.left + gap, top - gap);
            } else {
                drawCard(batch, labels, card, top, i);
            }
        }
        batch.flush();
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);

        labels.drawPlate(batch, -2f * gap, middleTop(), screenWidth + 4f * gap, headHeight + 2f * gap, false);
        batch.setColor(Color.WHITE);
        labels.drawPlain(batch, "Novidades", 1f, screenWidth / 2f, screenHeight - gap);
        labels.drawTitle(batch, TITLE, GOLD, 2f, screenWidth / 2f, screenHeight - 2f * gap - labels.capHeight(1f));
        labels.drawPlate(batch, -2f * gap, -2f * gap, screenWidth + 4f * gap, footHeight + 2f * gap, false);
        float buttonHeight = footHeight - 2f * gap;
        labels.drawPlate(batch, (screenWidth - buttonWidth) / 2f, gap, buttonWidth, buttonHeight, true);
        labels.drawPlain(batch, CLOSE, 1.3f, screenWidth / 2f, gap + buttonHeight / 2f + labels.capHeight(1.3f) / 2f);
    }

    private void drawCard(SpriteBatch batch, LabelRenderer labels, Card card, float top, int number) {
        float bottom = top - cardHeight;
        float textRoom = labels.capHeight(1f) + labels.capHeight(0.75f) + 3f * gap;
        labels.drawPlate(batch, card.left, bottom, cardWidth, cardHeight, card.touchedAt != 0L);
        // Um pedaço de chão para pisar.
        float groundTop = bottom + textRoom + gap * 1.6f;
        labels.fill(batch, card.sea ? DEEP : GRASS_EDGE, card.left + gap, bottom + textRoom, cardWidth - 2f * gap, gap * 1.6f);
        labels.fill(batch, card.sea ? WATER : GRASS, card.left + gap, bottom + textRoom + gap * 0.6f, cardWidth - 2f * gap, gap);
        float room = top - groundTop - gap;
        float pixel = Math.max(1f, Math.min((int) (room / (card.tall + 4f)), 10f));
        float hop = CreatureRenderer.hop(card.touchedAt);
        card.act.draw(batch, (float) Math.floor(card.left + cardWidth / 2f), (float) Math.floor(groundTop - gap * 0.4f),
                pixel, time + number * 0.7f, hop);
        batch.setColor(Color.WHITE);
        labels.drawPlain(batch, card.name, 1f, card.left + cardWidth / 2f, bottom + textRoom - gap * 0.8f);
        labels.drawTitle(batch, card.line, PALE, 0.75f, card.left + cardWidth / 2f,
                bottom + gap + labels.capHeight(0.75f));
    }
}
