import java.util.Locale
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import me.ryanhamshire.GriefPrevention.GriefPrevention
import org.bukkit.OfflinePlayer
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.event.EventPriority
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.SkullMeta

class BuyClaimHolder : InventoryHolder {
    lateinit var inv: Inventory
    override fun getInventory(): Inventory = inv
}

val BUYCLAIM_MAX = 50000
val BUYCLAIM_PRICE_PER_BLOCK = 10L
val BUYCLAIM_SLOTS = mapOf(11 to 10, 13 to 100, 15 to 1000)

fun bcColor(text: String): Component =
    LegacyComponentSerializer.legacyAmpersand().deserialize(text).decoration(TextDecoration.ITALIC, false)

@Suppress("DEPRECATION")
fun bcEconomy(): Economy? =
    Bukkit.getServicesManager().getRegistration(Economy::class.java)?.provider

fun bcGp(): GriefPrevention? = GriefPrevention.instance

fun bcTotalBlocks(player: Player): Int? {
    val gp = bcGp() ?: return null
    return try {
        val data = gp.dataStore.getPlayerData(player.uniqueId)
        data.getAccruedClaimBlocks() + data.getBonusClaimBlocks() + gp.dataStore.getGroupBonusBlocks(player.uniqueId)
    } catch (e: Exception) {
        null
    }
}

fun bcNotify(player: Player, text: String) {
    player.sendMessage(bcColor(text))
}

fun bcOpen(player: Player) {
    val total = bcTotalBlocks(player)
    val eco = bcEconomy()
    val balance = eco?.getBalance(player) ?: 0.0
    val holder = BuyClaimHolder()
    val inv = Bukkit.createInventory(holder, 27, bcColor("&b&lʙᴜʏ ᴄʟᴀɪᴍ"))
    holder.inv = inv
    for ((slot, amount) in BUYCLAIM_SLOTS) {
        val price = amount.toLong() * BUYCLAIM_PRICE_PER_BLOCK
        val material = when (amount) {
            10 -> Material.GOLD_NUGGET
            100 -> Material.GOLD_INGOT
            else -> Material.GOLD_BLOCK
        }
        val item = ItemStack(material)
        val meta = item.itemMeta
        meta.displayName(bcColor("&e&l+$amount ᴄʟᴀɪᴍ ʙʟᴏᴄᴋꜱ").decoration(TextDecoration.ITALIC, false))
        val lore = mutableListOf(
            bcColor("&7Harga: &6$price &7balance"),
            bcColor("&7Harga per blok: &f$BUYCLAIM_PRICE_PER_BLOCK"),
            bcColor("&7Blok claim kamu: &f${total ?: 0}&7/&f$BUYCLAIM_MAX"),
            bcColor("&7Saldo kamu: &a$balance"),
            bcColor(""),
            bcColor("&eKlik untuk membeli"),
        )
        meta.lore(lore)
        item.itemMeta = meta
        inv.setItem(slot, item)
    }

    // Bottom-right: profil pemain (head + jumlah claim & money)
    val profile = ItemStack(Material.PLAYER_HEAD)
    val profileMeta = profile.itemMeta as SkullMeta
    profileMeta.owningPlayer = player
    profileMeta.displayName(bcColor("&e&lᴘʀᴏꜰɪʟ &f${player.name}").decoration(TextDecoration.ITALIC, false))
    val moneyText = eco?.format(balance) ?: "$$balance"
    profileMeta.lore(listOf(
        bcColor("&7Claim: &f${total ?: 0} &8(&a${bcFormatCompact(total ?: 0)}&8)"),
        bcColor("&7Money: &a$moneyText"),
    ))
    profile.itemMeta = profileMeta
    inv.setItem(26, profile)
    player.openInventory(inv)
}

