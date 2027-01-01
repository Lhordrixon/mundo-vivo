package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.Simulation;

/** A placa no alto, à esquerda: ano, estação e quanta gente vive. Tocar nela abre os números do mundo, com o resto. */
public final class WorldPlate {

    private static final float YEAR_SIZE = 1.05f;
    private static final float DETAIL_SIZE = 0.85f;
    private static final float LINE_GAP = 1.4f;

    /** Reserva a largura: a placa não muda de tamanho quando o texto muda. */
    private static final String WIDEST = "Ano 000, primavera";

    private Simulation simulation;
    private WorldNumbers numbers;
    private float countedAt;
    private int writtenYear;
    private int writtenPeople;
    private String year;
    private String detail;

    private float left;
    private float bottom;
    private float width;
    private float height;
    private float gap;
    private float iconSize;

    public void show(Simulation next) {
        simulation = next;
        numbers = new WorldNumbers(next);
        countedAt = next.elapsedSeconds();
        writtenYear = -1;
    }

    /** Chamar depois de {@link ControlBar#layout}. */
    public void layout(LabelRenderer labels, ControlBar controls, float screenHeight, float buttonHeight) {
        gap = labels.scaled(6f);
        iconSize = Icons.SIZE * Math.max(1, (int) ((buttonHeight - 2f * gap) / Icons.SIZE));
        left = gap;
        // Em tela baixa o botão é menor que as duas linhas: a placa cresce até caber o texto.
        height = Math.max(buttonHeight, linesHeight(labels) + 2f * gap);
        bottom = screenHeight - gap - height;
        width = Math.min(controls.gameRowLeft() - 2f * gap,
                iconSize + 4f * gap + labels.widthOf(WIDEST, YEAR_SIZE));
    }

    /** O ponto, com Y para cima, cai na placa? */
    public boolean contains(float x, float y) {
        return x >= left && x <= left + width && y >= bottom && y <= bottom + height;
    }

    public float centerX() {
        return left + width / 2f;
    }

    public float centerY() {
        return bottom + height / 2f;
    }

    public void render(SpriteBatch batch, LabelRenderer labels, Icons icons) {
        write();
        labels.drawPlate(batch, left, bottom, width, height, false);
        icons.drawTime(batch, simulation.climate(), left + 1.5f * gap, (float) Math.floor(bottom + (height - iconSize) / 2f), iconSize);
        float textLeft = left + iconSize + 3f * gap;
        float top = bottom + (height + linesHeight(labels)) / 2f;
        labels.drawLeft(batch, year, ChroniclePanel.HEADING, YEAR_SIZE, textLeft, top);
        top -= labels.capHeight(YEAR_SIZE) + LINE_GAP * gap;
        labels.drawLeft(batch, detail, ChroniclePanel.INK, DETAIL_SIZE, textLeft, top);
    }

    private float linesHeight(LabelRenderer labels) {
        return labels.capHeight(YEAR_SIZE) + LINE_GAP * gap + labels.capHeight(DETAIL_SIZE);
    }

    private void write() {
        float now = simulation.elapsedSeconds();
        if (now - countedAt >= 1f) {
            countedAt = now;
            numbers.count();

        }
        if (writtenYear == numbers.year() && writtenPeople == numbers.people()) {
            return;
        }
        writtenYear = numbers.year();
        writtenPeople = numbers.people();
        year = "Ano " + writtenYear + ", " + ChronicleText.season(simulation.climate().season());
        detail = writtenPeople == 0 ? "Ninguém" : writtenPeople + (writtenPeople == 1 ? " pessoa" : " pessoas");
    }
}
