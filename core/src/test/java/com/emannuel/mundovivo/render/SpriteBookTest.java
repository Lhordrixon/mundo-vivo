package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.creature.Species;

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

    @Test
    @DisplayName("todo ser fica parado, anda, age e morre, e as pernas mudam ao andar")
    void everyBeingHasTheFourGestures() {
        for (Species species : Species.VALUES) {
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
                assertTrue(looks.size() >= 3, name + " mal mexe as pernas");
            }
        }
    }

    @Test
    @DisplayName("gente veste a cor do reino; bicho, não")
    void onlyPeopleWearClothes() {
        for (Species species : Species.VALUES) {
            SpriteBook.Page page = BOOK.page(CreatureSprites.NAMES[species.ordinal()] + "/parado/0");
            assertEquals(species.isPerson(), page.cloth != null, species + "");
        }
    }

    @Test
    @DisplayName("a silhueta de cada espécie é só dela")
    void silhouettesAreDifferent() {
        for (Species one : Species.VALUES) {
            for (Species other : Species.VALUES) {
                if (one.ordinal() < other.ordinal()) {
                    assertTrue(difference(silhouette(one), silhouette(other)) > 0.25f, one + " parece " + other);
                }
            }
        }
    }

    /** 40 × 40 pontos, com o pé no mesmo lugar. */
    private static boolean[] silhouette(Species species) {
        SpriteBook.Page page = BOOK.page(CreatureSprites.NAMES[species.ordinal()] + "/parado/0");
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
    @DisplayName("todo ofício que usa a mão tem ferramenta, erguida e baixada, de pau e de ferro")
    void handyJobsHaveTools() {
        for (Labour.Job job : Labour.Job.values()) {
            boolean handy = job != Labour.Job.NONE && job != Labour.Job.CARRY && job != Labour.Job.ARM
                    && job != Labour.Job.LEARN;
            for (int i = 0; i < 4; i++) {
                assertEquals(handy, BOOK.has("lida/" + job + "/" + i), job + " " + i);
            }
            if (handy) {
                assertNotEquals(Arrays.hashCode(BOOK.page("lida/" + job + "/0").body.pixels),
                        Arrays.hashCode(BOOK.page("lida/" + job + "/1").body.pixels), job + "");
            }
        }
    }
}
