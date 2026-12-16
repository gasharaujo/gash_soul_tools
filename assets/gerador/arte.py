"""Pixel art do mod. Cada sprite é desenhado em ASCII e colorido por paleta."""
from PIL import Image
import math, os

def rgb(h): return (int(h[0:2],16),int(h[2:4],16),int(h[4:6],16),255)
# o=contorno d=sombra m=base l=luz h=brilho
def pal(*c): return dict(zip('odmlh',map(rgb,c)))
MAT = {
 'wooden':   pal('2b1c0c','6b4a22','8f6a35','b08a4c','d2ae6b'),
 'stone':    pal('2a2a2a','5c5c5c','838383','a6a6a6','c6c6c6'),
 'iron':     pal('353535','8b8f93','bfc3c7','dfe2e4','ffffff'),
 'golden':   pal('5a3a00','c48a12','f0bd2e','fce067','fffbd0'),
 'diamond':  pal('0b3d3a','1f9e8f','3fd9c6','8ff5e6','e8fffb'),
 'netherite':pal('17141a','332e36','4a444d','6a626d','938a93'),
 'soul':     pal('0a1418','13303a','1d4a57','2fc7d6','b8fbff'),
}
COMUM = {
 'a':rgb('2a1b0c'),'b':rgb('6e4c25'),'c':rgb('9c7440'),          # cabo
 'k':rgb('141418'),'g':rgb('4b4b55'),'G':rgb('8a8a94'),'w':rgb('f4f4f4'),
 'r':rgb('9a1c0c'),'f':rgb('e8601c'),'y':rgb('ffc43a'),          # fogo/lava
 's':rgb('0e6f80'),'S':rgb('35d0e0'),'W':rgb('d5feff'),          # alma
 'v':rgb('bfe4ee'),'e':rgb('7a0f0f'),'E':rgb('e02a1f'),
}

def draw(art, palette=None, size=None):
    rows=[r for r in art.strip('\n').split('\n')]
    w=len(rows[0]); h=len(rows)
    assert all(len(r)==w for r in rows), [ (i,len(r)) for i,r in enumerate(rows)]
    if size: assert (w,h)==size,(w,h)
    p=dict(COMUM); p.update(palette or {})
    im=Image.new('RGBA',(w,h))
    for y,r in enumerate(rows):
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x,y),p[ch])
    return im

# ---------------- carcaças ----------------
DRILL = """
..............oo
............oohl
..........oohhmo
.........ohhlmo.
........oddlmdo.
.......ohlldmo..
....ooohlddmo...
...ohlmoomldo...
..ohlmmmooooo...
..olmmmmmdo.....
..odmmmmmdo.....
...odmmmddo.....
...aoodddoo.....
..abca.ooo......
.abca...........
.aaa............
"""
HAMMER = """
.......oo.......
......ohho......
.....ohlmmo.....
....ohlmmmmo....
...ohlmmmmmmo...
...oddmmmmmmmo..
....oddmmmmmmmo.
.....oddmmmmmmho
......obcdmmmlmo
.....abcaodmmmdo
....abca..oddmdo
...abca....oddo.
..abca......oo..
.abca...........
abca............
.aa.............
"""
CLAWS = """
..............ho
.............hlo
.....ho.....hlmo
....hlo....hlmo.
....hmo...hlmo..
...hlmo..hlmo.ho
...hmo..hlmoohlo
..ohmo.ohmoohlmo
..ohmoohmoohlmo.
.oddooooooohmo..
.odllllddooooo..
.odmmmmmdddo....
..oddmmdddo.....
.abcoddddo......
abca.oooo.......
.aa.............
"""
HELMET = """
................
................
.....oooooo.....
...oohhhlllo o..
..ohhllllmmmdo..
..ohlmmmmmmmdo..
..olmmmmmmmmdo..
..olmoooooomdo..
..olmo....omdo..
..olmo....omdo..
..oddo....oddo..
..oooo....oooo..
................
................
................
................
""".replace('lo o..','loo...')
CHEST = """
................
..oooo....oooo..
.ohhlmo..ohllmo.
.ohlmmmoolmmmdo.
.olmmmmmmmmmmdo.
.ooomlllllmmooo.
...olmmmmmmdo...
...olmmmmmmdo...
...olmmmmmmdo...
...olmmmmmmdo...
...odmmmmmddo...
...oddddddddo...
....oooooooo....
................
................
................
"""
LEGS = """
................
...oooooooooo...
...ohhhllmmdo...
...ohddddddlo...
...olmmmmmmdo...
...olmmoommdo...
...olmdo.odmo...
...olmdo.odmo...
...olmdo.olmo...
...olmdo.olmo...
...olmdo.olmo...
...odddo.oddo...
...ooooo.oooo...
................
................
................
"""
BOOTS = """
................
................
................
................
................
..ooooo..ooooo..
..ohhmo..ohlmo..
..olmdo..olmdo..
..olmdo..olmdo..
.oolmdo..olmdoo.
ohllmdo..ohlmmdo
olmmmdo..olmmmdo
odddddo..oddddoo
ooooooo..oooooo.
................
................
"""
CHASSI={'drill':DRILL,'hammer':HAMMER,'claws':CLAWS,'helmet':HELMET,'chestplate':CHEST,'leggings':LEGS,'boots':BOOTS}

