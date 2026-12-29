@file:Import("pages.kite.kts")

import lbpage.LbPageService
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender

onLoad {
    val service = LbPageService()

    // Default selalu alltime (dengan tag): reset sekarang, lalu sekali lagi setelah
    // FancyHolograms selesai meload hologram (antisipasi urutan enable plugin).
    try {
        service.resetAllToAlltime()
    } catch (e: Exception) {
        e.printStackTrace()
    }
    try {
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, { _ ->
            try {
                service.resetAllToAlltime()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, 100L)
    } catch (e: Exception) {
        e.printStackTrace()
    }

    command("lbpage") {
        description = "Ganti page hologram leaderboard (dipakai action klik allay NPC)"
        usage = "/lbpage <hologram> <next|prev>"
        execute { sender: CommandSender, args: Array<out String> ->
            try {
                service.handle(sender, args)
            } catch (e: Exception) {
                e.printStackTrace()
                sender.sendMessage("§cTerjadi error saat ganti page. Cek console.")
            }
        }
    }
}
