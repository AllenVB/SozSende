import AVFoundation
import ExpoModulesCore
import Vision

/// Front-camera preview that samples the face a few times a second with Apple Vision.
/// Frames are analysed in memory and dropped: nothing is recorded, written or sent (SPEC phase 4).
class ProvaFaceView: ExpoView {
  let onSample = EventDispatcher()
  let onUnavailable = EventDispatcher()

  private let session = AVCaptureSession()
  private let sessionQueue = DispatchQueue(label: "prova.face.session")
  private let videoQueue = DispatchQueue(label: "prova.face.video")
  private let previewLayer: AVCaptureVideoPreviewLayer
  private var configured = false
  private var active = false
  private let sampler = FaceSampler()

  required init(appContext: AppContext? = nil) {
    previewLayer = AVCaptureVideoPreviewLayer(session: session)
    super.init(appContext: appContext)
    clipsToBounds = true
    previewLayer.videoGravity = .resizeAspectFill
    layer.addSublayer(previewLayer)
    sampler.onPayload = { [weak self] payload in
      DispatchQueue.main.async { self?.onSample(payload) }
    }
  }

  override func layoutSubviews() {
    super.layoutSubviews()
    previewLayer.frame = bounds
  }

  override func willMove(toWindow newWindow: UIWindow?) {
    super.willMove(toWindow: newWindow)
    if newWindow == nil {
      stop()
    } else if active {
      start()
    }
  }

  deinit {
    let session = self.session
    sessionQueue.async { if session.isRunning { session.stopRunning() } }
  }

  func setActive(_ value: Bool) {
    active = value
    if value { start() } else { stop() }
  }

  private func start() {
    sessionQueue.async { [weak self] in
      guard let self else { return }
      if !self.configured && !self.configure() {
        DispatchQueue.main.async { self.onUnavailable([:]) }
        return
      }
      if !self.session.isRunning {
        self.sampler.reset(on: self.videoQueue)
        self.session.startRunning()
      }
    }
  }

  private func stop() {
    sessionQueue.async { [weak self] in
      guard let self, self.session.isRunning else { return }
      self.session.stopRunning()
    }
  }

  private func configure() -> Bool {
    guard AVCaptureDevice.authorizationStatus(for: .video) == .authorized,
      let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .front),
      let input = try? AVCaptureDeviceInput(device: device)
    else { return false }

    session.beginConfiguration()
    // The microphone belongs to the audio recorder; this session must not touch the audio session.
    session.automaticallyConfiguresApplicationAudioSession = false
    if session.canSetSessionPreset(.vga640x480) { session.sessionPreset = .vga640x480 }
    guard session.canAddInput(input) else {
      session.commitConfiguration()
      return false
    }
    session.addInput(input)

    let output = AVCaptureVideoDataOutput()
    output.alwaysDiscardsLateVideoFrames = true
    output.videoSettings = [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_420YpCbCr8BiPlanarFullRange]
    output.setSampleBufferDelegate(sampler, queue: videoQueue)
    guard session.canAddOutput(output) else {
      session.commitConfiguration()
      return false
    }
    session.addOutput(output)
    if let connection = output.connection(with: .video) {
      if #available(iOS 17.0, *) {
        if connection.isVideoRotationAngleSupported(90) { connection.videoRotationAngle = 90 }
      } else if connection.isVideoOrientationSupported {
        connection.videoOrientation = .portrait
      }
      if connection.isVideoMirroringSupported {
        connection.automaticallyAdjustsVideoMirroring = false
        connection.isVideoMirrored = true
      }
    }
    session.commitConfiguration()
    configured = true
    return true
  }
}

/// Runs on the video queue only. Keeps no frame: each one is analysed and released.
final class FaceSampler: NSObject, AVCaptureVideoDataOutputSampleBufferDelegate {
  var onPayload: (([String: Any]) -> Void)?
  private var startedAt = CACurrentMediaTime()
  private var lastSampleAt: CFTimeInterval = 0
  /// About five samples a second keeps the CPU low enough for recording on mid-range phones.
  private let sampleInterval: CFTimeInterval = 0.2

