package dev.tim1337.lumio.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.api.experimental.util.AddonUpdates;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The release check's updater test (2026-11-29): a game with the previous beta installed is offered the signed release jars of the new one, as
 * GitHub would list them, and takes them with every check the updater makes (size, SHA-256, the signature against the key built into Lumio,
 * fabric.mod.json), Lumio and the add-on together. Runs only when LUMIO_RELEASE_JARS names the folder of the signed jars and their .sig files
 * (with LUMIO_RELEASE_FROM and LUMIO_RELEASE_TO, such as 1.0.0-beta.2 and 1.0.0-beta.3); nothing is fetched or sent.
 */
@EnabledIfEnvironmentVariable(named = "LUMIO_RELEASE_JARS", matches = ".+")
class ReleaseJarsUpdateTest {
	/** The API of the installed previous beta: the add-on's new jar may need a newer one, which the new Lumio brings. */
	private static final String PREVIOUS_API = "1.31.0";

	@TempDir
	Path dir;

	@ParameterizedTest
	@ValueSource(strings = {"26.3", "26.2"})
	void thePreviousBetaTakesTheSignedReleaseJars(String minecraft) throws Exception {
		Path jars = Path.of(System.getenv("LUMIO_RELEASE_JARS"));
		String from = System.getenv().getOrDefault("LUMIO_RELEASE_FROM", "1.0.0-beta.2");
		String to = System.getenv().getOrDefault("LUMIO_RELEASE_TO", "1.0.0-beta.3");
		UpdaterTest.FakeEnv env = new UpdaterTest.FakeEnv(dir, ReleaseSignature.PUBLIC_KEY);
		env.minecraft = minecraft;
		env.api = PREVIOUS_API;
		env.versions.put("lumio", from);
		env.versions.put("lumio-skyblock", from);
		env.addons.add(new AddonUpdates.Source("lumio-skyblock", "tim1337xd", "lumio-skyblock", "lumio-skyblock"));
		Files.createDirectories(dir.resolve("mods"));
		Files.writeString(env.installedJar("lumio"), "old lumio");
		Files.writeString(env.installedJar("lumio-skyblock"), "old add-on");
		UpdaterTest.FakeHttp http = new UpdaterTest.FakeHttp();
		offer(http, jars, "lumio", "https://api.github.com/repos/tim1337xd/lumio/releases?per_page=20", to, minecraft);
		offer(http, jars, "lumio-skyblock", "https://api.github.com/repos/tim1337xd/lumio-skyblock/releases?per_page=20", to, minecraft);

		Updater updater = new Updater(env, http, () -> null);
		updater.check(true, false);
		assertEquals(2, updater.offers().size(), "Lumio and the add-on are offered: " + updater.problem());
		updater.update();
		assertEquals(Updater.Stage.READY, updater.stage(), updater.problem());
		List<String> plan = Files.readAllLines(dir.resolve("updates").resolve(SwapHelper.PLAN));
		assertEquals(2, plan.size(), "both jars are planned for the swap");
		for (String mod : List.of("lumio", "lumio-skyblock")) {
			String name = mod + "-" + to + "-" + minecraft + ".jar";
			Path downloaded = dir.resolve("updates").resolve(name);
			assertTrue(Files.exists(downloaded), name + " is downloaded");
			assertEquals(TestJars.sha256(Files.readAllBytes(jars.resolve(name))), TestJars.sha256(Files.readAllBytes(downloaded)), name + " unchanged");
		}
		updater.cancel();
	}

	/** One release as GitHub lists it: the signed jar for the Minecraft version and its signature, both from the folder. */
	private static void offer(UpdaterTest.FakeHttp http, Path jars, String mod, String list, String version, String minecraft) throws Exception {
		String repository = mod.equals("lumio") ? "Lumio" : "Lumio-SkyBlock";
		String name = mod + "-" + version + "-" + minecraft + ".jar";
		byte[] jar = Files.readAllBytes(jars.resolve(name));
		byte[] signature = Files.readAllBytes(jars.resolve(name + ".sig"));
		String tag = "v" + version;
		String base = "https://github.com/tim1337xd/" + repository + "/releases/download/" + tag + "/";
		String json = "[{\"tag_name\":\"" + tag + "\",\"prerelease\":true,\"html_url\":\"https://github.com/tim1337xd/" + repository + "/releases/tag/" + tag
			+ "\",\"body\":\"The release.\",\"assets\":[{\"name\":\"" + name + "\",\"size\":" + jar.length + ",\"browser_download_url\":\"" + base + name
			+ "\",\"digest\":\"sha256:" + TestJars.sha256(jar) + "\"},{\"name\":\"" + name + ".sig\",\"size\":" + signature.length
			+ ",\"browser_download_url\":\"" + base + name + ".sig\"}]}]";
		http.answers.put(list, json.getBytes(StandardCharsets.UTF_8));
		http.answers.put(base + name, jar);
		http.answers.put(base + name + ".sig", signature);
	}
}
