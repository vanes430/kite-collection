package essentials

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class MsgModule {
    private val mm = MiniMessage.miniMessage()
    private val prefix = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ᴘᴍ</gold> <dark_gray>»</dark_gray> "
    private val lastReply = ConcurrentHashMap<UUID, UUID>()

    private fun send(sender: CommandSender, text: String) {
        sender.sendMessage(mm.deserialize("$prefix$text"))
    }

    private fun deliver(from: Player, to: Player, body: String) {
        lastReply[from.uniqueId] = to.uniqueId
        lastReply[to.uniqueId] = from.uniqueId
        val toSender = mm.deserialize("$prefix<gray>Ke</gray> <aqua>${to.name}</aqua><dark_gray>:</dark_gray> ")
            .append(Component.text(body, NamedTextColor.WHITE))
        val toTarget = mm.deserialize("$prefix<gray>Dari</gray> <aqua>${from.name}</aqua><dark_gray>:</dark_gray> ")
            .append(Component.text(body, NamedTextColor.WHITE))
        from.sendMessage(toSender)
        to.sendMessage(toTarget)
        to.playSound(to.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.3f)
    }

    fun msg(sender: CommandSender, args: Array<out String>) {
        if (args.size < 2) {
            send(sender, "<yellow>Penggunaan:</yellow> <white>/msg <pemain> <pesan></white>")
            return
        }
        val target = Bukkit.getPlayerExact(args[0])
        if (target == null || !target.isOnline) {
            send(sender, "<red>Pemain <white>${args[0]}</white> tidak ditemukan atau offline.</red>")
            return
        }
        if (sender is Player) {
            if (target.uniqueId == sender.uniqueId) {
                send(sender, "<red>Tidak bisa mengirim pesan ke diri sendiri.</red>")
                return
            }
            deliver(sender, target, args.drop(1).joinToString(" "))
        } else {
            val body = args.drop(1).joinToString(" ")
            val toSender = mm.deserialize("$prefix<gray>Ke</gray> <aqua>${target.name}</aqua><dark_gray>:</dark_gray> ")
                .append(Component.text(body, NamedTextColor.WHITE))
            val toTarget = mm.deserialize("$prefix<gray>Dari</gray> <gold>Console</gold><dark_gray>:</dark_gray> ")
                .append(Component.text(body, NamedTextColor.WHITE))
            sender.sendMessage(toSender)
            target.sendMessage(toTarget)
            target.playSound(target.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.3f)
        }
    }

    fun reply(sender: CommandSender, args: Array<out String>) {
        if (sender !is Player) {
            send(sender, "<red>Command ini hanya untuk pemain.</red>")
            return
        }
        if (args.isEmpty()) {
            send(sender, "<yellow>Penggunaan:</yellow> <white>/r <pesan></white>")
            return
        }
        val targetId = lastReply[sender.uniqueId]
        if (targetId == null) {
            send(sender, "<red>Belum ada pesan yang bisa dibalas.</red>")
            return
        }
        val target = Bukkit.getPlayer(targetId)
        if (target == null || !target.isOnline) {
            send(sender, "<red>Pemain tersebut sudah offline.</red>")
            return
        }
        deliver(sender, target, args.joinToString(" "))
    }

    fun tabPlayers(sender: CommandSender, args: Array<out String>): List<String> {
        if (args.size != 1) return emptyList()
        val p = args[0].lowercase()
        return Bukkit.getOnlinePlayers()
            .filter { it.name != sender.name && it.name.lowercase().startsWith(p) }
            .map { it.name }
    }

    fun clear() {
        lastReply.clear()
    }
}
