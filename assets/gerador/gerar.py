#!/usr/bin/env python3
"""Gera os assets do mod para todas as versões.  Uso: python3 gerar.py [modid]"""
import json, os, sys, shutil
from arte import *
from blocos import *

NS = sys.argv[1] if len(sys.argv)>1 else 'soultech'
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)),'..')
VERSOES = {'1.20.1':{'pack_format':15},'1.21.1':{'pack_format':34},
           '26.1':{'min_format':84,'max_format':84},'26.3':{'min_format':[97,1],'max_format':[97,1]}}

FERRAMENTAS={'drill':['wooden','stone','iron','golden','diamond','netherite','soul'],
             'hammer':['iron','golden','diamond','netherite','soul'],
             'claws':['iron','golden','diamond','netherite','soul']}
for a in ('helmet','chestplate','leggings','boots'): FERRAMENTAS[a]=['iron','golden','diamond','netherite','soul']
MOTOR_IDS=list(MOTORES)
BLOCOS=[f'{t}_soul_workbench' for t in TIERS]+['soul_extractor']

# ---------- nomes ----------
MAT_EN={'wooden':'Wooden','stone':'Stone','iron':'Iron','golden':'Golden','diamond':'Diamond','netherite':'Netherite','soul':'Soul'}
MAT_PT={'wooden':'de Madeira','stone':'de Pedra','iron':'de Ferro','golden':'de Ouro','diamond':'de Diamante','netherite':'de Netherite','soul':'de Alma'}
TIPO={'drill':('Drill','Broca'),'hammer':('Heavy Hammer','Martelo Pesado'),'claws':('Claws','Garras'),
      'helmet':('Helmet','Capacete'),'chestplate':('Chestplate','Peitoral'),'leggings':('Leggings','Calças'),'boots':('Boots','Botas')}
def nomes():
    en,pt={},{}
    def n(k,a,b): en[k]=a; pt[k]=b
    for tipo,mats in FERRAMENTAS.items():
        e,p=TIPO[tipo]
        for m in mats:
            motorizado='Motorizado' if tipo in('hammer','helmet','chestplate') else 'Motorizadas' if tipo in('claws','leggings','boots') else 'Motorizada'
            n(f'item.{NS}.{m}_{tipo}',f'{MAT_EN[m]} Powered {e}',f'{p} {motorizado} {MAT_PT[m]}')
            n(f'item.{NS}.{m}_{tipo}_frame',f'{MAT_EN[m]} {e} Frame',f'Carcaça de {p} {MAT_PT[m]}')
    for k,a,b in [('wooden_crank','Wooden Crank','Manivela de Madeira'),('stone_crank','Stone Crank','Manivela de Pedra'),
      ('iron_motor','Iron Motor','Motor de Ferro'),('golden_motor','Golden Motor','Motor de Ouro'),
      ('diamond_motor','Diamond Motor','Motor de Diamante'),('netherite_motor','Netherite Motor','Motor de Netherite'),
      ('soul_motor','Soul Motor','Motor de Alma'),
      ('stone_chamber','Stone Chamber','Câmara de Pedra'),('iron_chamber','Iron Chamber','Câmara de Ferro'),
      ('diamond_chamber','Diamond Chamber','Câmara de Diamante'),('netherite_chamber','Netherite Chamber','Câmara de Netherite'),
      ('upgrade_base','Upgrade Base','Base de Upgrade'),('speed_iron','Iron Speed Upgrade','Upgrade de Velocidade de Ferro'),
      ('speed_gold','Gold Speed Upgrade','Upgrade de Velocidade de Ouro'),('speed_netherite','Netherite Speed Upgrade','Upgrade de Velocidade de Netherite'),
      ('speed_nether_star','Nether Star Speed Upgrade','Upgrade de Velocidade da Estrela do Nether'),
      ('speed_stone','Stone Speed Limiter','Upgrade de Velocidade de Pedra'),('speed_soul','Soul Speed Upgrade','Upgrade de Velocidade de Alma'),
      ('fortune_lapis','Lapis Fortune Upgrade','Upgrade de Fortuna de Lápis-lazúli'),('fortune_rabbit','Rabbit Fortune Upgrade','Upgrade de Fortuna de Coelho'),
      ('fortune_soul','Soul Fortune Upgrade','Upgrade de Fortuna de Alma'),('multiply_iron','Iron Multiply Upgrade','Upgrade de Multiplicação de Ferro'),
      ('rope','Rope','Corda'),('diamond_gear','Diamond Gear','Engrenagem de Diamante'),('memory_accessor','Memory Accessor','Acessor de Memória')]:
        n(f'item.{NS}.{k}',a,b)
    for t in TIERS: n(f'block.{NS}.{t}_soul_workbench',f'{MAT_EN[t]} Soul Workbench',f'Bancada de Alma {MAT_PT[t]}')
    n(f'block.{NS}.soul_extractor','Soul Extractor','Extrator de Alma')
    n(f'itemGroup.{NS}','Soul Tech','Soul Tech')
    return en,pt

