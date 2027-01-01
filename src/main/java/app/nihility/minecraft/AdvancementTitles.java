package app.nihility.minecraft;

import org.bukkit.ChatColor;
import org.bukkit.advancement.Advancement;

import java.lang.reflect.Method;

/**
 * Finds the title of an advancement, like "Diamonds!".
 * Spigot and Paper have different methods for this and old versions have none, so they're looked up by name.
 */
final class AdvancementTitles {
    private AdvancementTitles() {
    }

    /** Returns null if Minecraft doesn't announce this advancement in chat. */
    static String find(Advancement advancement) {
        String key = advancement.getKey().getKey();
        if (key.startsWith("recipes/")) return null;

        Method getDisplay;
        try {
            getDisplay = Advancement.class.getMethod("getDisplay");
        } catch (NoSuchMethodException e) {
            return key.endsWith("/root") ? null : titleFromKey(key);
        }

        try {
            Object display = getDisplay.invoke(advancement);
            if (display == null) return null;
            Class<?> type = getDisplay.getReturnType();
            return type.getName().startsWith("io.papermc.") ? paperTitle(type, display) : spigotTitle(type, display);
        } catch (ReflectiveOperationException e) {
            return titleFromKey(key);
        }
    }

    private static String spigotTitle(Class<?> type, Object display) throws ReflectiveOperationException {
        if (!(boolean) type.getMethod("shouldAnnounceChat").invoke(display)) return null;
        return ChatColor.stripColor((String) type.getMethod("getTitle").invoke(display));
    }

    private static String paperTitle(Class<?> type, Object display) throws ReflectiveOperationException {
        if (!(boolean) type.getMethod("doesAnnounceToChat").invoke(display)) return null;
        Object title = type.getMethod("title").invoke(display);
        Class<?> component = Class.forName("net.kyori.adventure.text.Component");
        Class<?> serializer = Class.forName("net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer");
        Object plainText = serializer.getMethod("plainText").invoke(null);
        return (String) serializer.getMethod("serialize", component).invoke(plainText, title);
    }

    private static String titleFromKey(String key) {
        StringBuilder title = new StringBuilder();
        for (String word : key.substring(key.lastIndexOf('/') + 1).split("_")) {
            if (word.isEmpty()) continue;
            if (title.length() > 0) title.append(' ');
            title.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return title.toString();
    }
}
