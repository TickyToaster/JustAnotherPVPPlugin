package dev.japp.feature.spear;

import dev.japp.JAPP;
import dev.japp.feature.Feature;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.AttackRange;
import io.papermc.paper.datacomponent.item.KineticWeapon;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.util.Objects;

public final class SpearFeature extends Feature implements Listener {

    private static final double LUNGE_IMPULSE_PER_LEVEL = 0.458;

    private Method graceMethod;
    private boolean graceLookupDone;
    private BukkitTask itemTask;

    public SpearFeature(JAPP plugin) {
        super(plugin, "spear");
    }

    @Override
    protected boolean onEnable() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        itemTask = Bukkit.getScheduler().runTaskTimer(plugin, this::applyItemTuning, 1L, 1L);
        return true;
    }

    @Override
    protected void onDisable() {
        HandlerList.unregisterAll(this);
        if (itemTask != null) {
            itemTask.cancel();
            itemTask = null;
        }
        graceMethod = null;
        graceLookupDone = false;
    }

    private void applyItemTuning() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyItemTuning(player.getInventory().getItemInMainHand(),
                    item -> player.getInventory().setItemInMainHand(item));
            applyItemTuning(player.getInventory().getItemInOffHand(),
                    item -> player.getInventory().setItemInOffHand(item));
        }
    }

    private void applyItemTuning(ItemStack item, java.util.function.Consumer<ItemStack> updater) {
        if (!Tag.ITEMS_SPEARS.isTagged(item.getType())) {
            return;
        }

        KineticWeapon currentKinetic = item.getData(DataComponentTypes.KINETIC_WEAPON);
        if (currentKinetic == null) {
            return;
        }

        double reachMin = clamp(plugin.getConfig().getDouble("features.spear.reach.min", 2.0), 0.0, 16.0);
        double reachMax = clamp(plugin.getConfig().getDouble("features.spear.reach.max", 4.5), 0.0, 16.0);
        double reachCreativeMin = clamp(plugin.getConfig().getDouble("features.spear.reach.creative-min", 2.0), 0.0, 16.0);
        double reachCreativeMax = clamp(plugin.getConfig().getDouble("features.spear.reach.creative-max", 6.5), 0.0, 16.0);
        reachMax = Math.max(reachMin, reachMax);
        reachCreativeMax = Math.max(reachCreativeMin, reachCreativeMax);

        AttackRange desiredRange = AttackRange.attackRange()
                .minReach((float) reachMin)
                .maxReach((float) reachMax)
                .minCreativeReach((float) reachCreativeMin)
                .maxCreativeReach((float) reachCreativeMax)
                .hitboxMargin(0.125f)
                .mobFactor(0.5f)
                .build();

        int delayTicks = chargeDelayTicks(item.getType(), currentKinetic.delayTicks());
        KineticWeapon.Builder builder = KineticWeapon.kineticWeapon()
                .contactCooldownTicks(currentKinetic.contactCooldownTicks())
                .delayTicks(delayTicks)
                .forwardMovement(0.38f)
                .damageMultiplier(currentKinetic.damageMultiplier());
        if (currentKinetic.dismountConditions() != null) {
            builder.dismountConditions(currentKinetic.dismountConditions());
        }
        if (currentKinetic.knockbackConditions() != null) {
            builder.knockbackConditions(currentKinetic.knockbackConditions());
        }
        if (currentKinetic.damageConditions() != null) {
            builder.damageConditions(currentKinetic.damageConditions());
        }
        if (currentKinetic.sound() != null) {
            builder.sound(currentKinetic.sound());
        }
        if (currentKinetic.hitSound() != null) {
            builder.hitSound(currentKinetic.hitSound());
        }
        KineticWeapon desiredKinetic = builder.build();

        if (Objects.equals(item.getData(DataComponentTypes.ATTACK_RANGE), desiredRange)
                && Objects.equals(currentKinetic, desiredKinetic)) {
            return;
        }

        item.setData(DataComponentTypes.ATTACK_RANGE, desiredRange);
        item.setData(DataComponentTypes.KINETIC_WEAPON, desiredKinetic);
        updater.accept(item);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        double override = plugin.getConfig().getDouble("features.spear.momentum-override", 0.0);
        double lungeDistance = plugin.getConfig().getDouble("features.spear.lunge-distance-multiplier", 1.0);
        override = Math.max(0.0, Math.min(1.0, override));
        lungeDistance = Math.max(0.0, Math.min(5.0, lungeDistance));
        if (override <= 0.0 && Math.abs(lungeDistance - 1.0) < 1.0E-6) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!Tag.ITEMS_SPEARS.isTagged(item.getType())) {
            return;
        }

        int level = item.getEnchantmentLevel(Enchantment.LUNGE);
        if (level <= 0) {
            return;
        }
        if (player.getVehicle() != null || player.isGliding() || player.isInWater()) {
            return;
        }

        if (!isInPostImpulseGrace(player)) {
            return;
        }

        Vector velocity = event.getVelocity().clone();
        Vector look = player.getLocation().getDirection();
        Vector impulse = new Vector(look.getX(), 0.0, look.getZ()).multiply(LUNGE_IMPULSE_PER_LEVEL * level);
        Vector previousMomentum = velocity.clone().subtract(impulse);
        Vector adjusted = new Vector(
                previousMomentum.getX() * (1.0 - override),
                previousMomentum.getY(),
                previousMomentum.getZ() * (1.0 - override)
        ).add(impulse.multiply(lungeDistance));
        event.setVelocity(adjusted);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getDamageSource().getDamageType() != DamageType.SPEAR) {
            return;
        }

        double multiplier = plugin.getConfig().getDouble("features.spear.damage-multiplier", 1.0);
        multiplier = Math.max(0.0, multiplier);
        if (Math.abs(multiplier - 1.0) < 1.0E-9) {
            return;
        }
        event.setDamage(event.getDamage() * multiplier);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private int chargeDelayTicks(Material material, int fallback) {
        String tier = switch (material) {
            case NETHERITE_SPEAR -> "netherite";
            case DIAMOND_SPEAR -> "diamond";
            case IRON_SPEAR -> "iron";
            case COPPER_SPEAR -> "copper";
            case STONE_SPEAR -> "stone";
            case GOLDEN_SPEAR -> "golden";
            case WOODEN_SPEAR -> "wooden";
            default -> null;
        };
        if (tier == null) {
            return fallback;
        }
        int value = plugin.getConfig().getInt("features.spear.charge-delay-ticks." + tier, fallback);
        return Math.max(0, Math.min(200, value));
    }

    private boolean isInPostImpulseGrace(Player player) {
        if (!graceLookupDone) {
            graceLookupDone = true;
            try {
                ClassLoader loader = Bukkit.getServer().getClass().getClassLoader();
                Class<?> playerClass = Class.forName("net.minecraft.world.entity.player.Player", true, loader);
                graceMethod = playerClass.getMethod("isInPostImpulseGraceTime");
            } catch (ReflectiveOperationException ignored) {
                graceMethod = null;
            }
        }
        if (graceMethod == null) {
            return true;
        }

        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            return (boolean) graceMethod.invoke(handle);
        } catch (ReflectiveOperationException exception) {
            return true;
        }
    }
}
