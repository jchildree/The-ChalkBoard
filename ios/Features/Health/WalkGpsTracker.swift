import Foundation
import CoreLocation

private let metersPerMile = 1609.344

final class WalkGpsTracker: NSObject, CLLocationManagerDelegate, ObservableObject {
    @Published var liveMiles: Double = 0.0
    @Published var isTracking: Bool = false

    private let manager = CLLocationManager()
    private var meters = 0.0
    private var last: CLLocation?

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 5
    }

    func start() {
        meters = 0.0
        last = nil
        liveMiles = 0.0
        isTracking = true
        manager.requestWhenInUseAuthorization()
        manager.startUpdatingLocation()
    }

    func stop() -> Double {
        manager.stopUpdatingLocation()
        isTracking = false
        return liveMiles
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        for next in locations {
            if let prev = last {
                meters += prev.distance(from: next)
            }
            last = next
        }
        liveMiles = meters / metersPerMile
    }
}
