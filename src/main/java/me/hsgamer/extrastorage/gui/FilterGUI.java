package me.hsgamer.extrastorage.gui;

import io.github.projectunified.craftux.common.Button;
import io.github.projectunified.craftux.mask.ButtonPaginatedMask;
import io.github.projectunified.craftux.spigot.SpigotInventoryUI;
import me.hsgamer.extrastorage.Debug;
import me.hsgamer.extrastorage.ExtraStorage;
import me.hsgamer.extrastorage.api.item.Item;
import me.hsgamer.extrastorage.api.storage.Storage;
import me.hsgamer.extrastorage.api.user.User;
import me.hsgamer.extrastorage.config.MessageConfig;
import me.hsgamer.extrastorage.config.SettingConfig;
import me.hsgamer.extrastorage.data.Constants;
import me.hsgamer.extrastorage.gui.base.BaseGUI;
import me.hsgamer.extrastorage.gui.config.FilterGuiConfig;
import me.hsgamer.extrastorage.gui.item.GUIItemModifier;
import me.hsgamer.extrastorage.manager.UserManager;
import me.hsgamer.extrastorage.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FilterGUI extends BaseGUI<FilterGUI.SortType, FilterGuiConfig, FilterGUI.FilterData> {
    public FilterGUI(ExtraStorage plugin) {
        super(plugin, "gui/filter.yml", FilterGuiConfig.class, SortType.class);
    }

    public void openFor(Player player) {
        FilterData data = sessions.computeIfAbsent(player.getUniqueId(), FilterData::new);
        data.confirm = false;
        Debug.log("[FILTER] Opening the filter GUI for " + player.getName() + ", session present: " + sessions.containsKey(player.getUniqueId()));
        SpigotInventoryUI inv = getInventory(player);
        inv.update();
        inv.open();
    }

    @Override
    protected void onBottomInventoryClick(InventoryClickEvent event) {
        Player player = (Player) event.getWhoClicked();
        Debug.log("[FILTER] " + player.getName() + " interacted with the bottom inventory (slot " + event.getRawSlot() + ")");
        FilterData data = sessions.get(player.getUniqueId());
        if (data == null) {
            Debug.log("[FILTER] " + player.getName() + " clicked in the bottom inventory but the session is missing, recreating it");
            data = sessions.computeIfAbsent(player.getUniqueId(), FilterData::new);
        }

        final ItemStack clickedItem = event.getCurrentItem();
        if (ItemUtil.isAir(clickedItem)) {
            Debug.log("[FILTER] " + player.getName() + " clicked an empty slot");
            return;
        }

        final String validKey = ItemUtil.toMaterialKey(clickedItem);
        if (validKey.equals(Constants.INVALID)) {
            Debug.log("[FILTER] " + player.getName() + " clicked an item with the invalid key " + validKey);
            player.sendMessage(Utils.formatMessage(plugin.get(MessageConfig.class).fail().invalidItem()));
            return;
        }
        if (data.storage.canStore(validKey)) {
            Debug.log("[FILTER] " + player.getName() + " clicked " + validKey + " which is already in the filter");
            return;
        }

        if (plugin.get(SettingConfig.class).getNormalizedBlacklist().contains(validKey) || (plugin.get(SettingConfig.class).limitWhitelist() && !plugin.get(SettingConfig.class).getNormalizedWhitelist().contains(validKey))) {
            Debug.log("[FILTER] " + player.getName() + " clicked the blocked item " + validKey);
            player.sendMessage(Utils.formatMessage(plugin.get(MessageConfig.class).fail().itemBlacklisted()));
            return;
        }

        Optional<Item> optional = data.storage.getItem(validKey);
        if (optional.isPresent()) optional.get().setFiltered(true);
        else data.storage.addNewItem(validKey);
        Debug.log("[FILTER] " + player.getName() + " added " + validKey + " to the filter");

        updateInventory(player.getUniqueId());
    }

    @Override
    protected void buildMask() {
        processDecorateItems();

        ButtonPaginatedMask repMask = createRepresentItemsMask(uuid ->
                getRepresentItems(sessions.computeIfAbsent(uuid, FilterData::new), config.representItem()));

        FilterGuiConfig.FilterControlItemsConfig ctrl = config.controlItems();

        addAboutButton(mask, ctrl.about(),
                (uuid, text) -> {
                    FilterData d = sessions.get(uuid);
                    return applyStoragePlaceholders(d.storage, d.getPlayer().getName(), text)
                            .replaceAll(Utils.getRegex("display"), d.getPlayer().getDisplayName());
                },
                (uuid, event) -> {
                    FilterData d = sessions.get(uuid);
                    if (d.storage.getFilteredItems().isEmpty() || !event.isShiftClick()) return;
                    if (!d.confirm) {
                        d.confirm = true;
                        d.getPlayer().sendMessage(Utils.formatMessage(plugin.get(MessageConfig.class).warn().confirmCleanup()));
                        return;
                    }
                    for (String key : d.storage.getFilteredItems().keySet()) {
                        d.storage.unfilter(key);
                    }
                    d.getPlayer().sendMessage(Utils.formatMessage(plugin.get(MessageConfig.class).success().filterCleanedUp()));
                    updateInventory(uuid);
                });

        addSwitchButton(mask, ctrl.switchGui(),
                (uuid, event) -> {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p == null) return;
                    GuiUtil.browseGUI(p, FilterGUI.this, event.isLeftClick());
                });

        addSortControls(
                sortMap -> {
                    putSortConfig(sortMap, SortType.MATERIAL, ctrl.sortByMaterial());
                    putSortConfig(sortMap, SortType.NAME, ctrl.sortByName());
                    putSortConfig(sortMap, SortType.QUANTITY, ctrl.sortByQuantity());
                },
                uuid -> sessions.get(uuid).sort, (uuid, s) -> sessions.get(uuid).sort = s,
                uuid -> sessions.get(uuid).orderSort, (uuid, b) -> sessions.get(uuid).orderSort = b
        );

        addPageNav(repMask);
    }

    private List<Button> getRepresentItems(FilterData session, Map<String, Object> section) {
        GUIItemModifier displayModifier = GUIItemModifier.getDisplayItemModifier(section, true);
        Stream<Item> itemStream = session.storage.getFilteredItems().values().stream()
                .filter(item -> item != null && item.isLoaded());
        itemStream = sortRepresentItems(itemStream, session.sort, null, sort -> {
            switch (sort) {
                case MATERIAL: {
                    Comparator<Item> comparator = SortUtil::compareItemByMaterial;
                    comparator = comparator.thenComparing(SortUtil::compareItemByQuantity);
                    return session.orderSort ? comparator : comparator.reversed();
                }
                case NAME: {
                    Comparator<Item> comparator = SortUtil::compareItemByName;
                    comparator = comparator.thenComparing(SortUtil::compareItemByQuantity);
                    return session.orderSort ? comparator : comparator.reversed();
                }
                case QUANTITY: {
                    Comparator<Item> comparator = SortUtil::compareItemByQuantity;
                    return session.orderSort ? comparator : comparator.reversed();
                }
                default:
                    return null;
            }
        });

        return itemStream.map(item -> {
            ItemStack iStack = displayModifier.construct(item, s -> s.replaceAll(Utils.getRegex("quantity"), Digital.formatThousands(item.getQuantity())));

            return (Button) (uuid, actionItem) -> {
                actionItem.setItem(iStack);
                actionItem.setAction(InventoryClickEvent.class, event -> {
                    session.storage.unfilter(item.getKey());
                    updateInventory(uuid);
                });
                return true;
            };
        }).collect(Collectors.toList());
    }

    public enum SortType {
        MATERIAL, NAME, QUANTITY
    }

    public class FilterData {
        public final UUID uuid;
        public final Storage storage;
        public SortType sort;
        public boolean orderSort = true;
        public boolean confirm;

        private FilterData(UUID uuid) {
            this.uuid = uuid;
            User user = plugin.get(UserManager.class).getUser(uuid);
            this.storage = user.getStorage();
            this.sort = BaseGUI.getDefaultSort(config.settings(), SortType.class);
        }

        public Player getPlayer() {
            return Bukkit.getPlayer(uuid);
        }

        public User getUser() {
            return plugin.get(UserManager.class).getUser(uuid);
        }
    }
}
