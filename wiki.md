# RexTokenX Wiki

**Author:** RexSystems | [rexsystems.me](https://rexsystems.me)

---

## 1. Permissions

RexTokenX uses a hierarchical permission system. All permissions are checked on the **Velocity/Bungee proxy**, not on backend servers.

### Permission Hierarchy

```
rextokenx.admin (grants all admin permissions)
├── rextokenx.admin.give
├── rextokenx.admin.take
├── rextokenx.admin.set
└── rextokenx.admin.reload
```

### Player Permissions

These permissions are available to all players by default (no permission required):

| Command | Permission | Description |
|---------|-----------|-------------|
| `/rtx` | None | Check token balance |
| `/rtx balance` | None | Check token balance |
| `/tokens` | None | Check token balance |
| `/token` | None | Check token balance |
| `/rtx shop` | None | Open token shop |
| `/tshop` | None | Open token shop (alias) |
| `/tokenshop` | None | Open token shop (alias) |
| `/rtx help` | None | Show help menu |

### Admin Permissions

#### rextokenx.admin
- **Description:** Master admin permission - grants access to ALL admin commands
- **Recommended for:** Server owners, head admins
- **Grants access to:**
  - `/rtx give`
  - `/rtx take`
  - `/rtx set`
  - `/rtx reload`

#### rextokenx.admin.give
- **Description:** Give tokens to players
- **Command:** `/rtx give <player> <amount>`
- **Example:** `/rtx give PlayerName 1000`
- **Recommended for:** Admins, moderators who handle rewards

#### rextokenx.admin.take
- **Description:** Remove tokens from players
- **Command:** `/rtx take <player> <amount>`
- **Example:** `/rtx take PlayerName 500`
- **Recommended for:** Admins, moderators who handle punishments

#### rextokenx.admin.set
- **Description:** Set a player's token balance to a specific amount
- **Command:** `/rtx set <player> <amount>`
- **Example:** `/rtx set PlayerName 5000`
- **Recommended for:** Senior admins only (powerful command)

#### rextokenx.admin.reload
- **Description:** Reload plugin configuration files
- **Command:** `/rtx reload`
- **Note:** Does NOT affect player token balances (safe to use)
- **Recommended for:** Admins who manage configuration

### Permission Setup Examples

#### LuckPerms
```
/lp user PlayerName permission set rextokenx.admin true
/lp group admin permission set rextokenx.admin true
```

#### PermissionsEx (PEX)
```
/pex user PlayerName add rextokenx.admin
/pex group admin add rextokenx.admin
```

### Security Notes

⚠️ **IMPORTANT SECURITY INFORMATION:**
1. **All permissions are checked on Proxy** (Velocity/Bungee)
2. **rextokenx.admin is powerful**
3. **rextokenx.admin.set is the most powerful**
4. **Players CANNOT bypass permissions**
5. **Shop purchases require NO special permission**

---

## 2. Placeholders

RexTokenX provides PlaceholderAPI integration for displaying player token balances in various formats. All placeholders are cached for performance and automatically updated when tokens change.

### Requirements
- PlaceholderAPI plugin installed on your backend Spigot/Paper server.
- RexTokenX-Spigot plugin installed and connected to proxy.

### Available Placeholders

| Placeholder | Description | Example Output |
|------------|-------------|----------------|
| `%rextokenx_tokens%` | Raw token amount | `1500` |
| `%rextokenx_tokens_raw%` | Raw token amount (alias) | `1500` |
| `%rextokenx_tokens_formatted%` | Formatted with commas | `1,500` |
| `%rextokenx_tokens_short%` | Short format (K/M/B) | `1.5K` |

### Detailed Examples

#### %rextokenx_tokens% & %rextokenx_tokens_raw%
Returns the player's token balance as a plain number. Use cases: Simple displays, calculations, conditional formatting.

#### %rextokenx_tokens_formatted%
Returns tokens formatted with thousand separators (commas). Examples: `1,500`, `1,000,000`. Use cases: Scoreboards, Chat displays, GUIs, Holograms.

#### %rextokenx_tokens_short%
Returns tokens in abbreviated format. Examples: `1K`, `1.5M`, `2.5B`. Use cases: Compact displays, Leaderboards, Tab list, Action bars.

### Conditional Formatting Examples

#### Using DeluxeMenus
```yaml
item:
  material: "%rextokenx_tokens% >= 1000 ? DIAMOND : COAL%"
  display_name: "%rextokenx_tokens% >= 1000 ? &aRich Player : &cPoor Player%"
  lore:
    - "&7Balance: &e%rextokenx_tokens_formatted%"
```

### Performance Notes
- All placeholders are **cached** for 30 seconds.
- Cache is automatically **invalidated** when tokens change.
- **No database queries** are made for placeholder requests (they use proxy cache).

### API Usage
```java
String tokens = PlaceholderAPI.setPlaceholders(player, "%rextokenx_tokens%");
```

---

## 3. Standalone Mode

RexTokenX supports two primary operating modes, configurable in the Spigot `config.yml`.

### Mode Selection

```yaml
# standalone - No proxy required. Local database, commands, and shop.
# proxy      - Bridge mode. Connects to Velocity/BungeeCord.
mode: standalone
```

### Standalone Mode (Spigot Only)
- **Database**: Uses a local SQLite (`tokens.db`) or MySQL database.
- **Commands**: All commands (`/rtx`, `/tokens`, `/rtx give`, etc.) are handled locally by the Spigot plugin.
- **Permissions**: Permissions are checked locally using Bukkit's permission system (e.g., via LuckPerms on Spigot).
- **Placeholders**: PlaceholderAPI pulls data directly from the local database.
- **Shop**: Shop items and categories are loaded from the local `shop.yml`.

### Proxy/Bridge Mode
- **Communication**: Uses Plugin Messaging to sync with the Proxy.
- **Database**: Managed entirely by the Proxy.
- **Commands**: Commands are intercepted and handled by the Proxy. Spigot only handles GUI and Placeholder rendering.
- **Permissions**: Permissions **must** be set on the Proxy server (e.g., via LuckPerms on Velocity/Bungee).
- **Placeholders**: Data is synced from the Proxy to the Spigot cache.

---

**Copyright © 2026 RexSystems. Licensed under AGPL-3.0.**
