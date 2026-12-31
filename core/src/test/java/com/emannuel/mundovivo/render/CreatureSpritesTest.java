package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.render.CreatureSprites.Pose;
import com.emannuel.mundovivo.sim.creature.Species;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

/** Confere os desenhos sem placa de vídeo: são letras até virarem textura. */
class CreatureSpritesTest {

    private static String[] frame(Species species, boolean child, Pose pose) {
        return frame(species, child, pose, false);
    }

    private static String[] frame(Species species, boolean child, Pose pose, boolean iron) {
        char[][] cell = new char[CreatureSprites.HEIGHT][CreatureSprites.WIDTH];
        CreatureSprites.compose(cell, species.ordinal(), child, pose, iron);
        String[] lines = new String[cell.length];
        for (int i = 0; i < cell.length; i++) {
            lines[i] = new String(cell[i]);
        }
        return lines;
    }

    @Test
    @DisplayName("todo quadro cabe na folha, com folga para o contorno, e tem roupa")
    void framesFitAndWearClothes() {
        for (Species species : Species.PEOPLE) {
            for (Pose pose : Pose.values()) {
                for (int kind = 0; kind < 4; kind++) {
                    boolean child = kind % 2 == 1;
                    boolean iron = kind >= 2;
                    String name = species + " " + pose + (child ? " criança" : "") + (iron ? " com ferro" : "");
                    String[] lines = frame(species, child, pose, iron);
                    String all = String.join("", lines);
                    assertTrue(all.indexOf('t') >= 0, name + " sem roupa");
                    assertTrue(lines[0].matches("\\.+"), name + " passa do alto");
                    assertTrue(lines[lines.length - 1].matches("\\.+"), name + " passa do pé");
                    for (String line : lines) {
                        assertEquals('.', line.charAt(0), name + " passa da esquerda");
                        assertEquals('.', line.charAt(line.length() - 1), name + " passa da direita");
                    }
                    all.chars().filter(c -> c != '.').forEach(c -> CreatureSprites.colorOf((char) c));
                }
            }
        }
    }

    @Test
    @DisplayName("cada espécie, idade e gesto de adulto tem um desenho só seu")
    void adultFramesAreAllDifferent() {
        Set<String> seen = new HashSet<>();
        int expected = 0;
        for (Species species : Species.PEOPLE) {
            for (Pose pose : Pose.values()) {
                if (pose == Pose.WORK_A) {
                    continue; // o corpo é o de quem está em pé: quem o distingue é a ferramenta (WorkArtTest)
                }
                seen.add(String.join("\n", frame(species, false, pose)));
                seen.add(String.join("\n", frame(species, false, pose, true)));
                expected += 2;
            }
            seen.add(String.join("\n", frame(species, true, Pose.STAND)));
            expected++;
        }
        assertEquals(expected, seen.size());
    }
}
