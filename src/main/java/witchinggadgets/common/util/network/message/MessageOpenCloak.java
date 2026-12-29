package witchinggadgets.common.util.network.message;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

import baubles.api.BaublesApi;
import baubles.api.expanded.BaubleExpandedSlots;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import witchinggadgets.WitchingGadgets;
import witchinggadgets.common.items.baubles.ItemCloak;

public class MessageOpenCloak implements IMessage {

    int guiid;

    public MessageOpenCloak() {}

    public MessageOpenCloak(int guiid) {
        this.guiid = guiid;
    }

    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.guiid);
    }

    public void fromBytes(ByteBuf buf) {
        this.guiid = buf.readInt();
    }

    public static class HandlerServer implements IMessageHandler<MessageOpenCloak, IMessage> {

        public HandlerServer() {}

        public IMessage onMessage(MessageOpenCloak message, MessageContext ctx) {
            // 4 is the cloak, 5 is the kama
            if (message.guiid != 4 && message.guiid != 5) return null;

            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            String baubleSlot = message.guiid == 4 ? BaubleExpandedSlots.capeType : BaubleExpandedSlots.beltType;
            ItemStack worn = BaublesApi.getBaubles(player)
                    .getStackInSlot(BaubleExpandedSlots.getIndexesOfAssignedSlotsOfType(baubleSlot)[0]);
            if (worn == null || !(worn.getItem() instanceof ItemCloak)
                    || worn.getItemDamage() >= ItemCloak.subNames.length
                    || !ItemCloak.subNames[worn.getItemDamage()].equals("storage")) {
                return null;
            }

            // openGui makes the new container before closing the old one, so close it first to save its contents
            player.closeContainer();
            player.openGui(
                    WitchingGadgets.instance,
                    message.guiid,
                    player.worldObj,
                    MathHelper.floor_double(player.posX),
                    MathHelper.floor_double(player.posY),
                    MathHelper.floor_double(player.posZ));
            return null;
        }
    }
}
