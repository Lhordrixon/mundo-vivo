package com.emannuel.mundovivo.render;

/** Os desenhos das cenas de vida: barco, cais, farol, muralha, cemitério, festa, pipa, ponte e restos de batalha. */
final class SceneSprites {

    static final int GRAVES = 5;
    static final int REMAINS = 5;

    final Sheet.Piece[] boat = new Sheet.Piece[2];
    final Sheet.Piece[] net = new Sheet.Piece[2];
    final Sheet.Piece[] ferry = new Sheet.Piece[2];
    final Sheet.Piece[] bunting = new Sheet.Piece[2];
    final Sheet.Piece[] note = new Sheet.Piece[2];
    final Sheet.Piece[] kite = new Sheet.Piece[2];
    final Sheet.Piece[] wall = new Sheet.Piece[2];
    final Sheet.Piece[] bridgeAcross = new Sheet.Piece[2];
    final Sheet.Piece[] bridgeDown = new Sheet.Piece[2];
    final Sheet.Piece[] dust = new Sheet.Piece[2];
    final Sheet.Piece[] lighthouse = new Sheet.Piece[2];
    final Sheet.Piece[] grave = new Sheet.Piece[GRAVES];
    final Sheet.Piece[] remains = new Sheet.Piece[REMAINS];
    final Sheet.Piece pier;
    final Sheet.Piece lighthouseWorks;
    final Sheet.Piece reef;
    final Sheet.Piece beam;
    final Sheet.Piece wallSide;
    final Sheet.Piece turret;
    /** A portinhola: de frente, de lado, e as duas trancadas. */
    final Sheet.Piece[] postern = new Sheet.Piece[4];
    final Sheet.Piece tower;
    final Sheet.Piece gateOpen;
    final Sheet.Piece gateAside;
    final Sheet.Piece gateShut;
    final Sheet.Piece gateFallen;
    final Sheet.Piece bier;
    final Sheet.Piece mourning;
    final Sheet.Piece table;
    final Sheet.Piece lantern;
    final Sheet.Piece dot;
    final Sheet.Piece scaffold;
    final Sheet.Piece bandage;

    SceneSprites(Sheet sheet) {
        SpriteBook book = SpriteBook.get();
        for (int i = 0; i < 2; i++) {
            boat[i] = sheet.add(book.page("cena/barco/" + i).body);
            net[i] = sheet.add(book.page("cena/barco.rede/" + i).body);
            ferry[i] = sheet.add(book.page("cena/balsa/" + i).body);
            bunting[i] = sheet.add(book.page("cena/varal/" + i).body);
            note[i] = sheet.add(book.page("cena/nota/" + i).body);
            kite[i] = sheet.add(book.page("cena/pipa/" + i).body);
            wall[i] = sheet.add(book.page("cena/muro.h/" + i).body);
            bridgeAcross[i] = sheet.add(book.page("cena/ponte.h/" + i).body);
            bridgeDown[i] = sheet.add(book.page("cena/ponte.v/" + i).body);
            dust[i] = sheet.add(book.page("cena/poeira/" + i).body);
            lighthouse[i] = sheet.add(book.page("cena/farol/" + i).body);
        }
        for (int i = 0; i < GRAVES; i++) {
            grave[i] = sheet.add(book.page("cena/cova/" + i).body);
        }
        for (int i = 0; i < REMAINS; i++) {
            remains[i] = sheet.add(book.page("cena/resto/" + i).body);
        }
        pier = sheet.add(book.page("cena/cais").body);
        reef = sheet.add(book.page("cena/recife").body);
        lighthouseWorks = sheet.add(book.page("cena/farol.obra").body);
        beam = sheet.add(book.page("cena/clarao").body);
        wallSide = sheet.add(book.page("cena/muro.v").body);
        turret = sheet.add(book.page("cena/torrinha").body);
        for (int i = 0; i < postern.length; i++) {
            postern[i] = sheet.add(book.page("cena/portinhola/" + i).body);
        }
        tower = sheet.add(book.page("cena/torre").body);
        gateOpen = sheet.add(book.page("cena/portao.aberto").body);
        gateAside = sheet.add(book.page("cena/portao.lado").body);
        gateShut = sheet.add(book.page("cena/portao.fechado").body);
        gateFallen = sheet.add(book.page("cena/portao.caido").body);
        bier = sheet.add(book.page("cena/esquife").body);
        mourning = sheet.add(book.page("cena/luto").body);
        table = sheet.add(book.page("cena/mesa").body);
        lantern = sheet.add(book.page("cena/lanterna").body);
        dot = sheet.add(book.page("cena/ponto").body);
        scaffold = sheet.add(book.page("cena/andaime").body);
        bandage = sheet.add(book.page("cena/atadura").body);
    }
}
