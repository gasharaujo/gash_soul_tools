"""Definitions shared by upgrade registration, crafting, language and item models."""

TIERS = ("iron", "gold", "diamond", "netherite")
TIER_NAMES = ("Ferro", "Ouro", "Diamante", "Netherite")
TIER_EN = ("Iron", "Gold", "Diamond", "Netherite")

# name, Portuguese, English, valid gear, levelled, M, N (optional)
KINDS = (
    ("damage", "Dano", "Damage", "weapon", True, "#soultech:quartz_blocks", None),
    ("beheading", "Decapitação", "Beheading", "weapon", True, "#soultech:heads", None),
    ("echo", "Eco", "Echo", "weapon", True, "echo_shard", None),
    ("air_slash", "Corte de ar", "Air Slash", "weapon", True, "nether_star", "$sword"),
    ("boon_of_stone", "Bênção da pedra", "Boon of Stone", "drill", True, "#soultech:ores", "heart_of_the_sea"),
    ("silk_touch", "Toque suave", "Silk Touch", "drill", False, "cobweb", None),
    ("hammer", "Escavação em área", "Hammer", "drill", True, "$pickaxe", None),
    ("night_vision", "Visão noturna", "Night Vision", "armor", False, "golden_carrot", None),
    ("breathing", "Respiração", "Breathing", "armor", False, ["nautilus_shell", "pufferfish", "turtle_helmet"], None),
    ("flight", "Voo", "Flight", "armor", False, "elytra", None),
    ("feeding", "Alimentação", "Feeding", "armor", False, "apple", None),
    ("gilded", "Dourado", "Gilded", "armor", False, "gold_nugget", None),
    ("lava_immunity", "Imunidade à lava", "Lava Immunity", "armor", False, "lava_bucket", None),
    ("radiation_shielding", "Blindagem contra radiação", "Radiation Shielding", "armor", False, "#soultech:uranium", None),
    ("debuff_remover", "Removedor de efeitos negativos", "Debuff Remover", "armor", False, "milk_bucket", None),
    ("phase", "Fase", "Phase", "armor", False, "phantom_membrane", None),
    ("death_protection", "Proteção da morte", "Death Protection", "armor", False, "totem_of_undying", None),
    ("monk", "Monge", "Monk", "armor", False, "arrow", "shield"),
    ("health_flat", "Vida máxima", "Max Health", "armor", True, "golden_apple", None),
    ("health_multiply", "Multiplicador de vida", "Health Multiplier", "armor", True, "enchanted_golden_apple", None),
    ("step_assist", "Passo assistido", "Step Assist", "armor", True, "#minecraft:stairs", None),
    ("regeneration", "Regeneração", "Regeneration", "armor", True, "sweet_berries", "ghast_tear"),
    ("evasion", "Esquiva", "Evasion", "armor", True, "wind_charge", None),
    ("strength", "Força", "Strength", "armor", True, "netherite_sword", None),
    ("luck", "Sorte", "Luck", "armor", True, "lapis_lazuli", "rabbit_foot"),
    ("reach", "Alcance", "Reach", "armor", True, "ender_pearl", "crossbow"),
    ("smelter", "Fundição", "Smelter", "tool", False, "furnace", "coal_block"),
    ("magnet", "Ímã", "Magnet", "all", False, "ender_pearl", "chest"),
    ("energy", "Energia FE", "FE Energy", "all", False, "redstone_block", None),
    ("solar", "Solar", "Solar", "all", True, "daylight_detector", None),
    ("trash", "Lixeira", "Trash", "all", True, ["cactus", "lava_bucket"], None),
    ("speed", "Velocidade", "Speed", "all", True, "redstone", None),
    ("fortune", "Fortuna/Saque", "Fortune/Looting", "tool", True, "lapis_lazuli", None),
    ("multiply", "Multiplicação", "Multiplication", "tool", True, "rabbit_foot", "nether_star"),
)

