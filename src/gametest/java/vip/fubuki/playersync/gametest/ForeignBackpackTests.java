package vip.fubuki.playersync.gametest;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackStorage;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModBlocks;
import vip.fubuki.playersync.PlayerSync;
import vip.fubuki.playersync.sync.addons.ModsSupport;

import java.util.Map;
import java.util.UUID;

/** A Sophisticated backpack registered by another mod, as Botania does. */
@Mod("playersync_tests")
@GameTestHolder(PlayerSync.MODID)
@PrefixGameTestTemplate(false)
public class ForeignBackpackTests {

    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, "playersync_tests");
    private static final DeferredHolder<Item, BackpackItem> BACKPACK =
            ITEMS.register("backpack", () -> new BackpackItem(() -> 27, () -> 1, ModBlocks.BACKPACK));

    public ForeignBackpackTests(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    /** The contents are saved, then come back on a server that has none of its own. */
    @GameTest(template = "empty")
    public static void foreignBackpackKeepsItsContents(GameTestHelper helper) {
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "foreign-backpack"));
        ItemStack backpack = new ItemStack(BACKPACK.get());
        BackpackWrapper.fromStack(backpack).getInventoryHandler().setStackInSlot(0, new ItemStack(Items.DIAMOND, 7));
        player.getInventory().setItem(9, backpack);
        UUID contents = BackpackWrapper.fromStack(backpack).getContentsUuid().orElseThrow();

        Map<UUID, CompoundTag> saved = ModsSupport.snapshotBackpackData(player);
        helper.assertTrue(saved.containsKey(contents), "the contents of the backpack are not saved");

        BackpackStorage.get().removeBackpackContents(contents);
        ModsSupport.setStoragePrefetchCache(saved, ModsSupport.collectBackpackUuids(player, true));
        try {
            ModsSupport.doBackPackRestore(player);
        } finally {
            ModsSupport.clearStoragePrefetchCache();
        }
        String restored = BackpackStorage.get().getOrCreateBackpackContents(contents).toString();
        helper.assertTrue(restored.contains("minecraft:diamond"), "the contents did not come back: " + restored);
        helper.succeed();
    }
}
