package clan

import java.text.SimpleDateFormat
import java.util.Date
import java.util.UUID
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.persistence.PersistentDataType

class ClanGui(private val state: ClanState, private val messages: ClanMessages) {

    private fun msgComp(key: String, vararg pairs: Pair<String, String>) = messages.comp(key, *pairs)
    private fun msgRaw(key: String) = messages.raw(key)
    private fun parseColored(text: String) = messages.parseColored(text)
    private fun sendMsg(sender: CommandSender, key: String, vararg pairs: Pair<String, String>) = messages.send(sender, key, *pairs)

    fun openClanMenu(player: Player, page: Int = 0) {
        val all = state.clansById.values.sortedBy { it.name.lowercase() }
        if (all.isEmpty()) {
            sendMsg(player, "list-empty")
            sendMsg(player, "clan-menu-empty-hint")
            return
        }
        val perPage = 36
        val totalPages = ((all.size + perPage - 1) / perPage).coerceAtLeast(1)
        val currentPage = page.coerceIn(0, totalPages - 1)
        val holder = ClanListHolder(currentPage)
        val inv = Bukkit.createInventory(holder, 45, msgComp("clan-menu-title"))
        holder.inv = inv
        val key = state.clanIdKey()
        val pageKey = state.clanPageKey()
        val uuid = player.uniqueId.toString()
        all.drop(currentPage * perPage).take(perPage).forEachIndexed { idx, clan ->
            val item = ItemStack(Material.PLAYER_HEAD)
            val meta = item.itemMeta as SkullMeta
            val leaderOffline = Bukkit.getOfflinePlayer(UUID.fromString(clan.leaderUuid))
            meta.owningPlayer = leaderOffline
            val leaderName = clan.members[clan.leaderUuid]?.name
                ?: leaderOffline.name
                ?: clan.leaderUuid
            val created = SimpleDateFormat("yyyy-MM-dd").format(Date(clan.createdAt))
            val displayName = if (clan.prefix.isNullOrBlank()) {
                Component.text(clan.name)
                    .color(net.kyori.adventure.text.format.NamedTextColor.GOLD)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, true)
            } else {
                parseColored(clan.prefix!!)
            }
            meta.displayName(displayName.decoration(TextDecoration.ITALIC, false))
            val lore = mutableListOf<Component>()
            lore.add(msgComp("clan-menu-name", "clan" to clan.name))
            lore.add(msgComp("clan-menu-leader", "leader" to leaderName))
            lore.add(
                msgComp(
                    "clan-menu-members",
                    "count" to clan.members.size.toString(), "max" to state.MAX_MEMBERS.toString(),
                )
            )
            lore.add(msgComp("clan-menu-created", "created" to created))
            val invite = state.invites[uuid]
            val request = state.requests[uuid]
            when {
                invite != null && invite.clanId == clan.id ->
                    lore.add(msgComp("clan-menu-invited"))
                request != null && request.clanId == clan.id ->
                    lore.add(msgComp("clan-menu-pending"))
                clan.members.size >= state.MAX_MEMBERS ->
                    lore.add(msgComp("clan-menu-full"))
                else ->
                    lore.add(msgComp("clan-menu-join-hint"))
            }
            meta.lore(lore.map { it.decoration(TextDecoration.ITALIC, false) })
            meta.persistentDataContainer.set(key, PersistentDataType.INTEGER, clan.id.toInt())
            item.itemMeta = meta
            inv.setItem(idx, item)
        }
        if (currentPage > 0) {
            val prev = ItemStack(Material.ARROW)
            val pm = prev.itemMeta
            pm.displayName(msgComp("clan-menu-prev"))
            pm.persistentDataContainer.set(pageKey, PersistentDataType.STRING, "prev")
            prev.itemMeta = pm
            inv.setItem(36, prev)
        }
        val indicator = ItemStack(Material.PAPER)
        val im = indicator.itemMeta
        im.displayName(
            msgComp(
                "clan-menu-page",
                "page" to (currentPage + 1).toString(), "total" to totalPages.toString(),
            )
        )
        im.lore(listOf(msgComp("clan-menu-total", "count" to all.size.toString())))
        indicator.itemMeta = im
        inv.setItem(40, indicator)
        if (currentPage < totalPages - 1) {
            val next = ItemStack(Material.ARROW)
            val nm = next.itemMeta
            nm.displayName(msgComp("clan-menu-next"))
            nm.persistentDataContainer.set(pageKey, PersistentDataType.STRING, "next")
            next.itemMeta = nm
            inv.setItem(44, next)
        }
        player.openInventory(inv)
    }


    fun openClanConfirm(player: Player, clan: Clan) {
        val holder = ClanConfirmHolder(clan.id)
        val inv = Bukkit.createInventory(holder, 27, msgComp("clan-confirm-title", "clan" to clan.name))
        holder.inv = inv
        val key = state.clanConfirmKey()
        val yes = ItemStack(Material.GREEN_DYE)
        val yesMeta = yes.itemMeta
        yesMeta.displayName(msgComp("clan-confirm-yes").decoration(TextDecoration.ITALIC, false))
        yesMeta.lore(listOf(msgComp("clan-menu-name", "clan" to clan.name).decoration(TextDecoration.ITALIC, false)))
        yesMeta.persistentDataContainer.set(key, PersistentDataType.STRING, "yes")
        yes.itemMeta = yesMeta
        inv.setItem(11, yes)
        val no = ItemStack(Material.RED_DYE)
        val noMeta = no.itemMeta
        noMeta.displayName(msgComp("clan-confirm-no").decoration(TextDecoration.ITALIC, false))
        noMeta.lore(listOf(msgComp("clan-menu-name", "clan" to clan.name).decoration(TextDecoration.ITALIC, false)))
        noMeta.persistentDataContainer.set(key, PersistentDataType.STRING, "no")
        no.itemMeta = noMeta
        inv.setItem(15, no)
        player.openInventory(inv)
    }


    fun openDisbandConfirm(player: Player, clan: Clan) {
        val holder = ClanConfirmHolder(clan.id, "disband")
        val inv = Bukkit.createInventory(holder, 27, msgComp("clan-disband-title", "clan" to clan.name))
        holder.inv = inv
        val key = state.clanConfirmKey()
        val yes = ItemStack(Material.GREEN_DYE)
        val yesMeta = yes.itemMeta
        yesMeta.displayName(msgComp("clan-confirm-yes").decoration(TextDecoration.ITALIC, false))
        yesMeta.lore(listOf(msgComp("clan-menu-name", "clan" to clan.name).decoration(TextDecoration.ITALIC, false)))
        yesMeta.persistentDataContainer.set(key, PersistentDataType.STRING, "yes")
        yes.itemMeta = yesMeta
        inv.setItem(11, yes)
        val no = ItemStack(Material.RED_DYE)
        val noMeta = no.itemMeta
        noMeta.displayName(msgComp("clan-confirm-no").decoration(TextDecoration.ITALIC, false))
        noMeta.lore(listOf(msgComp("clan-menu-name", "clan" to clan.name).decoration(TextDecoration.ITALIC, false)))
        noMeta.persistentDataContainer.set(key, PersistentDataType.STRING, "no")
        no.itemMeta = noMeta
        inv.setItem(15, no)
        player.openInventory(inv)
    }


    }

class ClanListHolder(var page: Int = 0) : InventoryHolder {
    lateinit var inv: Inventory
    override fun getInventory(): Inventory = inv
}

class ClanConfirmHolder(val clanId: Long, val purpose: String = "join") : InventoryHolder {
    lateinit var inv: Inventory
    override fun getInventory(): Inventory = inv
}
