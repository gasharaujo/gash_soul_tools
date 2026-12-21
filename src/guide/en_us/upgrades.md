# Upgrades

In your inventory, hold an upgrade on the cursor and right-click the equipment. You can also hold the equipment on the cursor and right-click the upgrade. With an empty cursor, right-click the equipment to remove the last installed upgrade.

Each upgrade takes one [chamber](camaras.md) slot. The Soul chamber has no slot limit. Upgrades marked with ★ have iron (1), gold (2), diamond (3), netherite (4) and Soul (5) tiers. Multiple installed upgrades add their levels together. Other upgrades are basic and can be installed once per type. Each Soul upgrade is unique per piece. Tools and weapons with a Soul chamber cannot use Soul upgrades. All other equipment can use them, including Soul frames and motors. Incompatible installed Soul upgrades are returned to the inventory, or dropped if it is full.

## Recipes

Start with an **upgrade base**, made from four iron ingots and a glass block. The crafting pattern is `TMT / NBN / TMT`. T is the tier material, M and N are the specific ingredients, and B is the upgrade base or previous tier. If N is unspecified, repeat M. Monk uses Nether Stars for T. Soul upgrades cost ¼ soul and four Nether Stars at a [Soul Workbench](bancadas.md). JEI and EMI show the recipes and ore examples.

Lava Immunity uses 4,000 mB of lava, in four buckets or tanks holding 1,000 mB each, or a single tank holding 4,000 mB in one fluid slot. Containers are returned. Radiation Shielding requires uranium.

## Controls

Bind Silk Touch, Magnet, Magnet Destination, Phase and Flight Drift in Minecraft's controls menu. Phase uses flight controls to ascend and sneak to descend. Right-click a Trash upgrade with an item to store a filter sample, and right-click with an empty cursor to remove the last sample. Installation and removal preserve the samples.

Stone Speed retains its own recipe and prevents instant drill mining, including when paired with Soul Speed.

**Dropless Protection** is a drill upgrade crafted with Stone Speed and two strings. It retains the mining speed limiter and prevents breaking blocks that would yield no items. Silk Touch and Fortune are evaluated when checking drops.

## Configuration

The server config `upgradeLimits` lists entries such as `speed_iron=3` (three copies per item) and `speed=8` (all speed tiers combined). A value of -1 allows unlimited copies, and 0 prevents installation. Other chamber and uniqueness rules still apply. `maxUpgradeHealth` caps health obtained from the upgrades in health points (two points per heart). `maxUpgradeEvasion` caps evasion as a fraction from 0 to 1, with a default of 0.75 (75%).

When maximum health exceeds 40 points, the default HUD shows a compact numeric health bar. Use the Cycle Health HUD key (assign it in the controls menu) or the client config `healthHud` to choose Vanilla, Numeric or Percentage. Golden fill indicates absorption.
