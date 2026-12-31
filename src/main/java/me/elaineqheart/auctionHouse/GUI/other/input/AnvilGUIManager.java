package me.elaineqheart.auctionHouse.GUI.other.input;

import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.other.Sounds;
import me.elaineqheart.auctionHouse.data.ram.ItemManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.view.AnvilView;

import java.util.HashMap;
import java.util.Map;

public class AnvilGUIManager implements Listener {

    private final Map<Inventory, InputHandler> activeInventories = new HashMap<>();

    @SuppressWarnings("UnstableApiUsage")
    public void open(Player player, String inventoryTitle, InputHandler handler) {
        AnvilView view = MenuType.ANVIL.create(player, inventoryTitle);
        view.setMaximumRepairCost(0);
        view.setItem(0, ItemManager.emptyPaper);
        registerHandledInventory(view.getTopInventory(), handler);
        player.openInventory(view);
    }

    public void registerHandledInventory(Inventory inventory, InputHandler handler) {
        activeInventories.put(inventory,handler);
    }

    @SuppressWarnings("UnstableApiUsage")
    @EventHandler
    public void handleClick(InventoryClickEvent event) {
        InputHandler handler = activeInventories.get(event.getView().getTopInventory());
        if (handler == null) return;

        event.setCancelled(true);
        ItemStack paperItem = event.getInventory().getItem(0);
        assert paperItem != null;
        if (event.getRawSlot() == 0) {
            Sounds.breakWood(event);
            openGUI(event, "", handler, paperItem);
        }
        if (event.getRawSlot() == 1) {
            AnvilView view = (AnvilView) event.getView();
            view.setItem(0, ItemManager.emptyPaper); // this removes the enchantment cost for some reason
        }
        if (event.getRawSlot() != 2) return;
        ItemStack resultItem = event.getCurrentItem();
        if (resultItem == null) return;
        ItemMeta meta = resultItem.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            Sounds.click(event);
            //remove the paper, else it will end up in the players inventory
            String typedText = meta.getDisplayName();
            openGUI(event, typedText, handler, paperItem);
        }
    }

    private void openGUI(InventoryClickEvent event, String typedText, InputHandler handler, ItemStack paperItem) {
        Player player = (Player) event.getWhoClicked();
        player.getOpenInventory().getTopInventory().remove(paperItem);
        player.getOpenInventory().getBottomInventory().remove(paperItem);
        activeInventories.remove(event.getView().getTopInventory());
        handler.execute(player, typedText);
    }

    @SuppressWarnings("UnstableApiUsage")
    @EventHandler //also set the name formatted
    public void handleTyping(PrepareAnvilEvent event) {
        AnvilView anvilView = event.getView();
        InputHandler handler = activeInventories.get(anvilView.getTopInventory());
        if (handler == null) return;

        ItemStack result = event.getInventory().getItem(2);
        if (result == null) return;

        AuctionHouse.getScheduler().entitySpecificScheduler(anvilView.getPlayer()).runDelayed(() -> anvilView.setRepairCost(0),
                null,
                1);
    }

    @EventHandler
    public void handleClose(InventoryCloseEvent event) {
        InputHandler handler = activeInventories.get(event.getView().getTopInventory());
        if (handler == null) return;
        ItemStack paperItem = event.getInventory().getItem(0);
        Player p = (Player) event.getPlayer();
        //remove the paper, else it will end up in the players inventory
        assert paperItem != null;
        p.getOpenInventory().getTopInventory().remove(paperItem);
        p.getOpenInventory().getBottomInventory().remove(paperItem);
        handler.onClose(p);
    }

    public void forceCloseAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Inventory inv = player.getOpenInventory().getTopInventory();
            if(activeInventories.containsKey(inv)) {
                ItemStack paperItem = inv.getItem(0);
                assert paperItem != null;
                player.getOpenInventory().getTopInventory().remove(paperItem);
                player.getOpenInventory().getBottomInventory().remove(paperItem);
                player.closeInventory();
            }
        }
    }

}
