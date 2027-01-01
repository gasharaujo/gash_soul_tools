# Gash's Soul Tools

Mod de ferramentas, armas e armaduras modulares criado por **Gasharaujo**. A versão 1.3.4 suporta Forge 1.20.1 e NeoForge 1.21.1, 26.1.2 e 26.3.

## Como usar

1. Faça uma Bancada de Almas de madeira. Agache e clique nela com a carcaça na mão principal e o motor na mão secundária para montar o equipamento.
2. Com o equipamento na mão principal, repita o gesto com uma câmara, um motor ou um upgrade na mão secundária. Com a mão secundária vazia, retire primeiro o último upgrade instalado e depois a câmara.
3. Para recarregar, agache e clique com o equipamento no ar. As manivelas giram sem combustível. Os motores de ferro e ouro usam carvão mineral ou vegetal do inventário. Os motores de diamante e netherite usam uma fonte de lava, um balde de lava ou 1.000 mB de lava de um tanque no inventário. O motor de alma tem usos ilimitados.
4. Nas bancadas de diamante ou netherite, converta carcaças e motores de netherite com 16 estrelas. Carcaças de armadura custam ¼ de alma e carcaças de armas ou ferramentas custam uma alma. O Motor Soul é universal e custa ¼ de alma e 16 estrelas, em qualquer ordem das mãos. Uma câmara de alma custa uma alma e 16 estrelas e admite upgrades ilimitados. Para converter um upgrade, use a versão de netherite, básica ou o tipo de dano e quatro estrelas na bancada. O custo é de ¼ de alma.
5. Agache e clique no Extrator de Almas com o equipamento montado ou a peça solta na mão principal e a outra vazia. O extrator devolve as almas e estrelas do Nether registradas, além da peça de base usada na conversão.

O jogador recebe uma alma ao iniciar. A primeira vitória contra o Dragão do End e contra o Wither rende uma alma por chefe. Cada tipo de chefe de mod identificado por tag rende ¼ de alma uma vez por jogador. Um pacote de dados pode acrescentar chefes à tag de entidade `#soultech:bosses`. A opção `startingSoulQuarters` configura o saldo inicial em quartos de alma. Uma peça de alma em ferramenta ou arma custa quatro quartos e uma peça de alma em armadura custa um quarto. Cada upgrade de alma custa um quarto. A câmara de alma custa quatro quartos. O equipamento com alma fica vinculado ao jogador que a investiu para fins de recarga, alteração e reembolso.

## Mesa de transmog

Cerque uma laje de pedra lisa com oito corantes. Você pode misturar cores e usar corantes de outros mods incluídos na tag de corantes. Clique com o botão direito segurando um equipamento montado para exibi-lo. As três faixas da mesa selecionam carcaça, motor e câmara. Mire na faixa e confira o nome da peça. O botão esquerdo reduz a aparência em um tier e o direito aumenta até o tier instalado. Agache e clique com o botão direito para recuperar o item.

## Controles de upgrades

Em Controles, atribua teclas a Soul Flight, Trash, área e profundidade do Hammer. O Hammer usa a broca na mão principal e alterna entre tamanhos de 3×3 até o máximo disponível. Hammer Soul também permite escolher quantas camadas minerar. A tecla de Soul Flight alterna entre voo criativo e elytra.

No inventário criativo, clique com o botão direito no equipamento carregando um upgrade para instalá-lo. Repita com o cursor vazio para retirar o último upgrade. Consulte no JEI os drops de Decapitação e os drops adicionais da variante Soul.

## Equipamento e integrações

O ID `soultech:assembled_equipment` é compartilhado pelos equipamentos montados. Cada pilha guarda a carcaça, o motor, a câmara, a carga e os upgrades. Equipamentos salvos com os IDs antigos são convertidos ao carregar o NBT. Encantamentos usam a família vanilla da carcaça, com picareta para a broca, espada para o martelo e as garras e a peça correspondente para armaduras.

JEI e EMI exibem as combinações da Bancada de Almas, as conversões Soul e os possíveis minérios de Boon of Stone. Em Minecraft 26.x, a integração EMI usa o EMI Port Forward. Jade, WTHIT, The One Probe e os Reading Glasses do Bibliomania exibem instruções da bancada e do extrator quando o mod correspondente está presente. A proteção contra radiação integra o Mekanism e Respiração usa os eventos de oxigênio do Ad Astra quando disponíveis.

## Guia no jogo

Com GuideME instalado, passe o mouse sobre uma peça ou bloco do mod e pressione **G**. O guia explica a progressão, as peças, os efeitos e as receitas básicas em português e inglês. Os tooltips das bancadas e do extrator também mostram as instruções de uso.

A bancada troca carcaça, motor ou câmara e devolve a peça anterior. Para mexer nos upgrades, use o clique direito no inventário como numa trouxa. Um segundo jogador pode agachar e clicar na pessoa para girar as manivelas da armadura que ela estiver vestindo.

