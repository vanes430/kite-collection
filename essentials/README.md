# Kite Script: `essentials`

Paket multi-file pengganti fitur utama Essentials dengan gaya **`ɴᴇʀᴠᴀsᴍᴘ ┃ <service> » `**.
Reload: **`/kite reload essentials`**.

## Struktur File

| File | Class | Command / Event |
|---|---|---|
| `main.kite.kts` | — | Import, lifecycle (`onLoad`/`onUnload`), registrasi command & listener |
| `broadcast.kite.kts` | `BroadcastModule` | `/broadcast <pesan>`, `/bc <pesan>` (chat box + title/subtitle + legacy/MiniMessage) |
| `tpa.kite.kts` | `TpaModule` | `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny` (zero-scheduler, LIFO queue, 30s timeout) |
| `msg.kite.kts` | `MsgModule` | `/msg <pemain> <pesan>`, `/r <pesan>` (zero-scheduler reply map, console one-way) |
| `pay.kite.kts` | `PayModule` | `/pay <pemain> <jumlah>` (Vault, support suffix `k/m/b`) |
| `baltop.kite.kts` | `BaltopModule` | `/balance` (`/bal`), `/baltop` (GUI 6×9 paginated + lazy cache 60s) |
| `home.kite.kts` | `HomeModule` | `/sethome <nama>`, `/home [nama]`, `/delhome <nama>` (SQLite `homes.db`, GUI 3×9 Bed, limit +3/rank) |
| `spawn.kite.kts` | `SpawnModule` | `/spawn`, `/setrespawn <spawn\|nama-home>`, `PlayerJoinEvent`, `PlayerRespawnEvent` |
