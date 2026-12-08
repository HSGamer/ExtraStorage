package me.hsgamer.extrastorage.listener;

import com.songoda.ultimatestacker.api.UltimateStackerApi;
import com.songoda.ultimatestacker.api.modules.stack.item.StackedItem;
import com.songoda.ultimatestacker.api.modules.stack.item.StackedItemManager;
import dev.rosewood.rosestacker.api.RoseStackerAPI;
import io.github.projectunified.minelib.spigot.plugin.base.Loadable;
import io.github.projectunified.minelib.spigot.scheduler.location.LocationScheduler;
import me.hsgamer.extrastorage.Debug;
import me.hsgamer.extrastorage.ExtraStorage;
import me.hsgamer.extrastorage.api.storage.Storage;
import me.hsgamer.extrastorage.api.user.User;
import me.hsgamer.extrastorage.config.SettingConfig;
import me.hsgamer.extrastorage.data.Constants;
import me.hsgamer.extrastorage.manager.CacheManager;
import me.hsgamer.extrastorage.manager.UserManager;
import me.hsgamer.extrastorage.util.ItemUtil;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.math.BigInteger;
import java.util.Objects;
import java.util.function.Consumer;

public class PickupListener implements Loadable {
    private static final boolean ENTITY_PICKUP_ITEM_EVENT_AVAILABLE = isEntityPickupItemEventAvailable();
    private final ExtraStorage instance;
    private final Listener listenerInstance = new Listener() {
    };
    private PickupHandler pickupHandler;

    public PickupListener(ExtraStorage instance) {
        this.instance = instance;
    }

