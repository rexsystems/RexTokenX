<p align="center">
  <img src=".github/icon.png" alt="RexTokenX logo" width="128">
</p>

# RexTokenX

**High-performance token system for Minecraft networks**

By **RexSystems** · [https://rexsystems.me](https://rexsystems.me)

---

## What is this?

RexTokenX is a reliable, highly-optimized token plugin built for large and small Minecraft networks.

It works on:

* **Velocity** (recommended)
* **BungeeCord**
* **Spigot/Paper** (Standalone or Bridge)

---

## Features

* ⚡ **Proxy-native architecture**: Handles tokens at the proxy level for true network-wide sync.
* 🔌 **Platform support**: Works on Velocity, BungeeCord, and Spigot/Paper.
* 🔁 **Modes**: Use it as a bridge (Proxy + Spigot) or Standalone (Spigot only).
* 🛒 **Built-in shop**: Fully configurable GUI shop with pages and navigation.
* 🎯 **Server-specific items**: Show shop items only on specific backend servers.
* 💾 **Database**: SQLite (default) or MySQL/MariaDB for high-performance networks.
* 📊 **PlaceholderAPI**: Full support for PAPI placeholders.
* ⚙️ **Modern Tech**: Uses MiniMessage for colors, HikariCP for database pooling, and is 100% Async.
* 📈 **bStats**: Built-in metrics to track usage across the network.

---

## Commands

### Player Commands

* `/rtx` / `/tokens` – Show balance
* `/rtx shop` / `/tshop` – Open token shop
* `/rtx version` – Show plugin information
* `/rtx help` – Show help menu

### Admin Commands

* `/rtx give <player> <amount>` - Add tokens to a player
* `/rtx take <player> <amount>` - Remove tokens from a player
* `/rtx set <player> <amount>` - Set player's tokens
* `/rtx reload` - Reload all configurations

---

## Installation

### Network Setup (Proxy + Backend)

1.  **Proxy**: Install `rextokenx-velocity.jar` (or Bungee) in your proxy's `/plugins` folder.
2.  **Backend**: Install `rextokenx-spigot.jar` on all Spigot servers.
3.  **Config**: Set `mode: proxy` in the Spigot `config.yml`.

### Standalone Setup (Spigot Only)

1.  Put `rextokenx-spigot.jar` in your Spigot `/plugins` folder.
2.  Set `mode: standalone` in `config.yml`.
3.  Restart your server.

---

## Configuration

### Spigot `config.yml`

```yaml
# standalone - Full standalone mode: local database, commands, shop.
# proxy      - Bridge mode: communicates with Velocity/BungeeCord.
mode: standalone

database:
  type: sqlite # sqlite or mysql
  host: localhost
  port: 3306
  database: rextokenx
  username: root
  password: ""
```

---

## Placeholders

* `%rextokenx_tokens%` - Raw amount
* `%rextokenx_tokens_formatted%` - Formatted (1,234)
* `%rextokenx_tokens_short%` - Short version (1.2k)

---

## Building

```bash
mvn clean package -DskipTests
```

---

## License

Copyright (c) 2026 RexSystems. Licensed under the **GNU Affero General Public License v3.0**.
If you run a modified version for public users, you must make the source code available.
