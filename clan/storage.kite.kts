package clan

import java.sql.Connection
import java.sql.DriverManager
import java.sql.Statement

class ClanStorage(private val state: ClanState) {
    val SCHEMA = listOf(
        """
        CREATE TABLE IF NOT EXISTS clans (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            name_lower TEXT NOT NULL UNIQUE,
            prefix TEXT,
            prefix_plain TEXT UNIQUE,
            leader_uuid TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS clan_members (
            uuid TEXT PRIMARY KEY,
            clan_id INTEGER NOT NULL REFERENCES clans(id) ON DELETE CASCADE,
            player_name TEXT NOT NULL,
            role TEXT NOT NULL CHECK(role IN ('leader','staff','member')),
            joined_at INTEGER NOT NULL
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS clan_invites (
            uuid TEXT PRIMARY KEY,
            clan_id INTEGER NOT NULL REFERENCES clans(id) ON DELETE CASCADE,
            inviter_name TEXT NOT NULL,
            expires_at INTEGER NOT NULL
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS clan_requests (
            uuid TEXT PRIMARY KEY,
            clan_id INTEGER NOT NULL REFERENCES clans(id) ON DELETE CASCADE,
            player_name TEXT NOT NULL,
            expires_at INTEGER NOT NULL
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS clan_chatmode (
            uuid TEXT PRIMARY KEY,
            enabled INTEGER NOT NULL DEFAULT 0
        )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS idx_members_clan ON clan_members(clan_id)",
        "CREATE INDEX IF NOT EXISTS idx_invites_clan ON clan_invites(clan_id)",
        "CREATE INDEX IF NOT EXISTS idx_requests_clan ON clan_requests(clan_id)",
    )

    fun db(): Connection {
        val c = state.connection
        if (c == null) throw IllegalStateException("Clan database is not open")
        return c
    }

    fun openDb() {
        Class.forName("org.sqlite.JDBC")
        val c = DriverManager.getConnection("jdbc:sqlite:${state.dbFile().absolutePath}")
        c.createStatement().use { st ->
            st.execute("PRAGMA journal_mode=WAL")
            st.execute("PRAGMA foreign_keys=ON")
            st.execute("PRAGMA busy_timeout=5000")
            SCHEMA.forEach { st.execute(it) }
            try {
                st.execute("ALTER TABLE clans ADD COLUMN friendly_fire INTEGER NOT NULL DEFAULT 0")
            } catch (e: Exception) {
                if (!(e.message ?: "").contains("duplicate column", ignoreCase = true)) throw e
            }
        }
        state.connection = c
        loadCache()
    }

    fun closeDb() {
        synchronized(state.dbLock) {
            try {
                state.connection?.close()
            } catch (_: Exception) {
            }
            state.connection = null
        }
    }

    fun <T> tx(block: () -> T): T {
        val c = db()
        c.autoCommit = false
        try {
            val result = block()
            c.commit()
            return result
        } catch (e: Exception) {
            try {
                c.rollback()
            } catch (_: Exception) {
            }
            throw e
        } finally {
            c.autoCommit = true
        }
    }

    fun exec(sql: String, vararg binds: Any?) {
        db().prepareStatement(sql).use { ps ->
            binds.forEachIndexed { i, b ->
                when (b) {
                    is String -> ps.setString(i + 1, b)
                    is Long -> ps.setLong(i + 1, b)
                    is Int -> ps.setInt(i + 1, b)
                    null -> ps.setString(i + 1, null)
                    else -> ps.setString(i + 1, b.toString())
                }
            }
            ps.executeUpdate()
        }
    }

    fun loadCache() {
        synchronized(state.dbLock) {
            state.clansByKey.clear()
            state.clansById.clear()
            state.memberClan.clear()
            state.invites.clear()
            state.requests.clear()
            state.chatMode.clear()
            state.pendingDisband.clear()
            val now = System.currentTimeMillis()
            db().prepareStatement(
                "SELECT id, name, prefix, prefix_plain, leader_uuid, created_at, friendly_fire FROM clans"
            ).use { ps ->
                ps.executeQuery().use { rs ->
                    while (rs.next()) {
                        val clan = Clan(
                            id = rs.getLong(1),
                            name = rs.getString(2),
                            prefix = rs.getString(3),
                            prefixPlain = rs.getString(4),
                            leaderUuid = rs.getString(5),
                            createdAt = rs.getLong(6),
                            friendlyFire = rs.getInt(7) == 1,
                        )
                        state.clansById[clan.id] = clan
                        state.clansByKey[clan.name.lowercase()] = clan
                    }
                }
            }
            db().prepareStatement(
                "SELECT uuid, clan_id, player_name, role, joined_at FROM clan_members ORDER BY joined_at"
            ).use { ps ->
                ps.executeQuery().use { rs ->
                    while (rs.next()) {
                        val clan = state.clansById[rs.getLong(2)] ?: continue
                        val member = ClanMember(
                            uuid = rs.getString(1),
                            name = rs.getString(3),
                            role = rs.getString(4),
                            joinedAt = rs.getLong(5),
                        )
                        clan.members[member.uuid] = member
                        state.memberClan[member.uuid] = clan
                    }
                }
            }
            db().prepareStatement(
                "SELECT uuid, clan_id, inviter_name, expires_at FROM clan_invites WHERE expires_at > ?"
            ).use { ps ->
                ps.setLong(1, now)
                ps.executeQuery().use { rs ->
                    while (rs.next()) {
                        state.invites[rs.getString(1)] = ClanInvite(rs.getLong(2), rs.getString(3), rs.getLong(4))
                    }
                }
            }
            db().prepareStatement(
                "SELECT uuid, clan_id, player_name, expires_at FROM clan_requests WHERE expires_at > ?"
            ).use { ps ->
                ps.setLong(1, now)
                ps.executeQuery().use { rs ->
                    while (rs.next()) {
                        state.requests[rs.getString(1)] = JoinRequest(rs.getLong(2), rs.getString(3), rs.getLong(4))
                    }
                }
            }
            db().prepareStatement(
                "SELECT uuid FROM clan_chatmode WHERE enabled = 1"
            ).use { ps ->
                ps.executeQuery().use { rs ->
                    while (rs.next()) {
                        state.chatMode.add(rs.getString(1))
                    }
                }
            }
        }
    }

    // Caller must hold state.dbLock.
    fun pruneExpiredLocked() {
        val now = System.currentTimeMillis()
        state.invites.entries.filter { it.value.expiresAt <= now }.map { it.key }.forEach { uuid ->
            state.invites.remove(uuid)
            exec("DELETE FROM clan_invites WHERE uuid = ?", uuid)
        }
        state.requests.entries.filter { it.value.expiresAt <= now }.map { it.key }.forEach { uuid ->
            state.requests.remove(uuid)
            exec("DELETE FROM clan_requests WHERE uuid = ?", uuid)
        }
        state.pendingDisband.entries.filter { it.value <= now }.map { it.key }.forEach { uuid ->
            state.pendingDisband.remove(uuid)
        }
    }

        fun open() = openDb()
        fun close() = closeDb()
}
