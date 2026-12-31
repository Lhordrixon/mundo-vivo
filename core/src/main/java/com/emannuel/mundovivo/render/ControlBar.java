package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Os botões: no alto, à direita, os do jogo; embaixo, os grupos de poder. Um
 * grupo aberto mostra os poderes dele numa fileira a mais, logo acima.
 *
 * <p>Só desenha e diz qual botão está sob o dedo; o que cada um faz é
 * decisão do {@code MundoVivoGame}. Todo botão tem desenho e nome escrito, e
 * o escolhido ganha uma moldura grossa: nada depende só da cor.
 *
 * <p>Tudo em pixels de tela, com Y para cima.
 */
public final class ControlBar {

    private enum Row { GAME, GROUPS, POWERS }

    /** Os botões de cada fileira, da esquerda para a direita. */
    public enum Button {
        PAUSE(Row.GAME, null, "Continuar"),
        SPEED(Row.GAME, null, "Vel. 5x"),
        KINGDOMS(Row.GAME, null, "Reinos"),
        NEW_WORLD(Row.GAME, null, "Novo"),

        PEOPLE(Row.GROUPS, null, "Gente"),
        NATURE(Row.GROUPS, null, "Natureza"),
        TERRAIN(Row.GROUPS, null, "Terreno"),
        DANGER(Row.GROUPS, null, "Perigo"),

        EARED(Row.POWERS, PEOPLE, "Orelhudo"),
        HORNED(Row.POWERS, PEOPLE, "Chifrudo"),
        HEAL(Row.POWERS, PEOPLE, "Curar"),
        HEALING_RAIN(Row.POWERS, PEOPLE, "Chuva de cura"),

        DEER(Row.POWERS, NATURE, "Cervo"),
        WOLF(Row.POWERS, NATURE, "Lobo"),
        PLANT(Row.POWERS, NATURE, "Plantar"),
        RAIN(Row.POWERS, NATURE, "Chuva"),

        // Na ordem de PlayerPowers.Brush.
        SEA(Row.POWERS, TERRAIN, "Mar"),
        SAND(Row.POWERS, TERRAIN, "Areia"),
        FIELD(Row.POWERS, TERRAIN, "Campo"),
        FOREST(Row.POWERS, TERRAIN, "Floresta"),
        MOUNTAIN(Row.POWERS, TERRAIN, "Montanha"),
        SNOW(Row.POWERS, TERRAIN, "Neve"),

        LIGHTNING(Row.POWERS, DANGER, "Raio"),
        FIRE(Row.POWERS, DANGER, "Fogo"),
        METEOR(Row.POWERS, DANGER, "Meteoro"),
        TORNADO(Row.POWERS, DANGER, "Tornado"),
        QUAKE(Row.POWERS, DANGER, "Terremoto"),
        VOLCANO(Row.POWERS, DANGER, "Vulcão");

        private final Row row;

        /** Em que grupo o poder mora; nulo para o que não é poder. */
        private final Button group;

        /** Também reserva a largura: o botão não anda quando o texto muda. */
        private final String widest;

        Button(Row row, Button group, String widest) {
            this.row = row;
            this.group = group;
            this.widest = widest;
        }

        public String label() {
            return widest;
        }

        public Button group() {
            return group;
        }

        public boolean isGroup() {
            return row == Row.GROUPS;
        }

        public boolean isPower() {
            return row == Row.POWERS;
        }

        public boolean isBrush() {
            return group == TERRAIN;
        }

        /** Usa-se arrastando o dedo, e não só tocando. */
        public boolean isDragged() {
            return isBrush() || this == PLANT;
        }
    }

    private static final Button[] BUTTONS = Button.values();

    /** O nome embaixo do desenho, em relação à letra dos avisos. */
    private static final float LABEL_SCALE = 0.8f;

    private final String[] texts = new String[BUTTONS.length];
    private final boolean[] on = new boolean[BUTTONS.length];
    private final float[] lefts = new float[BUTTONS.length];
    private final float[] bottoms = new float[BUTTONS.length];
    private final float[] widths = new float[BUTTONS.length];
    private float screenWidth;
    private float height;
    private float gap;
    private float iconSize;
    private float labelHeight;

    /** O grupo aberto, ou nulo. */
    private Button open;

