/*
 * Crafting on a Stick: Fabric - soft compatibility with Iron Chests.
 */
package com.tinystar.craftingonastick.chest;

/**
 * Shared slot geometry for the portable chest menu/screen/background textures.
 * Chests taller than six rows are split into two side-by-side panels so they never
 * run off the top/bottom of the screen.
 */
public final class PortableChestLayout {
	public static final int SLOT_SIZE = 18;
	public static final int PANEL_COLUMNS = 9;
	public static final int PANEL_WIDTH = PANEL_COLUMNS * SLOT_SIZE; // 162
	public static final int PANEL_GAP = 4;
	public static final int TOP = 18;
	public static final int BOTTOM = 96;
	public static final int SIDE_MARGIN = 8;

	private final int size;
	private final int[] panelRows;
	private final int maxRows;
	private final int width;
	private final int height;
	private final int inventoryX;
	private final int inventoryY;

	private PortableChestLayout(int size) {
		this.size = size;
		int totalRows = size / PANEL_COLUMNS;
		if (totalRows <= 6) {
			this.panelRows = new int[]{totalRows};
		} else {
			int first = (totalRows + 1) / 2;
			this.panelRows = new int[]{first, totalRows - first};
		}
		int tallest = 0;
		for (int rows : panelRows) {
			tallest = Math.max(tallest, rows);
		}
		this.maxRows = tallest;
		this.width = 2 * SIDE_MARGIN + panelRows.length * PANEL_WIDTH
				+ (panelRows.length - 1) * PANEL_GAP - 2;
		this.height = TOP + maxRows * SLOT_SIZE + BOTTOM;
		this.inventoryX = panelRows.length == 1 ? SIDE_MARGIN : (width - PANEL_WIDTH) / 2;
		this.inventoryY = TOP + maxRows * SLOT_SIZE + 14;
	}

	public static PortableChestLayout of(int size) {
		if (size <= 0 || size % PANEL_COLUMNS != 0) {
			throw new IllegalArgumentException("Invalid portable chest size: " + size);
		}
		return new PortableChestLayout(size);
	}

	public int size() {
		return size;
	}

	public int[] panelRows() {
		return panelRows.clone();
	}

	public int panelCount() {
		return panelRows.length;
	}

	public int maxRows() {
		return maxRows;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	public int inventoryX() {
		return inventoryX;
	}

	public int inventoryY() {
		return inventoryY;
	}

	private int panelX(int panel) {
		return SIDE_MARGIN + panel * (PANEL_WIDTH + PANEL_GAP);
	}

	public int slotX(int index) {
		int remaining = index;
		for (int panel = 0; panel < panelRows.length; panel++) {
			int slotsInPanel = panelRows[panel] * PANEL_COLUMNS;
			if (remaining < slotsInPanel) {
				return panelX(panel) + (remaining % PANEL_COLUMNS) * SLOT_SIZE;
			}
			remaining -= slotsInPanel;
		}
		throw new IndexOutOfBoundsException("Slot " + index + " outside chest of size " + size);
	}

	public int slotY(int index) {
		int remaining = index;
		for (int panel = 0; panel < panelRows.length; panel++) {
			int slotsInPanel = panelRows[panel] * PANEL_COLUMNS;
			if (remaining < slotsInPanel) {
				return TOP + (remaining / PANEL_COLUMNS) * SLOT_SIZE;
			}
			remaining -= slotsInPanel;
		}
		throw new IndexOutOfBoundsException("Slot " + index + " outside chest of size " + size);
	}
}
