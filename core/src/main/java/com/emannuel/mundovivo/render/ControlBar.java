package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.Monsters;
import com.emannuel.mundovivo.sim.Spells;
import com.emannuel.mundovivo.sim.Summons;
import com.emannuel.mundovivo.sim.PlayerPowers;
import com.emannuel.mundovivo.sim.creature.Species;

/**
 * Os botões: no alto, à direita, os do jogo; embaixo, os grupos de poder. Um
 * grupo aberto mostra os poderes dele numa fileira a mais, logo acima. Com um
 * poder de arrastar na mão aparece ainda, à direita, o tamanho do pincel.
 *
 * <p>Só desenha e diz qual botão está sob o dedo; o que cada um faz é
 * decisão do {@code MundoVivoGame}. Todo botão tem desenho e nome escrito, e
 * o escolhido ganha uma moldura grossa: nada depende só da cor.
 *
 * <p>Tudo em pixels de tela, com Y para cima.
 */
public final class ControlBar {

    private enum Row { CLOCK, GAME, GROUPS, POWERS, HAND }

    /** Os botões de cada fileira, da esquerda para a direita. */
    public enum Button {
        PAUSE(Row.CLOCK, null, "Continuar"),
        SPEED(Row.CLOCK, null, "10x"),
        MORE(Row.CLOCK, null, "Mais"),
        KINGDOMS(Row.GAME, null, "Reinos"),
        SOUND(Row.GAME, null, "Som"),
        MENU(Row.GAME, null, "Menu"),

        PEOPLE(Row.GROUPS, null, "Gente"),
        NATURE(Row.GROUPS, null, "Natureza"),
        MONSTERS(Row.GROUPS, null, "Monstros"),
        BLESSINGS(Row.GROUPS, null, "Bênçãos"),
        CURSES(Row.GROUPS, null, "Maldições"),
        SUMMONS(Row.GROUPS, null, "Invocações"),
        TERRAIN(Row.GROUPS, null, "Terreno"),
        DANGER(Row.GROUPS, null, "Perigo"),
        ERASE(Row.GROUPS, null, "Apagar"),

        EARED(PEOPLE, "Orelhudo", Species.EARED),
        HORNED(PEOPLE, "Chifrudo", Species.HORNED),
        GILLED(PEOPLE, "Guelrudo", Species.GILLED),
        DELVER(PEOPLE, "Toupeiro", Species.DELVER),
        FEATHERED(PEOPLE, "Plumado", Species.FEATHERED),
        CAPPED(PEOPLE, "Chapeludo", Species.CAPPED),
        HEAL(Row.POWERS, PEOPLE, "Curar"),
        HEALING_RAIN(Row.POWERS, PEOPLE, "Chuva de cura"),
        WAR(Row.POWERS, PEOPLE, "Guerra"),
        PEACE(Row.POWERS, PEOPLE, "Paz"),

        PLANT(Row.POWERS, NATURE, "Plantar"),
        RAIN(Row.POWERS, NATURE, "Chuva"),
        DEER(NATURE, "Cervo", Species.DEER),
        WOLF(NATURE, "Lobo", Species.WOLF),
        SHEEP(NATURE, "Lanudo", Species.SHEEP),
        BISON(NATURE, "Bisonho", Species.BISON),
        BEAR(NATURE, "Ursão", Species.BEAR),
        GULL(NATURE, "Gaivão", Species.GULL),
        FALCON(NATURE, "Rasante", Species.FALCON),
        RABBIT(NATURE, "Sáltico", Species.RABBIT),
        BOAR(NATURE, "Javardo", Species.BOAR),
        TURTLE(NATURE, "Cascudo", Species.TURTLE),
        SHARK(NATURE, "Barbatão", Species.SHARK),
        FISH(NATURE, "Prateado", Species.FISH),

