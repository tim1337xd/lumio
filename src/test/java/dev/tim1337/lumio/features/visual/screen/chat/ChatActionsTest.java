package dev.tim1337.lumio.features.visual.screen.chat;

import net.minecraft.network.chat.Component;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** A line's word to click belongs to the line Lumio posted itself: a line from elsewhere with the same text has none. */
class ChatActionsTest {
	@Test
	void theActionBelongsToThePostedLineNotToItsText() {
		Component posted = Component.literal("[Lumio] Something happened. Undo");
		ChatActions.remember(posted, "Undo", () -> {
		});
		assertNotNull(ChatActions.of(posted));
		assertNotNull(ChatActions.of(Component.empty().append(posted).append(Component.literal(" (x2)"))), "the line with its repeat count");
		assertNull(ChatActions.of(Component.literal("[Lumio] Something happened. Undo")), "the same text from the server");
		assertNull(ChatActions.of(Component.empty().append(Component.literal("[Lumio] Something happened. Undo"))));
		assertNull(ChatActions.of(null));
	}
}
