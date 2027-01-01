package com.emannuel.mundovivo;

import com.emannuel.mundovivo.sim.util.Rng;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Os sons do jogo, feitos por conta: ruído, senos e filtros, sem nenhum
 * arquivo gravado. A mesma voz sai sempre igual, porque o sorteio tem
 * semente própria.
 *
 * <p>Não usa libGDX. Quem decide o que se ouve é {@link Ear}, e quem toca é
 * {@link SoundPlayer}.
 */
final class Synth {

    /** Amostras por segundo, num canal só. */
    static final int RATE = 22050;

    /** Mudou uma receita, sobe: o aparelho refaz os arquivos que guardou. */
    static final int VERSION = 5;

    enum Voice {
        // Os que não param: o fim emenda no começo.
        SEA(true), WIND(true), RAIN(true), FIRE(true), CRICKETS(true), RUMBLE(true),
        // Os que tocam uma vez.
        BIRD_LOW(false), BIRD_HIGH(false), BIRD_TRILL(false), BIRD_TWO(false), BIRD_WARBLE(false),
        BIRD_RISE(false), BIRD_COO(false), HOWL(false),
        // O trabalho e a luta, cada um com dois jeitos de soar.
        CHOP(false), CHOP_SPLIT(false), PICK(false), PICK_CHIP(false), HAMMER(false), HAMMER_PEG(false),
        ANVIL(false), SCYTHE(false), SCYTHE_SHORT(false),
        BOW(false), CLASH(false), CLASH_IRON(false), HORN(false),
        THUNDER(false), BOOM(false), SHOWER(false),
        CREATE(false), HEAL(false), BRUSH(false), CLICK(false), FALL(false),
        // O que responde ao dedo.
        HELLO(false), CALL(false), LEAVES(false), KNOCK(false), CHIP(false), SPLASH(false), TUFT(false),
        // Os poderes: bênção, maldição, invocação e mistura.
        BLESS(false), CURSE(false), SUMMON(false), MIX(false), FEAST(false), TOLL(false);

        static final Voice[] VALUES = values();

        final boolean loops;

        Voice(boolean loops) {
            this.loops = loops;
        }
    }

    private static final double TAU = 2 * Math.PI;

    /** Quanto do fim de um som contínuo se mistura com o começo dele. */
    private static final float SEAM_SECONDS = 0.5f;

    private final Rng rng;
    private float[] out;

    private Synth(Voice voice) {
        rng = new Rng(7919L * (voice.ordinal() + 1));
    }

    /** As amostras de uma voz, de -1 a 1. */
    static float[] make(Voice voice) {
        Synth s = new Synth(voice);
        s.play(voice);
        return s.out;
    }

