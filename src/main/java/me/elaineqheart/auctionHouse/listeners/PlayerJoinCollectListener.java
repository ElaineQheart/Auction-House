package me.elaineqheart.auctionHouse.listeners;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.impl.CollectSoldItemGUI;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.SettingManager;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.configs.M;
import me.elaineqheart.auctionHouse.data.ram.AuctionHouseStorage;
import me.elaineqheart.auctionHouse.data.ram.ItemNote;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class PlayerJoinCollectListener implements Listener {

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if(!SettingManager.autoCollect) return;
        Player p = event.getPlayer();
        AuctionHouse.getScheduler().entitySpecificScheduler(p).runDelayed(() -> {
            for(ItemNote note : AuctionHouseStorage.getMySortedDateCreated(p.getUniqueId())) collectSoldItem(note, p);
        },
                null,
                1);

    }

    public static void collectSoldItem(ItemNote note, Player p) {
        if (!note.isBIDAuction() && !note.isSold()) return;
        if (note.isBIDAuction() && note.isSold()) return;
        if (note.isBIDAuction() && note.isExpired() && !note.hasBidHistory()) return;
        if (!(note.getAdminMessage() == null || note.getAdminMessage().isEmpty())) return;
        int amount = note.getItem().getAmount() - note.getPartiallySoldAmountLeft();
        String message = M.getFormatted("chat.sold-message.auto-collect", note.getSoldPrice(),
                "%buyer%", M.formatBuyer(note.getBuyerName(), note.getBuyerUUID()),
                "%item%", note.getItemName(),
                "%amount%", String.valueOf(amount));
        boolean success = CollectSoldItemGUI.collectSoldAuction(p, note, amount, note.getSoldPrice());
        if (!success || !p.isOnline()) return;
        if (SettingManager.soldMessageEnabled) p.sendMessage(message);
    }

}
