import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Модуль server — REST API на Ktor, хранит данные в PostgreSQL
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

application {
    mainClass.set("ru.brodsky.daivy.server.ApplicationKt")
}

dependencies {
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.serialization.gson)
    implementation(libs.postgresql)
    implementation(libs.logback)

    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.junit)
}

tasks.test {
    useJUnit()
}

// Скрипт запуска сервера сам находит Java, встроенную в Android Studio,
// если переменная JAVA_HOME не задана (для запуска кнопкой из IDE).
tasks.named<CreateStartScripts>("startScripts") {
    doLast {
        val script = outputDir!!.resolve(applicationName!!)
        val jbr = "/Applications/Android Studio.app/Contents/jbr/Contents/Home"
        val adb = "\$HOME/Library/Android/sdk/platform-tools/adb"
        val fallback = "\nif [ -z \"\$JAVA_HOME\" ] && [ -d \"$jbr\" ]; then export JAVA_HOME=\"$jbr\"; fi\n" +
            // Пока сервер работает, раз в 5 секунд пробрасываем порт 8080 эмулятора на компьютер
            // (после перезапуска эмулятора проброс восстанавливается сам)
            "SERVER_PID=\$\$\n" +
            "( while kill -0 \$SERVER_PID 2>/dev/null; do \"$adb\" reverse tcp:8080 tcp:8080 >/dev/null 2>&1; sleep 5; done ) &\n"
        script.writeText(script.readText().replaceFirst("\n", fallback))
    }
}