def soul_anim(img, mat_pal, frames=8):
    """faz o brilho ciano 'respirar' com uma onda diagonal"""
    out=Image.new('RGBA',(16,16*frames))
    edge={mat_pal[k] for k in 'dm'}
    for f in range(frames):
        fr=img.copy()
        for y in range(16):
            for x in range(16):
                c=img.getpixel((x,y))
                if c in edge or c==mat_pal['l']:
                    t=((x-y)/6.0+f/frames*2)%2
                    if t<0.35: fr.putpixel((x,y),rgb('35d0e0') if c==mat_pal['l'] else rgb('1f7f8f'))
        out.paste(fr,(0,16*f))
    return out

# ---------------- motores (item) ----------------
CRANK = """
................
..........oooo..
.........ohlldo.
.........olmmdo.
..........omdo..
.........odmo...
....oooooodmo...
...ohhlllldmoo..
..ohlmmddmmmmdo.
..olmmdwwdmmmdo.
..olmmdwkdmmmdo.
..olmmmddmmmddo.
..odmmmmmmmmddo.
...odddddddddo..
....ooooooooo...
................
"""
COAL = """
................
..........ooo...
..........ogo...
..oooooooooGoo..
.ohhhhhhhllGllo.
.ohlllllllmmmdo.
.olmkkkkkkkmddo.
.olmkfkfkfkmomo.
.olmkyfyfykmddo.
.olmkyyfyykmomo.
.olmkkkkkkkmddo.
.olmmmmmmmmmddo.
.oddddddddddddo.
..oggo....oggo..
..oooo....oooo..
................
"""
LAVA = """
................
....oooooooo....
...ohhhhllllo...
..oddddddddddo..
..ohlvvvvvvldo..
..olvffyyffvdo..
..olvfyyfffvdo..
..olvffffrfvdo..
..olvfrffyfvdo..
..olvrrffffvdo..
..ohlvvvvvvldo..
..ohhhhhlllmdo..
..oddddddddddo..
...omo....omo...
...ooo....ooo...
................
"""
SOUL = """
.......oo.......
....oooSSooo....
...ohhoWSohho...
..ohlooSSoolmo..
..oloksSSskomo..
..olkssSWSskmo..
..oksSSWWSsSko..
..oksSWWWWSsko..
..oksSWkWkSsko..
..olksSWWSskmo..
..ololksskkomo..
..odllooooommo..
..oddddddddddo..
...odo....odo...
...ooo....ooo...
................
"""
def flicker(img, frames, mapping):
    """animação de chama: troca cores em faixas que sobem"""
    out=Image.new('RGBA',(16,16*frames))
    cols=[COMUM[c] for c in mapping]
    for f in range(frames):
        fr=img.copy()
        for y in range(16):
            for x in range(16):
                c=img.getpixel((x,y))
                if c in cols:
                    i=cols.index(c)
                    n=math.sin((y+f*16/frames)*math.pi/4+x*1.7)
                    j=max(0,min(len(cols)-1,i+(1 if n>0.55 else -1 if n<-0.7 else 0)))
                    fr.putpixel((x,y),cols[j])
        out.paste(fr,(0,16*f))
    return out

