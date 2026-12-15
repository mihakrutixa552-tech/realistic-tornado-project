# Astral Relics (Forge 1.20.1)

An original cosmic-relic mod for Minecraft Forge 1.20.1.

## Relics

Use a relic with right-click:

- **Chrono Relic:** slows nearby creatures.
- **Rift Relic:** blinks the player forward when the destination is clear.
- **Ember Relic:** burns and damages nearby creatures.
- **Gravity Relic:** pulls nearby creatures toward the player.
- **Aegis Relic:** grants temporary resistance and absorption.
- **Vitality Relic:** heals the player and clears poison and wither.

Combine all six relics with a netherite ingot in a shapeless crafting recipe to make the Astral Gauntlet. Right-clicking it has a 50% chance to kill the player; otherwise, it gradually disintegrates the single chunk the player is standing in. The operation removes blocks without drops and processes 256 blocks per tick. Back up important worlds before using the gauntlet.

## Build

Requires Java 17 and Gradle 8.8:

```sh
gradle build --no-daemon
```

GitHub Actions runs the same build and uploads the mod JAR as an artifact.

## Give items

```text
/give @p astralrelics:chrono_relic
/give @p astralrelics:rift_relic
/give @p astralrelics:ember_relic
/give @p astralrelics:gravity_relic
/give @p astralrelics:aegis_relic
/give @p astralrelics:vitality_relic
```
