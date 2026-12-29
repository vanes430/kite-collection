import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.title.Title
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.command.CommandSender
import org.bukkit.command.ConsoleCommandSender
import java.time.Duration

val mm = MiniMessage.miniMessage()
val prefix = "<aqua><bold>ɴᴇʀᴠᴀsᴍᴘ</bold></aqua> <dark_gray>┃</dark_gray> <gold>ᴘᴡᴀʀᴘ</gold> <dark_gray>»</dark_gray> "

onLoad {
    command("pwarpannounce") {
        description = "Broadcast pwarp (console only)"
        usage = "/pwarpannounce <create|tp> <pemain> <nama>"
        execute { sender: CommandSender, args: Array<out String> ->
            if (sender !is ConsoleCommandSender) {
                sender.sendMessage(mm.deserialize(prefix + "<red>Command ini khusus console.</red>"))
                return@execute
            }
            if (args.size < 3) {
                sender.sendMessage(mm.deserialize(prefix + "<yellow>Penggunaan: /pwarpannounce <create|tp> <pemain> <nama></yellow>"))
                return@execute
            }
            val mode = args[0].lowercase()
            val playerName = args[1]
            val warpName = args.drop(2).joinToString(" ")
            when (mode) {
                "create" -> {
                    val chat = mm.deserialize(
                        prefix + "<aqua>$playerName</aqua> <gray>membuat warp baru</gray> <yellow>$warpName</yellow><gray>!</gray> "
                            + "<click:run_command:'/pwarp $warpName'><hover:show_text:'<green>Klik untuk teleport ke $warpName</green>'><green><bold>[ᴋʟɪᴋ ᴛᴘ]</bold></green></hover></click>"
                    )
                    val title = Title.title(
                        mm.deserialize("<aqua><bold>ᴘᴡᴀʀᴘ ʙᴀʀᴜ</bold></aqua>"),
                        mm.deserialize("<yellow>$warpName</yellow> <gray>oleh</gray> <white>$playerName</white>"),
                        Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2500), Duration.ofMillis(500))
                    )
                    Bukkit.broadcast(chat)
                    for (p in Bukkit.getOnlinePlayers()) {
                        p.showTitle(title)
                        p.playSound(p.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f)
                    }
                }
                "tp" -> {
                    val chat = mm.deserialize(
                        prefix + "<aqua>$playerName</aqua> <gray>teleport ke warp</gray> <yellow>$warpName</yellow><gray>.</gray> "
                            + "<click:run_command:'/pwarp $warpName'><hover:show_text:'<green>Klik untuk ikut ke $warpName</green>'><green>[/pwarp $warpName]</green></hover></click>"
                    )
                    Bukkit.broadcast(chat)
                }
                else -> sender.sendMessage(mm.deserialize(prefix + "<red>Mode tidak valid: gunakan create atau tp.</red>"))
            }
        }
    }
}
