package com.mothman;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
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
}
