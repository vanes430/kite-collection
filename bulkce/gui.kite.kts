package bulkce

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import net.advancedplugins.ae.api.AEAPI
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.util.Vector

class BulkHolder(var page: String) : InventoryHolder {
    lateinit var inv: Inventory
    override fun getInventory(): Inventory = inv
}

data class BulkSession(var group: String? = null, var amount: Int = 1, var stackMode: Boolean = false)

data class BulkGroup(
    val name: String,
    val smallCaps: String,
    val color: String,
    val material: Material,
    val price: Int,
)

class BulkCeGui {

    // Harga EXP per buku mengikuti menus/enchanter.yml AdvancedEnchantments
    private val groups = listOf(
        BulkGroup("SIMPLE", "ꜱɪᴍᴘʟᴇ", "&f", Material.WHITE_STAINED_GLASS_PANE, 400),
        BulkGroup("UNIQUE", "ᴜɴɪǫᴜᴇ", "&a", Material.LIME_STAINED_GLASS_PANE, 800),
        BulkGroup("ELITE", "ᴇʟɪᴛᴇ", "&b", Material.LIGHT_BLUE_STAINED_GLASS_PANE, 2500),
        BulkGroup("ULTIMATE", "ᴜʟᴛɪᴍᴀᴛᴇ", "&e", Material.YELLOW_STAINED_GLASS_PANE, 5000),
        BulkGroup("LEGENDARY", "ʟᴇɢᴇɴᴅᴀʀʏ", "&6", Material.ORANGE_STAINED_GLASS_PANE, 25000),
        BulkGroup("FABLED", "ꜰᴀʙʟᴇᴅ", "&d", Material.PINK_STAINED_GLASS_PANE, 40000),
    )
    // Layout 3x9 simetris (kolom tengah = 4): kartu grup 2 baris x 3 (kolom 2,4,6)
    private val groupSlots = listOf(11, 13, 15, 20, 22, 24)
    // Tombol ubah jumlah di baris tengah mengapit penampil jumlah (slot 13)
    private val amountDeltas = mapOf(10 to -10, 11 to -5, 12 to -1, 14 to 1, 15 to 5, 16 to 10)
    // Batas atas satuan pilihan: normal = 64 buku, stack = 64 stack (1 stack = 64 buku)
    private val maxAmount = 64
    private val booksPerStack = 64

    private val sessions = ConcurrentHashMap<UUID, BulkSession>()

    private fun color(text: String): Component =
        LegacyComponentSerializer.legacyAmpersand().deserialize(text).decoration(TextDecoration.ITALIC, false)

    private fun fmt(n: Int): String = "%,d".format(n)

    private fun session(player: Player): BulkSession = sessions.getOrPut(player.uniqueId) { BulkSession() }

    private fun booksOf(s: BulkSession): Int = if (s.stackMode) s.amount * booksPerStack else s.amount

    private fun namedItem(material: Material, name: String, lore: List<String>): ItemStack {
        val item = ItemStack(material)
        val meta = item.itemMeta
        meta.displayName(color(name))
        meta.lore(lore.map { color(it) })
        item.itemMeta = meta
        return item
    }

    private fun glow(item: ItemStack) {
        val meta = item.itemMeta
        meta.addEnchant(Enchantment.UNBREAKING, 1, true)
        item.itemMeta = meta
    }

    private fun profileItem(player: Player): ItemStack {
        val item = ItemStack(Material.PLAYER_HEAD)
        val meta = item.itemMeta as SkullMeta
        meta.owningPlayer = player
        meta.displayName(color("&e&lᴘʀᴏꜰɪʟ &f${player.name}"))
        meta.lore(listOf(
            color("&7EXP kamu: &a${fmt(player.totalExperience)}"),
            color("&7Pilih grup untuk mulai"),
        ))
        item.itemMeta = meta
        return item
    }

