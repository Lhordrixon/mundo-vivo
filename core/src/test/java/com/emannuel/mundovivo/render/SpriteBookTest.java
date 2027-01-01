package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.Monsters;
import com.emannuel.mundovivo.sim.Spells;
import com.emannuel.mundovivo.sim.Summons;
import java.util.List;
import java.util.ArrayList;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Confere os desenhos do ateliê sem placa de vídeo. */
class SpriteBookTest {

    private static final SpriteBook BOOK = SpriteBook.get();

    private static int frames(String name, String gesture) {
        int count = 0;
        while (BOOK.has(name + "/" + gesture + "/" + count)) {
            count++;
        }
        return count;
    }

    /** Gente e bicho; os monstros têm a conta deles mais abaixo. */
    private static final List<Species> BEINGS = new ArrayList<>();

    static {
        for (Species species : Species.VALUES) {
            if (species != Species.MONSTER) {
                BEINGS.add(species);
            }
        }
    }

    @Test
    @DisplayName("todo ser fica parado, anda, age e morre, e as pernas mudam ao andar")
    void everyBeingHasTheFourGestures() {
        for (Species species : BEINGS) {
            String base = CreatureSprites.NAMES[species.ordinal()];
            for (String name : species.isPerson() ? new String[] {base, base + ".cria", base + ".ferro"}
                    : new String[] {base, base + ".cria"}) {
                assertTrue(frames(name, "parado") >= 2, name + " parado");
                assertTrue(frames(name, "andar") >= 4, name + " andar");
                assertTrue(frames(name, "agir") >= 3, name + " agir");
                assertEquals(2, frames(name, "morrer"), name + " morrer");
                Set<Integer> looks = new HashSet<>();
                for (int i = 0; i < 4; i++) {
                    looks.add(Arrays.hashCode(BOOK.page(name + "/andar/" + i).body.pixels));
                }
                // Filhote e peixe são miúdos demais para quatro passadas diferentes.
                assertTrue(looks.size() >= (name.endsWith(".cria") || species == Species.SHARK ? 2 : 3), name + " mal mexe as pernas");
            }
        }
    }

    @Test
    @DisplayName("gente veste a cor do reino; bicho, não")
    void onlyPeopleWearClothes() {
        for (Species species : BEINGS) {
            SpriteBook.Page page = BOOK.page(CreatureSprites.NAMES[species.ordinal()] + "/parado/0");
            assertEquals(species.isPerson(), page.cloth != null, species + "");
        }
    }

    @Test
    @DisplayName("a silhueta de cada espécie é só dela")
    void silhouettesAreDifferent() {
        for (Species one : BEINGS) {
            for (Species other : BEINGS) {
                if (one.ordinal() < other.ordinal()) {
                    assertTrue(difference(silhouette(one), silhouette(other)) > 0.2f, one + " parece " + other + " " + difference(silhouette(one), silhouette(other)));
                }
            }
        }
    }

    @Test
    @DisplayName("cada monstro e cada lendária fica parado, anda, age e morre, com tamanho de monstro e de lendária")
    void monstersHaveTheFourGesturesAndTheSize() {
        for (Monsters.Kind kind : Monsters.Kind.VALUES) {
            String name = MonsterSprites.NAMES[kind.ordinal()];
            assertTrue(frames(name, "parado") >= 2, name + " parado");
            assertTrue(frames(name, "andar") >= 4, name + " andar");
            assertTrue(frames(name, "agir") >= 3, name + " agir");
            assertEquals(2, frames(name, "morrer"), name + " morrer");
            Set<Integer> looks = new HashSet<>();
            for (int i = 0; i < 4; i++) {
                looks.add(Arrays.hashCode(BOOK.page(name + "/andar/" + i).body.pixels));
            }
            assertTrue(looks.size() >= 3, name + " mal se mexe ao andar");
            Drawing body = BOOK.page(name + "/parado/0").body;
            int longest = Math.max(body.width, body.height);
            // Gente tem uns 20 pontos de altura: monstro, de uma vez e meia a duas; lendária, de três para cima.
            if (kind.isLegend()) {
                assertTrue(longest >= 60, name + " é pequena para lendária: " + longest);
            } else {
                assertTrue(longest >= 28 && longest <= 44, name + " não tem tamanho de monstro: " + longest);
            }
        }
        assertTrue(frames("trolho.pedra", "parado") >= 1);
        assertTrue(frames("gosmao.meio", "andar") >= 4);
        assertTrue(frames("gosmao.miudo", "andar") >= 4);
    }

