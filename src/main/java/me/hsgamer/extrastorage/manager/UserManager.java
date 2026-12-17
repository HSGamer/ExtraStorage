package me.hsgamer.extrastorage.manager;

import io.github.projectunified.craftdatabase.client.sql.java.JavaSqlClient;
import io.github.projectunified.minelib.scheduler.Task;
import io.github.projectunified.minelib.spigot.plugin.base.Loadable;
import io.github.projectunified.minelib.spigot.scheduler.async.AsyncScheduler;
import me.hsgamer.extrastorage.ExtraStorage;
import me.hsgamer.extrastorage.api.user.User;
import me.hsgamer.extrastorage.config.SettingConfig;
import me.hsgamer.extrastorage.data.stub.StubUser;
import me.hsgamer.extrastorage.data.user.ItemImpl;
import me.hsgamer.extrastorage.data.user.UserImpl;
import me.hsgamer.extrastorage.util.ItemUtil;
import me.hsgamer.topper.data.core.DataEntry;
import me.hsgamer.topper.data.simple.SimpleDataHolder;
import me.hsgamer.topper.storage.core.DataStorage;
import me.hsgamer.topper.storage.sql.converter.UUIDSqlValueConverter;
import me.hsgamer.topper.storage.sql.core.SqlDataStorageSupplier;
import me.hsgamer.topper.storage.sql.mysql.MySqlDataStorageSupplier;
import me.hsgamer.topper.storage.sql.sqlite.SqliteDataStorageSupplier;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.stream.Collectors;

public final class UserManager extends SimpleDataHolder<UUID, UserImpl> implements Loadable {
    private final ExtraStorage instance;
    private final AtomicReference<ConcurrentHashMap<UUID, UserImpl>> saveMapRef = new AtomicReference<>(new ConcurrentHashMap<>());
    private DataStorage<UUID, UserImpl> storage;
    private Task autoSaveTask;

    public UserManager(ExtraStorage instance) {
        this.instance = instance;
    }

    @Override
    public void load() {
        SettingConfig setting = instance.get(SettingConfig.class);
        boolean isMySql = setting.database().type().equalsIgnoreCase("mysql");
        SqlDataStorageSupplier supplier = isMySql
                ? new MySqlDataStorageSupplier(setting.getSqlDatabaseSetting(), JavaSqlClient::new)
                : new SqliteDataStorageSupplier(instance.getDataFolder(), setting.getSqlDatabaseSetting(), JavaSqlClient::new);
        this.storage = supplier.getStorage(
                setting.database().table(),
                new UUIDSqlValueConverter("uuid"),
                UserImpl.getConverter(isMySql),
                SqlDataStorageSupplier.options().setIncrementalKey("id")
        );

        try {
            this.storage.onRegister();
            this.storage.load().forEach((uuid, user) -> {
                if (user.space != 0 || user.items.values().stream().mapToLong(item -> item.quantity).sum() != 0) {
                    getOrCreateEntry(uuid).setValue(user, false);
                }
            });
        } catch (Exception e) {
            instance.getLogger().log(Level.SEVERE, "Error while loading user", e);
        }
    }

    @Override
    public void enable() {
        this.autoSaveTask = AsyncScheduler.get(instance).runTimer(
                () -> save(),
                instance.get(SettingConfig.class).autoUpdateTime(),
                instance.get(SettingConfig.class).autoUpdateTime(),
                TimeUnit.SECONDS
        );
    }


    public void save() {
        Map<UUID, UserImpl> map = saveMapRef.getAndSet(new ConcurrentHashMap<>());
        if (map.isEmpty()) return;

        Optional<DataStorage.Modifier<UUID, UserImpl>> optionalModifier = storage.modify();
        if (!optionalModifier.isPresent()) {
            instance.getLogger().log(Level.WARNING, "Failed to get modifier for user storage");
            return;
        }
        DataStorage.Modifier<UUID, UserImpl> modifier = optionalModifier.get();

        try {
            modifier.save(map);
            modifier.commit();
        } catch (Exception e) {
            instance.getLogger().log(Level.SEVERE, "Error while saving user data", e);
            modifier.rollback();
        }
    }

    public void save(UUID uuid) {
        AsyncScheduler.get(instance).run(() -> {
            UserImpl toSave = saveMapRef.get().remove(uuid);
            if (toSave == null) return;

            Optional<DataStorage.Modifier<UUID, UserImpl>> optionalModifier = storage.modify();
            if (!optionalModifier.isPresent()) {
                instance.getLogger().log(Level.WARNING, "Failed to get modifier for user storage");
                return;
            }
            DataStorage.Modifier<UUID, UserImpl> modifier = optionalModifier.get();
            try {
                modifier.save(Collections.singletonMap(uuid, toSave));
                modifier.commit();
            } catch (Exception e) {
                instance.getLogger().log(Level.SEVERE, "Error while saving user data for " + uuid, e);
                modifier.rollback();
            }
        });
    }

    @Override
    public @NotNull UserImpl getDefaultValue() {
        return UserImpl.EMPTY;
    }

    @Override
    public void onCreate(DataEntry<UUID, UserImpl> entry) {
        Map<String, ItemImpl> map = instance.get(SettingConfig.class).getNormalizedWhitelist().stream()
                .map(ItemUtil::normalizeMaterialKey)
                .filter(key -> !key.trim().isEmpty())
                .distinct()
                .collect(Collectors.toMap(
                        key -> key,
                        key -> ItemImpl.EMPTY.withFiltered(true)
                ));
        entry.setValue(user -> user.withItems(map).withSpace(instance.get(SettingConfig.class).maxSpace()), false);
    }

    @Override
    public void onUpdate(DataEntry<UUID, UserImpl> entry, UserImpl oldValue, UserImpl newValue) {
        saveMapRef.get().put(entry.getKey(), newValue);
    }

    public void load(UUID uuid) {
        getOrCreateEntry(uuid);
    }

    public Collection<User> getUsers() {
        return getEntryMap().values().stream().map(StubUser::new).collect(Collectors.toSet());
    }

    public User getUser(UUID uuid) {
        return new StubUser(getOrCreateEntry(uuid));
    }

    public User getUser(OfflinePlayer player) {
        return getUser(player.getUniqueId());
    }

    @Override
    public void disable() {
        autoSaveTask.cancel();
        save();
    }
}
