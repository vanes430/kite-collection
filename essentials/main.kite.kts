@file:Repository("https://repo.maven.apache.org/maven2/")
@file:Dependency("org.xerial:sqlite-jdbc:3.49.1.0")
@file:Import("config.kite.kts")
@file:Import("broadcast.kite.kts")
@file:Import("tpa.kite.kts")
@file:Import("msg.kite.kts")
@file:Import("pay.kite.kts")
@file:Import("baltop.kite.kts")
@file:Import("home.kite.kts")
@file:Import("spawn.kite.kts")

import essentials.*
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.event.EventPriority
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import io.canvasmc.canvas.event.PlayerPostRespawnAsyncEvent
import org.bukkit.event.player.PlayerJoinEvent

val essConfig = EssentialsConfig()
val broadcastMod = BroadcastModule()
val tpaMod = TpaModule()
val msgMod = MsgModule()
val payMod = PayModule()
val baltopMod = BaltopModule()
val homeMod = HomeModule()
val spawnMod = SpawnModule(homeMod)

onLoad {
    essConfig.reload()
    homeMod.connect()
    spawnMod.loadPrefs()

    command("broadcast") {
        description = "Kirim pengumuman ke chat dan title semua pemain"
        usage = "/broadcast <pesan>"
        aliases = listOf("bc")
        execute { s: CommandSender, a: Array<out String> -> broadcastMod.send(s, a) }
    }

    command("tpa") {
        description = "Minta teleport ke pemain lain"
        usage = "/tpa <pemain>"
        execute { s: CommandSender, a: Array<out String> -> tpaMod.request(s, a, false) }
        tabComplete { s: CommandSender, a: Array<out String> -> return@tabComplete tpaMod.tabPlayers(s, a) }
    }
    command("tpahere") {
        description = "Minta pemain lain teleport ke kamu"
        usage = "/tpahere <pemain>"
        execute { s: CommandSender, a: Array<out String> -> tpaMod.request(s, a, true) }
        tabComplete { s: CommandSender, a: Array<out String> -> return@tabComplete tpaMod.tabPlayers(s, a) }
    }
    command("tpaccept") {
        description = "Terima permintaan teleport terbaru"
        usage = "/tpaccept"
        execute { s: CommandSender, _: Array<out String> -> tpaMod.accept(s) }
    }
    command("tpdeny") {
        description = "Tolak permintaan teleport terbaru"
        usage = "/tpdeny"
        execute { s: CommandSender, _: Array<out String> -> tpaMod.deny(s) }
    }

    command("msg") {
        description = "Kirim pesan pribadi ke pemain"
        usage = "/msg <pemain> <pesan>"
        execute { s: CommandSender, a: Array<out String> -> msgMod.msg(s, a) }
        tabComplete { s: CommandSender, a: Array<out String> -> return@tabComplete msgMod.tabPlayers(s, a) }
    }
    command("r") {
        description = "Balas pesan pribadi terakhir"
        usage = "/r <pesan>"
        execute { s: CommandSender, a: Array<out String> -> msgMod.reply(s, a) }
    }

    command("pay") {
        description = "Transfer uang ke pemain lain"
        usage = "/pay <pemain> <jumlah>"
        execute { s: CommandSender, a: Array<out String> -> payMod.pay(s, a) }
        tabComplete { s: CommandSender, a: Array<out String> -> return@tabComplete payMod.tabPlayers(s, a) }
    }

    command("balance") {
        description = "Cek saldo uang"
        usage = "/balance"
        aliases = listOf("bal")
        execute { s: CommandSender, _: Array<out String> -> baltopMod.balance(s) }
    }
    command("baltop") {
        description = "Lihat peringkat saldo pemain"
        usage = "/baltop"
        aliases = listOf("balancetop")
        execute { s: CommandSender, a: Array<out String> ->
            if (s is Player) baltopMod.openGui(s, a.getOrNull(0)?.toIntOrNull() ?: 1)
        }
    }

    command("sethome") {
        description = "Simpan lokasi home"
        usage = "/sethome <nama>"
        execute { s: CommandSender, a: Array<out String> -> homeMod.cmdSetHome(s, a) }
    }
    command("home") {
        description = "Buka menu home atau teleport ke home"
        usage = "/home [nama]"
        execute { s: CommandSender, a: Array<out String> -> homeMod.cmdHome(s, a) }
        tabComplete { s: CommandSender, a: Array<out String> -> return@tabComplete homeMod.tabHomes(s, a) }
    }
    command("delhome") {
        description = "Hapus home"
        usage = "/delhome <nama>"
        execute { s: CommandSender, a: Array<out String> -> homeMod.cmdDelHome(s, a) }
        tabComplete { s: CommandSender, a: Array<out String> -> return@tabComplete homeMod.tabHomes(s, a) }
    }

    command("spawn") {
        description = "Teleport ke spawn server"
        usage = "/spawn"
        execute { s: CommandSender, _: Array<out String> -> spawnMod.cmdSpawn(s) }
    }
    command("setrespawn") {
        description = "Pilih lokasi respawn (spawn atau nama home)"
        usage = "/setrespawn <spawn|nama-home>"
        execute { s: CommandSender, a: Array<out String> -> spawnMod.cmdSetRespawn(s, a) }
        tabComplete { s: CommandSender, a: Array<out String> -> return@tabComplete spawnMod.tabRespawn(s, a) }
    }

    on<InventoryClickEvent>(priority = EventPriority.HIGHEST) { event ->
        val holder = event.inventory.holder
        if (holder is BaltopHolder) {
            event.isCancelled = true
            val p = event.whoClicked as? Player ?: return@on
            when (event.rawSlot) {
                48 -> if (holder.page > 1) baltopMod.openGui(p, holder.page - 1)
                50 -> if (holder.page < holder.totalPages) baltopMod.openGui(p, holder.page + 1)
            }
        } else if (holder is HomeGuiHolder) {
            event.isCancelled = true
            val p = event.whoClicked as? Player ?: return@on
            val name = holder.namesBySlot[event.rawSlot] ?: return@on
            val h = homeMod.get(p.uniqueId.toString(), name) ?: return@on
            p.closeInventory()
            homeMod.teleport(p, h)
        }
    }

    on<InventoryDragEvent> { event ->
        val holder = event.inventory.holder
        if (holder is BaltopHolder || holder is HomeGuiHolder) {
            event.isCancelled = true
        }
    }

    on<PlayerJoinEvent>(priority = EventPriority.HIGH) { event ->
        if (!event.player.hasPlayedBefore()) {
            spawnMod.defaultLoc()?.let { event.player.teleportAsync(it) }
        }
    }

    on<PlayerPostRespawnAsyncEvent>(priority = EventPriority.HIGHEST) { event ->
        spawnMod.respawnLocFor(event.player.uniqueId)?.let { event.player.teleportAsync(it) }
    }
}

onUnload {
    tpaMod.clear()
    msgMod.clear()
    homeMod.close()
}