# damage type names are vanilla registry ids; the soul type uses our own damage type.
DAMAGE_TYPES = (
    ("igneous", "Ígneo", "Igneous", "in_fire", "fire_charge", None),
    ("cryogenic", "Criogênico", "Cryogenic", "freeze", "blue_ice", None),
    ("electric", "Elétrico", "Electric", "lightning_bolt", "lightning_rod", None),
    ("arcane", "Arcano", "Arcane", "magic", "#soultech:potions", None),
    ("necrotic", "Necrótico", "Necrotic", "wither", "wither_skeleton_skull", None),
    ("explosive", "Explosivo", "Explosive", "player_explosion", "gunpowder", None),
    ("sonic", "Sônico", "Sonic", "sonic_boom", "sculk_catalyst", "sculk"),
    ("piercing", "Perfurante", "Piercing", "arrow", "trident", None),
    ("corrosive", "Corrosivo", "Corrosive", "dragon_breath", "dragon_breath", None),
    ("gravitational", "Gravitacional", "Gravitational", "fall", "anvil", None),
)

DETAILS = {
    "damage": ("+2 de dano de ataque por nível.", "+2 attack damage per level.", "Dobra o bônus de dano.", "Doubles the damage bonus."),
    "damage_type": ("Altera o tipo de dano do ataque. Apenas um tipo por arma.", "Changes the attack damage type. One type per weapon.", "Ignora armadura, escudo, imunidade, intervalo, efeitos, resistência e encantamentos.", "Bypasses armor, shields, invulnerability, cooldown, effects, resistance, and enchantments."),
    "beheading": ("20% de chance por nível de obter a cabeça da criatura.", "20% head drop chance per level.", "Também obtém drops especiais de criaturas, como lágrima de ghast e vara de blaze.", "Also yields special creature drops, such as ghast tears and blaze rods."),
    "echo": ("Repete o golpe após 1 segundo com 20% do dano por nível.", "Repeats the hit after one second with 20% damage per level.", "O eco salta entre alvos da mesma categoria a até 8 blocos do primeiro.", "Echo chains between matching targets within 8 blocks of the first."),
    "air_slash": ("Um ataque completamente carregado lança um corte de ar com 20% de dano por nível.", "A fully charged attack launches an air slash with 20% damage per level.", "O corte salta entre alvos da mesma categoria a até 8 blocos do primeiro.", "The slash chains between matching targets within 8 blocks of the first."),
    "boon_of_stone": ("2% de chance por nível de gerar minério ao minerar rocha. Pesos do worldgen do bioma.", "2% chance per level to produce ore from rock. Weights follow biome world generation.", "A chance é de 100% para rochas compatíveis e areia.", "100% chance for compatible rock and sand."),
    "silk_touch": ("Aplica Toque Suave à broca. Pode ser alternado nas teclas.", "Applies Silk Touch to the drill. Toggle it with a keybind.", "Recupera qualquer bloco quebrável que tenha um item correspondente.", "Recovers any breakable block with a corresponding item."),
    "hammer": ("Aumenta a mineração para 3×3, 5×5 e assim por diante.", "Expands mining to 3×3, 5×5, and so on.", "Escava também em profundidade.", "Also mines in depth."),
    "night_vision": ("Concede visão noturna enquanto a peça estiver energizada.", "Grants night vision while the armor is powered.", "Imunidade a cegueira, escuridão e efeitos negativos de visão.", "Immune to blindness, darkness and harmful vision effects."),
    "breathing": ("Permite respirar debaixo d'água e em locais sem oxigênio do Ad Astra.", "Allows underwater breathing and breathing in oxygenless Ad Astra environments.", "Também protege contra sufocamento.", "Also protects against suffocation."),
    "flight": ("Permite voar como com uma elytra.", "Enables elytra flight.", "Alterne entre voo criativo e elytra nas teclas de atalho.", "Switch between creative flight and elytra with a keybind."),
    "feeding": ("Come alimentos da mão secundária, barra rápida e inventário quando necessário.", "Automatically eats food from the offhand, hotbar, then inventory.", "Mantém fome e saturação cheias.", "Keeps food and saturation full."),
    "gilded": ("Conta como armadura de ouro para os piglins.", "Counts as golden armor for piglins.", "Piglins e piglins zombificados permanecem neutros.", "Piglins and zombified piglins remain neutral."),
    "lava_immunity": ("Imune ao dano de lava e fogo.", "Immune to lava and fire damage.", "Amplia a visão quando submerso em lava.", "Extends vision while submerged in lava."),
    "radiation_shielding": ("Protege da radiação do Mekanism.", "Protects against Mekanism radiation.", "Remove 10% da dose a cada segundo e consome 10% da carga.", "Removes 10% of radiation per second at the cost of 10% charge."),
    "debuff_remover": ("Remove um efeito negativo por segundo, gastando 32 usos.", "Removes one harmful effect per second for 32 uses.", "Imunidade a efeitos negativos.", "Immune to harmful effects."),
    "phase": ("Ative para atravessar blocos. Pule para subir dentro da parede e agache para descer. Gasta 5 usos por segundo.", "Toggle to pass through blocks. Jump to climb inside walls and sneak to descend. Costs 5 uses per second.", "Não consome usos.", "Consumes no uses."),
    "death_protection": ("Evita a morte. Custo padrão 512 usos e espera de 30 segundos.", "Prevents death. Default cost: 512 uses, 30-second cooldown.", "Não consome usos e a espera cai para 15 segundos.", "No use cost and a 15-second cooldown."),
    "monk": ("Imune a dano de projéteis.", "Immune to projectile damage.", "Tenta recolher o projétil no inventário.", "Attempts to collect the projectile in your inventory."),
    "health_flat": ("+2 pontos de vida por nível.", "+2 health points per level.", "Também concede absorção que se renova a cada segundo.", "Also grants absorption refreshed each second."),
    "health_multiply": ("+5% de vida máxima por nível.", "+5% maximum health per level.", "+300% de vida máxima.", "+300% maximum health."),
    "step_assist": ("+1 bloco de altura de passo por nível.", "+1 block of step height per level.", "Ignora o limite de altura de passo.", "Bypasses the step-height cap."),
    "regeneration": ("+1 nível do efeito de regeneração por nível.", "+1 regeneration effect level per level.", "Dobra a cura recebida.", "Doubles healing received."),
    "evasion": ("6% de chance de esquiva por nível.", "6% evasion chance per level.", "60% de chance de esquiva.", "60% evasion chance."),
    "strength": ("+5% de dano por nível.", "+5% damage per level.", "+50% de dano.", "+50% damage."),
    "luck": ("+1 de sorte por nível.", "+1 luck per level.", "Dobra os itens de baús gerados ao abri-los.", "Doubles loot generated in chests when opened."),
    "reach": ("+1 bloco de alcance de blocos e entidades por nível.", "+1 block of block and entity reach per level.", "Dobra o bônus de alcance.", "Doubles the reach bonus."),
    "smelter": ("Funde os drops, gastando um uso a mais por ação.", "Smelts drops at the cost of one extra use per action.", "Ao fundir blocos, permite combinar Fortuna e Multiplicação.", "Allows Fortune and Multiplication when smelting block drops."),
    "magnet": ("Envia drops ao inventário. Pode ser alternado por tecla.", "Sends drops to your inventory. Toggle with a keybind.", "Agache e clique em um recipiente para vincular. Pode desligar o envio por tecla.", "Sneak-right-click a container to bind it. Toggle remote delivery with a keybind."),
    "energy": ("Recarrega usos a partir de baterias FE no inventário (100 FE por uso).", "Recharges uses from FE batteries in the inventory (100 FE per use).", "Recarrega a 50 FE por uso.", "Recharges at 50 FE per use."),
    "solar": ("Recupera 5 usos por segundo por nível sob o sol.", "Recovers 5 uses per second per level in sunlight.", "Recupera usos em qualquer lugar.", "Recovers uses anywhere."),
    "trash": ("Descarta os tipos de item na lista. Até 8 tipos por nível.", "Voids listed item types. Up to 8 types per level.", "Recupera 4 usos por item descartado.", "Recovers 4 uses per voided item."),
    "speed": ("Armas: metade do intervalo. Broca: +3 velocidade. Armadura: +20% movimento por nível.", "Weapons: half attack interval. Drill: +3 mining speed. Armor: +20% movement per level.", "Sem espera de ataque, mineração instantânea e triplo do bônus de movimento.", "No attack cooldown, instant mining, and triple movement bonus."),
    "speed_cap": ("Impede a mineração instantânea de blocos com dureza positiva.", "Prevents instant mining of blocks with positive hardness.", "", ""),
    "fortune": ("+1 nível de Fortuna ou Saque por nível.", "+1 Fortune or Looting per level.", "Drena metade da carga e ganha mais um nível a cada 50 usos drenados. Com Motor de Alma, atinge o nível 255.", "Drains half the charge and gains one extra level per 50 uses drained. Reaches level 255 with a Soul Motor."),
    "multiply": ("Sorteia os drops novamente uma vez por nível.", "Rerolls drops once per level.", "Também define Fortuna ou Saque no nível 255.", "Also sets Fortune or Looting to level 255."),
}


