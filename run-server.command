#!/bin/zsh
# Запуск сервера Daivy отдельно от Android Studio (двойной клик в Finder).
# Используется Java, встроенная в Android Studio.
cd "$(dirname "$0")"
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :server:installDist && ./server/build/install/server/bin/server
