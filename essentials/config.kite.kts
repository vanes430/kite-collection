package essentials

import java.io.File
import org.bukkit.configuration.file.YamlConfiguration

class EssentialsConfig {
    private val dir = File("plugins/Kite/scripts/essentials")
    var config: YamlConfiguration = YamlConfiguration()
        private set
    var messages: YamlConfiguration = YamlConfiguration()
        private set

    fun reload() {
        val cfgFile = File(dir, "config.yml")
        val msgFile = File(dir, "messages.yml")
        config = if (cfgFile.exists()) YamlConfiguration.loadConfiguration(cfgFile) else YamlConfiguration()
        messages = if (msgFile.exists()) YamlConfiguration.loadConfiguration(msgFile) else YamlConfiguration()
    }
}