def definitions():
    for kind, pt, en, category, levelled, _, _ in KINDS:
        for index, tier in enumerate(TIERS if levelled else TIERS[:1]):
            yield f"{kind}_{tier}", kind, category, index + 1, False, levelled, "", f"{pt} ({TIER_NAMES[index]})", f"{en} ({TIER_EN[index]})", tier
        yield f"{kind}_soul", kind, category, 5 if levelled else 1, True, levelled, "", f"{pt} (Alma)", f"{en} (Soul)", "soul"
    for name, pt, en, damage_type, _, _ in DAMAGE_TYPES:
        yield f"damage_type_{name}", "damage_type", "weapon", 1, False, False, damage_type, pt, en, "iron"
    yield "damage_type_soul", "damage_type", "weapon", 1, True, False, "soultech:soul_upgrade", "Dano de alma", "Soul Damage", "soul"


def java_entries():
    return ",\n            ".join(
        f'new Upgrade("{id}", "{kind}", "{category}", {level}, {str(soul).lower()}, {str(levelled).lower()}, "{damage}")'
        for id, kind, category, level, soul, levelled, damage, _, _, _ in definitions()
    )


def names(language):
    index = 7 if language == "pt_br" else 8
    pt = language == "pt_br"
    result = {"item.soultech." + entry[0]: entry[index] for entry in definitions()}
    for kind, details in DETAILS.items():
        result["tooltip.soultech.upgrade." + kind] = details[0 if pt else 1]
        result["tooltip.soultech.upgrade_soul." + kind] = details[2 if pt else 3]
    return result


