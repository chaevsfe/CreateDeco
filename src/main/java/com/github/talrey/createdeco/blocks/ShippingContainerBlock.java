package com.github.talrey.createdeco.blocks;

import com.github.talrey.createdeco.BlockRegistry;
import com.zurrtum.create.api.connectivity.ConnectivityHandler;
import com.zurrtum.create.api.packager.InventoryIdentifier;
import com.zurrtum.create.content.logistics.vault.ItemVaultBlock;
import com.zurrtum.create.content.logistics.vault.ItemVaultBlockEntity;
import com.zurrtum.create.foundation.item.ItemHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

public class ShippingContainerBlock extends ItemVaultBlock {
  public final DyeColor COLOR;

  public ShippingContainerBlock (Properties properties, DyeColor color) {
    super(properties);
    registerDefaultState(defaultBlockState().setValue(LARGE, false));
    COLOR = color;
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> pBuilder) {
    super.createBlockStateDefinition(pBuilder);
  }

  @Override
  public BlockState getStateForPlacement (BlockPlaceContext ctx) {
    BlockState state = super.getStateForPlacement(ctx);
    if (ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) return state;
    Direction.Axis axis = getVaultBlockAxis(ctx.getLevel().getBlockState(ctx.getClickedPos().relative(ctx.getClickedFace().getOpposite())));
    return axis == null ? state : state.setValue(HORIZONTAL_AXIS, axis);
  }

  public static DyeColor getColor (BlockState state) {
    if (state.getBlock() instanceof ShippingContainerBlock scb) {
      return scb.COLOR;
    }
    return DyeColor.BLUE;
  }

  public boolean isSameType (BlockState other) {
    return (other.getBlock() instanceof ShippingContainerBlock container)
      && (container.COLOR == this.COLOR);
  }

  public static boolean isVault (BlockState state) {
    return (state.getBlock() instanceof ShippingContainerBlock);
  }

  public static boolean isLarge(BlockState state) {
    if (!isVault(state))
      return false;
    return state.getValue(LARGE);
  }

  @Nullable
  public static Direction.Axis getVaultBlockAxis (BlockState state) {
    if (!isVault(state))
      return null;
    return state.getValue(HORIZONTAL_AXIS);
  }

  public static final SoundType SILENCED_METAL =
    new SoundType(0.1F, 1.5F,
      SoundEvents.NETHERITE_BLOCK_BREAK, SoundEvents.NETHERITE_BLOCK_STEP,
      SoundEvents.NETHERITE_BLOCK_PLACE, SoundEvents.NETHERITE_BLOCK_HIT,
      SoundEvents.NETHERITE_BLOCK_FALL
    );

  @Override
  public BlockEntityType<? extends ItemVaultBlockEntity> getBlockEntityType() {
    return BlockRegistry.CONTAINER_ENTITIES.get(COLOR).get();
  }

  public static class Entity extends ItemVaultBlockEntity {
    private Entity current = this;

    public Entity (BlockPos pos, BlockState state) {
      super(pos, state);
      inventory = new PartHandler();
    }

    private Entity current () {
      if (current.isRemoved() && ConnectivityHandler.partAt(getType(), level, worldPosition) instanceof Entity entity)
        current = entity;
      return current;
    }

    @Override
    public InventoryIdentifier getInvId() {
      initCapability();
      return this.invId;
    }

    @Override
    public Entity getControllerBE () {
      if (isController())
        return this;
      BlockEntity blockEntity = level.getBlockEntity(controller);
      if (blockEntity instanceof Entity entity)
        return entity;
      return null;
    }

    @Override
    protected void updateConnectivity() {
      updateConnectivity = false;
      if (level.isClientSide())
        return;
      if (!isController())
        return;
      ConnectivityHandler.formMulti(this);
    }