        TROLHO(MONSTERS, "Trolho", Monsters.Kind.TROLHO),
        MINHOCAO(MONSTERS, "Minhocão", Monsters.Kind.MINHOCAO),
        BRASIDO(MONSTERS, "Brasido", Monsters.Kind.BRASIDO),
        GEADAO(MONSTERS, "Geadão", Monsters.Kind.GEADAO),
        RAIZUDO(MONSTERS, "Raizudo", Monsters.Kind.RAIZUDO),
        GOSMAO(MONSTERS, "Gosmão", Monsters.Kind.GOSMAO),
        CINZARRA(MONSTERS, "Cinzarra", Monsters.Kind.CINZARRA),
        MAREGAO(MONSTERS, "Maregão", Monsters.Kind.MAREGAO),
        GALHAFLOR(MONSTERS, "Galhaflor", Monsters.Kind.GALHAFLOR),

        FARTURA(BLESSINGS, "Fartura", Spells.Kind.FARTURA),
        BERCO(BLESSINGS, "Berço", Spells.Kind.BERCO),
        ESCUDO(BLESSINGS, "Escudo", Spells.Kind.ESCUDO),
        PRIMAVERA(BLESSINGS, "Primavera", Spells.Kind.PRIMAVERA),
        VIGOR(BLESSINGS, "Vigor", Spells.Kind.VIGOR),
        MUTIRAO(BLESSINGS, "Mutirão", Spells.Kind.MUTIRAO),

        PESTE(CURSES, "Peste", Spells.Kind.PESTE),
        SECA(CURSES, "Seca", Spells.Kind.SECA),
        GAFANHOTOS(CURSES, "Gafanhotos", Spells.Kind.GAFANHOTOS),
        SONO(CURSES, "Sono", Spells.Kind.SONO),
        NEVASCA(CURSES, "Nevasca", Spells.Kind.NEVASCA),
        GRANIZO(CURSES, "Granizo", Spells.Kind.GRANIZO),

        SENTINELA(SUMMONS, "Sentinela", Summons.Kind.SENTINELA),
        AGUACEIRA(SUMMONS, "Aguaceira", Summons.Kind.AGUACEIRA),
        VAGALUMES(SUMMONS, "Vagalumes", Summons.Kind.VAGALUMES),
        BALEIAO(SUMMONS, "Baleião", Summons.Kind.BALEIAO),
        OBREIRO(SUMMONS, "Obreiro", Summons.Kind.OBREIRO),
        ABELHAO(SUMMONS, "Abelhão", Summons.Kind.ABELHAO),
        // Na ordem de PlayerPowers.Brush.
        SEA(Row.POWERS, TERRAIN, "Mar"),
        SAND(Row.POWERS, TERRAIN, "Areia"),
        FIELD(Row.POWERS, TERRAIN, "Campo"),
        FOREST(Row.POWERS, TERRAIN, "Floresta"),
        MOUNTAIN(Row.POWERS, TERRAIN, "Montanha"),
        SNOW(Row.POWERS, TERRAIN, "Neve"),
        DAM(Row.POWERS, TERRAIN, "Barragem"),

        LIGHTNING(Row.POWERS, DANGER, "Raio"),
        FIRE(Row.POWERS, DANGER, "Fogo"),
        METEOR(Row.POWERS, DANGER, "Meteoro"),
        TORNADO(Row.POWERS, DANGER, "Tornado"),
        QUAKE(Row.POWERS, DANGER, "Terremoto"),
        VOLCANO(Row.POWERS, DANGER, "Vulcão"),

        ERASE_GROUND(Row.POWERS, ERASE, "Borracha"),
        DEMOLISH(Row.POWERS, ERASE, "Construção"),
        ERASE_LIFE(Row.POWERS, ERASE, "Vida"),

        BACK(Row.HAND, null, "Voltar"),
        SIZE(Row.HAND, null, "Pincel 15"),
        RELEASE(Row.HAND, null, "Soltar"),
        POWERS(Row.HAND, null, "Barragem....");

        private final Row row;

        /** Em que grupo o poder mora; nulo para o que não é poder. */
        private final Button group;

        /** Também reserva a largura: o botão não anda quando o texto muda. */
        private final String widest;

        /** Quem este poder cria, ou nulo. */
        public final Species species;

        /** O monstro ou a lendária que este poder chama, ou nulo. */
        public final Monsters.Kind monster;

        /** A bênção ou a maldição que este poder solta, ou nulo. */
        public final Spells.Kind spell;

        /** Quem este poder chama para trabalhar, ou nulo. */
        public final Summons.Kind summon;

        Button(Row row, Button group, String widest) {
            this(row, group, widest, null, null, null, null);
        }

