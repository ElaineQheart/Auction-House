package me.elaineqheart.auctionHouse.GUI.impl;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.InventoryButton;
import me.elaineqheart.auctionHouse.GUI.InventoryGUI;
import me.elaineqheart.auctionHouse.GUI.other.Sounds;
import me.elaineqheart.auctionHouse.TaskManager;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.SettingManager;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.configs.M;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.data.ConfigManager;
import me.elaineqheart.auctionHouse.data.ram.AhConfiguration;
import me.elaineqheart.auctionHouse.data.ram.AuctionHouseStorage;
import me.elaineqheart.auctionHouse.data.ram.ItemManager;
import me.elaineqheart.auctionHouse.data.ram.ItemNote;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class MyAuctionsGUI extends InventoryGUI implements Runnable{

    private final AhConfiguration c;
    private int noteSize;
    private int screenSize;

    @Override
    public void run() {
        if (this.getInventory().getViewers().isEmpty()) return;
        decorate(c.getPlayer());
        AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(this, null, TaskManager.GUIUpdateTick);
    }

    public enum MySort{
        ALL_AUCTIONS,
        SOLD_ITEMS,
        EXPIRED_ITEMS,
        ACTIVE_AUCTIONS;

        public static MySort nextMySort(MySort input){
            if(input.equals(MySort.ALL_AUCTIONS)) return MySort.SOLD_ITEMS;
            if(input.equals(MySort.SOLD_ITEMS)) return MySort.EXPIRED_ITEMS;
            if(input.equals(MySort.EXPIRED_ITEMS)) return MySort.ACTIVE_AUCTIONS;
            return MySort.ALL_AUCTIONS;
        }
        public static MySort previousMySort(MySort input){
            if(input.equals(MySort.ACTIVE_AUCTIONS)) return MySort.EXPIRED_ITEMS;
            if(input.equals(MySort.EXPIRED_ITEMS)) return MySort.SOLD_ITEMS;
            if(input.equals(MySort.SOLD_ITEMS)) return MySort.ALL_AUCTIONS;
            return MySort.ACTIVE_AUCTIONS;
        }
    }

    public MyAuctionsGUI(AhConfiguration configuration) {
        super();
        c = configuration;
        c.setView(AhConfiguration.View.MY_AUCTIONS);
        AuctionHouse.getScheduler().entitySpecificScheduler(c.getPlayer()).runDelayed(this, null, TaskManager.GUIUpdateTick);
    }

    @Override
    protected Inventory createInventory() {
        return Bukkit.createInventory(null,ConfigManager.layout.myAhLayout.size()*9, M.getFormatted("inventory-titles.my-auctions"));
    }

    @Override
    public void decorate(Player player) {
        fillOutPlaces(ConfigManager.layout.myAhLayout, player);
        super.decorate(player);
    }

    private void update() {
        decorate(c.getPlayer());
    }

    private int fillOutItems(Player p, List<Integer> itemSlots){
        List<ItemNote> myAuctions = AuctionHouseStorage.getMySortedDateCreated(p.getUniqueId());
        List<ItemNote> returnList;
        switch (c.getMyCurrentSort()) {
            case SOLD_ITEMS -> returnList = myAuctions.stream()
                        .filter(note -> note.isSold() || note.isBIDAuction() && note.hasBidHistory() && note.isExpired())
                        .collect(Collectors.toList());
            case EXPIRED_ITEMS -> returnList = myAuctions.stream()
                        .filter(note -> note.isExpired() && (!note.isBIDAuction() && !note.isSold() || note.isBIDAuction() && !note.hasBidHistory()))
                        .collect(Collectors.toList());
            case ACTIVE_AUCTIONS -> returnList = myAuctions.stream()
                        .filter(note -> !note.isExpired() && note.isTheoreticallyOnAuction())
                        .collect(Collectors.toList());
            default -> returnList = myAuctions;
        }
        return createButtonsForAuctionItems(returnList, itemSlots);
    }

    private int createButtonsForAuctionItems(List<ItemNote> myAuctions, List<Integer> itemSlots) {
        int itemsAdded = 0;
        noteSize = myAuctions.size();
        screenSize = itemSlots.size();

        int pages = (noteSize-1) / screenSize;
        if (c.getMyCurrentPage() > pages) c.setMyCurrentPage(pages);
        if (c.getMyCurrentPage() < 0) c.setMyCurrentPage(0);

        int start = c.getMyCurrentPage() * screenSize;
        int stop = start + screenSize;
        int end = Math.min(noteSize, stop);
        myAuctions = myAuctions.subList(start, end);
        int size = myAuctions.size();
        for(int i = 0; i < screenSize; ++i){
            int j = itemSlots.get(i);
            if (size-1<i) {
                if (ConfigManager.permissions.getAuctionSlots(c.getPlayer()) <= i) continue;
                this.addButton(j, new InventoryButton()
                        .creator(player -> null)
                        .consumer(event -> {}));
                itemsAdded++;
                continue;
            }
            ItemNote note = myAuctions.stream().skip(i).findFirst().orElse(null);
            if (note == null) continue;
            this.addButton(j,auctionItem(note));
            itemsAdded++;
        }
        return itemsAdded;
    }

    private InventoryButton auctionItem(ItemNote note){
        ItemStack item = ItemManager.createItemFromNote(note, c.getPlayer(), true);
        return new InventoryButton()
                .creator(player -> item)
                .consumer(event -> {
                    if(ItemManager.isShulkerBox(item) && event.isRightClick()) {
                        AuctionHouse.getGuiManager().openGUI(new ShulkerViewGUI(note,c, AhConfiguration.View.AUCTION_HOUSE), c.getPlayer());
                        return;
                    }
                    if (ItemManager.isBundle(item) && event.isRightClick()) {
                        AuctionHouse.getGuiManager().openGUI(new BundleViewGUI(note,c, AhConfiguration.View.AUCTION_HOUSE), c.getPlayer());
                        return;
                    }
                    Sounds.click(event);
                    if(note.isSold() || note.isExpired() && note.hasBidHistory() && note.getAdminMessage() == null) {
                        AuctionHouse.getGuiManager().openGUI(new CollectSoldItemGUI(note, c, AhConfiguration.View.MY_AUCTIONS), c.getPlayer());
                    } else if (note.isExpired()) {
                        AuctionHouse.getGuiManager().openGUI(new CollectExpiredItemGUI(note, c), c.getPlayer());
                    } else {
                        if(!note.isBIDAuction()) AuctionHouse.getGuiManager().openGUI(new CancelAuctionGUI(note, c, AhConfiguration.View.MY_AUCTIONS), c.getPlayer());
                        else AuctionHouse.getGuiManager().openGUI(new AuctionViewGUI(note, c, 0, AhConfiguration.View.MY_AUCTIONS), c.getPlayer());
                    }
                });
    }

    private void fillOutPlaces(List<String> places, Player player){
        List<Integer> itemSlots = new ArrayList<>();
        for(int i = 0; i < places.size(); i++) {
            for (int j = 0; j < places.get(i).length(); j += 2) {
                if (places.get(i).charAt(j) == '.') itemSlots.add(i*9+j/2);
            }
        }
        int filledOutItems = fillOutItems(player, itemSlots);
        int displayedAuctionsAmount = Math.max(ConfigManager.permissions.getAuctionSlots(player), filledOutItems);
        fillOutBarriers(displayedAuctionsAmount, itemSlots);
        for(int i = 0; i < places.size(); i++){
            for(int j = 0; j < places.get(i).length(); j+=2){
                int slot = i*9+j/2;
                switch (places.get(i).charAt(j)) {
                    case '#' -> this.addButton(slot, fillerItem());
                    case 'b' -> this.addButton(slot, back());
                    case 'o' -> this.addButton(slot, sortButton(ItemManager.getMySort(c.getMyCurrentSort())));
                    case 'p' -> {
                        if (displayedAuctionsAmount > screenSize) this.addButton(slot, previousPage()); else this.addButton(slot, fillerItem());
                    }
                    case 'n' -> {
                        if (displayedAuctionsAmount > screenSize) this.addButton(slot, nextPage()); else this.addButton(slot, fillerItem());
                    }
                    case 'r' -> this.addButton(slot, refresh());
                    case 'd' -> {
                        if(SettingManager.BIDAuctions) this.addButton(slot, myBids());
                        else this.addButton(slot, fillerItem());
                    }
                    case 'i' -> this.addButton(slot, info());
                }
            }
        }
    }
    private void fillOutBarriers(int auctions, List<Integer> itemSlots) {
        int startPage = c.getMyCurrentPage()*screenSize + screenSize;
        int barriers = startPage - auctions;
        for(int i = 0; i < barriers; i++){
            this.addButton(itemSlots.get(screenSize-i-1), barrier());
        }
    }
    private InventoryButton fillerItem(){
        return new InventoryButton()
                .creator(player -> ItemManager.fillerItem)
                .consumer(event -> {});
    }
    private InventoryButton barrier() {

        return new InventoryButton()
                .creator(player -> ItemManager.lockedSlot)
                .consumer(event -> {
                });
    }

    private InventoryButton refresh(){
        return new InventoryButton()
                .creator(player -> ItemManager.refresh)
                .consumer(event -> {
                    AuctionHouse.getGuiManager().openGUI(new MyAuctionsGUI(c), c.getPlayer());
                    Sounds.click(event);
                });
    }
//    private InventoryButton loading(){
//        return new InventoryButton()
//                .creator(player -> ItemManager.loading)
//                .consumer(event -> {});
//    }
    private InventoryButton sortButton(ItemStack item){
        return new InventoryButton()
                .creator(player -> item)
                .consumer(event -> {
                    Sounds.click(event);
                    if(event.isRightClick()) c.setMyCurrentSort(MySort.previousMySort(c.getMyCurrentSort()));
                    else c.setMyCurrentSort(MySort.nextMySort(c.getMyCurrentSort()));
                    c.setMyCurrentPage(0);
                    update();
                });
    }
    private InventoryButton back(){
        return new InventoryButton()
                .creator(player -> ItemManager.backToMainMenu)
                .consumer(event -> {
                    Sounds.closeEnderChest(event);
                    AuctionHouse.getGuiManager().openGUI(new AuctionHouseGUI(c), c.getPlayer());
                });
    }
    private InventoryButton info(){
        return new InventoryButton()
                .creator(player -> ItemManager.info)
                .consumer(event -> {});
    }
    private InventoryButton myBids(){
        return new InventoryButton()
                .creator(player -> ItemManager.myBids)
                .consumer(event -> {
                    Sounds.click(event);
                    AuctionHouse.getGuiManager().openGUI(new MyBidsGUI(c, 0), c.getPlayer());
                });
    }

    private InventoryButton nextPage(){
        final int pages = ((noteSize == 0 ? 1 : noteSize) - 1) / screenSize;
        ItemStack item = ConfigManager.layout.getItem("n");
        ItemMeta meta = item.getItemMeta();
        assert meta != null;
        meta.setItemName(M.getFormatted("items.next-page.name"));
        meta.setLore(M.getLoreList("items.next-page.lore",
                "%page%", String.valueOf(c.getMyCurrentPage()+1),
                "%pages%", String.valueOf(pages+1)));
        item.setItemMeta(meta);
        return new InventoryButton()
                .creator(player -> item)
                .consumer(event -> {
                    if(c.getMyCurrentPage() == pages) return;
                    if(event.isRightClick()) c.setMyCurrentPage(pages); else c.setMyCurrentPage(c.getMyCurrentPage()+1);
                    Sounds.click(event);
                    update();
                });
    }
    private InventoryButton previousPage(){
        final int pages = ((noteSize == 0 ? 1 : noteSize) - 1) / screenSize;
        ItemStack item = ConfigManager.layout.getItem("p");
        ItemMeta meta = item.getItemMeta();
        assert meta != null;
        meta.setItemName(M.getFormatted("items.previous-page.name"));
        meta.setLore(M.getLoreList("items.previous-page.lore",
                "%page%", String.valueOf(c.getMyCurrentPage()+1),
                "%pages%", String.valueOf(pages+1)));
        item.setItemMeta(meta);
        return new InventoryButton()
                .creator(player -> item)
                .consumer(event -> {
                    if(c.getMyCurrentPage() == 0) return;
                    if(event.isRightClick()) c.setMyCurrentPage(0); else c.setMyCurrentPage(c.getMyCurrentPage()-1);
                    Sounds.click(event);
                    update();
                });
    }

}
