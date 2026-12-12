package me.deac.maceGlitchFix;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class MaceGlitchFix extends JavaPlugin implements Listener {

    public long ySubtraction;
    public long minFallDist;

    public boolean logCancels;

    public boolean cancelFall;
    public boolean groundAttack;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();

        ySubtraction = getConfig().getLong("y-subtraction");
        minFallDist = getConfig().getLong("min-fall-distance");

        cancelFall = getConfig().getBoolean("cancel-fall-dmg");
        groundAttack = getConfig().getBoolean("do-ground-attack");

        logCancels = getConfig().getBoolean("log-cancels");

        boolean devMode = getConfig().getBoolean("developer-mode");

        getLogger().info(
            "Started with config:\n - ySubtraction: %s\n - minFallDist: %s\n - cancel fall: %s\n - do ground attack: %s\n - logCancels: %s\n - dev mode: %s"
            .formatted(ySubtraction, minFallDist, cancelFall, groundAttack, logCancels, devMode)
        );
        if (!cancelFall && groundAttack) getLogger().warning("do-ground-attack enabled but requires cancel-fall-dmg, will be force enabled.");

        getServer().getPluginManager().registerEvents(this, this);

        // Creates a ghost block 2 blocks below every player placed piece of bedrock
        // I couldn't replicate the glitch the proper way, but this seems to work lol
        // Included like this for optimisation's sake
        if (devMode) getServer().getPluginManager().registerEvent(
            BlockPlaceEvent.class,
            this,
            EventPriority.NORMAL,
            (listener, event) -> {
                BlockPlaceEvent placeEvent = (BlockPlaceEvent) event;

                Block block = placeEvent.getBlock();
                if (block.getType() != Material.BEDROCK) return;
                placeEvent.setCancelled(true);
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    placeEvent.getPlayer().sendBlockChange(block.getLocation().subtract(0,1,0), Bukkit.createBlockData(Material.AIR));
                    getLogger().info("Sent change for player " + placeEvent.getPlayer().getName() + " at " + block.getLocation());
                }, 1L);
            },
            this
        );
    }

    @EventHandler
    public void playerKillEvent(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return; // Not a player
        else if (attacker.getInventory().getItemInMainHand().getType() != Material.MACE) return; // Not a mace

        Block blockBelow = attacker.getLocation().clone().subtract(0, ySubtraction,0).getBlock(); // Get block below

        float fallDist = attacker.getFallDistance();
        // If the block below isn't air AND fell from above the minimum
        // Minimum check is to allow for use of mace without falling (ie on ground or just critting)
        if (blockBelow.getType().equals(Material.AIR) || fallDist < minFallDist) return;

        //if (blockBelow.getType() != Material.AIR && fallDist > minFallDist) {}
        event.setCancelled(true); // Cancel event, mace does no damage

        if (cancelFall || groundAttack) attacker.setFallDistance(0); // Cancels fall damage
        attacker.sendBlockChange(blockBelow.getLocation(), blockBelow.getBlockData()); // Update block for player
        if (groundAttack) attacker.attack(event.getEntity()); // Does another attack AFTER setting fall damage to 0

        if (logCancels) getLogger().info( // Log the cancellation, using formatted now because it kinda looks cleaner
            "Cancelled attack by %s (uuid %s ) falling from %s / %s blocks"
            .formatted(attacker.getName(), attacker.getUniqueId(), fallDist, minFallDist)
        );
    }
}