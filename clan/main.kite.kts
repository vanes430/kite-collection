@file:Repository("https://maven-central.storage-download.googleapis.com/maven2")
@file:Dependency("org.xerial:sqlite-jdbc:3.49.1.0")
@file:Import("state.kite.kts", "storage.kite.kts", "messages.kite.kts", "placeholder.kite.kts", "gui.kite.kts", "commands.kite.kts")

import clan.ClanState
import clan.ClanStorage
import clan.ClanMessages
import clan.ClanGui
import clan.ClanCommands
import clan.ClanPlaceholderExpansion
import clan.ClanListHolder
import clan.ClanConfirmHolder
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventPriority
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.persistence.PersistentDataType

var expansionRef: ClanPlaceholderExpansion? = null
var storageRef: ClanStorage? = null

onLoad {
    val state = ClanState(plugin)
    val storage = ClanStorage(state)
    val messages = ClanMessages(state)
    val gui = ClanGui(state, messages)
    val commands = ClanCommands(state, storage, messages, gui)
    storageRef = storage
    messages.ensureLoaded()
    storage.open()
    val expansion = ClanPlaceholderExpansion(state)
    expansionRef = expansion
    expansion.register()

    command("clan") {
        description = "Sistem clan"
        usage = "/clan <subcommand> [args]"
        execute { sender: CommandSender, args: Array<out String> ->
            try {
                commands.handleClanCommand(sender, args)
            } catch (e: Exception) {
                e.printStackTrace()
                messages.send(sender, "errors.internal")
            }
        }
        tabComplete { sender: CommandSender, args: Array<out String> ->
            return@tabComplete commands.tabCompleteClan(sender, args)
        }
    }

    on<InventoryClickEvent> { event ->
        val holder = event.inventory.holder
        if (holder is ClanConfirmHolder) {
            event.isCancelled = true
            val who = event.whoClicked
            if (who is Player) {
                val action = event.currentItem?.itemMeta?.persistentDataContainer
                    ?.get(state.clanConfirmKey(), PersistentDataType.STRING)
                val targetClan = state.clansById[holder.clanId]
                who.closeInventory()
                if (action == "yes" && targetClan != null) {
                    if (holder.purpose == "disband") {
                        commands.doDisband(who, targetClan)
                    } else {
                        commands.handleClanCommand(who, arrayOf("join", targetClan.name))
                    }
                } else if (action == "no") {
                    messages.send(
                        who,
                        if (holder.purpose == "disband") "disband-cancelled" else "clan-confirm-cancelled",
                    )
                }
            }
        } else if (holder is ClanListHolder) {
            event.isCancelled = true
            val who = event.whoClicked
            if (who is Player) {
                val pageAction = event.currentItem?.itemMeta?.persistentDataContainer
                    ?.get(state.clanPageKey(), PersistentDataType.STRING)
                if (pageAction != null) {
                    if (pageAction == "prev") {
                        gui.openClanMenu(who, holder.page - 1)
                    } else if (pageAction == "next") {
                        gui.openClanMenu(who, holder.page + 1)
                    }
                }
                val clanId = event.currentItem?.itemMeta?.persistentDataContainer
                    ?.get(state.clanIdKey(), PersistentDataType.INTEGER)
                if (clanId != null) {
                    val targetClan = state.clansById[clanId.toLong()]
                    if (targetClan != null) {
                        val uuid = who.uniqueId.toString()
                        val blocked = state.memberClan.containsKey(uuid) ||
                            state.requests[uuid]?.clanId == targetClan.id ||
                            targetClan.members.size >= state.MAX_MEMBERS
                        if (blocked) {
                            who.closeInventory()
                            commands.handleClanCommand(who, arrayOf("join", targetClan.name))
                        } else {
                            gui.openClanConfirm(who, targetClan)
                        }
                    }
                }
            }
        }
    }

    on<InventoryDragEvent> { event ->
        val holder = event.inventory.holder
        if (holder is ClanListHolder || holder is ClanConfirmHolder) {
            event.isCancelled = true
        }
    }

    on<EntityDamageByEntityEvent>(priority = EventPriority.HIGHEST) { event ->
        if (!event.isCancelled) {
            val victim = event.entity as? Player
            val attacker = when (val damager = event.damager) {
                is Player -> damager
                is Projectile -> damager.shooter as? Player
                else -> null
            }
            if (victim != null && attacker != null && attacker.uniqueId != victim.uniqueId) {
                val clanA = state.memberClan[attacker.uniqueId.toString()]
                val clanV = state.memberClan[victim.uniqueId.toString()]
                if (clanA != null && clanA === clanV && !clanA.friendlyFire) {
                    event.isCancelled = true
                }
            }
        }
    }
}

onUnload {
    expansionRef?.unregister()
    expansionRef = null
    storageRef?.close()
}
