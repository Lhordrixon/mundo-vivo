package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.PlayerPowers;
import com.emannuel.mundovivo.sim.Monsters;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * Os desenhos da barra, em pixel art de {@value #SIZE} × {@value #SIZE}.
 *
 * <p>Gente e terreno não têm desenho próprio aqui: o botão mostra o mesmo
 * boneco e o mesmo chão que aparecem no mapa.
 */
public final class Icons implements Disposable {

    static final int SIZE = 16;

    /** Os desenhos soltos, na ordem de {@link #DRAWINGS}. */
    enum Icon { PAUSE, PLAY, FAST, FASTER, FLAG, NO_FLAG, BRUSH, LIGHTNING, RAIN, FIRE, HEAL, PLANT, WORLD,
        SPRING, SUMMER, AUTUMN, WINTER, NIGHT,
        METEOR, TORNADO, QUAKE, VOLCANO, HEALING_RAIN,
        SWORDS, PEACE, ERASER, DEMOLISH, SKULL, SIZE_ONE, SIZE_MEDIUM, SIZE_LARGE, SIZE_HUGE,
        SOUND, NO_SOUND, DAM, POWERS, MORE, BACK, CLOSE, HAND }

    private static final String[][] DRAWINGS = {
        { // PAUSE
            "................",
            "................",
            "...www....www...",
            "...www....www...",
            "...www....www...",
            "...www....www...",
            "...www....www...",
            "...www....www...",
            "...www....www...",
            "...www....www...",
            "...www....www...",
            "...www....www...",
            "...ggg....ggg...",
            "...ggg....ggg...",
            "................",
            "................",
        },
        { // PLAY
            "................",
            "...ww...........",
            "...wwww.........",
            "...wwwwww.......",
            "...wwwwwwww.....",
            "...wwwwwwwwww...",
            "...wwwwwwwwwwww.",
            "...wwwwwwwwwwwww",
            "...wwwwwwwwwwww.",
            "...wwwwwwwwwwgg.",
            "...wwwwwwwwgg...",
            "...wwwwwwgg.....",
            "...wwwwgg.......",
            "...wwgg.........",
            "...gg...........",
            "................",
        },
        { // FAST
            "................",
            ".w......w.......",
            ".ww.....ww......",
            ".www....www.....",
            ".wwww...wwww....",
            ".wwwww..wwwww...",
            ".wwwwww.wwwwww..",
            ".wwwwwwwwwwwwww.",
            ".wwwwwwgwwwwwwg.",
            ".wwwwwg.wwwwwg..",
            ".wwwwg..wwwwg...",
            ".wwwg...wwwg....",
            ".wwg....wwg.....",
            ".wg.....wg......",
            ".g......g.......",
            "................",
        },
        { // FASTER
            "................",
            "w....w....w.....",
            "ww...ww...ww....",
            "www..www..www...",
            "wwww.wwww.wwww..",
            "wwwwwwwwwwwwwww.",
            "wwwwwwwwwwwwwwww",
            "wwwwwwwwwwwwwwww",
            "wwwwwgwwwwgwwwwg",
            "wwwwgwwwwgwwwwg.",
            "wwwg.wwwg.wwwg..",
            "wwg..wwg..wwg...",
            "wg...wg...wg....",
            "g....g....g.....",
            "................",
            "................",
        },
        { // FLAG
            "...oo...........",
            "...oo...........",
            "...torrrr.......",
            "...torrrrrrrr...",
            "...torrrrrrrrrr.",
            "...torrrrrrrrr..",
            "...torrrrrrrr...",
            "...torrrrrrrrr..",
            "...toRRRRrrrrrr.",
            "...to....RRRRR..",
            "...to...........",
            "...to...........",
            "...to...........",
            "...to...........",
            "..dttod.........",
            ".ddddddd........",
        },
        { // NO_FLAG
            "...oo.........w.",
            "...oo........ww.",
            "...togggg...ww..",
            "...toggggggww...",
            "...togggggwwggg.",
            "...toggggwwggg..",
            "...togggwwggg...",
            "...toggwwggggg..",
            "...toswwsgggggg.",
            "...towwggsssss..",
            "...tww..........",
            "...ww...........",
            "..wwo...........",
            ".wwto...........",
            "wwdttod.........",
            "wdddddd.........",
        },
        { // BRUSH
            "............tt..",
            "...........too..",
            "..........too...",
            ".........too....",
            "........too.....",
            ".......too......",
            "......gwo.......",
            ".....wgg........",
            "....LLwg........",
            "...LLLLw........",
            "..LLLLL.........",
            "..LLLL..........",
            ".LLL..eeee......",
            ".L..eeLLLLeee...",
            "...eLLLLLLLLLee.",
            "....eeeeeeeeee..",
        },
        { // LIGHTNING
            "........yyyyy...",
            ".......yyyyy....",
            "......yyyyy.....",
            ".....yyyyy......",
            "....yyyyy.......",
            "...yyyyyyyyy....",
            "...yyyyyyyy.....",
            "......yyyy......",
            ".....yyyy.......",
            ".....yyy........",
            "....yyy.........",
            "....yy..........",
            "...yy...........",
            "...y............",
            "................",
            "................",
        },
        { // RAIN
            "................",
            ".....wwww.......",
            "...wwwwwwww.....",
            "..wwwwwwwwwwww..",
            ".wwwwwwwwwwwwww.",
            "wwwwwwwwwwwwwwww",
            "gggwwwwwwwwwwggg",
            ".gggggggggggggg.",
            "................",
            "..c....c....c...",
            "..c....c....c...",
            ".c....c....c....",
            "....c....c....c.",
            "....c....c....c.",
            "...c....c....c..",
            "................",
        },
        { // FIRE
            "................",
            ".......f........",
            "......ff........",
            "......fff...f...",
            "...f..ffff.ff...",
            "...ff.ffff.ff...",
            "..fff.fyyfffff..",
            "..ffffyyyyffff..",
            ".fffyyyyyyyyfff.",
            ".ffyyyywwyyyyff.",
            ".ffyyywwwwyyyff.",
            ".ffyyywwwwyyyff.",
            "..ffyyywwyyyff..",
            "...ffyyyyyyff...",
            ".ootttttttttoo..",
            "..oo.ootoo.oo...",
        },
        { // HEAL
            "................",
            "...rrr...rrr....",
            "..rrrrr.rrrrr...",
            ".rrwwrrrrrrrrr..",
            ".rwwrrrrrrrrrr..",
            ".rwrrrwwwrrrrr..",
            ".rrrrrwwwrrrrR..",
            "..rrwwwwwwwrR...",
            "..rrwwwwwwwRR...",
            "...rrrwwwrRR....",
            "....rrwwwRR.....",
            ".....rrrRR......",
            "......rRR.......",
            ".......R........",
            "................",
            "................",
        },
        { // PLANT
            "................",
            "..........LLL...",
            "........LLLLLL..",
            "..LLL...LLLLee..",
            ".LLLLLL.LLLee...",
            ".eLLLLL.Lee.....",
            "..eeLLLLe.......",
            "....eeeLe.......",
            ".......e........",
            ".......e........",
            ".......e........",
            ".....tttttt.....",
            "...tttttttttt...",
            "..oooooooooooo..",
            "................",
            "................",
        },
        { // WORLD
            "................",
            ".....bbbbb......",
            "...bbLLbbbbb....",
            "..bbLLLLbbLbb...",
            ".bbLLLLbbLLLbb..",
            ".bLLLLbbbLLLLb..",
            "bbLLLbbbbbLLLbb.",
            "bbbLbbbbbbbLbbb.",
            "bbbbbLLbbbbbbbb.",
            "bbbbLLLLbbbbbbb.",
            "bbbbLLLLLbbbbLb.",
            ".bbbbLLLLbbbLb..",
            ".bbbbLLLbbbbbb..",
            "..bbbbLbbbbbb...",
            "...bbbbbbbbb....",
            ".....bbbbb......",
        },
        { // SPRING
            "................",
            "......pp........",
            ".....pppp.......",
            "..pp.pppp.pp....",
            ".pppppPPppppp...",
            ".ppppPyyPpppp...",
            "..pppyyyyppp....",
            "....Pyyyy.P.....",
            "..pppPyyPppp....",
            ".ppppppPppppp...",
            ".ppppp.eppppp...",
            "..ppp..e.ppp....",
            ".......e..LL....",
            "...LL..e.LLL....",
            "....LLLeLL......",
            ".......e........",
        },
        { // SUMMER
            ".......y........",
            "..y....y....y...",
            "...y.......y....",
            "......yyyy......",
            ".....yyyyyy.....",
            "....yyyyyyyy....",
            "....yyyyyyyy....",
            "yyy.yyyyyyyy.yyy",
            "....yyyyyyyf....",
            "....yyyyyyff....",
            ".....yyyyff.....",
            "......yfff......",
            "...y.......y....",
            "..y....y....y...",
            ".......y........",
            "................",
        },
        { // AUTUMN
            "................",
            "..........f.....",
            ".....f...ff.....",
            "....fff.fff.f...",
            "..f.fffffffff...",
            "..ffffffRffff...",
            "...fffffRfffff..",
            ".fffRffRffff....",
            "..fffRfRfRfff...",
            "...fffRRRfffff..",
            "....fffRfff.....",
            "..ffffRRffff....",
            "....f.R..f......",
            ".....RR.........",
            "....RR..........",
            "................",
        },
        { // WINTER
            ".......w........",
            ".....w.w.w......",
            "..w...www...w...",
            "..ww...w...ww...",
            "....ww.w.ww.....",
            ".....wwwww......",
            ".w.w..www..w.w..",
            "wwwwwwwcwwwwwww.",
            ".w.w..www..w.w..",
            ".....wwwww......",
            "....ww.w.ww.....",
            "..ww...w...ww...",
            "..w...www...w...",
            ".....w.w.w......",
            ".......w........",
            "................",
        },
        { // NIGHT
            "................",
            "......yyyy......",
            "....yyyy........",
            "...yyyy.....w...",
            "...yyy..........",
            "..yyyy..........",
            "..yyyy...w......",
            "..yyyy..........",
            "..yyyyy.........",
            "..yyyyyy......w.",
            "...yyyyyyy.yyy..",
            "...yyyyyyyyyy...",
            "....yyyyyyyy....",
            "......yyyy......",
            "................",
            "................",
        },
        { // METEOR
            ".............yf.",
            "...........yyff.",
            "..........yyff..",
            "........yyyff...",
            ".......yyyff....",
            "......yyyff.....",
            "....ffyyfff.....",
            "...fRRRfyf......",
            "..fRooRRff......",
            "..RoRRooRf......",
            "..RRRoRRRf......",
            "..RoRRRoR.......",
            "...RRoRR........",
            "....RRR.........",
            "................",
            ".dd.ddddd.ddd...",
        },
        { // TORNADO
            "................",
            ".gwwwwwwwwwwwg..",
            "..sggggggggggs..",
            "...wwwwwwwwwww..",
            "...sgggggggggs..",
            "....wwwwwwwww...",
            "....sggggggs....",
            ".....wwwwww.....",
            ".....sgggs......",
            "......wwww......",
            ".....sggs.......",
            ".....www........",
            ".....sg...o.....",
            "..o..ww..o......",
            "...ddsgddd......",
            ".dddddddddddd...",
        },
        { // QUAKE
            "................",
            "......RRR.......",
            ".....RRRRR..R...",
            "....RRRRRRR.RR..",
            "...RRRRRRRRR.RR.",
            "....twtttRRR....",
            "....tttt.twt....",
            "....twtt..tt....",
            "....ttt..tttt...",
            "dddddd..ddddddd.",
            "dddddLd..dddddd.",
            ".ooooo...ooooo..",
            "..oooo..ooooo...",
            "...oooo..ooo....",
            "....ooo..oo.....",
            "................",
        },
        { // VOLCANO
            "......ss..s.....",
            "....sssgss......",
            ".....ssgs..f....",
            "...f..ss........",
            ".......y..f.....",
            ".....f.yf.......",
            "......fyy.......",
            ".....ssyfss.....",
            ".....sfyfgs.....",
            "....ssfyfggs....",
            "....sgsffgggs...",
            "...ssggsfsggs...",
            "...sgggsffsggs..",
            "..ssggggsfsgggs.",
            ".ssgggggsffggggs",
            ".sgggggggssggggs",
        },
        { // HEALING_RAIN
            "......wwww......",
            "....wwwwwwww....",
            "..wwwwwwwwwwww..",
            ".wwwwwwwwwwwwww.",
            ".gwwwwwwwwwwwwg.",
            "..gggggggggggg..",
            "................",
            "...L...LL....L..",
            "...L...LL....L..",
            ".L...LLLLLL.....",
            ".L...LLLLLL..L..",
            ".......LL....L..",
            "...L...LL..L....",
            "...L.......L....",
            ".L....L......L..",
            "......L......L..",
        },
        { // SWORDS
            "................",
            ".ww..........ww.",
            ".www........www.",
            "..www......www..",
            "...www....www...",
            "....wgw..wgw....",
            ".....wgwwgw.....",
            "......wggw......",
            "......gwwg......",
            "..t..gww.gww..t.",
            "..tt.ww...ww.tt.",
            "...ttw.....wtt..",
            "....tt....tt....",
            "...ottt..ttto...",
            "..oo..t..t..oo..",
            ".oo..........oo.",
        },
        { // PEACE
            "..oo............",
            "..oo............",
            "..towwwww.......",
            "..towwwwwwwww...",
            "..towwwwwwwwwww.",
            "..towwwLLwwwww..",
            "..towwLLLLwww...",
            "..towwwLLwwwww..",
            "..toggwwwwwwwww.",
            "..to...gggwwww..",
            "..to............",
            "..to............",
            "..to............",
            "..to............",
            ".dttod..........",
            "ddddddd.........",
        },
        { // ERASER
            "................",
            "..........rrr...",
            ".........rrrrr..",
            "........rrrrrrr.",
            ".......rrrrrrrR.",
            "......rrrrrrrRR.",
            ".....wwrrrrrRR..",
            "....wwwwrrrRR...",
            "...wwwwwwrRR....",
            "...gwwwwwwR.....",
            "...ggwwwwg......",
            "....ggwwg.......",
            ".....ggg........",
            "................",
            ".ss.s.sssssssss.",
            "................",
        },
        { // DEMOLISH
            "................",
            ".......R........",
            "......RRR...f...",
            ".....RRRRR.f....",
            "....RRRRRRR...f.",
            "...RRRRRR..RR...",
            "..RRRRRR..RRRR..",
            "...twww..twww...",
            "...twww.ttwww...",
            "...tww..twwww...",
            "...tww.ttwwww...",
            "...twww.twoow...",
            "...twww..toow...",
            ".g.ttt.g.ttot.g.",
            "gsg...gsg...gsg.",
            "dddddddddddddddd",
        },
        { // SKULL
            "................",
            ".....wwwwww.....",
            "...wwwwwwwwww...",
            "..wwwwwwwwwwww..",
            "..wwwwwwwwwwww..",
            "..wsssswwssssw..",
            "..wssssggssssw..",
            "..wssssggssssw..",
            "..wwsswwwwsswg..",
            "...wwwwsswwwg...",
            "....wwwsswwg....",
            "....wwwwwwwg....",
            "....wgwgwgwg....",
            "....wgwgwgwg....",
            ".....g.g.g.g....",
            "................",
        },
        { // SIZE_ONE
            "........ss......",
            "..........ss....",
            "............s...",
            "..s.............",
            ".s..............",
            ".s..............",
            "s...............",
            "s......ww.......",
            ".......ww......s",
            "...............s",
            "..............s.",
            "..............s.",
            ".............s..",
            "...s............",
            "....ss..........",
            "......ss........",
        },
        { // SIZE_MEDIUM
            "........ss......",
            "..........ss....",
            "............s...",
            "..s.............",
            ".s..............",
            ".s.....ww.......",
            "s.....wwww......",
            "s....wwwwww.....",
            ".....wwwwww....s",
            "......wwww.....s",
            ".......ww.....s.",
            "..............s.",
            ".............s..",
            "...s............",
            "....ss..........",
            "......ss........",
        },
        { // SIZE_LARGE
            "........ss......",
            "..........ss....",
            "............s...",
            "..s....ww.......",
            ".s...wwwwww.....",
            ".s..wwwwwwww....",
            "s...wwwwwwww....",
            "s..wwwwwwwwww...",
            "...wwwwwwwwww..s",
            "....wwwwwwww...s",
            "....wwwwwwww..s.",
            ".....wwwwww...s.",
            ".......ww....s..",
            "...s............",
            "....ss..........",
            "......ss........",
        },
        { // SIZE_HUGE
            ".......wws......",
            "....wwwwwwww....",
            "...wwwwwwwwww...",
            "..wwwwwwwwwwww..",
            ".wwwwwwwwwwwwww.",
            ".wwwwwwwwwwwwww.",
            "swwwwwwwwwwwwww.",
            "wwwwwwwwwwwwwwww",
            "wwwwwwwwwwwwwwww",
            ".wwwwwwwwwwwwwws",
            ".wwwwwwwwwwwwww.",
            ".wwwwwwwwwwwwww.",
            "..wwwwwwwwwwww..",
            "...wwwwwwwwww...",
            "....wwwwwwww....",
            "......sww.......",
        },
        { // SOUND
            "................",
            "......ww........",
            ".....www....w...",
            "....wwww.....w..",
            "...wwwww..w...w.",
            "wwwwwwww...w..w.",
            "wwwwwwww...w...w",
            "wwwwwwww...w...w",
            "wwwwwwww...w...w",
            "wwwwwwww...w...w",
            "ggggwwww...w..w.",
            "...gwwww..w...w.",
            "....gwww.....w..",
            ".....gww....w...",
            "......gg........",
            "................",
        },
        { // NO_SOUND
            "................",
            "......gg........",
            ".....ggg........",
            "....gggg........",
            "...ggggg........",
            "gggggggg.w....w.",
            "gggggggg.ww..ww.",
            "gggggggg..wwww..",
            "gggggggg...ww...",
            "gggggggg..wwww..",
            "ssssgggg.ww..ww.",
            "...sgggg.w....w.",
            "....sggg........",
            ".....sgg........",
            "......ss........",
            "................",
        },
        { // DAM
            "................",
            "......bbbb......",
            "......bcbb......",
            "......bbbb......",
            "......bbcb......",
            "................",
            "wgwwgwoooowgwwgw",
            "gwwgwwtttogwwgww",
            "wwgwwgtttowwgwwg",
            "sssssstttossssss",
            "gsggsgtttosggsgg",
            "ggsggsoooosggsgg",
            "ssssss....ssssss",
            ".......cc.......",
            "......c.........",
            "................",
        },
        { // POWERS
            "................",
            ".......w........",
            ".......w........",
            "......www.......",
            "..w...www...w...",
            "...w.wwwww.w....",
            "....wwwwwww.....",
            "..wwwwwwwwwww...",
            "wwwwwwwwwwwwwww.",
            "..ggwwwwwwwgg...",
            "....wwwwwww.....",
            "...w.ggwgg.w....",
            "..g...gwg...g...",
            ".......w........",
            ".......g........",
            "................",
        },
        { // MORE
            "................",
            "................",
            "................",
            "..wwwwwwwwwwww..",
            "..gggggggggggg..",
            "................",
            "................",
            "..wwwwwwwwwwww..",
            "..gggggggggggg..",
            "................",
            "................",
            "..wwwwwwwwwwww..",
            "..gggggggggggg..",
            "................",
            "................",
            "................",
        },
        { // BACK
            "................",
            ".......w........",
            "......ww........",
            ".....www........",
            "....wwww........",
            "...wwwwwwwwwww..",
            "..wwwwwwwwwwww..",
            ".wwwwwwwwwwwww..",
            "..gwwwwwwwwwww..",
            "...gwwwggggggg..",
            "....gwww........",
            ".....gww........",
            "......gw........",
            ".......g........",
            "................",
            "................",
        },
        { // CLOSE
            "................",
            "................",
            "..ww........ww..",
            "..www......www..",
            "...www....www...",
            "....www..www....",
            ".....wwwwww.....",
            "......wwww......",
            "......wwww......",
            ".....wwwwww.....",
            "....www..www....",
            "...www....www...",
            "..www......www..",
            "..gg........gg..",
            "................",
            "................",
        },
        { // HAND
            "................",
            ".......ww.......",
            "....ww.ww.ww....",
            "....ww.ww.ww....",
            "....ww.ww.ww.w..",
            "....ww.ww.ww.ww.",
            "....ww.ww.ww.ww.",
            "....wwwwwwwwwww.",
            ".ww.wwwwwwwwwww.",
            ".wwwwwwwwwwwwww.",
            "..wwwwwwwwwwwwg.",
            "...wwwwwwwwwww..",
            "....wwwwwwwwwg..",
            ".....wwwwwwww...",
            ".....gggggggg...",
            "................",
        },
    };

    /** Na ordem de {@link Climate.Season}. */
    private static final Icon[] SEASONS = {Icon.SPRING, Icon.SUMMER, Icon.AUTUMN, Icon.WINTER};

    /** Na ordem de {@link PlayerPowers.Size}. */
    private static final Icon[] SIZES = {Icon.SIZE_ONE, Icon.SIZE_MEDIUM, Icon.SIZE_LARGE, Icon.SIZE_HUGE};

    private static final TileType[] TERRAINS = {
        TileType.SHALLOW_WATER, TileType.DESERT, TileType.GRASSLAND,
        TileType.FOREST, TileType.MOUNTAIN, TileType.SNOW,
    };

    private final Texture texture;
    private final TextureRegion[] drawings = new TextureRegion[DRAWINGS.length];
    private final TextureRegion[] terrains = new TextureRegion[TERRAINS.length];
    private final Sheet sheet = new Sheet();
    private final CreatureSprites sprites = new CreatureSprites(sheet);
    private final AnimalSprites animals = new AnimalSprites(sheet);
    private final MonsterSprites monsters = new MonsterSprites(sheet);
    private final SpellSprites spells = new SpellSprites(sheet);
    private final SceneSprites scenes = new SceneSprites(sheet);
    private final Sheet.Piece tree = sheet.add(FloraArt.all()[FloraArt.adult(FloraArt.Kind.BROADLEAF, 0)]);

    CreatureSprites people() {
        return sprites;
    }

    AnimalSprites animals() {
        return animals;
    }

    MonsterSprites monsters() {
        return monsters;
    }

    SpellSprites spells() {
        return spells;
    }

    SceneSprites scenes() {
        return scenes;
    }

    Sheet.Piece tree() {
        return tree;
    }

    public Icons() {
        for (Species species : Species.PEOPLE) {
            SpriteBook.Page home = HouseArt.house(species, Villages.WOOD_HOUSE, 0);
            houses[species.people * 2] = sheet.add(home.body);
            houses[species.people * 2 + 1] = home.cloth == null ? null : sheet.add(home.cloth);
        }
        sheet.build();
        Pixmap sheet = new Pixmap(SIZE * Math.max(DRAWINGS.length, TERRAINS.length),
                SIZE * 2, Pixmap.Format.RGBA8888);
        sheet.setBlending(Pixmap.Blending.None);
        for (int i = 0; i < DRAWINGS.length; i++) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    sheet.drawPixel(i * SIZE + x, y, inked(DRAWINGS[i], x, y));
                }
            }
        }
        for (int i = 0; i < TERRAINS.length; i++) {
            int[] colors = sample(TERRAINS[i]);
            for (int p = 0; p < colors.length; p++) {
                sheet.drawPixel(i * SIZE + p % SIZE, SIZE + p / SIZE, colors[p]);
            }
        }
        texture = new Texture(sheet);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        sheet.dispose();
        for (int i = 0; i < drawings.length; i++) {
            drawings[i] = new TextureRegion(texture, i * SIZE, 0, SIZE, SIZE);
        }
        for (int i = 0; i < terrains.length; i++) {
            terrains[i] = new TextureRegion(texture, i * SIZE, SIZE, SIZE, SIZE);
        }
    }

    /** Um pedaço de 2 × 2 tiles do terreno, tirado do pintor do mapa. */
    private static int[] sample(TileType type) {
        int tiles = SIZE / TerrainPainter.PIXELS;
        World patch = new World(tiles + 2, tiles + 2, 5L);
        for (int y = 0; y < patch.height(); y++) {
            for (int x = 0; x < patch.width(); x++) {
                patch.setTile(x, y, type);
            }
        }
        int[] colors = new int[SIZE * SIZE];
        FloraMap flora = new FloraMap(patch);
        flora.populate(new Rng(5L));
        new TerrainPainter(patch, flora, null, null).paint(1, 1, tiles, tiles, colors);
        return colors;
    }

    /** A cor da paleta, ou o contorno escuro em volta do desenho, até onde o quadro deixa. */
    private static int inked(String[] art, int x, int y) {
        int color = colorOf(art[y].charAt(x));
        if (color != 0) {
            return Palette.near(color);
        }
        boolean touches = x > 0 && art[y].charAt(x - 1) != '.' || x < SIZE - 1 && art[y].charAt(x + 1) != '.'
                || y > 0 && art[y - 1].charAt(x) != '.' || y < SIZE - 1 && art[y + 1].charAt(x) != '.';
        return touches ? Palette.INK : 0;
    }

    private static int colorOf(char letter) {
        switch (letter) {
            case '.': return 0;
            case 'w': return 0xF2F5FAFF; // claro
            case 'g': return 0xA9B2C4FF; // cinza
            case 's': return 0x7C8598FF; // cinza escuro
            case 'r': return 0xE4574CFF; // pano
            case 'R': return 0xA83730FF; // pano na sombra
            case 't': return 0xB98652FF; // madeira na luz
            case 'o': return 0x7E5530FF; // madeira
            case 'd': return 0x6C8F45FF; // capim
            case 'b': return 0x3F8FC4FF; // mar
            case 'L': return 0x6DB04CFF; // terra
            case 'e': return 0x3F7A34FF; // terra na sombra
            case 'y': return 0xFFD84AFF; // raio
            case 'f': return 0xEE6C2BFF; // chama
            case 'c': return 0x6FC3F0FF; // gota
            case 'p': return 0xF2A3C0FF; // pétala
            case 'P': return 0xD4708FFF; // pétala na sombra
            default: throw new IllegalArgumentException("ícone sem cor: " + letter);
        }
    }

    void draw(SpriteBatch batch, ControlBar.Button button, boolean on, float left, float bottom, float size) {
        batch.setColor(Color.WHITE);
        if (button.monster != null || button == ControlBar.Button.MONSTERS) {
            drawFitting(batch, monsters.figure(button.monster != null ? button.monster : Monsters.Kind.TROLHO)
                    .body(Figure.Gesture.STAND, 0).region(), left, bottom, size);
            return;
        }
        if (button.spell != null) {
            drawFitting(batch, spells.icon(button.spell).region(), left, bottom, size);
            return;
        }
        if (button.summon != null) {
            drawFitting(batch, spells.figure(button.summon).body(Figure.Gesture.STAND, 0).region(), left, bottom, size);
            return;
        }
        if (button == ControlBar.Button.BLESSINGS || button == ControlBar.Button.CURSES || button == ControlBar.Button.SUMMONS) {
            drawFitting(batch, spells.tab(button.ordinal() - ControlBar.Button.BLESSINGS.ordinal()).region(), left, bottom, size);
            return;
        }
        if (button.species != null) {
            if (button.species.isPerson()) {
                drawPerson(batch, button.species, left, bottom, size);
            } else {
                drawAnimal(batch, button.species, left, bottom, size);
            }
            return;
        }
        switch (button) {
            case PAUSE:     draw(batch, on ? Icon.PLAY : Icon.PAUSE, left, bottom, size); break;
            case POWERS:    draw(batch, on ? Icon.CLOSE : Icon.POWERS, left, bottom, size); break;
            case MORE:      draw(batch, on ? Icon.CLOSE : Icon.MORE, left, bottom, size); break;
            case BACK:      draw(batch, Icon.BACK, left, bottom, size); break;
            case RELEASE:   draw(batch, Icon.HAND, left, bottom, size); break;
            case KINGDOMS:  draw(batch, on ? Icon.FLAG : Icon.NO_FLAG, left, bottom, size); break;
            case SOUND:     draw(batch, on ? Icon.SOUND : Icon.NO_SOUND, left, bottom, size); break;
            case MENU:      draw(batch, Icon.WORLD, left, bottom, size); break;
            case PEOPLE:    drawCouple(batch, left, bottom, size); break;
            case NATURE:    drawFitting(batch, tree.region(), left, bottom, size); break;
            case TERRAIN:   draw(batch, Icon.BRUSH, left, bottom, size); break;
            case DANGER:    draw(batch, Icon.LIGHTNING, left, bottom, size); break;
            case HEAL:      draw(batch, Icon.HEAL, left, bottom, size); break;
            case PLANT:     draw(batch, Icon.PLANT, left, bottom, size); break;
            case FIRE:      draw(batch, Icon.FIRE, left, bottom, size); break;
            case LIGHTNING: draw(batch, Icon.LIGHTNING, left, bottom, size); break;
            case RAIN:      draw(batch, Icon.RAIN, left, bottom, size); break;
            case HEALING_RAIN: draw(batch, Icon.HEALING_RAIN, left, bottom, size); break;
            case METEOR:    draw(batch, Icon.METEOR, left, bottom, size); break;
            case TORNADO:   draw(batch, Icon.TORNADO, left, bottom, size); break;
            case QUAKE:     draw(batch, Icon.QUAKE, left, bottom, size); break;
            case VOLCANO:   draw(batch, Icon.VOLCANO, left, bottom, size); break;
            case WAR:       draw(batch, Icon.SWORDS, left, bottom, size); break;
            case PEACE:     draw(batch, Icon.PEACE, left, bottom, size); break;
            case ERASE:
            case ERASE_GROUND: draw(batch, Icon.ERASER, left, bottom, size); break;
            case DEMOLISH:  draw(batch, Icon.DEMOLISH, left, bottom, size); break;
            case ERASE_LIFE: draw(batch, Icon.SKULL, left, bottom, size); break;
            case DAM:       draw(batch, Icon.DAM, left, bottom, size); break;
            default:
                batch.draw(terrains[button.ordinal() - ControlBar.Button.SEA.ordinal()],
                        left, bottom, size, size);
                break;
        }
    }

    /** Uma seta, duas ou três: o passo do tempo sem ler o número. */
    void drawSpeed(SpriteBatch batch, String times, float left, float bottom, float size) {
        batch.setColor(Color.WHITE);
        draw(batch, times.equals("1x") ? Icon.PLAY : times.equals("3x") ? Icon.FAST : Icon.FASTER, left, bottom, size);
    }

    /** A mancha que o pincel deixa, dentro da maior delas. */
    void drawSize(SpriteBatch batch, PlayerPowers.Size brush, float left, float bottom, float size) {
        batch.setColor(Color.WHITE);
        draw(batch, SIZES[brush.ordinal()], left, bottom, size);
    }

    private void draw(SpriteBatch batch, Icon icon, float left, float bottom, float size) {
        batch.draw(drawings[icon.ordinal()], left, bottom, size, size);
    }

    /** A estação durante o dia; de noite, a lua. */
    void drawTime(SpriteBatch batch, Climate climate, float left, float bottom, float size) {
        batch.setColor(Color.WHITE);
        draw(batch, climate.daylight() < 0.5f ? Icon.NIGHT : SEASONS[climate.season().ordinal()], left, bottom, size);
    }

    /** Um de cada povo, um pouco sobrepostos. */
    private void drawCouple(SpriteBatch batch, float left, float bottom, float size) {
        drawPerson(batch, Species.HORNED, left + size * 0.36f, bottom, size);
        drawPerson(batch, Species.EARED, left - size * 0.18f, bottom, size);
    }

    /** A casa de cada povo: o corpo e, na vaga seguinte, os panos. */
    private final Sheet.Piece[] houses = new Sheet.Piece[Species.PEOPLE.length * 2];

    void drawHouse(SpriteBatch batch, Species people, float x, float y, float pixel, Color cloth) {
        batch.setColor(Color.WHITE);
        houses[people.people * 2].draw(batch, x, y, pixel);
        if (houses[people.people * 2 + 1] != null) {
            batch.setColor(cloth);
            houses[people.people * 2 + 1].draw(batch, x, y, pixel);
        }
        batch.setColor(Color.WHITE);
    }

    /** O bicho do mapa, ampliado o quanto couber sem quebrar os pixels. */
    private void drawAnimal(SpriteBatch batch, Species species, float left, float bottom, float size) {
        TextureRegion region = animals.figure(species, false, true).body(Figure.Gesture.STAND, 0).region();
        drawFitting(batch, region, left, bottom, size);
    }

    private static void drawFitting(SpriteBatch batch, TextureRegion region, float left, float bottom, float size) {
        int longest = Math.max(region.getRegionWidth(), region.getRegionHeight());
        float pixel = Math.max(1f, Math.round(1.15f * size / longest));
        float width = region.getRegionWidth() * pixel;
        batch.draw(region, (float) Math.floor(left + (size - width) / 2f), bottom,
                width, region.getRegionHeight() * pixel);
    }

    /** A gente do mapa, de corpo inteiro, em pixels do tamanho que couber. */
    private void drawPerson(SpriteBatch batch, Species species, float left, float bottom, float size) {
        Figure figure = sprites.figure(species, false, false);
        float pixel = Math.max(1f, Math.round(1.2f * size / figure.tall));
        figure.draw(batch, Figure.Gesture.STAND, 0, (float) Math.floor(left + size / 2f), bottom + pixel, pixel, false,
                Color.WHITE, Color.LIGHT_GRAY);
    }

    /** A nuvem, para quem desenha a chuva no mapa. */
    TextureRegion cloud() {
        return new TextureRegion(drawings[Icon.RAIN.ordinal()], 0, 0, SIZE, SIZE / 2);
    }

    @Override
    public void dispose() {
        texture.dispose();
        sheet.dispose();
    }
}