    @Test
    @DisplayName("cada invocado fica parado, anda, age e vai embora, e nenhum tem a silhueta de outro")
    void summonsHaveTheFourGestures() {
        for (Summons.Kind kind : Summons.Kind.VALUES) {
            String name = SpellSprites.SUMMONS[kind.ordinal()];
            assertTrue(frames(name, "parado") >= 2, name + " parado");
            assertTrue(frames(name, "andar") >= 4, name + " andar");
            assertTrue(frames(name, "agir") >= 3, name + " agir");
            assertEquals(2, frames(name, "morrer"), name + " morrer");
            Set<Integer> looks = new HashSet<>();
            for (int i = 0; i < 4; i++) {
                looks.add(Arrays.hashCode(BOOK.page(name + "/andar/" + i).body.pixels));
            }
            assertTrue(looks.size() >= 2, name + " não se mexe ao andar");
            for (Summons.Kind other : Summons.Kind.VALUES) {
                if (kind.ordinal() < other.ordinal()) {
                    assertTrue(difference(silhouette(name), silhouette(SpellSprites.SUMMONS[other.ordinal()])) > 0.25f,
                            kind + " parece " + other);
                }
            }
        }
    }

    @Test
    @DisplayName("cada bênção, cada maldição e cada aba tem ícone de 16 por 16, e nenhum é igual a outro")
    void everySpellHasItsIcon() {
        Set<Integer> looks = new HashSet<>();
        List<String> names = new ArrayList<>(Arrays.asList(SpellSprites.SPELLS));
        names.addAll(Arrays.asList("aba.bencaos", "aba.maldicoes", "aba.invocacoes"));
        assertEquals(Spells.Kind.VALUES.length + 3, names.size());
        for (String name : names) {
            Drawing icon = BOOK.page("icone/" + name).body;
            // O ateliê desenha em 16 por 16 e guarda sem a margem vazia.
            assertTrue(icon.width <= 16 && icon.width >= 9, name + " largura " + icon.width);
            assertTrue(icon.height <= 16 && icon.height >= 9, name + " altura " + icon.height);
            int painted = 0;
            for (int pixel : icon.pixels) {
                painted += pixel != 0 ? 1 : 0;
            }
            assertTrue(painted >= 40, name + " está quase vazio: " + painted);
            assertTrue(looks.add(Arrays.hashCode(icon.pixels)), name + " repete outro ícone");
        }
    }

    @Test
    @DisplayName("as cenas de vida têm todos os desenhos, só com a paleta, e o barco, o farol e o portão se distinguem pelo tamanho")
    void scenesAreDrawn() {
        Set<Integer> palette = new HashSet<>();
        for (int color : Palette.all()) {
            palette.add(color);
        }
        String[] pairs = {"barco", "barco.rede", "balsa", "varal", "nota", "pipa", "muro.h", "ponte.h", "ponte.v", "poeira", "farol"};
        String[] single = {"cais", "farol.obra", "clarao", "muro.v", "torre", "portao.aberto", "portao.fechado",
            "portao.caido", "esquife", "luto", "mesa", "lanterna", "ponto", "andaime", "atadura"};
        List<Drawing> all = new ArrayList<>();
        for (String name : pairs) {
            all.add(BOOK.page("cena/" + name + "/0").body);
            all.add(BOOK.page("cena/" + name + "/1").body);
        }
        for (String name : single) {
            all.add(BOOK.page("cena/" + name).body);
        }
        for (int i = 0; i < SceneSprites.GRAVES; i++) {
            all.add(BOOK.page("cena/cova/" + i).body);
            all.add(BOOK.page("cena/resto/" + i).body);
        }
        for (Drawing drawing : all) {
            for (int pixel : drawing.pixels) {
                assertTrue(pixel == 0 || palette.contains(pixel), "cor fora da paleta: " + Integer.toHexString(pixel));
            }
        }
        assertTrue(BOOK.page("cena/balsa/0").body.width > BOOK.page("cena/barco/0").body.width + 6);
        assertTrue(BOOK.page("cena/farol/0").body.height >= 30);
        assertTrue(BOOK.page("cena/portao.fechado").body.width >= 24);
        assertFalse(java.util.Arrays.equals(BOOK.page("cena/portao.aberto").body.pixels, BOOK.page("cena/portao.fechado").body.pixels));
        assertFalse(java.util.Arrays.equals(BOOK.page("cena/portao.caido").body.pixels, BOOK.page("cena/portao.fechado").body.pixels));
    }

