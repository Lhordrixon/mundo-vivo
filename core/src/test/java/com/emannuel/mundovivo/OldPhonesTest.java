package com.emannuel.mundovivo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * O jogo abre do Android 8 em diante. O que o Java ganhou depois dele compila
 * e roda no computador, e fecha o jogo ao abrir no celular mais antigo: foi
 * assim com {@code InputStream.readAllBytes()}, que só existe do Android 13
 * para cima.
 */
class OldPhonesTest {

    /** Chamadas que o Android 8 não tem. */
    private static final String[] TOO_NEW = {".readAllBytes()", ".readNBytes(", ".transferTo(", ".repeat(",
            ".isBlank()", ".strip()", ".stripLeading()", ".stripTrailing()", "List.of(", "Set.of(", "Map.of(",
            "List.copyOf(", ".toList()", "Files.readString(", "Files.writeString(", ".isEmpty() ? Optional",
            "Objects.requireNonNullElse("};

    @Test
    @DisplayName("o código do jogo não chama nada que o Android 8 não tenha")
    void nothingIsNewerThanTheOldestPhone() throws IOException {
        Path sources = Paths.get("src", "main", "java");
        assertTrue(Files.isDirectory(sources), "não achei o código em " + sources.toAbsolutePath());
        List<Path> files;
        try (Stream<Path> all = Files.walk(sources)) {
            files = all.filter(file -> file.toString().endsWith(".java")).collect(Collectors.toList());
        }
        assertTrue(files.size() > 50, "só " + files.size() + " arquivos");
        StringBuilder found = new StringBuilder();
        for (Path file : files) {
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            for (String call : TOO_NEW) {
                if (text.contains(call)) {
                    found.append(file.getFileName()).append(" chama ").append(call).append(". ");
                }
            }
        }
        assertEquals("", found.toString());
    }
}
