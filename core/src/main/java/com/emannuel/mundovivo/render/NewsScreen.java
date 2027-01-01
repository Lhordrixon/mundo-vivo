package com.emannuel.mundovivo.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.emannuel.mundovivo.sim.Monsters;
import com.emannuel.mundovivo.sim.Spells;
import com.emannuel.mundovivo.sim.Summons;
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
    public static final int EDITION = 6;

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
        section("Acabamento: o que mudou de ver e de ouvir");
        being("Chifrudo roxo", "Não some mais na mata", icons.people().figure(Species.HORNED, false, false), CLOTH);
        cards.add(new Card("Vila cheia, vila à vista", "De longe, a casa aparece", 32, (batch, x, y, pixel, now, hop) -> {
            icons.drawHouse(batch, Species.EARED, (float) Math.floor(x - 14f * pixel), y, pixel, CLOTH);
            // De dois em dois segundos a roda se junta e se abre: de longe só um aparece.
            boolean far = now % 4f > 2f;
            Figure one = icons.people().figure(Species.EARED, false, false);
            stand(batch, one, (float) Math.floor(x + 14f * pixel), y, pixel, now, hop, CLOTH);
            if (!far) {
                stand(batch, icons.people().figure(Species.EARED, true, false), (float) Math.floor(x + 22f * pixel), y, pixel, now + 1.3f, 0f, CLOTH);
                stand(batch, one, (float) Math.floor(x + 6f * pixel), y, pixel, now + 2.1f, 0f, CLOTH);
            }
        }));
        cards.add(new Card("Som novo", "Sete cantos e a coruja", 26, (batch, x, y, pixel, now, hop) -> {
            batch.setColor(Color.WHITE);
            float size = 16f * pixel;
            icons.draw(batch, ControlBar.Button.SOUND, true, x - 8f * pixel, y + (2f + hop) * pixel, size);
            SceneSprites scenes = icons.scenes();
            for (int i = 0; i < 2; i++) {
                float t = (now * 0.7f + i * 0.5f) % 1f;
                batch.setColor(1f, 1f, 1f, 1f - t);
                scenes.note[i].draw(batch, (float) Math.floor(x + (10f + 6f * i) * pixel),
                        (float) Math.floor(y + (8f + 14f * t) * pixel), pixel);
            }
            batch.setColor(Color.WHITE);
        }));
        section("Oito cenas que o mundo faz sozinho, sem você mandar");
        scenes();
        section("Dez misturas: junte dois e veja o que nenhum faz sozinho");
        mix(Spells.Mix.NEVOA, ControlBar.Button.RAIN, ControlBar.Button.FIRE, null, SpellSprites.Sign.BUBBLE);
        mix(Spells.Mix.MINERIO, ControlBar.Button.LIGHTNING, ControlBar.Button.SAND, GroundMarks.Mark.SCORCH, SpellSprites.Sign.STONE);
        mix(Spells.Mix.TROMBA, ControlBar.Button.TORNADO, ControlBar.Button.SEA, GroundMarks.Mark.PUDDLE, SpellSprites.Sign.FISH);
        mix(Spells.Mix.REDEMOINHO, ControlBar.Button.TORNADO, ControlBar.Button.FIRE, GroundMarks.Mark.SCORCH, null);
        mix(Spells.Mix.ONDA, ControlBar.Button.METEOR, ControlBar.Button.SEA, GroundMarks.Mark.PUDDLE, SpellSprites.Sign.BUBBLE);
        mix(Spells.Mix.PONTE_DE_GELO, ControlBar.Button.NEVASCA, ControlBar.Button.SEA, GroundMarks.Mark.ICE, SpellSprites.Sign.FLAKE);
        mix(Spells.Mix.IMUNIDADE, ControlBar.Button.HEALING_RAIN, ControlBar.Button.PESTE, GroundMarks.Mark.BLESSING, SpellSprites.Sign.HEART);
        mix(Spells.Mix.ASSADO, ControlBar.Button.FIRE, ControlBar.Button.GAFANHOTOS, GroundMarks.Mark.SCORCH, SpellSprites.Sign.GRAIN);
        mix(Spells.Mix.PEDREIRA, ControlBar.Button.LIGHTNING, ControlBar.Button.TROLHO, GroundMarks.Mark.CRACK, SpellSprites.Sign.STONE);
        mix(Spells.Mix.BOSQUE, ControlBar.Button.PRIMAVERA, ControlBar.Button.FIRE, GroundMarks.Mark.LIFE, SpellSprites.Sign.PETAL);
        section("Seis invocações: chegam, trabalham e vão embora");
        summon(Summons.Kind.SENTINELA, GROUND);
        summon(Summons.Kind.AGUACEIRA, AIR);
        summon(Summons.Kind.VAGALUMES, AIR);
        summon(Summons.Kind.BALEIAO, SEA);
        summon(Summons.Kind.OBREIRO, GROUND);
        summon(Summons.Kind.ABELHAO, AIR);
        section("Seis bênçãos");
        spell(Spells.Kind.FARTURA, "Enche a comida e a lavoura", SpellSprites.Sign.GRAIN);
        spell(Spells.Kind.BERCO, "Sara, e logo nascem filhos", SpellSprites.Sign.HEART);
        spell(Spells.Kind.ESCUDO, "Fogo e monstro não entram", null);
        spell(Spells.Kind.PRIMAVERA, "Neve e areia viram capim", SpellSprites.Sign.PETAL);
        spell(Spells.Kind.VIGOR, "Todos andam mais depressa", SpellSprites.Sign.ARROW);
        spell(Spells.Kind.MUTIRAO, "As casas sobem um degrau", null);
        section("Seis maldições");
        spell(Spells.Kind.PESTE, "Quem fica ali adoece", SpellSprites.Sign.BUBBLE);
        spell(Spells.Kind.SECA, "Seca a comida e o capim", null);
        spell(Spells.Kind.GAFANHOTOS, "A nuvem anda e come tudo", SpellSprites.Sign.LOCUST);
        spell(Spells.Kind.SONO, "Todos dormem em pé", SpellSprites.Sign.Z);
        spell(Spells.Kind.NEVASCA, "Neve funda; o mar gela", SpellSprites.Sign.FLAKE);
        spell(Spells.Kind.GRANIZO, "Pedras de gelo ferem", SpellSprites.Sign.STONE);
        section("Todo poder deixa marca no chão, que some com o tempo do mundo");
        trace("Raio", "Chão queimado", ControlBar.Button.LIGHTNING, GroundMarks.Mark.SCORCH);
        trace("Terremoto", "Chão rachado", ControlBar.Button.QUAKE, GroundMarks.Mark.CRACK);
        trace("Chuva", "Poça", ControlBar.Button.RAIN, GroundMarks.Mark.PUDDLE);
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

    /** Os sinais que sobem (ou caem) em volta de um ponto, um depois do outro. */
    private void signs(SpriteBatch batch, SpellSprites.Sign sign, float x, float y, float pixel, float now, float wide) {
        if (sign == null) {
            return;
        }
        boolean falls = sign == SpellSprites.Sign.STONE || sign == SpellSprites.Sign.FLAKE || sign == SpellSprites.Sign.FISH;
        for (int i = 0; i < 4; i++) {
            float t = (now * 0.7f + i * 0.25f) % 1f;
            float side = (i * 0.618034f % 1f - 0.5f) * wide;
            batch.setColor(1f, 1f, 1f, Math.min(1f, 3f * (1f - t)));
            icons.spells().sign(sign).draw(batch, (float) Math.floor(x + side * pixel),
                    (float) Math.floor(y + (falls ? 16f - 14f * t : 3f + 14f * t) * pixel), pixel);
        }
        batch.setColor(Color.WHITE);
    }

    /** Uma mistura: os dois que se juntam, o clarão, e o que fica. */
    private void mix(Spells.Mix mix, ControlBar.Button first, ControlBar.Button second, GroundMarks.Mark left,
                     SpellSprites.Sign sign) {
        cards.add(new Card(ChronicleText.mixName(mix), ChronicleText.mixRecipe(mix), 24, (batch, x, y, pixel, now, hop) -> {
            float t = now % 4.5f;
            float size = 16f * pixel;
            if (t < 2f) {
                // Os dois chegam um ao outro e batem.
                float apart = Math.max(0f, 1f - t / 1.6f) * 14f + 1f;
                float bump = t > 1.6f ? Math.round(2f * (float) Math.sin((t - 1.6f) * 30f)) : 0f;
                icons.draw(batch, first, false, x - (apart + 16f) * pixel, y + (2f + hop + bump) * pixel, size);
                icons.draw(batch, second, false, x + apart * pixel, y + (2f + hop - bump) * pixel, size);
                return;
            }
            batch.setColor(1f, 1f, 1f, Math.min(1f, (4.5f - t) * 2f));
            if (left != null) {
                icons.spells().mark(left).draw(batch, x, y + (12f + hop) * pixel, pixel);
            } else {
                for (int i = 0; i < 3; i++) {
                    icons.spells().fog().draw(batch, x + (i - 1) * 9f * pixel + Math.round(2f * (float) Math.sin(now + i)) * pixel,
                            y + (8f + 3f * (i % 2) + hop) * pixel, pixel);
                }
            }
            batch.setColor(Color.WHITE);
            signs(batch, sign, x, y + (6f + hop) * pixel, pixel, now, 26f);
            if (mix == Spells.Mix.REDEMOINHO) {
                icons.draw(batch, ControlBar.Button.TORNADO, false, x - 8f * pixel + Math.round(3f * (float) Math.sin(now * 3f)) * pixel,
                        y + (4f + hop) * pixel, size);
                batch.setColor(1f, 0.6f, 0.3f, 0.8f);
                icons.draw(batch, ControlBar.Button.FIRE, false, x - 8f * pixel - Math.round(3f * (float) Math.sin(now * 3f)) * pixel,
                        y + (2f + hop) * pixel, size);
                batch.setColor(Color.WHITE);
            }
        }));
    }

    /** Um invocado: anda, age, e de novo. */
    private void summon(Summons.Kind kind, int home) {
        Figure figure = icons.spells().figure(kind);
        Card card = new Card(ChronicleText.summonName(kind), shortWay(kind),
                Math.max(figure.tall + (home == AIR ? 12 : 0), Math.round(figure.wide * 0.62f)),
                (batch, x, y, pixel, now, hop) -> {
                    float t = now % 5f;
                    Figure.Gesture gesture = t < 3f ? Figure.Gesture.WALK : t < 3.6f ? Figure.Gesture.STAND : Figure.Gesture.ACT;
                    int frame = (int) (gesture == Figure.Gesture.ACT ? Math.min(2f, (t - 3.6f) / 0.25f)
                            : t / (kind == Summons.Kind.ABELHAO ? 0.07f : 0.18f));
                    float up = home == AIR ? 10f + Math.round(2f * (float) Math.sin(now * 2f)) : 0f;
                    batch.setColor(Color.WHITE);
                    if (home != SEA) {
                        figure.shadow().draw(batch, x, y, pixel);
                    }
                    figure.draw(batch, gesture, frame, x, y + (up + hop) * pixel, pixel, false, Color.WHITE, Color.WHITE);
                });
        card.sea = home == SEA;
        cards.add(card);
    }

    private static String shortWay(Summons.Kind kind) {
        switch (kind) {
            case SENTINELA: return "Caça monstro";
            case AGUACEIRA: return "Apaga o fogo";
            case VAGALUMES: return "Curam os feridos";
            case BALEIAO:   return "Traz cardume ao mar";
            case OBREIRO:   return "Melhora as casas";
            default:        return "Amadurece a fruta";
        }
    }

    /** Uma bênção ou maldição: o desenho dela pula sobre a marca que deixa, e os sinais sobem. */
    private void spell(Spells.Kind kind, String line, SpellSprites.Sign sign) {
        GroundMarks.Mark mark = kind == Spells.Kind.NEVASCA || kind == Spells.Kind.GRANIZO ? GroundMarks.Mark.ICE
                : kind == Spells.Kind.SECA ? GroundMarks.Mark.CRACK
                : kind.isBlessing() ? GroundMarks.Mark.BLESSING : GroundMarks.Mark.CURSE;
        cards.add(new Card(ChronicleText.spellName(kind), line, 26, (batch, x, y, pixel, now, hop) -> {
            float t = now % 3f;
            float jump = t < 0.4f ? 5f * (float) Math.sin(Math.PI * t / 0.4f) : 0f;
            batch.setColor(1f, 1f, 1f, Math.min(1f, 0.35f + t));
            icons.spells().mark(mark).draw(batch, x, y + 11f * pixel, pixel);
            batch.setColor(Color.WHITE);
            if (kind == Spells.Kind.ESCUDO) {
                batch.setColor(1f, 1f, 1f, 0.85f);
                icons.spells().dome().draw(batch, x, y + 2f * pixel, pixel * 0.5f);
                batch.setColor(Color.WHITE);
            }
            icons.spells().icon(kind).draw(batch, x, y + (6f + Math.round(jump) + hop) * pixel, pixel);
            signs(batch, sign, x, y + 8f * pixel, pixel, now, 34f);
        }));
    }

    /** Um poder antigo e a marca que ele passa a deixar: aparece, fica, e some. */
    private void trace(String name, String line, ControlBar.Button power, GroundMarks.Mark mark) {
        cards.add(new Card(name, line, 26, (batch, x, y, pixel, now, hop) -> {
            float t = now % 4f;
            batch.setColor(1f, 1f, 1f, t < 0.6f ? 0f : Math.min(1f, (4f - t) / 2f));
            icons.spells().mark(mark).draw(batch, x, y + 12f * pixel, pixel);
            batch.setColor(Color.WHITE);
            if (t < 0.9f) {
                float fall = Math.max(0f, 0.6f - t) * 20f;
                icons.draw(batch, power, false, x - 8f * pixel, y + (6f + fall + hop) * pixel, 16f * pixel);
            }
        }));
    }

    private void scene(String name, String line, int tall, boolean sea, Act act) {
        Card card = new Card(name, line, tall, act);
        card.sea = sea;
        cards.add(card);
    }

    /** As cenas de vida, cada uma com o seu desenho mexendo. */
    private void scenes() {
        SceneSprites art = icons.scenes();
        scene("Barco", "Pesca; a balsa leva gente", 30, true, (batch, x, y, pixel, now, hop) -> {
            int frame = (int) (now * 2f) & 1;
            float drift = (float) Math.sin(now * 0.8f) * 6f;
            boolean fishing = now % 8f > 5f;
            (fishing ? art.net[frame] : art.boat[frame]).draw(batch, x + drift * pixel, y + (2f + hop) * pixel, pixel);
        });
        scene("Farol", "Aceso, pesca-se de noite", 48, false, (batch, x, y, pixel, now, hop) -> {
            boolean lit = now % 6f > 2f;
            art.lighthouse[lit ? 1 : 0].draw(batch, x, y + hop * pixel, pixel);
            if (lit) {
                batch.setColor(1f, 1f, 1f, 0.6f);
                if ((int) (now / 1.5f) % 2 == 0) {
                    art.beam.draw(batch, x + 4f * pixel, y + (LifeRenderer.LAMP_HEIGHT + hop) * pixel, pixel * 0.6f);
                } else {
                    art.beam.drawMirrored(batch, x - 4f * pixel, y + (LifeRenderer.LAMP_HEIGHT + hop) * pixel, pixel * 0.6f);
                }
                batch.setColor(Color.WHITE);
            }
        });
        scene("Ponte", "A vila ergue a sua", 16, true, (batch, x, y, pixel, now, hop) -> {
            int built = (int) (now % 6f);
            for (int k = 0; k < 4; k++) {
                float px = x + (k - 1.5f) * 8f * pixel;
                if (k < built) {
                    art.bridgeAcross[k == 0 || k == 3 ? 1 : 0].draw(batch, px, y + (4f + hop) * pixel, pixel);
                } else {
                    art.scaffold.draw(batch, px, y + 4f * pixel, pixel);
                }
            }
        });
        scene("Muralha", "Só o portão dá passagem", 28, false, (batch, x, y, pixel, now, hop) -> {
            art.wall[0].draw(batch, x - 16f * pixel, y, pixel);
            art.wall[1].draw(batch, x + 16f * pixel, y, pixel);
            art.tower.draw(batch, x - 23f * pixel, y, pixel);
            art.tower.draw(batch, x + 23f * pixel, y, pixel);
            float t = now % 9f;
            (t < 3f ? art.gateOpen : t < 6f ? art.gateShut : art.gateFallen).draw(batch, x, y + hop * pixel, pixel);
        });
        scene("Festa", "Colheita, coroa ou paz", 30, false, (batch, x, y, pixel, now, hop) -> {
            int flutter = (int) (now * 3f) & 1;
            art.lantern.draw(batch, x - 16f * pixel, y, pixel);
            art.lantern.draw(batch, x + 16f * pixel, y, pixel);
            art.bunting[flutter].draw(batch, x, y + 15f * pixel, pixel);
            art.table.draw(batch, x, y + hop * pixel, pixel);
            for (int k = 0; k < 2; k++) {
                float rise = (now * 9f + k * 5f) % 10f;
                art.note[k].draw(batch, x + (k * 14f - 7f) * pixel, y + (14f + rise) * pixel, pixel);
            }
        });
        scene("Enterro", "O cemitério cresce", 26, false, (batch, x, y, pixel, now, hop) -> {
            float t = now % 8f;
            int graves = 2 + (int) (now / 8f) % 3;
            for (int k = 0; k < graves; k++) {
                art.grave[k % 3].draw(batch, x + (10f + k * 8f) * pixel, y + 2f * pixel, pixel);
            }
            if (t < 6f) {
                float walk = -30f + t * 6f;
                art.mourning.draw(batch, x + (walk + 12f) * pixel, y + hop * pixel, pixel);
                art.bier.draw(batch, x + walk * pixel, y + (6f + hop) * pixel, pixel);
            } else {
                art.grave[4].draw(batch, x + (10f + graves * 8f) * pixel, y + 2f * pixel, pixel);
            }
        });
        scene("Batalha", "Carga, feridos, restos", 16, false, (batch, x, y, pixel, now, hop) -> {
            int shown = 1 + (int) (now / 1.5f) % 4;
            for (int k = 0; k < shown; k++) {
                art.remains[k + 1].draw(batch, x + (k * 10f - 12f) * pixel, y + (k % 2 * 3f + hop) * pixel, pixel);
            }
            art.dust[(int) (now * 6f) & 1].draw(batch, x + (now * 16f % 36f - 18f) * pixel, y, pixel);
        });
        scene("Pipa", "De dia, crianças na praça", 40, false, (batch, x, y, pixel, now, hop) -> {
            float sway = (float) Math.sin(now * 1.7f) * 4f;
            float topX = x + (8f + sway) * pixel;
            float topY = y + (26f + hop) * pixel;
            for (int k = 1; k < 9; k++) {
                float t = k / 9f;
                art.dot.draw(batch, x - 10f * pixel + (topX - x + 10f * pixel) * t, y + 4f * pixel + (topY - y - 4f * pixel) * t * t, pixel);
            }
            art.kite[(int) (now * 4f) & 1].draw(batch, topX, topY + 9f * pixel, pixel);
        });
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