    fun openMain(player: Player) {
        val holder = BulkHolder("main")
        val inv = Bukkit.createInventory(holder, 27, color("&b&lʙᴜʟᴋ ᴄᴇ"))
        holder.inv = inv
        groups.forEachIndexed { idx, g ->
            val item = ItemStack(g.material)
            val meta = item.itemMeta
            meta.displayName(color("${g.color}&l${g.smallCaps} &7(Click)"))
            meta.lore(listOf(
                color("&7Buku right-click acak grup ${g.color}${g.smallCaps}&7."),
                color("&7Harga: &b${fmt(g.price)} EXP&7/buku"),
                color("&7Saldo EXP: &a${fmt(player.totalExperience)}"),
                color(""),
                color("&eKlik untuk beli massal"),
            ))
            item.itemMeta = meta
            inv.setItem(groupSlots[idx], item)
        }
        inv.setItem(4, profileItem(player))
        player.openInventory(inv)
    }

    fun openDetail(player: Player, groupName: String) {
        val g = groups.firstOrNull { it.name == groupName } ?: return
        val s = session(player)
        s.group = g.name
        s.amount = s.amount.coerceIn(1, maxAmount)
        val holder = BulkHolder("detail")
        val inv = Bukkit.createInventory(holder, 27, color("&b&lʙᴜʟᴋ ᴄᴇ ${g.color}${g.smallCaps}"))
        holder.inv = inv

        // Toggle mode NORMAL (2) / STACK (6) mengapit sampel item (4) — simetris
        val normalToggle = namedItem(
            if (s.stackMode) Material.GRAY_STAINED_GLASS_PANE else Material.LIME_STAINED_GLASS_PANE,
            "&f&lɴᴏʀᴍᴀʟ",
            listOf("&7Beli per buku (maks 64)"),
        )
        if (!s.stackMode) glow(normalToggle)
        inv.setItem(2, normalToggle)

        val stackToggle = namedItem(
            if (s.stackMode) Material.LIME_STAINED_GLASS_PANE else Material.GRAY_STAINED_GLASS_PANE,
            "&f&lꜱᴛᴀᴄᴋ &7(x64)",
            listOf("&7Beli per stack (1 stack = 64 buku, maks 64 stack)"),
        )
        if (s.stackMode) glow(stackToggle)
        inv.setItem(6, stackToggle)

        // Sampel item yang akan diterima (right-click book grup ini), tengah atas
        try {
            inv.setItem(4, AEAPI.getRightClickBook(g.name))
        } catch (e: Exception) {
            inv.setItem(4, namedItem(Material.FIREWORK_STAR, "${g.color}&l${g.smallCaps} &7book", listOf("&7Contoh buku ${g.color}${g.smallCaps}")))
        }

        // Baris tengah: -10 -5 -1 [jumlah] +1 +5 +10 (simetris mengapit slot 13)
        for ((slot, delta) in amountDeltas) {
            val label = if (delta > 0) "+$delta" else "$delta"
            val mat = if (delta > 0) Material.LIME_STAINED_GLASS_PANE else Material.RED_STAINED_GLASS_PANE
            inv.setItem(slot, namedItem(mat, "&e&l$label", listOf("&7Klik untuk mengubah jumlah")))
        }

        val books = booksOf(s)
        val cost = g.price * books
        val displayName = if (s.stackMode) "&e&l${s.amount} stack" else "&e&lx${s.amount}"
        val displayLore = mutableListOf(
            "&7Total: &b${fmt(cost)} EXP",
            "&7Saldo EXP: &a${fmt(player.totalExperience)}",
            if (player.totalExperience >= cost) "&aCukup EXP" else "&cEXP tidak cukup!",
        )
        if (s.stackMode) displayLore.add(0, "&7= ${fmt(books)} buku")
        inv.setItem(13, namedItem(Material.NAME_TAG, displayName, displayLore))

        // Baris bawah simetris: Kembali (19) — Total (22) — BELI (25)
        inv.setItem(19, namedItem(Material.ARROW, "&c&lKembali", listOf("&7Kembali ke pemilihan grup")))
        inv.setItem(22, namedItem(Material.PAPER, "&e&lᴛᴏᴛᴀʟ", listOf(
            if (s.stackMode) "&7${s.amount} stack × 64 × ${fmt(g.price)} EXP" else "&7${s.amount} × ${fmt(g.price)} EXP",
            "&7Total: &b${fmt(cost)} EXP",
            "&7Saldo EXP: &a${fmt(player.totalExperience)}",
        )))
        inv.setItem(25, namedItem(Material.LIME_DYE, "&a&lʙᴇʟɪ ꜱᴇᴋᴀʀᴀɴɢ", listOf(
            "&7${fmt(books)} buku ${g.color}${g.smallCaps}",
            "&7Total: &b${fmt(cost)} EXP",
            "&eKlik untuk membeli",
            "&cItem berlebihan akan dijatuhkan ke tanah",
        )))

        player.openInventory(inv)
    }

