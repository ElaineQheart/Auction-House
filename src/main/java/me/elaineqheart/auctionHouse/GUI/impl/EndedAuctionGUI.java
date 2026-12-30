package me.elaineqheart.auctionHouse.GUI.impl;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.InventoryButton;
import me.elaineqheart.auctionHouse.GUI.InventoryGUI;
import me.elaineqheart.auctionHouse.GUI.other.Sounds;
import me.elaineqheart.auctionHouse.TaskManager;
import me.elaineqheart.auctionHouse.data.persistentStorage.ItemNoteStorage;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.configs.M;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.data.ConfigManager;
import me.elaineqheart.auctionHouse.data.ram.AhConfiguration;
import me.elaineqheart.auctionHouse.data.ram.AuctionHouseStorage;
import me.elaineqheart.auctionHouse.data.ram.ItemManager;
import me.elaineqheart.auctionHouse.data.ram.ItemNote;
import me.elaineqheart.auctionHouse.pluginDependencies.VaultUnlockedHook;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

public class EndedAuctionGUI extends InventoryGUI implements Runnable{

    private final ItemNote note;
    private final AhConfiguration c;
    private final boolean topBid;
    private final AhConfiguration.View goBackTo;

    @Override
    public void run() {
        if (this.getInventory().getViewers().isEmpty()) return;
        decorate(c.getPlayer());
        AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(this, null, TaskManager.GUIUpdateTick);
    }

    public EndedAuctionGUI(ItemNote note, AhConfiguration configuration, AhConfiguration.View goBackTo) {
        super();
        this.note = note;
        c = configuration;
        c.setView(AhConfiguration.View.ENDED_AUCTION);
        AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(this, null, TaskManager.GUIUpdateTick);
        topBid = Objects.equals(note.getLastBidder(), c.getPlayer().getUniqueId());
        this.goBackTo = goBackTo;
    }

    @Override
    protected Inventory createInventory() {
        return Bukkit.createInventory(null,6*9, M.getFormatted("inventory-titles.auction-view"));
    }

    @Override
    public void decorate(Player player) {
        fillOutPlaces(new String[]{
                "# # # # # # # # #",
                "# # # # . # # # #",
                "# # # # # # # # #",
                "# # . # # # . # #",
                "# # # # # # # # #",
                "# # # # # # # # #"
        },fillerItem());

        this.addButton(13, buyingItem());
        this.addButton(33, bidHistory());
        if(topBid && note.getAdminMessage() == null) {
            this.addButton(29, collectItem());
        } else {
            this.addButton(29, collectCoins());
        }

        if(c.shouldKeepOpen()) this.addButton(49, back());
        super.decorate(player);
    }

    private void fillOutPlaces(String[] places, InventoryButton fillerItem){
        for(int i = 0; i < places.length; i++){
            for(int j = 0; j < places[i].length(); j+=2){
                if(places[i].charAt(j)=='#') {
                    this.addButton(i*9+j/2, fillerItem);
                }
            }
        }
    }

    private InventoryButton fillerItem() {
        return new InventoryButton()
                .creator(player -> ItemManager.fillerItem)
                .consumer(event -> {});
    }
    private InventoryButton buyingItem() {
        ItemStack item = ItemManager.createItemFromNote(note, c.getPlayer(), false);
        return new InventoryButton()
                .creator(player -> item)
                .consumer(event -> {
                    if(ItemManager.isShulkerBox(item) && event.isRightClick()) {
                        AuctionHouse.getGuiManager().openGUI(new ShulkerViewGUI(note,c, goBackTo), c.getPlayer());
                        return;
                    }
                    if (ItemManager.isBundle(item) && event.isRightClick()) {
                        AuctionHouse.getGuiManager().openGUI(new BundleViewGUI(note,c, AhConfiguration.View.AUCTION_HOUSE), c.getPlayer());
                    }
                });
    }
    private InventoryButton back() {
        return new InventoryButton()
                .creator(player -> ItemManager.backToMainMenu)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    Sounds.click(event);
                    openGUI(p);
                });
    }

    private InventoryButton bidHistory() {
        return new InventoryButton()
                .creator(player -> ItemManager.createBidHistory(note.getBidHistoryList()))
                .consumer(event -> {});
    }

    private InventoryButton collectItem() {
        return new InventoryButton()
                .creator(player -> ItemManager.createCollectAuction(note))
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    if(p.getInventory().firstEmpty() == -1) {
                        p.sendMessage(M.getFormatted("chat.inventory-full"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    ItemNote current = AuctionHouseStorage.getNote(note.getNoteID());
                    if (current == null) {
                        p.sendMessage(M.getFormatted("chat.non-existent"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if (!current.canClaimBid(p.getUniqueId())) {
                        p.sendMessage(M.getFormatted("chat.non-existent2"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    ItemStack item = current.getItem();
                    String message = M.getFormatted("chat.claim-auction",
                            "%item%", current.getItemName(),
                            "%seller%", M.formatSeller(current.getPlayerName(), current.getPlayerUUID()));

                    boolean claimed = ItemNoteStorage.claimEndedAuctionItem(p, current);
                    if (!claimed) {
                        p.sendMessage(M.getFormatted("chat.non-existent"));
                        Sounds.villagerDeny(event);
                        return;
                    }

                    p.getInventory().addItem(item);
                    p.sendMessage(message);
                    Sounds.experience(event);
                    openGUI(p);
                    ConfigManager.transactionLogger.logTransaction(
                            p.getDisplayName(),
                            current.getPlayerName(),
                            current.getItemName(),
                            current.getPrice(),
                            item.getAmount(),
                            current.isBIDAuction());
                });
    }

    private InventoryButton collectCoins() {
        return new InventoryButton()
                .creator(player -> ItemManager.createCollectCoins(note, c.getPlayer()))
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    ItemNote current = AuctionHouseStorage.getNote(note.getNoteID());
                    if (current == null) {
                        p.sendMessage(M.getFormatted("chat.non-existent2"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    double price = current.getBid(p);
                    if (!current.canClaimBid(p.getUniqueId())) {
                        p.sendMessage(M.getFormatted("chat.non-existent2"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    String message = M.getFormatted("chat.collect-coins", price,
                            "%item%", current.getItemName());

                    boolean claimed = ItemNoteStorage.claimEndedAuctionItem(p, current);
                    if (!claimed) {
                        p.sendMessage(M.getFormatted("chat.non-existent"));
                        Sounds.villagerDeny(event);
                        return;
                    }

                    if (!VaultUnlockedHook.deposit(p, price).transactionSuccess()) {
                        p.sendMessage(M.getFormatted("chat.transaction-failed"));
                        AuctionHouse.getInstance().getLogger().warning("Money deposit on player " + p.getName() + " with UUID " + p.getUniqueId() +
                                " for " + price + " amount failed.");
                        return;
                    }
                    p.sendMessage(message);
                    Sounds.experience(event);
                    openGUI(p);
                });
    }

    private void openGUI(Player p) {
        if (goBackTo == AhConfiguration.View.AUCTION_HOUSE) AuctionHouse.getGuiManager().openGUI(new AuctionHouseGUI(c), p);
        else if (goBackTo == AhConfiguration.View.MY_AUCTIONS) AuctionHouse.getGuiManager().openGUI(new MyAuctionsGUI(c), p);
        else if (goBackTo == AhConfiguration.View.MY_BIDS) AuctionHouse.getGuiManager().openGUI(new MyBidsGUI(c,0), p);
    }

}
