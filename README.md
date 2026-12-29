# Kite Scripts — NervaSMP

Daftar script aktif di `plugins/Kite/scripts/`.

## Pengganti Essentials (Single-file)

| Script | Command | Storage | Reload |
|---|---|---|---|
| `broadcast.kite.kts` | `/broadcast <pesan>`, `/bc <pesan>` | Memori (stateless) | `/kite reload broadcast` |
| `tpa.kite.kts` | `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny` | Memori (LIFO, 30s timeout, zero-scheduler) | `/kite reload tpa` |
| `msg.kite.kts` | `/msg <pemain> <pesan>`, `/r <pesan>` | Memori (reply map, zero-scheduler; console one-way) | `/kite reload msg` |
| `pay.kite.kts` | `/pay <pemain> <jumlah>` | Vault | `/kite reload pay` |
| `baltop.kite.kts` | `/balance` (`/bal`), `/baltop` (`/balancetop`) | Vault + lazy cache 60s (zero-scheduler) | `/kite reload baltop` |
| `home.kite.kts` | `/sethome <nama>`, `/home [nama]`, `/delhome <nama>` | SQLite `plugins/Kite/data/home/homes.db` | `/kite reload home` |
| `spawn.kite.kts` | `/spawn`, `/setrespawn <spawn\|nama-home>` | `plugins/Kite/data/spawn/respawn_prefs.txt` + `homes.db` | `/kite reload spawn` |

## Fitur Custom Lainnya

| Script / Folder | Fungsi | Reload |
|---|---|---|
| `autorespawn.kite.kts` | Auto-respawn instan (skip death screen tanpa cancel `PlayerDeathEvent`, 1 tick via `EntityScheduler`) | `/kite reload autorespawn` |
| `joinquit.kite.kts` | Pesan join, new player, dan quit custom style NervaSMP (mengosongkan pesan default tanpa cancel event) | `/kite reload joinquit` |
| `autobroadcast.kite.kts` | Auto broadcast FIFO tiap 2 menit dari `data/autobroadcast/messages.yml` | `/kite reload autobroadcast` |
| `pwarpbroadcast.kite.kts` | `/pwarpannounce <create\|tp> <pemain> <nama>` (console-only: create = chat + title + sound, tp = chat only) | `/kite reload pwarpbroadcast` |
| `buyclaim.kite.kts` | `/buyclaim` GUI + PlaceholderAPI `%claimblocks_*%` | `/kite reload buyclaim` |
| `clan/` | Sistem clan lengkap (SQLite, GUI, PAPI `%clan_*%`) | `/kite reload clan` |
| `chatformatter/` | Formatter chat (`AsyncChatEvent`) | `/kite reload chatformatter` |
| `lbpage/` | Paging leaderboard FancyHolograms (`lbpage` console-only) | `/kite reload lbpage` |
| `bulkce/` | `/bulkce` GUI beli buku AE massal | `/kite reload bulkce` |

## Permission Home per Rank (LuckPerms)

- `default` (Member): `nerva.home.3` (3 home)
- `epic`: `nerva.home.6` (6 home)
- `legend`: `nerva.home.9` (9 home)
- `mythic`: `nerva.home.12` (12 home)
- `glory`: `nerva.home.15` (15 home)

## Catatan

- Semua file yang dibuat manual harus `chown pterodactyl:pterodactyl`.
- Semua command di atas sudah memakai prefix konsisten **`ɴᴇʀᴠᴀsᴍᴘ ┃ <service> » `**.
- World whitelist `/sethome`: `world`, `world_nether`, `world_the_end`.
