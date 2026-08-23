import Foundation

final class SettingsPrefs {
    private let defaults: UserDefaults
    private let tipsKey = "chalkboard.tipsEnabled"

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    var tipsEnabled: Bool {
        defaults.object(forKey: tipsKey) == nil ? true : defaults.bool(forKey: tipsKey)
    }

    func setTipsEnabled(_ enabled: Bool) {
        defaults.set(enabled, forKey: tipsKey)
    }
}
