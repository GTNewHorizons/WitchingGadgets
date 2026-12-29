package witchinggadgets.common.util.network.message;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import witchinggadgets.client.ClientEventHandler;

public class MessageHighlightBlocks implements IMessage {

    private static final int MAX_ENTRIES = 256;

    int dimensionId;
    int[] primaryCoords;
    int[] partnerCoords;

    public MessageHighlightBlocks() {
        this.primaryCoords = new int[0];
        this.partnerCoords = new int[0];
    }

    public MessageHighlightBlocks(int dimensionId, int[] primaryCoords, int[] partnerCoords) {
        this.dimensionId = dimensionId;
        this.primaryCoords = primaryCoords != null ? primaryCoords : new int[0];
        this.partnerCoords = partnerCoords != null ? partnerCoords : new int[0];
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.dimensionId = buf.readInt();
        this.primaryCoords = readCoordArray(buf);
        this.partnerCoords = readCoordArray(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.dimensionId);
        writeCoordArray(buf, this.primaryCoords);
        writeCoordArray(buf, this.partnerCoords);
    }

    private static int[] readCoordArray(ByteBuf buf) {
        int count = Math.min(Math.max(buf.readInt(), 0), MAX_ENTRIES);
        int[] coords = new int[count * 3];
        for (int i = 0; i < coords.length; i++) {
            coords[i] = buf.readInt();
        }
        return coords;
    }

    private static void writeCoordArray(ByteBuf buf, int[] coords) {
        int count = Math.min(coords.length / 3, MAX_ENTRIES);
        buf.writeInt(count);
        for (int i = 0; i < count * 3; i++) {
            buf.writeInt(coords[i]);
        }
    }

    public static class HandlerClient implements IMessageHandler<MessageHighlightBlocks, IMessage> {

        @Override
        public IMessage onMessage(MessageHighlightBlocks message, MessageContext ctx) {
            ClientEventHandler.setInfusionHighlights(message.dimensionId, message.primaryCoords, message.partnerCoords);
            return null;
        }
    }
}