    fun handleClick(event: InventoryClickEvent) {
        val holder = event.inventory.holder as? BulkHolder ?: return
        event.isCancelled = true
        val player = event.whoClicked as? Player ?: return
        val s = session(player)

        if (holder.page == "main") {
            val idx = groupSlots.indexOf(event.rawSlot)
            if (idx >= 0) {
                s.amount = 1
                s.stackMode = false
                openDetail(player, groups[idx].name)
            }
            return
        }

        // detail
        val delta = amountDeltas[event.rawSlot]
        when {
            event.rawSlot == 19 -> openMain(player)
            event.rawSlot == 25 -> buy(player)
            event.rawSlot == 2 -> {
                s.stackMode = false
                s.amount = s.amount.coerceIn(1, maxAmount)
                s.group?.let { openDetail(player, it) }
            }
            event.rawSlot == 6 -> {
                s.stackMode = true
                s.amount = s.amount.coerceIn(1, maxAmount)
                s.group?.let { openDetail(player, it) }
            }
            delta != null -> {
                s.amount = (s.amount + delta).coerceIn(1, maxAmount)
                s.group?.let { openDetail(player, it) }
            }
        }
    }

    fun handleDrag(event: InventoryDragEvent) {
        if (event.inventory.holder is BulkHolder) {
            event.isCancelled = true
        }
    }

    private fun buy(player: Player) {
        val s = session(player)
        val g = groups.firstOrNull { it.name == s.group } ?: return
        val books = booksOf(s)
        val cost = g.price * books

        if (player.totalExperience < cost) {
            player.playSound(player.location, "entity.villager.no", 1f, 1f)
            player.sendMessage(color("&cEXP tidak cukup! Butuh &b${fmt(cost)} EXP&c, saldo kamu &a${fmt(player.totalExperience)}&c."))
            return
        }

        player.giveExp(-cost)
        var given = 0
        val overflow = mutableListOf<ItemStack>()
        try {
            repeat(books) {
                val book = AEAPI.getRightClickBook(g.name)
                val leftover = player.inventory.addItem(book)
                overflow.addAll(leftover.values)
                given++
            }
            if (overflow.isNotEmpty()) {
                // Gabungkan buku identik jadi stack utuh, jatuhkan di satu titik di depan
                // pemain dengan kecepatan nol agar tidak menyebar (anti-lag entity).
                val merged = mutableListOf<Pair<ItemStack, Int>>()
                for (stack in overflow) {
                    val idx = merged.indexOfFirst { it.first.isSimilar(stack) }
                    if (idx >= 0) {
                        merged[idx] = merged[idx].first to (merged[idx].second + stack.amount)
                    } else {
                        val sample = stack.clone()
                        sample.amount = 1
                        merged.add(sample to stack.amount)
                    }
                }
                val dropPos = player.location.clone().add(0.0, 0.5, 0.0)
                val dir = player.location.direction.clone().setY(0.0)
                if (dir.lengthSquared() > 0.0001) {
                    dropPos.add(dir.normalize().multiply(1.5))
                }
                for ((sample, count) in merged) {
                    var remaining = count
                    while (remaining > 0) {
                        val n = minOf(remaining, 64)
                        val drop = sample.clone()
                        drop.amount = n
                        player.world.dropItem(dropPos, drop) { entity ->
                            entity.velocity = Vector(0.0, 0.0, 0.0)
                            entity.pickupDelay = 0
                        }
                        remaining -= n
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            player.sendMessage(color("&cTerjadi error saat membuat buku. Hubungi admin."))
            return
        }

        player.playSound(player.location, "entity.player.levelup", 1f, 1f)
        player.sendMessage(color("&aBerhasil membeli &e$given ${g.color}${g.smallCaps} &abuku (&b${fmt(cost)} EXP&a)."))
        openDetail(player, g.name)
    }
}
