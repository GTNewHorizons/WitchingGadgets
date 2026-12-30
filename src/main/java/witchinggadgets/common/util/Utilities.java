package witchinggadgets.common.util;

import static gregtech.api.enums.GTValues.W;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.potion.Potion;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import org.apache.logging.log4j.Level;

import baubles.api.BaublesApi;
import baubles.api.expanded.BaubleExpandedSlots;
import cpw.mods.fml.common.Loader;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.nodes.INode;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ScanResult;
import thaumcraft.common.config.ConfigItems;
import thaumcraft.common.items.ItemManaBean;
import thaumcraft.common.items.baubles.ItemAmuletVis;
import thaumcraft.common.items.wands.ItemWandCasting;
import thaumcraft.common.tiles.TileNode;
import witchinggadgets.WitchingGadgets;
import witchinggadgets.common.items.baubles.ItemCloak;
import witchinggadgets.mixins.early.minecraft.EntityLivingAccessor;

public class Utilities {

    /** ========================== THAUMIC UTILITY METHODS ========================== */

    /**
     * Tries to access the ItemWandCasting Class from Thaumcraft in order to perform the vis reduction on a wand
     * 
     * @param is      The ItemStack representing the wand the player is holding
     * @param player  The respective player
     * @param aspects The list of!PRIMAL! aspects to consume
     * @param doit    if this is false it will not subtract the vis but merely check if it's possible
     * @return
     */
    public static boolean consumeVisFromWand(ItemStack is, EntityPlayer player, AspectList aspects, boolean doit) {
        return ((ItemWandCasting) is.getItem()).consumeAllVisCrafting(is, player, aspects, doit);
    }

    /**
     * A method taken from Thaumcraft's ScanManager, since Azanor made it private .~.
     * 
     * @param world
     * @param node
     * @return
     */
    public static AspectList generateNodeAspects(World world, String node) {
        AspectList tags = new AspectList();

        ArrayList<Integer> loc = TileNode.locations.get(node);
        if ((loc != null) && (loc.size() > 0)) {
            int dim = loc.get(0);
            int x = loc.get(1);
            int y = loc.get(2);
            int z = loc.get(3);
            if (dim == world.provider.dimensionId) {
                TileEntity tnb = world.getTileEntity(x, y, z);
                if ((tnb != null) && ((tnb instanceof INode))) {
                    AspectList ta = ((INode) tnb).getAspects();
                    for (Aspect a : ta.getAspectsSorted()) {
                        tags.merge(a, Math.max(4, ta.getAmount(a) / 10));
                    }
                    switch (((INode) tnb).getNodeType().ordinal()) {
                        case 1:
                            tags.merge(Aspect.ENTROPY, 4);
                            break;
                        case 2:
                            tags.merge(Aspect.HUNGER, 4);
                            break;
                        case 3:
                            tags.merge(Aspect.TAINT, 4);
                            break;
                        case 4:
                            tags.merge(Aspect.HEAL, 2);
                            tags.add(Aspect.ORDER, 2);
                            break;
                        case 5:
                            tags.merge(Aspect.DEATH, 2);
                            tags.add(Aspect.DARKNESS, 2);
                    }
                }
            }
        }
        return tags.size() > 0 ? tags : null;
    }

