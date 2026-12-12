# VIP Finance — Модульная архитектура

`MainActivity.kt` (ранее 3764 строки) разделён на понятные модули внутри `app/src/main/java/com/example/vipfinance/`.
Публичные функции (`money`, `conv`) и точка входа (`MainActivity`, `FinanceApp`) сохранены в корневом пакете `com.example.vipfinance`, поэтому совместимость с `FlowCenter.kt`, `SmartFeatures.kt`, `PremiumSuite.kt`, `SplashActivity.kt` и `BalanceWidget.kt` не нарушена.

## Структура файлов

```text
app/src/main/java/com/example/vipfinance/
├── MainActivity.kt                  # Точка входа, состояние приложения и навигация (~650 строк)
├── FinanceFormatters.kt             # Форматирование денег, даты, бюджеты, парсинг чеков и дедлайнов
├── core/
│   └── FinanceConstants.kt          # Валюты, категории по умолчанию, поисковые алиасы, иконки и цвета
└── ui/
    ├── components/
    │   └── CommonComponents.kt      # PinLock, MetricCard, PremiumEmptyState, DialogGroup, DialogField
    ├── screens/
    │   ├── HomeScreen.kt            # Главная
    │   ├── OperationsScreen.kt      # Операции (история и фильтры)
    │   ├── AccountsScreen.kt        # Счета и карты
    │   ├── CategoriesScreen.kt      # Категории
    │   ├── BudgetsScreen.kt         # Бюджеты и AI-помощник бюджета
    │   ├── AnalyticsScreen.kt       # Аналитика и графики
    │   ├── CalendarScreen.kt        # Умный календарь и прогноз
    │   ├── DebtsGoalsRemindersScreen.kt # Долги, Цели, Напоминания
    │   └── ToolsScreen.kt           # Конвертер, Чеки (ML Kit + выписки), Ещё
    └── dialogs/
        ├── TransactionDialogs.kt    # TransactionDialog, CategoryPickerDialog
        ├── FinanceDialogs.kt        # Диалоги счетов, категорий, бюджетов, долгов, целей, напоминаний
        └── SettingsDialog.kt        # Диалог настроек и его секции
```

## Как выгрузить на GitHub и собрать APK

1. Распакуйте архив и замените файлы в вашем локальном репозитории (убедитесь, что старый `MainActivity.kt.backup` удалён).
2. Выполните:
   ```bash
   git status
   git add -A
   git commit -m "refactor: split MainActivity into modular screens, dialogs, and core helpers"
   git push
   ```
3. Запустите workflow `build-apk.yml` в GitHub Actions для проверки сборки APK.