# ---------- escrita ----------
def jw(path,obj):
    os.makedirs(os.path.dirname(path),exist_ok=True)
    with open(path,'w',encoding='utf-8') as f: json.dump(obj,f,indent=2,ensure_ascii=False); f.write('\n')
def png(path,im,anim=None):
    os.makedirs(os.path.dirname(path),exist_ok=True); im.save(path)
    if im.height>im.width and im.height%im.width==0 and im.width==16:
        jw(path+'.mcmeta',{'animation':{'frametime':anim or 3}})

def modelo(parent,*layers):
    return {'parent':f'minecraft:item/{parent}','textures':{f'layer{i}':t for i,t in enumerate(layers)}}

def itens_simples():
    d={}
    for k,(a,p,_) in MOTORES.items():
        im=draw(a,p,(16,16))
        if a is COAL or a is LAVA: im=flicker(im,8,'rfy')
        elif a is SOUL: im=flicker(im,8,'sSW')
        d[k]=im
    for t in CAMARAS: d[f'{t}_chamber']=camara(t)
    d.update(upgrades()); d.update(avulsos())
    return d

def comum(a):
    """arquivos iguais em todas as versões"""
    tex=f'{a}/textures/item'; mod=f'{a}/models/item'
    for k,im in itens_simples().items():
        png(f'{tex}/{k}.png',im); jw(f'{mod}/{k}.json',modelo('generated',f'{NS}:item/{k}'))
    for tipo,mats in FERRAMENTAS.items():
        for m in mats:
            im=draw(CHASSI[tipo],MAT[m],(16,16))
            if m=='soul': im=soul_anim(im,MAT[m])
            png(f'{tex}/{m}_{tipo}_frame.png',im)
        for mt in MOTOR_IDS:
            badge,pos=monta_motor(tipo,mt); c=Image.new('RGBA',(16,16)); c.alpha_composite(badge,pos)
            png(f'{tex}/overlay/{tipo}/{mt}.png',c)
        for t in CAMARAS:
            c=Image.new('RGBA',(16,16)); c.alpha_composite(camara_badge(t),POS_CAMARA[tipo])
            png(f'{tex}/overlay/{tipo}/{t}_chamber.png',c)
    # blocos
    bt=f'{a}/textures/block'
    for t in TIERS:
        for face,im in workbench(t).items(): png(f'{bt}/{t}_soul_workbench_{face}.png',im)
        r=lambda f:f'{NS}:block/{t}_soul_workbench_{f}'
        jw(f'{a}/models/block/{t}_soul_workbench.json',{'parent':'minecraft:block/cube','textures':{
            'particle':r('front'),'up':r('top'),'down':r('bottom'),'north':r('front'),'south':r('front'),'east':r('side'),'west':r('side')}})
    for k,im in extractor().items(): png(f'{bt}/soul_extractor_{k}.png',im,2)
    def el(f,t,tex_,up=None,cull=False):
        x0,y0,z0=f; x1,y1,z1=t
        uv={'down':[x0,z0,x1,z1],'up':[x0,z0,x1,z1],'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],
            'west':[z0,16-y1,z1,16-y0],'east':[16-z1,16-y1,16-z0,16-y0]}
        faces={n:{'uv':u,'texture':'#'+(up if (n=='up' and up) else tex_)} for n,u in uv.items()}
        if y0==0: faces['down']['cullface']='down'
        return {'from':f,'to':t,'faces':faces}
    els=[el([0,0,0],[16,8,16],'base',up='top')]
    for x in (1,13):
        for z in (1,13): els.append(el([x,8,z],[x+2,13,z+2],'pillar'))
    els.append(el([5,9,5],[11,15,11],'core'))
    jw(f'{a}/models/block/soul_extractor.json',{'parent':'minecraft:block/block','textures':{
        'particle':f'{NS}:block/soul_extractor_base',**{k:f'{NS}:block/soul_extractor_{k}' for k in ('base','top','pillar','core')}},'elements':els})
    for b in BLOCOS:
        jw(f'{a}/blockstates/{b}.json',{'variants':{'':{'model':f'{NS}:block/{b}'}}})
        jw(f'{mod}/{b}.json',{'parent':f'{NS}:block/{b}'})
    en,pt=nomes(); jw(f'{a}/lang/en_us.json',en); jw(f'{a}/lang/pt_br.json',pt)

def ids_item():
    ids=list(itens_simples())
    for tipo,mats in FERRAMENTAS.items():
        for m in mats: ids+= [f'{m}_{tipo}',f'{m}_{tipo}_frame']
    return ids+BLOCOS