    private void play(Voice voice) {
        switch (voice) {
            case SEA:
                start(10f + SEAM_SECONDS);
                noise(1f, 500f, 0f);
                swell(5f, 0.3f);
                foam();
                loop(0.16f);
                break;
            case WIND:
                start(12f + SEAM_SECONDS);
                wind();
                loop(0.11f);
                break;
            case RAIN:
                start(6f + SEAM_SECONDS);
                noise(1f, 5200f, 900f);
                drops(90);
                loop(0.09f);
                break;
            case FIRE:
                start(6f + SEAM_SECONDS);
                noise(0.6f, 240f, 0f);
                noise(0.35f, 1100f, 300f);
                crackle(16);
                loop(0.13f);
                break;
            case CRICKETS: // três grilos que se revezam: um canta, outro responde, e há um respiro entre eles
                start(8f + SEAM_SECONDS);
                cricket(2900f, 0.52f, 3, 0.2f, 3.1f, 1f);
                cricket(3250f, 0.74f, 4, 1.9f, 5.4f, 0.55f);
                cricket(2900f, 0.52f, 3, 5.0f, 6.8f, 0.8f);
                cricket(2550f, 0.90f, 2, 6.4f, 7.9f, 0.4f);
                loop(0.034f);
                break;
            case RUMBLE:
                start(5f + SEAM_SECONDS);
                noise(1f, 85f, 0f);
                noise(0.35f, 700f, 200f); // alto-falante de celular não faz grave: é isto que se ouve lá
                swell(1.25f, 0.6f);
                loop(0.24f);
                break;
            case BIRD_LOW:
                start(0.75f);
                chirp(0f, 0.16f, 2300f, 2900f, 0.8f);
                chirp(0.22f, 0.14f, 2900f, 2400f, 1f);
                chirp(0.42f, 0.25f, 2500f, 2150f, 0.8f);
                peak(0.30f);
                break;
            case BIRD_HIGH:
                start(0.6f);
                chirp(0f, 0.07f, 3600f, 4600f, 1f);
                chirp(0.13f, 0.07f, 3500f, 4500f, 0.9f);
                chirp(0.28f, 0.18f, 4600f, 3300f, 0.8f);
                peak(0.26f);
                break;
            case BIRD_TRILL:
                start(0.8f);
                for (int i = 0; i < 9; i++) {
                    chirp(i * 0.075f, 0.05f, 3900f, 3300f, 1f - 0.08f * i);
                }
                peak(0.24f);
                break;
            case BIRD_TWO: // duas notas, a segunda mais baixa: chama e espera
                start(0.62f);
                chirp(0f, 0.16f, 3100f, 3000f, 1f);
                chirp(0.30f, 0.26f, 2500f, 2350f, 0.9f);
                peak(0.28f);
                break;
            case BIRD_WARBLE: // sobe e desce depressa, sem parar
                start(0.9f);
                for (int i = 0; i < 6; i++) {
                    float up = i % 2 == 0 ? 1f : -1f;
                    chirp(i * 0.13f, 0.11f, 3000f - 350f * up, 3000f + 350f * up + 60f * i, 0.7f + 0.05f * i);
                }
                peak(0.26f);
                break;
            case BIRD_RISE: // um assobio só, comprido, que sobe no fim
                start(0.7f);
                chirp(0f, 0.45f, 1900f, 2100f, 0.9f);
                chirp(0.42f, 0.24f, 2100f, 3000f, 1f);
                peak(0.26f);
                break;
            case BIRD_COO: // grave e redondo, três vezes; mais grave ainda, é a coruja
                start(1.1f);
                chirp(0f, 0.22f, 980f, 860f, 0.8f);
                chirp(0.34f, 0.22f, 980f, 860f, 1f);
                chirp(0.68f, 0.36f, 1000f, 800f, 0.9f);
                peak(0.30f);
                break;
            case HOWL:
                start(2.6f);
                howl();
                peak(0.40f);
                break;
            case CHOP: // o estalo da lâmina, e o tronco que responde
                start(0.24f);
                crack(0f, 0.0025f, 0.9f);
                hit(0.004f, 0.7f);
                ring(190f, 0.050f, 0.6f);
                ring(520f, 0.034f, 0.9f);
                ring(905f, 0.022f, 0.6f);
                ring(1460f, 0.012f, 0.35f);
                peak(0.50f);
                break;
            case CHOP_SPLIT: // o golpe que racha: mais seco, e a lasca estala logo depois
                start(0.30f);
                crack(0f, 0.002f, 1f);
                hit(0.003f, 0.6f);
                ring(240f, 0.040f, 0.5f);
                ring(640f, 0.026f, 0.9f);
                ring(1120f, 0.016f, 0.5f);
                crack(0.07f, 0.004f, 0.5f);
                crack(0.11f, 0.003f, 0.3f);
                peak(0.46f);
                break;
            case PICK_CHIP: // a ponta escorrega e solta uma lasca
                start(0.26f);
                crack(0f, 0.002f, 0.7f);
                ring(1420f, 0.035f, 0.6f);
                ring(2240f, 0.028f, 0.5f);
                ring(3380f, 0.016f, 0.3f);
                crack(0.09f, 0.003f, 0.25f);
                peak(0.32f);
                break;
            case PICK:
                start(0.30f);
                hit(0.003f, 0.8f);
                ring(1750f, 0.045f, 0.6f);
                ring(2630f, 0.035f, 0.5f);
                ring(4070f, 0.020f, 0.3f);
                peak(0.34f);
                break;
            case HAMMER:
                start(0.18f);
                crack(0f, 0.002f, 0.6f);
                hit(0.003f, 0.7f);
                ring(410f, 0.040f, 1f);
                ring(745f, 0.025f, 0.6f);
                ring(1190f, 0.014f, 0.35f);
                peak(0.42f);
                break;
            case HAMMER_PEG: // duas batidas na cavilha, a segunda mais fraca
                start(0.32f);
                crack(0f, 0.002f, 0.6f);
                ringAt(0f, 520f, 0.030f, 1f);
                ringAt(0f, 930f, 0.018f, 0.5f);
                crack(0.14f, 0.002f, 0.4f);
                ringAt(0.14f, 560f, 0.026f, 0.7f);
                ringAt(0.14f, 990f, 0.016f, 0.35f);
                peak(0.40f);
                break;
            case ANVIL:
                start(1.3f);
                hit(0.002f, 0.5f);
                ring(1240f, 0.30f, 0.8f);
                ring(2015f, 0.22f, 0.6f);
                ring(3350f, 0.14f, 0.4f);
                ring(4890f, 0.08f, 0.2f);
                peak(0.36f);
                break;
            case SCYTHE:
                start(0.26f);
                whoosh(0.24f, 5000f, 1800f);
                peak(0.20f);
                break;
            case SCYTHE_SHORT: // o corte curto, de quem pega só um feixe
                start(0.18f);
                whoosh(0.16f, 4200f, 2200f);
                peak(0.18f);
                break;
            case BOW:
                start(0.32f);
                ring(205f, 0.055f, 1f);
                ring(412f, 0.035f, 0.5f);
                ring(824f, 0.020f, 0.4f);
                whoosh(0.26f, 3200f, 900f);
                peak(0.42f);
                break;
            case CLASH: // pancada em corpo e escudo de pau
                start(0.24f);
                crack(0f, 0.003f, 0.8f);
                hit(0.018f, 1f);
                ring(135f, 0.060f, 0.7f);
                ring(430f, 0.034f, 0.8f);
                ring(780f, 0.020f, 0.5f);
                peak(0.50f);
                break;
            case CLASH_IRON: // ferro no ferro, entre soldados
                start(0.34f);
                crack(0f, 0.002f, 0.9f);
                hit(0.006f, 0.6f);
                ring(610f, 0.025f, 0.6f);
                ring(1650f, 0.060f, 0.5f);
                ring(2480f, 0.045f, 0.4f);
                peak(0.40f);
                break;
            case HORN:
                start(1.9f);
                horn(0f, 0.65f, 146.8f);
                horn(0.62f, 1.25f, 220f);
                peak(0.50f);
                break;
            case THUNDER:
                start(3.4f);
                thunder();
                peak(0.60f);
                break;
            case BOOM:
                start(2.4f);
                boom();
                peak(0.80f);
                break;
            case SHOWER:
                start(2.4f);
                noise(1f, 5200f, 900f);
                drops(90);
                fade(0.4f, 1.0f);
                peak(0.34f);
                break;
            case CREATE:
                start(0.20f);
                sweep(0f, 0.18f, 320f, 880f, 1f);
                peak(0.40f);
                break;
            case HEAL:
                start(1.1f);
                bell(0f, 784f, 0.22f, 1f);
                bell(0.10f, 988f, 0.22f, 0.9f);
                bell(0.20f, 1175f, 0.28f, 0.9f);
                peak(0.34f);
                break;
            case BRUSH:
                start(0.12f);
                whoosh(0.12f, 1500f, 700f);
                peak(0.18f);
                break;
            case FALL:
                start(0.24f);
                sweep(0f, 0.22f, 420f, 105f, 1f);
                sweep(0f, 0.22f, 1260f, 420f, 0.4f); // o que o celular toca da queda
                peak(0.42f);
                break;
            case CLICK:
                start(0.05f);
                ring(880f, 0.009f, 1f);
                peak(0.30f);
                break;
            case HELLO: // duas sílabas curtas, de baixo para cima
                start(0.34f);
                sweep(0f, 0.10f, 300f, 390f, 1f);
                sweep(0f, 0.10f, 600f, 780f, 0.4f);
                sweep(0.13f, 0.17f, 430f, 620f, 1f);
                sweep(0.13f, 0.17f, 860f, 1240f, 0.35f);
                peak(0.42f);
                break;
            case BLESS: // quatro sinos que sobem
                start(1.4f);
                bell(0f, 523f, 0.30f, 0.9f);
                bell(0.12f, 659f, 0.30f, 0.9f);
                bell(0.24f, 784f, 0.34f, 0.9f);
                bell(0.36f, 1047f, 0.55f, 1f);
                peak(0.36f);
                break;
            case CURSE: // um ronco que desce, com outro meio tom acima
                start(1.4f);
                sweep(0f, 1.1f, 220f, 70f, 1f);
                sweep(0.05f, 1.0f, 233f, 74f, 0.7f);
                sweep(0.3f, 0.6f, 1400f, 300f, 0.15f);
                sweep(0f, 1.1f, 660f, 210f, 0.55f); // o mesmo ronco, três vezes mais alto: o grave não sai no celular
                sweep(0.05f, 1.0f, 932f, 296f, 0.3f);
                peak(0.50f);
                break;
            case SUMMON: // duas notas de buzina e um brilho
                start(1.3f);
                horn(0f, 0.45f, 196f);
                horn(0.32f, 0.6f, 294f);
                bell(0.62f, 1175f, 0.45f, 0.6f);
                peak(0.45f);
                break;
            case FEAST: // uma dança curta: sete notas saltadas
                start(1.6f);
                bell(0f, 587f, 0.16f, 0.9f);
                bell(0.16f, 740f, 0.16f, 0.9f);
                bell(0.32f, 880f, 0.16f, 1f);
                bell(0.48f, 740f, 0.16f, 0.8f);
                bell(0.64f, 880f, 0.16f, 0.9f);
                bell(0.80f, 988f, 0.16f, 1f);
                bell(0.96f, 1175f, 0.5f, 1f);
                horn(0f, 0.3f, 147f);
                horn(0.64f, 0.3f, 220f);
                peak(0.50f);
                break;
            case TOLL: // um sino grave, duas vezes, devagar
                start(2.6f);
                bell(0f, 294f, 1.2f, 1f);
                bell(0f, 587f, 0.9f, 0.4f);
                bell(1.2f, 294f, 1.3f, 0.9f);
                bell(1.2f, 587f, 1.0f, 0.35f);
                peak(0.55f);
                break;
            case MIX: // uma subida e dois sinos juntos
                start(1.3f);
                sweep(0f, 0.25f, 300f, 1200f, 0.6f);
                bell(0.22f, 880f, 0.5f, 1f);
                bell(0.22f, 1320f, 0.5f, 0.8f);
                bell(0.42f, 1760f, 0.5f, 0.6f);
                peak(0.42f);
                break;
            case CALL: // um balido
                start(0.42f);
                for (int i = 0; i < 6; i++) {
                    sweep(i * 0.06f, 0.055f, 430f - 14f * i, 405f - 14f * i, 1f);
                    sweep(i * 0.06f, 0.055f, 1290f - 42f * i, 1215f - 42f * i, 0.4f);
                }
                peak(0.36f);
                break;
            case LEAVES:
                start(0.42f);
                whoosh(0.20f, 5200f, 2600f);
                drops(60);
                fade(0.01f, 0.25f);
                peak(0.30f);
                break;
            case KNOCK:
                start(0.30f);
                crack(0f, 0.002f, 0.5f);
                ring(210f, 0.03f, 0.8f);
                ring(340f, 0.02f, 0.5f);
                ring(640f, 0.022f, 0.8f);
                ring(980f, 0.014f, 0.4f);
                peak(0.50f);
                break;
            case CHIP:
                start(0.16f);
                ring(1250f, 0.018f, 1f);
                ring(2100f, 0.012f, 0.6f);
                peak(0.32f);
                break;
            case SPLASH:
                start(0.50f);
                whoosh(0.30f, 2600f, 700f);
                drops(120);
                fade(0.005f, 0.3f);
                peak(0.36f);
                break;
            case TUFT:
                start(0.12f);
                whoosh(0.12f, 900f, 300f);
                peak(0.26f);
                break;
            default:
                throw new IllegalStateException("voz sem receita: " + voice);
        }
    }

