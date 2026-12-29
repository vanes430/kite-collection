package clan

import java.util.UUID
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.configuration.file.YamlConfiguration

class ClanMessages(private val state: ClanState) {
    val DEFAULT_HELP: List<String> = listOf(
        "&b&lCLAN &7- &fBantuan:",
        "&e/clan create <nama> &7- Buat clan baru (huruf & angka, maks 10)",
        "&e/clan setprefix <prefix> &7- Atur prefix clan (Leader)",
        "&e/clan invite <pemain> &7- Undang pemain (Leader/Staff)",
        "&e/clan join <clan> &7- Minta gabung ke clan",
        "&e/clan accept [pemain] &7- Terima undangan / terima request gabung",
        "&e/clan deny [pemain] &7- Tolak undangan / tolak request gabung",
        "&e/clan leave &7- Keluar dari clan",
        "&e/clan kick <pemain> &7- Keluarkan anggota (Leader/Staff)",
        "&e/clan promote <pemain> &7- Angkat member jadi Staff (Leader)",
        "&e/clan demote <pemain> &7- Turunkan Staff jadi member (Leader)",
        "&e/clan transfer <pemain> &7- Pindahkan kepemimpinan (Leader)",
        "&e/clan disband &7- Bubarkan clan via menu konfirmasi (Leader)",
        "&e/clan info [clan] &7- Info clan",
        "&e/clan list &7- Daftar semua clan",
        "&e/clan chat &7- Toggle mode clan chat",
        "&e/clan c <pesan> &7- Kirim pesan ke clan saja",
        "&e/clan friendlyfire [on|off] &7- Toggle friendly fire (Leader)",
    )

