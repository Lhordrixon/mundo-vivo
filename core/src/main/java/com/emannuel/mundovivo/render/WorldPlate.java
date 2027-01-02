package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.Simulation;

/** A placa no alto, à esquerda: ano, estação e quanta gente vive. Tocar nela abre os números do mundo, com o resto. */
public final class WorldPlate {

    private static final float YEAR_SIZE = 1.05f;
    private static final float DETAIL_SIZE = 0.85f;
    private static final float LINE_GAP = 1.4f;

    /** Reserva a largura: a placa não muda de tamanho quando o texto muda. */
    private static final String WIDEST = "~0000 no mundo";

    private Simulation simulation;
    private WorldNumbers numbers;
    private float countedAt;
    private int written = -1;
    private int writtenPeople;
    private String people;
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
        written = -1;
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

    /** Onde a placa acaba, à direita e embaixo, com folga. */
    public float right() {
        return left + width + gap;
    }

    public float left() {
        return left;
    }

    public float bottom() {
        return bottom - gap;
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
        labels.drawLeft(batch, people, ChroniclePanel.HEADING, YEAR_SIZE, textLeft, top);
        top -= labels.capHeight(YEAR_SIZE) + LINE_GAP * gap;
        labels.drawLeft(batch, detail, ChroniclePanel.INK, DETAIL_SIZE, textLeft, top);
    }

    private float linesHeight(LabelRenderer labels) {
        return labels.capHeight(YEAR_SIZE) + LINE_GAP * gap + labels.capHeight(DETAIL_SIZE);
    }

    private static final int FEW = 100;
    private static final int STEP = 50;

    /**
     * Muita gente se diz por alto: um número que sobe e desce sem parar, com
     * gente que nasce e morre do outro lado do mapa, parecia contar os mortos
     * do golpe que se acabou de ver. O número exato está na página do mundo.
     */
    static int about(int people, int shown) {
        if (people < FEW) {
            return people;
        }
        return shown >= FEW && Math.abs(people - shown) < STEP * 4 / 5 ? shown : Math.round(people / (float) STEP) * STEP;
    }

    private void write() {
        float now = simulation.elapsedSeconds();
        if (now - countedAt >= 1f) {
            countedAt = now;
            numbers.count();

        }
        // O ano corre muito mais depressa que a estação: lado a lado, um desmentia o outro. Ele fica na página do mundo.
        int moment = simulation.climate().season().ordinal() * 2 + (simulation.climate().daylight() < 0.5f ? 1 : 0);
        int about = about(numbers.people(), writtenPeople);
        if (written == moment && writtenPeople == about) {
            return;
        }
        written = moment;
        writtenPeople = about;
        people = (writtenPeople == 0 ? "Ninguém" : (writtenPeople >= FEW ? "~" : "") + writtenPeople) + " no mundo";
        String season = ChronicleText.season(simulation.climate().season());
        detail = Character.toUpperCase(season.charAt(0)) + season.substring(1) + (moment % 2 == 1 ? ", noite" : ", dia");
    }
}
