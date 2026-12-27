package me.hsgamer.extrastorage.manager;

import io.github.projectunified.craftcommand.bukkit.BukkitCommandManager;
import io.github.projectunified.craftcommand.exception.CommandException;
import io.github.projectunified.minelib.spigot.plugin.base.Loadable;
import me.hsgamer.extrastorage.Debug;
import me.hsgamer.extrastorage.ExtraStorage;
import me.hsgamer.extrastorage.api.user.User;
import me.hsgamer.extrastorage.command.AdminCommand;
import me.hsgamer.extrastorage.command.PlayerCommand;
import me.hsgamer.extrastorage.config.MessageConfig;
import me.hsgamer.extrastorage.util.Utils;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.logging.Level;

public class CommandManager implements Loadable {
    private final ExtraStorage plugin;
    private BukkitCommandManager commandManager;

    public CommandManager(ExtraStorage plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        commandManager = new BukkitCommandManager(plugin) {
            @Override
            public String formatMessage(String key, String defaultValue, Object... args) {
                if (key.equals("player-not-found")) {
                    return plugin.get(MessageConfig.class).fail().playerNotFound();
                }
                return super.formatMessage(key, defaultValue, args);
            }

            @Override
            protected void sendMessage(CommandSender sender, String message) {
                sender.sendMessage(Utils.formatMessage(message));
            }

            @Override
            public void handleException(CommandSender sender, Exception exception) {
                if (exception instanceof CommandException) {
                    Debug.log("Command error for " + sender.getName() + ": " + exception.getMessage());
                } else {
                    plugin.getLogger().log(Level.SEVERE, "Unexpected error when executing a command for " + sender.getName(), exception);
                }
                super.handleException(sender, exception);
            }
        };
        commandManager.registerSenderResolver(User.class, sender -> {
            if (sender instanceof Player) {
                return plugin.get(UserManager.class).getUser((Player) sender);
            }
            throw new CommandException(Utils.formatMessage(plugin.get(MessageConfig.class).fail().onlyPlayers()));
        });
        commandManager.register(new PlayerCommand(plugin));
        commandManager.register(new AdminCommand(plugin));
        commandManager.syncCommand();
    }

    @Override
    public void disable() {
        if (commandManager != null) {
            commandManager.unregisterAll();
        }
    }

    public BukkitCommandManager getCommandManager() {
        return commandManager;
    }
}
