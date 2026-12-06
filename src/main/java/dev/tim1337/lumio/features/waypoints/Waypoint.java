package dev.tim1337.lumio.features.waypoints;

import dev.tim1337.lumio.api.experimental.waypoint.AddonWaypoints;

/** One marked block: where it is, its name, its own color (0 for its group's), whether it is hidden and whether its label is left out. */
public final class Waypoint {
	/** The longest name kept; longer ones from imports are cut. */
	static final int MAX_NAME = 48;

	private int x;
	private int y;
	private int z;
	private String name;
	private int rgb;
	private boolean hidden;
	/** Only for an add-on's own temporary point that asked for no label; never stored. */
	private boolean noLabel;
	/**
	 * Only for an add-on's own temporary point drawn flat: no beam, a flat marker on the block's top, seen through walls; small (smaller and dimmer,
	 * never labelled, such as a burrow guess's other candidates) or with a beam after all (the main burrow guess, when asked for); never stored.
	 */
	private boolean flat;
	private boolean wholeBlock;
	private boolean small;
	private boolean flatBeam;
	/** The whole-block marker drawn strong (a find, such as a seen corpse) or faint (a place something may be, such as a corpse spot). */
	private boolean strong;
	private boolean faint;
	/** The marker of a place another player posted (a shared rare mob, 2026-12-02): stronger than every other, its label larger and its name in its color. */
	private boolean posted;
	/** Only for an add-on's own temporary point: a second line under its label (the Diana warp hint), empty for none; never stored. */
	private String note = "";
	/** Only for an add-on's own temporary point: how its text ranks where labels meet (its current target, a thing seen, a guess); never stored. */
	private AddonWaypoints.Rank rank = AddonWaypoints.Rank.LOOK;
	/** Only for an add-on's own temporary point whose label leaves out its distance (the Diana markers within 50 blocks); never stored. */
	private boolean noDistance;

	public Waypoint(int x, int y, int z, String name) {
		this.x = x;
		this.y = y;
		this.z = z;
		rename(name);
	}

	public int x() {
		return x;
	}

	public int y() {
		return y;
	}

	public int z() {
		return z;
	}

	public void moveTo(int x, int y, int z) {
		this.x = x;
		this.y = y;
		this.z = z;
	}

	public String name() {
		return name;
	}

	public void rename(String name) {
		String trimmed = name == null ? "" : name.strip();
		this.name = trimmed.length() > MAX_NAME ? trimmed.substring(0, MAX_NAME) : trimmed;
	}

	/** @return the point's own color, or 0 when it has its group's */
	public int rgb() {
		return rgb;
	}

	public void rgb(int rgb) {
		this.rgb = rgb & 0xFFFFFF;
	}

	public boolean hidden() {
		return hidden;
	}

	public void hidden(boolean hidden) {
		this.hidden = hidden;
	}

	/** @return whether the point is drawn without its label */
	public boolean noLabel() {
		return noLabel;
	}

	public void noLabel(boolean noLabel) {
		this.noLabel = noLabel;
	}

	/** @return whether the point is drawn as a flat marker without a beam, also through walls */
	public boolean flat() {
		return flat;
	}

	public void flat(boolean flat) {
		this.flat = flat;
	}

	/** @return whether a flat marker is the small, dim one without a label */
	public boolean small() {
		return small;
	}

	/** @return whether a flat marker has a beam, also through walls */
	public boolean flatBeam() {
		return flatBeam;
	}

	/** @return whether an add-on's marker outlines and tints the whole block rather than lying flat on its top */
	public boolean wholeBlock() {
		return wholeBlock;
	}

	/** Sets an add-on's look seen through walls: the whole block or flat on its top, dim, with a beam, strong or faint. */
	public void flatLook(boolean block, boolean small, boolean beam, boolean strong, boolean faint) {
		this.wholeBlock = block;
		this.small = small;
		this.flatBeam = beam;
		this.strong = strong;
		this.faint = faint;
	}

	/** @return whether the whole-block marker is the strong one */
	public boolean strong() {
		return strong;
	}

	/** @return whether the marker is the faint one */
	public boolean faint() {
		return faint;
	}

	/** @return whether the marker is the one of a place another player posted (a shared rare mob): the strongest look, its label the largest */
	public boolean posted() {
		return posted;
	}

	public void posted(boolean posted) {
		this.posted = posted;
	}

	/**
	 * @return whether the point is a lesser marker of an add-on, a place something may be rather than where it is: flat on the block's top, dim
	 *         or faint. Where labels meet, a solid marker's keeps its text first.
	 */
	public boolean lesser() {
		return flat && (!wholeBlock || small || faint);
	}

	/** @return the second line under the label, empty for none */
	public String note() {
		return note;
	}

	public void note(String note) {
		this.note = note == null ? "" : note;
	}

	/** @return how an add-on's point's text ranks where labels meet */
	public AddonWaypoints.Rank rank() {
		return rank;
	}

	public void rank(AddonWaypoints.Rank rank) {
		this.rank = rank == null ? AddonWaypoints.Rank.LOOK : rank;
	}

	/** @return whether the label leaves out the distance: an add-on's point that asked for none */
	public boolean noDistance() {
		return noDistance;
	}

	public void noDistance(boolean noDistance) {
		this.noDistance = noDistance;
	}

	/** @return whether the point's text is placed before every other but a shared one and always keeps it: an add-on's current target */
	public boolean labelFirst() {
		return rank == AddonWaypoints.Rank.TARGET;
	}

	/** @return whether the point's text is placed before every other, the current target's too, and never gives way: a shared rare mob's */
	public boolean labelAbove() {
		return rank == AddonWaypoints.Rank.SHARED;
	}

	/** @return the squared distance from a position to the middle of the block */
	public double distanceSq(double px, double py, double pz) {
		double dx = x + 0.5 - px;
		double dy = y + 0.5 - py;
		double dz = z + 0.5 - pz;
		return dx * dx + dy * dy + dz * dz;
	}

	/** @return "12, 140, -84" */
	public String coords() {
		return x + ", " + y + ", " + z;
	}

	public Waypoint copy() {
		Waypoint copy = new Waypoint(x, y, z, name);
		copy.rgb = rgb;
		copy.hidden = hidden;
		copy.noLabel = noLabel;
		copy.flat = flat;
		copy.wholeBlock = wholeBlock;
		copy.small = small;
		copy.flatBeam = flatBeam;
		copy.strong = strong;
		copy.faint = faint;
		copy.note = note;
		copy.rank = rank;
		copy.noDistance = noDistance;
		return copy;
	}
}
