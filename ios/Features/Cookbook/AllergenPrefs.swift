import Foundation

// No sync, matches Android AllergenPrefs (UserDefaults-backed avoided set).
final class AllergenPrefs {
    private let defaults: UserDefaults
    private let avoidedKey = "allergen.avoided"
    private let hideKey = "allergen.hideFlagged"

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    var avoided: Set<String> {
        Set(defaults.stringArray(forKey: avoidedKey) ?? [])
    }

    var hideFlagged: Bool {
        defaults.bool(forKey: hideKey)
    }

    func toggle(_ allergen: String) {
        let key = normalizeAllergen(allergen)
        guard !key.isEmpty else { return }
        var current = avoided
        if current.contains(key) { current.remove(key) } else { current.insert(key) }
        defaults.set(Array(current), forKey: avoidedKey)
    }

    func setHideFlagged(_ hide: Bool) {
        defaults.set(hide, forKey: hideKey)
    }
}