    // -------------------------------------------------------------- receitas

    private void start(float seconds) {
        out = new float[Math.round(seconds * RATE)];
    }

    private float white() {
        return rng.nextFloat() * 2f - 1f;
    }

    /** Quanto um filtro simples anda por amostra para cortar nesta frequência. */
    private static float cut(float hertz) {
        return (float) (1 - Math.exp(-TAU * hertz / RATE));
    }

    /** Ruído sem o que há acima de {@code high} e abaixo de {@code low}. */
    private void noise(float amount, float high, float low) {
        float first = 0f;
        float second = 0f;
        float floor = 0f;
        for (int i = 0; i < out.length; i++) {
            first += cut(high) * (white() - first);
            second += cut(high) * (first - second);
            floor += cut(Math.max(low, 12f)) * (second - floor);
            out[i] += amount * (second - floor);
        }
    }

    /** Sobe e desce sem parar. O período tem de caber certo no som. */
    private void swell(float period, float least) {
        for (int i = 0; i < out.length; i++) {
            double up = Math.sin(Math.PI * i / RATE / period);
            out[i] *= (float) (least + (1 - least) * up * up);
        }
    }

    /** O chiado da onda, logo depois de ela subir. */
    private void foam() {
        float slow = 0f;
        for (int i = 0; i < out.length; i++) {
            float w = white();
            slow += cut(2200f) * (w - slow);
            double up = Math.max(0, Math.sin(Math.PI * (i / (double) RATE - 0.9) / 5));
            out[i] += (float) (0.035 * (w - slow) * Math.pow(up * up, 3));
        }
    }

