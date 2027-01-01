package com.emannuel.mundovivo.sim.creature;

import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.genetics.Genome;

/**
 * Uma criatura.
 *
 * <p>Objeto mutável e reaproveitado: instâncias nunca são criadas durante a
 * simulação, só emprestadas e devolvidas ao {@link CreaturePool}. É por
 * isso que os campos são públicos e não há construtor com argumentos —
 * nascer é {@link #reset}, morrer é voltar para a pilha de livres.
 *
 * <p>Se um dia a contagem de criaturas passar da casa dos milhares e o
 * perfil acusar falha de cache, o caminho é trocar este objeto por arrays
 * paralelos. Enquanto não acusar, objeto legível vence array esperto.
 */
public final class Creature {

    /** Posição no pool. Nunca muda; é a identidade da instância. */
    final int slot;

    /** Onde está na lista de ativos. Mantido pelo pool para remoção em O(1). */
    int activeIndex = -1;

    /** Identificador único e crescente, atribuído a cada nascimento. */
    public long id;

    /** Os números dos pais, ou -1 de quem nasceu sem eles. */
    public long firstParent = -1L;
    public long secondParent = -1L;

    /** Posição contínua em tiles — não em pixels. */
    public float x;
    public float y;

    /** Segundos de vida. */
    public float age;

    /** Fome em [0,1]: 0 é saciada, 1 é morrendo de inanição. */
    public float hunger;

    /** Vida em [0,1]. */
    public float health;

    public CreatureState state = CreatureState.WANDERING;

    /** Tile de destino, ou -1 quando não há. */
    public int targetTile = -1;

    /** Outra criatura sendo perseguida para reprodução, ou -1. */
    public int targetMateSlot = -1;

    /** Segundos restantes até poder reproduzir de novo. */
    public float reproductionCooldown;

    /**
     * Facção a que pertence: herdada de um dos pais, ou nova ao nascer sem
     * eles — hoje, só a população inicial do mundo. -1 é o valor de um
     * slot que ainda não recebeu vida nenhuma; nenhuma criatura ativa deve
     * carregar esse valor. Quem atribui é {@code Simulation}, não o pool:
     * o pool não sabe o que é uma facção, só devolve um slot em branco.
     */
    public int factionId = -1;

    /** Foi chamada para a guerra, mesmo que agora esteja procurando comida. */
    public boolean soldier;

    /** A ferramenta na mão, e quantos segundos de trabalho ela ainda aguenta. */
    public Tool tool = Tool.NONE;
    public float edge;

    /** Quanto sabe do ofício de fazer ferramentas, de 0 a 1; e com quem aprendeu, ou -1 se sozinha. */
    public float craft;
    public long taughtBy = -1L;

    /** Segundos até poder atirar outra flecha, ou até olhar em volta de novo. */
    public float reload;

    /** Segundos já gastos na tarefa atual; zero, ainda a caminho; negativo, quanto falta de uma conversa. */
    public float work;

    /** O que leva nas costas, e quanto. */
    public Works.Good cargo = Works.Good.NONE;
    public int cargoAmount;

    /** Causa do último dano sofrido, ou {@code null} se ainda não levou nenhum. */
    public String lastDamageCause;

    /**
     * Espécie a que pertence: herdada dos pais, ou sorteada ao nascer sem
     * eles — hoje, só a população inicial do mundo.
     *
     * <p>Diferente de {@link #factionId}, que usa -1 como "ainda não
     * atribuído", aqui não há valor inválido: uma criatura sem espécie não
     * faz sentido nem por um instante, e quem varre a lista de vivos não
     * deveria precisar checar nulo. Começa na primeira constante e
     * {@code Simulation} sobrescreve logo depois do spawn.
     */
    public Species species = Species.VALUES[0];

    /**
     * O genoma: oito blocos de 32 bits, herdados dos pais.
     *
     * <p>Alocado no construtor, uma vez por slot do pool, e reescrito a
     * cada nascimento — nunca trocado por um array novo. É a mesma regra
     * que vale para o resto da criatura: depois da construção do pool, a
     * simulação não aloca.
     *
     * <p>Final para tornar isso impossível de violar por descuido: quem
     * quiser mudar o genoma tem que escrever nas posições, e escrever nas
     * posições é barato.
     */
    public final int[] genome = new int[Genome.BLOCKS];

    // --- traços, calculados do genoma por Phenotype a cada nascimento ---

    /** Porte, em fração da média da espécie. Ainda sem consumidor. */
    public float size = 1f;

    /** Velocidade própria, já multiplicada sobre a base do config. */
    public float speedTilesPerSecond;

    /** Alcance de busca por comida, já multiplicado sobre a base do config. */
    public float visionRadiusTiles;

    /** Fome por segundo desta criatura, já multiplicada sobre a base. */
    public float metabolicRate;

    /** Idade máxima desta criatura, já multiplicada sobre a base. */
    public float maxAgeSeconds;

    /** Fome: o dano que já existia antes de haver dano externo. */
    public static final String CAUSE_STARVATION = "fome";

    /** Terreno que fere quem está em cima — hoje, oceano profundo. */
    public static final String CAUSE_HAZARDOUS_TERRAIN = "terreno perigoso";

    /** Um raio do jogador: a causa que vem de fora da simulação. */
    public static final String CAUSE_LIGHTNING = "raio";

