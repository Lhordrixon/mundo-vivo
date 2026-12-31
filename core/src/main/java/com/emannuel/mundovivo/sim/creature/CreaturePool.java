package com.emannuel.mundovivo.sim.creature;

import com.emannuel.mundovivo.sim.faction.Works;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * Pool de criaturas pré-alocadas.
 *
 * <p>Todas as instâncias nascem no construtor e nunca mais são criadas.
 * Nascimento é tirar um índice da pilha de livres; morte é devolvê-lo.
 * Depois da construção, a simulação não aloca nada — que é a condição para
 * rodar milhares de criaturas a 60 quadros sem o coletor de lixo
 * interromper o jogo no meio de uma guerra.
 *
 * <p>A lista de ativos é mantida compacta: remover alguém move o último
 * para o buraco, em O(1). Como cada criatura sabe o próprio índice na
 * lista, não é preciso procurá-la para removê-la.
 *
 * <p><b>Ordem de iteração:</b> percorra de trás para frente. A remoção por
 * troca traz o último elemento para a posição atual, e nascimentos entram
 * no fim — de trás para frente, nenhum dos dois casos faz um elemento ser
 * pulado ou processado duas vezes no mesmo passo.
 */
public final class CreaturePool {

    private final Creature[] slots;
    private final Creature[] active;
    private final int[] freeStack;

    private int freeCount;
    private int activeCount;
    private long nextId = 1L;

    /** Contador de reaproveitamentos — existe para o teste provar que o pool funciona. */
    private long totalSpawns;

    public CreaturePool(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacidade deve ser > 0, recebido: " + capacity);
        }
        this.slots = new Creature[capacity];
        this.active = new Creature[capacity];
        this.freeStack = new int[capacity];

