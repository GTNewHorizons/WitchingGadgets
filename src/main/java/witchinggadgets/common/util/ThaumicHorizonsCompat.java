package witchinggadgets.common.util;

import java.util.ArrayList;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;

import com.kentington.thaumichorizons.common.ThaumicHorizons;
import com.kentington.thaumichorizons.common.lib.CreatureInfusionRecipe;
import com.kentington.thaumichorizons.common.lib.SelfInfusionRecipe;
import com.kentington.thaumichorizons.common.tiles.TileVat;
import com.kentington.thaumichorizons.common.tiles.TileVatMatrix;

import witchinggadgets.common.items.ItemMaterials;

public final class ThaumicHorizonsCompat {

    private ThaumicHorizonsCompat() {}

    public static boolean handleVatMatrixCalculator(World world, EntityPlayer player, int targetX, int targetY,
            int targetZ) {
        TileEntity te = world.getTileEntity(targetX, targetY, targetZ);
        if (!(te instanceof TileVatMatrix matrix)) {
            return false;
        }
        TileVat vat = matrix.getVat();
        if (vat == null) {
            return false;
        }

        ArrayList<Object[]> warnings = new ArrayList<>();
        ArrayList<ItemStack> components = new ArrayList<>();
        int symmetry = ItemMaterials
                .calculateInfusionStability(world, vat.xCoord, vat.yCoord, vat.zCoord, components, warnings);

        player.addChatMessage(
                new ChatComponentTranslation(Lib.CHAT + "infusionInfo.stabilityTotal", (symmetry * -1))
                        .setChatStyle(new ChatStyle().setColor(EnumChatFormatting.DARK_PURPLE)));

        if (!components.isEmpty()) {
            if (vat.mode == 4) {
                SelfInfusionRecipe selfRecipe = ThaumicHorizons.getSelfInfusion(components, player);
                if (selfRecipe != null) {
                    player.addChatMessage(
                            new ChatComponentTranslation(
                                    Lib.CHAT + "infusionInfo.instability",
                                    selfRecipe.getInstability())
                                            .setChatStyle(new ChatStyle().setColor(EnumChatFormatting.DARK_PURPLE)));
                }
            } else if (vat.isValidInfusionTarget()) {
                CreatureInfusionRecipe creatureRecipe = ThaumicHorizons
                        .getCreatureInfusion(vat.getEntityContained(), components, player);
                if (creatureRecipe != null) {
                    player.addChatMessage(
                            new ChatComponentTranslation(
                                    Lib.CHAT + "infusionInfo.instability",
                                    creatureRecipe.getInstability(vat.getEntityContained().getClass()))
                                            .setChatStyle(new ChatStyle().setColor(EnumChatFormatting.DARK_PURPLE)));
                }
            }
        }

        for (Object[] warning : warnings) {
            String w = Lib.CHAT + "infusionWarning." + warning[0];
            player.addChatMessage(
                    new ChatComponentTranslation(w, warning[1], warning[2], warning[3])
                            .setChatStyle(new ChatStyle().setColor(EnumChatFormatting.DARK_GRAY)));
        }
        ItemMaterials.sendInfusionWarningHighlights(player, world, vat.xCoord, vat.zCoord, warnings);
        return true;
    }
}
