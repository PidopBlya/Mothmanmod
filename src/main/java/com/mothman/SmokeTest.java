package com.mothman;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;
import java.util.UUID;

/** Только для ветки smoke-test: проверка на сервере без игрока. */
@GameTestHolder(MothmanMod.ID)
@PrefixGameTestTemplate(false)
public class SmokeTest {
    @GameTest(template = "empty_test", timeoutTicks = 100)
    public static void structures(GameTestHelper h) {
        var level = h.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (String n : new String[]{"house", "chapel", "tower", "nest", "bunker"}) {
            ResourceLocation id = new ResourceLocation(MothmanMod.ID, n);
            h.assertTrue(registry.containsKey(id), "no structure " + n);
            var template = level.getStructureManager().get(id);
            h.assertTrue(template.isPresent() && template.get().getSize().getX() > 3, "no template " + n);
        }
        h.succeed();
    }

    @GameTest(template = "empty_test", timeoutTicks = 500)
    public static void mobs(GameTestHelper h) {
        var level = h.getLevel();
        Player player = new Player(level, BlockPos.ZERO, 0F, new GameProfile(UUID.randomUUID(), "tester")) {
            @Override
            public boolean isSpectator() { return false; }
            @Override
            public boolean isCreative() { return false; }
        };
        Vec3 p = h.absoluteVec(new Vec3(12, 1, 18));
        player.setPos(p.x, p.y, p.z);
        h.spawn(EntityType.COW, new BlockPos(6, 1, 6));
        int i = 0;
        for (RegistryObject<? extends EntityType<? extends BaseMothman>> type : MothmanMod.MOBS) {
            BaseMothman m = h.spawn(type.get(), new BlockPos(3 + (i % 5) * 4, 1, 3 + (i / 5) * 4));
            h.assertTrue(m.getType() == type.get(), "bad type");
            m.haunt(player);
            i++;
        }
        h.runAfterDelay(400, h::succeed);
    }

    /** Домик 7x7 с дверью и окном в северной стене. */
    private static void house(GameTestHelper h) {
        for (int x = 8; x <= 14; x++)
            for (int z = 8; z <= 14; z++) {
                boolean wall = x == 8 || x == 14 || z == 8 || z == 14;
                for (int y = 1; y <= 3; y++) if (wall) h.setBlock(new BlockPos(x, y, z), Blocks.OAK_PLANKS);
                h.setBlock(new BlockPos(x, 4, z), Blocks.OAK_PLANKS);
            }
        h.setBlock(new BlockPos(10, 2, 8), Blocks.GLASS_PANE);
        h.setBlock(new BlockPos(12, 1, 8), Blocks.OAK_DOOR.defaultBlockState());
        h.setBlock(new BlockPos(12, 2, 8), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    @GameTest(template = "empty_test", timeoutTicks = 100, batch = "house")
    public static void breaksIn(GameTestHelper h) {
        house(h);
        var level = h.getLevel();
        h.assertTrue(Home.looksLikeHouse(level, h.absolutePos(new BlockPos(11, 1, 11))), "house not recognised");
        h.assertTrue(!Home.looksLikeHouse(level, h.absolutePos(new BlockPos(2, 6, 22))), "open field is a house");
        Player player = new Player(level, BlockPos.ZERO, 0F, new GameProfile(UUID.randomUUID(), "owner")) {
            @Override
            public boolean isSpectator() { return false; }
            @Override
            public boolean isCreative() { return false; }
        };
        Vec3 p = h.absoluteVec(new Vec3(11.5, 1, 12.5));
        player.setPos(p.x, p.y, p.z);
        Home.remember(player, h.absolutePos(new BlockPos(11, 1, 11)));
        Direction north = h.getTestRotation().rotate(Direction.NORTH);
        KnockerMothman knocker = h.spawn(MothmanMod.KNOCKER.get(), new BlockPos(12, 1, 6));
        knocker.anchor(h.absolutePos(new BlockPos(12, 1, 8)), north);
        h.assertTrue(knocker.enter(player), "did not enter by the door");
        ScratcherMothman scratcher = h.spawn(MothmanMod.SCRATCHER.get(), new BlockPos(10, 1, 6));
        scratcher.anchor(h.absolutePos(new BlockPos(10, 2, 8)), north);
        level.destroyBlock(h.absolutePos(new BlockPos(10, 2, 8)), false);
        h.assertTrue(scratcher.enter(player), "did not enter by the window");
        h.runAfterDelay(40, h::succeed);
    }
}
