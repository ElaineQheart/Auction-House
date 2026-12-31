package me.elaineqheart.auctionHouse.GUI.impl;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.InventoryButton;
import me.elaineqheart.auctionHouse.GUI.InventoryGUI;
import me.elaineqheart.auctionHouse.GUI.other.Sounds;
import me.elaineqheart.auctionHouse.TaskManager;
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

public class CancelAuctionGUI extends InventoryGUI implements Runnable{

    private final ItemNote note;
    private final AhConfiguration c;
    private final AhConfiguration.View goBackTo;

    @Override
    public void run() {
        if (this.getInventory().getViewers().isEmpty()) return;
        this.addButton(13, Item());
        super.decorate(c.getPlayer());
        AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(this, null, TaskManager.GUIUpdateTick);
    }

    public CancelAuctionGUI(ItemNote note, AhConfiguration configuration, AhConfiguration.View goBackTo) {
        super();
        this.note = note;
        c = configuration;
        this.goBackTo = goBackTo;
        c.setView(AhConfiguration.View.CANCEL_AUCTION);
        AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(this, null, TaskManager.GUIUpdateTick);
    }

    @Override
    protected Inventory createInventory() {
        return Bukkit.createInventory(null,6*9, M.getFormatted("inventory-titles.cancel-auction"));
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
        ItemStack item = ItemManager.createItemFromNote(note, c.getPlayer(), false);
        return new InventoryButton()
                .creator(player -> item)
                .consumer(event -> {
                    if(ItemManager.isShulkerBox(item) && event.isRightClick()) {
                        AuctionHouse.getGuiManager().openGUI(new ShulkerViewGUI(note,c, goBackTo), c.getPlayer());
                        return;
                    }
                    if (ItemManager.isBundle(item) && event.isRightClick()) {
                        AuctionHouse.getGuiManager().openGUI(new BundleViewGUI(note,c, goBackTo), c.getPlayer());
                    }
                });
    }
    private InventoryButton back() {
        return new InventoryButton()
                .creator(player -> ItemManager.backToMyAuctions)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    Sounds.click(event);
                    AuctionHouse.getGuiManager().openGUI(p, c, goBackTo);
                });
    }
    private InventoryButton collectItem() {
        return new InventoryButton()
                .creator(player -> ItemManager.cancelBINAuction)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    if(p.getInventory().firstEmpty() == -1){
                        p.sendMessage(M.getFormatted("chat.inventory-full"));
                        Sounds.villagerDeny(event);
                        return;
                    }

                    ItemNote current = AuctionHouseStorage.getNote(note.getNoteID());
                    if (current == null) {
                        p.sendMessage(M.getFormatted("chat.non-existent2"));
                        p.closeInventory();
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if (current.isSold() || current.hasBidHistory()) {
                        p.sendMessage(M.getFormatted("chat.already-sold2"));
                        Sounds.villagerDeny(event);
                        return;
                    }

                    Sounds.experience(event);
                    Sounds.breakWood(event);
                    p.getInventory().addItem(current.getItem());
                    ItemNoteStorage.deleteCancelNote(current);
                    AuctionHouse.getGuiManager().openGUI(p, c, goBackTo);
                    p.sendMessage(M.getFormatted("chat.auction-canceled"));
                });
    }

}


