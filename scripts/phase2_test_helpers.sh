#!/bin/bash

###############################################################################
# ClipFlow Android - Phase 2: テストヘルパー関数集
###############################################################################
#
# このスクリプトはPhase 2テストで使用する便利なコマンド集です。
#
# 使用方法:
#   source scripts/phase2_test_helpers.sh
#   [関数名]
#
###############################################################################

# カラー出力
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

# アプリパッケージ名
PACKAGE="com.example.clipflow_android"
APP_DATA_DIR="/data/data/$PACKAGE"

###############################################################################
# デバイス情報取得
###############################################################################

get_device_info() {
    echo "============================================================"
    echo "デバイス情報"
    echo "============================================================"
    echo "モデル: $(adb shell getprop ro.product.model)"
    echo "メーカー: $(adb shell getprop ro.product.manufacturer)"
    echo "Android: $(adb shell getprop ro.build.version.release)"
    echo "API Level: $(adb shell getprop ro.build.version.sdk)"
    echo "CPU ABI: $(adb shell getprop ro.product.cpu.abi)"
    echo "============================================================"
}

###############################################################################
# アプリ関連
###############################################################################

# アプリ起動
launch_app() {
    echo -e "${BLUE}[INFO]${NC} アプリを起動します..."
    adb shell am start -n $PACKAGE/.MainActivity
    echo -e "${GREEN}[SUCCESS]${NC} 起動コマンド送信完了"
}

# アプリ停止
stop_app() {
    echo -e "${BLUE}[INFO]${NC} アプリを停止します..."
    adb shell am force-stop $PACKAGE
    echo -e "${GREEN}[SUCCESS]${NC} アプリ停止完了"
}

# アプリ再起動
restart_app() {
    stop_app
    sleep 1
    launch_app
}

# アプリアンインストール
uninstall_app() {
    echo -e "${YELLOW}[WARNING]${NC} アプリをアンインストールします..."
    adb uninstall $PACKAGE
    echo -e "${GREEN}[SUCCESS]${NC} アンインストール完了"
}

###############################################################################
# データ確認
###############################################################################

# SharedPreferences確認
show_shared_prefs() {
    echo "============================================================"
    echo "SharedPreferences データ"
    echo "============================================================"
    adb shell "run-as $PACKAGE cat $APP_DATA_DIR/shared_prefs/FlutterSharedPreferences.xml" 2>/dev/null || \
        echo -e "${RED}[ERROR]${NC} SharedPreferencesファイルが見つかりません"
    echo "============================================================"
}

# アプリファイル一覧
list_app_files() {
    echo "============================================================"
    echo "アプリファイル一覧"
    echo "============================================================"
    adb shell "run-as $PACKAGE ls -lh $APP_DATA_DIR/app_flutter/" 2>/dev/null || \
        echo -e "${RED}[ERROR]${NC} app_flutterディレクトリが見つかりません"
    echo "============================================================"
}

# セグメントファイル確認
show_segments() {
    echo "============================================================"
    echo "録画セグメント一覧"
    echo "============================================================"
    adb shell "run-as $PACKAGE ls -lh $APP_DATA_DIR/app_flutter/segment_*.mp4" 2>/dev/null || \
        echo "セグメントファイルがありません"
    echo "============================================================"
}

# 統合ファイル確認
show_compositions() {
    echo "============================================================"
    echo "統合ファイル一覧"
    echo "============================================================"
    adb shell "run-as $PACKAGE ls -lh $APP_DATA_DIR/app_flutter/composition_*.mp4" 2>/dev/null || \
        echo "統合ファイルがありません"
    echo "============================================================"
}

###############################################################################
# ファイル取得（デバッグ用）
###############################################################################

# セグメントファイル取得
pull_segments() {
    DEST_DIR=${1:-./downloaded_segments}
    mkdir -p "$DEST_DIR"
    echo -e "${BLUE}[INFO]${NC} セグメントファイルを取得します: $DEST_DIR"

    # ファイル一覧取得
    FILES=$(adb shell "run-as $PACKAGE ls $APP_DATA_DIR/app_flutter/segment_*.mp4" 2>/dev/null)

    for FILE in $FILES; do
        FILENAME=$(basename "$FILE")
        echo "取得中: $FILENAME"
        adb shell "run-as $PACKAGE cat $FILE" > "$DEST_DIR/$FILENAME"
    done

    echo -e "${GREEN}[SUCCESS]${NC} 取得完了: $DEST_DIR"
    ls -lh "$DEST_DIR"
}

