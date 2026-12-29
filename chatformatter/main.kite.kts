@file:Import("formatter.kite.kts")

import chatformatter.ChatFormatter
import io.papermc.paper.event.player.AsyncChatEvent
import org.bukkit.event.EventPriority

onLoad {
    val formatter = ChatFormatter(plugin)
    on<AsyncChatEvent>(priority = EventPriority.HIGHEST) { event ->
        formatter.handle(event)
    }
}
