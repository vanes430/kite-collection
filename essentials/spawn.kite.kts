package essentials

import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Sound
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class SpawnModule(private val homeModule: HomeModule) {
    private val mm = MiniMessage.miniMessage()
    private val prefix = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>sᴘᴀᴡɴ</gold> <dark_gray>»</dark_gray> "
    private val prefFile = File("plugins/Kite/data/spawn/respawn_prefs.txt")
    private val prefs = ConcurrentHashMap<UUID, String>()

    fun defaultLoc(): Location? {
        val world = Bukkit.getWorld("worlds_spawn") ?: return null
        return Location(world, 25.5, 55.0, 2.5, 90.014f, 0.034f)
    }

    fun loadPrefs() {
        prefs.clear()
        if (!prefFile.exists()) return
        prefFile.readLines().forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                try {
                    val u = UUID.fromString(line.substring(0, idx).trim())
                    val v = line.substring(idx + 1).trim()
                    if (v.isNotEmpty()) prefs[u] = v
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun savePrefs() {
        prefFile.parentFile?.mkdirs()
        prefFile.writeText(prefs.entries.joinToString("\n") { "${it.key}=${it.value}" })
    }

    private fun findHomeLoc(uuid: UUID, name: String): Location? {
        val h = homeModule.get(uuid.toString(), name) ?: return null
        val w = Bukkit.getWorld(h.world) ?: return null
        return Location(w, h.x, h.y, h.z, h.yaw, h.pitch)
    }

    fun cmdSpawn(sender: CommandSender) {
        if (sender !is Player) {
            sender.sendMessage(mm.deserialize("$prefix<red>Command ini hanya untuk pemain.</red>"))
            return
        }
        val loc = defaultLoc()
        if (loc == null) {
            sender.sendMessage(mm.deserialize("$prefix<red>World spawn belum dimuat.</red>"))
            return
        }
        sender.teleportAsync(loc).thenAccept { ok ->
            if (ok) {
                sender.sendMessage(mm.deserialize("$prefix<green>Berhasil teleport ke spawn!</green>"))
                sender.playSound(sender.location, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.1f)
            } else {
                sender.sendMessage(mm.deserialize("$prefix<red>Gagal teleport ke spawn.</red>"))
            }
        }
    }

    fun cmdSetRespawn(sender: CommandSender, args: Array<out String>) {
        if (sender !is Player) {
            sender.sendMessage(mm.deserialize("$prefix<red>Command ini hanya untuk pemain.</red>"))
            return
        }
        val choice = args.getOrNull(0)?.lowercase()
        if (choice.isNullOrEmpty()) {
            val cur = prefs[sender.uniqueId] ?: "spawn"
            sender.sendMessage(mm.deserialize("$prefix<gray>Respawn kamu saat ini:</gray> <yellow>$cur</yellow>"))
            sender.sendMessage(mm.deserialize("$prefix<yellow>Penggunaan:</yellow> <white>/setrespawn <spawn|nama-home></white>"))
            return
        }
        if (choice == "spawn") {
            prefs.remove(sender.uniqueId)
            savePrefs()
            sender.sendMessage(mm.deserialize("$prefix<green>Lokasi respawn diatur ke <white>spawn</white>!</green>"))
            return
        }
        if (findHomeLoc(sender.uniqueId, choice) == null) {
            sender.sendMessage(mm.deserialize("$prefix<red>Home <white>$choice</white> tidak ditemukan.</red>"))
            return
        }
        prefs[sender.uniqueId] = choice
        savePrefs()
        sender.sendMessage(mm.deserialize("$prefix<green>Lokasi respawn diatur ke home <white>$choice</white>!</green>"))
    }

    fun tabRespawn(sender: CommandSender, args: Array<out String>): List<String> {
        if (sender !is Player || args.size != 1) return emptyList()
        val p = args[0].lowercase()
        val names = homeModule.list(sender.uniqueId.toString()).map { it.name }
        return (listOf("spawn") + names).filter { it.lowercase().startsWith(p) }
    }

    fun respawnLocFor(uuid: UUID): Location? {
        val pref = prefs[uuid]
        if (pref != null && pref != "spawn") {
            val hLoc = findHomeLoc(uuid, pref)
            if (hLoc != null) return hLoc
        }
        return defaultLoc()
    }
}
