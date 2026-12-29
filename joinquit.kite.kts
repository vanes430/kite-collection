import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.FireworkEffect
import org.bukkit.entity.Firework
import org.bukkit.event.EventPriority
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

val mm = MiniMessage.miniMessage()

val fireworkEffects = listOf(
    FireworkEffect.builder().with(FireworkEffect.Type.BALL).withColor(Color.AQUA, Color.WHITE).flicker(true).build(),
    FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.YELLOW, Color.ORANGE).trail(true).build(),
    FireworkEffect.builder().with(FireworkEffect.Type.STAR).withColor(Color.LIME, Color.GREEN).flicker(true).build(),
    FireworkEffect.builder().with(FireworkEffect.Type.BURST).withColor(Color.FUCHSIA, Color.PURPLE).trail(true).build(),
    FireworkEffect.builder().with(FireworkEffect.Type.CREEPER).withColor(Color.RED, Color.YELLOW).flicker(true).trail(true).build()
)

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

        if (isNew) {
            fireworkEffects.forEachIndexed { idx, effect ->
                val delay = (idx + 1) * 20L
                p.scheduler.runDelayed(plugin, {
                    if (p.isOnline) {
                        val loc = p.location.clone().add((idx - 2) * 0.6, 0.5, ((idx % 2) - 0.5) * 0.8)
                        val fw = p.world.spawn(loc, Firework::class.java)
                        val meta = fw.fireworkMeta
                        meta.addEffect(effect)
                        meta.power = 1
                        fw.fireworkMeta = meta
                    }
                }, null, delay)
            }
        }
    }

    on<PlayerQuitEvent>(priority = EventPriority.HIGHEST) { event ->
        event.quitMessage(null)
        val p = event.player
        val msg = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <red>-</red> <gray>${p.name} keluar dari server.</gray>"
        Bukkit.broadcast(mm.deserialize(msg))
    }
}