def material_tier(tier):
    return "golden" if tier == "gold" else tier


def guide_sections(language):
    pt = language == "pt_br"
    rows = []
    groups = (("weapon", "Armas" if pt else "Weapons"), ("drill", "Broca" if pt else "Drill"),
              ("armor", "Armadura" if pt else "Armor"), ("tool", "Ferramentas e armas" if pt else "Tools and weapons"),
              ("all", "Globais" if pt else "Global"))
    header = "| Upgrade | Efeito | Alma |" if pt else "| Upgrade | Effect | Soul |"
    for category, title in groups:
        rows.extend((f"## {title}", "", header, "|---|---|---|"))
        for kind, name_pt, name_en, target, levelled, _, _ in KINDS:
            if target != category:
                continue
            desc = DETAILS[kind]
            label = name_pt if pt else name_en
            label += " ★" if levelled else ""
            rows.append(f"| {label} | {desc[0 if pt else 1]} | {desc[2 if pt else 3]} |")
        if category == "weapon":
            names_ = ", ".join((data[1 if pt else 2] for data in DAMAGE_TYPES))
            rows.append(f"| {'Tipo de dano' if pt else 'Damage type'} | {names_} | {DETAILS['damage_type'][2 if pt else 3]} |")
        rows.append("")
    return "\n".join(rows)
