package com.emannuel.mundovivo.render;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.InflaterInputStream;

/**
 * Os desenhos feitos no ateliê ({@code tools/arte}), lidos de um arquivo só.
 * Cada um tem um nome, como {@code orelhudo/andar/2}. Não usa placa de vídeo.
 *
 * <p>A roupa vem separada do corpo, em cinza, para o jogo pintá-la com a cor
 * do reino.
 */
final class SpriteBook {

    private static final String FILE = "/arte/seres.bin";
    private static final int COLORS = 32;
    /** Do tom de sombra ao de luz, na roupa. */
    private static final int[] CLOTH = {0x6A6A6AFF, 0xA2A2A2FF, 0xDCDCDCFF, 0xFFFFFFFF};

    /** Um desenho: o corpo, e a roupa se houver. */
    static final class Page {
        final Drawing body;
        final Drawing cloth;

        private Page(Drawing body, Drawing cloth) {
            this.body = body;
            this.cloth = cloth;
        }
    }

    private static SpriteBook loaded;

    private final Map<String, Page> pages = new HashMap<>();

    private SpriteBook(DataInputStream in) throws IOException {
        int[] colors = new int[COLORS];
        for (int i = 0; i < COLORS; i++) {
            colors[i] = in.readInt() << 8 | 0xFF;
        }
        int count = in.readUnsignedShort();
        for (int i = 0; i < count; i++) {
            byte[] name = new byte[in.readUnsignedShort()];
            in.readFully(name);
            int width = in.readUnsignedShort();
            int height = in.readUnsignedShort();
            int footX = in.readShort();
            int footY = in.readShort();
            byte[] pixels = new byte[width * height];
            in.readFully(pixels);
            pages.put(new String(name, "UTF-8"), page(pixels, colors, width, height, footX, footY));
        }
    }

    private static Page page(byte[] pixels, int[] colors, int width, int height, int footX, int footY) {
        Drawing body = new Drawing(width, height, footX, footY);
        Drawing cloth = null;
        for (int p = 0; p < pixels.length; p++) {
            int number = pixels[p];
            if (number > COLORS) {
                if (cloth == null) {
                    cloth = new Drawing(width, height, footX, footY);
                }
                cloth.pixels[p] = CLOTH[number - COLORS - 1];
            } else if (number > 0) {
                body.pixels[p] = colors[number - 1];
            }
        }
        return new Page(body, cloth);
    }

    /** O livro inteiro. Só lê o arquivo na primeira vez. */
    static synchronized SpriteBook get() {
        if (loaded == null) {
            try (InputStream file = SpriteBook.class.getResourceAsStream(FILE)) {
                if (file == null) {
                    throw new IllegalStateException("faltam os desenhos: " + FILE);
                }
                // Sem readAllBytes: o Android só o tem da versão 13 em diante.
                loaded = new SpriteBook(new DataInputStream(new BufferedInputStream(new InflaterInputStream(file))));
            } catch (IOException e) {
                throw new UncheckedIOException("não consegui ler " + FILE, e);
            }
        }
        return loaded;
    }

    boolean has(String name) {
        return pages.containsKey(name);
    }

    Page page(String name) {
        Page page = pages.get(name);
        if (page == null) {
            throw new IllegalArgumentException("desenho que não existe: " + name);
        }
        return page;
    }

    int size() {
        return pages.size();
    }
}