    /** Ruído por um filtro estreito que passeia entre grave e agudo. */
    private void wind() {
        float low = 0f;
        float band = 0f;
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            double hertz = 420 + 170 * Math.sin(TAU * t / 6) + 90 * Math.sin(TAU * t / 4 + 1);
            float f = (float) (2 * Math.sin(Math.PI * hertz / RATE));
            low += f * band;
            band += f * (white() - low - 0.35f * band);
            out[i] = (float) (band * (0.65 + 0.35 * Math.sin(TAU * t / 6 + 0.6)));
        }
    }

    private void drops(int perSecond) {
        for (int n = Math.round(perSecond * out.length / (float) RATE); n > 0; n--) {
            int at = rng.nextInt(out.length);
            float hertz = rng.range(1400f, 3800f);
            float loud = rng.nextFloat();
            add(at, 0.012f, hertz, hertz * 1.3f, 0.004f, 0.10f * loud * loud);
        }
    }

    private void crackle(int perSecond) {
        for (int n = Math.round(perSecond * out.length / (float) RATE); n > 0; n--) {
            int at = rng.nextInt(out.length);
            float loud = rng.nextFloat();
            float decay = rng.range(0.001f, 0.006f) * RATE;
            for (int i = 0; i < decay * 6 && at + i < out.length; i++) {
                out[at + i] += (float) (0.4f * loud * loud * loud * white() * Math.exp(-i / decay));
            }
        }
    }

    /** Um grilo canta de {@code from} a {@code until}; nenhum trilo sai igual ao outro em tom, força ou espera. */
    private void cricket(float hertz, float every, int pulses, float from, float until, float loud) {
        for (float t = from; t < until; t += every * rng.range(0.8f, 1.3f)) {
            float tone = hertz * rng.range(0.97f, 1.03f);
            float strength = loud * rng.range(0.45f, 1f);
            for (int p = 0; p < pulses; p++) {
                sweep(t + p * 0.036f, 0.026f, tone, tone * 0.985f, strength * (0.6f + 0.4f * p / pulses));
            }
        }
    }

    /** Um assobio curto que desliza de uma nota a outra. */
    private void sweep(float at, float seconds, float from, float to, float loud) {
        int first = Math.round(at * RATE);
        int length = Math.round(seconds * RATE);
        double phase = 0;
        for (int i = 0; i < length && first + i < out.length; i++) {
            double along = i / (double) length;
            phase += TAU * (from + (to - from) * along) / RATE;
            out[first + i] += (float) (loud * Math.sin(phase) * Math.sin(Math.PI * along));
        }
    }

    private void chirp(float at, float seconds, float from, float to, float loud) {
        sweep(at, seconds, from, to, loud);
        sweep(at, seconds, 2 * from, 2 * to, 0.12f * loud);
    }

    private void add(int at, float seconds, float from, float to, float decay, float loud) {
        double phase = 0;
        int length = Math.round(seconds * RATE);
        for (int i = 0; i < length && at + i < out.length; i++) {
            phase += TAU * (from + (to - from) * i / length) / RATE;
            out[at + i] += (float) (loud * Math.sin(phase) * Math.exp(-i / (decay * RATE)));
        }
    }

    /** Uma coisa que vibra e se cala. */
    private void ring(float hertz, float decay, float loud) {
        add(0, out.length / (float) RATE, hertz, hertz, decay, loud);
    }

    private void ringAt(float at, float hertz, float decay, float loud) {
        add(Math.round(at * RATE), out.length / (float) RATE - at, hertz, hertz, decay, loud);
    }

    /** O estalo seco do contato: só o agudo do ruído, e some num instante. É o que o celular toca de uma pancada. */
    private void crack(float at, float decay, float loud) {
        int first = Math.round(at * RATE);
        float slow = 0f;
        for (int i = 0; i < decay * RATE * 8 && first + i < out.length; i++) {
            float w = white();
            slow += cut(1400f) * (w - slow);
            out[first + i] += (float) (loud * (w - slow) * Math.exp(-i / (decay * RATE)));
        }
    }

    private void bell(float at, float hertz, float decay, float loud) {
        int first = Math.round(at * RATE);
        float left = out.length / (float) RATE - at;
        add(first, left, hertz, hertz, decay, loud);
        add(first, left, 2f * hertz, 2f * hertz, decay * 0.5f, 0.35f * loud);
        add(first, left, 3.01f * hertz, 3.01f * hertz, decay * 0.25f, 0.12f * loud);
    }

    /** O baque do contato. */
    private void hit(float decay, float loud) {
        float soft = 0f;
        for (int i = 0; i < out.length; i++) {
            soft += cut(2600f) * (white() - soft);
            out[i] += (float) (2 * loud * soft * Math.exp(-i / (decay * RATE)));
        }
    }

    /** Ar cortado: ruído que escorrega do agudo ao grave. */
    private void whoosh(float seconds, float from, float to) {
        int length = Math.round(seconds * RATE);
        float high = 0f;
        float low = 0f;
        for (int i = 0; i < length && i < out.length; i++) {
            float along = i / (float) length;
            high += cut(from + (to - from) * along) * (white() - high);
            low += cut(500f) * (high - low);
            out[i] += (float) (0.8f * (high - low) * Math.sin(Math.PI * Math.sqrt(along)));
        }
    }

    private void howl() {
        double phase = 0;
        float breath = 0f;
        for (int i = 0; i < out.length; i++) {
            double along = i / (double) out.length;
            double hertz = along < 0.22 ? 300 + 230 * Math.sin(Math.PI / 2 * along / 0.22)
                    : 530 - 190 * Math.pow((along - 0.22) / 0.78, 1.7);
            hertz += 5 * Math.sin(TAU * 5.2 * i / RATE);
            phase += TAU * hertz / RATE;
            breath += cut(900f) * (white() - breath);
            double shape = Math.pow(Math.sin(Math.PI * Math.pow(along, 0.7)), 0.8);
            out[i] = (float) (shape * (Math.sin(phase) + 0.30 * Math.sin(2 * phase)
                    + 0.10 * Math.sin(3 * phase) + 0.06 * breath));
        }
    }

    private void horn(float at, float seconds, float hertz) {
        int first = Math.round(at * RATE);
        int length = Math.round(seconds * RATE);
        for (int i = 0; i < length && first + i < out.length; i++) {
            double t = i / (double) RATE;
            double shape = Math.min(1, t / 0.07) * Math.min(1, (length - i) / (0.25 * RATE));
            double wave = 0;
            for (int h = 1; h <= 7; h++) { // quanto mais forte o sopro, mais brilho
                wave += Math.sin(TAU * hertz * h * t + 0.02 * h * Math.sin(TAU * 5 * t))
                        * Math.pow(0.62, h - 1) * Math.pow(shape, h * 0.4);
            }
            out[first + i] += (float) (shape * wave);
        }
    }

    private void thunder() {
        float slow = 0f;
        float slower = 0f;
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            float hertz = (float) (90 + 2600 * Math.exp(-t / 0.18));
            slow += cut(hertz) * (white() - slow);
            slower += cut(hertz * 1.5f) * (slow - slower);
            double roll = 0.55 + 0.45 * Math.sin(TAU * 1.7 * t + 1.5 * Math.sin(TAU * 0.6 * t));
            // Quanto mais grave, menos sobra do ruído: a força compensa.
            double gain = Math.sqrt(2700 / hertz);
            out[i] = (float) (gain * slower * Math.exp(-t / 0.95) * (1 + (roll - 1) * Math.min(1, t / 0.6)));
        }
    }

    private void boom() {
        noise(1f, 900f, 0f);
        crackle(60); // o que voa e cai em volta
        double phase = 0;
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            phase += TAU * (34 + 90 * Math.exp(-t / 0.12)) / RATE;
            // Apertar a onda dá a ela o agudo que o alto-falante do celular alcança.
            out[i] = (float) Math.tanh((4 * out[i] + 2 * Math.sin(phase)) * Math.exp(-t / 0.55));
        }
    }

    // ------------------------------------------------------------ acabamento

    private void fade(float in, float after) {
        int rise = Math.round(in * RATE);
        int fall = Math.round(after * RATE);
        for (int i = 0; i < out.length; i++) {
            out[i] *= Math.min(1f, i / (float) rise) * Math.min(1f, (out.length - 1 - i) / (float) fall);
        }
    }

    /** Amacia as pontas, que senão estalam, e põe o ponto mais alto neste volume. */
    private void peak(float loud) {
        fade(0.002f, 0.02f);
        float top = 1e-6f;
        for (float sample : out) {
            top = Math.max(top, Math.abs(sample));
        }
        for (int i = 0; i < out.length; i++) {
            out[i] *= loud / top;
        }
    }

    /** Emenda o fim no começo e põe o volume médio neste valor. */
    private void loop(float loud) {
        int seam = Math.round(SEAM_SECONDS * RATE);
        float[] whole = new float[out.length - seam];
        double sum = 0;
        for (int i = 0; i < whole.length; i++) {
            whole[i] = out[i];
            if (i < seam) { // a soma dos quadrados é 1: o volume não afunda na emenda
                double along = Math.PI / 2 * i / seam;
                whole[i] = (float) (out[i] * Math.sin(along) + out[whole.length + i] * Math.cos(along));
            }
            sum += whole[i] * whole[i];
        }
        float gain = loud / (float) Math.sqrt(sum / whole.length);
        for (int i = 0; i < whole.length; i++) {
            whole[i] = (float) Math.tanh(whole[i] * gain);
        }
        out = whole;
    }

    // --------------------------------------------------------------- arquivo

    /** As amostras num WAV de 16 bits, que PC e celular sabem abrir. */
    static byte[] wav(float[] samples) {
        ByteBuffer file = ByteBuffer.allocate(44 + 2 * samples.length).order(ByteOrder.LITTLE_ENDIAN);
        file.putInt(0x46464952).putInt(36 + 2 * samples.length).putInt(0x45564157); // RIFF, WAVE
        file.putInt(0x20746D66).putInt(16).putShort((short) 1).putShort((short) 1); // fmt, um canal
        file.putInt(RATE).putInt(2 * RATE).putShort((short) 2).putShort((short) 16);
        file.putInt(0x61746164).putInt(2 * samples.length); // data
        for (float sample : samples) {
            file.putShort((short) Math.round(32767f * Math.max(-1f, Math.min(1f, sample))));
        }
        return file.array();
    }
}
