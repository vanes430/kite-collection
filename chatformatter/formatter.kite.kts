package chatformatter

import io.papermc.paper.event.player.AsyncChatEvent
import java.io.File
import me.clip.placeholderapi.PlaceholderAPI
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin

class ChatFormatter(private val plugin: JavaPlugin) {
    private val colorNames = mapOf(
        "0" to "black", "1" to "dark_blue", "2" to "dark_green", "3" to "dark_aqua",
        "4" to "dark_red", "5" to "dark_purple", "6" to "gold", "7" to "gray",
        "8" to "dark_gray", "9" to "blue", "a" to "green", "b" to "aqua",
        "c" to "red", "d" to "light_purple", "e" to "yellow", "f" to "white",
        "k" to "obfuscated", "l" to "bold", "m" to "strikethrough",
        "n" to "underlined", "o" to "italic", "r" to "reset",
    )

    private val clanMarkerRaw: String = loadClanMarker()

    private fun loadClanMarker(): String {
        val file = File(plugin.dataFolder, "data/clan/messages.yml")
        if (file.exists()) {
            try {
                val cfg = YamlConfiguration.loadConfiguration(file)
                val value = cfg.getString("chat-clan-marker")
                if (!value.isNullOrBlank()) return value
            } catch (_: Exception) {
            }
        }
        return "<aqua><bold>[CLAN]</bold></aqua>"
    }

    fun parseColored(rawText: String): Component {
        var s = rawText
        s = Regex("&#([0-9a-fA-F]{6})").replace(s) { "<#${it.groupValues[1]}>" }
        s = Regex("(?i)&x(&[0-9a-f]){6}").replace(s) { m ->
            "<#" + m.value.filterIndexed { idx, _ -> idx >= 3 && idx % 2 == 1 }.lowercase() + ">"
        }
        s = Regex("&([0-9a-fk-or])", RegexOption.IGNORE_CASE).replace(s) { m ->
            colorNames[m.groupValues[1].lowercase()]?.let { "<$it>" } ?: ""
        }
        return try {
            MiniMessage.miniMessage().deserialize(s)
        } catch (e: Exception) {
            LegacyComponentSerializer.legacyAmpersand().deserialize(rawText)
        }
    }

    fun buildMessage(player: Player, messageText: String, isClanChat: Boolean, clanPrefix: String): Component {
        val parsed = PlaceholderAPI.setPlaceholders(player, "%luckperms_prefix% &f%player_name%")
        var comp: Component = Component.empty()
        if (isClanChat) {
            comp = comp.append(parseColored(clanMarkerRaw)).append(Component.space())
        }
        comp = comp.append(LegacyComponentSerializer.legacyAmpersand().deserialize(parsed))
        if (clanPrefix.isNotBlank()) {
            comp = comp.append(Component.space()).append(parseColored(clanPrefix))
        }
        comp = comp.append(Component.text(" » ").color(NamedTextColor.GRAY))
            .append(Component.text(messageText).color(NamedTextColor.WHITE))
        return comp
    }

    fun handle(event: AsyncChatEvent) {
        val player = event.player
        val clanPrefix = PlaceholderAPI.setPlaceholders(player, "%clan_prefix%")
        val clanChatMode = PlaceholderAPI.setPlaceholders(player, "%clan_chatmode%").equals("true", ignoreCase = true)
        val messageText = PlainTextComponentSerializer.plainText().serialize(event.message())
        val comp = buildMessage(player, messageText, clanChatMode, clanPrefix)
        if (clanChatMode) {
            val recipients = mutableSetOf<Audience>()
            val onlineMembers = PlaceholderAPI.setPlaceholders(player, "%clan_online_members%")
            onlineMembers.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { name ->
                Bukkit.getPlayerExact(name)?.let { recipients.add(it) }
            }
            val console = Bukkit.getConsoleSender()
            if (event.viewers().contains(console)) {
                recipients.add(console)
            }
            event.viewers().retainAll(recipients)
        }
        event.renderer { _, _, _, _ -> comp }
    }
}
