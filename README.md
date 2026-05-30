# ktor-sample

This project was created using the [Ktor Project Generator](https://start.ktor.io).

Here are some useful links to get you started:
 * [Ktor Documentation](https://ktor.io/docs/home.html)
 * [Ktor GitHub page](https://github.com/ktorio/ktor)
 * [Ktor Slack chat](https://app.slack.com/client/T09229ZC6/C0A974TJ9). [Request an invite](https://surveys.jetbrains.com/s3/kotlin-slack-sign-up).


# Voting Server

Серверная часть клиент-серверного мобильного приложения для проведения голосований.

## Технологии

- Kotlin
- Ktor (фреймворк)
- PostgreSQL (база данных)
- Firebase Admin SDK (аутентификация)

## Функциональность

- Регистрация и авторизация пользователей
- Создание, редактирование, удаление голосований
- Голосование (с защитой от повторного голосования)
- Просмотр результатов
- Поиск голосований

## Запуск

1. Установите PostgreSQL и создайте базу данных `voting_db`
2. Настройте подключение в `DatabaseFactory.kt` (логин, пароль)
3. Добавьте файл `serviceAccountKey.json` от Firebase
4. Запустите сервер:

```bash
./gradlew run