# 統合ファイル取得
pull_compositions() {
    DEST_DIR=${1:-./downloaded_compositions}
    mkdir -p "$DEST_DIR"
    echo -e "${BLUE}[INFO]${NC} 統合ファイルを取得します: $DEST_DIR"

    # ファイル一覧取得
    FILES=$(adb shell "run-as $PACKAGE ls $APP_DATA_DIR/app_flutter/composition_*.mp4" 2>/dev/null)

    for FILE in $FILES; do
        FILENAME=$(basename "$FILE")
        echo "取得中: $FILENAME"
        adb shell "run-as $PACKAGE cat $FILE" > "$DEST_DIR/$FILENAME"
    done

    echo -e "${GREEN}[SUCCESS]${NC} 取得完了: $DEST_DIR"
    ls -lh "$DEST_DIR"
}

###############################################################################
# パフォーマンス測定
###############################################################################

# メモリ使用量
show_memory() {
    echo "============================================================"
    echo "メモリ使用量"
    echo "============================================================"
    adb shell dumpsys meminfo $PACKAGE | head -30
    echo "============================================================"
}

# CPU使用率（3回サンプリング）
show_cpu() {
    echo "============================================================"
    echo "CPU使用率（3回サンプリング）"
    echo "============================================================"
    for i in 1 2 3; do
        echo "サンプル $i:"
        adb shell top -n 1 | grep $PACKAGE || echo "プロセスが見つかりません"
        sleep 1
    done
    echo "============================================================"
}

# バッテリー使用状況
show_battery() {
    echo "============================================================"
    echo "バッテリー使用状況"
    echo "============================================================"
    adb shell dumpsys batterystats | grep -A 20 $PACKAGE || echo "データがありません"
    echo "============================================================"
}

###############################################################################
# 権限管理
###############################################################################

# 権限確認
show_permissions() {
    echo "============================================================"
    echo "権限状態"
    echo "============================================================"
    adb shell dumpsys package $PACKAGE | grep -A 10 "requested permissions:" || echo "権限情報が取得できません"
    echo "============================================================"
}

# 権限付与
grant_permissions() {
    echo -e "${BLUE}[INFO]${NC} すべての必要な権限を付与します..."
    adb shell pm grant $PACKAGE android.permission.CAMERA || echo "CAMERA権限付与スキップ"
    adb shell pm grant $PACKAGE android.permission.RECORD_AUDIO || echo "RECORD_AUDIO権限付与スキップ"
    adb shell pm grant $PACKAGE android.permission.WRITE_EXTERNAL_STORAGE || echo "WRITE_EXTERNAL_STORAGE権限付与スキップ"
    adb shell pm grant $PACKAGE android.permission.READ_EXTERNAL_STORAGE || echo "READ_EXTERNAL_STORAGE権限付与スキップ"
    echo -e "${GREEN}[SUCCESS]${NC} 権限付与完了"
}

# 権限取り消し
revoke_permissions() {
    echo -e "${YELLOW}[WARNING]${NC} すべての権限を取り消します..."
    adb shell pm revoke $PACKAGE android.permission.CAMERA
    adb shell pm revoke $PACKAGE android.permission.RECORD_AUDIO
    echo -e "${GREEN}[SUCCESS]${NC} 権限取り消し完了"
}

###############################################################################
# データクリア
###############################################################################

# アプリデータクリア
clear_app_data() {
    echo -e "${YELLOW}[WARNING]${NC} アプリデータをクリアします..."
    adb shell pm clear $PACKAGE
    echo -e "${GREEN}[SUCCESS]${NC} データクリア完了"
}

###############################################################################
# ログ収集
###############################################################################