    public ControlBar() {
        for (Button button : BUTTONS) {
            texts[button.ordinal()] = button.widest;
        }
    }

    public void setText(Button button, String text) {
        texts[button.ordinal()] = text;
    }

    /** Aceso: poder na mão, camada à mostra, jogo pausado. */
    public void setOn(Button button, boolean value) {
        on[button.ordinal()] = value;
    }

    /** @param group o grupo cujos poderes aparecem; nulo fecha a fileira */
    public void open(Button group) {
        open = group;
    }

    /**
     * Refaz as posições. Chamar quando a tela muda de tamanho, depois de
     * {@link LabelRenderer#resize}.
     *
     * @param minimumHeight altura mínima de um botão, para caber o dedo
     */
    public void layout(LabelRenderer labels, float screenWidth, float screenHeight, float minimumHeight) {
        this.screenWidth = screenWidth;
        gap = labels.scaled(5f);
        height = Math.max(minimumHeight, labels.scaled(46f));
        labelHeight = labels.capHeight(LABEL_SCALE);
        // Múltiplo inteiro do desenho: pixel art esticada pela metade borra.
        float room = height - labelHeight - 3f * gap;
        iconSize = Icons.SIZE * Math.max(1, (int) (room / Icons.SIZE));

        layoutRow(labels, Row.GAME, null, screenHeight - gap - height);
        layoutRow(labels, Row.GROUPS, null, gap);
        for (Button button : BUTTONS) {
            if (button.isGroup()) {
                layoutRow(labels, Row.POWERS, button, height + 2f * gap);
            }
        }
    }

    private void layoutRow(LabelRenderer labels, Row row, Button group, float bottom) {
        float total = -gap;
        for (int i = 0; i < BUTTONS.length; i++) {
            if (BUTTONS[i].row == row && BUTTONS[i].group == group) {
                widths[i] = Math.max(height, labels.widthOf(BUTTONS[i].widest, LABEL_SCALE) + 2f * gap);
                bottoms[i] = bottom;
                total += widths[i] + gap;
            }
        }
        float left = row == Row.GAME ? screenWidth - total - gap : (screenWidth - total) / 2f;
        for (int i = 0; i < BUTTONS.length; i++) {
            if (BUTTONS[i].row == row && BUTTONS[i].group == group) {
                lefts[i] = left;
                left += widths[i] + gap;
            }
        }
    }

    public boolean isVisible(Button button) {
        return !button.isPower() || button.group == open;
    }

    /** O botão sob o ponto, ou {@code null} se não há nenhum ali. */
    public Button at(float x, float y) {
        for (int i = 0; i < BUTTONS.length; i++) {
            if (isVisible(BUTTONS[i])
                    && x >= lefts[i] && x <= lefts[i] + widths[i]
                    && y >= bottoms[i] && y <= bottoms[i] + height) {
                return BUTTONS[i];
            }
        }
        return null;
    }

    /** Onde os botões de baixo acabam: avisos entram daqui para cima. */
    public float top() {
        return open != null ? 2f * (height + gap) : height + gap;
    }

    float screenWidth() {
        return screenWidth;
    }

    /** Onde começa a fileira do alto; à esquerda dela o canto é livre. */
    public float gameRowLeft() {
        return lefts[Button.PAUSE.ordinal()];
    }

    public float centerX(Button button) {
        return lefts[button.ordinal()] + widths[button.ordinal()] / 2f;
    }

    public float centerY(Button button) {
        return bottoms[button.ordinal()] + height / 2f;
    }

    public void render(SpriteBatch batch, LabelRenderer labels, Icons icons) {
        for (int i = 0; i < BUTTONS.length; i++) {
            if (!isVisible(BUTTONS[i])) {
                continue;
            }
            labels.drawPlate(batch, lefts[i], bottoms[i], widths[i], height, on[i]);
            float content = iconSize + gap + labelHeight;
            float base = bottoms[i] + (height - content) / 2f;
            icons.draw(batch, BUTTONS[i], on[i],
                    (float) Math.floor(lefts[i] + (widths[i] - iconSize) / 2f),
                    (float) Math.floor(base + labelHeight + gap), iconSize);
            labels.drawPlain(batch, texts[i], LABEL_SCALE,
                    lefts[i] + widths[i] / 2f, base + labelHeight);
        }
    }
}
