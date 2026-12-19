# Souls and the extractor

The default starting balance is **one soul**. The HUD shows quarters, and the server config sets the starting value.

- Converting an armor frame or motor costs **¼ soul and 16 Nether Stars** per part.
- Converting a tool or weapon frame or motor costs **one soul and 16 Nether Stars** per part. To create the motor, sneak-right-click the workbench with the stars in your main hand and the netherite motor in your offhand.
- Converting a Soul upgrade costs **¼ soul and 4 Nether Stars** and uses the netherite or basic upgrade as its base.
- Converting a Soul chamber costs **one soul and 16 Nether Stars** and allows unlimited upgrade slots.
- Souls are charged when a part is converted. Assembly, installation and swapping are free. A removed part keeps its credit for reassembly or extraction.
- Payments are bound to the player who made the part. Another player can still wind the cranks on armor you are wearing.

## Boss rewards

The first defeat of the Ender Dragon and the first defeat of the Wither award **one soul each**. Each modded boss type awards **¼ soul** on its first defeat. The player credited with the kill receives the reward. Each player's history persists through death and across sessions.

Modded bosses are recognized through the `#c:bosses` and `#forge:bosses` entity tags or the mod's own `bosses` tag. A data pack can also add entities to `#soultech:bosses`.

## Soul Extractor

Sneak-right-click the extractor with assembled gear or a loose Soul part in your main hand and an empty offhand. It refunds invested souls and reverses each recorded conversion. A converted frame, motor or chamber becomes netherite again and returns the **16 Nether Stars** it used. A converted upgrade returns to its previous version and refunds the **4 Nether Stars** used during conversion.

Assembled gear also returns its chamber and regular parts. Dismantling ends its enchantments and charge. Older items without a conversion record still refund any souls already invested.

The extractor uses a Nether Star, a Memory Accessor and a Dragon Egg at the smithing table.
