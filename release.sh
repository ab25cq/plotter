#!/usr/bin/env bash
set +x
set -euo pipefail

usage() {
    printf '使い方: %s [--sign-only] [キーストアのパス [鍵のエイリアス]]\n' "$0"
    printf '  --sign-only  ビルド済みの未署名 AAB と APK に署名する\n'
}

case "${1:-}" in
    -h|--help)
        usage
        exit 0
        ;;
    --sign-only)
        sign_only=true
        shift
        ;;
    *)
        sign_only=false
        ;;
esac
if [[ $# -gt 2 ]]; then
    usage >&2
    exit 2
fi

keystore=${1:-"$HOME/my-release-key.jks"}
if [[ "$keystore" != /* ]]; then
    keystore="$PWD/$keystore"
fi
alias_name=${2:-}

cd "$(dirname "${BASH_SOURCE[0]}")"
if [[ ! -f "$keystore" || ! -r "$keystore" ]]; then
    printf 'キーストアを読み込めません: %s\n' "$keystore" >&2
    exit 1
fi
if [[ ! -t 0 ]]; then
    printf 'パスワードを入力できるターミナルから実行してください。\n' >&2
    exit 1
fi

if [[ -z "${JAVA_HOME:-}" && -x /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home/bin/jarsigner ]]; then
    export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
fi
if [[ -n "${JAVA_HOME:-}" ]]; then
    export PATH="$JAVA_HOME/bin:$PATH"
fi
if ! command -v jarsigner >/dev/null || ! command -v keytool >/dev/null; then
    printf 'JDK の jarsigner と keytool が必要です。\n' >&2
    exit 1
fi

sdk_dir=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-"$HOME/Library/Android/sdk"}}
export ANDROID_HOME="$sdk_dir"
apksigner=
for candidate in "$sdk_dir"/build-tools/*/apksigner; do
    if [[ -x "$candidate" ]]; then
        apksigner=$candidate
    fi
done
if [[ -z "$apksigner" ]]; then
    printf 'Android SDK Build Tools の apksigner が見つかりません: %s\n' "$sdk_dir" >&2
    exit 1
fi

if [[ "$sign_only" == true ]]; then
    unsigned_aab=app/build/outputs/unsigned/Plotter-unsigned.aab
    unsigned_apk=app/build/outputs/unsigned/Plotter-unsigned.apk
else
    ./gradlew :app:bundleRelease :app:assembleRelease
    unsigned_aab=app/build/outputs/bundle/release/app-release.aab
    unsigned_apk=app/build/outputs/apk/release/app-release-unsigned.apk
fi
if [[ ! -s "$unsigned_aab" || ! -s "$unsigned_apk" ]]; then
    printf '署名前の AAB または APK が見つかりません。\n' >&2
    exit 1
fi

if [[ -z "$alias_name" ]]; then
    printf 'キーストアのエイリアスを表示します。\n'
    keytool -list -keystore "$keystore"
    read -r -p '署名に使う鍵のエイリアス: ' alias_name
    if [[ -z "$alias_name" ]]; then
        printf '鍵のエイリアスを入力してください。\n' >&2
        exit 1
    fi
fi

staging=$(mktemp -d ./.signing.XXXXXX)
trap 'rm -rf -- "$staging"' EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

printf '\nAAB に署名します。\n'
jarsigner -keystore "$keystore" -signedjar "$staging/Plotter-release.aab" "$unsigned_aab" "$alias_name"
printf '\nAPK に署名します。\n'
"$apksigner" sign --ks "$keystore" --ks-key-alias "$alias_name" \
    --out "$staging/Plotter-release.apk" "$unsigned_apk"

jarsigner -verify "$staging/Plotter-release.aab"
"$apksigner" verify "$staging/Plotter-release.apk"

mv -f -- "$staging/Plotter-release.aab" "$staging/Plotter-release.apk" .
printf '\n署名・検証済みのファイル\n%s\n%s\n' \
    "$PWD/Plotter-release.aab" "$PWD/Plotter-release.apk"
