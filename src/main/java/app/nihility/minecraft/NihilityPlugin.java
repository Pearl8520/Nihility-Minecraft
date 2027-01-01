package app.nihility.minecraft;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class NihilityPlugin extends JavaPlugin {
    private NihilityClient client;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        String code = getConfig().getString("code", "").trim();
        if (code.isEmpty()) {
            getLogger().warning("No code set. Get one from /guild-settings > Minecraft in Discord, put it in plugins/Nihility/config.yml and restart the server.");
            return;
        }

        client = new NihilityClient(code, getDescription().getVersion(), getLogger(), this::showDiscordMessage);
        client.start();
        getServer().getPluginManager().registerEvents(new MinecraftListener(client, getConfig()), this);
    }

    @Override
    public void onDisable() {
        if (client == null) return;
        if (getConfig().getBoolean("send.server-start-and-stop")) client.send("stop", "", "");
        client.stop();
    }

    private void showDiscordMessage(String name, String message) {
        if (!isEnabled()) return;
        String text = ChatColor.translateAlternateColorCodes('&', getConfig().getString("discord-format", "[Discord] {name}: {message}"))
                .replace("{name}", ChatColor.stripColor(name))
                .replace("{message}", ChatColor.stripColor(message));

        Bukkit.getScheduler().runTask(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) player.sendMessage(text);
            Bukkit.getConsoleSender().sendMessage(text);
        });
    }
}
