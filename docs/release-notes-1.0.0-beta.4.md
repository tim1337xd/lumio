Fourth beta: steadier glass, other mods' menus left alone.
For Minecraft 26.2 and 26.3, with Fabric Loader 0.20.1 or newer.
Needs Fabric API and Java 25.

<img src="https://github.com/tim1337xd/Lumio/raw/v1.0.0-beta.4/docs/readme/release.png" alt="Lumio 1.0.0 Beta 4 · Minecraft 26.2 · 26.3 · Fabric · Java 25" width="100%">

## Download

| Minecraft | File | Needs |
|---|---|---|
| 26.3 | [lumio-1.0.0-beta.4-26.3.jar](https://github.com/tim1337xd/Lumio/releases/download/v1.0.0-beta.4/lumio-1.0.0-beta.4-26.3.jar) | Fabric API 0.165.0+26.3 |
| 26.2 | [lumio-1.0.0-beta.4-26.2.jar](https://github.com/tim1337xd/Lumio/releases/download/v1.0.0-beta.4/lumio-1.0.0-beta.4-26.2.jar) | Fabric API 0.161.0+26.2 |

Playing SkyBlock? Get the [Lumio: Hypixel SkyBlock](https://github.com/tim1337xd/Lumio-SkyBlock/releases/tag/v1.0.0-beta.4) add-on too.

## All changes

<details>
<summary><b>Changed</b> 2</summary>

- Better performance with the inventory or a menu open.
- Another mod's or a resource pack's main menu is left as it is.

</details>

<details>
<summary><b>Fixed</b> 2</summary>

- Panel and menu backgrounds no longer flicker or go missing on some graphics cards and next to mods that cache the HUD.
- Buttons in other mods' menus no longer lose their text.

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
| `lumio-1.0.0-beta.4-26.3.jar` | `b7c2bbe7253201d2813466270356db8ad74a38e26a2a417c7b5d7e8ae6e79667` |
| `lumio-1.0.0-beta.4-26.2.jar` | `4e6f0a070a2933f5a945d6b5d1ba57bf4037800ddf70131fdc5c042ffe9a57af` |

Each jar has its `.sig` beside it: the jar's Ed25519 signature, which Lumio's updater checks against the key built into Lumio before it installs an update.

</details>

**Full changelog:** [v1.0.0-beta.3...v1.0.0-beta.4](https://github.com/tim1337xd/Lumio/compare/v1.0.0-beta.3...v1.0.0-beta.4)