        for (int i = 0; i < capacity; i++) {
            slots[i] = new Creature(i);
            // Empilhado ao contrário para que os primeiros nascimentos usem
            // os slots 0, 1, 2... e os testes fiquem legíveis.
            freeStack[i] = capacity - 1 - i;
        }
        this.freeCount = capacity;
    }

    public int capacity() {
        return slots.length;
    }

    public int activeCount() {
        return activeCount;
    }

    public int freeCount() {
        return freeCount;
    }

    public boolean isFull() {
        return freeCount == 0;
    }

    public long totalSpawns() {
        return totalSpawns;
    }

    /**
     * Criatura ativa na posição dada da lista compacta.
     * A posição de uma criatura muda quando outra morre — não guarde este
     * índice entre passos; guarde o slot.
     */
    public Creature activeAt(int index) {
        if (index < 0 || index >= activeCount) {
            throw new IndexOutOfBoundsException(
                    "índice ativo " + index + " fora de [0," + activeCount + ")");
        }
        return active[index];
    }

    /** A posição da criatura na lista de vivos agora, ou -1. Vale o mesmo aviso de {@link #activeAt}. */
    public int indexOf(Creature creature) {
        return creature.activeIndex;
    }

    /** Criatura pelo slot, esteja viva ou não. Use {@link #isAlive(int)} antes. */
    public Creature bySlot(int slot) {
        return slots[slot];
    }

    public boolean isAlive(int slot) {
        return slot >= 0 && slot < slots.length && slots[slot].activeIndex >= 0;
    }

    /**
     * Traz uma criatura à vida.
     *
     * @return a criatura, ou {@code null} se o pool estiver cheio — o
     *         chamador decide se isso é um limite natural de população ou
     *         um erro
     */
    public Creature spawn(float x, float y, float startingHunger, float cooldown) {
        return spawn(x, y, startingHunger, cooldown, null);
    }

    /**
     * Traz uma criatura à vida com um genoma.
     *
     * <p>O genoma é copiado, não guardado por referência: {@code genoma}
     * costuma ser um rascunho reaproveitado pelo chamador, e a criatura não
     * pode passar a vida apontando para ele.
     *
     * @param genoma o genoma de nascimento, ou {@code null} para um genoma
     *               zerado que o chamador preenche depois
     * @return a criatura, ou {@code null} se o pool estiver cheio
     */
    public Creature spawn(float x, float y, float startingHunger, float cooldown,
                          int[] genoma) {
        if (freeCount == 0) {
            return null;
        }
        int slot = freeStack[--freeCount];
        Creature creature = slots[slot];
        creature.reset(nextId++, x, y, startingHunger, cooldown, genoma);

        creature.activeIndex = activeCount;
        active[activeCount++] = creature;
        totalSpawns++;

        return creature;
    }

    /** Mata a criatura e devolve o slot ao pool. Ignora quem já está morto. */
    public void despawn(Creature creature) {
        int index = creature.activeIndex;
        if (index < 0) {
            return;
        }

        int last = activeCount - 1;
        Creature moved = active[last];
        active[index] = moved;
        moved.activeIndex = index;

        active[last] = null;
        activeCount = last;

        creature.activeIndex = -1;
        freeStack[freeCount++] = creature.slot;
    }

    /** Mata todo mundo, sem desalocar nada. */
    public void clear() {
        for (int i = 0; i < activeCount; i++) {
            active[i].activeIndex = -1;
            active[i] = null;
        }
        activeCount = 0;
        freeCount = slots.length;
        for (int i = 0; i < slots.length; i++) {
            freeStack[i] = slots.length - 1 - i;
        }
    }

    // --------------------------------------------------- salvar e carregar

    /** Teto só para um arquivo estragado não pedir gigabytes de memória. */
    private static final int MAX_SAVED_CAPACITY = 1_000_000;

    /**
     * Escreve as criaturas vivas e a organização do pool.
     *
     * <p>A ordem da lista de ativos e a da pilha de livres vão juntas de
     * propósito. A primeira decide quem age antes; a segunda, qual slot o
     * próximo nascimento usa. Sem elas o mundo recarregado estaria certo e
     * mesmo assim contaria outra história.
     */
    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(slots.length);
        out.writeInt(activeCount);
        out.writeLong(nextId);
        out.writeLong(totalSpawns);
        for (int i = 0; i < activeCount; i++) {
            Creature c = active[i];
            out.writeInt(c.slot);
            out.writeLong(c.id);
            out.writeFloat(c.x);
            out.writeFloat(c.y);
            out.writeFloat(c.age);
            out.writeFloat(c.hunger);
            out.writeFloat(c.health);
            out.writeByte(c.state.ordinal());
            out.writeInt(c.targetTile);
            out.writeInt(c.targetMateSlot);
            out.writeFloat(c.reproductionCooldown);
            out.writeInt(c.factionId);
            out.writeUTF(c.lastDamageCause == null ? "" : c.lastDamageCause);
            out.writeByte(c.species.ordinal());
            out.writeBoolean(c.soldier);
            out.writeFloat(c.work);
            out.writeByte(c.cargo.ordinal());
            out.writeByte(c.cargoAmount);
            out.writeLong(c.firstParent);
            out.writeLong(c.secondParent);
            out.writeByte(c.tool.ordinal());
            out.writeFloat(c.edge);
            out.writeFloat(c.craft);
            out.writeLong(c.taughtBy);
            out.writeFloat(c.reload);
            for (int block : c.genome) {
                out.writeInt(block);
            }
        }
        for (int i = 0; i < freeCount; i++) {
            out.writeInt(freeStack[i]);
        }
    }

    /**
     * Refaz o pool salvo com {@link #writeTo}. Os traços não vêm no arquivo:
     * quem chama os recalcula do genoma com {@code Phenotype}.
     *
     * @param version      a do save: antes da 6 não havia soldados, antes da 9, trabalho, antes da 11, pais, antes da 15, ferro, e antes da 18, ofício
     * @param tileCount    tiles do mundo, para recusar destino fora dele
     * @param factionCount reinos do mundo, para recusar reino que não existe
     */
    public static CreaturePool readFrom(DataInput in, int version, int tileCount, int factionCount)
            throws IOException {
        int capacity = in.readInt();
        int living = in.readInt();
        require(capacity > 0 && capacity <= MAX_SAVED_CAPACITY, "capacidade " + capacity);
        require(living >= 0 && living <= capacity, "criaturas vivas " + living);

        CreaturePool pool = new CreaturePool(capacity);
        pool.nextId = in.readLong();
        pool.totalSpawns = in.readLong();
        for (int i = 0; i < living; i++) {
            Creature c = pool.takeSlot(in.readInt());
            c.id = in.readLong();
            c.x = in.readFloat();
            c.y = in.readFloat();
            c.age = in.readFloat();
            c.hunger = in.readFloat();
            c.health = in.readFloat();
            c.state = CreatureState.VALUES[in.readByte()];
            c.targetTile = in.readInt();
            c.targetMateSlot = in.readInt();
            c.reproductionCooldown = in.readFloat();
            c.factionId = in.readInt();
            String cause = in.readUTF();
            c.lastDamageCause = cause.isEmpty() ? null : cause;
            c.species = Species.VALUES[in.readByte()];
            c.soldier = version >= 6 && in.readBoolean();
            if (version >= 9) {
                c.work = in.readFloat();
                c.cargo = Works.Good.VALUES[in.readByte()];
                c.cargoAmount = in.readByte();
            }
            if (version >= 11) {
                c.firstParent = in.readLong();
                c.secondParent = in.readLong();
            }
            if (version >= 15) {
                readTool(c, in, version);
                c.reload = in.readFloat();
            }
            for (int b = 0; b < c.genome.length; b++) {
                c.genome[b] = in.readInt();
            }
            require(c.targetTile >= -1 && c.targetTile < tileCount, "destino " + c.targetTile);
            require(c.targetMateSlot >= -1 && c.targetMateSlot < capacity,
                    "parceiro " + c.targetMateSlot);
            require(c.factionId >= -1 && c.factionId < factionCount, "reino " + c.factionId);
        }
        pool.freeCount = capacity - living;
        for (int i = 0; i < pool.freeCount; i++) {
            int slot = in.readInt();
            require(slot >= 0 && slot < capacity && !pool.isAlive(slot), "slot livre " + slot);
            pool.freeStack[i] = slot;
        }
        return pool;
    }

    /** Antes da 18 só se sabia se a pessoa levava ferro: ele vem inteiro. */
    private static void readTool(Creature c, DataInput in, int version) throws IOException {
        Tool tool = Tool.VALUES[in.readByte()];
        if (version < 18) {
            tool = tool == Tool.NONE ? tool : Tool.IRON;
            c.hold(tool, tool.edge);
            return;
        }
        c.hold(tool, in.readFloat());
        c.craft = in.readFloat();
        c.taughtBy = in.readLong();
    }

    /** Põe o slot no fim da lista de ativos, sem passar pela pilha de livres. */
    private Creature takeSlot(int slot) throws IOException {
        require(slot >= 0 && slot < slots.length && !isAlive(slot), "slot " + slot);
        Creature creature = slots[slot];
        creature.activeIndex = activeCount;
        active[activeCount++] = creature;
        return creature;
    }

    private static void require(boolean condition, String what) throws IOException {
        if (!condition) {
            throw new IOException("save com valor impossível: " + what);
        }
    }
}
