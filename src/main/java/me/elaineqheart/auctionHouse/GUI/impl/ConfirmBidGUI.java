package me.elaineqheart.auctionHouse.GUI.impl;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.InventoryButton;
import me.elaineqheart.auctionHouse.GUI.InventoryGUI;
import me.elaineqheart.auctionHouse.GUI.other.Sounds;
import me.elaineqheart.auctionHouse.data.persistentStorage.ItemNoteStorage;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.configs.M;
import me.elaineqheart.auctionHouse.data.ram.*;
import me.elaineqheart.auctionHouse.pluginDependencies.VaultUnlockedHook;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import static org.apache.commons.lang3.compare.ComparableUtils.is;

public class ConfirmBidGUI extends InventoryGUI {

    private final ItemNote note;
    private final AhConfiguration c;
    private final double price;
    private final boolean goBackToAuctionHouse;

    public ConfirmBidGUI(ItemNote note, AhConfiguration configuration, double bid, boolean goBackToAuctionHouse) {
        super();
        this.note = note;
        c = configuration;
        price = bid;
        this.goBackToAuctionHouse = goBackToAuctionHouse;
    }

    @Override
    protected Inventory createInventory() {
        return Bukkit.createInventory(null,3*9, M.getFormatted("inventory-titles.confirm-bid"));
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
                .creator(player -> ItemManager.createBuyingItemDisplay(note.getItem()))
                .consumer(event -> {});
    }
    private InventoryButton confirm(){
        return new InventoryButton()
                .creator(player -> ItemManager.createConfirm(price - note.getBid(player)))
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();

                    ItemNote current = AuctionHouseStorage.getNote(note.getNoteID());
                    if (current == null) {
                        p.sendMessage(M.getFormatted("chat.non-existent2"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if(!current.isTheoreticallyOnAuction()) {
                        p.sendMessage(M.getFormatted("chat.already-sold2"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if(current.isExpired()) {
                        event.getWhoClicked().sendMessage(M.getFormatted("chat.expired"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if ((current.hasBidHistory() ? Bid.nextMinBid(current.getPrice()) : current.getPrice()) > price) {
                        p.sendMessage(M.getFormatted("chat.already-sold3"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    double increase = price - current.getBid(p);
                    if (is(VaultUnlockedHook.getBalance(p)).lessThan(BigDecimal.valueOf(increase))) { //extra check to make sure that they have enough coins
                        p.sendMessage(M.getFormatted("chat.not-enough-money"));
                        Sounds.villagerDeny(event);
                        return;
                    }


                    if(!VaultUnlockedHook.withdraw(p, increase).transactionSuccess()) {
                        p.sendMessage(M.getFormatted("chat.transaction-failed"));
                        Sounds.villagerDeny(event);
                        return;
                    }
                    boolean success = ItemNoteStorage.addBidIfOnAuction(current, p, price);
                    if (!success) {
                        p.sendMessage(M.getFormatted("chat.non-existent"));
                        Sounds.villagerDeny(event);
                        VaultUnlockedHook.deposit(p, increase);
                        return;
                    }

                    Sounds.experience(event);
                    p.sendMessage(M.getFormatted("chat.placed-bid", price,
                            "%item%", current.getItemName()));
                    if (c.shouldKeepOpen()) {
                        AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(current, c, 0, goBackToAuctionHouse ?
                                AhConfiguration.View.AUCTION_HOUSE : AhConfiguration.View.MY_AUCTIONS), p);
                    }
                    else AuctionHouse.getScheduler().entitySpecificScheduler(p).run(p::closeInventory, null);

                    Set<UUID> bidders = current.getBidders();
                    bidders.remove(p.getUniqueId());
                    for(UUID id : bidders) {
                        Player bidder = Bukkit.getPlayer(id);
                        if(bidder == null) continue;
                        double difference = price - current.getBid(bidder);
                        bidder.sendMessage(M.getFormatted("chat.outbid.prefix", difference,
                                "%player%", M.formatPlayer(p.getDisplayName(), p.getUniqueId()),
                                "%item%", current.getItemName()));
                        TextComponent click = new TextComponent(M.getFormatted("chat.outbid.interaction"));
                        click.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/ah view " + current.getNoteID().toString()));
                        bidder.spigot().sendMessage(click);
                        if(AuctionViewGUI.currentGUIs.get(bidder) == null) continue;
                        AuctionViewGUI.currentGUIs.get(bidder).update();
                    }
                    Player itemOwner = Bukkit.getPlayer(current.getPlayerUUID());
                    if (itemOwner != null && AuctionViewGUI.currentGUIs.get(itemOwner) != null) AuctionViewGUI.currentGUIs.get(itemOwner).update();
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
