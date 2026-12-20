package vip.fubuki.playersync.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import vip.fubuki.playersync.PlayerSync;
import vip.fubuki.playersync.sync.addons.ModsSupport;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Logins replayed on detached players: the .dat goes through the real Curios load, then the
 * stored inventory and curios are restored the way the join does it.
 */
@GameTestHolder(PlayerSync.MODID)
@PrefixGameTestTemplate(false)
public class CuriosRestoreTests {

    /** What a logout leaves behind: the local file and the database row. */
    private record Saved(CompoundTag dat, List<ItemStack> inventory, String curios) {}

    /**
     * A curio worn in a slot whose tag no longer accepts it (belt here: the totem is not in
     * {@code curios:belt}) must end up once in the inventory, however many logins follow.
     */
    @GameTest(template = "empty")
    public static void curioRefusedBySlotEndsInInventoryOnce(GameTestHelper helper) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "curios-restore");
        ServerPlayer wearer = newPlayer(helper, profile);
        ICuriosItemHandler curios = curios(wearer);
        // setStackInSlot skips the slot test, as when the item was put on before the tag change
        slot(curios, "belt").setStackInSlot(0, new ItemStack(Items.TOTEM_OF_UNDYING));
        slot(curios, "charm").setStackInSlot(0, new ItemStack(Items.SHIELD));

        Saved saved = logout(wearer);
        ServerPlayer player = null;
        for (int login = 0; login < 2; login++) {
            player = login(helper, profile, saved);
            saved = logout(player);
        }

        ICuriosItemHandler restored = curios(player);
        helper.assertTrue(slot(restored, "belt").getStackInSlot(0).isEmpty(), "the refused curio is back in the belt");
        helper.assertTrue(slot(restored, "charm").getStackInSlot(0).is(Items.SHIELD), "the accepted curio left its slot");
        int totems = countInInventory(player, Items.TOTEM_OF_UNDYING);
        helper.assertTrue(totems == 1, "expected 1 totem in the inventory, found " + totems);
        helper.succeed();
    }

    private static ServerPlayer login(GameTestHelper helper, GameProfile profile, Saved saved) {
        ServerPlayer player = newPlayer(helper, profile);
        player.load(saved.dat());
        // The join empties the inventory and restores the stored one before the curios
        player.getInventory().clearContent();
        for (int i = 0; i < saved.inventory().size(); i++) {
            player.getInventory().setItem(i, saved.inventory().get(i).copy());
        }
        ModsSupport.applyCuriosFromData(player, saved.curios());
        // What Curios runs at the end of the player's next tick
        curios(player).handleInvalidStacks();
        return player;
    }

    private static Saved logout(ServerPlayer player) {
        List<ItemStack> inventory = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            inventory.add(player.getInventory().getItem(i).copy());
        }
        return new Saved(player.saveWithoutId(new CompoundTag()), inventory, ModsSupport.snapshotCuriosData(player));
    }

    /** A player outside the player list, so no login event runs, but with a connection to send to. */
    private static ServerPlayer newPlayer(GameTestHelper helper, GameProfile profile) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        player.connection = new ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player, cookie);
        return player;
    }

    private static ICuriosItemHandler curios(ServerPlayer player) {
        return CuriosApi.getCuriosInventory(player).orElseThrow();
    }

    private static IDynamicStackHandler slot(ICuriosItemHandler curios, String type) {
        return curios.getStacksHandler(type).orElseThrow(() -> new IllegalStateException("no " + type + " slot")).getStacks();
    }

    private static int countInInventory(ServerPlayer player, Item item) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }
}
