# Gash's Soul Tools

Mod de ferramentas, armas e armaduras modulares criado por **Gasharaujo**. A versão 1.0.0 suporta Forge 1.20.1 e NeoForge 1.21.1, 26.1.2 e 26.3.

## Como usar

1. Faça uma Bancada de Almas de madeira. Agache e clique nela com a carcaça na mão principal e o motor na mão secundária para montar o equipamento.
2. Com o equipamento na mão principal, repita o gesto com uma câmara, um motor ou um upgrade na mão secundária. Com a mão secundária vazia, retire primeiro o último upgrade instalado e depois a câmara.
3. Para recarregar, agache e clique com o equipamento no ar. As manivelas giram sem combustível. Os motores de ferro e ouro usam carvão mineral ou vegetal do inventário. Aponte os motores de diamante e netherite para um bloco-fonte de lava ao alcance. O motor de alma tem usos ilimitados.
4. Nas bancadas de diamante ou netherite, converta carcaças e motores de netherite com 16 estrelas na mão secundária. Converta upgrades de velocidade de estrela e fortuna de coelho deixando a mão secundária vazia.
5. Agache e clique no Extrator de Almas com o equipamento na mão principal e a outra vazia. O extrator desmonta o equipamento, devolve as peças e credita as almas consumidas.

O jogador recebe uma alma ao iniciar. A opção `startingSoulQuarters` configura o saldo inicial em quartos de alma. Uma peça de alma em ferramenta ou arma custa quatro quartos e uma peça de alma em armadura custa um quarto. Cada upgrade de alma custa quatro quartos. O equipamento com alma fica vinculado ao jogador que a investiu para fins de recarga, alteração e reembolso.

## Receitas complementares

- A carcaça de armadura usa uma peça vanilla do mesmo material e uma base de upgrade. As carcaças de brocas usam picareta, machado, pá, enxada e espada do mesmo material.
- O upgrade de multiplicação usa bloco de ferro, upgrade de fortuna de lápis-lazúli e estrela do Nether na mesa de ferraria. A broca ou arma deve ter motor e carcaça de alma.
- No Memory Accessor, `D` é a engrenagem de diamante, `O` é o bloco de ouro e `S` é a estrela do Nether.
- Na 1.20.1 e na 1.21.1, a câmara de pedra tem uma receita alternativa com couro de coelho para mundos em que a trouxa está desabilitada.

## Compilação

Cada pasta de versão tem seu próprio Gradle Wrapper. Execute `gradlew.bat build` dentro da pasta desejada. Use Python 3 e o JDK indicado abaixo. Os JARs são gravados em `build/libs` dentro de cada pasta.

| Pasta | Java |
| --- | --- |
| `forge-1.20.1` | 17 |
| `neoforge-1.21.1` | 21 |
| `neoforge-26.1.2` | 25 |
| `neoforge-26.3` | 25 |

Para executar o teste de servidor, passe `runServer -PselfTest=true -PtestDir=<diretório-de-teste>` ao Gradle. O teste valida receitas carregadas, montagem, custos e devoluções de alma, recarga, câmara, upgrades e itens adicionais. O teste de cliente para 26.3 usa `tools/client_probe/run.py` e uma cópia temporária de um perfil CurseForge.
