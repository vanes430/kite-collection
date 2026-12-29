package clan

import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.OfflinePlayer

class ClanPlaceholderExpansion(private val state: ClanState) : PlaceholderExpansion() {
    override fun getIdentifier(): String = "clan"
    override fun getAuthor(): String = "KiteClan"
    override fun getVersion(): String = "1.0"
    override fun persist(): Boolean = true

    override fun onRequest(player: OfflinePlayer?, params: String): String {
        val uuid = player?.uniqueId?.toString() ?: return ""
        val clan = state.memberClan[uuid] ?: return ""
        return when (params.lowercase()) {
            "name" -> clan.name
            "prefix", "display" -> clan.prefix?.takeIf { it.isNotBlank() } ?: clan.name
            "members" -> clan.members.size.toString()
            "leader" -> clan.members[clan.leaderUuid]?.name ?: ""
            "chatmode" -> if (state.chatMode.contains(uuid)) "true" else "false"
            "online_members" -> clan.members.keys
                .mapNotNull { org.bukkit.Bukkit.getPlayer(java.util.UUID.fromString(it))?.name }
                .joinToString(",")
            else -> ""
        }
    }
}
