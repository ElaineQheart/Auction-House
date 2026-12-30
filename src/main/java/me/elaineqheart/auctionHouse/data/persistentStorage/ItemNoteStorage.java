package me.elaineqheart.auctionHouse.data.persistentStorage;

import me.elaineqheart.auctionHouse.data.persistentStorage.local.data.ConfigManager;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.data.JsonNoteStorage;
import me.elaineqheart.auctionHouse.data.ram.AuctionHouseStorage;
import me.elaineqheart.auctionHouse.data.ram.ItemManager;
import me.elaineqheart.auctionHouse.data.ram.ItemNote;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.util.HashMap;
import java.util.UUID;

public class ItemNoteStorage {

    private static HashMap<UUID, ItemStack> items = new HashMap<>();
    public static ItemStack getItem(UUID itemNoteID) {
        return items.get(itemNoteID);
    }
    public static void addItem(UUID itemNoteID, ItemStack item) {
        items.put(itemNoteID, item);
    }
    public static void removeItem(UUID itemNoteID) {
        items.remove(itemNoteID);
    }


    public static ItemNote createNote(Player p, ItemStack item, double price, boolean isBIDAuction) {
        ItemNote itemNote = new ItemNote(p, item, price, isBIDAuction);
        ConfigManager.transactionLogger.logSetUpAuction(
                p.getDisplayName(),
                itemNote.getItemName(),
                price,
                item.getAmount(),
                isBIDAuction);

        //if(r()) RedisNoteStorage.createNote(p, item, price); else
        JsonNoteStorage.createNote(itemNote);
        return itemNote;
    }

    public static void saveNotes() throws IOException {
        //if(!r())
        JsonNoteStorage.saveNotes();
    }

    public static void loadNotes() throws IOException {
        //if(!r())
        JsonNoteStorage.loadNotes();
    }

    private static void deleteNote(ItemNote note) {
        //if(r()) RedisNoteStorage.deleteNote(note.getNoteID()); else
        JsonNoteStorage.deleteNote(note);
        removeItem(note.getNoteID());
    }

    public static void deleteCancelNote(ItemNote note) {
        ConfigManager.transactionLogger.logCancelAuction(
                note.getPlayerName(),
                note.getItemName(),
                note.getCurrentPrice(),
                note.getCurrentAmount(),
                note.isBIDAuction());
        deleteNote(note);
    }

    public static void deleteExpiredNote(ItemNote note) {
        ConfigManager.transactionLogger.logExpiredAuction(
                note.getPlayerName(),
                note.getItemName(),
                note.getCurrentPrice(),
                note.getCurrentAmount(),
                note.isBIDAuction());
        deleteNote(note);
    }
    public static void deleteAdminExpiredNote(ItemNote note) {
        ConfigManager.transactionLogger.logAdminExpiredAuction(
                note.getPlayerName(),
                note.getItemName(),
                note.getCurrentPrice(),
                note.getCurrentAmount(),
                note.isBIDAuction());
        if (note.isBIDAuction() && note.hasBidHistory()) {
            setSold(note, true);
            AuctionHouseStorage.checkRemoveBidAuction(note.getNoteID());
        } else {
            deleteNote(note);
        }
    }
    public static void deleteAdminDeletedNote(ItemNote note) {
        ConfigManager.transactionLogger.logAdminDeletedAuction(
                note.getPlayerName(),
                note.getItemName(),
                note.getCurrentPrice(),
                note.getCurrentAmount(),
                note.isBIDAuction());
        if (note.isBIDAuction() && note.hasBidHistory()) {
            setSold(note, true);
            AuctionHouseStorage.checkRemoveBidAuction(note.getNoteID());
        } else {
            deleteNote(note);
        }
    }

    public static void setBuyerName(ItemNote note, String buyerName, UUID playerID) {
        //if(r()) RedisNoteStorage.updateField(note.getNoteID(), "buyerName", buyerName); else
        note.setBuyerName(buyerName, playerID);
    }
    public static void setSold(ItemNote note, boolean isSold) {
        //if(r()) RedisNoteStorage.updateField(note.getNoteID(), "isSold", isSold); else
        note.setSold(isSold);
    }
    public static void setAdminMessage(ItemNote note, String adminMessage) {
        //if(r()) RedisNoteStorage.updateField(note.getNoteID(), "adminMessage", adminMessage); else
        note.setAdminMessage(adminMessage);
    }
    public static void setItem(ItemNote note, ItemStack item) {
        //if(r()) RedisNoteStorage.updateField(note.getNoteID(), "itemData", ItemStackConverter.encode(item)); else
        note.setItem(item);
    }
    public static void setAuctionTime(ItemNote note, long time) {
        //if(r()) RedisNoteStorage.updateField(note.getNoteID(), "auctionTime", time); else
        note.setAuctionTime(time);
    }
    public static void setPartiallySoldAmountLeft(ItemNote note, int amount) {
        //if(r()) RedisNoteStorage.updateField(note.getNoteID(), "partiallySoldAmountLeft", amount); else
        note.setPartiallySoldAmountLeft(amount);
    }
    public static void setPrice(ItemNote note, double amount) {
        //if(r()) RedisNoteStorage.updateField(note.getNoteID(), "price", amount); else
        note.setPrice(amount);
    }
    public static void addBid(ItemNote note, Player player, double amount) {
        note.addBid(player, amount);
    }
    public static void removeBidFromMemory(Player player, ItemNote note) {
        note.removeBid(player);
        AuctionHouseStorage.removeBidFromMemory(player.getUniqueId(), note.getNoteID());
    }

