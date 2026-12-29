import org.bukkit.event.EventPriority
import org.bukkit.event.entity.PlayerDeathEvent

onLoad {
    on<PlayerDeathEvent>(priority = EventPriority.MONITOR) { event ->
        if (event.isCancelled) return@on
        val p = event.player
        p.world.strikeLightningEffect(p.location)
        p.scheduler.runDelayed(plugin, {
            if (p.isOnline && p.isDead) {
                p.spigot().respawn()
            }
        }, null, 1L)
    }
}
