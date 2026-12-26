# Kasi (කාසි)

**The zero-permission, charcoal-tinted financial ledger for Sri Lankans who value privacy as much as their cents.**

Kasi is a fully offline personal money manager built for the Sri Lankan context. It eliminates floating-point errors with integer-cent accounting and guarantees 100% privacy by declaring zero internet permissions.

---

## ⚡ 3-Tap Expense Flow
No more fumbling at the checkout. Kasi is designed for speed:
1. **Tap `+`** (Dashboard opens Quick Entry).
2. **Tap a category tile** (Large, thumb-friendly grid).
3. **Type amount & Save** (Built-in calculator keypad).

---

## ✨ Key Features

| Feature | Description |
|---|---|
| **True Offline** | Zero `INTERNET` permission. Your data never leaves your device. |
| **Integer Accounting** | Values stored in minor units (cents) to ensure zero rounding drift. |
| **Loan Manager** | Flat and reducing-balance amortization schedules that you can edit to match your bank statement. |
| **Multi-Currency** | Native LKR and USD support with manual exchange rate overrides. |
| **Privacy First** | Biometric lock, balance masking (`••••`), and local-only encrypted backups. |
| **Goal Tracking** | Earmark funds for specific goals without moving money between accounts. |
| **Sri Lankan Context** | Pre-seeded with 16 local categories and optimized for `Asia/Colombo` boundaries. |

---

## 🛠️ Technical Stack

- **Language:** 100% Kotlin
- **UI:** Jetpack Compose with Material 3 (Charcoal & Amber theme)
- **Dependency Injection:** Hilt
- **Database:** Room (with KSP-exported schemas and verified migrations)
- **Background Tasks:** WorkManager for recurring reminders and backup prompts
- **Widgets:** Jetpack Glance for home-screen shortcuts
- **Preferences:** Jetpack DataStore

---

## 🚀 Getting Started

### Prerequisites
- Android Studio Ladybug or newer
- JDK 17+
- Android Device/Emulator running API 26 (Android 8.0) or higher

### Build & Run
1. Clone this repository.
2. Open the project in Android Studio.
3. Sync Project with Gradle Files.
4. Run the `app` configuration on your device.

```bash
./gradlew assembleDebug
```

---

## 🔒 The Kasi Privacy Guarantee
Kasi does not have the `android.permission.INTERNET` manifest entry. It is technically impossible for the app to send your financial data to a server. Backups are handled via the Android Storage Access Framework (SAF), allowing you to save your data to a folder or SD card of your choice.

---

## 🎨 Visual Identity
Kasi uses a custom **Charcoal and Amber** aesthetic designed for high-contrast legibility and a tactile, premium feel.
- **Typography:** *Plus Jakarta Sans* for UI, *JetBrains Mono* for tabular numerals.
- **Theme:** Deep matte surfaces (`#111214`) with precision amber accents (`#F5A623`).

---

## 📜 License
This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

---

## 🤝 Contributing
Contributions are welcome! Please read our [CONTRIBUTING.md](CONTRIBUTING.md) (coming soon) for details on our code of conduct and the process for submitting pull requests.

---

<div align="center">
  <p>Built with precision in Sri Lanka 🇱🇰</p>
</div>