    //public static boolean r() {return SettingManager.useRedis;}

    public enum SortMode {
        NAME,
        PRICE_ASC,
        PRICE_DESC,
        DATE
    }

    public static void purge() {
        for (ItemNote note : AuctionHouseStorage.getAllToSavePersistently()) {
            ConfigManager.transactionLogger.logPurge(
                    note.getPlayerName(),
                    note.getItemName(),
                    note.getCurrentPrice(),
                    note.getCurrentAmount(),
                    note.isBIDAuction()
            );
        }
        //if(r()) RedisNoteStorage.purge();else
        JsonNoteStorage.purge();
    }

    public static void reload() {
        items = new HashMap<>();
    }


    public static boolean setSoldIfOnAuction(ItemNote note, Player p, int amount, double price) {
        //check synchronously when using database

        setSold(note, true);
        setBuyerName(note, p.getDisplayName(), p.getUniqueId());
        if (price != note.getPrice()) {
            if (note.getPartiallySoldAmountLeft() == 0) {
                setPartiallySoldAmountLeft(note, note.getItem().getAmount() - amount);
            } else {
                setPartiallySoldAmountLeft(note, note.getPartiallySoldAmountLeft() - amount);
            }
        }
        saveNotesWithoutCheck();
        ConfigManager.transactionLogger.logTransaction(
                p.getDisplayName(),
                note.getPlayerName(),
                note.getItemName(),
                price,
                amount,
                note.isBIDAuction());
        return true;
    }

    public static boolean collectExpiredAuctionItem(ItemNote note) {
        deleteExpiredNote(note);
        saveNotesWithoutCheck();
        return true;
    }
    public static boolean collectAdminExpiredAuctionItem(ItemNote note) {
        deleteAdminExpiredNote(note);
        saveNotesWithoutCheck();
        return true;
    }
    public static boolean collectAdminDeletedAuctionItem(ItemNote note) {
        deleteAdminDeletedNote(note);
        saveNotesWithoutCheck();
        return true;
    }

    public static boolean collectSoldAuctionItem(ItemNote note, int itemAmount, double price) {
        // create ItemNoteResponse class with method called transactionSuccess()
        if (note == null) return false;
        if (!note.isBIDAuction() && !note.isSold()) return false;
        if (note.isBIDAuction()) {
            if (note.isSold() || !note.isExpired() || !note.hasBidHistory()) return false;
            if (!(note.getAdminMessage() == null || note.getAdminMessage().isEmpty())) return false;
        }
        if (note.getPartiallySoldAmountLeft() != 0 || itemAmount != note.getItem().getAmount()) {
            setPrice(note, note.getPrice() - price);
            ItemStack temp = note.getItem();
            temp.setAmount(note.getItem().getAmount() - itemAmount);
            setItem(note, temp);
            if (note.getPartiallySoldAmountLeft() == note.getItem().getAmount()) {
                setPartiallySoldAmountLeft(note, 0);
                setSold(note, false);
                setBuyerName(note, null, null);
            }
        } else {
            if (note.isBIDAuction()) {
                note.setSold(true);
                AuctionHouseStorage.checkRemoveBidAuction(note.getNoteID());
            } else {
                deleteNote(note);
            }
        }
        saveNotesWithoutCheck();
        return true;
    }

    public static boolean addBidIfOnAuction(ItemNote note, Player p, double price) {
        addBid(note, p, price);
        saveNotesWithoutCheck();
        return true;
    }

    public static boolean claimEndedAuctionItem(Player p, ItemNote note) {
        //check synchronously when using database
        if (note  == null || !note.canClaimBid(p.getUniqueId())) return false;
        removeBidFromMemory(p, note);
        saveNotesWithoutCheck();
        return true;
    }

    public static boolean adminConfirmDeleteItem(ItemNote note, String reason) {
        setAuctionTime(note, -1);
        setAdminMessage(note, reason);
        setItem(note, ItemManager.createDirt());
        saveNotesWithoutCheck();
        return true;
    }

    public static boolean adminConfirmExpireItem(ItemNote note, String reason) {
        setAuctionTime(note, -1);
        setAdminMessage(note, reason);
        saveNotesWithoutCheck();
        return true;
    }



    private static void saveNotesWithoutCheck() {
        try {
            saveNotes();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

}
