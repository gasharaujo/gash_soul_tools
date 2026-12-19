# Addons para Gash's Soul Tools

As definições ficam em `data/<namespace>/soultech/addons/<nome>.json` e são carregadas no início do servidor e ao executar `/reload`. O ID corresponde ao namespace e ao caminho do arquivo. O servidor envia as definições aos clientes conectados.

## Novos tiers

Um arquivo `data/exemplo/soultech/addons/aco.json` pode definir um tier de carcaças com as famílias de ferramenta e armadura herdadas do diamante.

```json
{
  "kind": "frame_tier",
  "name": "Aço",
  "base": "diamond",
  "mining_speed": 12,
  "damage": 14,
  "attack_speed": 1.2
}
```

O ID de cada carcaça é derivado do tipo, por exemplo `exemplo:aco/drill_frame`, `exemplo:aco/claws_frame` e `exemplo:aco/chestplate_frame`. O material base define a família de encantamentos, o nível de mineração e o modelo correspondente. Os campos opcionais `armor_defense`, `armor_toughness` e `knockback_resistance` permitem definir a proteção. Podem ser um número ou um objeto com valores por tipo de armadura.

Um motor personalizado em `motor_aco.json`, com combustível e comportamento herdados do motor de diamante, pode definir capacidade, quantidade de usos por recarga e intervalo de processamento em ticks.

```json
{
  "kind": "motor_tier",
  "name": "Motor de Aço",
  "base": "diamond_motor",
  "capacity": 4096,
  "recharge": 768,
  "interval": 10
}
```

Uma câmara personalizada especifica o modelo base e o número de espaços. Use `-1` para espaços ilimitados.

```json
{
  "kind": "chamber_tier",
  "name": "Câmara de Aço",
  "base": "netherite_chamber",
  "slots": 12
}
```

Um tier reutilizável de upgrade tem um nível e a indicação de se é Soul.

```json
{
  "kind": "upgrade_tier",
  "level": 6,
  "soul": false
}
```

## Novos upgrades

Uma definição de upgrade aponta para um efeito interno ou registrado por um addon Java. Use as categorias `weapon`, `drill`, `armor`, `tool` (ferramentas e armas) ou `all`.

```json
{
  "kind": "upgrade",
  "name": "Super Velocidade",
  "effect": "speed",
  "category": "drill",
  "tier": "exemplo:aco_upgrade",
  "levelled": true,
  "soul_result": "exemplo:super_velocidade_soul"
}
```

`level` e `soul` podem também ser definidos diretamente para substituir o tier. Um efeito sem níveis usa `levelled: false`. `damage_type` aceita o ID de um tipo de dano registrado. `soul_result` aponta para outra definição de upgrade com `soul: true`, permitindo convertê-lo na bancada com o custo normal.

Opcionalmente, use `values` no tier e no upgrade para fornecer valores específicos. `per_level` altera a contribuição de cada nível. `soul` ajusta o bônus especial de efeitos como Esquiva, Força, Sorte, Alcance, Cura e Vida Multiplicada. `cost` altera o consumo de Fase, Proteção da Morte, Removedor de Debuffs e Fundição. `cost_fraction` altera a fração de carga consumida por Fortuna Soul e Blindagem Soul. `uses_per_level` altera a quantidade drenada por nível adicional de Fortuna Soul. `delay` altera o atraso de Eco em ticks. Os valores do upgrade substituem os definidos no tier.

```json
"values": {"per_level": 4, "soul": 3.5}
```

Os efeitos nativos disponíveis são `damage`, `damage_type`, `beheading`, `echo`, `air_slash`, `boon_of_stone`, `silk_touch`, `hammer`, `night_vision`, `breathing`, `flight`, `feeding`, `gilded`, `lava_immunity`, `radiation_shielding`, `debuff_remover`, `phase`, `death_protection`, `monk`, `health_flat`, `health_multiply`, `step_assist`, `regeneration`, `evasion`, `strength`, `luck`, `reach`, `smelter`, `magnet`, `solar`, `trash`, `speed`, `fortune`, `multiply` e `speed_cap`.

## Receitas

Os novos itens usam IDs físicos compartilhados. O identificador lógico do addon fica nos dados do item. Uma receita da 1.21.1 ou 26.x pode retornar, por exemplo:

```json
{
  "id": "soultech:addon_upgrade",
  "count": 1,
  "components": {
    "minecraft:custom_data": {"addon_id": "exemplo:super_velocidade"}
  }
}
```

Para uma peça, substitua `soultech:addon_upgrade` por `soultech:addon_part` e informe o ID da peça. Na Forge 1.20.1, o resultado de uma receita usa o campo `item` e o NBT do Soul Tools.

```json
{
  "item": "soultech:addon_part",
  "count": 1,
  "nbt": {"soultech": {"addon_id": "exemplo:aco/drill_frame"}}
}
```

Os recursos visuais podem usar o modelo do item genérico. O equipamento montado continua usando o modelo do tier base. Em 26.x, os três IDs personalizados também são gravados nas posições 3, 4 e 5 das strings de `minecraft:custom_model_data` para motores, câmaras e carcaças, respectivamente.

## API Java

Use `net.gasharaujo.soultech.AddonRegistry` para registrar uma definição JSON pelo ID e criar pilhas de itens que usem os dados do addon. Um efeito pode responder aos ticks, golpes, drops e proteção contra dano.

```java
AddonRegistry.registerEffect("exemplo:energia", new AddonRegistry.Effect() {
    @Override
    public void tick(AddonRegistry.Context context) {
        if (context.player().level().getGameTime() % 20 == 0
                && context.state().restore(context.level())) {
            context.save();
        }
    }
});
```

Registre os efeitos no carregamento do addon. A definição do upgrade pode então usar `"effect": "exemplo:energia"`. A interface `Effect` também fornece `hit`, `loot` e `protects`. O contexto inclui o jogador, a pilha de equipamento, o estado, o nível agregado e se o efeito tem upgrade Soul. Chame `context.save()` quando alterar o estado.

`AddonRegistry.registerDefinition(id, json)` permite fornecer as mesmas definições pelo código. `AddonRegistry.upgradeStack(id)` e `AddonRegistry.partStack(id)` criam pilhas dos itens correspondentes após o registro.