    /**
     * Outra criatura, de facção diferente, estava perto o bastante.
     *
     * <p>Primeira causa de dano em que quem fere é alguém de dentro da
     * simulação — fome e terreno são o mundo, o raio é o jogador. Quem
     * bateu não fica aqui: na hora da morte, {@code Simulation.die} acha o
     * inimigo mais perto e o escreve na crônica.
     */
    public static final String CAUSE_COMBAT = "combate";

    /** Uma flecha: quem atirou estava longe. Ver {@code sim/Arrows}. */
    public static final String CAUSE_ARROW = "flecha";

    /** Um lobo com fome a mordeu. Vale para cervo e para gente. */
    public static final String CAUSE_WOLF = "lobo";
    public static final String CAUSE_BEAST = "bicho";
    public static final String CAUSE_MONSTER = "monstro";

    /** Uma maldição do jogador. */
    public static final String CAUSE_PLAGUE = "peste";
    public static final String CAUSE_HAIL = "granizo";

    /** Um incêndio. */
    public static final String CAUSE_FIRE = "fogo";

    /** As forças da natureza: ver {@code sim/Forces}. */
    public static final String CAUSE_METEOR = "meteoro";
    public static final String CAUSE_TORNADO = "tornado";
    public static final String CAUSE_QUAKE = "terremoto";
    public static final String CAUSE_LAVA = "lava";

    /** A mão do jogador, que tira do mundo sem raio nem fogo. */
    public static final String CAUSE_PLAYER = "jogador";

    Creature(int slot) {
        this.slot = slot;
    }

    public int slot() {
        return slot;
    }

    /**
     * Prepara a instância para uma nova vida.
     *
     * @param genomaDeNascimento copiado para o genoma desta criatura;
     *                           {@code null} zera o genoma, que é um genoma
     *                           válido como outro qualquer — quem chama é
     *                           que decide se preenche depois
     */
    void reset(long id, float x, float y, float startingHunger, float cooldown,
               int[] genomaDeNascimento) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.age = 0f;
        this.hunger = startingHunger;
        this.health = 1f;
        this.state = CreatureState.WANDERING;
        this.targetTile = -1;
        this.targetMateSlot = -1;
        this.reproductionCooldown = cooldown;
        this.firstParent = -1L;
        this.secondParent = -1L;
        this.factionId = -1;
        this.soldier = false;
        this.tool = Tool.NONE;
        this.edge = 0f;
        this.craft = 0f;
        this.taughtBy = -1L;
        this.reload = 0f;
        this.work = 0f;
        this.cargo = Works.Good.NONE;
        this.cargoAmount = 0;
        this.lastDamageCause = null;
        // Valor válido, não sentinela: o slot reciclado não pode carregar a
        // espécie da vida anterior, e também não pode ficar nulo no intervalo
        // entre o spawn e a atribuição de quem chamou.
        this.species = Species.VALUES[0];

        // Cópia posição a posição: o array é final e reaproveitado, então
        // guardar a referência do chamador deixaria duas criaturas
        // compartilhando genoma na primeira distração.
        if (genomaDeNascimento == null) {
            for (int i = 0; i < genome.length; i++) {
                genome[i] = 0;
            }
        } else {
            for (int i = 0; i < genome.length; i++) {
                genome[i] = genomaDeNascimento[i];
            }
        }
    }

    /**
     * Tira vida da criatura, por qualquer motivo.
     *
     * <p>É a única porta de entrada de dano do jogo. Não mata: só avisa,
     * pelo retorno, que o golpe foi fatal; quem trata a morte é
     * {@code Simulation}. Por quê: docs/decisoes/0008-porta-unica-de-dano.md.
     *
     * @param amount quanto de vida tirar, em [0,1]; valores &le; 0 são
     *               ignorados, para um dano de zero não apagar a causa da
     *               pancada anterior
     * @param cause  o que causou — use as constantes {@code CAUSE_*} para
     *               as causas da própria simulação
     * @return {@code true} se <em>este</em> golpe zerou a vida; {@code false}
     *         se a criatura sobreviveu, ou se já estava com a vida zerada
     *         antes dele — assim dois golpes na mesma criatura não contam
     *         duas mortes
     */
    public boolean applyDamage(float amount, String cause) {
        if (amount <= 0f || health <= 0f) {
            return false;
        }
        this.lastDamageCause = cause;
        this.health = Math.max(0f, health - amount);
        return health <= 0f;
    }

    /** Leva ferro: trabalha mais depressa, fere mais e aguenta mais. */
    public boolean hasIron() {
        return tool == Tool.IRON;
    }

    /** Pega uma ferramenta, com o fio que ela tem; a que estava na mão some. */
    public void hold(Tool tool, float edge) {
        this.tool = tool;
        this.edge = edge;
    }

    public int tileX() {
        return (int) x;
    }

    public int tileY() {
        return (int) y;
    }

    public boolean isAdult(CreatureConfig config) {
        return age >= config.adultAgeSeconds;
    }

    /** Adulta, saciada, saudável e fora do período de espera. */
    public boolean canReproduce(CreatureConfig config) {
        return isAdult(config)
                && reproductionCooldown <= 0f
                && hunger <= config.reproductionHungerMax
                && health > 0.5f;
    }

    public float distanceTo(Creature other) {
        float dx = other.x - x;
        float dy = other.y - y;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    @Override
    public String toString() {
        return "Creature#" + id + "{" + state
                + " em (" + String.format("%.1f", x) + "," + String.format("%.1f", y) + ")"
                + " fome=" + String.format("%.2f", hunger)
                + " vida=" + String.format("%.2f", health)
                + " idade=" + String.format("%.0f", age) + "s"
                + " facção=" + factionId + "}";
    }
}
