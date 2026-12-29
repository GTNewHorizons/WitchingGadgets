package witchinggadgets.client;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderPlayerEvent.SetArmorModel;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.oredict.OreDictionary;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import baubles.api.BaublesApi;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import thaumcraft.api.IGoggles;
import thaumcraft.api.ThaumcraftApiHelper;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.nodes.IRevealer;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.client.gui.GuiResearchBrowser;
import thaumcraft.common.Thaumcraft;
import thaumcraft.common.config.ConfigItems;
import witchinggadgets.WitchingGadgets;
import witchinggadgets.client.render.armor.RenderGearEvent;
import witchinggadgets.common.WGContent;
import witchinggadgets.common.WGResearch;
import witchinggadgets.common.blocks.tiles.TileEntitySaunaStove;
import witchinggadgets.common.items.tools.ItemPrimordialGlove;
import witchinggadgets.common.util.Lib;
import witchinggadgets.common.util.Utilities;
import witchinggadgets.common.util.WGKeyHandler;
import witchinggadgets.common.util.handler.InfusedGemHandler;
import witchinggadgets.common.util.network.message.MessagePrimordialGlove;

public class ClientEventHandler {

    boolean headgearDisabled = true;
    boolean armDisabled = true;
    boolean capeDisabled = true;
    boolean shouldResetSpecialRenders = false;

    private static final long HIGHLIGHT_DURATION_MS = 10_000L;
    private static final long HIGHLIGHT_FADE_MS = 2_000L;
    private static volatile HighlightState activeHighlight = null;

    private static final class HighlightState {

        final int dim;
        final int[] primary;
        final int[] partner;
        final long expireTime;

        HighlightState(int dim, int[] primary, int[] partner, long expireTime) {
            this.dim = dim;
            this.primary = primary;
            this.partner = partner;
            this.expireTime = expireTime;
        }
    }

    public static void setInfusionHighlights(int dim, int[] primary, int[] partner) {
        if ((primary == null || primary.length == 0) && (partner == null || partner.length == 0)) {
            clearInfusionHighlights();
            return;
        }
        activeHighlight = new HighlightState(
                dim,
                primary != null ? primary : new int[0],
                partner != null ? partner : new int[0],
                System.currentTimeMillis() + HIGHLIGHT_DURATION_MS);
    }

