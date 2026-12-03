# SibGU Kanban 3.0

Android-приложение на Kotlin и Jetpack Compose для работы с командными задачами. Supabase отвечает за учётные записи, данные комнат и файловые вложения.

## Сборка на Linux

Для сборки нужны JDK 21, Android SDK Platform 36 и Build Tools 36.0.0. В Android Studio выберите JDK 21 как Gradle JDK. При работе из терминала укажите его в `JAVA_HOME`.

Для подключения к Supabase добавьте в корневой `local.properties` адрес проекта и публичный ключ по шаблону [local.properties.example](local.properties.example). Настройка базы описана в [инструкции](docs/ИНСТРУКЦИЯ_С_НУЛЯ_ДЛЯ_НОВИЧКА.md).

```bash
./gradlew :app:assembleDebug
```

## Архитектура и проверки

[Описание MVVM и серверных контрактов](docs/АРХИТЕКТУРА_3_0.md) показывает, как Compose, ViewModel и репозиторий обрабатывают действия пользователя.

JVM-тесты ViewModel используют поддельный репозиторий и запускаются без эмулятора и Supabase.

```bash
./gradlew :app:testDebugUnitTest
python3 scripts/check_v3.py
```
