import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File

val mm = MiniMessage.miniMessage()
val dataFile = File(plugin.dataFolder, "data/autobroadcast/messages.yml")

var prefix = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ɪɴꜰᴏ</gold> <dark_gray>»</dark_gray> "
var intervalSeconds = 120L
var messages: List<String> = emptyList()
var fifoIndex = 0
var task: ScheduledTask? = null

fun loadMessages() {
    if (!dataFile.exists()) return
    val yaml = YamlConfiguration.loadConfiguration(dataFile)
    prefix = yaml.getString("prefix", prefix) ?: prefix
    intervalSeconds = yaml.getLong("interval-seconds", 120L).coerceAtLeast(10L)
    messages = yaml.getStringList("messages").filter { it.isNotBlank() }
    fifoIndex = 0
}

onLoad {
    loadMessages()
    val intervalTicks = intervalSeconds * 20L
    task = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, {
        if (messages.isEmpty()) return@runAtFixedRate
        if (Bukkit.getOnlinePlayers().isEmpty()) return@runAtFixedRate
        val msg = messages[fifoIndex % messages.size]
        fifoIndex = (fifoIndex + 1) % messages.size
        Bukkit.broadcast(mm.deserialize(prefix + msg))
    }, intervalTicks, intervalTicks)
}

onUnload {
    task?.cancel()
    task = null
}
