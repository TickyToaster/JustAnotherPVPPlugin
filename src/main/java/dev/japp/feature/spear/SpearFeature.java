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
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SpearFeature extends Feature implements Listener {

    private static final double LUNGE_IMPULSE_PER_LEVEL = 0.458;
    private static final int LUNGE_COOLDOWN_TICKS = 10;

    private final Map<UUID, Integer> lastLungeTicks = new ConcurrentHashMap<>();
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
        lastLungeTicks.clear();
        graceMethod = null;
        graceLookupDone = false;
    }

    private void applyItemTuning() {
        double reach = plugin.getConfig().getDouble("features.spear.reach-multiplier", 1.0);
        double lungeDistance = plugin.getConfig().getDouble("features.spear.lunge-distance-multiplier", 1.0);
        reach = Math.max(0.1, Math.min(5.0, reach));
        lungeDistance = Math.max(0.0, Math.min(5.0, lungeDistance));

        for (Player player : Bukkit.getOnlinePlayers()) {
            applyItemTuning(player.getInventory().getItemInMainHand(), reach, lungeDistance,
                    item -> player.getInventory().setItemInMainHand(item));
            applyItemTuning(player.getInventory().getItemInOffHand(), reach, lungeDistance,
                    item -> player.getInventory().setItemInOffHand(item));
        }
    }

    private void applyItemTuning(ItemStack item, double reach, double lungeDistance, java.util.function.Consumer<ItemStack> updater) {
        if (!Tag.ITEMS_SPEARS.isTagged(item.getType())) {
            return;
        }

        KineticWeapon currentKinetic = item.getData(DataComponentTypes.KINETIC_WEAPON);
        if (currentKinetic == null) {
            return;
        }

        AttackRange desiredRange = AttackRange.attackRange()
                .minReach((float) (2.0 * reach))
                .maxReach((float) (4.5 * reach))
                .minCreativeReach((float) (2.0 * reach))
                .maxCreativeReach((float) (6.5 * reach))
                .hitboxMargin(0.125f)
                .mobFactor(0.5f)
                .build();

        int delayTicks = chargeDelayTicks(item.getType(), currentKinetic.delayTicks());
        KineticWeapon.Builder builder = KineticWeapon.kineticWeapon()
                .contactCooldownTicks(currentKinetic.contactCooldownTicks())
                .delayTicks(delayTicks)
                .forwardMovement((float) (0.38 * lungeDistance))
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

    @EventHandler(ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        double override = plugin.getConfig().getDouble("features.spear.momentum-override", 0.0);
        if (override <= 0.0) {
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

        UUID uuid = player.getUniqueId();
        int now = player.getTicksLived();
        Integer last = lastLungeTicks.get(uuid);
        if (last != null && now >= last && now - last < LUNGE_COOLDOWN_TICKS) {
            return;
        }
        lastLungeTicks.put(uuid, now);

        Vector look = player.getLocation().getDirection();
        Vector impulse = new Vector(look.getX(), 0.0, look.getZ()).multiply(LUNGE_IMPULSE_PER_LEVEL * level);
        Vector velocity = event.getVelocity().clone();
        Vector previousMomentum = velocity.clone().subtract(impulse);
        double factor = Math.min(1.0, override);
        Vector horizontalMomentum = new Vector(previousMomentum.getX() * factor, 0.0, previousMomentum.getZ() * factor);
        event.setVelocity(velocity.subtract(horizontalMomentum));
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

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastLungeTicks.remove(event.getPlayer().getUniqueId());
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
