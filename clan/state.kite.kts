package clan

import java.io.File
import java.sql.Connection
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.bukkit.NamespacedKey
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.plugin.java.JavaPlugin

data class ClanMember(
    val uuid: String,
    val name: String,
    var role: String, // leader | staff | member
    val joinedAt: Long,
)

data class Clan(
    val id: Long,
    val name: String,
    var prefix: String?,
    var prefixPlain: String?,
    var leaderUuid: String,
    val createdAt: Long,
    var friendlyFire: Boolean = false,
) {
    val members: MutableMap<String, ClanMember> = ConcurrentHashMap()
}

data class ClanInvite(
    val clanId: Long,
    val inviterName: String,
    val expiresAt: Long,
)

data class JoinRequest(
    val clanId: Long,
    val playerName: String,
    val expiresAt: Long,
)

class ClanState(val plugin: JavaPlugin) {
    var connection: Connection? = null
    var messagesCfg: YamlConfiguration? = null

    val dbLock = Any()
    val clansByKey = ConcurrentHashMap<String, Clan>()
    val clansById = ConcurrentHashMap<Long, Clan>()
    val memberClan = ConcurrentHashMap<String, Clan>()
    val invites = ConcurrentHashMap<String, ClanInvite>()
    val requests = ConcurrentHashMap<String, JoinRequest>()
    val chatMode: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val pendingDisband = ConcurrentHashMap<String, Long>()

    val MAX_MEMBERS = 7
    val MAX_STAFF = 2
    val PREFIX_MAX_VISIBLE = 32
    val INVITE_TTL_MS = 5 * 60 * 1000L
    val DISBAND_CONFIRM_TTL_MS = 30 * 1000L

    fun dataDir(): File = File(plugin.dataFolder, "data/clan").apply { mkdirs() }
    fun dbFile(): File = File(dataDir(), "clans.db")
    fun msgFile(): File = File(dataDir(), "messages.yml")
    fun clanIdKey(): NamespacedKey = NamespacedKey(plugin, "clan_id")
    fun clanConfirmKey(): NamespacedKey = NamespacedKey(plugin, "clan_confirm_action")
    fun clanPageKey(): NamespacedKey = NamespacedKey(plugin, "clan_page_action")
}