    private static boolean isEntityPickupItemEventAvailable() {
        try {
            Class.forName("org.bukkit.event.entity.EntityPickupItemEvent");
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    @Override
    public void enable() {
        this.pickupHandler = getPickupHandler();
        EventPriority priority = pickupHandler.getPickupPriority();
        if (ENTITY_PICKUP_ITEM_EVENT_AVAILABLE) {
            EntityPickupEvent.register(instance, listenerInstance, priority, this::onPickup);
        } else {
            PlayerPickupEvent.register(instance, listenerInstance, priority, this::onPickup);
        }
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(listenerInstance);
    }

    private PickupHandler getPickupHandler() {
        PluginManager pluginManager = instance.getServer().getPluginManager();
        if (pluginManager.isPluginEnabled("WildStacker")) {
            return new PickupHandler() {
                private final boolean problem = checkProblem();

                private boolean isWildStackerCancellationSupported(String version) {
                    String[] split = version.split("[.-]");
                    try {
                        int year = Integer.parseInt(split[0]);
                        int release = split.length > 1 ? Integer.parseInt(split[1]) : 0;
                        return year > 2026 || (year == 2026 && release >= 1);
                    } catch (NumberFormatException e) {
                        return false;
                    }
                }

                private boolean isWildStackerFixStackEnabled(Plugin wildStacker) {
                    File configFile = new File(wildStacker.getDataFolder(), "config.yml");
                    return configFile.isFile() && YamlConfiguration.loadConfiguration(configFile).getBoolean("items.fix-stack", false);
                }

                private boolean checkProblem() {
                    final Plugin wildStacker = Objects.requireNonNull(pluginManager.getPlugin("WildStacker"));
                    final String version = wildStacker.getDescription().getVersion();
                    if (!isWildStackerCancellationSupported(version)) {
                        instance.getLogger().warning("Pickup to storage is disabled: WildStacker " + version + " is too old, 2026.1 or newer is required.");
                        return true;
                    }
                    // with fix-stack, a stack bigger than the max stack size is exposed as the max stack size
                    // only, so the amount beyond it is lost when the pickup is handled by the storage
                    if (isWildStackerFixStackEnabled(wildStacker)) {
                        instance.getLogger().warning("Pickup to storage is disabled: set 'items.fix-stack' to false in WildStacker's config.yml to enable it.");
                        return true;
                    }
                    return false;
                }

                @Override
                public boolean hasProblem() {
                    return problem;
                }

                @Override
                public EventPriority getPickupPriority() {
                    return EventPriority.LOWEST;
                }

                @Override
                public int getAmount(Item entity, ItemStack item, int remaining) {
                    return item.getAmount() + remaining;
                }

                @Override
                public void applyAmount(Item entity, ItemStack item, int amount) {
                    // The item in the event may be that temporary item, and writing to it changes nothing
                    // in the world. Removing it makes WildStacker remove the real stack as well.
                    ItemStack residual = item.clone();
                    residual.setAmount(amount);
                    Location location = entity.getLocation();
                    World world = entity.getWorld();
                    entity.remove();
                    // WildStacker only skips stacking items that can never be picked up, so it stacks the leftover
                    // back into the stack that is removed above. Drop it on the next tick, after that stack is
                    // really gone. This can become a plain drop once WildStacker stops stacking into a removed stack.
                    Debug.log("[WildStacker] dropping the leftover " + amount + " at " + location);
                    LocationScheduler.get(instance, location).runLater(() -> world.dropItem(location, residual), 1);
                }
            };
        } else if (pluginManager.isPluginEnabled("UltimateStacker"))
            return new NullableStackedItemHandler<StackedItem>() {
                private final boolean problem = checkProblem();

                private boolean checkProblem() {
                    final String version = Objects.requireNonNull(pluginManager.getPlugin("UltimateStacker")).getDescription().getVersion();
                    // the version can carry a suffix, like 5.0.0-SNAPSHOT
                    try {
                        if (Integer.parseInt(version.split("[.-]")[0]) == 5) {
                            return false;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                    instance.getLogger().warning("Pickup to storage is disabled: UltimateStacker " + version + " is not supported, 5.x.x is required.");
                    return true;
                }

                @Override
                public boolean hasProblem() {
                    return problem;
                }

                @Override
                public @Nullable StackedItem getStackedItem(Item entity) {
                    StackedItemManager manager = UltimateStackerApi.getItemManager();
                    assert manager != null;
                    return manager.getStackedItem(entity);
                }

                @Override
                public int getStackAmount(StackedItem stackedItem) {
                    BigInteger amount = stackedItem.getAmount();
                    // an amount beyond an item stack cannot be moved without losing the rest of it
                    if (amount.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0) return 0;
                    return amount.intValue();
                }

                @Override
                public void setStackAmount(StackedItem stackedItem, int amount) {
                    stackedItem.setAmount(BigInteger.valueOf(amount));
                }
            };
        else if (pluginManager.isPluginEnabled("RoseStacker"))
            return new NullableStackedItemHandler<dev.rosewood.rosestacker.stack.StackedItem>() {
                @Override
                public EventPriority getPickupPriority() {
                    return EventPriority.LOWEST;
                }

                @Override
                public @Nullable dev.rosewood.rosestacker.stack.StackedItem getStackedItem(Item entity) {
                    return RoseStackerAPI.getInstance().getStackedItem(entity);
                }

                @Override
                public int getStackAmount(dev.rosewood.rosestacker.stack.StackedItem stackedItem) {
                    return stackedItem.getStackSize();
                }

                @Override
                public void setStackAmount(dev.rosewood.rosestacker.stack.StackedItem stackedItem, int amount) {
                    stackedItem.setStackSize(amount);
                }
            };
        else
            return new PickupHandler() {
                @Override
                public int getAmount(Item entity, ItemStack item, int remaining) {
                    return item.getAmount() + remaining;
                }

                @Override
                public void applyAmount(Item entity, ItemStack item, int amount) {
                    item.setAmount(amount);
                    entity.setItemStack(item);
                }
            };
    }

    private void onPickup(PickupEvent event) {
        if (!instance.get(SettingConfig.class).pickupToStorage()) return;
        Player player = event.getPlayer();
        if (player == null) return;

        if (pickupHandler.hasProblem()) return;

        Item entity = event.getItem();
        if (instance.get(CacheManager.class).isBlacklistedWorld(entity.getWorld())) return;
        ItemStack item = entity.getItemStack().clone();

        User user = instance.get(UserManager.class).getUser(player);
        if (!user.hasPermission(Constants.STORAGE_PICKUP_PERMISSION)) return;

        String validKey = ItemUtil.toMaterialKey(item);
        if (instance.get(CacheManager.class).getBlacklist().contains(validKey) || (instance.get(SettingConfig.class).limitWhitelist() && !instance.get(CacheManager.class).getWhitelist().contains(validKey)))
            return;

        Storage storage = user.getStorage();
        if (!storage.canStore(item)) return;

        int amount = pickupHandler.getAmount(entity, item, event.getRemaining());
        // nothing to store, or a stack that cannot be moved without losing items
        if (amount < 1) return;
        int stored = storage.consumeStack(item, amount,
                residual -> pickupHandler.applyAmount(entity, item, residual),
                entity::remove,
                ListenerUtil.getStoredNotifier(player));
        if (stored > 0) event.setCancelled(true);
    }

    private interface PickupEvent {
        Player getPlayer();

        Item getItem();

        int getRemaining();

        void setCancelled(boolean cancelled);
    }

    private interface PickupHandler {
        default EventPriority getPickupPriority() {
            return EventPriority.LOW;
        }

        default boolean hasProblem() {
            return false;
        }

        /**
         * @return the amount of the stack, or 0 if the pickup must not be handled
         */
        int getAmount(Item entity, ItemStack item, int remaining);

        void applyAmount(Item entity, ItemStack item, int amount);
    }

    /**
     * A handler for stacker plugins whose stacked item is nullable, meaning the item is not always one of their stacks.
     * When the item is not a stack of the plugin, it is handled the vanilla way.
     */
    private interface NullableStackedItemHandler<T> extends PickupHandler {
        /**
         * @return the stack of the plugin that the item belongs to, or null if the item is not one of their stacks
         */
        @Nullable
        T getStackedItem(Item entity);

        /**
         * @return the amount of the stack, or 0 if the pickup must not be handled
         */
        int getStackAmount(T stackedItem);

        void setStackAmount(T stackedItem, int amount);

        @Override
        default int getAmount(Item entity, ItemStack item, int remaining) {
            T stackedItem = getStackedItem(entity);
            return stackedItem != null ? getStackAmount(stackedItem) : item.getAmount() + remaining;
        }

        @Override
        default void applyAmount(Item entity, ItemStack item, int amount) {
            T stackedItem = getStackedItem(entity);
            if (stackedItem != null) {
                setStackAmount(stackedItem, amount);
            } else {
                item.setAmount(amount);
                entity.setItemStack(item);
            }
        }
    }

    private static final class EntityPickupEvent implements PickupEvent {
        private final EntityPickupItemEvent event;

        private EntityPickupEvent(EntityPickupItemEvent event) {
            this.event = event;
        }

        static void register(JavaPlugin plugin, Listener listener, EventPriority priority, Consumer<PickupEvent> handler) {
            plugin.getServer().getPluginManager().registerEvent(EntityPickupItemEvent.class, listener, priority,
                    (l, event) -> handler.accept(new EntityPickupEvent((EntityPickupItemEvent) event)), plugin, true);
        }

        @Override
        public Player getPlayer() {
            return event.getEntity() instanceof Player ? (Player) event.getEntity() : null;
        }

        @Override
        public Item getItem() {
            return event.getItem();
        }

        @Override
        public int getRemaining() {
            return event.getRemaining();
        }

        @Override
        public void setCancelled(boolean cancelled) {
            event.setCancelled(cancelled);
        }
    }

    @SuppressWarnings("deprecation")
    private static final class PlayerPickupEvent implements PickupEvent {
        private final PlayerPickupItemEvent event;

        private PlayerPickupEvent(PlayerPickupItemEvent event) {
            this.event = event;
        }

        static void register(JavaPlugin plugin, Listener listener, EventPriority priority, Consumer<PickupEvent> handler) {
            plugin.getServer().getPluginManager().registerEvent(PlayerPickupItemEvent.class, listener, priority,
                    (l, event) -> handler.accept(new PlayerPickupEvent((PlayerPickupItemEvent) event)), plugin, true);
        }

        @Override
        public Player getPlayer() {
            return event.getPlayer();
        }

        @Override
        public Item getItem() {
            return event.getItem();
        }

        @Override
        public int getRemaining() {
            return event.getRemaining();
        }

        @Override
        public void setCancelled(boolean cancelled) {
            event.setCancelled(cancelled);
        }
    }
}