## Receitas complementares

- A carcaça de armadura usa uma peça vanilla do mesmo material e uma base de upgrade. As carcaças de brocas usam picareta, machado, pá, enxada e espada do mesmo material.
- As receitas dos upgrades usam a base de upgrade ou o tier anterior no centro. Os níveis somados são 1, 2, 3, 4 e 5 nos tiers ferro, ouro, diamante, netherite e alma. Upgrades de tipo de dano e outros básicos são únicos por função e podem ser convertidos diretamente.
- No Memory Accessor, `D` é a engrenagem de diamante, `O` é o bloco de ouro e `S` é a estrela do Nether.
- Na 1.20.1 e na 1.21.1, a câmara de pedra tem uma receita alternativa com couro de coelho para mundos em que a trouxa está desabilitada.

## Addons

Pacotes de dados podem adicionar novos upgrades, tiers de upgrades, carcaças, motores e câmaras. Mods Java podem adicionar efeitos personalizados pela API `AddonRegistry`. Consulte [ADDONS.md](ADDONS.md) para os formatos de dados e receitas.

## Correções da versão 1.3.4

- Multiplicação faz um novo sorteio por nível nos blocos e nas criaturas. Decapitação ganha uma tentativa a cada sorteio, inclusive nas mortes do Book of Essence. Cada sorteio adicional do Wither inclui uma estrela do Nether se a morte gerar a estrela original.
- A broca aplica Fortuna aos cristais maduros do Budding Glowstone.
- O Farmer's Almanac do Bibliomania aceita brocas com energia para colher árvores. Cada colheita de árvore consome um uso da broca.

## Novidades da versão 1.2.1

- Motor Soul universal com custo fixo de ¼ de alma e 16 estrelas. Motores anteriormente convertidos preservam o pagamento registrado.

## Novidades da versão 1.2.0

- Dropless Protection para a broca, com velocidade de pedra e proteção contra quebra de blocos sem drops.
- Configurações de limites por upgrade e peça, vida máxima e esquiva (75% por padrão). Max Health acrescenta 2 pontos de vida por nível, e Health Multiplier acrescenta 5% por nível.
- HUD de vida acima de 40 pontos com modos vanilla, numérico (padrão) e percentual.
- Upgrades Soul compatíveis com motores e carcaças Soul. Ferramentas e armas com câmara Soul ejetam upgrades Soul existentes.
- Instalação do motor Soul na bancada de diamante e Fortuna em cristais do GeOre.

## Novidades da versão 1.1.0

- Armas energizadas podem operar o Book of Essence do Bibliomania, com consumo por criatura, upgrades de saque, tipos de dano e velocidade.
- A recarga por combustível aproveita os itens e tanques disponíveis até a capacidade do motor, preservando a cadência de processamento. A recarga FE utiliza a energia disponível até a capacidade restante.
- A animação das garras em terceira pessoa ganhou uma trajetória lateral com preparação, golpe e recuperação.

## Novidades da versão 1.0.1

- Energia FE: o upgrade com bloco de redstone converte energia de baterias do inventário em usos (100 FE por uso, ou 50 FE com Alma).
- Também é possível recarregar motores de lava com tanques de mochilas Sophisticated, inclusive mochilas equipadas.
- A tecla B abre a lista de chefes, com o progresso pessoal e chefes identificados pelas tags do jogo e dos mods instalados.
- A configuração `stackUpgrades` controla o acúmulo de upgrades de um mesmo tipo. O valor padrão é `true`.
- As bancadas restringem os tiers das peças e as carcaças restringem os tiers de upgrades. Upgrades Soul são uma exceção à restrição de tier da carcaça.
- Multiply faz uma nova rolagem dos drops por nível, incluindo os sorteios de decapitação. Multiply Soul também fornece Fortuna/Saque 255. Upgrades antigos de velocidade e fortuna são migrados para os equivalentes de ferro, ouro e netherite.

## Compilação

Cada pasta de versão tem seu próprio Gradle Wrapper. Execute `gradlew.bat build` dentro da pasta desejada. Use Python 3 e o JDK indicado abaixo. Os JARs são gravados em `build/libs` dentro de cada pasta.

| Pasta | Java |
| --- | --- |
| `forge-1.20.1` | 17 |
| `neoforge-1.21.1` | 21 |
| `neoforge-26.1.2` | 25 |
| `neoforge-26.3` | 25 |

Para executar o teste de servidor, passe `runServer -PselfTest=true -PtestDir=<diretório-de-teste>` ao Gradle. O teste valida receitas carregadas, montagem, custos e devoluções de alma, recarga, câmara, upgrades e itens adicionais. O teste de cliente para 26.3 usa `tools/client_probe/run.py` e uma cópia temporária de um perfil CurseForge.