        Button(Button group, String widest, Species species) {
            this(Row.POWERS, group, widest, species, null, null, null);
        }

        Button(Button group, String widest, Monsters.Kind monster) {
            this(Row.POWERS, group, widest, null, monster, null, null);
        }

        Button(Button group, String widest, Spells.Kind spell) {
            this(Row.POWERS, group, widest, null, null, spell, null);
        }

        Button(Button group, String widest, Summons.Kind summon) {
            this(Row.POWERS, group, widest, null, null, null, summon);
        }

        Button(Row row, Button group, String widest, Species species, Monsters.Kind monster, Spells.Kind spell,
               Summons.Kind summon) {
            this.species = species;
            this.monster = monster;
            this.spell = spell;
            this.summon = summon;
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
            return group == TERRAIN && this != DAM;
        }

        /** Usa-se arrastando o dedo, e não só tocando. */
        public boolean isDragged() {
            return isBrush() || this == PLANT || group == ERASE;
        }

        /** O poder que vem para a mão assim que o grupo abre: um toque a menos. */
        public Button first() {
            switch (this) {
                case PEOPLE:  return EARED;
                case NATURE:  return PLANT;
                case MONSTERS: return TROLHO;
                case BLESSINGS: return FARTURA;
                case CURSES:  return PESTE;
                case SUMMONS: return SENTINELA;
                case TERRAIN: return SEA;
                case DANGER:  return LIGHTNING;
                case ERASE:   return ERASE_LIFE;
                default:      return null;
            }
        }

        /**
         * De quantos em quantos tiles o poder se repete num arraste, quando
         * não é o pincel que decide. Zero para os que só fazem sentido num
         * toque: escolher reinos e erguer barragem.
         */
        public float spacing() {
            if (species != null) {
                return 2f;
            }
            if (monster != null) {
                return 9f;
            }
            switch (this) {
                case FIRE:
                    return 2f;
                case HEAL:
                    return 3f;
                case LIGHTNING:
                    return 5f;
                case RAIN: case HEALING_RAIN:
                    return 8f;
                case METEOR: case TORNADO: case QUAKE: case VOLCANO:
                    return 14f;
                default:
                    return 0f;
            }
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

    /** A fileira dos poderes está à mostra? Recolhida, só fica o botão que a abre. */
    private boolean unfolded;

    /** Som, reinos e menu estão à mostra? */
    private boolean more;

    /** O poder na mão, ou nulo: recolhida a barra, é ele que aparece no botão. */
    private Button held;

    /** O tamanho do pincel, ou nulo se o que está na mão não tem. */
    private PlayerPowers.Size size;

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
        if (group != open) {
            offset = 0f;
        }
        open = group;
    }

    /** Mostra ou recolhe os poderes. Recolhida, a barra não tapa o mapa. */
    public void unfold(boolean value) {
        unfolded = value;
    }

    public boolean isUnfolded() {
        return unfolded;
    }

    public void showMore(boolean value) {
        more = value;
    }

    public void hold(Button power) {
        held = power;
        setText(Button.POWERS, power == null ? "Poderes" : power.label());
    }

    /** Quanto a fileira de poderes já correu para a esquerda. */
    private float offset;

    /** Quanto ela pode correr: o que sobra dela para fora da tela. */
    private float hidden() {
        float right = 0f;
        for (int i = 0; i < BUTTONS.length; i++) {
            if (open != null && BUTTONS[i].group == open) {
                right = Math.max(right, lefts[i] + widths[i]);
            }
        }
        return Math.max(0f, right + gap - screenWidth);
    }

    /** O dedo está na fileira de poderes, e ela não cabe na tela? */
    public boolean canScroll(float x, float y) {
        return unfolded && open != null && hidden() > 0f && y < height + 1.5f * gap;
    }

    /** @param pixels quanto o dedo andou para a esquerda */
    public void scroll(float pixels) {
        offset = Math.max(0f, Math.min(hidden(), offset + pixels));
    }

    /** O toque numa das setas das pontas corre a fileira. @return se foi numa delas */
    public boolean page(float x, float y) {
        if (!canScroll(x, y)) {
            return false;
        }
        boolean back = offset > 1f && x < 4f * gap;
        if (back || offset < hidden() - 1f && x > screenWidth - 4f * gap) {
            scroll((back ? -0.7f : 0.7f) * screenWidth);
            return true;
        }
        return false;
    }

