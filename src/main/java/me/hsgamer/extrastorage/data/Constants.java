package me.hsgamer.extrastorage.data;

import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Constants {

    public static final String INVALID = "__INVALID__";
    private static final String PREFIX = "exstorage";
    public static final String STORAGE_UNLIMITED_PERMISSION = PREFIX + ".storage.unlimited";
    public static final String STORAGE_PICKUP_PERMISSION = PREFIX + ".storage.pickup";
    public static final String PLAYER_HELP_PERMISSION = PREFIX + ".command.player.help";
    public static final String PLAYER_OPEN_PERMISSION = PREFIX + ".command.player.open";
    public static final String PLAYER_TOGGLE_PERMISSION = PREFIX + ".command.player.toggle";
    public static final String PLAYER_FILTER_PERMISSION = PREFIX + ".command.player.filter";
    public static final String PLAYER_PARTNER_PERMISSION = PREFIX + ".command.player.partner";
    public static final String PLAYER_SELL_PERMISSION = PREFIX + ".command.player.sell";
    public static final String PLAYER_WITHDRAW_PERMISSION = PREFIX + ".command.player.withdraw";
    public static final String PLAYER_DEPOSIT_PERMISSION = PREFIX + ".command.player.deposit";
    public static final String ADMIN_HELP_PERMISSION = PREFIX + ".command.admin.help";
    public static final String ADMIN_OPEN_PERMISSION = PREFIX + ".command.admin.open";
    public static final String ADMIN_SPACE_PERMISSION = PREFIX + ".command.admin.space";
    public static final String ADMIN_ADD_PERMISSION = PREFIX + ".command.admin.add";
    public static final String ADMIN_SUBTRACT_PERMISSION = PREFIX + ".command.admin.subtract";
    public static final String ADMIN_SET_PERMISSION = PREFIX + ".command.admin.set";
    public static final String ADMIN_RESET_PERMISSION = PREFIX + ".command.admin.reset";
    public static final String ADMIN_WHITELIST_PERMISSION = PREFIX + ".command.admin.whitelist";
    public static final String ADMIN_RELOAD_PERMISSION = PREFIX + ".command.admin.reload";

    public static final List<Permission> PERMISSIONS = Arrays.asList(
            permission(PREFIX + ".*", PermissionDefault.OP, "Allows the player to access everything of the plugin."),
            permission(STORAGE_UNLIMITED_PERMISSION, PermissionDefault.OP, "Allows the player to have unlimited storage space."),
            permission(STORAGE_PICKUP_PERMISSION, PermissionDefault.TRUE, "Allows the player to pick up items to their storage."),
            permission(PREFIX + ".command.*", PermissionDefault.FALSE, "Allows the player to use all commands.",
                    PREFIX + ".command.player.*", PREFIX + ".command.admin.*"),
            permission(PREFIX + ".command.player.*", PermissionDefault.FALSE, "Allows the player to use all player commands.",
                    PLAYER_HELP_PERMISSION, PLAYER_OPEN_PERMISSION, PLAYER_TOGGLE_PERMISSION, PLAYER_FILTER_PERMISSION,
                    PLAYER_PARTNER_PERMISSION, PLAYER_SELL_PERMISSION, PLAYER_WITHDRAW_PERMISSION, PLAYER_DEPOSIT_PERMISSION),
            permission(PLAYER_HELP_PERMISSION, PermissionDefault.TRUE, "Allows the player to use help page command"),
            permission(PLAYER_OPEN_PERMISSION, PermissionDefault.TRUE, "Allows the player to open their (partner) storage."),
            permission(PLAYER_TOGGLE_PERMISSION, PermissionDefault.OP, "Allows the player to change their storage usage status."),
            permission(PLAYER_FILTER_PERMISSION, PermissionDefault.OP, "Allows the player to use their filter."),
            permission(PLAYER_PARTNER_PERMISSION, PermissionDefault.OP, "Allows the player to manage their partners."),
            permission(PLAYER_SELL_PERMISSION, PermissionDefault.OP, "Allows the player to sell their items quickly."),
            permission(PLAYER_WITHDRAW_PERMISSION, PermissionDefault.OP, "Allows the player to withdraw items by using the command."),
            permission(PLAYER_DEPOSIT_PERMISSION, PermissionDefault.OP, "Allows the player to deposit items by using the command."),
            permission(PREFIX + ".command.admin.*", PermissionDefault.FALSE, "Allows the player to use all admin commands.",
                    ADMIN_HELP_PERMISSION, ADMIN_OPEN_PERMISSION, ADMIN_SPACE_PERMISSION, ADMIN_ADD_PERMISSION,
                    ADMIN_SUBTRACT_PERMISSION, ADMIN_SET_PERMISSION, ADMIN_RESET_PERMISSION, ADMIN_WHITELIST_PERMISSION,
                    ADMIN_RELOAD_PERMISSION),
            permission(ADMIN_HELP_PERMISSION, PermissionDefault.OP, "Allows the player to view the admin help page."),
            permission(ADMIN_OPEN_PERMISSION, PermissionDefault.OP, "Allows the player to open the storage of another player."),
            permission(ADMIN_SPACE_PERMISSION, PermissionDefault.OP, "Allows the player to increase (or change) the storage space."),
            permission(ADMIN_ADD_PERMISSION, PermissionDefault.OP, "Allows the player to add item quantity to the storage."),
            permission(ADMIN_SUBTRACT_PERMISSION, PermissionDefault.OP, "Allows the player to subtract item quantity to the storage."),
            permission(ADMIN_SET_PERMISSION, PermissionDefault.OP, "Allows the player to set their item quantity in the storage."),
            permission(ADMIN_RESET_PERMISSION, PermissionDefault.OP, "Allows the player to reset item quantity."),
            permission(ADMIN_WHITELIST_PERMISSION, PermissionDefault.OP, "Allows the player to change the Whitelist option."),
            permission(ADMIN_RELOAD_PERMISSION, PermissionDefault.OP, "Allows the player to reload the configuration.")
    );

    private static Permission permission(String name, PermissionDefault defaultValue, String description, String... children) {
        Map<String, Boolean> childPermissions = new HashMap<>();
        for (String child : children) {
            childPermissions.put(child, true);
        }
        return new Permission(name, description, defaultValue, childPermissions);
    }

    private Constants() {
    }

}
