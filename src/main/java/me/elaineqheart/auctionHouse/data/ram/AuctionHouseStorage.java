package me.elaineqheart.auctionHouse.data.ram;

import me.elaineqheart.auctionHouse.data.persistentStorage.ItemNoteStorage;
import me.elaineqheart.auctionHouse.data.persistentStorage.local.configs.Blacklist;

import java.util.*;
import java.util.stream.Collectors;

public class AuctionHouseStorage {

    private static final ArrayList<UUID> itemNotes = new ArrayList<>();
    private static final ArrayList<UUID> sortedHighestPrice = new ArrayList<>();
    private static final ArrayList<UUID> sortedTimeLeft = new ArrayList<>();
    private static final ArrayList<UUID> sortedAlphabetical = new ArrayList<>();
    private static final HashMap<UUID, List<UUID>> sortedBids = new HashMap<>(); // player : itemNotes
    private static final HashMap<UUID, List<UUID>> sortedPlayers = new HashMap<>(); // itemNote : players
    private static final HashMap<UUID, ItemNote> notes = new HashMap<>();
    private static final HashMap<List<Map<?, ?>>, List<UUID>> categories = new HashMap<>();

    private static void addToLists(ItemNote note) {
        notes.put(note.getNoteID(), note);
        itemNotes.add(note.getNoteID());
        if(note.isTheoreticallyOnAuction() && !note.isExpired()) {
            sortedHighestPrice.add(note.getNoteID());
            sortedTimeLeft.add(note.getNoteID());
            sortedAlphabetical.add(note.getNoteID());
            categories.forEach((maps, uuids) -> {
                if(!Blacklist.isBlacklisted(note.getItem(), maps)) uuids.add(note.getNoteID());
            });
        }
    }
    private static void removeFromLists(UUID noteID) {
        notes.remove(noteID);
        itemNotes.remove(noteID);
        sortedHighestPrice.remove(noteID);
        sortedTimeLeft.remove(noteID);
        sortedAlphabetical.remove(noteID);
        categories.forEach((maps, uuids) -> uuids.remove(noteID));
    }
    private static void addWhiteList(List<Map<?, ?>> whitelist) {
        categories.put(whitelist, itemNotes.stream()
                .filter(noteID -> !Blacklist.isBlacklisted(notes.get(noteID).getItem(), whitelist))
                .collect(Collectors.toList()));
    }

    public static void add(ItemNote note) {
        addToLists(note);
        updateSortedLists();
    }

    public static void setup(ItemNote[] notes) {
        clear();
        for(ItemNote note : notes) {
            if(note == null) continue;
            addToLists(note);
        }
        updateBids();
        updateSortedLists();
    }

    private static void clear() {
        itemNotes.clear();
        sortedHighestPrice.clear();
        sortedTimeLeft.clear();
        sortedAlphabetical.clear();
        sortedBids.clear();
        sortedPlayers.clear();
        notes.clear();
    }

    public static void deleteNote(ItemNote item) {
        removeFromLists(item.getNoteID());
    }

    public static boolean canStillCollectBid(UUID player, ItemNote note) {return !note.getClaimedPlayers().contains(player);}

    public static void removeBidFromMemory(UUID player, UUID noteID) {
        if(sortedBids.containsKey(player)) sortedBids.get(player).remove(noteID);
        if(sortedPlayers.containsKey(noteID)) {
            sortedPlayers.get(noteID).remove(player);
            checkRemoveBidAuction(noteID);
        }
    }
    public static void checkRemoveBidAuction(UUID noteID) {
        if(!notes.get(noteID).isBIDAuction() || !notes.get(noteID).isSold()) return;
        if(!sortedPlayers.containsKey(noteID) || sortedPlayers.get(noteID).isEmpty()) {
            sortedPlayers.remove(noteID);
            sortedBids.remove(notes.get(noteID).getPlayerUUID());
            removeFromLists(noteID);
        }
    }

    public static List<ItemNote> getAllToSavePersistently() {
        return itemNotes.stream().map(notes::get).toList(); //keep order
    }

    public static List<ItemNote> getSortedList(ItemNoteStorage.SortMode mode, AhConfiguration c){
        String search = c.getCurrentSearch();
        List<UUID> list = new ArrayList<>();
        switch (mode) {
            case DATE -> list = sortedTimeLeft;
            case NAME -> list = sortedAlphabetical;
            case PRICE_ASC -> list = sortedHighestPrice;
            case PRICE_DESC -> list = sortedHighestPrice.reversed();
        }
        return list.stream()
                .map(notes::get)
                .filter(note -> note.isTheoreticallyOnAuction() && !note.isExpired() && !note.isOnWaitingList())
                .filter(note -> search.isEmpty() || note.getSearchIndex(c.getPlayer()).stream().anyMatch(string -> string.contains(search.toLowerCase())))
                .filter(note -> switch (c.getBinFilter()) {
                    case ALL -> true;
                    case AUCTIONS_ONLY -> note.isBIDAuction();
                    case BIN_ONLY ->  !note.isBIDAuction();
                })
                .collect(Collectors.toList());
    }

    public static void applyWhitelist(List<ItemNote> notes, List<Map<?, ?>> whitelist) {
        if(!categories.containsKey(whitelist)) {addWhiteList(whitelist);}
        notes.removeIf(note -> categories.get(whitelist).contains(note.getNoteID()));
    }

    public static List<ItemNote> getMySortedDateCreated(UUID playerID){ //use only for online players
        return itemNotes.stream()
                .map(notes::get)
                .filter(note -> Objects.equals(note.getPlayerUUID(), playerID))
                .filter(note -> !(note.isBIDAuction() && note.isSold()))
                .toList(); // toList() makes it unmodifiable
    }

    public static int getNumberOfAuctions(UUID playerID) {
        return getMySortedDateCreated(playerID).size();
    }

    public static ItemNote getNote(UUID noteID) {
        return notes.get(noteID);
    }

    public static List<ItemNote> getMyBids(UUID playerID) {
        if(!sortedBids.containsKey(playerID)) return List.of();
        return sortedBids.get(playerID).stream()
                .map(notes::get)
                .filter(itemNote -> itemNote.canClaimBid(playerID))
                .toList();
    }

    public static void addBid(UUID playerID, UUID noteID) {
        List<UUID> bids = sortedBids.computeIfAbsent(playerID, k -> new ArrayList<>());
        if(!bids.contains(noteID)) bids.addFirst(noteID);
        List<UUID> players = sortedPlayers.computeIfAbsent(noteID, k -> new ArrayList<>());
        if(!players.contains(playerID)) players.addFirst(playerID);
    }

    private static void updateBids() {
        for(UUID noteID : itemNotes) {
            ItemNote note = notes.get(noteID);
            if (!note.isBIDAuction()) continue;
            for(UUID playerID : note.getBidders()) {
                if(canStillCollectBid(playerID, note)) addBid(playerID, note.getNoteID());
            }
        }
    }

    private static void updateSortedLists(){
        //these lists of the auction items are sorted by price, creation data and the alphabet
        sortedAlphabetical.sort(Comparator.comparing(o -> notes.get(o).getItemName()));
        sortedHighestPrice.sort(Comparator.comparing(o -> notes.get(o).getPrice()));
        sortedTimeLeft.sort((Comparator.comparing(o -> notes.get(o).getTimeLeft())));
    }
}
