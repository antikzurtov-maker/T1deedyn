package dev.t1deedyn.luckybarrel;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LuckyBarrelPlugin extends JavaPlugin implements Listener, CommandExecutor {
    private static final String PREFIX = ChatColor.DARK_PURPLE + "[LuckyBarrel] " + ChatColor.GRAY;
    private static final int[] INPUT_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<UUID, Session>();
    private final Random random = new Random();
    private Location barrelLocation;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadBarrel();
        Bukkit.getPluginManager().registerEvents(this, this);
        for (final Player online : Bukkit.getOnlinePlayers()) {
            new BukkitRunnable() {
                @Override public void run() { restorePending(online); }
            }.runTaskLater(this, 20L);
        }
        getCommand("roulette").setExecutor(this);
        getCommand("luckybarrel").setExecutor(this);
        getLogger().info("LuckyBarrel enabled for Paper 1.16.5.");
    }

    @Override
    public void onDisable() {
        for (Map.Entry<UUID, Session> entry : sessions.entrySet()) {
            Session session = entry.getValue();
            List<ItemStack> pending = session.finished ? Collections.<ItemStack>emptyList()
                    : (session.busy && session.originalItems != null
                    ? cloneItems(session.originalItems) : collectInput(session.inventory));
            if (!pending.isEmpty()) savePending(entry.getKey(), pending);
        }
        sessions.clear();
        saveConfig();
    }

    private void loadBarrel() {
        if (!getConfig().getBoolean("barrel.enabled", false)) {
            barrelLocation = null;
            return;
        }
        String worldName = getConfig().getString("barrel.world", "");
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            barrelLocation = null;
            getLogger().warning("Configured barrel world is not loaded: " + worldName);
            return;
        }
        barrelLocation = new Location(world, getConfig().getInt("barrel.x"),
                getConfig().getInt("barrel.y"), getConfig().getInt("barrel.z"));
    }

    private void saveBarrel(Location location) {
        barrelLocation = location.getBlock().getLocation();
        getConfig().set("barrel.enabled", true);
        getConfig().set("barrel.world", barrelLocation.getWorld().getName());
        getConfig().set("barrel.x", barrelLocation.getBlockX());
        getConfig().set("barrel.y", barrelLocation.getBlockY());
        getConfig().set("barrel.z", barrelLocation.getBlockZ());
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("roulette")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(PREFIX + "Эта команда доступна только игроку.");
                return true;
            }
            openMenu((Player) sender);
            return true;
        }
        if (!sender.hasPermission("luckybarrel.admin")) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Недостаточно прав.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(ChatColor.LIGHT_PURPLE + "LuckyBarrel команды:");
            sender.sendMessage(ChatColor.GRAY + "/luckybarrel set, remove, reload, info");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("set")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(PREFIX + "Команду set нужно выполнить в игре.");
                return true;
            }
            Block target = ((Player) sender).getTargetBlock((java.util.Set<Material>) null, 6);
            if (target.getType() != Material.BARREL) {
                sender.sendMessage(PREFIX + ChatColor.RED + "Посмотри на бочку в пределах 6 блоков.");
                return true;
            }
            saveBarrel(target.getLocation());
            sender.sendMessage(PREFIX + ChatColor.GREEN + "Бочка LuckyBarrel установлена.");
        } else if (sub.equals("remove")) {
            barrelLocation = null;
            getConfig().set("barrel.enabled", false);
            saveConfig();
            sender.sendMessage(PREFIX + ChatColor.YELLOW + "Бочка LuckyBarrel отключена.");
        } else if (sub.equals("reload")) {
            reloadConfig();
            loadBarrel();
            sender.sendMessage(PREFIX + ChatColor.GREEN + "Конфигурация перезагружена.");
        } else if (sub.equals("info")) {
            if (barrelLocation == null) sender.sendMessage(PREFIX + "Бочка не установлена.");
            else sender.sendMessage(PREFIX + "Бочка: " + barrelLocation.getWorld().getName() + " "
                    + barrelLocation.getBlockX() + " " + barrelLocation.getBlockY() + " " + barrelLocation.getBlockZ());
        } else {
            sender.sendMessage(PREFIX + "Использование: /luckybarrel <set|remove|reload|info>");
        }
        return true;
    }

    @EventHandler
    public void onBarrelInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null || barrelLocation == null) return;
        if (!event.getClickedBlock().getLocation().equals(barrelLocation)) return;
        event.setCancelled(true);
        openMenu(event.getPlayer());
    }

    private void openMenu(Player player) {
        Session old = sessions.remove(player.getUniqueId());
        if (old != null) {
            if (old.busy && old.originalItems != null) returnItems(player, old.originalItems);
            else if (!old.finished) returnItems(player, collectInput(old.inventory));
            old.finished = true;
        }
        MenuHolder holder = new MenuHolder();
        Inventory inventory = Bukkit.createInventory(holder, 54, ChatColor.DARK_PURPLE + "✦ Lucky Barrel ✦");
        holder.inventory = inventory;
        Session session = new Session(inventory);
        sessions.put(player.getUniqueId(), session);
        paintFrame(inventory);
        player.openInventory(inventory);
        player.playSound(player.getLocation(), Sound.BLOCK_BARREL_OPEN, 0.7f, 1.2f);
    }

    private void paintFrame(Inventory inventory) {
        ItemStack filler = named(Material.PURPLE_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 54; i++) {
            if (!isInputSlot(i)) inventory.setItem(i, filler);
        }
        inventory.setItem(4, named(Material.BARREL, ChatColor.LIGHT_PURPLE + "Lucky Barrel",
                ChatColor.GRAY + "Положи предметы в свободные слоты."));
        inventory.setItem(45, named(Material.BOOK, ChatColor.YELLOW + "Как это работает",
                ChatColor.GRAY + "Нажми SPIN, чтобы запустить анимацию.",
                ChatColor.GRAY + "Предметы всегда возвращаются владельцу."));
        inventory.setItem(49, named(Material.LIME_DYE, ChatColor.GREEN + "▶ SPIN",
                ChatColor.GRAY + "Запустить декоративное колесо"));
        inventory.setItem(53, named(Material.BARRIER, ChatColor.RED + "Закрыть"));
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof MenuHolder)) return;
        if (event.getClickedInventory() == null) {
            event.setCancelled(true);
            return;
        }
        if (event.getClickedInventory().equals(top)) {
            int slot = event.getRawSlot();
            if (slot == 49) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player) startSpin((Player) event.getWhoClicked());
            } else if (slot == 53) {
                event.setCancelled(true);
                event.getWhoClicked().closeInventory();
            } else if (slot == 45 || !isInputSlot(slot)) {
                event.setCancelled(true);
            } else {
                Session session = sessions.get(event.getWhoClicked().getUniqueId());
                if (session == null || session.busy || session.finished) event.setCancelled(true);
            }
        } else if (event.isShiftClick()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder)) return;
        for (Integer rawSlot : event.getRawSlots()) {
            if (rawSlot < event.getView().getTopInventory().getSize()) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private void startSpin(final Player player) {
        final Session session = sessions.get(player.getUniqueId());
        if (session == null || session.busy) return;
        List<ItemStack> items = collectInput(session.inventory);
        if (items.isEmpty()) {
            player.sendMessage(PREFIX + ChatColor.YELLOW + "Сначала положи предметы в бочку.");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
            return;
        }
        session.originalItems = cloneItems(items);
        session.busy = true;
        clearInput(session.inventory);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.0f);
        final double result = rollMultiplier();
        final int duration = Math.max(20, getConfig().getInt("animation.duration-ticks", 60));
        final Material[] reel = {Material.SUNFLOWER, Material.POPPY, Material.BLUE_ORCHID, Material.AZURE_BLUET,
                Material.OXEYE_DAISY, Material.LILAC, Material.FERN, Material.SWEET_BERRY_BUSH};
        new BukkitRunnable() {
            private int tick = 0;
            private int step = 0;
            @Override
            public void run() {
                if (!player.isOnline() || sessions.get(player.getUniqueId()) != session || session.finished) {
                    cancel();
                    return;
                }
                tick += 2;
                int interval = tick < duration / 2 ? 2 : tick < duration * 3 / 4 ? 4 : 8;
                if (tick % interval == 0) {
                    Material material = reel[(step++) % reel.length];
                    ItemStack icon = named(material, ChatColor.LIGHT_PURPLE + "✦");
                    for (int slot : INPUT_SLOTS) session.inventory.setItem(slot, icon);
                    player.playSound(player.getLocation(), configuredSound(), 0.35f, 0.8f + (float) tick / duration);
                }
                if (tick >= duration) {
                    cancel();
                    finishSpin(player, session, result);
                }
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    private void finishSpin(Player player, Session session, double multiplier) {
        if (session.finished || sessions.get(player.getUniqueId()) != session) return;
        clearInput(session.inventory);
        if (multiplier == 0.0) {
            Material[] plants = {Material.FERN, Material.SWEET_BERRY_BUSH, Material.POPPY, Material.DANDELION,
                    Material.BLUE_ORCHID, Material.AZURE_BLUET, Material.OXEYE_DAISY, Material.LILAC,
                    Material.SUNFLOWER, Material.TALL_GRASS, Material.LARGE_FERN, Material.ALLIUM,
                    Material.CORNFLOWER, Material.LILY_OF_THE_VALLEY};
            for (int i = 0; i < INPUT_SLOTS.length; i++) {
                session.inventory.setItem(INPUT_SLOTS[i], named(plants[i % plants.length],
                        ChatColor.GREEN + "✿ " + ChatColor.WHITE + "Цветочное превращение"));
            }
            player.sendTitle(ChatColor.RED + "×0", ChatColor.GREEN + "Цветы и кусты! Предметы сохранены",
                    5, 35, 10);
            player.playSound(player.getLocation(), Sound.BLOCK_GRASS_BREAK, 1.0f, 0.8f);
            if (getConfig().getBoolean("animation.particles", true)) {
                player.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, player.getLocation().add(0, 1, 0),
                        35, 0.7, 0.8, 0.7, 0.05);
            }
        } else {
            session.inventory.setItem(31, named(Material.NETHER_STAR,
                    ChatColor.GOLD + "Результат: x" + formatMultiplier(multiplier),
                    ChatColor.GRAY + "Это визуальный результат. Предметы возвращены."));
            player.sendTitle(ChatColor.LIGHT_PURPLE + "x" + formatMultiplier(multiplier),
                    ChatColor.GRAY + "Все предметы возвращены без изменений", 5, 35, 10);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        }
        List<ItemStack> returned = session.originalItems == null ? Collections.<ItemStack>emptyList()
                : cloneItems(session.originalItems);
        session.originalItems = null;
        session.busy = false;
        session.finished = true;
        returnItems(player, returned);
        if (getConfig().getBoolean("announcements.enabled", true)
                && multiplier >= getConfig().getDouble("announcements.minimum-multiplier", 10.0)) {
            Bukkit.broadcastMessage(ChatColor.DARK_PURPLE + "[LuckyBarrel] " + ChatColor.LIGHT_PURPLE
                    + player.getName() + ChatColor.GRAY + " получил визуальный результат "
                    + ChatColor.GOLD + "x" + formatMultiplier(multiplier));
        }
        new BukkitRunnable() {
            @Override public void run() {
                if (sessions.get(player.getUniqueId()) == session && player.isOnline()) {
                    clearInput(session.inventory);
                    session.inventory.setItem(31, named(Material.PURPLE_STAINED_GLASS_PANE, " "));
                    session.finished = false;
                }
            }
        }.runTaskLater(this, 50L);
    }

    private double rollMultiplier() {
        ConfigurationSection section = getConfig().getConfigurationSection("multipliers");
        if (section == null) return 1.0;
        double total = 0.0;
        List<Double> values = new ArrayList<Double>();
        List<Double> weights = new ArrayList<Double>();
        for (String key : section.getKeys(false)) {
            try {
                double multiplier = Double.parseDouble(key);
                double weight = section.getDouble(key);
                if (weight > 0.0) {
                    values.add(multiplier);
                    weights.add(weight);
                    total += weight;
                }
            } catch (NumberFormatException ignored) { }
        }
        if (total <= 0.0) return 1.0;
        double roll = random.nextDouble() * total;
        for (int i = 0; i < weights.size(); i++) {
            roll -= weights.get(i);
            if (roll <= 0.0) return values.get(i);
        }
        return values.get(values.size() - 1);
    }

    private Sound configuredSound() {
        String name = getConfig().getString("animation.sound", "BLOCK_NOTE_BLOCK_PLING");
        try { return Sound.valueOf(name); } catch (IllegalArgumentException ex) { return Sound.BLOCK_NOTE_BLOCK_PLING; }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder)) return;
        UUID id = event.getPlayer().getUniqueId();
        Session session = sessions.get(id);
        if (session == null || session.inventory != event.getInventory()) return;
        if (session.busy && session.originalItems != null) {
            returnItems((Player) event.getPlayer(), session.originalItems);
            session.originalItems = null;
            session.finished = true;
        } else if (!session.finished) {
            returnItems((Player) event.getPlayer(), collectInput(session.inventory));
        }
        sessions.remove(id);
        if (event.getPlayer() instanceof Player) {
            Player closingPlayer = (Player) event.getPlayer();
            closingPlayer.playSound(closingPlayer.getLocation(), Sound.BLOCK_BARREL_CLOSE, 0.7f, 1.1f);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Session session = sessions.remove(id);
        if (session == null) return;
        List<ItemStack> items = session.busy && session.originalItems != null
                ? cloneItems(session.originalItems) : (session.finished ? Collections.<ItemStack>emptyList() : collectInput(session.inventory));
        if (!items.isEmpty()) savePending(id, items);
        session.finished = true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        new BukkitRunnable() {
            @Override public void run() { restorePending(player); }
        }.runTaskLater(this, 20L);
    }

    private void restorePending(Player player) {
        if (!player.isOnline()) return;
        String path = "pending." + player.getUniqueId().toString();
        List<?> raw = getConfig().getList(path);
        if (raw == null || raw.isEmpty()) return;
        List<ItemStack> items = new ArrayList<ItemStack>();
        for (Object value : raw) if (value instanceof ItemStack) items.add(((ItemStack) value).clone());
        getConfig().set(path, null);
        saveConfig();
        returnItems(player, items);
        player.sendMessage(PREFIX + ChatColor.GREEN + "Твои предметы из незавершённой анимации возвращены.");
    }

    private void savePending(UUID id, List<ItemStack> items) {
        if (items == null || items.isEmpty()) return;
        String path = "pending." + id.toString();
        List<?> existing = getConfig().getList(path);
        List<ItemStack> combined = new ArrayList<ItemStack>();
        if (existing != null) {
            for (Object value : existing) {
                if (value instanceof ItemStack) combined.add(((ItemStack) value).clone());
            }
        }
        combined.addAll(cloneItems(items));
        getConfig().set(path, combined);
        saveConfig();
    }

    private List<ItemStack> collectInput(Inventory inventory) {
        List<ItemStack> items = new ArrayList<ItemStack>();
        for (int slot : INPUT_SLOTS) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && item.getType() != Material.AIR) items.add(item.clone());
        }
        return items;
    }

    private void clearInput(Inventory inventory) {
        for (int slot : INPUT_SLOTS) inventory.setItem(slot, null);
    }

    private List<ItemStack> cloneItems(Collection<ItemStack> source) {
        List<ItemStack> copy = new ArrayList<ItemStack>();
        if (source != null) for (ItemStack item : source) if (item != null && item.getType() != Material.AIR) copy.add(item.clone());
        return copy;
    }

    private void returnItems(Player player, Collection<ItemStack> items) {
        if (items == null) return;
        for (ItemStack item : items) {
            if (item == null || item.getType() == Material.AIR) continue;
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(item.clone());
            for (ItemStack extra : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), extra);
            }
        }
    }

    private boolean isInputSlot(int slot) {
        for (int input : INPUT_SLOTS) if (input == slot) return true;
        return false;
    }

    private ItemStack named(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && lore.length > 0) meta.setLore(Arrays.asList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private String formatMultiplier(double value) {
        if (value == Math.floor(value)) return String.valueOf((int) value);
        return String.format(Locale.US, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static final class MenuHolder implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    private static final class Session {
        private final Inventory inventory;
        private boolean busy;
        private boolean finished;
        private List<ItemStack> originalItems;
        private Session(Inventory inventory) { this.inventory = inventory; }
    }
}
