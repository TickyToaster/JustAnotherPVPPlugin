# Just Another PVP Plugin (JAPP)

Ever tried PVPing in SMPs and it felt different from the PVP servers like MCPVP Club and Minemen Club? Well, this plugin makes PVP feel more like the PVP Servers you know! Includes customizable features like: fast crystals, pearl catching tweaks, spear lunge controls, and bow boosting. 

## Requirements

- Paper 1.21.11
- Java 21+
- PacketEvents 2.14.0+ (required for `fast-crystals`)

## Build

```bash
./gradlew build
```

The plugin jar is created at `build/libs/JAPP-1.0.1.jar`.

## Install

1. Place the jar in `plugins/`.
2. Install PacketEvents if you want fast crystals.
3. Start the server and edit `plugins/JustAnotherPVPPlugin/config.yml`.

## Features

- `fast-crystals` — packet-level crystal placement and attack handling.
- `offhand-swing` — fixes offhand swing animation behavior.
- `bucket-drain` — resyncs inventory after bucket use.
- `spear` — lunge momentum, damage, reach, lunge distance, and per-tier charge delay settings.
- `bow-boost` — expanded self-hit detection for bow boosting.
- `shield-stunning` — Paper-backed shield stunning toggle.
- `attribute-swapping` — Paper-backed attribute swapping toggle.

## Commands

- `/japp reload`
- `/japp status`
- `/japp <feature>`
- `/japp <feature> enable|disable`
- `/japp all enable|disable|toggle`
- `/japp setvalue <feature> <key> [value]`

Feature names and config keys accept `_`, `-`, or no separator.

## Permissions

- `japp.admin` — manage features and configuration. Default: op.

## License

Licensed under GPLv3. See `LICENSE` and `NOTICE` for attribution.
