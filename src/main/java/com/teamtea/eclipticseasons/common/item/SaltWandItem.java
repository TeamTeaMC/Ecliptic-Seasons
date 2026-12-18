package com.teamtea.eclipticseasons.common.item;

import com.teamtea.eclipticseasons.api.util.EclipticUtil;
import com.teamtea.eclipticseasons.common.core.map.NoneSnowArea;
import com.teamtea.eclipticseasons.common.core.snow.SnowyMapChecker;
import com.teamtea.eclipticseasons.common.item.attachment.ClickPos;
import com.teamtea.eclipticseasons.common.network.SimpleNetworkHandler;
import com.teamtea.eclipticseasons.common.network.message.EmptyMessage;
import com.teamtea.eclipticseasons.common.registry.AttachmentRegistry;
import com.teamtea.eclipticseasons.common.registry.DataComponentTypeRegistry;
import com.teamtea.eclipticseasons.config.ClientConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import org.jspecify.annotations.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.function.Consumer;

public class SaltWandItem extends Item {
    public SaltWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NonNull InteractionResult useOn(@NonNull UseOnContext context) {
        BlockPos clickedPos = context.getClickedPos();
        Level level = context.getLevel();
        ItemStack itemInHand = context.getItemInHand();
        Player player = context.getPlayer();
        boolean shiftKeyDown = player == null ||
                player.isShiftKeyDown();
        if (level instanceof ServerLevel serverLevel
                && level.isLoaded(clickedPos)) {
            if (itemInHand.has(DataComponentTypeRegistry.CLICK_POS)) {
                BlockPos last = itemInHand.get(DataComponentTypeRegistry.CLICK_POS).last();
                itemInHand.remove(DataComponentTypeRegistry.CLICK_POS);
                doPos(serverLevel, last, clickedPos, itemInHand, player, shiftKeyDown, false);
            } else {
                if (player != null) ((ServerPlayer) player).sendSystemMessage(
                        Component.translatable("info.eclipticseasons.item.sal_wand.select_first", clickedPos.getX(), clickedPos.getY(), clickedPos.getZ()), false
                );
                itemInHand.set(DataComponentTypeRegistry.CLICK_POS, new ClickPos(clickedPos));
            }
        }
        return super.useOn(context);
    }

    private static void doPos(ServerLevel level, BlockPos last, BlockPos clickedPos, ItemStack stack, @Nullable Player player, boolean shiftKeyDown, boolean silent) {
        Long2ObjectOpenHashMap<NoneSnowArea> map = new Long2ObjectOpenHashMap<>();
        HashSet<LevelChunk> chunkPosSet = new HashSet<>();
        int count = 0;
        for (BlockPos blockPos : BlockPos.betweenClosed(last, clickedPos)) {
            count++;
            if (EclipticUtil.canSnowyBlockInteract()) {
                SnowyMapChecker.removeSnowyStatus(level, blockPos);
                continue;
            }

            ChunkPos chunkPos = ChunkPos.containing(blockPos);
            long aLong = chunkPos.pack();
            NoneSnowArea noneSnowArea;
            if (map.containsKey(aLong)) noneSnowArea = map.get(aLong);
            else {
                int x = chunkPos.x(), z = chunkPos.z();
                LevelChunk levelChunk = level.getChunk(x, z);
                noneSnowArea = levelChunk.getData(AttachmentRegistry.NONE_SNOW_AREA);
                map.put(aLong, noneSnowArea);
                chunkPosSet.add(levelChunk);
            }
            if (!shiftKeyDown) noneSnowArea.add(blockPos);
            else noneSnowArea.remove(blockPos);
        }

        if (!EclipticUtil.canSnowyBlockInteract()) {
            HashSet<ServerPlayer> players = new HashSet<>();
            for (LevelChunk levelChunk : chunkPosSet) {
                levelChunk.markUnsaved();
                levelChunk.syncData(AttachmentRegistry.NONE_SNOW_AREA);
                players.addAll(level.getChunkSource().chunkMap.getPlayers(levelChunk.getPos(), false));
            }
            SimpleNetworkHandler.send(players, new EmptyMessage());

            // For now, we can use this to push update
            LevelChunk clickedChunk = level.getChunkAt(clickedPos);
            BlockState clickState = level.getBlockState(clickedPos);
            level.markAndNotifyBlock(clickedPos,clickedChunk,
                    clickState,
                    clickState,
                    Block.UPDATE_CLIENTS,0);
        }
        chunkPosSet.clear();
        map.clear();
        if (player != null && !silent) ((ServerPlayer) player).sendSystemMessage(
                Component.translatable("info.eclipticseasons.item.sal_wand.apply", count), false
        );
        if (player == null || !player.isCreative())
            stack.setDamageValue(stack.getDamageValue() + count);
    }


    @Override
    public void inventoryTick(ItemStack itemStack, ServerLevel level, Entity owner, @org.jspecify.annotations.Nullable EquipmentSlot slot) {
        // super.inventoryTick(itemStack, level, owner, slot);
        // if (owner instanceof ServerPlayer serverPlayer
        //         && level instanceof ServerLevel serverLevel) {
        //     doPos(serverLevel, serverPlayer.getOnPos(), serverPlayer.getOnPos().above(2), itemStack, serverPlayer, serverPlayer.isShiftKeyDown(), true);
        // }
    }

    @Override
    public void appendHoverText(ItemStack itemStack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag tooltipFlag) {
        super.appendHoverText(itemStack, context, display, builder, tooltipFlag);
        if (FMLLoader.getCurrent().getDist() != Dist.CLIENT || !ClientConfig.GUI.itemInformation.get()) return;
        builder.accept(Component.translatable("tooltip.eclipticseasons.salt_wand.0"));
        builder.accept(Component.translatable("tooltip.eclipticseasons.salt_wand.1"));
        builder.accept(Component.translatable("tooltip.eclipticseasons.salt_wand.2"));
    }
}
