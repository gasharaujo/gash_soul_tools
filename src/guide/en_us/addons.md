# Addons and data packs

Data packs can define upgrades with their own levels, categories, damage types and existing effects. They can also create frame, motor and chamber tiers, and reusable upgrade tiers.

Place JSON files in `data/<namespace>/soultech/addons/`. The filename defines the ID. For example, `myaddon:speed` can be an upgrade with the `speed` effect, level 3 and `drill` category.

Custom recipes use `soultech:addon_upgrade` or `soultech:addon_part` with the addon ID in the item's data. Assembly and swapping use a regular Soul Workbench. Frames, motors and chambers inherit the addon’s selected base model.

Java mods can register their own effects with `AddonRegistry.registerEffect` and provide definitions with `AddonRegistry.registerDefinition`. Equipment saves the IDs so the definitions can be updated or reloaded.
