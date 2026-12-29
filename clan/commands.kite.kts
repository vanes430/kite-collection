package clan

import java.sql.Connection
import java.sql.Statement
import java.text.SimpleDateFormat
import java.time.Duration
import java.util.Date
import java.util.UUID
import me.clip.placeholderapi.PlaceholderAPI
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import net.kyori.adventure.title.Title
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class ClanCommands(
    private val state: ClanState,
    private val storage: ClanStorage,
    private val messages: ClanMessages,
    private val gui: ClanGui,
) {
    private val clansByKey get() = state.clansByKey
    private val clansById get() = state.clansById
    private val memberClan get() = state.memberClan
    private val invites get() = state.invites
    private val requests get() = state.requests
    private val chatMode get() = state.chatMode
    private val pendingDisband get() = state.pendingDisband
    private val dbLock get() = state.dbLock
    private val MAX_MEMBERS get() = state.MAX_MEMBERS
    private val MAX_STAFF get() = state.MAX_STAFF
    private val PREFIX_MAX_VISIBLE get() = state.PREFIX_MAX_VISIBLE
    private val INVITE_TTL_MS get() = state.INVITE_TTL_MS
    private val DISBAND_CONFIRM_TTL_MS get() = state.DISBAND_CONFIRM_TTL_MS

    private fun db() = storage.db()
    private fun <T> tx(block: () -> T): T = storage.tx(block)
    private fun exec(sql: String, vararg binds: Any?) = storage.exec(sql, *binds)
    private fun pruneExpiredLocked() = storage.pruneExpiredLocked()
    private fun sendMsg(sender: CommandSender, key: String, vararg pairs: Pair<String, String>) = messages.send(sender, key, *pairs)
    private fun msgComp(key: String, vararg pairs: Pair<String, String>) = messages.comp(key, *pairs)
    private fun msgRaw(key: String) = messages.raw(key)
    private fun parseColored(text: String) = messages.parseColored(text)
    private fun visibleText(text: String) = messages.visibleText(text)
    private fun broadcastMsg(key: String, vararg pairs: Pair<String, String>) = messages.broadcast(key, *pairs)
    private fun notifyClan(clan: Clan, key: String, excludeUuids: Set<String> = emptySet(), vararg pairs: Pair<String, String>) = messages.notifyClan(clan, key, excludeUuids, *pairs)
    private fun helpLines() = messages.helpLines()
    private fun buildClanMessage(player: Player, messageText: String): Component {
        val clan = state.memberClan[player.uniqueId.toString()]
        val parsed = PlaceholderAPI.setPlaceholders(player, "%luckperms_prefix% &f%player_name%")
        var comp: Component = Component.empty()
        comp = comp.append(parseColored(msgRaw("chat-clan-marker"))).append(Component.space())
        comp = comp.append(LegacyComponentSerializer.legacyAmpersand().deserialize(parsed))
        val prefixRaw = clan?.prefix?.takeIf { it.isNotBlank() } ?: clan?.name
        if (!prefixRaw.isNullOrBlank()) {
            comp = comp.append(Component.space()).append(parseColored(prefixRaw))
        }
        comp = comp.append(Component.text(" » ").color(NamedTextColor.GRAY)).append(Component.text(messageText))
        return comp
    }

    val SUBCOMMANDS = listOf(
        "create", "setprefix", "invite", "join", "accept", "deny", "leave", "kick",
        "promote", "demote", "transfer", "disband", "info", "list", "chat", "c", "friendlyfire", "ff", "help",
    )

    fun asPlayer(sender: CommandSender): Player? {
        if (sender is Player) return sender
        sendMsg(sender, "errors.players-only")
        return null
    }

    fun clanOf(player: Player): Clan? = memberClan[player.uniqueId.toString()]

    fun roleOf(clan: Clan, uuid: String): String? = clan.members[uuid]?.role

    fun isStaffOrLeader(role: String?): Boolean = role == "leader" || role == "staff"

    fun memberByName(clan: Clan, name: String): ClanMember? =
        clan.members.values.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun sendHelp(sender: CommandSender) {
        helpLines().forEach { sender.sendMessage(parseColored(it)) }
    }

    fun announceCreate(creator: Player, clan: Clan) {
        broadcastMsg(
            "announce-create-chat",
            "player" to creator.name, "clan" to clan.name,
        )
        val title = Title.title(
            msgComp("announce-create-title", "player" to creator.name, "clan" to clan.name),
            msgComp("announce-create-subtitle", "player" to creator.name, "clan" to clan.name),
            Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(3000), Duration.ofMillis(500)),
        )
        Bukkit.getOnlinePlayers().forEach { it.showTitle(title) }
    }

    fun handleClanCommand(sender: CommandSender, args: Array<out String>) {
        if (args.isEmpty()) {
            if (sender is Player && clanOf(sender) == null) {
                gui.openClanMenu(sender)
            } else {
                sendHelp(sender)
            }
            return
        }
        when (args[0].lowercase()) {
            "create" -> asPlayer(sender)?.let { cmdCreate(it, args) }
            "setprefix" -> asPlayer(sender)?.let { cmdSetPrefix(it, args) }
            "invite" -> asPlayer(sender)?.let { cmdInvite(it, args) }
            "join" -> asPlayer(sender)?.let { cmdJoin(it, args) }
            "accept" -> asPlayer(sender)?.let { cmdAccept(it, args) }
            "deny" -> asPlayer(sender)?.let { cmdDeny(it, args) }
            "leave" -> asPlayer(sender)?.let { cmdLeave(it) }
            "kick" -> asPlayer(sender)?.let { cmdKick(it, args) }
            "promote" -> asPlayer(sender)?.let { cmdPromote(it, args) }
            "demote" -> asPlayer(sender)?.let { cmdDemote(it, args) }
            "transfer" -> asPlayer(sender)?.let { cmdTransfer(it, args) }
            "disband" -> asPlayer(sender)?.let { cmdDisband(it, args) }
            "info" -> cmdInfo(sender, args)
            "list" -> cmdList(sender)
            "chat" -> asPlayer(sender)?.let { cmdChatToggle(it) }
            "c" -> asPlayer(sender)?.let { cmdClanMsg(it, args) }
            "friendlyfire", "ff" -> asPlayer(sender)?.let { cmdFriendlyFire(it, args) }
            "help" -> sendHelp(sender)
            else -> {
                sendMsg(sender, "errors.unknown-subcommand")
                sendHelp(sender)
            }
        }
    }

    fun tabCompleteClan(sender: CommandSender, args: Array<out String>): List<String> {
        if (args.isEmpty()) return emptyList()
        return when (args.size) {
            1 -> SUBCOMMANDS.filter { it.startsWith(args[0].lowercase()) }
            2 -> {
                val partial = args[1].lowercase()
                val candidates: List<String> = when (args[0].lowercase()) {
                    "invite" -> Bukkit.getOnlinePlayers().map { it.name }
                    "kick", "promote", "demote", "transfer" -> {
                        val clan = (sender as? Player)?.let { clanOf(it) }
                        clan?.members?.values?.map { it.name } ?: emptyList()
                    }
                    "join", "info" -> clansByKey.values.map { it.name }
                    "accept", "deny" -> (Bukkit.getOnlinePlayers().map { it.name } +
                        requests.values.map { it.playerName }).distinct()
                    "friendlyfire", "ff" -> listOf("on", "off")
                    else -> emptyList()
                }
                candidates.filter { it.lowercase().startsWith(partial) }
            }
            else -> emptyList()
        }
    }


    fun cmdCreate(player: Player, args: Array<out String>) {
        val name = args.getOrNull(1)
        if (name == null || !Regex("^[A-Za-z0-9]{3,10}$").matches(name)) {
            sendMsg(player, "errors.name-invalid")
            return
        }
        val uuid = player.uniqueId.toString()
        if (clanOf(player) != null) {
            sendMsg(player, "errors.already-in-clan")
            return
        }
        val now = System.currentTimeMillis()
        val clan: Clan
        synchronized(dbLock) {
            pruneExpiredLocked()
            if (clansByKey.containsKey(name.lowercase())) {
                sendMsg(player, "errors.name-taken")
                return
            }
            var newId = 0L
            tx {
                db().prepareStatement(
                    "INSERT INTO clans(name, name_lower, prefix, prefix_plain, leader_uuid, created_at) VALUES(?, ?, NULL, NULL, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS,
                ).use { ps ->
                    ps.setString(1, name)
                    ps.setString(2, name.lowercase())
                    ps.setString(3, uuid)
                    ps.setLong(4, now)
                    ps.executeUpdate()
                    ps.generatedKeys.use { rs ->
                        if (rs.next()) newId = rs.getLong(1)
                    }
                }
                exec(
                    "INSERT INTO clan_members(uuid, clan_id, player_name, role, joined_at) VALUES(?, ?, ?, ?, ?)",
                    uuid, newId, player.name, "leader", now,
                )
            }
            clan = Clan(newId, name, null, null, uuid, now)
            clan.members[uuid] = ClanMember(uuid, player.name, "leader", now)
            clansById[newId] = clan
            clansByKey[name.lowercase()] = clan
            memberClan[uuid] = clan
            exec("DELETE FROM clan_invites WHERE uuid = ?", uuid)
            invites.remove(uuid)
            exec("DELETE FROM clan_requests WHERE uuid = ?", uuid)
            requests.remove(uuid)
            exec("DELETE FROM clan_chatmode WHERE uuid = ?", uuid)
            chatMode.remove(uuid)
        }
        sendMsg(player, "create-success", "clan" to clan.name)
        sendMsg(player, "create-prompt-prefix")
        announceCreate(player, clan)
    }


    fun cmdSetPrefix(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        if (clan.leaderUuid != player.uniqueId.toString()) {
            sendMsg(player, "errors.leader-only")
            return
        }
        val rawPrefix = args.drop(1).joinToString(" ").trim()
        if (rawPrefix.isEmpty()) {
            sendMsg(player, "errors.prefix-usage")
            return
        }
        if (rawPrefix.any { it.isWhitespace() }) {
            sendMsg(player, "errors.prefix-has-space")
            return
        }
        val visible = visibleText(rawPrefix)
        val plain = visible.lowercase()
        val len = visible.codePointCount(0, visible.length)
        if (len == 0) {
            sendMsg(player, "errors.prefix-empty")
            return
        }
        if (len > PREFIX_MAX_VISIBLE) {
            sendMsg(player, "errors.prefix-too-long")
            return
        }
        synchronized(dbLock) {
            val taken = clansById.values.any { it.id != clan.id && it.prefixPlain == plain }
            if (taken) {
                sendMsg(player, "errors.prefix-taken")
                return
            }
            exec(
                "UPDATE clans SET prefix = ?, prefix_plain = ? WHERE id = ?",
                rawPrefix, plain, clan.id,
            )
            clan.prefix = rawPrefix
            clan.prefixPlain = plain
        }
        sendMsg(player, "setprefix-success", "prefix" to rawPrefix)
    }


    fun cmdInvite(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        if (!isStaffOrLeader(roleOf(clan, player.uniqueId.toString()))) {
            sendMsg(player, "errors.no-permission-role")
            return
        }
        val targetName = args.getOrNull(1)
        if (targetName == null) {
            sendMsg(player, "errors.invite-usage")
            return
        }
        if (targetName.equals(player.name, ignoreCase = true)) {
            sendMsg(player, "errors.cannot-target-self")
            return
        }
        val target = Bukkit.getPlayerExact(targetName)
        if (target == null) {
            sendMsg(player, "errors.target-offline", "target" to targetName)
            return
        }
        val tUuid = target.uniqueId.toString()
        if (memberClan.containsKey(tUuid)) {
            sendMsg(player, "errors.already-in-clan-target", "target" to target.name)
            return
        }
        val now = System.currentTimeMillis()
        synchronized(dbLock) {
            pruneExpiredLocked()
            if (clan.members.size >= MAX_MEMBERS) {
                sendMsg(
                    player, "errors.clan-full",
                    "count" to clan.members.size.toString(), "max" to MAX_MEMBERS.toString(),
                )
                return
            }
            if (invites.containsKey(tUuid)) {
                sendMsg(player, "errors.invite-already-sent", "target" to target.name)
                return
            }
            val exp = now + INVITE_TTL_MS
            exec(
                "INSERT OR REPLACE INTO clan_invites(uuid, clan_id, inviter_name, expires_at) VALUES(?, ?, ?, ?)",
                tUuid, clan.id, player.name, exp,
            )
            invites[tUuid] = ClanInvite(clan.id, player.name, exp)
        }
        sendMsg(player, "invite-sent", "target" to target.name)
        sendMsg(target, "invite-received", "clan" to clan.name, "inviter" to player.name)
    }


    fun cmdJoin(player: Player, args: Array<out String>) {
        if (clanOf(player) != null) {
            sendMsg(player, "errors.already-in-clan")
            return
        }
        val clanName = args.getOrNull(1)
        if (clanName == null) {
            sendMsg(player, "errors.join-usage")
            return
        }
        val clan = clansByKey[clanName.lowercase()]
        if (clan == null) {
            sendMsg(player, "errors.clan-not-found", "clan" to clanName)
            return
        }
        val uuid = player.uniqueId.toString()
        val now = System.currentTimeMillis()
        synchronized(dbLock) {
            pruneExpiredLocked()
            if (clan.members.size >= MAX_MEMBERS) {
                sendMsg(
                    player, "errors.clan-full",
                    "count" to clan.members.size.toString(), "max" to MAX_MEMBERS.toString(),
                )
                return
            }
            val existing = requests[uuid]
            if (existing != null && existing.clanId == clan.id) {
                sendMsg(player, "errors.request-already-sent")
                return
            }
            val exp = now + INVITE_TTL_MS
            exec(
                "INSERT OR REPLACE INTO clan_requests(uuid, clan_id, player_name, expires_at) VALUES(?, ?, ?, ?)",
                uuid, clan.id, player.name, exp,
            )
            requests[uuid] = JoinRequest(clan.id, player.name, exp)
        }
        sendMsg(player, "join-sent", "clan" to clan.name)
        clan.members.values
            .filter { isStaffOrLeader(it.role) }
            .forEach { m ->
                Bukkit.getPlayer(UUID.fromString(m.uuid))?.let { staff ->
                    sendMsg(staff, "join-received", "player" to player.name, "clan" to clan.name)
                }
            }
    }


    fun cmdAccept(player: Player, args: Array<out String>) {
        val ownClan = clanOf(player)
        val uuid = player.uniqueId.toString()
        if (args.size >= 2 && ownClan != null) {
            if (!isStaffOrLeader(roleOf(ownClan, uuid))) {
                sendMsg(player, "errors.no-permission-role")
                return
            }
            val targetName = args[1]
            val now = System.currentTimeMillis()
            var acceptedName: String? = null
            var acceptedUuid: String? = null
            synchronized(dbLock) {
                pruneExpiredLocked()
                val entry = requests.entries.firstOrNull {
                    it.value.playerName.equals(targetName, ignoreCase = true)
                }
                if (entry == null || entry.value.clanId != ownClan.id) {
                    sendMsg(player, "errors.no-request", "target" to targetName)
                    return
                }
                if (ownClan.members.size >= MAX_MEMBERS) {
                    sendMsg(
                        player, "errors.clan-full",
                        "count" to ownClan.members.size.toString(), "max" to MAX_MEMBERS.toString(),
                    )
                    return
                }
                val tUuid = entry.key
                val tName = entry.value.playerName
                tx {
                    exec(
                        "INSERT INTO clan_members(uuid, clan_id, player_name, role, joined_at) VALUES(?, ?, ?, ?, ?)",
                        tUuid, ownClan.id, tName, "member", now,
                    )
                    exec("DELETE FROM clan_requests WHERE uuid = ?", tUuid)
                    exec("DELETE FROM clan_invites WHERE uuid = ?", tUuid)
                }
                val member = ClanMember(tUuid, tName, "member", now)
                ownClan.members[tUuid] = member
                memberClan[tUuid] = ownClan
                requests.remove(tUuid)
                invites.remove(tUuid)
                acceptedName = tName
                acceptedUuid = tUuid
            }
            sendMsg(
                player, "accept-request-success",
                "target" to acceptedName!!, "clan" to ownClan.name,
            )
            Bukkit.getPlayer(UUID.fromString(acceptedUuid!!))?.let {
                sendMsg(it, "join-accepted", "clan" to ownClan.name)
            }
            notifyClan(
                ownClan, "invite-joined-broadcast",
                setOf(player.uniqueId.toString(), acceptedUuid!!),
                "player" to acceptedName!!,
            )
            return
        }
        if (args.size >= 2) {
            sendMsg(player, "errors.accept-usage")
            return
        }
        if (ownClan != null) {
            sendMsg(player, "errors.accept-usage")
            return
        }
        val now = System.currentTimeMillis()
        var joinedClan: Clan? = null
        synchronized(dbLock) {
            val invite = invites[uuid]
            if (invite == null) {
                sendMsg(player, "errors.no-invite")
                return
            }
            if (invite.expiresAt <= now) {
                invites.remove(uuid)
                exec("DELETE FROM clan_invites WHERE uuid = ?", uuid)
                sendMsg(player, "errors.invite-expired")
                return
            }
            val clan = clansById[invite.clanId]
            if (clan == null) {
                invites.remove(uuid)
                exec("DELETE FROM clan_invites WHERE uuid = ?", uuid)
                sendMsg(player, "errors.no-invite")
                return
            }
            if (clan.members.size >= MAX_MEMBERS) {
                sendMsg(
                    player, "errors.clan-full",
                    "count" to clan.members.size.toString(), "max" to MAX_MEMBERS.toString(),
                )
                return
            }
            tx {
                exec(
                    "INSERT INTO clan_members(uuid, clan_id, player_name, role, joined_at) VALUES(?, ?, ?, ?, ?)",
                    uuid, clan.id, player.name, "member", now,
                )
                exec("DELETE FROM clan_invites WHERE uuid = ?", uuid)
                exec("DELETE FROM clan_requests WHERE uuid = ?", uuid)
            }
            val member = ClanMember(uuid, player.name, "member", now)
            clan.members[uuid] = member
            memberClan[uuid] = clan
            invites.remove(uuid)
            requests.remove(uuid)
            joinedClan = clan
        }
        val clan = joinedClan!!
        sendMsg(player, "invite-accepted", "clan" to clan.name)
        notifyClan(clan, "invite-joined-broadcast", setOf(uuid), "player" to player.name)
    }


    fun cmdDeny(player: Player, args: Array<out String>) {
        val ownClan = clanOf(player)
        val uuid = player.uniqueId.toString()
        if (args.size >= 2 && ownClan != null) {
            if (!isStaffOrLeader(roleOf(ownClan, uuid))) {
                sendMsg(player, "errors.no-permission-role")
                return
            }
            val targetName = args[1]
            var deniedName: String? = null
            var deniedUuid: String? = null
            synchronized(dbLock) {
                pruneExpiredLocked()
                val entry = requests.entries.firstOrNull {
                    it.value.playerName.equals(targetName, ignoreCase = true)
                }
                if (entry == null || entry.value.clanId != ownClan.id) {
                    sendMsg(player, "errors.no-request", "target" to targetName)
                    return
                }
                deniedUuid = entry.key
                deniedName = entry.value.playerName
                exec("DELETE FROM clan_requests WHERE uuid = ?", deniedUuid)
                requests.remove(deniedUuid)
            }
            sendMsg(player, "deny-request-success", "target" to deniedName!!)
            Bukkit.getPlayer(UUID.fromString(deniedUuid!!))?.let {
                sendMsg(it, "join-denied", "clan" to ownClan.name)
            }
            return
        }
        if (args.size >= 2 || ownClan != null) {
            sendMsg(player, "errors.deny-usage")
            return
        }
        var clanName = ""
        var inviterName: String? = null
        synchronized(dbLock) {
            val invite = invites[uuid] ?: run {
                sendMsg(player, "errors.no-invite")
                return
            }
            clanName = clansById[invite.clanId]?.name ?: ""
            inviterName = invite.inviterName
            invites.remove(uuid)
            exec("DELETE FROM clan_invites WHERE uuid = ?", uuid)
        }
        sendMsg(player, "invite-denied-self", "clan" to clanName)
        inviterName?.let { inviter ->
            Bukkit.getPlayerExact(inviter)?.let {
                sendMsg(it, "invite-denied-target", "target" to player.name)
            }
        }
    }


    fun cmdLeave(player: Player) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        val uuid = player.uniqueId.toString()
        if (clan.leaderUuid == uuid) {
            sendMsg(player, "errors.leader-cannot-leave")
            return
        }
        synchronized(dbLock) {
            exec("DELETE FROM clan_members WHERE uuid = ?", uuid)
            exec("DELETE FROM clan_chatmode WHERE uuid = ?", uuid)
            clan.members.remove(uuid)
            memberClan.remove(uuid)
            chatMode.remove(uuid)
        }
        sendMsg(player, "leave-success", "clan" to clan.name)
        notifyClan(clan, "leave-broadcast", emptySet(), "player" to player.name)
    }


    fun cmdKick(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        val actorRole = roleOf(clan, player.uniqueId.toString())
        if (!isStaffOrLeader(actorRole)) {
            sendMsg(player, "errors.no-permission-role")
            return
        }
        val targetName = args.getOrNull(1)
        if (targetName == null) {
            sendMsg(player, "errors.kick-usage")
            return
        }
        var kicked: ClanMember? = null
        synchronized(dbLock) {
            val target = memberByName(clan, targetName)
            if (target == null) {
                sendMsg(player, "errors.target-not-in-clan", "target" to targetName)
                return
            }
            if (target.uuid == player.uniqueId.toString()) {
                sendMsg(player, "errors.cannot-target-self")
                return
            }
            if (target.role == "leader") {
                sendMsg(player, "errors.cannot-kick")
                return
            }
            if (actorRole == "staff" && target.role != "member") {
                sendMsg(player, "errors.cannot-kick-staff")
                return
            }
            exec("DELETE FROM clan_members WHERE uuid = ?", target.uuid)
            exec("DELETE FROM clan_chatmode WHERE uuid = ?", target.uuid)
            clan.members.remove(target.uuid)
            memberClan.remove(target.uuid)
            chatMode.remove(target.uuid)
            kicked = target
        }
        val target = kicked!!
        sendMsg(player, "kick-success", "target" to target.name)
        Bukkit.getPlayer(UUID.fromString(target.uuid))?.let {
            sendMsg(it, "kick-target", "clan" to clan.name, "player" to player.name)
        }
        notifyClan(
            clan, "kick-broadcast",
            setOf(player.uniqueId.toString()),
            "target" to target.name, "player" to player.name,
        )
    }


    fun cmdPromote(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        if (roleOf(clan, player.uniqueId.toString()) != "leader") {
            sendMsg(player, "errors.leader-only")
            return
        }
        val targetName = args.getOrNull(1)
        if (targetName == null) {
            sendMsg(player, "errors.promote-usage")
            return
        }
        var promoted: ClanMember? = null
        synchronized(dbLock) {
            val target = memberByName(clan, targetName)
            if (target == null) {
                sendMsg(player, "errors.target-not-in-clan", "target" to targetName)
                return
            }
            if (target.role == "leader") {
                sendMsg(player, "errors.already-leader", "target" to target.name)
                return
            }
            if (target.role == "staff") {
                sendMsg(player, "errors.already-staff", "target" to target.name)
                return
            }
            val staffCount = clan.members.values.count { it.role == "staff" }
            if (staffCount >= MAX_STAFF) {
                sendMsg(player, "errors.staff-full", "max" to MAX_STAFF.toString())
                return
            }
            exec("UPDATE clan_members SET role = ? WHERE uuid = ?", "staff", target.uuid)
            target.role = "staff"
            promoted = target
        }
        val target = promoted!!
        sendMsg(player, "promote-success", "target" to target.name)
        Bukkit.getPlayer(UUID.fromString(target.uuid))?.let {
            sendMsg(it, "promote-target", "clan" to clan.name)
        }
        notifyClan(
            clan, "promote-broadcast",
            setOf(player.uniqueId.toString(), target.uuid),
            "target" to target.name, "player" to player.name,
        )
    }


    fun cmdDemote(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        if (roleOf(clan, player.uniqueId.toString()) != "leader") {
            sendMsg(player, "errors.leader-only")
            return
        }
        val targetName = args.getOrNull(1)
        if (targetName == null) {
            sendMsg(player, "errors.demote-usage")
            return
        }
        var demoted: ClanMember? = null
        synchronized(dbLock) {
            val target = memberByName(clan, targetName)
            if (target == null) {
                sendMsg(player, "errors.target-not-in-clan", "target" to targetName)
                return
            }
            if (target.role != "staff") {
                sendMsg(player, "errors.not-staff", "target" to target.name)
                return
            }
            exec("UPDATE clan_members SET role = ? WHERE uuid = ?", "member", target.uuid)
            target.role = "member"
            demoted = target
        }
        val target = demoted!!
        sendMsg(player, "demote-success", "target" to target.name)
        Bukkit.getPlayer(UUID.fromString(target.uuid))?.let {
            sendMsg(it, "demote-target", "clan" to clan.name)
        }
        notifyClan(
            clan, "demote-broadcast",
            setOf(player.uniqueId.toString(), target.uuid),
            "target" to target.name, "player" to player.name,
        )
    }


    fun cmdTransfer(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        val actorUuid = player.uniqueId.toString()
        if (clan.leaderUuid != actorUuid) {
            sendMsg(player, "errors.leader-only")
            return
        }
        val targetName = args.getOrNull(1)
        if (targetName == null) {
            sendMsg(player, "errors.transfer-usage")
            return
        }
        var transferred: ClanMember? = null
        synchronized(dbLock) {
            val target = memberByName(clan, targetName)
            if (target == null) {
                sendMsg(player, "errors.target-not-in-clan", "target" to targetName)
                return
            }
            if (target.uuid == actorUuid) {
                sendMsg(player, "errors.cannot-target-self")
                return
            }
            tx {
                exec("UPDATE clans SET leader_uuid = ? WHERE id = ?", target.uuid, clan.id)
                exec("UPDATE clan_members SET role = ? WHERE uuid = ?", "leader", target.uuid)
                exec("UPDATE clan_members SET role = ? WHERE uuid = ?", "staff", actorUuid)
            }
            clan.leaderUuid = target.uuid
            target.role = "leader"
            clan.members[actorUuid]?.let { it.role = "staff" }
            transferred = target
        }
        val target = transferred!!
        sendMsg(player, "transfer-success", "clan" to clan.name, "target" to target.name)
        Bukkit.getPlayer(UUID.fromString(target.uuid))?.let {
            sendMsg(it, "transfer-target", "clan" to clan.name)
        }
        notifyClan(
            clan, "transfer-broadcast",
            setOf(actorUuid, target.uuid),
            "target" to target.name, "player" to player.name,
        )
    }


    fun cmdDisband(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        if (clan.leaderUuid != player.uniqueId.toString()) {
            sendMsg(player, "errors.disband-not-leader")
            return
        }
        gui.openDisbandConfirm(player, clan)
    }


    fun doDisband(player: Player, clan: Clan) {
        val uuid = player.uniqueId.toString()
        var formerMembers: List<ClanMember> = emptyList()
        synchronized(dbLock) {
            formerMembers = clan.members.values.toList()
            tx {
                exec("DELETE FROM clan_members WHERE clan_id = ?", clan.id)
                exec("DELETE FROM clan_invites WHERE clan_id = ?", clan.id)
                exec("DELETE FROM clan_requests WHERE clan_id = ?", clan.id)
                formerMembers.forEach { m ->
                    exec("DELETE FROM clan_chatmode WHERE uuid = ?", m.uuid)
                }
                exec("DELETE FROM clans WHERE id = ?", clan.id)
            }
            formerMembers.forEach { m ->
                memberClan.remove(m.uuid)
                chatMode.remove(m.uuid)
            }
            invites.entries.filter { it.value.clanId == clan.id }.map { it.key }
                .forEach { invites.remove(it) }
            requests.entries.filter { it.value.clanId == clan.id }.map { it.key }
                .forEach { requests.remove(it) }
            clansById.remove(clan.id)
            clansByKey.remove(clan.name.lowercase())
            pendingDisband.remove(uuid)
        }
        sendMsg(player, "disband-success", "clan" to clan.name)
        formerMembers
            .filter { it.uuid != uuid }
            .forEach { m ->
                Bukkit.getPlayer(UUID.fromString(m.uuid))?.let {
                    sendMsg(it, "disband-broadcast", "clan" to clan.name, "player" to player.name)
                }
            }
    }


    fun cmdFriendlyFire(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        if (clan.leaderUuid != player.uniqueId.toString()) {
            sendMsg(player, "errors.leader-only")
            return
        }
        val arg = args.getOrNull(1)?.lowercase()
        val target: Boolean? = when (arg) {
            null -> null
            "on", "true", "enable", "enabled", "1" -> true
            "off", "false", "disable", "disabled", "0" -> false
            else -> {
                sendMsg(player, "errors.ff-arg-invalid")
                return
            }
        }
        var newState = clan.friendlyFire
        synchronized(dbLock) {
            newState = target ?: !clan.friendlyFire
            exec(
                "UPDATE clans SET friendly_fire = ? WHERE id = ?",
                if (newState) 1L else 0L, clan.id,
            )
            clan.friendlyFire = newState
        }
        sendMsg(player, if (newState) "friendlyfire-on" else "friendlyfire-off", "clan" to clan.name)
        notifyClan(
            clan, if (newState) "friendlyfire-broadcast-on" else "friendlyfire-broadcast-off",
            setOf(player.uniqueId.toString()),
            "player" to player.name,
        )
    }


    fun cmdInfo(sender: CommandSender, args: Array<out String>) {
        val clan: Clan
        if (args.size >= 2) {
            val found = clansByKey[args[1].lowercase()]
            if (found == null) {
                sendMsg(sender, "errors.clan-not-found", "clan" to args[1])
                return
            }
            clan = found
        } else {
            if (sender !is Player) {
                sendMsg(sender, "errors.info-usage")
                return
            }
            val own = clanOf(sender)
            if (own == null) {
                sendMsg(sender, "errors.not-in-clan")
                return
            }
            clan = own
        }
        val leaderName = clan.members[clan.leaderUuid]?.name
            ?: Bukkit.getOfflinePlayer(UUID.fromString(clan.leaderUuid)).name
            ?: clan.leaderUuid
        val created = SimpleDateFormat("yyyy-MM-dd").format(Date(clan.createdAt))
        sendMsg(sender, "info-name", "clan" to clan.name)
        val prefixDisplay = if (clan.prefix.isNullOrBlank()) msgRaw("info-no-prefix") else clan.prefix!!
        sendMsg(sender, "info-prefix", "prefix" to prefixDisplay)
        sendMsg(sender, "info-leader", "leader" to leaderName)
        sendMsg(sender, "info-created", "created" to created)
        sendMsg(
            sender, "info-count",
            "count" to clan.members.size.toString(), "max" to MAX_MEMBERS.toString(),
        )
        val order = mapOf("leader" to 0, "staff" to 1, "member" to 2)
        clan.members.values
            .sortedWith(compareBy<ClanMember> { order[it.role] ?: 9 }.thenBy { it.name.lowercase() })
            .forEach { m ->
                val status = if (Bukkit.getPlayer(UUID.fromString(m.uuid)) != null) {
                    msgRaw("info-online")
                } else {
                    msgRaw("info-offline")
                }
                sendMsg(
                    sender, "info-member",
                    "role" to m.role, "player" to m.name, "status" to status,
                )
            }
    }


    fun cmdList(sender: CommandSender) {
        if (sender is Player) {
            gui.openClanMenu(sender)
            return
        }
        val all = clansById.values.sortedBy { it.name.lowercase() }
        if (all.isEmpty()) {
            sendMsg(sender, "list-empty")
            return
        }
        sendMsg(sender, "list-header", "count" to all.size.toString())
        all.forEach { clan ->
            val leaderName = clan.members[clan.leaderUuid]?.name
                ?: Bukkit.getOfflinePlayer(UUID.fromString(clan.leaderUuid)).name
                ?: clan.leaderUuid
            sendMsg(
                sender, "list-line",
                "clan" to clan.name, "leader" to leaderName,
                "count" to clan.members.size.toString(), "max" to MAX_MEMBERS.toString(),
            )
        }
    }


    fun cmdChatToggle(player: Player) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        val uuid = player.uniqueId.toString()
        var enabled = false
        synchronized(dbLock) {
            enabled = chatMode.add(uuid)
            if (!enabled) {
                chatMode.remove(uuid)
            }
            exec(
                "INSERT OR REPLACE INTO clan_chatmode(uuid, enabled) VALUES(?, ?)",
                uuid, if (enabled) 1L else 0L,
            )
        }
        sendMsg(player, if (enabled) "chat-on" else "chat-off")
    }


    fun cmdClanMsg(player: Player, args: Array<out String>) {
        val clan = clanOf(player)
        if (clan == null) {
            sendMsg(player, "errors.not-in-clan")
            return
        }
        val text = args.drop(1).joinToString(" ").trim()
        if (text.isEmpty()) {
            sendMsg(player, "errors.c-usage")
            return
        }
        val comp = buildClanMessage(player, text)
        clan.members.keys.forEach { uid ->
            Bukkit.getPlayer(UUID.fromString(uid))?.sendMessage(comp)
        }
    }

}
