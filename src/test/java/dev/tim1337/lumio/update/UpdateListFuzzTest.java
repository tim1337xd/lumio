package dev.tim1337.lumio.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * The list of releases is data from the network: whatever it holds (broken JSON, wrong types, huge or deep values, numbers that are no numbers,
 * any bytes), parsing never throws, keeps every text bounded, and the release picked is never older, never from elsewhere, never named by the
 * answer. Redirects go nowhere but GitHub's hosts over HTTPS.
 */
class UpdateListFuzzTest {
	private static final LumioVersion INSTALLED = LumioVersion.parse("1.0.0-beta.2");
	private static final Pattern OUR_NAME = Pattern.compile("lumio-\\d{1,4}\\.\\d{1,4}\\.\\d{1,4}(-alpha|-beta\\.\\d{1,4})?-26\\.3\\.jar");
	private static final String GOOD = "[{\"tag_name\":\"v1.0.0-beta.3\",\"prerelease\":true,\"draft\":false,\"html_url\":\"https://github.com/tim1337xd/lumio/releases/tag/v1.0.0-beta.3\","
		+ "\"body\":\"- fix(Sky): x\",\"assets\":[{\"name\":\"lumio-1.0.0-beta.3-26.3.jar\",\"size\":100,\"browser_download_url\":"
		+ "\"https://github.com/tim1337xd/lumio/releases/download/v1.0.0-beta.3/lumio-1.0.0-beta.3-26.3.jar\",\"digest\":\"sha256:" + "0".repeat(64) + "\"},"
		+ "{\"name\":\"lumio-1.0.0-beta.3-26.3.jar.sig\",\"size\":88,\"browser_download_url\":"
		+ "\"https://github.com/tim1337xd/lumio/releases/download/v1.0.0-beta.3/lumio-1.0.0-beta.3-26.3.jar.sig\"}]}]";
	private static final String[] PIECES = {"{", "}", "[", "]", ",", ":", "\"", "\\", "null", "true", "false", "-1", "1e999", "NaN", "Infinity",
		"9223372036854775808", "\"tag_name\"", "\"assets\"", "\"size\"", "\"name\"", "\"browser_download_url\"", "\"v99.0.0\"", "\"..\"", "\"/\"",
		"\"http://example.com/x.jar\"", "\"\u0000\"", "\"\uD800\"", "\"lumio-0.0.1-26.3.jar\""};

	@Test
	void theGoodListStillGivesItsRelease() {
		ReleasePicker.Pick pick = pick(GOOD);
		assertEquals("lumio-1.0.0-beta.3-26.3.jar", pick.asset().name());
	}

	@Test
	void anyMutationOfTheListParsesSafely() {
		Random random = new Random(20261205L);
		for (int round = 0; round < 20_000; round++) {
			String text = mutate(GOOD, random);
			checked(text);
		}
	}

	@Test
	void anyBytesParseSafely() {
		Random random = new Random(1205L);
		for (int round = 0; round < 5_000; round++) {
			byte[] bytes = new byte[random.nextInt(512)];
			random.nextBytes(bytes);
			checked(new String(bytes, StandardCharsets.UTF_8));
		}
	}

	@Test
	void hugeDeepAndManyAreBounded() {
		checked("[".repeat(100_000));
		checked("[" + "{\"a\":".repeat(50_000) + "1" + "}".repeat(50_000) + "]");
		String longText = "x".repeat(1_000_000);
		List<GitHubRelease> releases = GitHubRelease.parseList("[{\"tag_name\":\"" + longText + "\",\"body\":\"" + longText + "\",\"html_url\":\"" + longText
			+ "\",\"assets\":[{\"name\":\"" + longText + "\",\"size\":1,\"browser_download_url\":\"" + longText + "\",\"digest\":\"" + longText + "\"}]}]");
		assertEquals(1, releases.size());
		assertTrue(releases.getFirst().tag().length() <= 256 && releases.getFirst().notes().length() <= 4_000 && releases.getFirst().page().length() <= 1024);
		StringBuilder many = new StringBuilder("[");
		for (int i = 0; i < 10_000; i++) {
			many.append(i > 0 ? "," : "").append("{\"tag_name\":\"v1.0.").append(i % 9_999).append("\",\"assets\":[")
				.append("{\"name\":\"a\",\"size\":1,\"browser_download_url\":\"b\"},".repeat(50)).append("{}]}");
		}
		List<GitHubRelease> parsed = GitHubRelease.parseList(many.append(']').toString());
		assertTrue(parsed.size() <= 30);
		parsed.forEach(release -> assertTrue(release.assets().size() <= 20));
	}

	@Test
	void sizesThatAreNoSizesAreLeftOut() {
		for (String size : List.of("-1", "0", "1e999", "\"many\"", "null", "9223372036854775807", "67108865", "[1]")) {
			List<GitHubRelease> releases = GitHubRelease.parseList(GOOD.replace("\"size\":100", "\"size\":" + size));
			assertNull(ReleasePicker.pick(releases, INSTALLED, UpdateSources.LUMIO, "26.3", null, null), size);
		}
	}

