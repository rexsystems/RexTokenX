A token currency for Minecraft servers and networks. Players earn and spend tokens, and you sell anything you like for them in a menu shop. Run it on one Paper or Spigot server, or on your Velocity or BungeeCord proxy so every server on the network shares the same balances.

## Features

**Two ways to run it**
- **Standalone:** one Paper, Spigot or Purpur server with its own database, commands and shop. No proxy needed.
- **Network:** the proxy plugin (Velocity or BungeeCord) keeps the balances, and every backend server shows and spends them. A shared security token keeps other servers from faking messages.

**Shop**
- A menu shop with pages and navigation, all set in the config
- Items run console commands when bought, so they can give anything: ranks, kits, keys, money
- Show an item only on the backend servers you pick
- Players can only buy what they can afford

**Balances**
- Starting amount and a maximum balance
- `/rtx top` leaderboard with pages
- SQLite out of the box, MySQL or MariaDB for networks, with HikariCP and all queries off the main thread
- MiniMessage colors in every message

**Placeholders**
- `%rextokenx_tokens%`, `%rextokenx_tokens_formatted%` (1,234) and `%rextokenx_tokens_short%` (1.2k) with PlaceholderAPI

## Requirements

- Java 17 or newer
- Paper, Spigot or Purpur 1.20 or newer, and/or Velocity or BungeeCord for networks
- PlaceholderAPI, for placeholders (optional)

## Install

**One server**
1. Put `rextokenx-spigot.jar` in `plugins/`
2. Restart the server
3. Keep `mode: standalone` in `plugins/RexTokenX/config.yml`

**Network**
1. Put `rextokenx-velocity.jar` (or the BungeeCord jar) in the proxy's `plugins/`
2. Put `rextokenx-spigot.jar` on every backend server and set `mode: proxy`
3. Use the same `security-token` on the proxy and every backend server

## Commands

| Command | What it does | Permission |
|---|---|---|
| `/rtx`, `/tokens` | Show your balance | none |
| `/rtx shop`, `/tshop` | Open the token shop | none |
| `/rtx top` | Token leaderboard | none |
| `/rtx give <player> <amount>` | Add tokens | `rextokenx.admin.give` |
| `/rtx take <player> <amount>` | Remove tokens | `rextokenx.admin.take` |
| `/rtx set <player> <amount>` | Set a balance | `rextokenx.admin.set` |
| `/rtx reload` | Reload the config | `rextokenx.admin.reload` |

`rextokenx.admin` gives every admin permission.

## Source

RexTokenX is open source under the AGPL-3.0: https://github.com/rexsystems/RexTokenX
