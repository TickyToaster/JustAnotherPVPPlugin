# Just Another PVP Plugin (JAPP)

Ever tried PVPing in SMPs and it felt different from the PVP servers like MCPVP Club and Minemen Club? Well, this plugin makes PVP feel more like the PVP Servers you know! Includes customizable features like: pearl catching tweaks, spear lunge controls, and bow boosting. Also see [KnockbackSync](https://github.com/ramune7/knockback-sync)

As a spear mace enjoyer, I've wanted to have servers I make feel the same as PVP servers, but could never find exactly what I wanted, so I mainly made this for myself.

# Why Choose This?

- Toggle and configure everything in-game without restarts.
- Flexible settings, configure to personal preference.
- Packed with features and fixes.

## Requirements

- Paper 1.21.11 (test environment)
- Java 21+

## Build

```bash
./gradlew build
```

The plugin jar is created at `build/libs/JAPP-1.0.2.jar`.

## Install

1. Place the jar in `plugins/`.
2. Start the server and edit `plugins/JustAnotherPVPPlugin/config.yml`.

## Features

- `offhand-swing` — fixes offhand swing animation behavior.
- `bucket-drain` — fixes bucket desync in inventory.
- `bow-boost` — fixes bow boosting not registering.
- `pearl-catch` — pearl catching fixes and settings.
- `spear` — lunge momentum, damage, reach, lunge distance, etc ettings.
- `windcharge-reset` — resets player velocity when throwing a wind charge downward while falling.
- `shield-stunning` — PaperMC-backed shield stunning toggle.
- `attribute-swapping` — PaperMC-backed attribute swapping toggle.

## Commands

- `/japp reload`
- `/japp status`
- `/japp <feature>`
- `/japp <feature> enable|disable`
- `/japp all enable|disable|toggle`
- `/japp setvalue <feature> <key> [value]`

## Permissions

- `japp.admin` — manage features and configuration. Default: op.
- `justanotherpvpplugin.admin` — alias for `japp.admin`.

## License

Licensed under GPLv3. See [LICENSE](https://github.com/TickyToaster/JustAnotherPVPPlugin/blob/main/LICENSE).
