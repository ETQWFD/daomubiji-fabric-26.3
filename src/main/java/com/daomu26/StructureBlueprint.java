package com.daomu26;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * 结构生成器（背包物品）：结构导入成功后发放一个带结构 ID 的结构方块物品。
 * 右键时不再走“手动填结构方块名 + LOAD”流程，而是在准星指向的地面直接放置结构。
 *
 * <p>物品本身仍是原版结构方块，方便用户识别；只有名字里带 [结构] 标记的才会
 * 被这个回调接管。普通结构方块不受影响。</p>
 */
public final class StructureBlueprint {
    private static final String MARKER = "[结构] ";

    private StructureBlueprint() {
    }

    public static void register() {
        UseItemCallback.EVENT.register(StructureBlueprint::use);
    }

    /** 发到玩家背包；满了掉在脚下。 */
    public static void give(ServerPlayer player, Identifier id) {
        try {
            ItemStack stack = new ItemStack(Items.STRUCTURE_BLOCK);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("§b结构生成器 §7" + MARKER + id));
            if (!player.getInventory().add(stack)) {
                player.level().addFreshEntity(new ItemEntity(
                        player.level(), player.getX(), player.getY() + 0.5, player.getZ(), stack));
            }
        } catch (Throwable t) {
            player.sendSystemMessage(Component.literal("§e结构生成器发放失败：" + t.getClass().getSimpleName()));
        }
    }

    private static InteractionResult use(Player player, Level world, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp) || !(world instanceof ServerLevel level)) {
            return InteractionResult.PASS;
        }
        ItemStack stack = sp.getItemInHand(hand);
        if (!stack.is(Items.STRUCTURE_BLOCK)) {
            return InteractionResult.PASS;
        }
        var name = stack.get(DataComponents.CUSTOM_NAME);
        if (name == null) {
            return InteractionResult.PASS;
        }
        String text = name.getString();
        int marker = text.indexOf(MARKER);
        if (marker < 0) {
            return InteractionResult.PASS;
        }
        String idText = text.substring(marker + MARKER.length()).trim();
        Identifier id = Identifier.tryParse(idText);
        if (id == null) {
            sp.sendSystemMessage(Component.literal("§c结构生成器里的结构名无效：" + idText));
            return InteractionResult.SUCCESS;
        }

        StructureTemplate template = findTemplate(level, id);
        if (template == null) {
            sp.sendSystemMessage(Component.literal("§c找不到结构 " + id
                    + "；请重新在结构库导入一次，或确认 generated/daomubiji/structure 下仍有文件。"));
            return InteractionResult.SUCCESS;
        }

        BlockPos origin = origin(sp);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(false);
        boolean ok = template.placeInWorld(level, origin, origin, settings, level.getRandom(), 3);
        if (!ok) {
            BlockPos retry = origin.above();
            ok = template.placeInWorld(level, retry, retry, settings, level.getRandom(), 3);
            if (ok) origin = retry;
        }
        if (ok) {
            sp.sendSystemMessage(Component.literal("§bETC §7结构生成器已放置 §f" + id
                    + " §7于 §f" + origin.getX() + " " + origin.getY() + " " + origin.getZ()));
        } else {
            sp.sendSystemMessage(Component.literal("§c结构放置失败：准星位置被阻挡，换个平坦位置再右键。"));
        }
        return InteractionResult.SUCCESS;
    }

    private static BlockPos origin(ServerPlayer sp) {
        try {
            HitResult hit = sp.pick(48.0, 0.0f, false);
            if (hit instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                BlockPos p = bhr.getBlockPos().relative(bhr.getDirection());
                if (sp.level().getBlockState(p).canBeReplaced()) return p;
            }
        } catch (Throwable ignored) {
        }
        BlockPos p = sp.blockPosition().relative(sp.getDirection(), 4).above(1);
        for (int i = 0; i < 4; i++) {
            if (sp.level().getBlockState(p).canBeReplaced()) break;
            p = p.above();
        }
        return p;
    }

    /**
     * 先从世界结构管理器取（导入时已 save，正常重启也会从 generated 读回）；
     * 取不到再从 config/daomubiji-structure 的结构库文件兜底。
     */
    private static StructureTemplate findTemplate(ServerLevel level, Identifier id) {
        StructureTemplateManager manager = level.getServer().getStructureTemplateManager();
        try {
            var direct = manager.get(id);
            if (direct.isPresent()) return direct.get();
        } catch (Throwable ignored) {
        }
        try {
            Path dir = FabricLoader.getInstance().getConfigDir().resolve("daomubiji-structure");
            if (!Files.isDirectory(dir)) return null;
            try (var stream = Files.list(dir)) {
                for (Path p : stream.filter(Files::isRegularFile).toList()) {
                    String base = p.getFileName().toString();
                    int dot = base.lastIndexOf('.');
                    if (dot > 0) base = base.substring(0, dot);
                    String safe = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_")
                            .replaceAll("_+", "_").replaceAll("^_+|_+$", "");
                    if (!safe.equals(id.getPath()) && !id.getPath().startsWith(safe + "_")) continue;
                    CompoundTag tag;
                    try {
                        tag = NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap());
                    } catch (Throwable t) {
                        tag = NbtIo.read(p);
                    }
                    StructureTemplate template = new StructureTemplate();
                    template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
                    if (template.getSize().getX() > 0 && template.getSize().getY() > 0
                            && template.getSize().getZ() > 0) {
                        return template;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
