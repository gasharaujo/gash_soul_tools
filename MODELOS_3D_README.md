# Modelos 3D animados do Soul Tools

Os modelos atuais são gerados por `tools/visual_models.py`. Cada material tem acabamento próprio. A geração cobre ferramentas, carcaças, peças de armadura, motores, câmaras, upgrades e acessórios. O equipamento montado continua a usar o registro `soultech:assembled_equipment`.

## O que se vê no jogo

- A broca gira devagar em repouso e acelera enquanto minera. A mudança de velocidade preserva a fase da rotação.
- O martelo movimenta o pistão no golpe. As garras acompanham a mão esquerda ou direita e se estendem durante o ataque.
- As placas da armadura acompanham cabeça, tronco, braços e pernas. O mecanismo de manivela fica nas costas. Quando outro jogador se agacha e clica no usuário para recarregar a armadura, o servidor sincroniza o giro com os clientes.

## Compilação

Execute `gradlew build` na pasta da versão desejada e use o JAR em `build/libs`. As malhas, as definições de item e as texturas do mecanismo são geradas durante o build. Os JSONs de geometria manual em `assets` ficam disponíveis como material de referência. O renderizador usa os pontos de articulação dos modelos de jogador do Minecraft.
