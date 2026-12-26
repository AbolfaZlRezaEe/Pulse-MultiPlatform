import PulseDemoKit
import SwiftUI

struct PulseView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        PulseViewControllerKt.pulseViewController(onClose: {})
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
