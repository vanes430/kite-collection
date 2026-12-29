import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.event.EventPriority
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

val mm = MiniMessage.miniMessage()

onLoad {
    on<PlayerJoinEvent>(priority = EventPriority.HIGHEST) { event ->
        event.joinMessage(null)
        val p = event.player
        val isNew = !p.hasPlayedBefore()
        val msg = if (isNew) {
            "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ᴡᴇʟᴄᴏᴍᴇ</gold> <dark_gray>»</dark_gray> <white>Selamat datang</white> <aqua>${p.name}</aqua> <gray>untuk pertama kalinya!</gray>"
        } else {
            "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <green>+</green> <aqua>${p.name}</aqua> <gray>bergabung ke server.</gray>"
        }
        p.scheduler.runDelayed(plugin, {
            Bukkit.broadcast(mm.deserialize(msg))
        }, null, 10L)
    }

    on<PlayerQuitEvent>(priority = EventPriority.HIGHEST) { event ->
        event.quitMessage(null)
        val p = event.player
        val msg = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <red>-</red> <gray>${p.name} keluar dari server.</gray>"
        Bukkit.broadcast(mm.deserialize(msg))
    }
}
