# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2024-12-XX

### Added
- 🏭 Zone-based production system with GUI
- 📦 Item production with time delays
- ⚡ Enchantment support on results
- 💰 Vault integration for economy
- 🏘️ Towny integration for nations
- 📊 Statistics system on SQLite
- 📄 Menu pagination (unlimited slots)
- 🎨 Full customization via YAML
- 🔧 Zone management commands
- 🎵 Sound notifications
- ⏱️ Test mode (instant production)
- 📈 Placeholders for names and progress
- 🚫 Exclusive production (lock other slots)
- 🔄 Production state persistence on restart
- 🛠️ Commands via results (for vehicles/transport)

### Commands
- `/factory` — open factory in zone
- `/factory stats` — production statistics
- `/factory reload` — reload configs
- `/factory testmode` — toggle test mode
- `/factory zone wand` — get selection wand
- `/factory zone create` — create zone
- `/factory zone delete` — delete zone
- `/factory zone list` — list zones

### Technical Details
- Java 21
- Paper API 1.20.1
- Gradle 8.14
- SQLite for statistics

---

## [Unreleased]

### Planned
- 🌐 PlaceholderAPI integration
- 📊 Extended statistics (tops, charts)
- 🎁 Achievement system
- 🔔 Custom notifications (Discord, Telegram)
- 🎨 Custom item models (ItemsAdder)
- 🗺️ Zone visualization on map (Dynmap)

---

[1.0.0]: https://github.com/yourusername/FactoryPlugin/releases/tag/v1.0.0
[Unreleased]: https://github.com/yourusername/FactoryPlugin/compare/v1.0.0...HEAD
