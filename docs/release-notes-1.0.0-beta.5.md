Hotfix: two crashes, inventory slots and typing fixed.
For Minecraft 26.2 and 26.3, with Fabric Loader 0.20.1 or newer.
Needs Fabric API and Java 25.

<img src="https://github.com/tim1337xd/Lumio/raw/v1.0.0-beta.5/docs/readme/release.png" alt="Lumio 1.0.0 Beta 5 · Minecraft 26.2 · 26.3 · Fabric · Java 25" width="100%">

## Download

| Minecraft | File | Needs |
|---|---|---|
| 26.3 | [lumio-1.0.0-beta.5-26.3.jar](https://github.com/tim1337xd/Lumio/releases/download/v1.0.0-beta.5/lumio-1.0.0-beta.5-26.3.jar) | Fabric API 0.165.0+26.3 |
| 26.2 | [lumio-1.0.0-beta.5-26.2.jar](https://github.com/tim1337xd/Lumio/releases/download/v1.0.0-beta.5/lumio-1.0.0-beta.5-26.2.jar) | Fabric API 0.161.0+26.2 |

Playing SkyBlock? Get the [Lumio: Hypixel SkyBlock](https://github.com/tim1337xd/Lumio-SkyBlock/releases/tag/v1.0.0-beta.5) add-on too.

## All changes

<details>
<summary><b>Fixed</b> 6</summary>

- The game no longer crashes when the first world you join is the Nether, the End or a lobby like them.
- The game no longer crashes when you join a world next to Polydium (26.3 with Vulkan), and Lumio's sky works there.
- The game starts again next to ImmediatelyFast 1.17.2.
- With the Inventory screen module off, your inventory's slots are in their usual places again.
- On 26.3 you can type a waypoint's name on its card and values in Customize Colored again.
- Zoomify's zoom works next to Lumio.

</details>

## Good to know

<details>
<summary><b>Minecraft 26.3 crashes while starting</b> · a Java option fixes it</summary>

Minecraft 26.3 can crash while starting on some PCs, also without Lumio: add `-XX:StackShadowPages=32` to the Java arguments in your launcher.

</details>

<details>
<summary><b>Check your download</b> · SHA-256 and signature</summary>

| File | SHA-256 |
|---|---|
| `lumio-1.0.0-beta.5-26.3.jar` | `72e4d4ba265be545812b9ffcc4d885e77af8765daa10a159708e3a30044f993c` |
| `lumio-1.0.0-beta.5-26.2.jar` | `a92cf5092437bdf0b48e5503705e409e43bd503cafa723b45983f43fdaaa7999` |

Each jar has its `.sig` beside it: the jar's Ed25519 signature, which Lumio's updater checks against the key built into Lumio before it installs an update.

</details>

**Full changelog:** [v1.0.0-beta.4...v1.0.0-beta.5](https://github.com/tim1337xd/Lumio/compare/v1.0.0-beta.4...v1.0.0-beta.5)