    @Override
    public void notifyMultiUpdated() {
      BlockState state = this.getBlockState();
      if (isVault(state)) {
        level.setBlock(getBlockPos(), state.setValue(ItemVaultBlock.LARGE, radius > 2), 6);
      }
      super.notifyMultiUpdated();
      if (!level.isClientSide()) ItemHelper.invalidateInventoryCache(worldPosition);
    }

    @Override
    public void removeController (boolean keepContents) {
      BlockState state = getBlockState();
      if (ShippingContainerBlock.isVault(state)) {
        state = state.setValue(ItemVaultBlock.LARGE, false);
        getLevel().setBlock(worldPosition, state, 22);
      }
      super.removeController(keepContents);
      if (!level.isClientSide()) ItemHelper.invalidateInventoryCache(worldPosition);
    }

    @Override
    public void initCapability() {
      if (!isController()) {
        Entity controllerBE = getControllerBE();
        if (controllerBE == null)
          return;
        if (controllerBE.itemCapability == null || controllerBE.itemCapability.get() == null)
          controllerBE.initCapability();
        itemCapability = () -> controllerBE.isRemoved() || controllerBE.itemCapability == null ? null : controllerBE.itemCapability.get();
        invId = controllerBE.invId;
        return;
      }

      boolean alongZ = ShippingContainerBlock.getVaultBlockAxis(getBlockState()) == Direction.Axis.Z;
      ItemVaultHandler[] invs = new ItemVaultHandler[length * radius * radius];
      for (int yOffset = 0; yOffset < length && invs != null; yOffset++) {
        for (int xOffset = 0; xOffset < radius && invs != null; xOffset++) {
          for (int zOffset = 0; zOffset < radius; zOffset++) {
            BlockPos vaultPos = alongZ ? worldPosition.offset(xOffset, zOffset, yOffset)
                    : worldPosition.offset(yOffset, xOffset, zOffset);
            BlockEntity partAt = ConnectivityHandler.partAt(getType(), getLevel(), vaultPos);
            if (!(partAt instanceof Entity vaultAt)) {
              invs = null;
              break;
            }
            invs[yOffset * radius * radius + xOffset * radius + zOffset] = vaultAt.inventory;
            if (!level.isClientSide()) ItemHelper.invalidateInventoryCache(vaultPos);
          }
        }
      }

      if (invs == null) {
        itemCapability = null;
      } else {
        RowHandler handler = new RowHandler(invs);
        itemCapability = () -> handler;
      }

      BlockPos farCorner = alongZ
              ? worldPosition.offset(radius, radius, length)
              : worldPosition.offset(length, radius, radius);
      BoundingBox bounds = BoundingBox.fromCorners(this.worldPosition, farCorner);
      this.invId = new InventoryIdentifier.Bounds(bounds);
    }

    private class RowHandler extends ConnectedItemVaultHandler {
      private final ItemVaultHandler[] parts;

      private RowHandler (ItemVaultHandler[] parts) {
        super(parts);
        this.parts = parts;
      }

      @Override
      public boolean canPlaceItem (int slot, ItemStack stack) {
        int capacity = getContainerSize() / parts.length;
        int part = slot / capacity;
        return part < parts.length && parts[part].canPlaceItem(slot % capacity, stack);
      }
    }

    private class PartHandler extends ItemVaultHandler {
      @Override
      public boolean canPlaceItem (int slot, ItemStack stack) {
        return !current().isRemoved() && super.canPlaceItem(slot, stack);
      }

      @Override
      public ItemStack getItem (int slot) {
        Entity part = current();
        if (part.isRemoved()) return ItemStack.EMPTY;
        return part == Entity.this ? super.getItem(slot) : part.inventory.getItem(slot);
      }

      @Override
      public void setItem (int slot, ItemStack stack) {
        Entity part = current();
        if (part.isRemoved()) return;
        if (part == Entity.this) super.setItem(slot, stack);
        else part.inventory.setItem(slot, stack);
      }
    }
  }
}
