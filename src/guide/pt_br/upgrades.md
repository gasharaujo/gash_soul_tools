# Upgrades

No inventário, segure um upgrade no cursor e clique com o botão direito sobre o equipamento. Também dá para segurar o equipamento no cursor e clicar com o botão direito no upgrade. Com o cursor vazio, clique com o botão direito sobre o equipamento para retirar o último upgrade instalado.

Cada upgrade usa um espaço da [câmara](camaras.md). A câmara de alma não limita a quantidade. Upgrades marcados com ★ têm níveis de ferro (1), ouro (2), diamante (3), netherite (4) e alma (5). Instalações repetidas somam os níveis. Os demais são básicos e cada tipo só pode ser instalado uma vez. Cada upgrade de alma é único por equipamento. Ferramentas e armas com câmara de alma não aceitam upgrades de alma. Os demais equipamentos aceitam, inclusive com carcaças e motores de alma. Upgrades de alma incompatíveis já instalados são devolvidos ao inventário ou caem no chão se ele estiver cheio.

## Receitas

Comece pela **base de upgrade**, feita com quatro lingotes de ferro e um vidro. As receitas usam o padrão `TMT / NBN / TMT`. T é o material do tier, M e N são os materiais específicos e B é a base ou o tier anterior. Quando N não é distinto, repita M. A receita do Monge usa estrelas do Nether em T. As versões de alma custam ¼ de alma e quatro estrelas do Nether na [bancada](bancadas.md). JEI e EMI mostram as receitas e os exemplos de minérios.

A receita de imunidade à lava usa 4.000 mB de lava, em quatro baldes ou tanques de 1.000 mB, ou um único tanque com 4.000 mB em um dos quatro espaços de fluido. Os recipientes são devolvidos. Blindagem contra radiação exige urânio.

## Controles

Configure no menu de teclas do Minecraft os atalhos de Toque Suave, Ímã, destino do Ímã, Fase e Flight Drift. Ao ativar Fase, use os controles de voo para subir ou agachar para descer. Na Lixeira, clique com o botão direito usando o item que deseja filtrar para guardar uma amostra. Com o cursor vazio, retire a última amostra. Instalar ou retirar uma Lixeira conserva suas amostras.

A velocidade de pedra continua tendo receita própria e limita a broca para impedir a mineração instantânea, inclusive com o upgrade de alma.

**Proteção contra quebra sem drops** é um upgrade exclusivo da broca, feito com o upgrade de velocidade de pedra e duas linhas. Mantém o limitador de mineração e evita quebrar blocos que não soltariam itens. Toque Suave e Fortuna são considerados na verificação dos drops.

## Configuração

A config do servidor `upgradeLimits` lista entradas como `speed_iron=3` (três unidades por peça) e `speed=8` (todos os tiers de velocidade somados). Use -1 para permitir unidades ilimitadas e 0 para impedir a instalação. As regras de espaço e unicidade da câmara continuam valendo. `maxUpgradeHealth` limita a vida obtida pelos upgrades em pontos de vida (dois pontos por coração). `maxUpgradeEvasion` limita a esquiva como fração entre 0 e 1, com padrão de 0,75 (75%).

Quando a vida máxima passa de 40 pontos, a HUD padrão mostra uma barra numérica compacta. Use o atalho Alternar HUD de vida (configure no menu de controles) ou a config do cliente `healthHud` para escolher Vanilla, Barra numérica ou Barra percentual. O preenchimento dourado indica absorção.
