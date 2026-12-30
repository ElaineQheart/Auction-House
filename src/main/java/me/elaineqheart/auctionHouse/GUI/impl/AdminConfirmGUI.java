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

public class AdminConfirmGUI extends InventoryGUI{

    private final ItemNote note;
    private final String reason;
    private final boolean delete;
    private final AhConfiguration c;

    public AdminConfirmGUI(String reason, ItemNote note, boolean delete, AhConfiguration configuration) {
        super();
        this.note = note;
        this.c = configuration;
        this.reason = reason;
        this.delete = delete;
    }

    @Override
    protected Inventory createInventory() {
        return Bukkit.createInventory(null,3*9, M.getFormatted("inventory-titles.admin-confirm-gui"));
    }

    @Override
    public void decorate(Player player) {
        fillOutPlaces(new String[]{
                "# # # # # # # # #",
                "# # . # . # . # #",
                "# # # # # # # # #"
        },fillerItem());
        if(!delete) {
            this.addButton(11, confirmExpireItem());
            this.addButton(13, expireItem());
        } else {
            this.addButton(11, confirmDeleteItem());
            this.addButton(13, deleteItem());
        }
        this.addButton(15, cancel());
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
    private InventoryButton deleteItem(){
        return new InventoryButton()
                .creator(player -> ItemManager.createAdminDeleteItem(note, reason))
                .consumer(event -> {
                });
    }
    private InventoryButton expireItem(){
        return new InventoryButton()
                .creator(player -> ItemManager.createAdminExpireItem(note, reason))
                .consumer(event -> {
                });
    }
    private InventoryButton confirmExpireItem() {
        return new InventoryButton()
                .creator(player -> ItemManager.confirm)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    ItemNote current = AuctionHouseStorage.getNote(note.getNoteID());
                    if (current == null) {
                        p.sendMessage(M.getFormatted("chat.non-existent2"));
                        Sounds.villagerDeny(event);
                        p.closeInventory();
                        return;
                    }
                    if (current.getAdminMessage() != null && !current.getAdminMessage().isEmpty()) {
                        p.sendMessage(M.getFormatted("chat.already-has-admin-message"));
                        Sounds.villagerDeny(event);
                        p.closeInventory();
                        return;
                    }
                    if (!current.isTheoreticallyOnAuction() || current.getCurrentAmount() < note.getCurrentAmount() || current.isExpired()) {
                        p.sendMessage(M.getFormatted("chat.already-sold"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    boolean success = ItemNoteStorage.adminConfirmExpireItem(current, reason);
                    if (!success) {
                        p.sendMessage(M.getFormatted("chat.non-existent"));
                        Sounds.villagerDeny(event);
                        return;
                    }

                    p.closeInventory();
                    Sounds.experience(event);
                    Sounds.breakWood(event);
                    p.sendMessage(M.getFormatted("chat.admin-expire-auction", "%reason%", reason));
                });
    }
    private InventoryButton confirmDeleteItem() {
        return new InventoryButton()
                .creator(player -> ItemManager.confirm)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    ItemNote current = AuctionHouseStorage.getNote(note.getNoteID());
                    if(p.getInventory().firstEmpty() == -1) {
                        p.sendMessage(M.getFormatted("chat.inventory-full"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if (current == null) {
                        p.sendMessage(M.getFormatted("chat.non-existent2"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if (current.getAdminMessage() != null && !current.getAdminMessage().isEmpty()) {
                        p.sendMessage(M.getFormatted("chat.already-has-admin-message"));
                        Sounds.villagerDeny(event);
                        p.closeInventory();
                        return;
                    }
                    if (!current.isTheoreticallyOnAuction() || current.getCurrentAmount() < note.getItem().getAmount() || current.isExpired()) {
                        p.sendMessage(M.getFormatted("chat.already-sold"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    ItemStack item = current.getItem();
                    boolean success = ItemNoteStorage.adminConfirmDeleteItem(current, reason);
                    if (!success) {
                        p.sendMessage(M.getFormatted("chat.non-existent"));
                        Sounds.villagerDeny(event);
                        return;
                    }

                    p.getInventory().addItem(item);
                    p.closeInventory();
                    Sounds.experience(event);
                    Sounds.breakWood(event);
                    p.sendMessage(M.getFormatted("chat.admin-delete-auction","%reason%", reason));
                });
    }
    private InventoryButton cancel(){
        return new InventoryButton()
                .creator(player -> ItemManager.cancel)
                .consumer(event -> {
                    Sounds.click(event);
                    AuctionHouse.getGuiManager().openGUI(new AuctionHouseGUI(c), c.getPlayer());
                });
    }

}