  func reset(on queue: DispatchQueue) {
    queue.async {
      self.startedAt = CACurrentMediaTime()
      self.lastSampleAt = 0
    }
  }

  func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
    let now = CACurrentMediaTime()
    guard now - lastSampleAt >= sampleInterval,
      let pixels = CMSampleBufferGetImageBuffer(sampleBuffer)
    else { return }
    lastSampleAt = now

    let rectangles = VNDetectFaceRectanglesRequest()
    rectangles.revision = VNDetectFaceRectanglesRequestRevision3
    let handler = VNImageRequestHandler(cvPixelBuffer: pixels, orientation: .up, options: [:])
    try? handler.perform([rectangles])

    let elapsed = Int((now - startedAt) * 1000)
    guard let face = rectangles.results?.max(by: { area($0) < area($1) }) else {
      emit(["t": elapsed, "face": false, "yaw": nil, "pitch": nil, "roll": nil,
            "x": 0, "y": 0, "width": 0, "height": 0, "pupilOffset": nil, "smile": nil])
      return
    }

    let landmarksRequest = VNDetectFaceLandmarksRequest()
    landmarksRequest.inputFaceObservations = [face]
    try? handler.perform([landmarksRequest])
    let landmarks = landmarksRequest.results?.first?.landmarks

    let box = face.boundingBox
    emit([
      "t": elapsed,
      "face": true,
      "yaw": degrees(face.yaw),
      "pitch": degrees(face.pitch),
      "roll": degrees(face.roll),
      "x": Double(box.midX),
      // Vision's origin is bottom-left; the app measures from the top.
      "y": Double(1 - box.midY),
      "width": Double(box.width),
      "height": Double(box.height),
      "pupilOffset": pupilOffset(landmarks),
      "smile": smiling(landmarks),
    ])
  }

  private func emit(_ payload: [String: Any?]) {
    // EventDispatcher takes [String: Any]; NSNull reaches JS as null.
    onPayload?(payload.mapValues { value -> Any in value ?? NSNull() })
  }

  private func area(_ face: VNFaceObservation) -> CGFloat {
    face.boundingBox.width * face.boundingBox.height
  }

  private func degrees(_ radians: NSNumber?) -> Double? {
    guard let radians else { return nil }
    return radians.doubleValue * 180 / .pi
  }

  /// Horizontal pupil position inside each eye, -1 (one corner) to 1 (other corner), averaged.
  private func pupilOffset(_ landmarks: VNFaceLandmarks2D?) -> Double? {
    guard let landmarks else { return nil }
    let pairs: [(VNFaceLandmarkRegion2D?, VNFaceLandmarkRegion2D?)] = [
      (landmarks.leftEye, landmarks.leftPupil), (landmarks.rightEye, landmarks.rightPupil),
    ]
    var offsets: [Double] = []
    for (eye, pupil) in pairs {
      guard let eye, let pupil, let p = pupil.normalizedPoints.first, eye.pointCount > 1 else { continue }
      let xs = eye.normalizedPoints.map { Double($0.x) }
      guard let minX = xs.min(), let maxX = xs.max(), maxX - minX > 0.0001 else { continue }
      let centre = (minX + maxX) / 2
      offsets.append((Double(p.x) - centre) / ((maxX - minX) / 2))
    }
    return offsets.isEmpty ? nil : offsets.reduce(0, +) / Double(offsets.count)
  }

  /// Rough smile check, shown to the user only (never scored): mouth corners above the lip middle.
  private func smiling(_ landmarks: VNFaceLandmarks2D?) -> Bool? {
    guard let lips = landmarks?.outerLips, lips.pointCount > 4 else { return nil }
    let points = lips.normalizedPoints
    guard let left = points.min(by: { $0.x < $1.x }), let right = points.max(by: { $0.x < $1.x }) else { return nil }
    let middle = points.map { Double($0.y) }.reduce(0, +) / Double(points.count)
    let corners = (Double(left.y) + Double(right.y)) / 2
    return corners - middle > 0.01
  }
}