MOTORES={ # id: (arte, paleta, chave)
 'wooden_crank':(CRANK,MAT['wooden'],'wooden_crank'),
 'stone_crank':(CRANK,MAT['stone'],'stone_crank'),
 'iron_motor':(COAL,MAT['iron'],'iron'),
 'golden_motor':(COAL,MAT['golden'],'golden'),
 'diamond_motor':(LAVA,MAT['diamond'],'diamond'),
 'netherite_motor':(LAVA,MAT['netherite'],'netherite'),
 'soul_motor':(SOUL,MAT['soul'],'soul'),
}
# versão miniatura, montada em cima da ferramenta
BADGE_CRANK="""
....oo.
...ohlo
.oooodo
ohlmmo.
olwkmo.
omkdmo.
.oooo..
"""
BADGE_COAL="""
....ogo
oooooGo
ohllldo
olkkkdo
olfyfdo
odddddo
ooooooo
"""
BADGE_LAVA="""
.ooooo.
ohhllmo
ovffyvo
ovfyfvo
ovrffvo
oddmmdo
.ooooo.
"""
BADGE_SOUL="""
.ooooo.
ohsSsmo
osSWSso
oSWWWSo
osSWSso
odsSsdo
.ooooo.
"""
BADGES={CRANK:BADGE_CRANK,COAL:BADGE_COAL,LAVA:BADGE_LAVA,SOUL:BADGE_SOUL}
# armadura usa um núcleo 4x4, para não esconder a peça
MINI="""
oooo
ohlo
olmo
oooo
"""
NUCLEO={'wooden_crank':MAT['wooden'],'stone_crank':MAT['stone'],'iron_motor':MAT['iron'],
  'golden_motor':MAT['golden'],'diamond_motor':MAT['diamond'],
  'netherite_motor':pal('17141a','6a2a10','e8601c','ffc43a','fff0b0'),
  'soul_motor':pal('0a1418','0e6f80','35d0e0','d5feff','ffffff')}
ARMADURA={'helmet','chestplate','leggings','boots'}
def monta_motor(tipo,motor):
    art,p,_=MOTORES[motor]
    if tipo in ARMADURA: return draw(MINI,NUCLEO[motor]),POS_MOTOR[tipo]
    return draw(BADGES[art],p),POS_MOTOR[tipo]
POS_MOTOR={'drill':(2,7),'hammer':(6,2),'claws':(2,8),'helmet':(6,2),'chestplate':(6,7),'leggings':(6,2),'boots':(6,6)}
POS_CAMARA={'drill':(9,10),'hammer':(12,10),'claws':(10,11),'helmet':(12,11),'chestplate':(12,11),'leggings':(12,11),'boots':(12,0)}

# ---------------- câmaras ----------------
CHAMBER = """
................
.....oooooo.....
.....ohlmdo.....
....oooooooo....
...ohhhlllldo...
...oooooooooo...
...ovwvvvvvvo...
...ovwxxxxxvo...
...ovxxxxxxvo...
...ovxxxxxxvo...
...ovxxxxxxvo...
...oooooooooo...
...ohlmmmmmdo...
...oddddddddo...
....oooooooo....
................
"""
CAMARAS=['stone','iron','diamond','netherite']
def camara(tier):
    i=CAMARAS.index(tier)
    liq=[rgb('7a5cc4'),rgb('9a6fe0'),rgb('b98cff'),rgb('d9b8ff')][i]
    p=dict(MAT[tier]); p['x']=liq
    im=draw(CHAMBER,p,(16,16))
    for n in range(i+1):   # 1 a 4 marcas = tier
        im.putpixel((5+n*2 if i<3 else 4+n*2+ (1 if n>1 else 0),12),rgb('ffffff'))
    return im
def camara_badge(tier):
    i=CAMARAS.index(tier)
    p=dict(MAT[tier]); p['x']=rgb('c79bff')
    return draw("""
oooo
ohlo
oxxo
oxxo
odmo
""".replace('oooo\n','oooo\n',1),p)

# ---------------- upgrades ----------------
PLACA = """
................
..oooooooooooo..
.ohhlllllllllmo.
.ohgmmmmmmmmgdo.
.olmkkkkkkkkmdo.
.olmkkkkkkkkmdo.
.olmkkkkkkkkmdo.
.olmkkkkkkkkmdo.
.olmkkkkkkkkmdo.
.olmkkkkkkkkmdo.
.olmkkkkkkkkmdo.
.olmkkkkkkkkmdo.
.ohgmmmmmmmmgdo.
.omddddddddddoo.
..oooooooooooo..
................
"""
BASE_VIDRO = """
vvvvvvvv
vwwvvvvv
vwvvvvvv
vvvvvvvv
vvvvvvvv
vvvvvvwv
vvvvvwwv
vvvvvvvv
"""
ICO_SPEED = """
........
.hl.hl..
..hm.hm.
...hm.hm
...md.md
..md.md.
.md.md..
........
"""
ICO_FORTUNE = """
..hhm...
..hlm...
...md...
hh.d.hh.
hlmdhlm.
.mm.dmm.
....d...
....dd..
"""
ICO_MULTI = """
........
....hhh.
......l.
l.l.hhh.
.m..m...
l.l.hhh.
........
........
"""
def upgrade(icone, mat_frame, cores):
    im=draw(PLACA,MAT[mat_frame],(16,16))
    if icone is None:
        im.alpha_composite(draw(BASE_VIDRO),(4,4))
    else:
        im.alpha_composite(draw(icone,cores),(4,4))
    return im
