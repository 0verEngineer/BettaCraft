package org.overengineer.bettacraft.tank.interior.trowel;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.overengineer.bettacraft.registry.ModMenus;
import org.overengineer.bettacraft.tank.interior.Substrate;

/**
 * M75: the substrate trowel's menu. Five link slots ("ghost" slots: a block put there is only linked, the stack stays where it
 * was; the trowel stores the block's id, {@link TrowelData}) with a weight each, and the player's inventory. Click a link slot with
 * a block on the cursor: linked (only valid substrate, each block once); click it with an empty cursor or shift-click it: unlinked;
 * shift-click a block in the inventory: linked to the first free slot. The weight buttons are menu buttons
 * ({@link #BUTTON_WEIGHT}{@code + slot * 4 + op}), the mode button {@link #BUTTON_MODE_NEXT} / {@link #BUTTON_MODE_BACK}. The slot of
 * the held trowel is locked. Changes are written to the trowel at once (server).
 */
public class SubstrateTrowelMenu extends AbstractContainerMenu {
    public static final int LINKS = TrowelData.MAX_LINKS;
    /** Panel size and the player inventory (mirrored in {@code tools/assetgen/gui.py} TROWEL). */
    public static final int WIDTH = 176, HEIGHT = 186, INV_X = 8, INV_Y = 104;
    public static final int LINK_Y = 20;
    /** Weight buttons: {@code BUTTON_WEIGHT + slot * 4 + op}, op 0: -1, 1: +1, 2: -10, 3: +10. */
    public static final int BUTTON_WEIGHT = 0;
    public static final int BUTTON_MODE_NEXT = 40, BUTTON_MODE_BACK = 41;

    private final InteractionHand hand;
    private final Player player;
    private final SimpleContainer ghosts = new SimpleContainer(LINKS);
    /** Weights of the five slots (0 = empty) and the mode, synced to the client. */
    private final ContainerData data;
    private final int lockedSlot;

    /** The X of link slot {@code i} (the item's top left). */
    public static int linkX(int i) {
        return 16 + i * 32;
    }

