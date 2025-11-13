#!/bin/bash

###############################################################################
# ClipFlow Android - Phase 2: ビルド & 実機テストスクリプト
###############################################################################
#
# このスクリプトは以下を実行します：
# 1. Flutter環境確認
# 2. デバッグAPKビルド
# 3. 実機接続確認
# 4. APKインストール
# 5. Logcat監視準備
#
# 使用方法:
#   chmod +x scripts/phase2_build_and_test.sh
#   ./scripts/phase2_build_and_test.sh
#
###############################################################################

set -e  # エラー時に停止

# カラー出力
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# ログ関数
log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

log_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# セクション区切り
print_section() {
    echo ""
    echo "============================================================"
    echo "$1"
    echo "============================================================"
}

###############################################################################
# ステップ 1: 環境確認
###############################################################################

print_section "ステップ 1: Flutter環境確認"

log_info "Flutter version確認..."
if ! command -v flutter &> /dev/null; then
    log_error "Flutter SDKが見つかりません。"
    log_error "Flutter SDKをインストールしてPATHに追加してください。"
    log_error "https://docs.flutter.dev/get-started/install"
    exit 1
fi

flutter --version
log_success "Flutter SDK確認完了"

log_info "Flutter Doctor実行..."
flutter doctor
log_success "Flutter Doctor完了"

###############################################################################
# ステップ 2: 依存関係の取得
###############################################################################

print_section "ステップ 2: 依存関係の取得"

log_info "flutter pub get 実行..."
flutter pub get
log_success "依存関係の取得完了"

###############################################################################
# ステップ 3: プロジェクトクリーン
###############################################################################

print_section "ステップ 3: プロジェクトクリーン"

log_info "flutter clean 実行..."
flutter clean
log_success "クリーン完了"

###############################################################################
# ステップ 4: デバッグAPKビルド
###############################################################################

print_section "ステップ 4: デバッグAPKビルド"

log_info "flutter build apk --debug 実行..."
BUILD_START=$(date +%s)
flutter build apk --debug --verbose
BUILD_END=$(date +%s)
BUILD_TIME=$((BUILD_END - BUILD_START))

log_success "APKビルド完了（所要時間: ${BUILD_TIME}秒）"

# APK情報表示
APK_PATH="build/app/outputs/flutter-apk/app-debug.apk"
if [ -f "$APK_PATH" ]; then
    APK_SIZE=$(du -h "$APK_PATH" | cut -f1)
    log_info "APKファイル: $APK_PATH"
    log_info "APKサイズ: $APK_SIZE"
    log_success "APK生成成功"
else
    log_error "APKファイルが見つかりません: $APK_PATH"
    exit 1
fi

###############################################################################
# ステップ 5: ADB接続確認
###############################################################################

print_section "ステップ 5: ADB接続確認"

log_info "ADB devices確認..."
if ! command -v adb &> /dev/null; then
    log_error "ADBコマンドが見つかりません。"
    log_error "Android SDK Platform-Toolsをインストールしてください。"
    exit 1
fi

adb devices

# デバイス数確認
DEVICE_COUNT=$(adb devices | grep -w "device" | wc -l)
if [ "$DEVICE_COUNT" -eq 0 ]; then
    log_error "接続されているデバイスがありません。"
    log_error "1. USBデバッグを有効にしてください。"
    log_error "2. USBケーブルでデバイスを接続してください。"
    log_error "3. 接続時のダイアログで「許可」を選択してください。"
    exit 1
fi

log_success "デバイス接続確認完了（$DEVICE_COUNT台）"

# デバイス情報表示
log_info "デバイス情報:"
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release

###############################################################################
# ステップ 6: APKインストール
###############################################################################

print_section "ステップ 6: APKインストール"

log_info "既存アプリの確認..."
if adb shell pm list packages | grep -q "com.example.clipflow_android"; then
    log_warning "既存のアプリが見つかりました。アンインストールします..."
    adb uninstall com.example.clipflow_android || true
fi

log_info "APKインストール中..."
adb install -r "$APK_PATH"
log_success "APKインストール完了"

# インストール確認
log_info "インストール確認..."
if adb shell pm list packages | grep -q "com.example.clipflow_android"; then
    log_success "インストール確認完了"
    adb shell pm path com.example.clipflow_android
else
    log_error "インストール確認失敗"
    exit 1
fi

###############################################################################
# ステップ 7: 権限付与（オプション）
###############################################################################

print_section "ステップ 7: 権限付与"

log_info "カメラ権限付与..."
adb shell pm grant com.example.clipflow_android android.permission.CAMERA || log_warning "権限付与スキップ（手動で許可してください）"

log_info "マイク権限付与..."
adb shell pm grant com.example.clipflow_android android.permission.RECORD_AUDIO || log_warning "権限付与スキップ（手動で許可してください）"

log_success "権限付与完了"

###############################################################################
# ステップ 8: Logcat準備
###############################################################################

print_section "ステップ 8: Logcat監視準備"

log_info "Logcatクリア..."
adb logcat -c
log_success "Logcatクリア完了"

log_info "Logcatフィルタ設定情報:"
echo ""
echo "以下のコマンドでLogcatを監視できます："
echo ""
echo "# 1. リアルタイム監視（ClipFlow関連のみ）"
echo "adb logcat | grep -E '(flutter|VideoComposer|Camera|clipflow)'"
echo ""
echo "# 2. ファイルに保存（すべてのログ）"
echo "adb logcat > /tmp/clipflow_test_\$(date +%Y%m%d_%H%M%S).log"
echo ""
echo "# 3. タイムスタンプ付きでリアルタイム監視"
echo "adb logcat -v time | grep -E '(flutter|VideoComposer)'"
echo ""
echo "# 4. エラーのみ表示"
echo "adb logcat *:E"
echo ""

###############################################################################
# ステップ 9: アプリ起動
###############################################################################

print_section "ステップ 9: アプリ起動"

log_info "アプリを起動します..."
adb shell am start -n com.example.clipflow_android/.MainActivity

log_success "アプリ起動コマンド送信完了"

###############################################################################
# 完了
###############################################################################

print_section "Phase 2 ビルド & インストール完了"

log_success "すべての準備が完了しました！"
echo ""
echo "次のステップ:"
echo "1. デバイス画面でアプリが起動していることを確認"
echo "2. PHASE2_TEST_PLAN.md を参照してテストを実施"
echo "3. Logcatを監視しながらテストを実行"
echo "4. テスト結果をPHASE2_TEST_REPORT.mdに記録"
echo ""
echo "Logcat監視コマンド例:"
echo "  adb logcat | grep -E '(flutter|VideoComposer|Camera)'"
echo ""
log_success "Happy Testing!"
