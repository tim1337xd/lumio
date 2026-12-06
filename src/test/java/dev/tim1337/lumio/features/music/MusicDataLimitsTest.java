package dev.tim1337.lumio.features.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * Song data comes from outside: a player (or anything that plays media), and lyrics from a service where anyone may add some. Its texts and
 * line counts are bounded, numbers that are no times are skipped, and nothing of it throws.
 */
class MusicDataLimitsTest {
	@Test
	void aSongsTextsAreBounded() {
		String huge = "(".repeat(200_000);
		MusicService.Track track = new MusicService.Track(huge, huge, huge, 1000L, "https://x/" + huge, huge);
		assertTrue(track.title().length() <= MusicService.MOST_TRACK_CHARS && track.artist().length() <= MusicService.MOST_TRACK_CHARS
			&& track.album().length() <= MusicService.MOST_TRACK_CHARS && track.id().length() <= MusicService.MOST_TRACK_CHARS);
		assertTrue(track.artworkUrl().length() <= MusicService.MOST_ADDRESS_CHARS);
		MusicService.Track plain = new MusicService.Track("Song", "Artist", "", 1000L, "", "");
		assertEquals("Song", plain.title());
		assertEquals("", new MusicService.Track(null, null, null, 0L, null, null).title(), "nothing is no text");
	}

	@Test
	void lyricsHaveAtMostSoManyLines() {
		String many = "[00:01.00] la\n".repeat(200_000);
		assertTrue(MusicService.parseLyrics(many).size() <= MusicService.MOST_LYRIC_LINES);
		String stamps = "[0:0]".repeat(500_000) + " la";
		assertTrue(MusicService.parseLyrics(stamps).size() <= MusicService.MOST_LYRIC_LINES);
		String ttml = "<p begin=\"1s\" end=\"2s\">la</p>".repeat(100_000);
		assertTrue(MusicService.parseTtml(ttml).size() <= MusicService.MOST_LYRIC_LINES);
	}

	@Test
	void timesThatAreNoTimesAreSkipped() {
		List<MusicService.LyricLine> lines = MusicService.parseLyrics("[99999999999999999999:00.00] a\n[00:02.50] b\n[-1:00] c");
		assertEquals(1, lines.size(), "only the line with a time");
		assertEquals(2500L, lines.stream().filter(line -> line.text().equals("b")).findFirst().orElseThrow().timeMs());
		assertTrue(lines.stream().allMatch(line -> line.timeMs() >= 0));
	}

	@Test
	void anyTextParsesWithoutThrowingAndInTime() {
		Random random = new Random(1205L);
		String[] pieces = {"[", "]", ":", ".", "0", "9", "<p ", "</p>", "<span begin=\"", "\">", "</span>", "\n", "&amp;", "NaN", "Infinity", "1e999s"};
		assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
			for (int round = 0; round < 3_000; round++) {
				StringBuilder text = new StringBuilder();
				for (int i = random.nextInt(200); i > 0; i--) {
					text.append(pieces[random.nextInt(pieces.length)]);
				}
				MusicService.parseLyrics(text.toString());
				MusicService.parseTtml(text.toString());
			}
		});
	}

	@Test
	void aTokenNeverFollowsARedirect() throws Exception {
		java.util.concurrent.atomic.AtomicReference<String> reached = new java.util.concurrent.atomic.AtomicReference<>();
		com.sun.net.httpserver.HttpServer other = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
		other.createContext("/", exchange -> {
			reached.set(String.valueOf(exchange.getRequestHeaders().getFirst("apptoken")));
			exchange.sendResponseHeaders(200, -1);
			exchange.close();
		});
		com.sun.net.httpserver.HttpServer first = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
		first.createContext("/", exchange -> {
			exchange.getResponseHeaders().add("Location", "http://localhost:" + other.getAddress().getPort() + "/elsewhere");
			exchange.sendResponseHeaders(302, -1);
			exchange.close();
		});
		other.start();
		first.start();
		try {
			java.net.HttpURLConnection connection = MusicService.withCredentials("http://127.0.0.1:" + first.getAddress().getPort() + "/", 2000, 2000);
			connection.setRequestProperty("apptoken", "token");
			assertEquals(302, connection.getResponseCode());
			connection.disconnect();
			assertEquals(null, reached.get(), "the other place never got the token");
		} finally {
			first.stop(0);
			other.stop(0);
		}
	}

	@Test
	void aCoverRequestSaysOnlyLumio() throws Exception {
		java.util.concurrent.atomic.AtomicReference<String> agent = new java.util.concurrent.atomic.AtomicReference<>();
		com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			agent.set(exchange.getRequestHeaders().getFirst("User-Agent"));
			exchange.sendResponseHeaders(404, -1);
			exchange.close();
		});
		server.start();
		try {
			java.net.HttpURLConnection connection = MusicService.openCover("http://127.0.0.1:" + server.getAddress().getPort() + "/cover.jpg");
			assertEquals(404, connection.getResponseCode());
			connection.disconnect();
			assertEquals("Lumio (Minecraft mod)", agent.get(), "no Java version, nothing else");
		} finally {
			server.stop(0);
		}
	}
}
