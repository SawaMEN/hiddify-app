#if VETROFF_ADAPTIVE_CORE
import SwiftUI

struct AdaptiveConnectSettings: View {
    @State private var preferences = AdaptiveConnectPreferences()
    @State private var message: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Label("Адаптивное подключение", systemImage: "arrow.triangle.branch").font(.headline)
            Toggle("Переключать совместимые подключения автоматически", isOn: $preferences.enabled)
            if preferences.enabled {
                TextField("Тег селектора", text: $preferences.selector)
                TextField("Адрес HTTPS-проверки", text: $preferences.probeURL)
                Text("Укажите свой HTTPS-адрес, который возвращает HTTP 204.").font(.caption)
                Toggle("Хранить историю доступности до остановки VPN", isOn: Binding(
                    get: { preferences.recordHistory ?? false },
                    set: { preferences.recordHistory = $0 }
                ))
            }
            Button("Сохранить") {
                do {
                    try preferences.save()
                    message = "Настройки применятся при следующем подключении VPN."
                } catch {
                    message = error.localizedDescription
                }
            }
            .disabled(preferences.enabled && !preferences.isValid)
            if let message { Text(message).font(.caption) }
        }
        .onAppear {
            do { preferences = try AdaptiveConnectPreferences.load() }
            catch { message = error.localizedDescription }
        }
    }
}
#endif
