# Pulse Multiplatform

<img src="docs/banners/hero.jpg" alt="Pulse Multiplatform">

**[Website](https://abolfazlrezaee.github.io/Pulse-MultiPlatform/)** · **[Screenshots](SCREENSHOTS.md)**

An in-app network inspector for Kotlin Multiplatform: requests, responses, streams (SSE, WebSocket, Socket.IO, MQTT) and logs, with search, filters, export (cURL, HAR, HTML, PDF, Pulse archive) and remote logging to Pulse Pro.

It is a Kotlin Multiplatform port of [Pulse](https://github.com/kean/Pulse) by Alexander Grebenyuk. See `LICENSE-Pulse.txt`. The LZFSE/LZVN compression follows the format of Apple's `lzfse`; see `LICENSE-lzfse.txt`.

See [screenshots of every platform](SCREENSHOTS.md).

## Platforms

| Platform | Target |
|---|---|
| Android | minSdk 24 |
| iOS | `iosArm64`, `iosSimulatorArm64` |
| macOS, Linux, Windows | JVM desktop, Java 17 or newer |

Built with Kotlin 2.5.0 and Compose Multiplatform 1.13.0.

## Install

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

Modules: `pulse`, `pulse-noop`, `pulse-core`, `pulse-capture`, `pulse-remote`, `pulse-ui`, `pulse-sample`. Most apps need only `pulse`, or `pulse-noop` for release builds.

```
com.github.AbolfaZlRezaEe.Pulse-MultiPlatform:<module>:1.1.0
```

### Debug and release

`pulse-noop` has the same entry points and does nothing. Never put both on one classpath.

Android app:

```kotlin
dependencies {
    debugImplementation("com.github.AbolfaZlRezaEe.Pulse-MultiPlatform:pulse:1.1.0")
    releaseImplementation("com.github.AbolfaZlRezaEe.Pulse-MultiPlatform:pulse-noop:1.1.0")
}
```

Kotlin Multiplatform module (iOS and desktop have no build types, so choose with a property):

```kotlin
val pulse = if (providers.gradleProperty("pulse").orNull == "true") "pulse" else "pulse-noop"

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.github.AbolfaZlRezaEe.Pulse-MultiPlatform:$pulse:1.1.0")
        }
    }
}
```

`PulseWindow`, `pulseViewController`, `PulseScreen`, `addPulse`, `Pulse.log` and the recording APIs exist in both. `Pulse.store`, `Pulse.recorder`, `Pulse.remoteLogger`, `Pulse.platform` and `Pulse.delegate` exist only in `pulse`.

## Usage

### Common

```kotlin
Pulse.log(
    level = LogLevel.ERROR,
    label = "Auth",
    message = "Token refresh failed",
    throwable = error,
)

Pulse.reportDecodingFailure(method = "GET", url = url, cause = error)

Pulse.ignoredCallSitePackages = setOf("com.example.logger")
```

`ignoredCallSitePackages` skips your logging wrapper when Pulse works out where a message came from. Pass the wrapper's `Throwable()` as `callSite`.

Show the inspector anywhere in Compose with `PulseScreen(onClose = { })`.

### Redaction

Common sensitive headers and fields, URL credentials, emails, JWTs and bearer tokens are hidden by default. Add your own rules before or after `Pulse.start()`:

```kotlin
Pulse.redactionRules = RedactionRules(
    headers = setOf("X-Device-Id"),
    fields = setOf("iban"),
    patterns = listOf(Regex("ORD-\\d+")),
    builtInPatterns = false,
)
```

`headers` are header names. `fields` are query, body and metadata names, also matched as `name=value` in log text. Names ignore case, `-` and `_`. `patterns` are masked in URLs, header values, bodies, stream events, logs and crashes. Set `builtInHeaders`, `builtInFields` or `builtInPatterns` to `false` to turn a built-in group off and replace it with yours. Rules apply to what is recorded after you set them, and exports contain only what was recorded.

### Android

Pulse starts by itself and adds a notification and a launcher shortcut.

```kotlin
val client = OkHttpClient.Builder()
    .addPulse()
    .build()
```

With Ktor, pass that client to the OkHttp engine:

```kotlin
HttpClient(OkHttp) {
    engine { preconfigured = client }
}
```

### Desktop

```kotlin
fun main() {
    PulseDesktop.applicationName = "My App"
    Pulse.start()

    application {
        var isPulseVisible by remember { mutableStateOf(true) }
        PulseWindow(isVisible = isPulseVisible, onCloseRequest = { isPulseVisible = false })
    }
}
```

Set `PulseDesktop.applicationName` or `PulseDesktop.directory` before `Pulse.start()`. The default storage is `~/Library/Caches/<name>/pulse` on macOS, `$XDG_CACHE_HOME/<name>/pulse` on Linux and `%LOCALAPPDATA%\<name>\Cache\pulse` on Windows. Use `addPulse()` on your OkHttp client as on Android.

### iOS

Export the library from your shared framework:

```kotlin
val pulseModules = if (pulse == "pulse") listOf("pulse", "pulse-core", "pulse-capture") else listOf("pulse-noop")

listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
        pulseModules.forEach { module ->
            export("com.github.AbolfaZlRezaEe.Pulse-MultiPlatform:$module:1.1.0")
        }
    }
}

sourceSets.commonMain.dependencies {
    pulseModules.forEach { module ->
        api("com.github.AbolfaZlRezaEe.Pulse-MultiPlatform:$module:1.1.0")
    }
}
```

`pulse` is the variable from the Debug and release snippet above. Exporting `pulse-core` and `pulse-capture` keeps the Swift type names the same as in `pulse-noop`.

Then from Swift (`Shared` is your framework name):

```swift
import Shared
import SwiftUI

Pulse.shared.start()

struct PulseView: UIViewControllerRepresentable {
    let onClose: () -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        PulseViewControllerKt.pulseViewController(onClose: onClose)
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
```

Report `URLSession` traffic through `IosNetworkCapture`:

```swift
let id = IosNetworkCapture.shared.start(
    url: request.url?.absoluteString ?? "",
    method: request.httpMethod ?? "GET",
    headers: request.allHTTPHeaderFields ?? [:],
    taskType: "DATA"
)
```

Finish it with `IosNetworkCapture.shared.complete(id:...)`. Use `eventStream(id:statusCode:headers:)` and `webSocket(id:url:)` for streams. Add `NSLocalNetworkUsageDescription` and `NSBonjourServices` (`_pulse._tcp`) to `Info.plist` for remote logging.

## Sample

```
./gradlew :pulse-sample:run
```

`pulse-demo-android` is a demo app for Android (`./gradlew :pulse-demo-android:assembleDebug`). `pulse-demo-ios/PulseDemo.xcodeproj` is a demo app for the iOS simulator. Neither is published.

## License

MIT. See `LICENSE`. The original Pulse is MIT licensed, see `LICENSE-Pulse.txt`.
