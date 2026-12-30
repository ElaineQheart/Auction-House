package me.elaineqheart.auctionHouse.GUI.impl;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.InventoryButton;
import me.elaineqheart.auctionHouse.GUI.InventoryGUI;
import me.elaineqheart.auctionHouse.GUI.other.Sounds;
import me.elaineqheart.auctionHouse.GUI.other.input.InputHandler;
import me.elaineqheart.auctionHouse.TaskManager;
import me.elaineqheart.auctionHouse.data.StringUtils;
import me.elaineqheart.auctionHouse.data.persistentStorage.ItemNoteStorage;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.SettingManager;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.configs.M;
import me.elaineqheart.auctionHouse.data.ram.*;
import me.elaineqheart.auctionHouse.pluginDependencies.VaultUnlockedHook;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import static org.apache.commons.lang3.compare.ComparableUtils.is;

public class AuctionViewGUI extends InventoryGUI implements Runnable{

    private final ItemNote note;
    private final AhConfiguration c;
    private double bid;
    private boolean topBid;
    private final AhConfiguration.View goBackTo;

    public static Map<Player, AuctionViewGUI> currentGUIs = new HashMap<>();

    @Override
    public void run() {
        if (this.getInventory().getViewers().isEmpty()) return;
        if (note.isBIDAuction() && note.isExpired()) {
            if (note.getPlayerUUID().equals(c.getPlayer().getUniqueId())) {
                if (note.hasBidHistory() && note.getAdminMessage() == null) {
                    AuctionHouse.getGuiManager().openGUI(new CollectSoldItemGUI(note, c, goBackTo), c.getPlayer());
                } else {
                    AuctionHouse.getGuiManager().openGUI(new CollectExpiredItemGUI(note, c), c.getPlayer());
                }
            } else {
                AuctionHouse.getGuiManager().openGUI(new EndedAuctionGUI(note, c, goBackTo), c.getPlayer());
            }
            return;
        }
        decorate(c.getPlayer());
        AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(this, null, TaskManager.GUIUpdateTick);
    }

    public void update() {
        decorate(c.getPlayer());
    }

    public AuctionViewGUI(ItemNote note, AhConfiguration configuration, double bid, AhConfiguration.View backTo) {
        super();
        this.note = note;
        c = configuration;
        this.goBackTo = backTo;
        c.setView(AhConfiguration.View.AUCTION_VIEW);
        this.bid = bid;
        if(this.bid == 0) this.bid = note.hasBidHistory() ? Bid.nextMinBid(note.getPrice()) : note.getPrice();
        currentGUIs.put(c.getPlayer(), this);
        AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(this, null, TaskManager.GUIUpdateTick);
    }

    @Override
    protected Inventory createInventory() {
        return Bukkit.createInventory(null,6*9, M.getFormatted("inventory-titles.auction-view"));
    }

    @Override
    public void decorate(Player player) {
        topBid = Objects.equals(note.getLastBidder(), player.getUniqueId());
        double newBid = note.hasBidHistory() ? Bid.nextMinBid(note.getPrice()) : note.getPrice();
        if(this.bid < newBid) this.bid = newBid;
        fillOutPlaces(new String[]{
                "# # # # # # # # #",
                "# # # # . # # # #",
                "# # # # # # # # #",
                "# # # # # # # # #",
                "# # # # # # # # #",
                "# # # # # # # # #"
        },fillerItem());
        this.addButton(13, buyingItem());

        if(note.isBIDAuction()) decorateBID(player);
        else decorateBIN(player);

        if(c.shouldKeepOpen()) this.addButton(49, back());
        super.decorate(player);
    }

    private void decorateBID(Player player) {
        this.addButton(33, bidHistory());
        if(topBid) {
            this.addButton(29, topBid());
            return;
        }
        double increase = bid - note.getBid(player);
        if(note.getPlayerUUID().equals(player.getUniqueId())) {
            if(!note.hasBidHistory()) this.addButton(31, cancelAuction());
            this.addButton(29, submitBid());
            return;
        }
        if (is(VaultUnlockedHook.getBalance(player)).lessThan(BigDecimal.valueOf(increase))) {
            this.addButton(29, cannotAffordBid());
        } else {
            this.addButton(29, submitBid());
            this.addButton(31, bidExplanation());
        }
    }

    private void decorateBIN(Player player) {
        int slot = SettingManager.partialSelling && note.getCurrentAmount() > 1 ? 30 : 31;
        if (is(VaultUnlockedHook.getBalance(player)).lessThan(BigDecimal.valueOf(note.getPrice()))) {
            this.addButton(slot,armadilloScute());
        } else {
            this.addButton(slot,turtleScute());
        }
        if(slot == 30) {
            this.addButton(32,sign());
        }
    }