    /**
     * Writes the given ScanResult to a new NBTTag Compound
     */
    public static NBTTagCompound writeScanResultToNBT(ScanResult scan) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setByte("type", scan.type);
        tag.setInteger("blockId", scan.id);
        tag.setInteger("blockMeta", scan.meta);
        if (scan.entity != null) {
            NBTTagCompound entityTag = new NBTTagCompound();
            scan.entity.writeToNBT(entityTag);
            tag.setTag("entity", entityTag);
            String entityId = EntityList.getEntityString(scan.entity);
            // Some mods drop items as their own unregistered EntityItem subclass; only the stack matters for scans
            if (entityId == null && scan.entity instanceof EntityItem) entityId = "Item";
            if (entityId != null) tag.setString("entityId", entityId);
        }
        tag.setString("phenomena", scan.phenomena);
        return tag;
    }

    /**
     * Returns a ScanResult from a given NBTTagCompound, or null if it is an entity scan without a readable entity.
     */
    public static ScanResult readScanResultFromNBT(NBTTagCompound tag, World world) {
        byte type = tag.getByte("type");
        int blockId = tag.getInteger("blockId");
        int blockMeta = tag.getInteger("blockMeta");
        Entity entity = null;
        if (tag.hasKey("entity")) {
            try {
                // Older photos store the class name instead of the entity ID
                Class<? extends Entity> clazz = tag.hasKey("entityId")
                        ? EntityList.stringToClassMapping.get(tag.getString("entityId"))
                        : getRegisteredEntityClass(tag.getString("entityClass"));
                // Older photos may name an unregistered EntityItem subclass
                if (clazz == null && tag.getCompoundTag("entity").hasKey("Lifespan")) clazz = EntityItem.class;
                if (clazz != null) {
                    entity = clazz.getConstructor(World.class).newInstance(world);
                    entity.readFromNBT(tag.getCompoundTag("entity"));
                    // Item entities without a readable stack are dead after loading and would show up as stone
                    if (entity instanceof EntityItem && entity.isDead) entity = null;
                }
            } catch (Exception | LinkageError e) {
                e.printStackTrace();
                entity = null;
            }
        }
        if (type == 2 && entity == null) return null;
        String phenomena = tag.getString("phenomena");
        return new ScanResult(type, blockId, blockMeta, entity, phenomena);
    }

    private static Class<? extends Entity> getRegisteredEntityClass(String className) {
        for (Class<? extends Entity> clazz : EntityList.classToStringMapping.keySet()) {
            if (clazz.getName().equals(className)) return clazz;
        }
        return null;
    }

    /**
     * Finds the closest loaded(!) node to the given ChunkCoordinates and returns its tag.
     */
    public static String findCloseNode(World world, ChunkCoordinates cc) {
        Map.Entry<String, ArrayList<Integer>> closest = null;

        for (Map.Entry<String, ArrayList<Integer>> e : TileNode.locations.entrySet()) if (e.getValue().get(0)
                == world.provider.dimensionId)
            if (closest == null || cc.getDistanceSquared(e.getValue().get(1), e.getValue().get(2), e.getValue().get(3))
                    < cc.getDistanceSquared(
                            closest.getValue().get(1),
                            closest.getValue().get(2),
                            closest.getValue().get(3)))
                closest = e;

        if (closest != null) return closest.getKey();
        return null;
    }

    /**
     * Checks if a research of the given key exists within the given category
     */
    public static boolean researchExists(String category, String key) {
        return ResearchCategories.researchCategories.get(category).research.containsKey(key);
    }

    /**
     * Removes Vis from items in the Inventory, ignoring discounts.
     */
    public static boolean consumeVisFromInventoryWithoutDiscount(EntityPlayer player, AspectList cost) {
        IInventory baubles = BaublesApi.getBaubles(player);
        for (int b = 0; b < 4; b++) {
            if (baubles.getStackInSlot(b) != null && baubles.getStackInSlot(b).getItem() instanceof ItemAmuletVis) {
                boolean comnsumed = ((ItemAmuletVis) baubles.getStackInSlot(b).getItem())
                        .consumeAllVis(baubles.getStackInSlot(b), player, cost, true, true);
                if (comnsumed) return true;
            }
        }
        for (int i = player.inventory.mainInventory.length - 1; i >= 0; i--) {
            ItemStack item = player.inventory.mainInventory[i];
            if (item != null && item.getItem() instanceof ItemWandCasting) {
                boolean comnsumed = ((ItemWandCasting) item.getItem()).consumeAllVisCrafting(item, player, cost, true);
                if (comnsumed) return true;
            }
        }
        return false;
    }

    /** ========================== COMMON UTILITY METHODS ========================== */
    public static boolean isBlockPlaceable(World world, int x, int y, int z) {
        boolean flag = false;
        Block b = world.getBlock(x, y, z);
        if (world.isAirBlock(x, y, z)) {
            flag = true;
        } else if (b.equals(Blocks.snow) || b.equals(Blocks.vine)
                || b.equals(Blocks.tallgrass)
                || b.equals(Blocks.deadbush)
                || (b.isReplaceable(world, x, y, z))) {
                    flag = true;
                }
        return flag;
    }

    public static boolean compareToOreName(ItemStack item, String oreName) {
        for (int oid : OreDictionary.getOreIDs(item))
            if (OreDictionary.getOreName(oid).equalsIgnoreCase(oreName)) return true;
        return false;
    }

    public static boolean stacksMatchWithOreDic(ItemStack stack0, ItemStack stack1) {
        for (int oid0 : OreDictionary.getOreIDs(stack0))
            for (int oid1 : OreDictionary.getOreIDs(stack1)) if (oid0 == oid1) return true;
        return false;
    }

    public static String getItemStackString(ItemStack stack) {
        StringBuilder result = new StringBuilder();
        result.append(Item.itemRegistry.getNameForObject(stack.getItem()));
        if (stack.getItemDamage() == OreDictionary.WILDCARD_VALUE) result.append(":*");
        else if (stack.getItemDamage() > 0) result.append(':').append(stack.getItemDamage());
        return result.toString();
    }

    static String[] dyes = new String[] { "dyeBlack", "dyeRed", "dyeGreen", "dyeBrown", "dyeBlue", "dyePurple",
            "dyeCyan", "dyeLightGray", "dyeGray", "dyePink", "dyeLime", "dyeYellow", "dyeLightBlue", "dyeMagenta",
            "dyeOrange", "dyeWhite" };

    public static boolean isDye(ItemStack item) {
        if (compareToOreName(item, "dye")) return true;
        for (String d : dyes) if (Utilities.compareToOreName(item, d)) return true;
        return false;
    }

    public static int getDamageForDye(ItemStack item) {
        for (int d = 0; d < dyes.length; d++) if (Utilities.compareToOreName(item, dyes[d])) return d;
        return -1;
    }

    public static boolean isOre(ItemStack item) {
        for (int oid : OreDictionary.getOreIDs(item)) if (OreDictionary.getOreName(oid).startsWith("ore")) return true;
        return false;
    }

    public static boolean isOre(World world, int x, int y, int z) {
        return isOre(new ItemStack(world.getBlock(x, y, z), 1, world.getBlockMetadata(x, y, z)));
    }

    public static String getTitleCase(String s) {
        return s.substring(0, 1).toUpperCase() + s.substring(1).toLowerCase();
    }

    public static void extendPotionArray(int extendBy) {
        WitchingGadgets.logger.log(Level.INFO, "Attempting to extend PotionArray by " + extendBy);
        Potion[] potions = new Potion[Potion.potionTypes.length + extendBy];
        for (int i = 0; i < Potion.potionTypes.length; i++) potions[i] = Potion.potionTypes[i];
        try {
            Field field = null;
            Field[] fields = Potion.class.getDeclaredFields();
            for (Field f : fields) if (f.getType().toString().equals("class [Lnet.minecraft.potion.Potion;")) {
                field = f;
                break;
            }

            field.setAccessible(true);

            Field modifiersField = Field.class.getDeclaredField("modifiers");
            modifiersField.setAccessible(true);
            modifiersField.setInt(field, field.getModifiers() & 0xFFFFFFEF);

            field.set(null, potions);

            WitchingGadgets.logger.log(Level.INFO, "Variable " + Potion.potionTypes.length);
            WitchingGadgets.logger
                    .log(Level.INFO, "Reflection " + ((Potion[]) Potion.class.getFields()[0].get(null)).length);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static int getNextPotionId(int start) {
        if ((Potion.potionTypes != null) && (start > 0)
                && (start < Potion.potionTypes.length)
                && (Potion.potionTypes[start] == null))
            return start;

        start++;
        if (start < 256) start = getNextPotionId(start);
        else start = -1;
        return start;
    }

    public static int getNextEnchantmentId(int start) {
        if ((Enchantment.enchantmentsList != null) && (start > 0)
                && (start < Enchantment.enchantmentsList.length)
                && (Enchantment.enchantmentsList[start] == null))
            return start;

        start++;
        if (start < 256) start = getNextEnchantmentId(start);
        else start = -1;
        return start;
    }

    public static ItemStack getAspectBean(Aspect a) {
        ItemStack bean = new ItemStack(ConfigItems.itemManaBean);
        ((ItemManaBean) bean.getItem()).setAspects(bean, new AspectList().add(a, 1));
        return bean;
    }

    public static ItemStack getShard(Aspect a) {
        if (!Aspect.getPrimalAspects().contains(a)) return null;
        int meta = a.equals(Aspect.AIR) ? 0
                : a.equals(Aspect.FIRE) ? 1
                        : a.equals(Aspect.WATER) ? 2 : a.equals(Aspect.EARTH) ? 3 : a.equals(Aspect.ORDER) ? 4 : 5;
        return new ItemStack(ConfigItems.itemShard, 1, meta);
    }

    public static ItemStack[] getActiveMagicalCloak(EntityPlayer player) {
        ArrayList<ItemStack> list = new ArrayList<>();
        ItemStack capeSlot = BaublesApi.getBaubles(player)
                .getStackInSlot(BaubleExpandedSlots.getIndexesOfAssignedSlotsOfType(BaubleExpandedSlots.capeType)[0]);
        if (capeSlot != null && capeSlot.getItem() instanceof ItemCloak) list.add(capeSlot);
        return list.toArray(new ItemStack[0]);
    }

    static Class<?> c_tconProjectileWeapon;

    public static boolean isPlayerUsingBow(EntityPlayer player) {
        if (!player.isUsingItem() || player.inventory.getCurrentItem() == null
                || player.inventory.getCurrentItem().getItem() == null)
            return false;
        if (player.inventory.getCurrentItem().getItem() instanceof ItemBow) return true;
        if (Loader.isModLoaded("TConstruct")) {
            if (c_tconProjectileWeapon == null) try {
                c_tconProjectileWeapon = Class.forName("tconstruct.library.weaponry.ProjectileWeapon");
            } catch (Exception ignored) {}
            return c_tconProjectileWeapon != null
                    && c_tconProjectileWeapon.isAssignableFrom(player.inventory.getCurrentItem().getItem().getClass());
        }
        return false;
    }

    public static void addAttributeModToLivingUnsaved(EntityLivingBase living, IAttribute attr, UUID uuid, String tag,
            double val, int type) {
        IAttributeInstance attrIns = living.getAttributeMap().getAttributeInstance(attr);
        if (attrIns == null || attrIns.getModifier(uuid) != null) return;
        attrIns.applyModifier(new AttributeModifier(uuid, tag, val, type).setSaved(false));
    }

    public static void addAttributeModToLiving(EntityLivingBase living, IAttribute attr, UUID uuid, String tag,
            double val, int type) {
        IAttributeInstance attrIns = living.getAttributeMap().getAttributeInstance(attr);
        if (attrIns == null || attrIns.getModifier(uuid) != null) return;
        attrIns.applyModifier(new AttributeModifier(uuid, tag, val, type));
    }

    public static boolean livingHasAttributeMod(EntityLivingBase living, IAttribute attr, UUID uuid) {
        IAttributeInstance attrIns = living.getAttributeMap().getAttributeInstance(attr);
        return attrIns != null && attrIns.getModifier(uuid) != null;
    }

    public static void removeAttributeModFromLiving(EntityLivingBase living, IAttribute attr, UUID uuid, String tag,
            double val, int type) {
        IAttributeInstance attrIns = living.getAttributeMap().getAttributeInstance(attr);
        if (attrIns != null) attrIns.removeModifier(new AttributeModifier(uuid, tag, val, type));
    }

    public static ItemStack copyStackWithSize(ItemStack stack, int i) {
        if (stack == null) return null;

        ItemStack copy = stack.copy();
        copy.stackSize = i;
        return copy;
    }

    public static FluidStack copyStackWithAmount(FluidStack stack, int i) {
        if (stack == null) return null;

        FluidStack copy = stack.copy();
        copy.amount = i;
        return copy;
    }

    public static ItemStack getOredict(String name, int amount) {
        if (WitchingGadgets.isGT5uLoaded) {
            return GTOreDictUnificator.get(name, amount);
        } else {
            List<ItemStack> stack = OreDictionary.getOres(name);

            if (stack.isEmpty() || stack.get(0) == null) return null;

            return copyStackWithSize(stack.get(0), amount);
        }
    }

    public static void setAttackTarget(EntityLiving living, EntityLivingBase target) {
        ((EntityLivingAccessor) living).setAttackTarget(target);
    }

    public static boolean isRightMaterial(Material mat, Material[] materials) {
        for (Material m : materials) if (m == mat) return true;
        return false;
    }

    /**
     * Breaks one neighbouring block on the server. Forge sends the initial block update so the client never has to
     * guess which neighbours the server will try to break.
     */
    public static void breakExtraBlock(EntityPlayerMP player, int x, int y, int z, Material[] validMats) {
        World world = player.worldObj;
        if (!world.blockExists(x, y, z)) return;
        Block block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        boolean creative = player.capabilities.isCreativeMode;

        if (block.isAir(world, x, y, z) || !isRightMaterial(block.getMaterial(), validMats)) return;
        // Unbreakable blocks have a relative hardness of 0
        if (block.getPlayerRelativeBlockHardness(player, world, x, y, z) == 0) return;
        if (!creative && !block.canHarvestBlock(player, meta)) return;

        GameType gameType = player.theItemInWorldManager.getGameType();
        BlockEvent.BreakEvent event;
        if (player.playerNetServerHandler != null) {
            // Forge also restores the block and its tile entity on cancellation.
            event = ForgeHooks.onBlockBreakEvent(world, gameType, player, x, y, z);
        } else {
            // Forge 1.7.10 assumes a connection. Keep its event and game mode checks for fake players without one.
            event = new BlockEvent.BreakEvent(x, y, z, world, block, meta, player);
            ItemStack held = player.getHeldItem();
            event.setCanceled(
                    (gameType.isAdventure() && !player.isCurrentToolAdventureModeExempt(x, y, z))
                            || (gameType.isCreative() && held != null && held.getItem() instanceof ItemSword));
            MinecraftForge.EVENT_BUS.post(event);
        }
        if (event.isCanceled()) return;

        // An event handler may have changed the block after Forge sent the initial update.
        if (world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) == meta) {
            world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(block) + (meta << 12));
            block.onBlockHarvested(world, x, y, z, meta, player);
            if (block.removedByPlayer(world, player, x, y, z, !creative)) {
                block.onBlockDestroyedByPlayer(world, x, y, z, meta);
                if (!creative) {
                    block.harvestBlock(world, player, x, y, z, meta);
                    block.dropXpOnBlockBreak(world, x, y, z, event.getExpToDrop());
                }
                return;
            }
        }

        if (player.playerNetServerHandler != null) {
            player.playerNetServerHandler.sendPacket(new S23PacketBlockChange(x, y, z, world));
            TileEntity tile = world.getTileEntity(x, y, z);
            if (tile != null) {
                Packet description = tile.getDescriptionPacket();
                if (description != null) player.playerNetServerHandler.sendPacket(description);
            }
        }
    }

    public static ItemStack getPickedBlock(World world, int x, int y, int z) {
        if (world.getBlock(x, y, z) == null) return null;
        Item item = Item.getItemFromBlock(world.getBlock(x, y, z));
        if (item == null) return null;

        Block block = item instanceof ItemBlock ? Block.getBlockFromItem(item) : world.getBlock(x, y, z);
        return new ItemStack(item, 1, block.getDamageValue(world, x, y, z));
    }

    public static class OreDictStack {

        public final String key;
        public final int amount;

        public OreDictStack(String key, int amount) {
            this.key = key;
            this.amount = amount;
        }

        public boolean matches(ItemStack stack) {
            return Utilities.compareToOreName(stack, key) && stack.stackSize >= amount;
        }
    }

    public static boolean areStacksEqual(ItemStack aStack1, ItemStack aStack2) {
        if (WitchingGadgets.isGT5uLoaded) {
            return GTUtility.areStacksEqual(aStack1, aStack2, false);
        } else {
            return areStacksEqual(aStack1, aStack2, false);
        }
    }

    /// For some reason [OreDictionary#getOres(String)]'s returned list returns an empty stream from [List#stream()].
    public static Stream<ItemStack> oredictStream(String name) {
        List<ItemStack> stacks = OreDictionary.getOres(name);

        if (stacks == null || stacks.isEmpty()) return Stream.empty();

        return new ArrayList<>(stacks).stream().filter(Objects::nonNull).map(ItemStack::copy);
    }

    public static boolean areStacksEqual(ItemStack aStack1, ItemStack aStack2, boolean aIgnoreNBT) {
        return aStack1 != null && aStack2 != null
                && aStack1.getItem() == aStack2.getItem()
                && (Items.feather.getDamage(aStack1) == Items.feather.getDamage(aStack2)
                        || Items.feather.getDamage(aStack1) == W
                        || Items.feather.getDamage(aStack2) == W)
                && (aIgnoreNBT || (((aStack1.getTagCompound() == null) == (aStack2.getTagCompound() == null))
                        && (aStack1.getTagCompound() == null
                                || aStack1.getTagCompound().equals(aStack2.getTagCompound()))));
    }
}
