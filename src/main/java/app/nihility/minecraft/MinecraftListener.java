package app.nihility.minecraft;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;

final class MinecraftListener implements Listener {
    private final NihilityClient client;
    private final FileConfiguration config;
    private final boolean onlyPublicChat;

    MinecraftListener(NihilityClient client, FileConfiguration config) {
        this.client = client;
        this.config = config;
        this.onlyPublicChat = config.getBoolean("only-public-chat", true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!isOn("chat")) return;
        if (onlyPublicChat && event.getRecipients().size() < Bukkit.getOnlinePlayers().size()) return;
        client.send("chat", event.getPlayer().getName(), ChatColor.stripColor(event.getMessage()));
    }

    // Vanish plugins remove the join and leave messages, so those players aren't announced on Discord either.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (isOn("joins-and-leaves") && hasText(event.getJoinMessage())) client.send("join", event.getPlayer().getName(), "");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        if (isOn("joins-and-leaves") && hasText(event.getQuitMessage())) client.send("leave", event.getPlayer().getName(), "");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (isOn("deaths") && hasText(event.getDeathMessage())) {
            client.send("death", event.getEntity().getName(), ChatColor.stripColor(event.getDeathMessage()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (!isOn("advancements")) return;
        String title = AdvancementTitles.find(event.getAdvancement());
        if (title != null) client.send("advancement", event.getPlayer().getName(), title);
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (isOn("server-start-and-stop") && event.getType() == ServerLoadEvent.LoadType.STARTUP) client.send("start", "", "");
    }

    private boolean isOn(String key) {
        return config.getBoolean("send." + key);
    }

    private static boolean hasText(String message) {
        return message != null && !message.isEmpty();
    }
}