    val DEFAULTS: Map<String, String> = mapOf(
        "create-success" to "&aClan &f{clan} &aberhasil dibuat!",
        "create-prompt-prefix" to "&7Atur prefix clan dengan &f/clan setprefix <prefix>",
        "announce-create-chat" to "&b[CLAN] &a{player} &7telah membuat clan &f{clan}&7!",
        "announce-create-title" to "&a{player} membuat clan",
        "announce-create-subtitle" to "&f{clan}",
        "setprefix-success" to "&aPrefix clan diubah ke {prefix}&r!",
        "invite-sent" to "&aUndangan dikirim ke &f{target}&a.",
        "invite-received" to "&b[CLAN] &f{inviter} &7mengundangmu ke clan &f{clan}&7! Ketik &e/clan accept &7untuk bergabung.",
        "invite-accepted" to "&aKamu sekarang anggota clan &f{clan}&a!",
        "invite-joined-broadcast" to "&b[CLAN] &f{player} &7telah bergabung ke clan!",
        "invite-denied-self" to "&7Kamu menolak undangan dari &f{clan}&7.",
        "invite-denied-target" to "&7{target} &cmenolak undangan clan kamu.",
        "accept-request-success" to "&a{target} diterima masuk clan {clan}.",
        "deny-request-success" to "&7Permintaan {target} ditolak.",
        "join-sent" to "&aPermintaan gabung ke &f{clan} &aterkirim. Tunggu diterima Staff/Leader.",
        "join-received" to "&b[CLAN] &f{player} &7meminta gabung ke clan. Ketik &e/clan accept {player} &7untuk menerima.",
        "join-accepted" to "&aPermintaanmu ke clan &f{clan} &aditerima. Selamat bergabung!",
        "join-denied" to "&cPermintaan gabungmu ke clan &f{clan} &cditolak.",
        "leave-success" to "&7Kamu keluar dari clan &f{clan}&7.",
        "leave-broadcast" to "&b[CLAN] &f{player} &7telah keluar dari clan.",
        "kick-success" to "&a{target} &7dikeluarkan dari clan.",
        "kick-target" to "&cKamu dikeluarkan dari clan &f{clan}&c oleh {player}&c.",
        "kick-broadcast" to "&b[CLAN] &f{target} &7dikeluarkan oleh {player}&7.",
        "promote-success" to "&a{target} &7sekarang menjadi &fStaff&7.",
        "promote-target" to "&b[CLAN] &7Kamu diangkat menjadi &fStaff &7di clan {clan}&7.",
        "promote-broadcast" to "&b[CLAN] &f{target} &7diangkat menjadi Staff oleh {player}&7.",
        "demote-success" to "&a{target} &7diturunkan menjadi &fMember&7.",
        "demote-target" to "&b[CLAN] &7Kamu diturunkan menjadi &fMember &7di clan {clan}&7.",
        "demote-broadcast" to "&b[CLAN] &f{target} &7diturunkan menjadi Member oleh {player}&7.",
        "transfer-success" to "&aKepemimpinan clan &f{clan} &adipindahkan ke &f{target}&a.",
        "transfer-target" to "&b[CLAN] &7Kamu sekarang &fLeader &7clan {clan}&7.",
        "transfer-broadcast" to "&b[CLAN] &f{target} &7sekarang menjadi Leader clan ini.",
        "disband-prompt" to "&cKetik &f/clan disband &clagi dalam 30 detik untuk membubarkan clan &f{clan}&c permanen!",
        "clan-disband-title" to "&c&lBubarkan Clan &f{clan}&c?",
        "disband-cancelled" to "&7Pembubaran clan dibatalkan.",
        "disband-success" to "&cClan &f{clan} &ctelah dibubarkan.",
        "disband-broadcast" to "&b[CLAN] &7Clan &f{clan} &7telah dibubarkan oleh {player}&7.",
        "chat-on" to "&aMode clan chat &fAKTIF&7. Semua pesanmu hanya ke anggota clan. Ketik &e/clan chat &7lagi untuk mati.",
        "chat-off" to "&7Mode clan chat &fNONAKTIF&7.",
        "friendlyfire-on" to "&aFriendly fire &fdiaktifkan &auntuk clan {clan}&a.",
        "friendlyfire-off" to "&cFriendly fire &fdinonaktifkan &cuntuk clan {clan}&c.",
        "friendlyfire-broadcast-on" to "&b[CLAN] &7Friendly fire &fdiaktifkan &7oleh {player}&7.",
        "friendlyfire-broadcast-off" to "&b[CLAN] &7Friendly fire &fdinonaktifkan &7oleh {player}&7.",
        "chat-clan-marker" to "<aqua><bold>[CLAN]</bold></aqua>",
        "info-name" to "&b&lInfo Clan &f{clan}",
        "info-prefix" to "&7Prefix: {prefix}",
        "info-leader" to "&7Leader: &f{leader}",
        "info-created" to "&7Dibuat: &f{created}",
        "info-count" to "&7Anggota: &f{count}/{max}",
        "info-member" to "&8- &f[{role}] {player} &8({status})",
        "info-online" to "&aOnline",
        "info-offline" to "&7Offline",
        "info-no-prefix" to "&7Belum diatur",
        "list-header" to "&b&lDaftar Clan &7({count})",
        "list-line" to "&8- &f{clan} &7oleh {leader} &8({count}/{max})",
        "list-empty" to "&7Belum ada clan.",
        "clan-menu-title" to "&b&lDaftar Clan",
        "clan-menu-name" to "&7Nama: &f{clan}",
        "clan-menu-leader" to "&7Leader: &f{leader}",
        "clan-menu-members" to "&7Anggota: &f{count}/{max}",
        "clan-menu-created" to "&7Dibuat: &f{created}",
        "clan-menu-join-hint" to "&eKlik untuk request gabung",
        "clan-menu-pending" to "&eRequest gabungmu menunggu diproses",
        "clan-menu-invited" to "&aKamu diundang ke clan ini — klik untuk accept",
        "clan-menu-full" to "&cClan penuh!",
        "clan-menu-empty-hint" to "&7Buat clan pertamamu: &f/clan create <nama>",
        "clan-confirm-title" to "&eIngin bergabung ke &f{clan}&e?",
        "clan-confirm-yes" to "&a&lYA",
        "clan-confirm-no" to "&c&lTIDAK",
        "clan-confirm-cancelled" to "&7Permintaan gabung dibatalkan.",
        "clan-menu-prev" to "&e◀ Halaman Sebelumnya",
        "clan-menu-next" to "&eHalaman Berikutnya ▶",
        "clan-menu-page" to "&fHalaman {page}/{total}",
        "clan-menu-total" to "&7Total clan: &f{count}",
        "errors.players-only" to "&cCommand ini hanya untuk pemain.",
        "errors.internal" to "&cTerjadi kesalahan internal. Lihat console.",
        "errors.not-in-clan" to "&cKamu belum memiliki clan.",
        "errors.already-in-clan" to "&cKamu sudah memiliki clan.",
        "errors.clan-not-found" to "&cClan &f{clan} &ctidak ditemukan.",
        "errors.clan-full" to "&cClan sudah penuh ({count}/{max}).",
        "errors.name-invalid" to "&cNama clan hanya boleh huruf dan angka, 3-10 karakter.",
        "errors.name-taken" to "&cNama clan itu sudah dipakai.",
        "errors.prefix-empty" to "&cPrefix tidak boleh kosong.",
        "errors.prefix-too-long" to "&cPrefix clan maksimal 32 karakter.",
        "errors.prefix-taken" to "&cPrefix clan itu sudah dipakai clan lain.",
        "errors.prefix-has-space" to "&cPrefix clan tidak boleh mengandung spasi.",
        "errors.prefix-usage" to "&cCara pakai: &f/clan setprefix <prefix>",
        "errors.no-permission-role" to "&cHanya Leader/Staff yang bisa melakukan itu.",
        "errors.leader-only" to "&cHanya Leader clan yang bisa melakukan itu.",
        "errors.target-not-found" to "&cPemain &f{target} &ctidak ditemukan.",
        "errors.target-offline" to "&cPemain &f{target} &ctidak sedang online.",
        "errors.target-not-in-clan" to "&f{target} &cbukan anggota clan ini.",
        "errors.cannot-target-self" to "&cTidak bisa untuk dirimu sendiri.",
        "errors.already-in-clan-target" to "&f{target} &csudah memiliki clan.",
        "errors.invite-already-sent" to "&cUndangan ke {target} sudah terkirim.",
        "errors.no-invite" to "&cKamu tidak punya undangan clan.",
        "errors.invite-expired" to "&cUndangan clan sudah kedaluwarsa.",
        "errors.request-already-sent" to "&cPermintaan gabungmu sudah terkirim, tunggu diproses.",
        "errors.no-request" to "&cTidak ada permintaan gabung dari &f{target}&c.",
        "errors.request-expired" to "&cPermintaan gabung sudah kedaluwarsa.",
        "errors.leader-cannot-leave" to "&cLeader tidak bisa leave. Transfer kepemimpinan atau disband dulu.",
        "errors.staff-full" to "&cJumlah Staff sudah maksimal ({max}).",
        "errors.not-staff" to "&f{target} &cbukan Staff clan ini.",
        "errors.already-staff" to "&f{target} &csudah menjadi Staff.",
        "errors.already-leader" to "&f{target} &csudah menjadi Leader.",
        "errors.cannot-kick-staff" to "&cStaff hanya bisa mengeluarkan Member biasa.",
        "errors.cannot-kick" to "&cTidak bisa mengeluarkan pemain itu.",
        "errors.disband-not-leader" to "&cHanya Leader yang bisa membubarkan clan.",
        "errors.info-usage" to "&cCara pakai: &f/clan info <clan>",
        "errors.create-usage" to "&cCara pakai: &f/clan create <nama>",
        "errors.join-usage" to "&cCara pakai: &f/clan join <nama-clan>",
        "errors.invite-usage" to "&cCara pakai: &f/clan invite <pemain>",
        "errors.kick-usage" to "&cCara pakai: &f/clan kick <pemain>",
        "errors.promote-usage" to "&cCara pakai: &f/clan promote <pemain>",
        "errors.demote-usage" to "&cCara pakai: &f/clan demote <pemain>",
        "errors.transfer-usage" to "&cCara pakai: &f/clan transfer <pemain>",
        "errors.accept-usage" to "&cCara pakai: &f/clan accept [pemain]",
        "errors.deny-usage" to "&cCara pakai: &f/clan deny [pemain]",
        "errors.c-usage" to "&cCara pakai: &f/clan c <pesan>",
        "errors.unknown-subcommand" to "&cSubcommand tidak dikenal. Ketik &f/clan help",
        "errors.ff-arg-invalid" to "&cNilai tidak valid. Pakai &f/clan friendlyfire on|off",
    )

