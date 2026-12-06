package dev.tim1337.lumio.features.visual.screen.chat;

import dev.tim1337.lumio.api.LumioChat;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Lines of Lumio's own that end in a word to click, such as "Undo": the click is handled here, on this client, and never becomes a command or a
 * packet. Only the last few lines keep their action.
 */
public final class ChatActions {
	private static final int KEPT = 16;
	private static final Deque<Action> RECENT = new ArrayDeque<>();

	/**
	 * The line as posted, the word at its end that can be clicked, and what the click does. The line is known by itself, never by its text: a
	 * line from the server or another player that reads the same has no action.
	 */
	public record Action(Component line, String word, Runnable run) {
	}

	private ChatActions() {
	}

	/** Posts a Lumio line ("[Lumio] ...") that ends in a word to click, underlined in the accent. */
	public static void post(Component message, String word, int accentRgb, Runnable action) {
		MutableComponent body = Component.empty().append(message).append(" ")
			.append(Component.literal(word).withStyle(style -> style.withColor(accentRgb).withUnderlined(true)));
		Component line = LumioChat.prefixed(body);
		remember(line, word, action);
		Minecraft client = Minecraft.getInstance();
		client.execute(() -> {
			if (client.player != null) {
				client.player.sendSystemMessage(line);
			}
		});
	}

	/** Keeps a line's action, for the line itself. */
	static void remember(Component line, String word, Runnable action) {
		synchronized (RECENT) {
			if (RECENT.size() >= KEPT) {
				RECENT.removeFirst();
			}
			RECENT.addLast(new Action(line, word, action));
		}
	}

	/**
	 * @param content a line of the chat as it is kept: the posted line itself, or, when it repeats, the chat's line made of it and its count
	 * @return the action of the line, or null
	 */
	public static Action of(Component content) {
		if (content == null) {
			return null;
		}
		Component first = content.getSiblings().isEmpty() ? null : content.getSiblings().getFirst();
		synchronized (RECENT) {
			for (Action action : RECENT) {
				if (action.line() == content || action.line() == first) {
					return action;
				}
			}
		}
		return null;
	}

	/** Forgets an action once it ran, so a second click does nothing. */
	public static void used(Action action) {
		synchronized (RECENT) {
			RECENT.remove(action);
		}
	}
}
