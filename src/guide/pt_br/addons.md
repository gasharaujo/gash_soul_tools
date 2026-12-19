# Addons e pacotes de dados

Pacotes de dados podem definir upgrades com seus próprios níveis, categorias, tipos de dano e efeitos existentes. Também podem criar tiers de carcaças, motores e câmaras, além de tiers reutilizáveis de upgrades.

Coloque os arquivos JSON em `data/<namespace>/soultech/addons/`. O nome do arquivo define o ID. Por exemplo, `meuaddon:velocidade` pode ser um upgrade com o efeito `speed`, nível 3 e categoria `drill`.

As receitas personalizadas usam `soultech:addon_upgrade` ou `soultech:addon_part` e o ID do addon nos dados do item. A montagem e troca funcionam na bancada normal. A carcaça, o motor e a câmara herdam o modelo básico escolhido pelo addon.

Mods em Java podem registrar os próprios efeitos usando `AddonRegistry.registerEffect` e fornecer definições com `AddonRegistry.registerDefinition`. Os dados dos equipamentos guardam os IDs, permitindo a atualização e recarga das definições.
