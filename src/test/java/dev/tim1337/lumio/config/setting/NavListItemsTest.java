package dev.tim1337.lumio.config.setting;

import net.minecraft.network.chat.Component;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The rows of an overview that show: the same as filtering them, and the list taken before kept while they stay the same. */
class NavListItemsTest {
	private final boolean[] shown = {true, false, true};

	private NavListSetting overview() {
		List<NavListSetting.Item> items = List.of(item("a", 0), item("b", 1), item("c", 2));
		return new NavListSetting("overview", Component.literal("Overview"), items, null);
	}

	private NavListSetting.Item item(String title, int index) {
		return new NavListSetting.Item("icon", 0, title, () -> "", null, () -> { }, () -> shown[index]);
	}

	private static List<String> titles(List<NavListSetting.Item> items) {
		return items.stream().map(NavListSetting.Item::title).toList();
	}

	@Test
	void onlyTheShownRowsInOrder() {
		NavListSetting overview = overview();
		assertEquals(List.of("a", "c"), titles(overview.items()));
		assertEquals(List.of("a", "c"), titles(overview.items(null)));
	}

	@Test
	void theListBeforeIsKeptWhileTheRowsStay() {
		NavListSetting overview = overview();
		List<NavListSetting.Item> before = overview.items(null);
		assertSame(before, overview.items(before));
		assertSame(before, overview.items(before));
	}

	@Test
	void aNewListWhenARowComesOrGoes() {
		NavListSetting overview = overview();
		List<NavListSetting.Item> before = overview.items(null);
		shown[1] = true;
		List<NavListSetting.Item> more = overview.items(before);
		assertNotSame(before, more);
		assertEquals(List.of("a", "b", "c"), titles(more));
		shown[0] = false;
		shown[1] = false;
		List<NavListSetting.Item> fewer = overview.items(more);
		assertEquals(List.of("c"), titles(fewer));
		// the same number of rows, but another one
		shown[0] = true;
		shown[2] = false;
		List<NavListSetting.Item> other = overview.items(overview.items(null));
		assertEquals(List.of("a"), titles(other));
		assertNotSame(fewer, overview.items(fewer));
	}

	@Test
	void theRowsCannotBeChanged() {
		List<NavListSetting.Item> items = overview().items(null);
		assertThrows(UnsupportedOperationException.class, () -> items.add(items.getFirst()));
	}
}
