package essentials

import java.time.Duration
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.title.Title
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.command.CommandSender

class BroadcastModule {
    private val mm = MiniMessage.miniMessage()
    private val legacyMap = mapOf(
        '0' to "<black>", '1' to "<dark_blue>", '2' to "<dark_green>", '3' to "<dark_aqua>",
        '4' to "<dark_red>", '5' to "<dark_purple>", '6' to "<gold>", '7' to "<gray>",
        '8' to "<dark_gray>", '9' to "<blue>", 'a' to "<green>", 'b' to "<aqua>",
        'c' to "<red>", 'd' to "<light_purple>", 'e' to "<yellow>", 'f' to "<white>",
        'k' to "<obfuscated>", 'l' to "<bold>", 'm' to "<strikethrough>",
        'n' to "<underlined>", 'o' to "<italic>", 'r' to "<reset>"
    )

    private fun legacyToMiniMessage(input: String): String {
        val s = input.replace(Regex("&#([0-9a-fA-F]{6})")) { "<#${it.groupValues[1]}>" }
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            if ((s[i] == '&' || s[i] == '§') && i + 1 < s.length) {
                val tag = legacyMap[s[i + 1].lowercaseChar()]
                if (tag != null) {
                    sb.append(tag)
                    i += 2
                    continue
                }
            }
            sb.append(s[i])
            i++
        }
        return sb.toString()
    }

    fun send(sender: CommandSender, args: Array<out String>) {
        if (!sender.hasPermission("nerva.broadcast") && !sender.isOp) {
            sender.sendMessage(mm.deserialize("<red>Kamu tidak punya izin untuk menggunakan command ini.</red>"))
            return
        }
        if (args.isEmpty()) {
            sender.sendMessage(mm.deserialize("<yellow>Penggunaan:</yellow> <white>/broadcast <pesan></white>"))
            return
        }
        val raw = legacyToMiniMessage(args.joinToString(" "))
        val parsedMsg = mm.deserialize(raw).colorIfAbsent(NamedTextColor.WHITE)

        val chatHeader = mm.deserialize("<dark_gray>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━</dark_gray>")
        val chatTitle = mm.deserialize("  <aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold><bold>ᴘᴇɴɢᴜᴍᴜᴍᴀɴ</bold></gold>")
        val chatBody = mm.deserialize("  $raw").colorIfAbsent(NamedTextColor.WHITE)
        val chatFooter = mm.deserialize("<dark_gray>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━</dark_gray>")

        val titleObj = Title.title(
            mm.deserialize("<aqua>ᴘᴇɴɢᴜᴍᴜᴍᴀɴ</aqua>"),
            parsedMsg,
            Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(4000), Duration.ofMillis(700))
        )

        for (player in Bukkit.getOnlinePlayers()) {
            player.sendMessage(chatHeader)
            player.sendMessage(chatTitle)
            player.sendMessage(chatBody)
            player.sendMessage(chatFooter)
            player.showTitle(titleObj)
            player.playSound(player.location, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.2f)
        }
        Bukkit.getConsoleSender().sendMessage(chatTitle)
        Bukkit.getConsoleSender().sendMessage(chatBody)
    }
}
