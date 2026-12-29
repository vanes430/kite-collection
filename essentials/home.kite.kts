package essentials

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack

data class HomeEntry(
    val name: String, val world: String,
    val x: Double, val y: Double, val z: Double,
    val yaw: Float, val pitch: Float, val createdAt: String
)

class HomeGuiHolder(val ownerUuid: String, val namesBySlot: Map<Int, String>) : InventoryHolder {
    lateinit var inv: Inventory
    override fun getInventory(): Inventory = inv
}

class HomeModule {
    private val mm = MiniMessage.miniMessage()
    private val prefix = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ʜᴏᴍᴇ</gold> <dark_gray>»</dark_gray> "
    private val allowedWorlds = setOf("world", "world_nether", "world_the_end")
    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    private val dbFile = File("plugins/Kite/data/home/homes.db")
    private var conn: Connection? = null

    private fun send(sender: CommandSender, msg: String) {
        sender.sendMessage(mm.deserialize("$prefix$msg"))
    }

    private fun text(mini: String): Component =
        mm.deserialize(mini).decoration(TextDecoration.ITALIC, false)

    fun connect(): Connection {
        val existing = conn
        if (existing != null && !existing.isClosed) return existing
        dbFile.parentFile?.mkdirs()
        val c = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
        c.createStatement().use { st ->
            st.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS homes (
                    uuid TEXT NOT NULL, name TEXT NOT NULL, world TEXT NOT NULL,
                    x REAL NOT NULL, y REAL NOT NULL, z REAL NOT NULL,
                    yaw REAL NOT NULL, pitch REAL NOT NULL, created_at TEXT NOT NULL,
                    PRIMARY KEY (uuid, name)
                )
                """.trimIndent()
            )
        }
        conn = c
        return c
    }

    private fun maxFor(player: Player): Int {
        if (player.isOp || player.hasPermission("nerva.home.15")) return 15
        if (player.hasPermission("nerva.home.12")) return 12
        if (player.hasPermission("nerva.home.9")) return 9
        if (player.hasPermission("nerva.home.6")) return 6
        return 3
    }

    fun list(uuid: String): List<HomeEntry> {
        val out = mutableListOf<HomeEntry>()
        connect().prepareStatement(
            "SELECT name, world, x, y, z, yaw, pitch, created_at FROM homes WHERE uuid = ? ORDER BY created_at ASC, name ASC"
        ).use { ps ->
            ps.setString(1, uuid)
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    out.add(
                        HomeEntry(
                            rs.getString("name"), rs.getString("world"),
                            rs.getDouble("x"), rs.getDouble("y"), rs.getDouble("z"),
                            rs.getFloat("yaw"), rs.getFloat("pitch"), rs.getString("created_at")
                        )
                    )
                }
            }
        }
        return out
    }

    fun get(uuid: String, name: String): HomeEntry? {
        connect().prepareStatement(
            "SELECT name, world, x, y, z, yaw, pitch, created_at FROM homes WHERE uuid = ? AND LOWER(name) = LOWER(?)"
        ).use { ps ->
            ps.setString(1, uuid)
            ps.setString(2, name)
            ps.executeQuery().use { rs ->
                if (rs.next()) {
                    return HomeEntry(
                        rs.getString("name"), rs.getString("world"),
                        rs.getDouble("x"), rs.getDouble("y"), rs.getDouble("z"),
                        rs.getFloat("yaw"), rs.getFloat("pitch"), rs.getString("created_at")
                    )
                }
            }
        }
        return null
    }

    private fun save(player: Player, name: String) {
        val loc = player.location
        val now = LocalDateTime.now().format(dateFmt)
        connect().prepareStatement(
            """
            INSERT INTO homes (uuid, name, world, x, y, z, yaw, pitch, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(uuid, name) DO UPDATE SET
                world = excluded.world, x = excluded.x, y = excluded.y, z = excluded.z,
                yaw = excluded.yaw, pitch = excluded.pitch, created_at = excluded.created_at
            """.trimIndent()
        ).use { ps ->
            ps.setString(1, player.uniqueId.toString())
            ps.setString(2, name.lowercase())
            ps.setString(3, loc.world.name)
            ps.setDouble(4, Math.round(loc.x * 100.0) / 100.0)
            ps.setDouble(5, Math.round(loc.y * 100.0) / 100.0)
            ps.setDouble(6, Math.round(loc.z * 100.0) / 100.0)
            ps.setFloat(7, (Math.round(loc.yaw * 100.0) / 100.0).toFloat())
            ps.setFloat(8, (Math.round(loc.pitch * 100.0) / 100.0).toFloat())
            ps.setString(9, now)
            ps.executeUpdate()
        }
    }

    private fun delete(uuid: String, name: String): Boolean {
        connect().prepareStatement("DELETE FROM homes WHERE uuid = ? AND LOWER(name) = LOWER(?)").use { ps ->
            ps.setString(1, uuid)
            ps.setString(2, name)
            return ps.executeUpdate() > 0
        }
    }

    fun teleport(player: Player, h: HomeEntry) {
        val w = Bukkit.getWorld(h.world)
        if (w == null) {
            send(player, "<red>World <white>${h.world}</white> tidak ditemukan.</red>")
            return
        }
        player.teleportAsync(Location(w, h.x, h.y, h.z, h.yaw, h.pitch)).thenAccept { ok ->
            if (ok) {
                send(player, "<green>Berhasil teleport ke home <white>${h.name}</white>!</green>")
                player.playSound(player.location, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.1f)
            } else {
                send(player, "<red>Gagal teleport ke home <white>${h.name}</white>.</red>")
            }
        }
    }

    fun openGui(player: Player) {
        val homes = list(player.uniqueId.toString())
        val max = maxFor(player)
        val slotMap = mutableMapOf<Int, String>()
        val holder = HomeGuiHolder(player.uniqueId.toString(), slotMap)
        val inv = Bukkit.createInventory(
            holder,
            27,
            mm.deserialize("<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <dark_gray>ʜᴏᴍᴇ (${homes.size}/$max)</dark_gray>")
        )
        holder.inv = inv
        homes.take(27).forEachIndexed { idx, h ->
            val item = ItemStack(Material.RED_BED)
            val meta = item.itemMeta
            meta.displayName(text("<gold><bold>${h.name}</bold></gold>"))
            meta.lore(
                listOf(
                    text("<gray>World:</gray> <white>${h.world}</white>"),
                    text("<gray>Koordinat:</gray> <aqua>${h.x.toInt()}, ${h.y.toInt()}, ${h.z.toInt()}</aqua>"),
                    text("<gray>Dibuat:</gray> <white>${h.createdAt}</white>"),
                    Component.empty(),
                    text("<green>Klik untuk teleport</green>")
                )
            )
            item.itemMeta = meta
            inv.setItem(idx, item)
            slotMap[idx] = h.name
        }
        player.openInventory(inv)
    }

    fun cmdSetHome(sender: CommandSender, args: Array<out String>) {
        if (sender !is Player) {
            send(sender, "<red>Command ini hanya untuk pemain.</red>")
            return
        }
        val worldName = sender.world.name
        if (worldName !in allowedWorlds) {
            send(sender, "<red>Tidak bisa set home di world <white>$worldName</white>.</red>")
            return
        }
        if (args.isEmpty()) {
            send(sender, "<yellow>Penggunaan:</yellow> <white>/sethome <nama></white>")
            return
        }
        val rawName = args[0].lowercase()
        if (!Regex("^[a-z0-9]{1,10}$").matches(rawName)) {
            send(sender, "<red>Nama home hanya boleh huruf dan angka (maks 10 karakter).</red>")
            return
        }
        val uuid = sender.uniqueId.toString()
        val exists = get(uuid, rawName) != null
        val currentCount = list(uuid).size
        val max = maxFor(sender)
        if (!exists && currentCount >= max) {
            send(sender, "<red>Batas home kamu sudah penuh (<white>$currentCount/$max</white>).</red>")
            return
        }
        save(sender, rawName)
        send(sender, "<green>Home <white>$rawName</white> berhasil disimpan di <aqua>${sender.location.blockX}, ${sender.location.blockY}, ${sender.location.blockZ}</aqua> <gray>($worldName)</gray>!</green>")
    }

    fun cmdHome(sender: CommandSender, args: Array<out String>) {
        if (sender !is Player) {
            send(sender, "<red>Command ini hanya untuk pemain.</red>")
            return
        }
        if (args.isEmpty()) {
            openGui(sender)
            return
        }
        val target = get(sender.uniqueId.toString(), args[0])
        if (target == null) {
            send(sender, "<red>Home <white>${args[0]}</white> tidak ditemukan.</red>")
            return
        }
        teleport(sender, target)
    }

    fun cmdDelHome(sender: CommandSender, args: Array<out String>) {
        if (sender !is Player) {
            send(sender, "<red>Command ini hanya untuk pemain.</red>")
            return
        }
        if (args.isEmpty()) {
            send(sender, "<yellow>Penggunaan:</yellow> <white>/delhome <nama></white>")
            return
        }
        if (delete(sender.uniqueId.toString(), args[0])) {
            send(sender, "<yellow>Home <white>${args[0]}</white> berhasil dihapus.</yellow>")
        } else {
            send(sender, "<red>Home <white>${args[0]}</white> tidak ditemukan.</red>")
        }
    }

    fun tabHomes(sender: CommandSender, args: Array<out String>): List<String> {
        if (sender !is Player || args.size != 1) return emptyList()
        val p = args[0].lowercase()
        return list(sender.uniqueId.toString()).map { it.name }.filter { it.lowercase().startsWith(p) }
    }

    fun close() {
        try {
            conn?.close()
        } catch (_: Exception) {
        }
        conn = null
    }
}
