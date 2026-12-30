package me.elaineqheart.auctionHouse.GUI.impl;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.InventoryButton;
import me.elaineqheart.auctionHouse.GUI.InventoryGUI;
import me.elaineqheart.auctionHouse.GUI.other.Sounds;
import me.elaineqheart.auctionHouse.data.persistentStorage.ItemNoteStorage;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.configs.M;
import me.elaineqheart.auctionHouse.data.ram.AhConfiguration;
import me.elaineqheart.auctionHouse.data.ram.AuctionHouseStorage;
import me.elaineqheart.auctionHouse.data.ram.ItemManager;
import me.elaineqheart.auctionHouse.data.ram.ItemNote;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class CollectExpiredItemGUI extends InventoryGUI {

    private final ItemNote note;
    private final AhConfiguration c;
    public CollectExpiredItemGUI(ItemNote note, AhConfiguration configuration) {
        super();
        this.note = note;
        c = configuration;
        c.setView(AhConfiguration.View.COLLECT_EXPIRED_ITEM);
    }

    @Override
    protected Inventory createInventory() {
        return Bukkit.createInventory(null,6*9, M.getFormatted("inventory-titles.collect-expired"));
    }

    @Override
    public void decorate(Player player) {
        fillOutPlaces(new String[]{
                "# # # # # # # # #",
                "# # # # . # # # #",
                "# # # # # # # # #",
                "# # # # . # # # #",
                "# # # # # # # # #",
                "# # # # . # # # #"
        },fillerItem());
        this.addButton(13, Item());
        this.addButton(31, collectItem());
        this.addButton(49, back());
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

    private InventoryButton fillerItem(){
        return new InventoryButton()
                .creator(player -> ItemManager.fillerItem)
                .consumer(event -> {});
    }
    private InventoryButton Item() {
        return new InventoryButton()
                .creator(player -> ItemManager.createItemFromNote(note, player, true))
                .consumer(Sounds::click);
    }
    private InventoryButton back() {
        return new InventoryButton()
                .creator(player -> ItemManager.backToMyAuctions)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    Sounds.click(event);
                    AuctionHouse.getGuiManager().openGUI(new MyAuctionsGUI(c), p);
                });
    }
    private InventoryButton collectItem() {
        return new InventoryButton()
                .creator(player -> ItemManager.collectExpiredItem)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    //check if inventory is full
                    if(p.getInventory().firstEmpty() == -1){
                        p.sendMessage(M.getFormatted("chat.inventory-full"));
                        Sounds.villagerDeny(event);
                        return;
                    }

                    ItemNote current = AuctionHouseStorage.getNote(note.getNoteID());
                    if (current == null) {
                        p.sendMessage(M.getFormatted("chat.non-existent2"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    ItemStack withdrawItem = current.getItem();

                    boolean collected;
                    if (current.getAdminMessage() != null && !current.getAdminMessage().isEmpty()) { // expired by a moderator
                        if (withdrawItem.equals(ItemManager.createDirt())) {
                            collected = ItemNoteStorage.collectAdminDeletedAuctionItem(current);
                        } else {
                            collected = ItemNoteStorage.collectAdminExpiredAuctionItem(current);
                        }
                    } else {
                        collected = ItemNoteStorage.collectExpiredAuctionItem(current); // delete it first!!
                    }
                    if (!collected) {
                        p.sendMessage(M.getFormatted("chat.non-existent"));
                        Sounds.villagerDeny(event);
                        return;
                    }

                    if (current.getAdminMessage() != null && !current.getAdminMessage().isEmpty()) {
                        if (withdrawItem.equals(ItemManager.createDirt())) {
                            p.sendMessage(M.getFormatted("chat.deleted-auction-by-admin", "%reason%", current.getAdminMessage()));
                            p.closeInventory();
                            Sounds.breakWood(event);
                        } else {
                            p.sendMessage(M.getFormatted("chat.expired-auction-by-admin", "%reason%", current.getAdminMessage()));
                            p.closeInventory();
                            p.getInventory().addItem(withdrawItem);
                            Sounds.breakWood(event);
                            Sounds.experience(event);
                        }
                    } else {
                        AuctionHouse.getGuiManager().openGUI(new MyAuctionsGUI(c), p);
                        p.getInventory().addItem(withdrawItem);
                        Sounds.experience(event);
                    }

                });
    }

}

