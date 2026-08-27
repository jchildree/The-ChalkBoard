import Foundation
import HealthKit

final class HealthKitSteps {
    private let store = HKHealthStore()

    // Returns nil on Simulator or when HealthKit is unavailable.
    var isAvailable: Bool { HKHealthStore.isHealthDataAvailable() }

    func requestPermission() async {
        guard isAvailable else { return }
        let types: Set<HKObjectType> = [
            HKObjectType.quantityType(forIdentifier: .stepCount)!,
            HKObjectType.quantityType(forIdentifier: .activeEnergyBurned)!,
            HKObjectType.quantityType(forIdentifier: .distanceWalkingRunning)!,
        ]
        try? await store.requestAuthorization(toShare: [], read: types)
    }

    func readToday() async -> (steps: Int, activeKcal: Int, activeMin: Int) {
        guard isAvailable else { return (0, 0, 0) }
        let now = Date()
        let start = Calendar.current.startOfDay(for: now)
        let predicate = HKQuery.predicateForSamples(withStart: start, end: now)

        async let steps = sumToday(.stepCount, predicate: predicate, unit: .count())
        async let kcal = sumToday(.activeEnergyBurned, predicate: predicate, unit: .kilocalorie())
        async let dist = sumToday(.distanceWalkingRunning, predicate: predicate, unit: .meter())

        let (s, k, d) = await (steps, kcal, dist)
        // Active minutes approximated from distance at average 80m/min walking pace.
        let activeMin = Int(d / 80)
        return (steps: Int(s), activeKcal: Int(k), activeMin: activeMin)
    }

    private func sumToday(_ id: HKQuantityTypeIdentifier, predicate: NSPredicate, unit: HKUnit) async -> Double {
        guard let type = HKObjectType.quantityType(forIdentifier: id) else { return 0 }
        return await withCheckedContinuation { cont in
            let query = HKStatisticsQuery(quantityType: type, quantitySamplePredicate: predicate, options: .cumulativeSum) { _, stats, _ in
                cont.resume(returning: stats?.sumQuantity()?.doubleValue(for: unit) ?? 0)
            }
            store.execute(query)
        }
    }
}
