import BackgroundTasks
import Foundation

enum BackgroundSync {
    static let taskIdentifier = "org.greensidegaming.chalkboard.sync"
    static let interval: TimeInterval = 15 * 60

    static func register(scheduler: SyncScheduler, isLoggedIn: @escaping () -> Bool) {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: taskIdentifier, using: nil) { task in
            guard let refresh = task as? BGAppRefreshTask else { task.setTaskCompleted(success: false); return }
            schedule()
            guard isLoggedIn() else { refresh.setTaskCompleted(success: true); return }
            let work = Task {
                await scheduler.syncAll()
                refresh.setTaskCompleted(success: true)
            }
            refresh.expirationHandler = { work.cancel() }
        }
    }

    static func schedule() {
        let request = BGAppRefreshTaskRequest(identifier: taskIdentifier)
        request.earliestBeginDate = Date(timeIntervalSinceNow: interval)
        try? BGTaskScheduler.shared.submit(request)
    }
}
