package dev.tim1337.lumio.ui.tooltip;

/**
 * Which item a tooltip is for, so that the next one starts at the top only when it is another item's. An item's data alone does not say it: a server sends an
 * item again with another number or timer in its lines, and it is still the one under the mouse. Plain values, so it is unit tested.
 *
 * @param kind   the game's item
 * @param name   its name as {@link #plainName} gives it
 * @param slot   the place of the hovered slot in its menu, or {@link #NO_SLOT} for a tooltip that is no slot's, such as one of a panel
 * @param mouseX where the mouse is, in GUI pixels
 */
record TooltipItem(Object kind, String name, int slot, int mouseX, int mouseY) {
	static final int NO_SLOT = -1;

	/**
	 * @param next      what a tooltip is for now
	 * @param equalData whether both have the same data
	 * @param shown     whether this one's tooltip was shown until now, without a break
	 * @return whether it is still this item. Other data count as a change of it only in the slot it was in; where there is none, only while the mouse rests,
	 * as beside it may lie another item of that name
	 */
	boolean isStill(TooltipItem next, boolean equalData, boolean shown) {
		if (slot != next.slot) {
			return false;
		}
		if (equalData) {
			return true;
		}
		boolean samePlace = slot != NO_SLOT || mouseX == next.mouseX && mouseY == next.mouseY;
		return shown && samePlace && kind == next.kind && name.equals(next.name);
	}

	/** @return a name without its digits: a level or a count in it may change, and it is the same item */
	static String plainName(String name) {
		StringBuilder plain = new StringBuilder(name.length());
		for (int i = 0; i < name.length(); i++) {
			char letter = name.charAt(i);
			if (letter < '0' || letter > '9') {
				plain.append(letter);
			}
		}
		return plain.toString();
	}
}
