package me.hsgamer.extrastorage.data.stub;

import me.hsgamer.extrastorage.api.storage.Storage;
import me.hsgamer.extrastorage.api.user.Partner;
import me.hsgamer.extrastorage.api.user.User;
import me.hsgamer.extrastorage.data.user.UserImpl;
import me.hsgamer.extrastorage.manager.UserManager;
import me.hsgamer.topper.data.core.DataEntry;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.stream.Collectors;

public class StubUser implements User {
    final DataEntry<UUID, UserImpl> entry;

    public StubUser(DataEntry<UUID, UserImpl> entry) {
        this.entry = entry;
    }

    @Override
    public OfflinePlayer getOfflinePlayer() {
        return Bukkit.getOfflinePlayer(entry.getKey());
    }

    @Override
    public Player getPlayer() {
        return getOfflinePlayer().getPlayer();
    }

    @Override
    public UUID getUUID() {
        return entry.getKey();
    }

    @Override
    public String getName() {
        return getOfflinePlayer().getName();
    }

    @Override
    public boolean isOnline() {
        return Bukkit.getPlayer(entry.getKey()) != null;
    }

    @Override
    public void save() {
        ((UserManager) entry.getHolder()).save(entry.getKey());
    }

    @Override
    public boolean hasPermission(String permission) {
        Player player = this.getPlayer();
        if ((player == null) || (!player.isOnline())) return false;
        return (player.isOp() || player.hasPermission(permission));
    }

    @Override
    public String getTexture() {
        return entry.getValue().texture;
    }

    @Override
    public Storage getStorage() {
        return new StubStorage(this);
    }

    @Override
    public Collection<Partner> getPartners() {
        return entry.getValue().partners.entrySet().stream()
                .map(entry -> new StubPartner(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }

    @Override
    public boolean isPartner(UUID player) {
        return entry.getValue().partners.containsKey(player);
    }

    @Override
    public void addPartner(UUID player) {
        entry.setValue(user -> user.withPartner(player));
    }

    @Override
    public void removePartner(UUID player) {
        entry.setValue(user -> user.withPartnerRemoved(player));
    }

    @Override
    public void clearPartners() {
        entry.setValue(user -> user.withPartners(Collections.emptyMap()));
    }
}