    /** Client side. */
    public SubstrateTrowelMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readEnum(InteractionHand.class), true);
    }

    /** Server side. */
    public SubstrateTrowelMenu(int id, Inventory inv, InteractionHand hand) {
        this(id, inv, hand, false);
    }

    private SubstrateTrowelMenu(int id, Inventory inv, InteractionHand hand, boolean client) {
        super(ModMenus.SUBSTRATE_TROWEL.get(), id);
        this.hand = hand;
        this.player = inv.player;
        this.lockedSlot = hand == InteractionHand.MAIN_HAND ? inv.getSelectedSlot() : -1;
        for (int i = 0; i < LINKS; i++) addSlot(new Ghost(ghosts, i, linkX(i), LINK_Y));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, INV_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) {
            if (c == lockedSlot) addSlot(new Locked(inv, c, INV_X + c * 18, INV_Y + 58));
            else addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 58));
        }
        if (client) {
            data = new SimpleContainerData(LINKS + 1);
        } else {
            data = new ContainerData() {
                @Override
                public int get(int i) {
                    TrowelData d = TrowelData.of(trowel());
                    if (i == LINKS) return d.mode();
                    TrowelData.Link l = d.link(i);
                    return l == null ? 0 : l.weight();
                }

                @Override
                public void set(int i, int value) {}

                @Override
                public int getCount() {
                    return LINKS + 1;
                }
            };
            refresh();
        }
        addDataSlots(data);
    }

    public InteractionHand hand() {
        return hand;
    }

    public ItemStack trowel() {
        return player.getItemInHand(hand);
    }

    /** The weight of a link slot (0 = empty). */
    public int weight(int slot) {
        return data.get(slot);
    }

    public TrowelMode mode() {
        return TrowelMode.byOrdinal(data.get(LINKS));
    }

    public ItemStack linked(int slot) {
        return ghosts.getItem(slot);
    }

    /** Whether a stack can be linked (a block that can be a substrate). */
    public static boolean linkable(ItemStack stack) {
        return stack.getItem() instanceof BlockItem bi && Substrate.isValid(bi.getBlock());
    }

    /** The ghost slots show the trowel's links. */
    private void refresh() {
        TrowelData d = TrowelData.of(trowel());
        for (int i = 0; i < LINKS; i++) {
            TrowelData.Link l = d.link(i);
            Block b = l == null ? null : l.blockOrAir();
            ghosts.setItem(i, b == null || b.asItem() == net.minecraft.world.item.Items.AIR ? ItemStack.EMPTY : new ItemStack(b.asItem()));
        }
    }

    private void link(int slot, ItemStack stack) {
        if (!linkable(stack) || !(trowel().getItem() instanceof SubstrateTrowelItem)) return;
        Block b = ((BlockItem) stack.getItem()).getBlock();
        TrowelData d = TrowelData.of(trowel());
        List<TrowelData.Link> links = d.linkList();
        var id = BuiltInRegistries.BLOCK.getKey(b);
        for (TrowelData.Link l : links) if (l.block().equals(id)) return; // each block once
        if (slot < links.size()) links.set(slot, new TrowelData.Link(id, links.get(slot).weight()));
        else if (links.size() < LINKS) links.add(new TrowelData.Link(id, 1));
        else return;
        d.withLinks(links, player.getRandom().nextInt()).store(trowel());
        refresh();
    }

    private void unlink(int slot) {
        TrowelData d = TrowelData.of(trowel());
        List<TrowelData.Link> links = d.linkList();
        if (slot >= links.size()) return;
        links.remove(slot);
        d.withLinks(links, player.getRandom().nextInt()).store(trowel());
        refresh();
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput type, Player p) {
        if (slotId >= 0 && slotId < LINKS) {
            if (p.level().isClientSide()) return; // the server decides; the slots come back by the sync
            if (type == ContainerInput.PICKUP || type == ContainerInput.QUICK_MOVE) {
                ItemStack carried = getCarried();
                if (type == ContainerInput.QUICK_MOVE || carried.isEmpty()) unlink(slotId);
                else link(slotId, carried);
            }
            return;
        }
        if (type == ContainerInput.SWAP && (button == lockedSlot || (hand == InteractionHand.OFF_HAND && button == 40))) return;
        if (slotId >= 0 && slotId < slots.size() && slots.get(slotId) instanceof Locked) return;
        super.clicked(slotId, button, type, p);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof Ghost) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof Ghost);
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (!(trowel().getItem() instanceof SubstrateTrowelItem)) return false;
        TrowelData d = TrowelData.of(trowel());
        if (id == BUTTON_MODE_NEXT || id == BUTTON_MODE_BACK) {
            d.withMode(d.trowelMode().step(id == BUTTON_MODE_NEXT ? 1 : -1)).store(trowel());
            return true;
        }
        int slot = (id - BUTTON_WEIGHT) / 4, op = (id - BUTTON_WEIGHT) % 4;
        if (id < BUTTON_WEIGHT || slot >= LINKS) return false;
        List<TrowelData.Link> links = d.linkList();
        if (slot >= links.size()) return false;
        int delta = switch (op) {
            case 0 -> -1;
            case 1 -> 1;
            case 2 -> -10;
            default -> 10;
        };
        TrowelData.Link l = links.get(slot);
        links.set(slot, new TrowelData.Link(l.block(), l.weight() + delta));
        d.withLinks(links, d.seed()).store(trowel()); // the weights change the pick; the seed stays
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        // a block of the inventory is linked to the first free slot; nothing moves
        if (index >= LINKS && index < slots.size() && !p.level().isClientSide()) {
            ItemStack s = slots.get(index).getItem();
            if (linkable(s)) link(TrowelData.of(trowel()).links().size(), s);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        return p.getItemInHand(hand).getItem() instanceof SubstrateTrowelItem;
    }

    /** A link slot: shows a linked block, never holds or gives one. */
    static final class Ghost extends Slot {
        Ghost(SimpleContainer c, int i, int x, int y) {
            super(c, i, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** The slot of the held trowel: it stays where it is while the menu is open. */
    static final class Locked extends Slot {
        Locked(Inventory inv, int i, int x, int y) {
            super(inv, i, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
