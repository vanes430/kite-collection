package essentials

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

data class TpaRequest(val requesterId: UUID, val targetId: UUID, val here: Boolean, val createdAt: Long)

class TpaModule {
    private val prefix = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ᴛᴘᴀ</gold> <dark_gray>»</dark_gray> "
    private val timeoutMs = 30_000L
    private val requests = ConcurrentHashMap<UUID, MutableList<TpaRequest>>()
    private val mm = MiniMessage.miniMessage()

    private fun send(sender: CommandSender, msg: String) {
        sender.sendMessage(mm.deserialize("$prefix$msg"))
    }

    private fun popLatest(targetId: UUID): TpaRequest? {
        val list = requests[targetId] ?: return null
        val now = System.currentTimeMillis()
        synchronized(list) {
            while (list.isNotEmpty()) {
                val latest = list.removeAt(list.size - 1)
                if (now - latest.createdAt <= timeoutMs) {
                    if (list.isEmpty()) requests.remove(targetId, list)
                    return latest
                }
            }
            requests.remove(targetId, list)
        }
        return null
    }

    fun request(sender: CommandSender, args: Array<out String>, here: Boolean) {
        if (sender !is Player) {
            send(sender, "<red>Command ini hanya untuk pemain.</red>")
            return
        }
        if (args.isEmpty()) {
            val cmd = if (here) "tpahere" else "tpa"
            send(sender, "<yellow>Penggunaan:</yellow> <white>/$cmd <pemain></white>")
            return
        }
        val target = Bukkit.getPlayerExact(args[0])
        if (target == null || !target.isOnline) {
            send(sender, "<red>Pemain <white>${args[0]}</white> tidak ditemukan atau sedang offline.</red>")
            return
        }
        if (target.uniqueId == sender.uniqueId) {
            send(sender, "<red>Kamu tidak bisa mengirim permintaan teleport ke diri sendiri.</red>")
            return
        }
        val now = System.currentTimeMillis()
        val req = TpaRequest(sender.uniqueId, target.uniqueId, here, now)
        val list = requests.computeIfAbsent(target.uniqueId) { mutableListOf() }
        synchronized(list) {
            list.removeAll { it.requesterId == sender.uniqueId || now - it.createdAt > timeoutMs }
            list.add(req)
        }
        if (here) {
            send(sender, "<green>Permintaan agar <white>${target.name}</white> teleport ke kamu terkirim! <gray>(30 detik)</gray>")
            send(target, "<white>${sender.name}</white> <gray>meminta kamu teleport ke lokasinya. Ketik</gray> <green>/tpaccept</green> <gray>atau</gray> <red>/tpdeny</red>")
        } else {
            send(sender, "<green>Permintaan teleport ke <white>${target.name}</white> terkirim! <gray>(30 detik)</gray>")
            send(target, "<white>${sender.name}</white> <gray>ingin teleport ke lokasi kamu. Ketik</gray> <green>/tpaccept</green> <gray>atau</gray> <red>/tpdeny</red>")
        }
        target.playSound(target.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f)
    }

    fun accept(sender: CommandSender) {
        if (sender !is Player) {
            send(sender, "<red>Command ini hanya untuk pemain.</red>")
            return
        }
        val req = popLatest(sender.uniqueId)
        if (req == null) {
            send(sender, "<red>Tidak ada permintaan teleport yang aktif.</red>")
            return
        }
        val requester = Bukkit.getPlayer(req.requesterId)
        if (requester == null || !requester.isOnline) {
            send(sender, "<red>Pengirim permintaan sudah offline.</red>")
            return
        }
        if (req.here) {
            sender.teleportAsync(requester.location).thenAccept { ok ->
                if (ok) {
                    send(sender, "<green>Berhasil teleport ke <white>${requester.name}</white>!</green>")
                    send(requester, "<white>${sender.name}</white> <green>menerima permintaan dan teleport ke kamu!</green>")
                }
            }
        } else {
            requester.teleportAsync(sender.location).thenAccept { ok ->
                if (ok) {
                    send(sender, "<green>Permintaan teleport dari <white>${requester.name}</white> diterima!</green>")
                    send(requester, "<green>Berhasil teleport ke <white>${sender.name}</white>!</green>")
                }
            }
        }
    }

    fun deny(sender: CommandSender) {
        if (sender !is Player) {
            send(sender, "<red>Command ini hanya untuk pemain.</red>")
            return
        }
        val req = popLatest(sender.uniqueId)
        if (req == null) {
            send(sender, "<red>Tidak ada permintaan teleport yang aktif.</red>")
            return
        }
        val requester = Bukkit.getPlayer(req.requesterId)
        send(sender, "<yellow>Permintaan teleport dari <white>${requester?.name ?: "pemain"}</white> ditolak.</yellow>")
        if (requester != null && requester.isOnline) {
            send(requester, "<white>${sender.name}</white> <red>menolak permintaan teleport kamu.</red>")
        }
    }

    fun tabPlayers(sender: CommandSender, args: Array<out String>): List<String> {
        if (args.size != 1) return emptyList()
        val p = args[0].lowercase()
        return Bukkit.getOnlinePlayers()
            .filter { it.name != sender.name && it.name.lowercase().startsWith(p) }
            .map { it.name }
    }

    fun clear() {
        requests.clear()
    }
}
