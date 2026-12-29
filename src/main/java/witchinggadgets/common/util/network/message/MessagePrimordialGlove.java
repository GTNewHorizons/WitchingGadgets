package witchinggadgets.common.util.network.message;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import witchinggadgets.WitchingGadgets;
import witchinggadgets.common.items.tools.ItemPrimordialGlove;

public class MessagePrimordialGlove implements IMessage {

    byte type;
    int selected;

    public MessagePrimordialGlove() {}

    public MessagePrimordialGlove(byte type, int i) {
        this.type = type;
        this.selected = i;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        this.type = buffer.readByte();
        this.selected = buffer.readInt();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeByte(this.type);
        buffer.writeInt(this.selected);
    }

    public static class HandlerServer implements IMessageHandler<MessagePrimordialGlove, IMessage> {

        @Override
        public IMessage onMessage(MessagePrimordialGlove message, MessageContext ctx) {
            EntityPlayer player = ctx.getServerHandler().playerEntity;
            ItemStack held = player.getCurrentEquippedItem();
            if (held == null || !(held.getItem() instanceof ItemPrimordialGlove)) return null;

            if (message.type == (byte) 0) {
                if (!held.hasTagCompound()) held.setTagCompound(new NBTTagCompound());
                held.getTagCompound().setInteger("selected", message.selected);
            } else if (message.type == (byte) 1) {
                player.openGui(
                        WitchingGadgets.instance,
                        7,
                        player.worldObj,
                        (int) player.posX,
                        (int) player.posY,
                        (int) player.posZ);
            }
            return null;
        }
    }
}