    fun ensureMessagesLoaded() {
        val file = state.msgFile()
        try {
            if (!file.exists()) {
                val cfg = YamlConfiguration()
                DEFAULTS.forEach { (k, v) -> cfg.set(k, v) }
                cfg.set("help", DEFAULT_HELP)
                cfg.save(file)
            }
            state.messagesCfg = YamlConfiguration.loadConfiguration(file)
        } catch (e: Exception) {
            e.printStackTrace()
            val cfg = YamlConfiguration()
            DEFAULTS.forEach { (k, v) -> cfg.set(k, v) }
            cfg.set("help", DEFAULT_HELP)
            state.messagesCfg = cfg
        }
    }

    fun msgRaw(key: String): String =
        state.messagesCfg?.getString(key) ?: DEFAULTS[key] ?: key

    fun applyText(text: String, pairs: Array<out Pair<String, String>>): String {
        var out = text
        for ((k, v) in pairs) {
            out = out.replace("{$k}", v)
        }
        return out
    }

    val COLOR_NAMES = mapOf(
        "0" to "black", "1" to "dark_blue", "2" to "dark_green", "3" to "dark_aqua",
        "4" to "dark_red", "5" to "dark_purple", "6" to "gold", "7" to "gray",
        "8" to "dark_gray", "9" to "blue", "a" to "green", "b" to "aqua",
        "c" to "red", "d" to "light_purple", "e" to "yellow", "f" to "white",
        "k" to "obfuscated", "l" to "bold", "m" to "strikethrough",
        "n" to "underlined", "o" to "italic", "r" to "reset",
    )

