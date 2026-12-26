# Pulsios

<img src="docs/banners/hero.jpg" alt="Pulsios">

**[Website](https://abolfazlrezaee.github.io/Pulsios/)** · **[Screenshots](SCREENSHOTS.md)**

An in-app network inspector for Kotlin Multiplatform: requests, responses, streams (SSE, WebSocket, Socket.IO, MQTT) and logs, with search, filters, export (cURL, HAR, HTML, PDF, Pulse archive) and remote logging to Pulse Pro. A [desktop viewer](#desktop-viewer-and-session-files) shows the logs of your phone on your computer.

It is a Kotlin Multiplatform port of [Pulse](https://github.com/kean/Pulse) by Alexander Grebenyuk. See `LICENSE-Pulse.txt`. The LZFSE/LZVN compression follows the format of Apple's `lzfse`; see `LICENSE-lzfse.txt`.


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

Modules: `pulsios`, `pulsios-noop`, `pulsios-ktor`, `pulsios-ktor-noop`. Most apps need only `pulsios`, or `pulsios-noop` for release builds. Add `pulsios-ktor`, or `pulsios-ktor-noop` for release builds, to record Ktor clients. `pulsios` and `pulsios-noop` do not depend on Ktor.

```
com.github.AbolfaZlRezaEe.Pulsios:<module>:1.0.0
```

### Debug and release

`pulsios-noop` and `pulsios-ktor-noop` have the same entry points and do nothing. Never put a module and its `noop` on one classpath.

Android app:

```kotlin
dependencies {
    debugImplementation("com.github.AbolfaZlRezaEe.Pulsios:pulsios:1.0.0")
    releaseImplementation("com.github.AbolfaZlRezaEe.Pulsios:pulsios-noop:1.0.0")

    debugImplementation("com.github.AbolfaZlRezaEe.Pulsios:pulsios-ktor:1.0.0")
    releaseImplementation("com.github.AbolfaZlRezaEe.Pulsios:pulsios-ktor-noop:1.0.0")
}
```

Kotlin Multiplatform module (iOS and desktop have no build types, so choose with a property):

```kotlin
val isPulsiosEnabled = providers.gradleProperty("pulsios").orNull == "true"
val pulsios = if (isPulsiosEnabled) "pulsios" else "pulsios-noop"
val pulsiosKtor = if (isPulsiosEnabled) "pulsios-ktor" else "pulsios-ktor-noop"

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.github.AbolfaZlRezaEe.Pulsios:$pulsios:1.0.0")
            implementation("com.github.AbolfaZlRezaEe.Pulsios:$pulsiosKtor:1.0.0")
        }
    }
}
```

The public API has KDoc, and every published target ships a sources jar, so your IDE shows the docs in quick documentation.

`PulsiosWindow`, `pulsiosViewController`, `PulsiosScreen`, `addPulsios`, `PulsiosKtor`, `IosUrlSessionCapture`, `Pulsios.log`, `Pulsios.isStarted` and the recording APIs exist in both. `Pulsios.delegate` exists only in `pulsios`.

Whatever is marked `@InternalPulsiosApi`, such as `Pulsios.store` and `Pulsios.recorder`, is public only for the other Pulsios modules. It can change in any release, so do not use it.

## Usage

There is nothing to start. Pulsios starts itself, once and thread safely, the first time you use any of these: `addPulsios()`, `pulsiosInterceptor()`, `install(PulsiosKtor)`, `IosUrlSessionCapture.install`, `IosNetworkCapture.start`, `Pulsios.log`, `Pulsios.reportDecodingFailure`, `Pulsios.recordSocketIo`, `Pulsios.recordMqtt`, or when the inspector is opened. On Android it also starts with your app, and processes without a `Context` record nothing.

`Pulsios.start()` is optional. Call it to record crashes and remote logging from launch, before the first use.

### Common

```kotlin
Pulsios.log(
    level = LogLevel.ERROR,
    label = "Auth",
    message = "Token refresh failed",
    throwable = error,
)

Pulsios.reportDecodingFailure(method = "GET", url = url, cause = error)

Pulsios.ignoredCallSitePackages = setOf("com.example.logger")
```

With a `throwable`, the entry holds the message followed by the stack trace.

`ignoredCallSitePackages` skips your logging wrapper when Pulsios works out where a message came from. Pass the wrapper's `Throwable()` as `callSite`.

Show the inspector anywhere in Compose with `PulsiosScreen(onClose = { })`.

### Redaction

Common sensitive headers, query and body fields, and URL credentials are hidden by default. In log messages, metadata and crashes, emails, JWTs and bearer tokens are hidden too, wherever they appear. In bodies, URLs and headers a value is hidden by its name, so add a pattern for anything else. Add your own rules at any time:

```kotlin
Pulsios.redactionRules = RedactionRules(
    headers = setOf("X-Device-Id"),
    fields = setOf("iban"),
    patterns = listOf(Regex("ORD-\\d+")),
    builtInPatterns = false,
)
```

`headers` are header names. `fields` are query, body and metadata names, also matched as `name=value` in log text. Names ignore case, `-` and `_`. `patterns` are masked in URLs, header values, bodies, stream events, logs and crashes. Set `builtInHeaders`, `builtInFields` or `builtInPatterns` to `false` to turn a built-in group off and replace it with yours. Rules apply to what is recorded after you set them, and exports contain only what was recorded.

### Android

Pulsios starts with your app and adds a notification and a launcher shortcut.

Record your HTTP client as shown in [Capture](#capture).

### Desktop

```kotlin
fun main() {
    PulsiosDesktop.applicationName = "My App"

    application {
        var isPulsiosVisible by remember { mutableStateOf(true) }
        PulsiosWindow(isVisible = isPulsiosVisible, onCloseRequest = { isPulsiosVisible = false })
    }
}
```

Set `PulsiosDesktop.applicationName` or `PulsiosDesktop.directory` first in `main`, before anything that starts Pulsios. The default storage is `~/Library/Caches/<name>/pulsios` on macOS, `$XDG_CACHE_HOME/<name>/pulsios` on Linux and `%LOCALAPPDATA%\<name>\Cache\pulsios` on Windows. Record your HTTP client as shown in [Capture](#capture).

### iOS

Export the library from your shared framework:

```kotlin
listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
        export("com.github.AbolfaZlRezaEe.Pulsios:$pulsios:1.0.0")
    }
}

sourceSets.commonMain.dependencies {
    api("com.github.AbolfaZlRezaEe.Pulsios:$pulsios:1.0.0")
}
```

`pulsios` is the variable from the Debug and release snippet above.

Then from Swift (`Shared` is your framework name):

```swift
import Shared
import SwiftUI

struct PulsiosView: UIViewControllerRepresentable {
    let onClose: () -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        PulsiosViewControllerKt.pulsiosViewController(onClose: onClose)
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
```

Add `NSLocalNetworkUsageDescription` and `NSBonjourServices` (`_pulse._tcp`) to `Info.plist` for remote logging.

## Desktop viewer and session files

Pulsios Viewer is a small desktop app for macOS, Windows and Linux. Your app finds it on the private network, you pair the two once, and every request, log and stream event shows up on your computer while the app runs. Sources can be Android, iOS and desktop apps.

The viewer link is newer than the `1.1.0` tag. Use `main` until the next release.

### Run the viewer

```bash
git clone https://github.com/AbolfaZlRezaEe/Pulsios.git
cd Pulsios
./gradlew :pulsios-viewer:run
```

An installer for the system you build on: `./gradlew :pulsios-viewer:packageDmg`, `packageMsi` or `packageDeb`. Packaging needs a JDK that has `jpackage`; if yours does not, pass `-PviewerJavaHome=/path/to/jdk`. The installers are not signed. `pulsios-viewer` is not published to JitPack.

A desktop app of your own can turn the same server on:

```kotlin
val viewer = PulsiosViewer()
viewer.start()
PulsiosViewerWindow(viewer, onCloseRequest = ::exitApplication)
```

`PulsiosViewerScreen(viewer)` is the same content without a window. Call `viewer.close()` when you are done. In `pulsios-noop` these do nothing.

### Pair

1. Start the viewer, then your app on the same network.
2. The inspector shows "Pulsios Viewer found" (on Android also as a notification). Tap it, or open Settings, and tap Pair.
3. Both screens show the same six digit code. Compare them and accept on both.

No logs are sent before that. After you tap Pair the viewer gets only the names and versions of your app and device, so it can show who asks. A paired app reconnects by itself after either side restarts and sends what the viewer missed from the current session. Unpair from either side.

### When the app does not find the computer

| Where the app runs | What to do |
|---|---|
| iOS device | Add the two `Info.plist` keys below and allow local network access |
| iOS simulator | Nothing. It reaches the computer on `127.0.0.1` |
| Android emulator | Nothing. It reaches the computer on `10.0.2.2` |
| Android phone on USB | `adb reverse tcp:47632 tcp:47632` |
| Any other case | Type the address the viewer shows under "This computer" into Settings |

```xml
<key>NSLocalNetworkUsageDescription</key>
<string>Send logs to Pulsios Viewer on your computer.</string>
<key>NSBonjourServices</key>
<array>
    <string>_pulsios._tcp</string>
</array>
```

- Android: apps that target Android 17 (API 37) or newer need the `ACCESS_LOCAL_NETWORK` permission. The library declares it and asks from the settings screen.
- Windows: allow the viewer through Windows Defender Firewall on private networks, TCP port `47632`.
- Linux: open TCP port `47632` if a firewall is on. Discovery uses mDNS (UDP `5353`).
- If port `47632` is busy the viewer picks another one and shows it.

### Security

The pairing is an ECDH P-256 key exchange. The device commits to its key and nonce before it sees the viewer's, so a machine in the middle cannot search for a matching code. Later connections prove the stored key and derive fresh session keys, and every frame is encrypted with AES-256-GCM with a counter nonce. The crypto comes from [cryptography-kotlin](https://github.com/whyoleg/cryptography-kotlin).

Redaction happens before anything is stored, so redacted values never reach the viewer. Keys are kept with Android Keystore, the iOS Keychain (a file in the app's own folder when the Keychain is not available) and Windows DPAPI. On macOS and Linux they are in a file only your user can read.

### Session files

One session, from app launch to close, can be saved as a single `.pulse` file with its requests, headers, bodies, timing, stream events and logs.

- Export: Settings, "Export Current Session", or the menu of any session in the sessions list. Android and iOS open the share sheet.
- Open: Settings, "Open Session File". In the viewer also use the File menu, or drag and drop. The installers register `.pulse` files.
- A session that ended with a crash or a kill is still in the list and can be exported.
- Opened files are read only copies and never mix with live recordings. Files over 512 MB and damaged files are refused.

### Limits

- Bodies over 16 MB are not sent to the viewer.
- If you remove a device's logs in the viewer while it is connected, a reconnect fills the current session again.
- Outside Android the "found" notice appears inside the inspector only.
- The link runs while your app's process runs. A suspended iOS app sends again when it returns.

## Capture

| Your client | Attach with | Platforms |
|---|---|---|
| OkHttp | `addPulsios()` | Android, desktop |
| Ktor, any engine | `install(PulsiosKtor)` | Android, desktop, iOS |
| `URLSession`, or Ktor's Darwin engine | `IosUrlSessionCapture.install(configuration)` | iOS |

Attaching a client starts Pulsios. On Android only the main process is recorded.

Use any of them, or combine them: each request is still recorded once.

### OkHttp

```kotlin
val client = OkHttpClient.Builder()
    .addPulsios()
    .build()
```

This records timing, connection details and WebSocket frames.

Your own `eventListener` or `eventListenerFactory` keeps getting every event if you set it before `addPulsios()`. One set after it replaces the listener of Pulsios, which cannot be intercepted, so timing and connection details are lost.

### Ktor

```kotlin
val client = HttpClient(engine) {
    install(PulsiosKtor)
}
```

It records requests, responses, headers, bodies, errors, cancellation, timing, server sent events and WebSocket frames. Every redirect and retry is its own entry. Bodies are streamed through, not buffered. A body over 8 MB is delivered as usual but not stored.

On the OkHttp engine with `addPulsios()`, and on the Darwin engine with `IosUrlSessionCapture`, the lower layer records the call, with its connection details, and the plugin stays out of the way. This is matched by method and URL, so a plain `URLSession` or OkHttp call to the same URL, made while the Ktor call waits for its response, can take the other one's entry.

Limits:

- Gzip bodies are stored decoded. A body in another encoding is stored only when the client already decoded it, because a compressed body cannot be redacted.
- The OkHttp engine is recognised by its class name. If you minify a build that contains Pulsios and use both `addPulsios()` and `PulsiosKtor`, add `-keepnames class io.ktor.client.engine.okhttp.OkHttpEngine`, or calls are recorded twice.
- Connection details such as DNS and TLS are not available to a Ktor plugin.
- Code that reads WebSocket frames with `select` and `onReceive` on a raw session is not recorded.

### URLSession on iOS

Attach before you create the session:

```swift
let configuration = URLSessionConfiguration.default
IosUrlSessionCapture.shared.install(configuration: configuration)
let session = URLSession(configuration: configuration)
```

With Ktor's Darwin engine:

```kotlin
HttpClient(Darwin) {
    engine {
        configureSession { IosUrlSessionCapture.install(this) }
    }
}
```

It works through an `NSURLProtocol`, which sends each request again on a session of its own. Know these limits:

- **Authentication challenges are not passed to your session delegate.** Captured requests get the system's default handling, so certificate pinning, client certificates and delegate based Basic auth do not apply. Pass the same handler to `install` if you need them. It has the shape of Ktor's `ChallengeHandler`, so a `CertificatePinner` fits:

```kotlin
configureSession { IosUrlSessionCapture.install(this, certificatePinner) }
```

- The session that sends the requests copies the configuration you installed on last, and uses the last handler you passed. Sessions with different proxy, TLS or cookie settings share it.
- Background sessions ignore custom protocols. WebSocket tasks are not captured; use the Ktor plugin or `IosNetworkCapture` for them.
- `URLSession.shared` has no configuration to attach to.
- A request body stream over 8 MB is sent with chunked transfer unless you set `Content-Length`, and cannot be sent again after an authentication challenge or a redirect that keeps the body.
- Responses are not stored in the outer session's cache.
- When your delegate refuses a redirect, the redirect response is delivered with an empty body.
- Upload progress callbacks of your session delegate are not called, because `NSURLProtocol` cannot report them.

### Manual reporting on iOS

For anything else, report traffic through `IosNetworkCapture`:

```swift
let id = IosNetworkCapture.shared.start(
    url: request.url?.absoluteString ?? "",
    method: request.httpMethod ?? "GET",
    headers: request.allHTTPHeaderFields ?? [:],
    taskType: "DATA"
)
```

Finish it with `IosNetworkCapture.shared.complete(id:...)`. Use `eventStream(id:statusCode:headers:)` and `webSocket(id:url:)` for streams. Do not also report a request that is captured automatically.

## App icon

Pulsios uses its own icon for what it adds to your app and leaves your app icon alone:

| Platform | Where the Pulsios logo appears |
|---|---|
| Android | Inspector launcher shortcut, inspector activity and its recents entry, notification small icon, in-app header |
| Windows, Linux | `PulsiosWindow` title bar and taskbar (unless you pass `iconImages`), in-app header |
| macOS | In-app header. The dock icon stays yours |
| iOS | In-app header. A library cannot set the host app icon |

Ready-made files are in `branding/`: SVG, a 1024 px PNG, `pulsios.ico` and `pulsios.icns`.

## License

MIT. See `LICENSE`. The original Pulse is MIT licensed, see `LICENSE-Pulse.txt`.
