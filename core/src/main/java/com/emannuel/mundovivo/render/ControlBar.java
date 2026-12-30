package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * A fileira de botões no pé da tela.
 *
 * <p>Só desenha e diz qual botão está sob o dedo; o que cada um faz é
 * decisão do {@code MundoVivoGame}. Cada botão diz o próprio estado por
 * escrito ("Reinos: não"), nunca só pela cor.
 *
 * <p>Tudo em pixels de tela, com Y para cima.
 */
public final class ControlBar {

    /** Os botões, da esquerda para a direita, com o maior texto de cada um. */
    public enum Button {
        PAUSE("Continuar"),
        SPEED("Velocidade 5x"),
        KINGDOMS("Reinos: não"),
        NEW_WORLD("Mundo novo");

        /** Reserva a largura: o botão não anda quando o texto dele muda. */
        private final String widest;

        Button(String widest) {
            this.widest = widest;
        }
    }

    private static final Button[] BUTTONS = Button.values();

    private final String[] texts = new String[BUTTONS.length];
    private final float[] lefts = new float[BUTTONS.length];
    private final float[] widths = new float[BUTTONS.length];
    private float bottom;
    private float height;

    public ControlBar() {
        for (Button button : BUTTONS) {
            texts[button.ordinal()] = button.widest;
        }
    }

    public void setText(Button button, String text) {
        texts[button.ordinal()] = text;
    }

    /**
     * Refaz as posições. Chamar quando a tela muda de tamanho, depois de
     * {@link LabelRenderer#resize}.
     *
     * @param minimumHeight altura mínima de um botão, para caber o dedo
     */
    public void layout(LabelRenderer labels, float screenWidth, float minimumHeight) {
        float gap = labels.scaled(8f);
        height = Math.max(minimumHeight, labels.scaled(28f));
        bottom = gap;

        float total = gap * (BUTTONS.length - 1);
        for (int i = 0; i < BUTTONS.length; i++) {
            widths[i] = Math.max(height, labels.widthOf(BUTTONS[i].widest) + labels.scaled(20f));
            total += widths[i];
        }
        float left = (screenWidth - total) / 2f;
        for (int i = 0; i < BUTTONS.length; i++) {
            lefts[i] = left;
            left += widths[i] + gap;
        }
    }

    /** O botão sob o ponto, ou {@code null} se não há nenhum ali. */
    public Button at(float x, float y) {
        if (y < bottom || y > bottom + height) {
            return null;
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (x >= lefts[i] && x <= lefts[i] + widths[i]) {
                return BUTTONS[i];
            }
        }
        return null;
    }

    /** Onde a fileira acaba: avisos entram daqui para cima. */
    public float top() {
        return bottom + height;
    }

    public float centerX(Button button) {
        return lefts[button.ordinal()] + widths[button.ordinal()] / 2f;
    }

    public float centerY() {
        return bottom + height / 2f;
    }

    public void render(SpriteBatch batch, LabelRenderer labels) {
        for (int i = 0; i < BUTTONS.length; i++) {
            labels.drawButton(batch, texts[i], lefts[i], bottom, widths[i], height);
        }
    }
}
