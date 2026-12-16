# Soul Tech — assets

`soultech` é um nome provisório de mod id. Para trocar: `python3 gerador/gerar.py meu_modid` (precisa do Pillow).

## Como usar
Copie `assets/` da pasta da sua versão para `src/main/resources/`. O `pack.mcmeta` serve se quiser testar como resource pack
(sem o mod, os itens não existem no jogo; o teste real é dentro do mod).

| Pasta | pack format |
|---|---|
| 1.20.1 | 15 |
| 1.21.1 | 34 |
| 26.1 | 84 |
| 26.3 | 97.1 |

## IDs
- Motores: `wooden_crank`, `stone_crank`, `iron_motor`, `golden_motor`, `diamond_motor`, `netherite_motor`, `soul_motor`
- Câmaras: `stone_chamber`, `iron_chamber`, `diamond_chamber`, `netherite_chamber`
- Carcaças (peça): `<material>_<tipo>_frame` · Montadas: `<material>_<tipo>`
  - `drill`: wooden, stone, iron, golden, diamond, netherite, soul
  - `hammer`, `claws`, `helmet`, `chestplate`, `leggings`, `boots`: iron, golden, diamond, netherite, soul
- Upgrades: `upgrade_base`, `speed_{stone,iron,gold,netherite,nether_star,soul}`, `fortune_{lapis,rabbit,soul}`, `multiply_iron`
- Outros: `rope`, `diamond_gear`, `memory_accessor`
- Blocos: `{wooden,stone,iron,diamond,netherite}_soul_workbench`, `soul_extractor`

## O que o código do mod precisa fazer

### Mostrar motor e câmara no ícone da ferramenta
**26.1 / 26.3:** grave no item o componente `minecraft:custom_model_data` com `strings: [motor, camara]`.
- motor: `wooden_crank`, `stone_crank`, `iron`, `golden`, `diamond`, `netherite`, `soul`
- câmara: `stone`, `iron`, `diamond`, `netherite`
- use `""` na posição que estiver vazia

**1.20.1 / 1.21.1:** registre no cliente duas propriedades de item para cada ferramenta montada:
- `soultech:motor`: 0 sem motor; 0.1 a 0.7 na ordem da lista acima
- `soultech:chamber`: 0 sem câmara; 0.1 a 0.4 (pedra → netherite)

Calcule como `indice / 10f`. Sem esse registro, o ícone mostra só a carcaça.

### Armadura vestida
Nome do material: `iron`, `golden`, `diamond`, `netherite`, `soul`.
- 26.x: aponte o `equippable` para o asset `soultech:<material>` (há textura de bebê incluída).
- 1.21.1: `ArmorMaterial.Layer` com `soultech:<material>`.
- 1.20.1: o material deve se chamar `soultech:<material>` (Forge). No Fabric 1.20.1 pode ser preciso um `ArmorRenderer`.

### Blocos
- Blockstates sem propriedades (não há rotação).
- O `soul_extractor` não é um cubo cheio: use `noOcclusion()` e defina a hitbox.

### HUD de almas
Cinco estados (0, 1/4, 1/2, 3/4, 1), 9x9 cada.
- 1.21.1 e 26.x: sprites `soultech:hud/soul_{empty,quarter,half,three_quarters,full}`
- 1.20.1: `textures/gui/soul_icons.png`, em u = 0, 9, 18, 27, 36 (v = 0)

## Suposições que fiz (confira)
- Materiais das carcaças: deduzidos das receitas. Para armadura, que não tem receita no seu texto, usei ferro, ouro, diamante, netherite e alma.
- Não há câmara de alma, porque o texto não cita uma.
- `speed_stone` usa o visual de um upgrade comum em pedra.

## Não incluído
Sons, telas (GUI) das bancadas e do extrator, e data pack (receitas, loot, tags).
As receitas de multiply estão vazias no design, e a grade do `memory_accessor` não diz qual letra é o ouro e qual é a estrela.
