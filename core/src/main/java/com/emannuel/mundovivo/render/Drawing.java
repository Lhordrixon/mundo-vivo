package com.emannuel.mundovivo.render;

/**
 * Um desenho pequeno, em cores RGBA8888, com o pé marcado: é o ponto que
 * fica na posição da coisa no mapa. Não usa placa de vídeo.
 */
final class Drawing {

    final int width;
    final int height;
    /** Linha por linha, de cima para baixo. Zero é vazio. */
    final int[] pixels;
    final int footX;
    final int footY;

    Drawing(int width, int height, int footX, int footY) {
        this.width = width;
        this.height = height;
        this.pixels = new int[width * height];
        this.footX = footX;
        this.footY = footY;
    }

    int at(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height ? pixels[y * width + x] : 0;
    }

    void set(int x, int y, int color) {
        if (x >= 0 && y >= 0 && x < width && y < height) {
            pixels[y * width + x] = color;
        }
    }

    /** Contorna o desenho com uma cor, onde há vazio encostado nele. */
    void addHalo(int color) {
        int[] before = pixels.clone();
        for (int i = 0; i < before.length; i++) {
            int x = i % width;
            if (before[i] == 0 && (x > 0 && before[i - 1] != 0 || x + 1 < width && before[i + 1] != 0
                    || i >= width && before[i - width] != 0
                    || i + width < before.length && before[i + width] != 0)) {
                pixels[i] = color;
            }
        }
    }

    /** Copia para uma imagem maior, com o pé em (x, y); o que não cabe fica de fora. */
    void copyTo(int[] out, int outWidth, int outHeight, int x, int y) {
        for (int row = 0; row < height; row++) {
            int py = y - footY + row;
            if (py < 0 || py >= outHeight) {
                continue;
            }
            for (int column = 0; column < width; column++) {
                int px = x - footX + column;
                int color = pixels[row * width + column];
                if (color != 0 && px >= 0 && px < outWidth) {
                    out[py * outWidth + px] = color;
                }
            }
        }
    }
}
