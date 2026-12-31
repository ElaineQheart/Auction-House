package me.elaineqheart.auctionHouse.GUI.impl;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.InventoryButton;
import me.elaineqheart.auctionHouse.GUI.InventoryGUI;
import me.elaineqheart.auctionHouse.GUI.other.Sounds;
import me.elaineqheart.auctionHouse.data.persistentStorage.ItemNoteStorage;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.SettingManager;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.configs.M;
import me.elaineqheart.auctionHouse.data.ram.AhConfiguration;
import me.elaineqheart.auctionHouse.data.ram.AuctionHouseStorage;
import me.elaineqheart.auctionHouse.data.ram.ItemManager;
import me.elaineqheart.auctionHouse.data.ram.ItemNote;
import me.elaineqheart.auctionHouse.pluginDependencies.VaultUnlockedHook;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;

import static org.apache.commons.lang3.compare.ComparableUtils.is;

public class ConfirmBuyGUI extends InventoryGUI{

    private final ItemNote note;
    private final ItemStack item;
    private final AhConfiguration c;
    private final double price;
    private boolean executed; //this is needed because GUI clicks can be throttled and the item should only be collected once

    public ConfirmBuyGUI(ItemNote note, AhConfiguration configuration, ItemStack item) {
        super();
        this.note = note;
        this.item = item;
        c = configuration;
        price = note.getPrice() / note.getItem().getAmount() * item.getAmount();
    }

    @Override
    protected Inventory createInventory() {
        return Bukkit.createInventory(null,3*9, M.getFormatted("inventory-titles.auction-view"));
    }

    @Override
    public void decorate(Player player) {
        fillOutPlaces(new String[]{
                "# # # # # # # # #",
                "# # . # . # . # #",
                "# # # # # # # # #"
        },fillerItem());
        this.addButton(11, confirm());
        this.addButton(13, buyingItem());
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
    private InventoryButton buyingItem(){
        return new InventoryButton()
                .creator(player -> ItemManager.createBuyingItemDisplay(item.clone()))
                .consumer(event -> {});
    }
    private InventoryButton confirm(){
        return new InventoryButton()
                .creator(player -> ItemManager.createConfirm(price))
                .consumer(event -> {
                    if (executed) {
                        return;
                    }
                    Player p = (Player) event.getWhoClicked();
                    //check if inventory is full
                    if(p.getInventory().firstEmpty() == -1) {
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
                    int itemAmount = item.getAmount();
                    if (!current.isTheoreticallyOnAuction() || current.getCurrentAmount() < itemAmount) {
                        p.sendMessage(M.getFormatted("chat.already-sold2"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if (current.isExpired()) {
                        p.sendMessage(M.getFormatted("chat.expired"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    //go back to main auction, even when balance is lower than item price
                    AuctionHouse.getScheduler().entitySpecificScheduler(p).run(() -> AuctionHouse.getGuiManager().openGUI(new AuctionHouseGUI(c), p), null);
                    if (is(VaultUnlockedHook.getBalance(p)).lessThan(BigDecimal.valueOf(price))) { //extra check to make sure that they have enough coins
                        p.sendMessage(M.getFormatted("chat.not-enough-money"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if (!VaultUnlockedHook.withdraw(p, price).transactionSuccess()) {
                        p.sendMessage(M.getFormatted("chat.transaction-failed"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    //concurrent check
                    boolean claimed = ItemNoteStorage.setSoldIfOnAuction(current, p, itemAmount, price);
                    if (!claimed) {
                        p.sendMessage(M.getFormatted("chat.already-sold"));
                        VaultUnlockedHook.deposit(p, price);
                        Sounds.villagerDeny(event);
                        return;
                    }
                    executed = true;
                    Sounds.experience(event);
                    p.getInventory().addItem(item.clone());

                    p.sendMessage(M.getFormatted("chat.purchase-auction",
                            "%seller%", M.formatSeller(current.getPlayerName(), current.getPlayerUUID()),
                            "%item%", current.getItemName()));
                    Player seller = Bukkit.getPlayer(current.getPlayerUUID());
                    if (seller == null || !Bukkit.getOnlinePlayers().contains(seller)) return;
                    if (SettingManager.soldMessageEnabled) {
                        String itemName = current.getItemName();
                        String amount = String.valueOf(itemAmount);
                        String buyer = M.formatBuyer(p.getDisplayName(), p.getUniqueId());
                        if(SettingManager.autoCollect) {
                            seller.sendMessage(M.getFormatted("chat.sold-message.auto-collect", price,
                                    "%buyer%", buyer,
                                    "%item%", itemName,
                                    "%amount%", amount));
                        } else {
                            TextComponent component = new TextComponent(M.getFormatted("chat.sold-message.prefix", price,
                                    "%buyer%", buyer,
                                    "%item%", itemName,
                                    "%amount%", amount));
                            TextComponent click = new TextComponent(M.getFormatted("chat.sold-message.interaction"));
                            click.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/ah view " + current.getNoteID().toString()));
                            seller.spigot().sendMessage(component, click);
                        }
                    }
                    if (SettingManager.autoCollect && Bukkit.getPlayer(current.getPlayerUUID()) != null) {
                        AuctionHouse.getScheduler().entitySpecificScheduler(seller).run(() -> {
                            if (AuctionHouseStorage.getNote(current.getNoteID()) == null || !current.isSold()) return;
                            int amount = current.getItem().getAmount() - current.getPartiallySoldAmountLeft();
                            CollectSoldItemGUI.collectSoldAuction(seller, current, amount, current.getSoldPrice());
                        }, null);
                    }
                });
    }
    private InventoryButton cancel(){
        return new InventoryButton()
                .creator(player -> ItemManager.cancel)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    Sounds.click(event);
                    AuctionHouse.getGuiManager().openGUI(new AuctionHouseGUI(c), p);
                });
    }

}