fun bcBuy(player: Player, amount: Int) {
    val gp = bcGp()
    if (gp == null) {
        bcNotify(player, "&cGriefPrevention tidak aktif.")
        return
    }
    val eco = bcEconomy()
    if (eco == null) {
        bcNotify(player, "&cSistem ekonomi tidak aktif.")
        return
    }
    val price = amount.toLong() * BUYCLAIM_PRICE_PER_BLOCK
    val data = gp.dataStore.getPlayerData(player.uniqueId)
    val total = data.getAccruedClaimBlocks() + data.getBonusClaimBlocks() + gp.dataStore.getGroupBonusBlocks(player.uniqueId)
    if (total + amount > BUYCLAIM_MAX) {
        player.playSound(player.location, "entity.villager.no", 1f, 1f)
        bcNotify(player, "&cGagal! Total claim block maksimal $BUYCLAIM_MAX. Sisa yang bisa dibeli: ${(BUYCLAIM_MAX - total).coerceAtLeast(0)}")
        return
    }
    val balance = eco.getBalance(player)
    if (balance < price) {
        player.playSound(player.location, "entity.villager.no", 1f, 1f)
        bcNotify(player, "&cUang kamu tidak cukup! Butuh &6$price &cbalance, saldo kamu &a$balance&c.")
        return
    }
    val result = eco.withdrawPlayer(player, price.toDouble())
    if (result == null || !result.transactionSuccess()) {
        player.playSound(player.location, "entity.villager.no", 1f, 1f)
        bcNotify(player, "&cGagal memotong saldo! Coba lagi.")
        return
    }
    val ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "adjustbonusclaimblocks ${player.name} $amount")
    if (!ok) {
        eco.depositPlayer(player, price.toDouble())
        player.playSound(player.location, "entity.villager.no", 1f, 1f)
        bcNotify(player, "&cGagal menambah claim block! Saldo dikembalikan.")
        return
    }
    player.playSound(player.location, "entity.player.levelup", 1f, 1f)
    bcNotify(player, "&aBerhasil membeli &e+$amount &aclaim block dengan harga &6$price &abalance! Total: ${total + amount}/$BUYCLAIM_MAX")
}


fun bcFormatCompact(value: Int): String {
    fun oneDecimal(d: Double): String {
        val s = String.format(Locale.US, "%.1f", d)
        return if (s.endsWith(".0")) s.dropLast(2) else s
    }
    return when {
        value >= 1_000_000_000 -> oneDecimal(value / 1_000_000_000.0) + "B"
        value >= 1_000_000 -> oneDecimal(value / 1_000_000.0) + "M"
        value >= 1_000 -> oneDecimal(value / 1_000.0) + "K"
        else -> value.toString()
    }
}

var claimBlocksExpansion: ClaimBlocksExpansion? = null

class ClaimBlocksExpansion : PlaceholderExpansion() {
    override fun getIdentifier(): String = "claimblocks"
    override fun getAuthor(): String = "KiteBuyClaim"
    override fun getVersion(): String = "1.0"
    override fun persist(): Boolean = true

    override fun onRequest(player: OfflinePlayer?, params: String): String {
        val online = player?.player ?: return "0"
        val total = bcTotalBlocks(online) ?: 0
        return when (params.lowercase()) {
            "total", "formatted" -> bcFormatCompact(total)
            "raw" -> total.toString()
            else -> ""
        }
    }
}

onLoad {
    val expansion = ClaimBlocksExpansion()
    claimBlocksExpansion = expansion
    expansion.register()
    command("buyclaim") {
        description = "Beli claim block"
        usage = "/buyclaim"
        execute { sender: CommandSender, args: Array<out String> ->
            if (sender is Player) {
                bcOpen(sender)
            } else {
                sender.sendMessage(bcColor("&cCommand ini hanya untuk pemain."))
            }
        }
    }

    on<InventoryClickEvent>(priority = EventPriority.HIGHEST) { event ->
        if (event.inventory.holder is BuyClaimHolder) {
            event.isCancelled = true
            val who = event.whoClicked
            if (who is Player) {
                val amount = BUYCLAIM_SLOTS[event.rawSlot]
                if (amount != null) {
                    bcBuy(who, amount)
                    bcOpen(who)
                }
            }
        }
    }

    on<InventoryDragEvent> { event ->
        if (event.inventory.holder is BuyClaimHolder) {
            event.isCancelled = true
        }
    }
}

onUnload {
    claimBlocksExpansion?.unregister()
    claimBlocksExpansion = null
}
