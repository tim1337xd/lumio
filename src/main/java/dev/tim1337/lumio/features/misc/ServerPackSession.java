package dev.tim1337.lumio.features.misc;

import net.minecraft.client.resources.server.PackReloadConfig;

import java.util.List;

/**
 * What Keep server resource packs knows of the current connection, without the game: which packs the resources hold, where they came from, and
 * whether they are kept after the player left their server. {@link KeepServerPacksFeature} feeds it the game's events and does what it decides;
 * the unit tests replay recorded sequences of pack packets on it.
 */
final class ServerPackSession {
	/** The server packs the game's resources hold, as the game lists them; null when that is unknown (after a failed load), then nothing is left out. */
	private List<PackReloadConfig.IdAndPath> loaded = List.of();
	/** The address of the server the loaded packs came from, or null. */
	private String loadedFrom;
	/** Whether the packs of a server the player left were kept loaded instead of being removed. */
	private boolean kept;
	/** From leaving a server until the next server is joined or a world loads: the removal of the packs is left out. */
	private boolean leaving;
	/**
	 * From the start of a server's configuration until its end. A network (Hypixel) moves the player to another of its servers with a new
	 * configuration on the same connection, and removes all its packs there: going to a lobby without a pack is then like leaving, the packs are kept
	 * until the configuration ends, and stay when it is the same server address.
	 */
	private boolean configuring;
	/** Whether the server being joined asked for its packs already: then they are on their way, and kept packs are not removed before them. */
	private boolean requestedSinceJoin;
	/** The address of the server being joined or played on, from the start of its configuration, or null in a world of the player's own. */
	private String joined;

	/**
	 * The game is about to reload its resources for the server packs it lists.
	 *
	 * @param enabled       whether the feature is on
	 * @param reloadRunning whether a reload of the game's is still running
	 * @return whether the reload is left out; when not, the requested packs are what the resources hold from now on
	 */
	boolean request(List<PackReloadConfig.IdAndPath> requested, boolean enabled, boolean reloadRunning) {
		boolean removedInConfiguration = configuring && requested.isEmpty();
		if (!leaving && !removedInConfiguration) {
			requestedSinceJoin = true;
		}
		if (enabled && ServerPackMemory.skip(requested, loaded, leaving || removedInConfiguration, reloadRunning)) {
			kept = (leaving || removedInConfiguration) && !loaded.isEmpty();
			return true;
		}
		loaded = List.copyOf(requested);
		kept = false;
		loadedFrom = requested.isEmpty() ? null : joined;
		return false;
	}

	/** The player left the server: until the next server or world, the removal of its packs is left out. */
	void leaving() {
		leaving = true;
		configuring = false;
		requestedSinceJoin = false;
	}

	/** A server is being joined, or the network moves the player to another of its servers: its configuration starts. */
	void joining(String address) {
		joined = address;
		leaving = false;
		configuring = true;
		requestedSinceJoin = false;
	}

	/**
	 * The configuration of a server ended.
	 *
	 * @param enabled        whether the feature is on
	 * @param packsTurnedOff whether the player turned this server's packs off
	 * @return whether the kept packs must be removed now: they came from another server, or the player turned this one's off, and it did not ask
	 *         for its own packs
	 */
	boolean configurationFinished(boolean enabled, boolean packsTurnedOff) {
		configuring = false;
		if (kept && !requestedSinceJoin && (!enabled || joined == null || !joined.equals(loadedFrom) || packsTurnedOff)) {
			kept = false;
			return true;
		}
		return false;
	}

	/** @return whether kept packs of a server must be removed, because a world of the player's own is loading */
	boolean worldLoading() {
		leaving = false;
		configuring = false;
		joined = null;
		boolean remove = kept;
		kept = false;
		return remove;
	}

	/** A load of server packs failed and the game recovered without some of them: what the resources hold is unknown until the next load. */
	void loadFailed() {
		loaded = null;
		kept = false;
	}

	/** The saved packs of a server were loaded with the game's start: as after leaving that server, they are kept, and stay for it. */
	void restored(List<PackReloadConfig.IdAndPath> packs, String server) {
		loaded = List.copyOf(packs);
		loadedFrom = server;
		kept = true;
		leaving = true;
	}

	/** @return the server packs the resources hold, or null when unknown */
	List<PackReloadConfig.IdAndPath> loaded() {
		return loaded;
	}

	/** @return the address of the server the loaded packs came from, or null */
	String loadedFrom() {
		return loadedFrom;
	}

	/** @return whether the player left the server, or is moved to another of a network's, and the removal of the packs is left out */
	boolean isLeaving(List<PackReloadConfig.IdAndPath> requested) {
		return leaving || configuring && requested.isEmpty();
	}
}
