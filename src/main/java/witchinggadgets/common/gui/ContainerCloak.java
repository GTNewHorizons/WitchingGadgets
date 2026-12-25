package witchinggadgets.common.gui;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import witchinggadgets.common.items.baubles.ItemCloak;
import witchinggadgets.common.util.Utilities;

public class ContainerCloak extends Container {

    private final World worldObj;
    public InventoryCloak input = new InventoryCloak(this);
    ItemStack cloak;
    EntityPlayer player;
    private static final int POUCH_SLOT_AMOUNT = 27;

    public ContainerCloak(InventoryPlayer iinventory, World world, ItemStack cloak) {
        this.worldObj = world;
        this.player = iinventory.player;
        this.cloak = cloak;

        for (int a = 0; a < POUCH_SLOT_AMOUNT; a++)
            this.addSlotToContainer(new Slot(this.input, a, 8 + a % 9 * 18, 9 + a / 9 * 18));

        bindPlayerInventory(iinventory);

        if (!world.isRemote && this.cloak != null) try {
            this.input.stackList = ItemCloak.getStoredItems(this.cloak);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    protected void bindPlayerInventory(InventoryPlayer inventoryPlayer) {
        for (int i = 0; i < 3; i++) for (int j = 0; j < 9; j++)
            this.addSlotToContainer(new Slot(inventoryPlayer, j + i * 9 + 9, 8 + j * 18, 82 + i * 18));

        for (int i = 0; i < 9; i++) this.addSlotToContainer(new Slot(inventoryPlayer, i, 8 + i * 18, 140));
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer par1EntityPlayer, int slot) {
        ItemStack stack = null;
        Slot slotObject = this.inventorySlots.get(slot);

        if ((slotObject != null) && (slotObject.getHasStack())) {
            ItemStack stackInSlot = slotObject.getStack();
            stack = stackInSlot.copy();

            if (slot < POUCH_SLOT_AMOUNT) {
                if (!this.mergeItemStack(stackInSlot, POUCH_SLOT_AMOUNT, this.inventorySlots.size(), true)) return null;
            } else if (!this.mergeItemStack(stackInSlot, 0, POUCH_SLOT_AMOUNT, false)) {
                return null;
            }

            if (stackInSlot.stackSize == 0) slotObject.putStack(null);
            else slotObject.onSlotChanged();
        }

        return stack;
    }

    @Override
    public boolean canInteractWith(EntityPlayer entityplayer) {
        return true;
    }

    // The worn cloak can be saved or dropped while the GUI is still open, so it must always be up to date.
    @Override
    public void onCraftMatrixChanged(IInventory inventory) {
        if (!this.worldObj.isRemote && this.cloak != null) ItemCloak.setStoredItems(this.cloak, this.input.stackList);
    }

    @Override
    public void onContainerClosed(EntityPlayer par1EntityPlayer) {
        super.onContainerClosed(par1EntityPlayer);
        // The cloak can be gone by the time the GUI closes (unequipped, or opened without one equipped at all).
        // Drop the contents instead of losing them to a failed save.
        if (!this.worldObj.isRemote) {
            if (this.cloak == null) {
                for (ItemStack stack : this.input.stackList)
                    if (stack != null) par1EntityPlayer.dropPlayerItemWithRandomChoice(stack, false);
                return;
            }
            ItemCloak.setStoredItems(this.cloak, this.input.stackList);

            Utilities.updateActiveMagicalCloak(player, cloak);
        }
    }
}
