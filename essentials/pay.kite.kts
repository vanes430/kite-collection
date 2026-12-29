@file:Suppress("DEPRECATION")

package essentials

import net.kyori.adventure.text.minimessage.MiniMessage
import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class PayModule {
    private val mm = MiniMessage.miniMessage()
    private val prefix = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ᴘᴀʏ</gold> <dark_gray>»</dark_gray> "

    private fun send(sender: CommandSender, text: String) {
        sender.sendMessage(mm.deserialize("$prefix$text"))
    }

    private fun eco(): Economy? =
        Bukkit.getServicesManager().getRegistration(Economy::class.java)?.provider

    private fun parseAmount(raw: String): Double? {
        val s = raw.lowercase().replace(",", "").replace("$", "").trim()
        val mult = when {
            s.endsWith("b") -> 1_000_000_000.0
            s.endsWith("m") -> 1_000_000.0
            s.endsWith("k") -> 1_000.0
            else -> 1.0
        }
        val numStr = if (mult > 1.0) s.dropLast(1) else s
        val num = numStr.toDoubleOrNull() ?: return null
        if (!num.isFinite() || num <= 0.0) return null
        return num * mult
    }

    private fun fmt(amount: Double): String = when {
        amount >= 1_000_000_000 -> String.format("$%.2fB", amount / 1_000_000_000.0)
        amount >= 1_000_000 -> String.format("$%.2fM", amount / 1_000_000.0)
        amount >= 1_000 -> String.format("$%.2fK", amount / 1_000.0)
        else -> String.format("$%.0f", amount)
    }

    fun pay(sender: CommandSender, args: Array<out String>) {
        if (sender !is Player) {
            send(sender, "<red>Command ini hanya untuk pemain.</red>")
            return
        }
        if (args.size < 2) {
            send(sender, "<yellow>Penggunaan:</yellow> <white>/pay <pemain> <jumlah></white>")
            return
        }
        val e = eco()
        if (e == null) {
            send(sender, "<red>Sistem ekonomi (Vault) belum siap.</red>")
            return
        }
        val target = Bukkit.getPlayerExact(args[0])
        if (target == null || !target.isOnline) {
            send(sender, "<red>Pemain <white>${args[0]}</white> tidak ditemukan atau offline.</red>")
            return
        }
        if (target.uniqueId == sender.uniqueId) {
            send(sender, "<red>Tidak bisa transfer ke diri sendiri.</red>")
            return
        }
        val amount = parseAmount(args[1])
        if (amount == null) {
            send(sender, "<red>Jumlah tidak valid.</red>")
            return
        }
        if (e.getBalance(sender) < amount) {
            send(sender, "<red>Saldo kamu tidak cukup.</red>")
            sender.playSound(sender.location, Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f)
            return
        }
        val wr = e.withdrawPlayer(sender, amount)
        if (!wr.transactionSuccess()) {
            send(sender, "<red>Transaksi gagal: ${wr.errorMessage}</red>")
            return
        }
        val dr = e.depositPlayer(target, amount)
        if (!dr.transactionSuccess()) {
            e.depositPlayer(sender, amount)
            send(sender, "<red>Transaksi gagal, saldo dikembalikan.</red>")
            return
        }
        val formatted = fmt(amount)
        send(sender, "<green>Berhasil mengirim <white>$formatted</white> ke <aqua>${target.name}</aqua>!</green>")
        send(target, "<green>Kamu menerima <white>$formatted</white> dari <aqua>${sender.name}</aqua>!</green>")
        sender.playSound(sender.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.1f)
        target.playSound(target.location, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f)
    }

    fun tabPlayers(sender: CommandSender, args: Array<out String>): List<String> {
        if (args.size != 1) return emptyList()
        val p = args[0].lowercase()
        return Bukkit.getOnlinePlayers()
            .filter { it.name != sender.name && it.name.lowercase().startsWith(p) }
            .map { it.name }
    }
}
