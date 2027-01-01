# Shared SDK setup. Run from the repository root.
: "${ANDROID_HOME:=${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
: "${PLATFORM:=android-37.0}"
: "${BUILD_TOOLS:=36.0.0}"
if [[ -z "${JAVA_HOME:-}" && -d "/Applications/Android Studio.app/Contents/jbr/Contents/Home" ]]; then
    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
sdk="$ANDROID_HOME/platforms/$PLATFORM/android.jar"
bt="$ANDROID_HOME/build-tools/$BUILD_TOOLS"
[[ -f "$sdk" ]] || { echo "Missing $sdk" >&2; exit 1; }
pkg=com.github.biphqq3j.tsukijiyokohamakana
src="src/$(echo "$pkg" | tr . /)"
mkdir -p build
