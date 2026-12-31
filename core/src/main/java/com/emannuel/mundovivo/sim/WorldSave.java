package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.CRC32;

/**
 * Transforma uma simulação inteira em bytes, e de volta.
 *
 * <p>Ordem do arquivo: assinatura, versão, mundo, simulação e, no fim, uma
 * soma de verificação (CRC32) de tudo que veio antes. O mundo recarregado
 * continua a mesma história, criatura por criatura.
 *
 * <p>Não toca em arquivo: quem grava e lê é {@code WorldStorage}. Formato,
 * alternativas e regra de versão: docs/decisoes/0010-formato-do-save.md.
 *
 * <p><b>Mudou o que é salvo?</b> Suba {@link #VERSION}. Tipos de tile,
 * estados e espécies são gravados pela posição no enum: constante nova
 * entra sempre no fim.
 */
public final class WorldSave {

    /** Primeiros bytes de todo save: "MVSM", de Mundo Vivo Save do Mundo. */
    private static final int MAGIC = 0x4D56534D;

    static final int VERSION = 13;

    /** A mais antiga que ainda abre. A 1 não tinha posse da terra; a 2, vilas; a 3, crônica;
     *  a 7, árvores e bichos; a 8, obras, trabalho e caminhos;
     *  a 11, o clima; a 12, ruínas e forças da natureza. */
    private static final int OLDEST_VERSION = 1;

    private static final int CHECKSUM_BYTES = Long.BYTES;

    /** O mesmo teto de {@code WorldConfig.validate}. */
    private static final long MAX_TILES = 4_000_000L;

    private WorldSave() {
    }

    public static byte[] toBytes(Simulation simulation) {
        World world = simulation.world();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(world.tileCount() * 10);
        try {
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeInt(world.width());
            out.writeInt(world.height());
            out.writeLong(world.seed());
            out.write(world.rawTiles());
            for (float elevation : world.rawElevation()) {
                out.writeFloat(elevation);
            }
            simulation.writeTo(out);
            byte[] body = bytes.toByteArray();
            out.writeLong(checksum(body, body.length));
        } catch (IOException e) {
            throw new IllegalStateException("escrever na memória não falha", e);
        }
        return bytes.toByteArray();
    }

    /**
     * @throws IOException se os bytes não são um save inteiro desta versão;
     *                     nada é devolvido pela metade
     */
    public static Simulation fromBytes(byte[] bytes, CreatureConfig config) throws IOException {
        int bodyLength = bytes.length - CHECKSUM_BYTES;
        if (bodyLength < 2 * Integer.BYTES) {
            throw new IOException("save curto demais: " + bytes.length + " bytes");
        }
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        if (in.readInt() != MAGIC) {
            throw new IOException("não é um save do Mundo Vivo");
        }
        int version = in.readInt();
        if (version < OLDEST_VERSION || version > VERSION) {
            throw new IOException("versão " + version + " do save; esta lê até a " + VERSION);
        }
        DataInputStream tail = new DataInputStream(
                new ByteArrayInputStream(bytes, bodyLength, CHECKSUM_BYTES));
        if (tail.readLong() != checksum(bytes, bodyLength)) {
            throw new IOException("save estragado: a soma de verificação não bate");
        }

        try {
            Simulation simulation = new Simulation(readWorld(in), config, in, version);
            if (in.available() != CHECKSUM_BYTES) {
                throw new IOException("save com sobra de " + in.available() + " bytes");
            }
            return simulation;
        } catch (RuntimeException e) {
            // Só chega aqui um save íntegro com conteúdo que este código não
            // entende. Para quem chama é o mesmo caso: não dá para abrir.
            throw new IOException("save com conteúdo inválido", e);
        }
    }

    private static World readWorld(DataInputStream in) throws IOException {
        int width = in.readInt();
        int height = in.readInt();
        if (width <= 0 || height <= 0 || (long) width * height > MAX_TILES) {
            throw new IOException("tamanho de mundo impossível: " + width + "x" + height);
        }
        World world = new World(width, height, in.readLong());
        byte[] tiles = world.rawTiles();
        in.readFully(tiles);
        for (byte tile : tiles) {
            TileType.byId(tile);
        }
        float[] elevation = world.rawElevation();
        for (int i = 0; i < elevation.length; i++) {
            elevation[i] = in.readFloat();
        }
        return world;
    }

    private static long checksum(byte[] bytes, int length) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, length);
        return crc.getValue();
    }
}
