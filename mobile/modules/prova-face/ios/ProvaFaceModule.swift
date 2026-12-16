import AVFoundation
import ExpoModulesCore

public class ProvaFaceModule: Module {
  public func definition() -> ModuleDefinition {
    Name("ProvaFace")

    AsyncFunction("requestPermission") { (promise: Promise) in
      switch AVCaptureDevice.authorizationStatus(for: .video) {
      case .authorized:
        promise.resolve(true)
      case .notDetermined:
        AVCaptureDevice.requestAccess(for: .video) { granted in promise.resolve(granted) }
      default:
        promise.resolve(false)
      }
    }

    View(ProvaFaceView.self) {
      Events("onSample", "onUnavailable")

      Prop("active") { (view: ProvaFaceView, active: Bool) in
        view.setActive(active)
      }
    }
  }
}
