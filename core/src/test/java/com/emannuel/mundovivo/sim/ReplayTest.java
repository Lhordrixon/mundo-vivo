package com.emannuel.mundovivo.sim;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A fotografia do comportamento de hoje, e a comparação de duas partidas. */
class ReplayTest {

    private static List<String> commands;
    private static List<String> photos;

    @BeforeAll
    static void playOnce() throws IOException {
        commands = resource("partida.txt");
        photos = Replay.play(commands, false);
    }

    private static List<String> resource(String name) throws IOException {
        try (InputStream in = ReplayTest.class.getResourceAsStream("/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().collect(Collectors.toList());
        }
    }

    /**
     * Mudou de propósito? Refaça {@code fotografia.txt} como diz
     * docs/verificacao.md: a diferença no PR mostra o que mudou para o mundo.
     */
    @Test
    @DisplayName("a partida escrita dá as mesmas fotos de sempre")
    void theWorldBehavesAsPhotographed() throws IOException {
        List<String> expected = resource("fotografia.txt");
        for (int i = 0; i < Math.min(expected.size(), photos.size()); i++) {
            assertEquals(expected.get(i), photos.get(i), "a partida se separou da fotografia na linha " + (i + 1));
        }
        assertEquals(expected.size(), photos.size());
    }

    @Test
    @DisplayName("salvar e reabrir antes de cada comando não muda a partida, nem com terreno mexido em pausa")
    void reopeningChangesNothing() throws IOException {
        assertEquals(photos, Replay.play(commands, true));
    }

    @Test
    @DisplayName("um só tile diferente, mexido em pausa, aparece na foto daquela pausa")
    void oneTileShows() throws IOException {
        List<String> other = new ArrayList<>(commands);
        other.add(other.indexOf("desfazer-terreno 60 40 ONE"), "pintar 10 10 SEA ONE");
        List<String> changed = Replay.play(other, false);
        int first = 0;
        while (photos.get(first).equals(changed.get(first))) {
            first++;
        }
        assertTrue(changed.get(first).startsWith(" 200 s | terreno"), changed.get(first));
        assertNotEquals(photos.get(photos.size() - 1), changed.get(changed.size() - 1));
    }
}