    public static void clearInfusionHighlights() {
        activeHighlight = null;
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent()
    public void renderPlayerSpecials(RenderPlayerEvent.Specials.Pre event) {
        if (Minecraft.getMinecraft().thePlayer != null)
            if (!event.entityPlayer.equals(Minecraft.getMinecraft().thePlayer)
                    && event.entityPlayer.isInvisibleToPlayer(Minecraft.getMinecraft().thePlayer)
                    && EnchantmentHelper.getEnchantmentLevel(
                            WGContent.enc_unveiling.effectId,
                            Minecraft.getMinecraft().thePlayer.getEquipmentInSlot(4)) > 0) {
                                float x = (float) event.entityPlayer.posX + event.entityPlayer.getRNG().nextFloat()
                                        - .5f;
                                float y = (float) event.entityPlayer.posY + 1
                                        + event.entityPlayer.getRNG().nextFloat()
                                        - .5f;
                                float z = (float) event.entityPlayer.posZ + event.entityPlayer.getRNG().nextFloat()
                                        - .5f;
                                Thaumcraft.proxy.sparkle(x, y, z, 1, 0, 0);
                            }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void getTooltip(ItemTooltipEvent event) {
        if (OreDictionary.itemMatches(new ItemStack(ConfigItems.itemResource, 1, 18), event.itemStack, true)
                && EnchantmentHelper.getEnchantmentLevel(Enchantment.fortune.effectId, event.itemStack) == 1
                && EnchantmentHelper.getEnchantmentLevel(Enchantment.looting.effectId, event.itemStack) == 1)
            event.toolTip.set(0, StatCollector.translateToLocal("item.modifiedTC.luckyCoin"));

        if (event.itemStack.getItem().equals(Items.skull))
            event.toolTip.add(StatCollector.translateToLocal("wg.desc.infusionStabilizer"));
        else if (Block.getBlockFromItem(event.itemStack.getItem()) != null)
            for (Class intf : Block.getBlockFromItem(event.itemStack.getItem()).getClass().getInterfaces())
                if (intf.getCanonicalName().endsWith("IInfusionStabiliser"))
                    event.toolTip.add(StatCollector.translateToLocal("wg.desc.infusionStabilizer"));

        if (event.entityPlayer != null) if (InfusedGemHandler.isGem(event.itemStack) && GuiScreen.isShiftKeyDown()
                && ThaumcraftApiHelper.isResearchComplete(event.entityPlayer.getCommandSenderName(), "GEMCUTTING")) {
                    if (InfusedGemHandler.getNaturalAffinities(event.itemStack) != null
                            && InfusedGemHandler.getNaturalAffinities(event.itemStack).length > 0) {
                        event.toolTip.add(
                                EnumChatFormatting.DARK_GREEN
                                        + StatCollector.translateToLocal(Lib.DESCRIPTION + "gemaffinity"));
                        for (Aspect a : InfusedGemHandler.getNaturalAffinities(event.itemStack))
                            if (a != null) event.toolTip.add(" " + EnumChatFormatting.DARK_GREEN + a.getName());
                    }
                    if (InfusedGemHandler.getNaturalAversions(event.itemStack) != null
                            && InfusedGemHandler.getNaturalAversions(event.itemStack).length > 0) {
                        event.toolTip.add(
                                EnumChatFormatting.RED
                                        + StatCollector.translateToLocal(Lib.DESCRIPTION + "gemaversion"));
                        for (Aspect a : InfusedGemHandler.getNaturalAversions(event.itemStack))
                            if (a != null) event.toolTip.add(" " + EnumChatFormatting.RED + a.getName());
                    }
                }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void handleMouse(MouseEvent event) {
        if (event.button == 0 && inGemSearch) {
            inGemSearch = false;
            WGKeyHandler.gemLock = false;
            Minecraft mc = Minecraft.getMinecraft();
            EntityPlayer player = mc.thePlayer;
            mc.setIngameFocus();

            int mx = event.x - mc.displayWidth / 2;
            int my = event.y - mc.displayHeight / 2;
            double radius = Math.sqrt(mx * mx + my * my);

            double cx = mx / radius;
            double angle = (mx < 0 ? 180 : 0) + Math.abs(
                    (mx < 0 ? -180 : 0) + (my < 0 ? 90 : 0)
                            + Math.abs((my < 0 ? -90 : 0) + Math.abs(Math.toDegrees(Math.acos(cx)) - 90)));
            int sel = angle > 288 ? 0 : angle < 72 ? 1 : 2 + (int) ((288 - angle) / 72);
            WitchingGadgets.packetHandler.sendToServer(new MessagePrimordialGlove(player, (byte) 0, sel));
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void renderGameOverlay(RenderGameOverlayEvent.Pre event) {
        if (TileEntitySaunaStove.targetedPlayers.containsKey(Minecraft.getMinecraft().thePlayer.getEntityId())
                && event.type == RenderGameOverlayEvent.ElementType.HELMET) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            OpenGlHelper.glBlendFunc(770, 771, 1, 0);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            ClientUtilities.bindTexture("witchinggadgets:textures/gui/steam_overlay.png");
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.addVertexWithUV(0.0D, event.resolution.getScaledHeight(), -90.0D, 0.0D, 1.0D);
            tessellator.addVertexWithUV(
                    event.resolution.getScaledWidth(),
                    event.resolution.getScaledHeight(),
                    -90.0D,
                    1.0D,
                    1.0D);
            tessellator.addVertexWithUV(event.resolution.getScaledWidth(), 0.0D, -90.0D, 1.0D, 0.0D);
            tessellator.addVertexWithUV(0.0D, 0.0D, -90.0D, 0.0D, 0.0D);
            tessellator.draw();
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
        if (event.type == RenderGameOverlayEvent.ElementType.TEXT && WGKeyHandler.gemRadial > 0) {
            Minecraft mc = Minecraft.getMinecraft();
            RenderItem ri = RenderItem.getInstance();

            if (WGKeyHandler.gemLock && (mc.thePlayer.getCurrentEquippedItem() == null
                    || !(mc.thePlayer.getCurrentEquippedItem().getItem() instanceof ItemPrimordialGlove)))
                WGKeyHandler.gemLock = false;

            GL11.glEnable(GL11.GL_BLEND);
            double rad = 50 * WGKeyHandler.gemRadial;
            int x = event.resolution.getScaledWidth() / 2;
            int y = event.resolution.getScaledHeight() / 2;
            ClientUtilities.bindTexture("witchinggadgets:textures/gui/gauntletRadial0.png");

            GL11.glTranslatef(x, y, 0);
            GL11.glRotatef(180 + 180 * WGKeyHandler.gemRadial, 0, 0, 1);
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.setColorOpaque_I(0xffffff);
            tessellator.addVertexWithUV(-rad, +rad, 0.0D, 0, 1);
            tessellator.addVertexWithUV(+rad, +rad, 0.0D, 1, 1);
            tessellator.addVertexWithUV(+rad, -rad, 0.0D, 1, 0);
            tessellator.addVertexWithUV(-rad, -rad, 0.0D, 0, 0);
            tessellator.draw();

            ClientUtilities.bindTexture("witchinggadgets:textures/gui/gauntletRadial1.png");
            float mod = (int) ((System.currentTimeMillis() % 10000)) / 10000f;
            GL11.glRotatef(360 * mod, 0, 0, 1);
            tessellator.startDrawingQuads();
            tessellator.setColorOpaque_I(0xffffff);
            tessellator.addVertexWithUV(-rad, +rad, 0.0D, 0, 1);
            tessellator.addVertexWithUV(+rad, +rad, 0.0D, 1, 1);
            tessellator.addVertexWithUV(+rad, -rad, 0.0D, 1, 0);
            tessellator.addVertexWithUV(-rad, -rad, 0.0D, 0, 0);
            tessellator.draw();
            GL11.glRotatef(360 * mod, 0, 0, -1);

            if (mc.thePlayer.getCurrentEquippedItem() != null
                    && mc.thePlayer.getCurrentEquippedItem().getItem() instanceof ItemPrimordialGlove) {
                ItemStack[] gems = ItemPrimordialGlove.getSetGems(mc.thePlayer.getCurrentEquippedItem());

                int mx = Mouse.getX() - mc.displayWidth / 2;
                int my = Mouse.getY() - mc.displayHeight / 2;
                double reverseRadius = Math.sqrt(mx * mx + my * my);
                double reverseAngle = (mx < 0 ? 180 : 0) + Math.abs(
                        (mx < 0 ? -180 : 0) + (my < 0 ? 90 : 0)
                                + Math.abs(
                                        (my < 0 ? -90 : 0)
                                                + Math.abs(Math.toDegrees(Math.acos(mx / reverseRadius)) - 90)));
                int sel = reverseAngle > 288 ? 0 : reverseAngle < 72 ? 1 : 2 + (int) ((288 - reverseAngle) / 72);

                GL11.glPushMatrix();
                for (int g = 0; g < gems.length; g++) if (gems[g] != null) {
                    int ix = (int) (((g == 0 ? -54 : g == 1 ? 13 : g == 3 ? -22 : g == 2 ? -76 : 35) / 256f) * rad * 2);
                    int iy = (int) (((g == 0 || g == 1 ? -64 : g == 3 ? 36 : -6) / 256f) * rad * 2);
                    ri.renderItemAndEffectIntoGUI(mc.fontRenderer, mc.getTextureManager(), gems[g], ix, iy);
                    if (sel != g) {
                        GL11.glDepthFunc(GL11.GL_EQUAL);
                        GL11.glDisable(GL11.GL_LIGHTING);
                        GL11.glDepthMask(false);
                        ClientUtilities.bindTexture("witchinggadgets:textures/models/white.png");
                        GL11.glEnable(GL11.GL_BLEND);
                        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

                        for (int j1 = 0; j1 < 2; ++j1) {
                            tessellator.startDrawingQuads();
                            tessellator.setColorRGBA_I(0, 64);
                            tessellator.addVertexWithUV(ix - 2, iy - 2 + 20, 50, 0, 1);
                            tessellator.addVertexWithUV(ix - 2 + 20, iy - 2 + 20, 50, 1, 1);
                            tessellator.addVertexWithUV(ix - 2 + 20, iy - 2, 50, 1, 0);
                            tessellator.addVertexWithUV(ix - 2, iy - 2, 50, 0, 0);
                            tessellator.draw();
                        }

                        GL11.glDepthMask(true);
                        GL11.glDisable(GL11.GL_BLEND);
                        GL11.glDisable(GL11.GL_ALPHA_TEST);
                        GL11.glEnable(GL11.GL_LIGHTING);
                        GL11.glDepthFunc(GL11.GL_LEQUAL);
                    }
                }
                GL11.glPopMatrix();
            }

            GL11.glRotatef(180 + 180 * WGKeyHandler.gemRadial, 0, 0, -1);
            GL11.glTranslatef(-x, -y, 0);
            GL11.glDisable(GL11.GL_LIGHTING);

            if (WGKeyHandler.gemLock) {
                if ((!inGemSearch || mc.inGameHasFocus)) {
                    inGemSearch = true;
                    mc.setIngameFocus();
                    mc.setIngameNotInFocus();
                }
            } else if (inGemSearch) {
                inGemSearch = false;
                mc.setIngameFocus();
            }
        }
    }

    public static boolean inGemSearch = false;

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void renderArmor(SetArmorModel event) {
        int translucency = EnchantmentHelper.getEnchantmentLevel(WGContent.enc_invisibleGear.effectId, event.stack);
        if (event.stack != null && (translucency > 1 || (translucency > 0 && event.entityPlayer.isInvisible()))) {
            boolean unveiling = EnchantmentHelper.getEnchantmentLevel(
                    WGContent.enc_unveiling.effectId,
                    Minecraft.getMinecraft().thePlayer.getEquipmentInSlot(4)) > 0;
            if (event.entityPlayer.equals(Minecraft.getMinecraft().thePlayer) || !unveiling) event.result = -2;
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void renderTravellersGear(RenderGearEvent event) {
        int translucency = EnchantmentHelper.getEnchantmentLevel(WGContent.enc_invisibleGear.effectId, event.stack);
        if (event.stack != null && (translucency > 1 || (translucency > 0 && event.entityPlayer.isInvisible()))) {
            boolean unveiling = EnchantmentHelper.getEnchantmentLevel(
                    WGContent.enc_unveiling.effectId,
                    Minecraft.getMinecraft().thePlayer.getEquipmentInSlot(4)) > 0;
            if (event.entityPlayer.equals(Minecraft.getMinecraft().thePlayer) || !unveiling) event.shouldRender = false;
        }
        for (ItemStack cloak : Utilities.getActiveMagicalCloak(event.entityPlayer))
            if (cloak != null && cloak.hasTagCompound() && cloak.getTagCompound().getBoolean("isSpectral"))
                event.shouldRender = false;
    }

    // Changes the background image once certain research is unlocked
    // Commenting out because tab layout changed, but it's a neat piece of code
    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        if (Minecraft.getMinecraft().thePlayer != null && event.gui instanceof GuiResearchBrowser) {
            if (ThaumcraftApiHelper
                    .isResearchComplete(Minecraft.getMinecraft().thePlayer.getCommandSenderName(), "ELDRITCHMINOR"))
                ResearchCategories.researchCategories.get("WITCHGADG").background = WGResearch.wgbackgrounds[1];
            else ResearchCategories.researchCategories.get("WITCHGADG").background = WGResearch.wgbackgrounds[0];
        }
    }

    static float spectralAlpha = .5f;

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void setSpecialRendersLiving(RenderLivingEvent.Pre event) {
        if (event.entity instanceof EntityPlayer) {
            EntityPlayer pl = Minecraft.getMinecraft().thePlayer.worldObj
                    .getPlayerEntityByName(event.entity.getCommandSenderName());
            if (pl != null) for (ItemStack cloak : Utilities.getActiveMagicalCloak(pl))
                if (cloak != null && cloak.hasTagCompound() && cloak.getTagCompound().getBoolean("isSpectral")) {
                    GL11.glEnable(GL11.GL_BLEND);
                    boolean goggles = Minecraft.getMinecraft().thePlayer.getEquipmentInSlot(4) != null
                            && (Minecraft.getMinecraft().thePlayer.getEquipmentInSlot(4).getItem() instanceof IRevealer
                                    || Minecraft.getMinecraft().thePlayer.getEquipmentInSlot(4)
                                            .getItem() instanceof IGoggles);
                    boolean unveiling = EnchantmentHelper.getEnchantmentLevel(
                            WGContent.enc_unveiling.effectId,
                            Minecraft.getMinecraft().thePlayer.getEquipmentInSlot(4)) > 0;

                    if (event.entity.equals(Minecraft.getMinecraft().thePlayer))
                        GL11.glColor4f(.5f, .5f, .5f, spectralAlpha);
                    else if (unveiling) GL11.glColor4f(1, 1, 1, .75f);
                    else if (goggles) GL11.glColor4f(.25f, .25f, .25f, spectralAlpha);
                    else GL11.glColor4f(1, 1, 1, 0);
                }
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void resetResetSpecialLiving(RenderLivingEvent.Post event) {
        if (event.entity instanceof EntityPlayer) {
            EntityPlayer pl = Minecraft.getMinecraft().thePlayer.worldObj
                    .getPlayerEntityByName(event.entity.getCommandSenderName());
            if (pl != null) for (ItemStack cloak : Utilities.getActiveMagicalCloak(pl))
                if (cloak != null && cloak.hasTagCompound() && cloak.getTagCompound().getBoolean("isSpectral")) {
                    GL11.glDisable(GL11.GL_BLEND);
                    GL11.glColor4f(1, 1, 1, 1);
                }
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent()
    public void renderPlayerSpecials(RenderLivingEvent.Specials.Pre event) {
        if (event.entity instanceof EntityPlayer) {
            EntityPlayer pl = Minecraft.getMinecraft().thePlayer.worldObj
                    .getPlayerEntityByName(event.entity.getCommandSenderName());
            if (pl != null) for (ItemStack cloak : Utilities.getActiveMagicalCloak(pl))
                if (cloak != null && cloak.hasTagCompound() && cloak.getTagCompound().getBoolean("isSpectral")) {
                    boolean unveiling = EnchantmentHelper.getEnchantmentLevel(
                            WGContent.enc_unveiling.effectId,
                            Minecraft.getMinecraft().thePlayer.getEquipmentInSlot(4)) > 0;
                    if (!unveiling) {

                        event.setCanceled(true);
                    }
                }
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onFOVUpdate(FOVUpdateEvent event) {
        IInventory baubles = BaublesApi.getBaubles(event.entity);
        if (Utilities.isPlayerUsingBow(event.entity) && baubles != null
                && (OreDictionary
                        .itemMatches(new ItemStack(WGContent.ItemMagicalBaubles, 1, 6), baubles.getStackInSlot(1), true)
                        || OreDictionary.itemMatches(
                                new ItemStack(WGContent.ItemMagicalBaubles, 1, 6),
                                baubles.getStackInSlot(2),
                                true))) {
            if (event.entity.isSneaking()) event.newfov = .25f;
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) {
            clearInfusionHighlights();
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        HighlightState state = activeHighlight;
        if (state == null) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.renderViewEntity == null) {
            clearInfusionHighlights();
            return;
        }
        long remaining = state.expireTime - System.currentTimeMillis();
        if (remaining <= 0L) {
            clearInfusionHighlights();
            return;
        }
        if (mc.theWorld.provider.dimensionId != state.dim) {
            return;
        }

        float fade = remaining < HIGHLIGHT_FADE_MS ? (float) remaining / HIGHLIGHT_FADE_MS : 1.0f;
        EntityLivingBase view = mc.renderViewEntity;
        double viewX = view.lastTickPosX + (view.posX - view.lastTickPosX) * event.partialTicks;
        double viewY = view.lastTickPosY + (view.posY - view.lastTickPosY) * event.partialTicks;
        double viewZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * event.partialTicks;

        GL11.glPushMatrix();
        GL11.glTranslated(-viewX, -viewY, -viewZ);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glDepthMask(false);
        GL11.glLineWidth(2.0F);

        renderHighlightBoxes(state.primary, 1.0f, 0.15f, 0.15f, 0.22f * fade, 0.85f * fade);
        renderHighlightBoxes(state.partner, 1.0f, 0.85f, 0.15f, 0.18f * fade, 0.85f * fade);

        GL11.glLineWidth(1.0F);
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
        GL11.glPopMatrix();
    }

    private static void renderHighlightBoxes(int[] coords, float r, float g, float b, float fillAlpha,
            float outlineAlpha) {
        if (coords.length < 3) {
            return;
        }
        Tessellator tess = Tessellator.instance;
        for (int i = 0; i + 2 < coords.length; i += 3) {
            double x = coords[i];
            double y = coords[i + 1];
            double z = coords[i + 2];
            double minX = x - 0.002;
            double minY = y - 0.002;
            double minZ = z - 0.002;
            double maxX = x + 1.002;
            double maxY = y + 1.002;
            double maxZ = z + 1.002;

            GL11.glColor4f(r, g, b, fillAlpha);
            tess.startDrawingQuads();
            // Bottom
            tess.addVertex(minX, minY, minZ);
            tess.addVertex(maxX, minY, minZ);
            tess.addVertex(maxX, minY, maxZ);
            tess.addVertex(minX, minY, maxZ);
            // Top
            tess.addVertex(minX, maxY, maxZ);
            tess.addVertex(maxX, maxY, maxZ);
            tess.addVertex(maxX, maxY, minZ);
            tess.addVertex(minX, maxY, minZ);
            // North
            tess.addVertex(minX, minY, minZ);
            tess.addVertex(minX, maxY, minZ);
            tess.addVertex(maxX, maxY, minZ);
            tess.addVertex(maxX, minY, minZ);
            // South
            tess.addVertex(maxX, minY, maxZ);
            tess.addVertex(maxX, maxY, maxZ);
            tess.addVertex(minX, maxY, maxZ);
            tess.addVertex(minX, minY, maxZ);
            // West
            tess.addVertex(minX, minY, maxZ);
            tess.addVertex(minX, maxY, maxZ);
            tess.addVertex(minX, maxY, minZ);
            tess.addVertex(minX, minY, minZ);
            // East
            tess.addVertex(maxX, minY, minZ);
            tess.addVertex(maxX, maxY, minZ);
            tess.addVertex(maxX, maxY, maxZ);
            tess.addVertex(maxX, minY, maxZ);
            tess.draw();

            GL11.glColor4f(r, g, b, outlineAlpha);
            RenderGlobal.drawOutlinedBoundingBox(AxisAlignedBB.getBoundingBox(minX, minY, minZ, maxX, maxY, maxZ), -1);
        }
    }
}