	@Test
	void aLowerOrTheSameVersionIsNeverOffered() {
		for (String tag : List.of("v1.0.0-beta.2", "v1.0.0-beta.1", "v1.0.0-alpha", "v0.9.9", "v1.0.0-beta.2+mc26.3", "v1.0.0-alpha+build.99")) {
			String list = GOOD.replace("1.0.0-beta.3", tag.substring(1).replace("+mc26.3", "").replace("+build.99", "")).replace("\"v" + tag.substring(1)
				.replace("+mc26.3", "").replace("+build.99", "") + "\"", "\"" + tag + "\"");
			assertNull(pick(list), tag);
		}
	}

	@Test
	void theFileNameIsAlwaysOursWhateverTheAnswerNames() {
		for (String name : List.of("../../mods/x.jar", "/etc/x.jar", "C:\\x.jar", "lumio-1.0.0-beta.3-26.3.jar/../../x", "con.jar", "lumio-1.0.0-beta.3-26.3.jar\u0000.txt")) {
			String list = GOOD.replace("\"name\":\"lumio-1.0.0-beta.3-26.3.jar\"", "\"name\":\"" + name.replace("\\", "\\\\") + "\"");
			assertNull(pick(list), name);
		}
		ReleasePicker.Pick pick = pick(GOOD);
		assertTrue(OUR_NAME.matcher(ReleasePicker.fileName(UpdateSources.LUMIO, pick.version(), "26.3")).matches());
	}

	@Test
	void aRedirectWithoutOrWithABrokenPlaceIsRefused() {
		URI start = URI.create("https://github.com/tim1337xd/lumio/releases/download/v1/x.jar");
		for (String location : new String[] {null, "https://exa mple.com/x", "https://user@release-assets.githubusercontent.com/x",
			"https://release-assets.githubusercontent.com:8443/x", "ftp://release-assets.githubusercontent.com/x", "file:///x.jar", "//evil.example/x",
			"https://api.github.com/repos/tim1337xd/lumio/releases", "jar:https://release-assets.githubusercontent.com/x!/y"}) {
			List<URI> opened = new ArrayList<>();
			UpdateHttp.Opener opener = (uri, headers) -> {
				opened.add(uri);
				return opened.size() == 1 ? new UpdateHttp.Hop(302, location, null, null) : new UpdateHttp.Hop(200, null, "", null);
			};
			assertThrows(Exception.class, () -> UpdateHttp.follow(start, Map.of(), opener, null), String.valueOf(location));
			assertEquals(1, opened.size(), String.valueOf(location));
		}
	}

	@Test
	void theTestServerNeverWidensAReleasesHosts() {
		assertNull(UpdateSources.testServer(true, "http://127.0.0.1:1"));
		assertNull(UpdateSources.testServer(false, "http://127.0.0.1.example.com:1"), "only this computer");
		assertNull(UpdateSources.testServer(false, "http://localhost.example.com:1"));
	}

	/** Parsing and picking must never throw; whatever is picked is newer, from Lumio's repository, with our own file name. */
	private static void checked(String text) {
		List<GitHubRelease> releases = GitHubRelease.parseList(text);
		assertTrue(releases.size() <= 30);
		for (GitHubRelease release : releases) {
			assertTrue(release.tag().length() <= 256 && release.notes().length() <= 4_000 && release.assets().size() <= 20);
			release.firstLines(3);
		}
		ReleasePicker.Pick pick = ReleasePicker.pick(releases, INSTALLED, UpdateSources.LUMIO, "26.3", null, null);
		if (pick != null) {
			assertTrue(pick.version().compareTo(INSTALLED) > 0, text);
			assertTrue(UpdateSources.LUMIO.ownsDownload(pick.asset().url()) && UpdateSources.LUMIO.ownsDownload(pick.signature().url()), text);
			assertTrue(pick.asset().size() > 0 && pick.asset().size() <= GitHubRelease.MOST_ASSET_BYTES, text);
			assertTrue(OUR_NAME.matcher(ReleasePicker.fileName(UpdateSources.LUMIO, pick.version(), "26.3")).matches(), text);
			assertTrue(UpdateHttp.allowed(URI.create(pick.asset().url()), true), text);
		}
	}

	private static ReleasePicker.Pick pick(String list) {
		return ReleasePicker.pick(GitHubRelease.parseList(list), INSTALLED, UpdateSources.LUMIO, "26.3", null, null);
	}

	/** @return the text with a few random cuts, repeats and pieces put in */
	private static String mutate(String text, Random random) {
		StringBuilder out = new StringBuilder(text);
		int changes = 1 + random.nextInt(4);
		for (int i = 0; i < changes && !out.isEmpty(); i++) {
			int at = random.nextInt(out.length());
			switch (random.nextInt(4)) {
				case 0 -> out.delete(at, Math.min(out.length(), at + 1 + random.nextInt(20)));
				case 1 -> out.insert(at, PIECES[random.nextInt(PIECES.length)]);
				case 2 -> out.setCharAt(at, (char) random.nextInt(0x3000));
				default -> {
					int end = Math.min(out.length(), at + 1 + random.nextInt(40));
					out.insert(end, out.substring(at, end));
				}
			}
		}
		return out.toString();
	}
}
