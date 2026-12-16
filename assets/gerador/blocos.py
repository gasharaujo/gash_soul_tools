"""Texturas de blocos e da armadura vestida."""
import random, os
from PIL import Image
from arte import *

def noise(w,h,cores,seed):
    r=random.Random(seed); im=Image.new('RGBA',(w,h))
    for y in range(h):
        for x in range(w): im.putpixel((x,y),r.choice(cores))
    return im
def rect(im,x0,y0,x1,y1,c):
    for y in range(y0,y1+1):
        for x in range(x0,x1+1): im.putpixel((x,y),c)
def bevel(im,x0,y0,x1,y1,luz,sombra):
    for x in range(x0,x1+1): im.putpixel((x,y0),luz); im.putpixel((x,y1),sombra)
    for y in range(y0,y1+1): im.putpixel((x0,y),luz); im.putpixel((x1,y),sombra)

TIERS=['wooden','stone','iron','diamond','netherite']
def fundo(t,seed):
    p=MAT[t]
    if t=='wooden':
        im=noise(16,16,[p['m'],p['m'],p['d']],seed)
        for y in (3,7,11,15): rect(im,0,y,15,y,p['o'])
        return im
    pesos={'stone':'mmmdl','iron':'mmmlh','diamond':'mmmld','netherite':'mmmdl'}[t]
    im=noise(16,16,[p[k] for k in pesos],seed)
    bevel(im,0,0,15,15,p['l'],p['o'])
    return im

def workbench(t):
    p=MAT[t]
    madeira=MAT['wooden']
    acento=p['h'] if t!='wooden' else madeira['h']
    # topo: tampo com círculo de alma
    top=fundo(t,1)
    bevel(top,1,1,14,14,p['o'],acento)
    rect(top,3,3,12,12,rgb('16242a'))
    runa=["..ssss....",".s.SS.s...","s.S..S.s..","sS.WW.Ss..","sS.WW.Ss..","s.S..S.s..",".s.SS.s...","..ssss...."]
    for j,l in enumerate(runa):
        for i,ch in enumerate(l[:8]):
            if ch!='.': top.putpixel((4+i,4+j),COMUM[ch])
    for x,y in [(2,2),(13,2),(2,13),(13,13)]: top.putpixel((x,y),acento)
    # lado: pernas, tampo grosso e ferramentas penduradas
    def lado(seed):
        im=fundo(t,seed)
        rect(im,0,0,15,3,p['m']); bevel(im,0,0,15,3,p['h'],p['o'])
        rect(im,3,6,12,13,rgb('1a1210')); bevel(im,3,6,12,13,p['o'],p['l'])
        return im
    side=lado(2)
    # serrote e martelo
    for x,y,c in [(5,8,'G'),(5,9,'G'),(5,10,'G'),(6,8,'G'),(6,9,'G'),(5,11,'b'),(5,12,'b'),
                  (9,8,'G'),(10,8,'G'),(11,8,'g'),(10,9,'b'),(10,10,'b'),(10,11,'b'),(10,12,'b')]:
        side.putpixel((x,y),COMUM[c])
    front=lado(3)  # barril com alma
    rect(front,5,7,10,13,madeira['m'])
    for x in (6,8): rect(front,x,7,x,13,madeira['d'])
    for y in (8,12): rect(front,5,y,10,y,rgb('6d6d75'))
    rect(front,7,9,8,11,rgb('0e6f80')); front.putpixel((7,10),COMUM['S']); front.putpixel((8,9),COMUM['W'])
    bottom=fundo(t,4)
    return {'top':top,'side':side,'front':front,'bottom':bottom}

