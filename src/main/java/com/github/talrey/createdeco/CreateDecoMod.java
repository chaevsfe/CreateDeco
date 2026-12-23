package com.github.talrey.createdeco;

import com.github.talrey.createdeco.blocks.CageLampBlock;
import com.github.talrey.createdeco.blocks.CoinStackBlock;
import com.github.talrey.createdeco.registrate.CreateRegistrate;
import com.zurrtum.create.api.contraption.BlockMovementChecks;
import com.zurrtum.create.api.contraption.BlockMovementChecks.CheckResult;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CreateDecoMod implements ModInitializer {
  public static final String MOD_ID = "createdeco";
  public static final String NAME = "Create Deco";
  public static final Logger LOGGER = LoggerFactory.getLogger(NAME);

  public static final CreateRegistrate REGISTRATE = CreateRegistrate.create(MOD_ID);

  public static void init() {
    ItemRegistry.init();
    BlockRegistry.init();
  }

  @Override
  public void onInitialize() {
    CreateDecoPlugin.verifyEarlyRegistrationComplete();
    REGISTRATE.runAfterRegister();
    CreativeTabs.register();
    registerMovementChecks();
    LOGGER.info("Registered {} blocks, {} items and {} block entity types",
      REGISTRATE.registered(Registries.BLOCK).size(),
      REGISTRATE.registered(Registries.ITEM).size(),
      REGISTRATE.registered(Registries.BLOCK_ENTITY_TYPE).size());
    if (Boolean.getBoolean("createdeco.dumpRegistry")) {
      for (Identifier id : REGISTRATE.registered(Registries.BLOCK))
        LOGGER.info("createdeco-block {}", id);
      for (Identifier id : REGISTRATE.registered(Registries.ITEM))
        LOGGER.info("createdeco-item {}", id);
    }
  }

  private static void registerMovementChecks() {
    BlockMovementChecks.registerBrittleCheck(state ->
      state.getBlock() instanceof CageLampBlock || state.getBlock() instanceof CoinStackBlock ? CheckResult.SUCCESS : CheckResult.PASS);
    BlockMovementChecks.registerAttachedCheck((state, level, pos, direction) -> {
      if (state.getBlock() instanceof CageLampBlock)
        return CheckResult.of(direction == state.getValue(BlockStateProperties.FACING).getOpposite());
      if (state.getBlock() instanceof CoinStackBlock)
        return CheckResult.of(direction == Direction.DOWN);
      return CheckResult.PASS;
    });
  }

  public static Identifier id(String path) {
    return Identifier.fromNamespaceAndPath(MOD_ID, path);
  }
}