# フルログ収集
collect_logs() {
    TIMESTAMP=$(date +%Y%m%d_%H%M%S)
    LOG_DIR="./logs/$TIMESTAMP"
    mkdir -p "$LOG_DIR"

    echo -e "${BLUE}[INFO]${NC} ログを収集します: $LOG_DIR"

    # Logcat
    echo "Logcat収集中..."
    adb logcat -d > "$LOG_DIR/logcat.txt"

    # デバイス情報
    echo "デバイス情報収集中..."
    get_device_info > "$LOG_DIR/device_info.txt"

    # アプリ情報
    echo "アプリ情報収集中..."
    adb shell dumpsys package $PACKAGE > "$LOG_DIR/package_info.txt"

    # メモリ情報
    echo "メモリ情報収集中..."
    adb shell dumpsys meminfo $PACKAGE > "$LOG_DIR/meminfo.txt"

    # SharedPreferences
    echo "SharedPreferences収集中..."
    show_shared_prefs > "$LOG_DIR/shared_prefs.txt"

    # ファイル一覧
    echo "ファイル一覧収集中..."
    list_app_files > "$LOG_DIR/app_files.txt"

    echo -e "${GREEN}[SUCCESS]${NC} ログ収集完了: $LOG_DIR"
    ls -lh "$LOG_DIR"
}

###############################################################################
# ビデオ分析（ffprobe必要）
###############################################################################

# ビデオ情報表示
analyze_video() {
    VIDEO_FILE=$1

    if [ -z "$VIDEO_FILE" ]; then
        echo -e "${RED}[ERROR]${NC} 使用方法: analyze_video <video_file>"
        return 1
    fi

    if ! command -v ffprobe &> /dev/null; then
        echo -e "${RED}[ERROR]${NC} ffprobeが見つかりません。FFmpegをインストールしてください。"
        return 1
    fi

    echo "============================================================"
    echo "ビデオ分析: $VIDEO_FILE"
    echo "============================================================"

    echo "基本情報:"
    ffprobe -v error -show_entries format=duration,size,bit_rate -of default=noprint_wrappers=1 "$VIDEO_FILE"

    echo ""
    echo "ストリーム情報:"
    ffprobe -v error -show_entries stream=codec_name,codec_type,width,height,r_frame_rate -of default=noprint_wrappers=1 "$VIDEO_FILE"

    echo "============================================================"
}

###############################################################################
# ヘルプ
###############################################################################

show_help() {
    echo "============================================================"
    echo "ClipFlow Android - Phase 2 テストヘルパー"
    echo "============================================================"
    echo ""
    echo "デバイス情報:"
    echo "  get_device_info         - デバイス情報表示"
    echo ""
    echo "アプリ制御:"
    echo "  launch_app              - アプリ起動"
    echo "  stop_app                - アプリ停止"
    echo "  restart_app             - アプリ再起動"
    echo "  uninstall_app           - アプリアンインストール"
    echo ""
    echo "データ確認:"
    echo "  show_shared_prefs       - SharedPreferences表示"
    echo "  list_app_files          - アプリファイル一覧"
    echo "  show_segments           - セグメントファイル一覧"
    echo "  show_compositions       - 統合ファイル一覧"
    echo ""
    echo "ファイル取得:"
    echo "  pull_segments [dir]     - セグメントファイル取得"
    echo "  pull_compositions [dir] - 統合ファイル取得"
    echo ""
    echo "パフォーマンス:"
    echo "  show_memory             - メモリ使用量表示"
    echo "  show_cpu                - CPU使用率表示"
    echo "  show_battery            - バッテリー使用状況"
    echo ""
    echo "権限管理:"
    echo "  show_permissions        - 権限状態表示"
    echo "  grant_permissions       - 権限付与"
    echo "  revoke_permissions      - 権限取り消し"
    echo ""
    echo "データ管理:"
    echo "  clear_app_data          - アプリデータクリア"
    echo ""
    echo "ログ収集:"
    echo "  collect_logs            - フルログ収集"
    echo ""
    echo "ビデオ分析:"
    echo "  analyze_video <file>    - ビデオ情報表示"
    echo ""
    echo "ヘルプ:"
    echo "  show_help               - このヘルプを表示"
    echo "============================================================"
}

# スクリプト読み込み時にヘルプ表示
if [ "${BASH_SOURCE[0]}" != "${0}" ]; then
    # sourceされた場合
    echo -e "${GREEN}テストヘルパー関数が読み込まれました${NC}"
    echo "ヘルプ表示: show_help"
else
    # 直接実行された場合
    show_help
fi