    @Test
    @DisplayName("há desenho para cada marca do chão e cada sinal, e todos usam só a paleta")
    void marksAndSignsAreDrawn() {
        Set<Integer> palette = new HashSet<>();
        for (int color : Palette.all()) {
            palette.add(color);
        }
        List<Drawing> all = new ArrayList<>();
        for (GroundMarks.Mark mark : GroundMarks.Mark.VALUES) {
            Drawing drawing = BOOK.page("marca/" + mark.art).body;
            assertTrue(drawing.width <= GroundMarks.ART_WIDTH && drawing.width >= 30, mark.art + " largura " + drawing.width);
            all.add(drawing);
        }
        for (SpellSprites.Sign sign : SpellSprites.Sign.VALUES) {
            all.add(BOOK.page("sinal/" + sign.art).body);
        }
        for (String air : new String[] {"redoma", "nuvem", "nevoa"}) {
            all.add(BOOK.page("ar/" + air).body);
        }
        for (Drawing drawing : all) {
            for (int pixel : drawing.pixels) {
                assertTrue(pixel == 0 || palette.contains(pixel), "cor fora da paleta: " + Integer.toHexString(pixel));
            }
        }
    }

    @Test
    @DisplayName("a silhueta de cada monstro é só dele")
    void monsterSilhouettesAreDifferent() {
        for (Monsters.Kind one : Monsters.Kind.VALUES) {
            for (Monsters.Kind other : Monsters.Kind.VALUES) {
                if (one.ordinal() < other.ordinal()) {
                    assertTrue(difference(silhouette(MonsterSprites.NAMES[one.ordinal()]),
                            silhouette(MonsterSprites.NAMES[other.ordinal()])) > 0.25f, one + " parece " + other);
                }
            }
        }
    }

    /** 40 × 40 pontos, com o pé no mesmo lugar. */
    private static boolean[] silhouette(Species species) {
        return silhouette(CreatureSprites.NAMES[species.ordinal()]);
    }

    private static boolean[] silhouette(String name) {
        SpriteBook.Page page = BOOK.page(name + "/parado/0");
        boolean[] out = new boolean[1600];
        for (Drawing d : page.cloth == null ? new Drawing[] {page.body} : new Drawing[] {page.body, page.cloth}) {
            for (int p = 0; p < d.pixels.length; p++) {
                int x = 20 + p % d.width - d.footX;
                int y = 35 + p / d.width - d.footY;
                if (d.pixels[p] != 0 && x >= 0 && y >= 0 && x < 40 && y < 40) {
                    out[y * 40 + x] = true;
                }
            }
        }
        return out;
    }

    /** Quanto do que uma ou outra cobre só uma cobre. */
    private static float difference(boolean[] a, boolean[] b) {
        int either = 0;
        int both = 0;
        for (int i = 0; i < a.length; i++) {
            either += a[i] || b[i] ? 1 : 0;
            both += a[i] && b[i] ? 1 : 0;
        }
        return 1f - (float) both / either;
    }

    @Test
    @DisplayName("cada povo planta, colhe, corta, constrói, carrega, conversa e foge com um corpo diferente")
    void everyTradeHasItsOwnBody() {
        for (Species species : Species.PEOPLE) {
            String name = CreatureSprites.NAMES[species.ordinal()];
            Set<Integer> first = new HashSet<>();
            int gestures = 0;
            for (Figure.Gesture gesture : Figure.Gesture.values()) {
                if (gesture == Figure.Gesture.DIE || gesture == Figure.Gesture.MOURN || frames(name, gesture.art) == 0) {
                    continue;
                }
                Set<Integer> looks = new HashSet<>();
                for (int i = 0; i < frames(name, gesture.art); i++) {
                    looks.add(Arrays.hashCode(BOOK.page(name + "/" + gesture.art + "/" + i).body.pixels));
                }
                assertTrue(looks.size() >= 2, name + " está parado ao " + gesture.art);
                first.addAll(looks);
                gestures++;
            }
            assertTrue(gestures >= 12, name + " só sabe " + gestures + " gestos");
            assertTrue(first.size() >= 2 * gestures, name + " repete o corpo de um gesto em outro");
        }
    }
}