def ferramentas(a,novo):
    mod=f'{a}/models/item'
    mk=lambda mt: MOTORES[mt][2]
    for tipo,mats in FERRAMENTAS.items():
        pai='generated' if tipo in ARMADURA else 'handheld'
        for m in mats:
            nome=f'{m}_{tipo}'; base=f'{NS}:item/{nome}_frame'
            jw(f'{mod}/{nome}_frame.json',modelo(pai,base))
            def combo(mt,ct):
                layers=[base]; suf=[]
                if mt: layers.append(f'{NS}:item/overlay/{tipo}/{mt}'); suf.append(mk(mt))
                if ct: layers.append(f'{NS}:item/overlay/{tipo}/{ct}_chamber'); suf.append(ct+'_chamber')
                ref=f'{NS}:item/tool/{nome}/'+('_with_'.join(suf))
                jw(f'{mod}/tool/{nome}/'+('_with_'.join(suf))+'.json',modelo(pai,*layers))
                return ref
            cache={(mt,ct):combo(mt,ct) for mt in [None]+MOTOR_IDS for ct in [None]+CAMARAS if mt or ct}
            cache[(None,None)]=base
            if novo:
                def sel(idx,casos,fallback):
                    return {'type':'minecraft:select','property':'minecraft:custom_model_data','index':idx,
                            'cases':casos,'fallback':fallback}
                leaf=lambda r:{'type':'minecraft:model','model':r}
                def por_camara(mt):
                    return sel(1,[{'when':ct,'model':leaf(cache[(mt,ct)])} for ct in CAMARAS],leaf(cache[(mt,None)]))
                jw(f'{a}/items/{nome}.json',{'model':sel(0,[{'when':mk(mt),'model':por_camara(mt)} for mt in MOTOR_IDS],por_camara(None))})
                jw(f'{mod}/{nome}.json',modelo(pai,base))
            else:
                ov=[]
                for i,mt in enumerate([None]+MOTOR_IDS):
                    for j,ct in enumerate([None]+CAMARAS):
                        if i or j: ov.append({'predicate':{f'{NS}:motor':i/10,f'{NS}:chamber':j/10},'model':cache[(mt,ct)]})
                jw(f'{mod}/{nome}.json',{**modelo(pai,base),'overrides':ov})

MATS_ARMADURA=['iron','golden','diamond','netherite','soul']
def armaduras(a,novo):
    for m in MATS_ARMADURA:
        if novo:
            base=f'{a}/textures/entity/equipment'
            png(f'{base}/humanoid/{m}.png',armadura_1(m))
            png(f'{base}/humanoid_leggings/{m}.png',armadura_2(m))
            png(f'{base}/humanoid_baby/{m}.png',armadura_bebe(m))
            jw(f'{a}/equipment/{m}.json',{'layers':{k:[{'texture':f'{NS}:{m}'}] for k in ('humanoid','humanoid_leggings','humanoid_baby')}})
        else:
            png(f'{a}/textures/models/armor/{m}_layer_1.png',armadura_1(m))
            png(f'{a}/textures/models/armor/{m}_layer_2.png',armadura_2(m))

def gui(a,versao):
    icons=hud()
    if versao=='1.20.1':   # sem sistema de sprites: uma folha 45x9 dentro de 256x256
        sheet=Image.new('RGBA',(256,256))
        for i,k in enumerate(['soul_empty','soul_quarter','soul_half','soul_three_quarters','soul_full']):
            sheet.paste(icons[k],(i*9,0))
        png(f'{a}/textures/gui/soul_icons.png',sheet)
    else:
        for k,im in icons.items(): png(f'{a}/textures/gui/sprites/hud/{k}.png',im)

for _v in VERSOES: shutil.rmtree(f'{OUT}/{_v}',ignore_errors=True)
for v,fmt in VERSOES.items():
    root=f'{OUT}/{v}'; a=f'{root}/assets/{NS}'; novo=v.startswith('26')
    comum(a); ferramentas(a,novo); armaduras(a,novo); gui(a,v)
    if novo:   # 1.21.4+ exige uma definição em items/ para cada item
        for i in ids_item():
            if not os.path.exists(f'{a}/items/{i}.json'):
                jw(f'{a}/items/{i}.json',{'model':{'type':'minecraft:model','model':f'{NS}:item/{i}'}})
    jw(f'{root}/pack.mcmeta',{'pack':{'description':f'Soul Tech assets ({v})',**fmt}})
    icon=draw(CHASSI['drill'],MAT['soul']); b,p=monta_motor('drill','soul_motor'); icon.alpha_composite(b,p)
    bg=Image.new('RGBA',(16,16),(24,20,36,255)); bg.alpha_composite(icon); bg.resize((128,128),0).save(f'{root}/pack.png')
json.dump({'ns':NS,'items':ids_item(),'blocks':BLOCOS},open(f'{OUT}/ids.json','w'))
print('ok', len(ids_item()),'itens')
