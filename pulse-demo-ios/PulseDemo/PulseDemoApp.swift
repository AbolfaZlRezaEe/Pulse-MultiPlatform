import PulseDemoKit
import SwiftUI

@main
struct PulseDemoApp: App {
    init() {
        DemoSetup.shared.start()
    }

    var body: some Scene {
        WindowGroup {
            PulseView()
                .ignoresSafeArea()
        }
    }
}
