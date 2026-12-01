<p align="center"><img src="docs/media/duke-line-cover.png" alt="Duke Line shows two deployment options for a Rocket Backpack target." width="960"></p>

<p align="center">
  <a href="https://github.com/EhosanurRahmanRomi/duke-line/releases/latest"><strong>Download for Android</strong></a>
  · <a href="#quick-start">Quick start</a>
  · <a href="docs/BUILD.md">Build from source</a>
</p>

# Duke Line

Tap a target on the village to get two suggested Dragon Duke deployment markers for Rocket Backpack. Both rings track the village as you pan and zoom and clear automatically.

<table>
<tr>
<td width="33%" align="center"><strong>Start a scan</strong></td>
<td width="33%" align="center"><strong>Customize appearance</strong></td>
<td width="33%" align="center"><strong>Adjust tracking and duration</strong></td>
</tr>
<tr>
<td align="center"><a href="docs/media/home.png"><img src="docs/media/home.png" alt="Duke Line home with the floating circle, practice and settings controls" width="242"></a></td>
<td align="center"><a href="docs/media/settings.png"><img src="docs/media/settings.png" alt="Guide settings with a live preview, color swatches and appearance controls" width="242"></a></td>
<td align="center"><a href="docs/media/tracking-settings.png"><img src="docs/media/tracking-settings.png" alt="Tracking quality, duration and floating-circle size in Guide settings" width="242"></a></td>
</tr>
</table>

## Install

1. Open the [latest release](https://github.com/EhosanurRahmanRomi/duke-line/releases/latest) and download the **ARM64 APK**. Use the **Universal APK** if you need a 32-bit ARM or x86 build.
2. Open the APK on Android and follow the installer. If Android asks whether your browser or file manager may install apps, follow its prompt for that app.
3. Open **Duke Line**, then tap **Enable floating circle** and approve the Android overlay and screen-capture prompts.

Requires Android 8.0 or newer. The release includes SHA-256 checksums for both APKs.

## Quick start

1. Open a village in landscape with enough of the field visible to establish its center.
2. Tap the floating circle, then the ground tile you want the Duke to cross.
3. Choose either of the two opposite drop rings. The game receives your next touch. Activate the Backpack before the Duke moves away from the drop tile.

The detector estimates the ground center using the opposing 9 and 3 o’clock corners and checks their surrounding terrain. If the app cannot resolve the corners, hold the floating circle, tap **Set corners**, and mark the left and right corners of the ground grid before tapping the target. The game determines legal deployment tiles and the actual flight.

## Guide settings

Open **Guide settings** in the app or hold the floating circle and tap **Settings**. The live preview updates with your choices.

| Setting | Options |
| --- | --- |
| Appearance | Color presets or custom HEX, ring thickness, opacity, smooth edges |
| Sizes | Drop-marker diameter and floating-circle size |
| Tracking quality | Economy, Balanced or High |
| Guide duration | 5–30 seconds, with 15 seconds as the default |

**Try a practice target** opens the original demo board without screen-capture permission.

<a href="docs/media/practice.png"><img src="docs/media/practice.png" alt="Opposite deployment rings on the original Duke Line practice board" width="840"></a>

## Privacy and support

Image analysis runs on the device. The APK requests screen capture and display-over-apps access. The app sends no screen data over the network. Read the [privacy details](docs/PRIVACY.md) or [report a problem](https://github.com/EhosanurRahmanRomi/duke-line/issues). For detection reports, include your Android version, app version, and what the guide displayed.

Duke Line is an unofficial companion project. Clash of Clans and Dragon Duke belong to Supercell. Review Supercell’s rules for third-party software before using an overlay in play. [Supercell Safe and Fair Play](https://supercell.com/en/safe-and-fair-play/)
