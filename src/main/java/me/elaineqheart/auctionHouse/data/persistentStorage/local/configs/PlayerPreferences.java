package me.elaineqheart.auctionHouse.data.persistentStorage.local.configs;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import me.elaineqheart.auctionHouse.GUI.impl.AuctionHouseGUI;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.data.Config;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.data.ConfigManager;
import me.elaineqheart.auctionHouse.data.ram.AhConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.util.UUID;

public class PlayerPreferences extends Config {

    private final boolean DEFAULT_ANNOUNCE = true;
    private final Gson GSON = getGson();

    public boolean hasAnnouncementsEnabled(UUID player) {
        return getCustomFile().getBoolean("players." + player.toString() + ".announcements", DEFAULT_ANNOUNCE);
    }
    public void setAnnouncementsEnabled(UUID player, boolean enabled) {
        if(DEFAULT_ANNOUNCE != enabled) getCustomFile().set("players." + player + ".announcements", enabled);
        else getCustomFile().set("players." + player + ".announcements", null);
        save();
    }
    public boolean toggleAnnouncements(Player player) {
        boolean current = hasAnnouncementsEnabled(player.getUniqueId());
        setAnnouncementsEnabled(player.getUniqueId(), !current);
        return !current;
    }

    public void saveInstance(UUID player, AhConfiguration c, boolean shouldSave) {
        if (c == null || getCustomFile() == null) return;
        String playerPath = "players." + player;
        String configurationPath = playerPath + ".configuration";
        String json = GSON.toJson(c);
        if (json.equals("{}") && hasAnnouncementsEnabled(player)) {
            if (getCustomFile().contains(playerPath)) {
                getCustomFile().set(playerPath, null);
                if (shouldSave) save();
            }
            return;
        }
        if (json.equals(getCustomFile().getString(configurationPath))) return;
        getCustomFile().set(configurationPath, json);
        if (shouldSave) save();
    }

    public void loadInstance(Player p) {
        AhConfiguration.loadInstance(p, GSON.fromJson(getCustomFile().getString("players." + p.getUniqueId() + ".configuration"), AhConfiguration.class));
    }
    @Override
    public void setup() {
        if (ConfigManager.backwardsCompatibility()) backwardsCompatibility();
    }
    public void disable() {
        if (getCustomFile() == null) return;
        for(Player p : Bukkit.getOnlinePlayers()) {
            saveInstance(p.getUniqueId(), AhConfiguration.getInstance(p), false);
        }
        save();
    }

    private void backwardsCompatibility() {
        deletePlayersWithDefaultSettings();
    }

    private void deletePlayersWithDefaultSettings() {
        if (getCustomFile() == null) return;
        ConfigurationSection conf = getCustomFile().getConfigurationSection("players");
        if (conf == null) return;
        for (String uuid : conf.getKeys(false)) {
            saveInstance(UUID.fromString(uuid), GSON.fromJson(getCustomFile().getString("players." + uuid + ".configuration"), AhConfiguration.class), false);
        }
        save();
    }



    private Gson getGson() {
        return new GsonBuilder()
                .registerTypeAdapterFactory(new TypeAdapterFactory() {
                    @Override
                    public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
                        TypeAdapter<T> delegate = gson.getDelegateAdapter(this, type);
                        TypeAdapter<JsonElement> elementAdapter = gson.getAdapter(JsonElement.class);

                        return new TypeAdapter<>() {
                            @Override
                            public void write(JsonWriter out, T value) throws IOException {
                                JsonElement tree = delegate.toJsonTree(value);

                                if (tree.isJsonObject()) {
                                    JsonObject obj = tree.getAsJsonObject();
                                    obj.entrySet().removeIf(entry -> {
                                        JsonElement e = entry.getValue();
                                        if (!e.isJsonPrimitive()) return false;
                                        JsonPrimitive prim = e.getAsJsonPrimitive();
                                        if (prim.isBoolean()) {return !prim.getAsBoolean();}
                                        if (prim.isNumber()) {return prim.getAsNumber().doubleValue() == 0;}
                                        if (prim.isString()) {
                                            String str = prim.getAsString();
                                            if (str.equals(AuctionHouseGUI.Sort.defaultSort().toString())
                                                    || str.equals(AhConfiguration.BINFilter.defaultFilter().toString())) return true;
                                            return str.isEmpty();
                                        }
                                        return false;
                                    });
                                }

                                elementAdapter.write(out, tree);
                            }


                            @Override
                            public T read(JsonReader in) throws IOException {
                                return delegate.read(in);
                            }
                        };
                    }
                })
                .create();
    }

}
