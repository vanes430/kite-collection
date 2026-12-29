@file:Suppress("DEPRECATION")

package essentials

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.MiniMessage
import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.OfflinePlayer
import org.bukkit.Statistic
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.SkullMeta

class BaltopHolder(val page: Int, val totalPages: Int) : InventoryHolder {
    lateinit var inv: Inventory
    override fun getInventory(): Inventory = inv
}

class BaltopModule {
    private val mm = MiniMessage.miniMessage()
    private val prefix = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ʙᴀʟᴛᴏᴘ</gold> <dark_gray>»</dark_gray> "
    private val perPage = 45
    private val cacheTtlMs = 60_000L
    private var cacheEntries: List<Triple<OfflinePlayer, Double, String>> = emptyList()
    private var cacheTimeMs: Long = 0L

    private fun text(mini: String): Component =
        mm.deserialize(mini).decoration(TextDecoration.ITALIC, false)

    private fun eco(): Economy? =
        Bukkit.getServicesManager().getRegistration(Economy::class.java)?.provider

    private fun fmtMoney(amount: Double): String = when {
        amount >= 1_000_000_000 -> String.format("$%.2fB", amount / 1_000_000_000.0)
        amount >= 1_000_000 -> String.format("$%.2fM", amount / 1_000_000.0)
        amount >= 1_000 -> String.format("$%.2fK", amount / 1_000.0)
        else -> String.format("$%.0f", amount)
    }

    private fun fmtPlaytime(p: OfflinePlayer): String = try {
        val totalSec = p.getStatistic(Statistic.PLAY_ONE_MINUTE).toLong() / 20L
        val days = totalSec / 86400L
        val hours = (totalSec % 86400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        when {
            days > 0 -> "${days}d ${hours}h ${mins}m"
            hours > 0 -> "${hours}h ${mins}m"
            else -> "${mins}m"
        }
    } catch (_: Exception) {
        "0m"
    }

    private fun getCachedTop(e: Economy): List<Triple<OfflinePlayer, Double, String>> {
        val now = System.currentTimeMillis()
        if (cacheEntries.isEmpty() || now - cacheTimeMs > cacheTtlMs) {
            cacheEntries = Bukkit.getOfflinePlayers()
                .filter { !it.name.isNullOrBlank() }
                .map { Triple(it, e.getBalance(it), fmtPlaytime(it)) }
                .sortedByDescending { it.second }
            cacheTimeMs = now
        }
        return cacheEntries
    }

    fun balance(sender: CommandSender) {
        if (sender !is Player) {
            sender.sendMessage(mm.deserialize("$prefix<red>Command ini hanya untuk pemain.</red>"))
            return
        }
        val e = eco()
        if (e == null) {
            sender.sendMessage(mm.deserialize("$prefix<red>Sistem ekonomi (Vault) belum siap.</red>"))
            return
        }
        sender.sendMessage(
            mm.deserialize("<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ʙᴀʟᴀɴᴄᴇ</gold> <dark_gray>»</dark_gray> <gray>Saldo kamu:</gray> <green>${fmtMoney(e.getBalance(sender))}</green>")
        )
    }

    fun openGui(player: Player, requestedPage: Int = 1) {
        val e = eco()
        if (e == null) {
            player.sendMessage(mm.deserialize("$prefix<red>Sistem ekonomi (Vault) belum siap.</red>"))
            return
        }
        val all = getCachedTop(e)
        val totalPages = maxOf(1, (all.size + perPage - 1) / perPage)
        val page = requestedPage.coerceIn(1, totalPages)
        val start = (page - 1) * perPage
        val slice = all.drop(start).take(perPage)

        val holder = BaltopHolder(page, totalPages)
        val inv = Bukkit.createInventory(
            holder,
            54,
            mm.deserialize("<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <dark_gray>ʙᴀʟᴛᴏᴘ ($page/$totalPages)</dark_gray>")
        )
        holder.inv = inv

        slice.forEachIndexed { idx, (off, bal, pt) ->
            val item = ItemStack(Material.PLAYER_HEAD)
            val meta = item.itemMeta as SkullMeta
            meta.owningPlayer = off
            val rank = start + idx + 1
            val name = off.name ?: "Unknown"
            val rankColor = when (rank) {
                1 -> "<gold><bold>"
                2 -> "<white><bold>"
                3 -> "<#CD7F32><bold>"
                else -> "<yellow>"
            }
            meta.displayName(text("$rankColor#$rank <aqua>$name</aqua>"))
            meta.lore(listOf(text("<gray>Uang:</gray> <green>${fmtMoney(bal)}</green>"), text("<gray>Playtime:</gray> <white>$pt</white>")))
            item.itemMeta = meta
            inv.setItem(idx, item)
        }

        val myRank = all.indexOfFirst { it.first.uniqueId == player.uniqueId }.let { if (it >= 0) "#${it + 1}" else "-" }
        val myHead = ItemStack(Material.PLAYER_HEAD)
        val myMeta = myHead.itemMeta as SkullMeta
        myMeta.owningPlayer = player
        myMeta.displayName(text("<aqua><bold>Profil Kamu</bold></aqua>"))
        myMeta.lore(
            listOf(
                text("<gray>Peringkat:</gray> <gold>$myRank</gold>"),
                text("<gray>Uang:</gray> <green>${fmtMoney(e.getBalance(player))}</green>"),
                text("<gray>Playtime:</gray> <white>${fmtPlaytime(player)}</white>")
            )
        )
        myHead.itemMeta = myMeta
        inv.setItem(45, myHead)

        if (page > 1) {
            val prev = ItemStack(Material.ARROW)
            val pm = prev.itemMeta
            pm.displayName(text("<yellow>◀ Halaman Sebelumnya</yellow>"))
            prev.itemMeta = pm
            inv.setItem(48, prev)
        }
        val pageItem = ItemStack(Material.PAPER)
        val pgm = pageItem.itemMeta
        pgm.displayName(text("<white>Halaman <aqua>$page</aqua>/<aqua>$totalPages</aqua></white>"))
        pageItem.itemMeta = pgm
        inv.setItem(49, pageItem)

        if (page < totalPages) {
            val next = ItemStack(Material.ARROW)
            val nm = next.itemMeta
            nm.displayName(text("<yellow>Halaman Berikutnya ▶</yellow>"))
            next.itemMeta = nm
            inv.setItem(50, next)
        }
        player.openInventory(inv)
    }
}