STAR=pal('6b6b8a','b9b9d8','e8e8ff','ffffff','ffffff')
LAPIS=pal('0a1c55','1b3f9c','2f66d6','5f93f0','b9d0ff')
RABBIT=pal('5a3b2a','a9775a','d3a785','ecd0b2','fff3e6')
def upgrades():
    U={'upgrade_base':upgrade(None,'iron',None)}
    for k,m,c in [('speed_iron','iron',MAT['iron']),('speed_gold','golden',MAT['golden']),
                  ('speed_netherite','netherite',pal('000000','6a4a5a','a98a9a','d9c0cc','ffffff')),
                  ('speed_nether_star','iron',STAR),('speed_stone','stone',MAT['stone'])]:
        U[k]=upgrade(ICO_SPEED,m,c)
    U['fortune_lapis']=upgrade(ICO_FORTUNE,'iron',LAPIS)
    U['fortune_rabbit']=upgrade(ICO_FORTUNE,'golden',RABBIT)
    U['multiply_iron']=upgrade(ICO_MULTI,'iron',MAT['iron'])
    soulc=pal('0a1418','1f8a9a','35d0e0','8ff0f8','ffffff')
    for k,ico in [('speed_soul',ICO_SPEED),('fortune_soul',ICO_FORTUNE)]:
        base=upgrade(ico,'soul',soulc)
        U[k]=soul_anim(base,MAT['soul'])
    return U

# ---------------- materiais avulsos ----------------
ROPE = """
................
......oooo......
....oohhlloo....
...ohlmoomllo...
..ohmoo..oomlo..
..olmo.....olmo.
..ohlmo...ohlmo.
..olohlmoohlomo.
..omlohlmmlomdo.
...omlomddomdo..
....oddooooddo..
.....ooomdooo...
.........omlo...
..........omlo..
...........oddo.
............oo..
"""
GEAR = """
................
......oooo......
..oo..ohlo..oo..
.ohlooohlooohlo.
.olllhhhllllmdo.
..oolmmmmmmdoo..
...ohmdoodmmo...
.ooohmo..ommooo.
.ohhlmo..ommmdo.
.oodmmdoodmmdoo.
...odmmmmmmdo...
..oolmmmmmmdoo..
.ohmdddmddddmdo.
.odoooodmooooddo
..oo..oddo..oo..
......oooo......
"""
MEMORY = """
................
...o.o.o.o.o....
..oGoGoGoGoGo...
.ohhhhhhhhhllo..
oGhkkkkkkkklmGo.
.ohkSskgGkklmo..
oGhkWSkGgkklmGo.
.ohkkssssskklo..
oGhkkkkkksklmGo.
.ohkEekkkSSlmo..
oGhkeekkkSWlmGo.
.olllllllllmdo..
..ommmmmmmmdo...
...oGoGoGoGo....
...o.o.o.o......
................
"""
def avulsos():
    return {
      'rope':draw(ROPE,pal('3b2a14','8a6b3c','b8965c','d9bb80','f0dcae'),(16,16)),
      'diamond_gear':draw(GEAR,MAT['diamond'],(16,16)),
      'memory_accessor':draw(MEMORY,MAT['iron'],(16,16)),
    }

# ---------------- ícones de alma (HUD, 9x9) ----------------
SOULICON = """
....o....
...oSo...
...oSSo..
..oSWSSo.
.oSWWWSSo
.oSkWkSSo
.oSWWWSso
..ossSso.
...ooooo.
"""
def hud():
    full=draw(SOULICON,{'o':rgb('062a31')},(9,9))
    vazio=full.copy()
    for y in range(9):
        for x in range(9):
            if vazio.getpixel((x,y))[3] and vazio.getpixel((x,y))!=rgb('062a31'):
                vazio.putpixel((x,y),rgb('26353a'))
    out={'soul_empty':vazio,'soul_full':full}
    for nome,q in [('soul_quarter',1),('soul_half',2),('soul_three_quarters',3)]:
        corte=9-[0,3,5,7][q]-1
        im=vazio.copy()
        im.paste(full.crop((0,corte,9,9)),(0,corte))
        out[nome]=im
    return out
