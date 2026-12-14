package me.server.board;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;
import org.bukkit.NamespacedKey;

import java.util.*;

public final class PastelBoard extends JavaPlugin implements Listener {
    private NamespacedKey hidden;

    @Override public void onEnable() {
        saveDefaultConfig();
        hidden = new NamespacedKey(this, "hidden");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, () -> getServer().getOnlinePlayers().forEach(this::update), 20L, 20L);
    }

    @Override public void onDisable() {
        getServer().getOnlinePlayers().forEach(this::hide);
    }

    private boolean isHidden(Player p) { return p.getPersistentDataContainer().has(hidden); }

    private void hide(Player p) {
        if (p.getScoreboard().getObjective("pastel") != null)
            p.setScoreboard(getServer().getScoreboardManager().getMainScoreboard());
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) {
        getServer().getScheduler().runTaskLater(this, () -> {
            if (e.getPlayer().isOnline()) update(e.getPlayer());
        }, 20L);
    }

    // ---------- ข้อมูลจากปลั๊กอินอื่น (ไม่มีก็แสดง -) ----------
    private String money(Player p) {
        var shop = getServer().getPluginManager().getPlugin("AdvancedShop");
        if (shop == null || !shop.isEnabled()) return "-";
        try {
            Object economy = shop.getClass().getField("economy").get(shop);
            Object account = economy.getClass().getMethod("account", UUID.class).invoke(economy, p.getUniqueId());
            if (account == null) return "0.00";
            long cents = account.getClass().getField("balance").getLong(account);
            return String.format("%,.2f", cents / 100.0);
        } catch (ReflectiveOperationException e) {
            return "-";
        }
    }

    private String clan(Player p) {
        var plugin = getServer().getPluginManager().getPlugin("Clan");
        if (plugin == null || !plugin.isEnabled()) return "-";
        try {
            var method = plugin.getClass().getDeclaredMethod("of", UUID.class);
            method.setAccessible(true);
            Object clan = method.invoke(plugin, p.getUniqueId());
            if (clan == null) return "ยังไม่มี";
            var name = clan.getClass().getDeclaredField("name");
            name.setAccessible(true);
            return String.valueOf(name.get(clan));
        } catch (ReflectiveOperationException e) {
            return "-";
        }
    }

    // ---------- สกอร์บอร์ด ----------
    private void update(Player p) {
        if (isHidden(p)) return;
        Scoreboard board = p.getScoreboard();
        Objective objective = board.getObjective("pastel");
        if (objective == null) {
            board = getServer().getScoreboardManager().getNewScoreboard();
            objective = board.registerNewObjective("pastel", Criteria.DUMMY, Component.empty());
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            objective.numberFormat(NumberFormat.blank());   // ซ่อนตัวเลขสีแดง
            p.setScoreboard(board);
        }
        TagResolver tags = TagResolver.resolver(
                Placeholder.unparsed("player", p.getName()),
                Placeholder.unparsed("money", money(p)),
                Placeholder.unparsed("clan", clan(p)),
                Placeholder.unparsed("online", String.valueOf(getServer().getOnlinePlayers().size())),
                Placeholder.unparsed("ping", String.valueOf(p.getPing())));
        var mm = MiniMessage.miniMessage();
        objective.displayName(mm.deserialize(getConfig().getString("title", ""), tags));
        List<String> lines = getConfig().getStringList("lines");
        int size = Math.min(15, lines.size());
        for (int i = 0; i < 15; i++) {
            String entry = "line" + i;
            if (i >= size) { board.resetScores(entry); continue; }
            Score score = objective.getScore(entry);
            score.setScore(size - i);
            score.customName(mm.deserialize(lines.get(i), tags));
        }
    }

    @Override public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (cmd.getName().equals("sbreload")) {
            reloadConfig();
            s.sendMessage("โหลด config แล้ว");
            return true;
        }
        if (!(s instanceof Player p)) return true;
        boolean show = a.length == 0 ? isHidden(p) : a[0].equalsIgnoreCase("on");
        if (a.length > 0 && !show && !a[0].equalsIgnoreCase("off")) return false;
        if (show) {
            p.getPersistentDataContainer().remove(hidden);
            update(p);
        } else {
            p.getPersistentDataContainer().set(hidden, PersistentDataType.BYTE, (byte) 1);
            hide(p);
        }
        p.sendMessage(MiniMessage.miniMessage().deserialize(show
                ? "<#b5ead7>✿ เปิดสกอร์บอร์ดแล้ว" : "<#ffdac1>☁ ปิดสกอร์บอร์ดแล้ว"));
        return true;
    }
}