    fun parseColored(rawText: String): Component {
        var s = rawText
        s = Regex("&#([0-9a-fA-F]{6})").replace(s) { "<#${it.groupValues[1]}>" }
        s = Regex("(?i)&x(&[0-9a-f]){6}").replace(s) { m ->
            "<#" + m.value.filterIndexed { idx, _ -> idx >= 3 && idx % 2 == 1 }.lowercase() + ">"
        }
        s = Regex("&([0-9a-fk-or])", RegexOption.IGNORE_CASE).replace(s) { m ->
            COLOR_NAMES[m.groupValues[1].lowercase()]?.let { "<$it>" } ?: ""
        }
        return try {
            MiniMessage.miniMessage().deserialize(s)
        } catch (e: Exception) {
            LegacyComponentSerializer.legacyAmpersand().deserialize(rawText)
        }
    }

    fun visibleText(rawText: String): String {
        var s = rawText
        s = Regex("&#([0-9a-fA-F]{6})").replace(s, "")
        s = Regex("(?i)&x(&[0-9a-f]){6}").replace(s, "")
        s = Regex("&[0-9a-fk-or]", RegexOption.IGNORE_CASE).replace(s, "")
        s = Regex("<[^>]+>").replace(s, "")
        return s.trim()
    }

    fun msgComp(key: String, vararg pairs: Pair<String, String>): Component =
        parseColored(applyText(msgRaw(key), pairs))

    fun sendMsg(sender: CommandSender, key: String, vararg pairs: Pair<String, String>) {
        sender.sendMessage(msgComp(key, *pairs))
    }

    fun broadcastMsg(key: String, vararg pairs: Pair<String, String>) {
        val c = msgComp(key, *pairs)
        Bukkit.getOnlinePlayers().forEach { it.sendMessage(c) }
        Bukkit.getConsoleSender().sendMessage(c)
    }

    fun notifyClan(clan: Clan, key: String, excludeUuids: Set<String> = emptySet(), vararg pairs: Pair<String, String>) {
        val c = msgComp(key, *pairs)
        clan.members.keys.forEach { uuid ->
            if (uuid !in excludeUuids) {
                Bukkit.getPlayer(UUID.fromString(uuid))?.sendMessage(c)
            }
        }
    }

    fun helpLines(): List<String> {
        val fromFile = state.messagesCfg?.getStringList("help") ?: emptyList()
        return if (fromFile.isNotEmpty()) fromFile else DEFAULT_HELP
    }

        fun ensureLoaded() = ensureMessagesLoaded()
        fun raw(key: String) = msgRaw(key)
        fun comp(key: String, vararg pairs: Pair<String, String>) = msgComp(key, *pairs)
        fun send(sender: CommandSender, key: String, vararg pairs: Pair<String, String>) = sendMsg(sender, key, *pairs)
        fun broadcast(key: String, vararg pairs: Pair<String, String>) = broadcastMsg(key, *pairs)
}