    private float leftOf(int i) {
        if (BUTTONS[i].row != Row.HAND) {
            return BUTTONS[i].row == Row.POWERS ? lefts[i] - offset : lefts[i];
        }
        // Encostados no canto: quem está escondido não deixa buraco.
        float left = screenWidth - gap - widths[i];
        for (int j = i + 1; j < BUTTONS.length; j++) {
            left -= isVisible(BUTTONS[j]) ? widths[j] + gap : 0f;
        }
        return left;
    }

    /** A fileira da mão fica no pé da tela, e sobe quando os poderes se abrem. */
    private float bottomOf(int i) {
        return BUTTONS[i].row == Row.HAND && unfolded ? height + 2f * gap : bottoms[i];
    }

    /** @param size o tamanho do pincel na mão; nulo esconde o botão dele */
    public void showSize(PlayerPowers.Size size) {
        this.size = size;
        if (size != null) {
            setText(Button.SIZE, "Pincel " + size.width());
        }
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

        layoutRow(labels, Row.CLOCK, null, screenHeight - gap - height);
        layoutRow(labels, Row.GAME, null, screenHeight - 2f * (gap + height));
        layoutRow(labels, Row.GROUPS, null, gap);
        layoutRow(labels, Row.HAND, null, gap);
        for (Button button : BUTTONS) {
            if (button.isGroup()) {
                layoutRow(labels, Row.POWERS, button, gap);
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
        float left = row == Row.CLOCK || row == Row.GAME ? screenWidth - total - gap : Math.max(gap, (screenWidth - total) / 2f);
        for (int i = 0; i < BUTTONS.length; i++) {
            if (BUTTONS[i].row == row && BUTTONS[i].group == group) {
                lefts[i] = left;
                left += widths[i] + gap;
            }
        }
    }

    public boolean isVisible(Button button) {
        switch (button.row) {
            case CLOCK:  return true;
            case GAME:   return more;
            case GROUPS: return unfolded && open == null;
            case POWERS: return unfolded && button.group == open;
            default:     break;
        }
        switch (button) {
            case BACK:    return unfolded && open != null;
            case SIZE:    return size != null;
            case RELEASE: return held != null;
            default:      return true;
        }
    }

    /** O botão sob o ponto, ou {@code null} se não há nenhum ali. */
    public Button at(float x, float y) {
        for (int i = 0; i < BUTTONS.length; i++) {
            if (isVisible(BUTTONS[i])
                    && x >= leftOf(i) && x <= leftOf(i) + widths[i]
                    && y >= bottomOf(i) && y <= bottomOf(i) + height) {
                return BUTTONS[i];
            }
        }
        return null;
    }

    /** Onde os botões de baixo acabam: avisos entram daqui para cima. */
    public float top() {
        return unfolded ? 2f * (height + gap) : height + gap;
    }

    float screenWidth() {
        return screenWidth;
    }

    /** Onde acabam os botões do alto; abaixo deles a direita é livre. */
    float gameRowBottom() {
        return bottoms[(more ? Button.MENU : Button.PAUSE).ordinal()];
    }

    /** Onde começa a fileira do alto; à esquerda dela o canto é livre. */
    public float gameRowLeft() {
        return Math.min(lefts[Button.PAUSE.ordinal()], lefts[Button.KINGDOMS.ordinal()]);
    }

    public float centerX(Button button) {
        return leftOf(button.ordinal()) + widths[button.ordinal()] / 2f;
    }

    public float centerY(Button button) {
        return bottomOf(button.ordinal()) + height / 2f;
    }

    /** A tábua em que os botões de baixo se apoiam: larga como a fileira mais larga à vista. */
    private void drawDock(SpriteBatch batch, LabelRenderer labels) {
        float left = screenWidth;
        float right = 0f;
        for (int i = 0; i < BUTTONS.length; i++) {
            if (isVisible(BUTTONS[i]) && (BUTTONS[i].row == Row.GROUPS || BUTTONS[i].row == Row.POWERS)) {
                left = Math.min(left, leftOf(i));
                right = Math.max(right, leftOf(i) + widths[i]);
            }
        }
        labels.drawPlate(batch, left - 2f * gap, -2f * gap, right - left + 4f * gap, height + 4f * gap, false);
    }

    /** O dedo desceu neste botão, ou nulo: ele afunda enquanto o dedo está nele, e volta com um pulo. */
    public void press(Button button) {
        if (button != null) {
            pressed = button;
            pressedAt = System.nanoTime();
        } else if (releasedAt < pressedAt) {
            releasedAt = System.nanoTime();
        }
    }

    private static final float BOUNCE_SECONDS = 0.28f;
    private Button pressed;
    private long pressedAt;
    private long releasedAt;

    /** Quanto o botão sai do lugar agora, em partes da altura dele. */
    private float bounceOf(Button button) {
        if (button != pressed) {
            return 0f;
        }
        if (releasedAt < pressedAt) {
            return -0.07f;
        }
        float t = (System.nanoTime() - releasedAt) / 1e9f / BOUNCE_SECONDS;
        return t >= 1f ? 0f : 0.10f * (float) Math.sin(t * Math.PI) * (1f - t);
    }

    /**
     * Três passadas, e não botão por botão: placas, depois desenhos, depois nomes.
     * Cada troca de textura é uma remessa à placa de vídeo, e com vinte e seis
     * botões eram setenta e oito por quadro.
     */
    public void render(SpriteBatch batch, LabelRenderer labels, Icons icons) {
        if (unfolded) {
            drawDock(batch, labels);
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (isDrawn(i)) {
                float lift = liftOf(i);
                labels.drawPlate(batch, leftOf(i), bottomOf(i) + lift, widths[i], height, on[i] || lift < 0f);
            }
        }
        float content = iconSize + gap + labelHeight;
        for (int i = 0; i < BUTTONS.length; i++) {
            if (!isDrawn(i)) {
                continue;
            }
            float base = bottomOf(i) + liftOf(i) + (height - content) / 2f;
            float iconLeft = (float) Math.floor(leftOf(i) + (widths[i] - iconSize) / 2f);
            float iconBottom = (float) Math.floor(base + labelHeight + gap);
            if (BUTTONS[i] == Button.SIZE) {
                icons.drawSize(batch, size, iconLeft, iconBottom, iconSize);
            } else if (BUTTONS[i] == Button.POWERS && held != null && !unfolded) {
                icons.draw(batch, held, true, iconLeft, iconBottom, iconSize);
            } else if (BUTTONS[i] == Button.SPEED) {
                icons.drawSpeed(batch, texts[i], iconLeft, iconBottom, iconSize);
            } else {
                icons.draw(batch, BUTTONS[i], on[i], iconLeft, iconBottom, iconSize);
            }
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (isDrawn(i)) {
                float base = bottomOf(i) + liftOf(i) + (height - content) / 2f;
                labels.drawPlain(batch, texts[i], LABEL_SCALE, leftOf(i) + widths[i] / 2f, base + labelHeight);
            }
        }
        drawArrows(batch, labels);
    }

    private boolean isDrawn(int i) {
        return isVisible(BUTTONS[i]) && leftOf(i) <= screenWidth && leftOf(i) + widths[i] >= 0f;
    }

    private float liftOf(int i) {
        return Math.round(height * bounceOf(BUTTONS[i]));
    }

    /** Uma seta em cada ponta em que ainda há poder escondido. */
    private void drawArrows(SpriteBatch batch, LabelRenderer labels) {
        float bottom = gap;
        float wide = 5f * gap;
        if (!unfolded) {
            return;
        }
        if (offset > 1f) {
            labels.drawPlate(batch, -gap, bottom, wide, height, true);
            labels.drawPlain(batch, "<", 1.6f, wide / 2f - gap / 2f, bottom + height / 2f + labels.capHeight(1.6f) / 2f);
        }
        if (open != null && offset < hidden() - 1f) {
            labels.drawPlate(batch, screenWidth - wide + gap, bottom, wide, height, true);
            labels.drawPlain(batch, ">", 1.6f, screenWidth - wide / 2f + gap / 2f,
                    bottom + height / 2f + labels.capHeight(1.6f) / 2f);
        }
    }
}