def extractor():
    ob=[rgb(c) for c in ('140f20','1d1630','1d1630','2b2145')]
    base=noise(16,16,ob,7); bevel(base,0,0,15,15,rgb('3d3060'),rgb('0a0710'))
    for x in range(2,14,3): base.putpixel((x,12),COMUM['S']); base.putpixel((x,13),COMUM['s'])
    top=noise(16,16,ob,8); bevel(top,0,0,15,15,rgb('c9a227'),rgb('7a5f10'))
    bevel(top,3,3,12,12,rgb('0e6f80'),rgb('0e6f80'))
    bevel(top,5,5,10,10,COMUM['S'],COMUM['s'])
    for x,y in [(1,1),(14,1),(1,14),(14,14)]: top.putpixel((x,y),COMUM['W'])
    pilar=noise(16,16,[MAT['golden'][k] for k in 'mmld'],9)
    core=Image.new('RGBA',(16,16*8))
    for f in range(8):
        for y in range(16):
            for x in range(16):
                v=math.sin(math.hypot(x-7.5,y-7.5)*1.2 - f*math.pi/4)+math.sin((x+y)*0.6+f*math.pi/4)
                c=COMUM['W'] if v>1.2 else COMUM['S'] if v>0.2 else rgb('1f9aac') if v>-0.8 else COMUM['s']
                core.putpixel((x,f*16+y),c)
    return {'base':base,'top':top,'pillar':pilar,'core':core}

# ---------------- armadura vestida ----------------
def placa(im,x,y,w,h,p,rebite=True):
    rect(im,x,y,x+w-1,y+h-1,p['m'])
    if w>2 and h>2:
        bevel(im,x,y,x+w-1,y+h-1,p['l'],p['d'])
        im.putpixel((x,y),p['h'])
        if rebite and w>=6 and h>=4: im.putpixel((x+1,y+1),p['o']); im.putpixel((x+w-2,y+1),p['o'])
def limpa(im,x0,y0,x1,y1): rect(im,x0,y0,x1,y1,(0,0,0,0))
def soquete(im,x,y,mat):
    nucleo=COMUM['S'] if mat=='soul' else rgb('26262c')
    bevel(im,x,y,x+3,y+3,MAT[mat]['o'],MAT[mat]['h']); rect(im,x+1,y+1,x+2,y+2,nucleo)

def armadura_1(mat):
    p=MAT[mat]; im=Image.new('RGBA',(64,32))
    # capacete
    placa(im,8,0,8,8,p,False)
    for x in (0,16,24): placa(im,x,8,8,8,p)
    placa(im,8,8,8,8,p)
    limpa(im,10,12,13,15); limpa(im,9,13,14,15)
    limpa(im,2,14,5,15); limpa(im,18,14,21,15)
    # peitoral
    placa(im,20,16,8,4,p,False)
    placa(im,16,20,4,12,p,False); placa(im,28,20,4,12,p,False)
    placa(im,20,20,8,12,p); placa(im,32,20,8,12,p)
    limpa(im,22,20,25,21)
    soquete(im,22,23,mat); soquete(im,34,23,mat)
    # ombreiras
    placa(im,44,16,4,4,p,False)
    for x in (40,44,48,52): placa(im,x,20,4,6,p,False)
    # botas
    placa(im,8,16,4,4,p,False)
    for x in (0,4,8,12): placa(im,x,26,4,6,p,False); rect(im,x,31,x+3,31,p['o'])
    if mat=='soul':
        for x in range(20,28): im.putpixel((x,29),COMUM['S'])
        for x in range(8,16): im.putpixel((x,9),COMUM['S'])
    return im
def armadura_2(mat):
    p=MAT[mat]; im=Image.new('RGBA',(64,32))
    for x,w in [(16,4),(20,8),(28,4),(32,8)]: placa(im,x,27,w,5,p,False)
    im.putpixel((23,29),COMUM['S'] if mat=='soul' else p['h']); im.putpixel((24,29),p['o'])
    placa(im,4,16,4,4,p,False)
    for x in (0,4,8,12):
        placa(im,x,20,4,10,p,False); rect(im,x+1,25,x+2,25,p['o'])
        if mat=='soul': im.putpixel((x+1,23),COMUM['S'])
    return im
def armadura_bebe(mat):
    p=MAT[mat]; uv=open(os.path.join(os.path.dirname(__file__),'uv_bebe.txt')).read().split('\n')
    on=lambda x,y: 0<=x<64 and 0<=y<64 and uv[y][x]=='#'
    im=Image.new('RGBA',(64,64))
    for y in range(64):
        for x in range(64):
            if not on(x,y): continue
            c=p['m']
            if not on(x,y-1) or not on(x-1,y): c=p['l']
            if not on(x,y+1) or not on(x+1,y): c=p['d']
            if (x*3+y*5)%17==0: c=p['h']
            if mat=='soul' and (x+y)%11==0: c=COMUM['S']
            im.putpixel((x,y),c)
    return im
