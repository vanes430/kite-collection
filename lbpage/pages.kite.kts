package lbpage

import de.oliver.fancyholograms.FancyHolograms
import de.oliver.fancyholograms.api.data.TextHologramData
import java.util.concurrent.ConcurrentHashMap
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class LbPageService {

    // excluded: leaderboard_playtime (tetap alltime statis tanpa paging, keputusan owner)
    private val boards = mapOf(
        "leaderboard_coins" to "coinsengine_balance_raw_coins",
        "leaderboard_kills" to "statistic_player_kills",
        "leaderboard_death" to "statistic_deaths",
        "leaderboard_mineblock" to "statistic_mine_block",
        "leaderboard_vote" to "pinataparty_votes_total",
    )

    private val types = listOf("alltime", "weekly", "monthly")
    private val current = ConcurrentHashMap<String, Int>()

    fun handle(sender: CommandSender, args: Array<out String>) {
        // console-only: dipanggil dari action console_command allay, bukan dari pemain
        if (sender is Player) {
            sender.sendMessage("§c/lbpage hanya dari console (klik allay leaderboard).")
            return
        }

        if (args.size < 2) {
            sender.sendMessage("§cUsage: /lbpage <hologram> <next|prev>")
            return
        }

        val name = args[0]
        val board = boards[name] ?: run {
            sender.sendMessage("§cHologram '$name' tidak mendukung paging.")
            return
        }

        val dir = when (args[1].lowercase()) {
            "next" -> 1
            "prev" -> -1
            else -> {
                sender.sendMessage("§cArgumen harus next/prev.")
                return
            }
        }

        val plugin = FancyHolograms.get()
        val holo = plugin.hologramManager.getHologram(name).orElse(null) ?: run {
            sender.sendMessage("§cHologram '$name' tidak ditemukan.")
            return
        }
        val data = holo.data as? TextHologramData ?: run {
            sender.sendMessage("§cHologram '$name' bukan text hologram.")
            return
        }

        val idx = synchronized(current) {
            val nextIdx = Math.floorMod((current[name] ?: 0) + dir, types.size)
            current[name] = nextIdx
            nextIdx
        }
        val type = types[idx]

        // judul dipertahankan dari teks hologram saat ini (baris pertama)
        val title = data.text.firstOrNull()?.takeIf { it.isNotBlank() } ?: name
        data.text = buildLines(title, board, type)
        plugin.hologramStorage.save(holo)

        sender.sendMessage("lbpage: $name — $type")
    }

    private fun buildLines(title: String, board: String, type: String): List<String> {
        val lines = mutableListOf(title, "<white>[$type]</white>")
        for (n in 1..10) {
            lines.add(
                "<yellow>#$n</yellow> <white>%ajlb_lb_${board}_${n}_${type}_name%</white> " +
                    "<dark_gray>-</dark_gray> <green>%ajlb_lb_${board}_${n}_${type}_value_formatted%</green>"
            )
        }
        return lines
    }

    // Default setelah restart selalu alltime (dengan tag). State page hanya di memori,
    // jadi teks page terakhir di file tidak dipertahankan lintas restart.
    fun resetAllToAlltime() {
        val plugin = FancyHolograms.get() ?: return
        for ((name, board) in boards) {
            val holo = plugin.hologramManager.getHologram(name).orElse(null) ?: continue
            val data = holo.data as? TextHologramData ?: continue
            val title = data.text.firstOrNull()?.takeIf { it.isNotBlank() } ?: name
            data.text = buildLines(title, board, "alltime")
            plugin.hologramStorage.save(holo)
        }
        synchronized(current) { current.clear() }
    }
}
