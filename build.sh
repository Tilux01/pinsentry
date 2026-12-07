#!/bin/sh
export JAVA_HOME=$HOME/Android/jdk17
export ANDROID_HOME=$HOME/Android/sdk
cd "$(dirname "$0")"
exec $HOME/Android/gradle-8.9/bin/gradle :demo:assembleDebug --console=plain