    @Override
    public void onClose(InventoryCloseEvent event) {
        currentGUIs.remove(c.getPlayer());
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
                        AuctionHouse.getGuiManager().openGUI(new BundleViewGUI(note,c, goBackTo), c.getPlayer());
                    }
                });
    }
    private InventoryButton back() {
        return new InventoryButton()
                .creator(player -> ItemManager.backToMainMenu)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    Sounds.click(event);
                    AuctionHouse.getGuiManager().openGUI(p, c, goBackTo);
                });
    }
    private InventoryButton armadilloScute() {
        return new InventoryButton()
                .creator(player -> ItemManager.createArmadilloScute(note.getPrice()))
                .consumer(Sounds::villagerDeny);
    }
    private InventoryButton turtleScute() {
        return new InventoryButton()
                .creator(player -> ItemManager.createTurtleScute(note.getCurrentPrice()))
                .consumer(event -> {
                    Sounds.click(event);
                    if(note.getPlayerUUID().equals(event.getWhoClicked().getUniqueId())) {
                        event.getWhoClicked().sendMessage(M.getFormatted("chat.own-auction"));
                        return;
                    }
                    ItemStack item = note.getItem();
                    item.setAmount(note.getCurrentAmount());
                    AuctionHouse.getGuiManager().openGUI(new ConfirmBuyGUI(note, c, item), (Player) event.getWhoClicked());
                });
    }
    private InventoryButton sign() {
        return new InventoryButton()
                .creator(player -> ItemManager.chooseItemBuyAmount)
                .consumer(event -> {
                    Player p = (Player) event.getWhoClicked();
                    Sounds.click(event);
                    if(note.getPlayerUUID().equals(event.getWhoClicked().getUniqueId())) {
                        p.sendMessage(M.getFormatted("chat.own-auction"));
                        return;
                    }
                    InputHandler handler = new InputHandler() {
                        public void execute(Player p, String typedText) {
                            try {
                                int amount = Integer.parseInt(typedText);
                                if (amount <= 0 || amount > note.getCurrentAmount()) throw new RuntimeException();
                                if (is(BigDecimal.valueOf(note.getPrice() / note.getItem().getAmount() * amount)).greaterThan(VaultUnlockedHook.getBalance(p))) {
                                    AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(note, c, 0, goBackTo), p);
                                    p.sendMessage(M.getFormatted("chat.not-enough-money"));
                                    Sounds.villagerDeny(event);
                                    return;
                                }
                                ItemStack item = note.getItem();
                                item.setAmount(amount);
                                AuctionHouse.getGuiManager().openGUI(new ConfirmBuyGUI(note, c, item), p);
                            } catch (Exception e) {
                                AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(note, c, 0, goBackTo), p);
                                p.sendMessage(M.getFormatted("chat.invalid-amount"));
                                Sounds.villagerDeny(event);
                            }
                        }
                        public void onClose(Player p) {
                            AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(() ->
                                    AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(note, c, 0, goBackTo), c.getPlayer()),
                                    null,
                                    1);
                        }
                    };
                    AuctionHouse.getInputManager().open(p, "inventory-titles.anvil-set-amount", handler);
                });
    }

    private InventoryButton bidHistory() {
        return new InventoryButton()
                .creator(player -> ItemManager.createBidHistory(note.getBidHistoryList()))
                .consumer(event -> {});
    }
    private InventoryButton bidExplanation() {
        return new InventoryButton()
                .creator(player -> ItemManager.createBidExplanation(bid))
                .consumer(event -> {
                    Sounds.click(event);
                    InputHandler handler = new InputHandler() {
                        public void execute(Player p, String typedText) {
                            double amount = StringUtils.parsePositiveNumber(typedText);
                            if (amount <= bid) {
                                p.sendMessage(M.getFormatted("chat.invalid-amount"));
                                Sounds.villagerDeny(event);
                                AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(note, c, 0, goBackTo), p);
                                return;
                            }
                            if (is(BigDecimal.valueOf(amount)).greaterThan(VaultUnlockedHook.getBalance(p))) {
                                p.sendMessage(M.getFormatted("chat.not-enough-money"));
                                Sounds.villagerDeny(event);
                                AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(note, c, 0, goBackTo), p);
                            } else {
                                bid = amount;
                                AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(note, c, bid, goBackTo), p);
                            }
                        }
                        public void onClose(Player p) {
                            AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(() ->
                                    AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(note, c, bid, goBackTo), c.getPlayer()),
                                    null,
                                    1);
                        }
                    };
                    AuctionHouse.getInputManager().open(c.getPlayer(), "inventory-titles.anvil-set-bid", handler);
                });
    }
    private InventoryButton submitBid() {
        return new InventoryButton()
                .creator(player -> note.getPlayerUUID().equals(player.getUniqueId()) ?
                        ItemManager.createOwnBid(bid) : ItemManager.createSubmitBid(bid, note.getBid(player)))
                .consumer(event -> {
                    Sounds.click(event);

                    if(note.getPlayerUUID().equals(event.getWhoClicked().getUniqueId())) {
                        event.getWhoClicked().sendMessage(M.getFormatted("chat.own-auction"));
                        return;
                    }
                    if(note.isExpired()) {
                        event.getWhoClicked().sendMessage(M.getFormatted("chat.expired"));
                        return;
                    }
                    AuctionHouse.getGuiManager().openGUI(new ConfirmBidGUI(note, c, bid, goBackTo == AhConfiguration.View.AUCTION_HOUSE), c.getPlayer());
                });
    }
    private InventoryButton cannotAffordBid() {
        return new InventoryButton()
                .creator(player -> ItemManager.createCannotAffordBid(bid))
                .consumer(Sounds::villagerDeny);
    }
    private InventoryButton topBid() {
        return new InventoryButton()
                .creator(player -> ItemManager.createTopBid(note.getPrice(), bid))
                .consumer(event -> c.getPlayer().sendMessage(M.getFormatted("chat.already-top-bid")));
    }
    private InventoryButton cancelAuction() {
        return new InventoryButton()
                .creator(player -> ItemManager.cancelAuction)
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
                        Sounds.villagerDeny(event);
                        return;
                    }
                    if (current.hasBidHistory()) {
                        p.sendMessage(M.getFormatted("chat.already-sold3"));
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
