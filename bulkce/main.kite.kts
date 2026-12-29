@file:Import("gui.kite.kts")

import bulkce.BulkCeGui
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent

onLoad {
    val gui = BulkCeGui()

    command("bulkce") {
        description = "Beli enchantment book (right-click) secara massal dengan EXP"
        usage = "/bulkce"
        execute { sender: CommandSender, args: Array<out String> ->
            try {
                if (sender is Player) {
                    gui.openMain(sender)
                } else {
                    sender.sendMessage("§cCommand ini hanya untuk pemain.")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                sender.sendMessage("§cTerjadi error. Cek console.")
            }
        }
    }

    on<InventoryClickEvent> { event ->
        try {
            gui.handleClick(event)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    on<InventoryDragEvent> { event ->
        try {
            gui.handleDrag(event)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
