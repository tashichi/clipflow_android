#!/bin/bash

###############################################################################
# ClipFlow Android - Phase 2: Logcat監視スクリプト
###############################################################################
#
# このスクリプトはClipFlowアプリのLogcatをフィルタして表示します。
#
# 使用方法:
#   chmod +x scripts/phase2_logcat_monitor.sh
#   ./scripts/phase2_logcat_monitor.sh [mode]
#
# モード:
#   realtime  : リアルタイムでClipFlow関連ログを表示（デフォルト）
#   file      : ファイルに保存
#   error     : エラーのみ表示
#   benchmark : パフォーマンス測定用
#
###############################################################################

# カラー出力
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
MAGENTA='\033[0;35m'
CYAN='\033[0;36m'
NC='\033[0m' # No Color

# デフォルトモード
MODE=${1:-realtime}

# ログディレクトリ
LOG_DIR="./logs"
mkdir -p "$LOG_DIR"

# タイムスタンプ
TIMESTAMP=$(date +%Y%m%d_%H%M%S)

echo "============================================================"
echo "ClipFlow Android - Logcat監視"
echo "============================================================"
echo "モード: $MODE"
echo "時刻: $(date)"
echo "============================================================"
echo ""

case "$MODE" in
    realtime)
        echo "リアルタイム監視開始（Ctrl+Cで終了）..."
        echo ""
        adb logcat -c  # ログクリア
        adb logcat -v time | grep --line-buffered -E '(flutter|VideoComposer|VideoRecorder|Camera|clipflow)' | while IFS= read -r line; do
            # カラー表示
            if echo "$line" | grep -q "E/"; then
                echo -e "${RED}$line${NC}"
            elif echo "$line" | grep -q "W/"; then
                echo -e "${YELLOW}$line${NC}"
            elif echo "$line" | grep -q "VideoComposer"; then
                echo -e "${GREEN}$line${NC}"
            elif echo "$line" | grep -q "Camera"; then
                echo -e "${CYAN}$line${NC}"
            elif echo "$line" | grep -q "Recording"; then
                echo -e "${MAGENTA}$line${NC}"
            else
                echo "$line"
            fi
        done
        ;;

    file)
        LOG_FILE="$LOG_DIR/clipflow_test_$TIMESTAMP.log"
        echo "ログをファイルに保存します: $LOG_FILE"
        echo "監視開始（Ctrl+Cで終了）..."
        echo ""
        adb logcat -c  # ログクリア
        adb logcat -v time > "$LOG_FILE"
        ;;

    error)
        echo "エラーログのみ表示（Ctrl+Cで終了）..."
        echo ""
        adb logcat -c  # ログクリア
        adb logcat -v time *:E | while IFS= read -r line; do
            echo -e "${RED}$line${NC}"
        done
        ;;

    benchmark)
        BENCH_FILE="$LOG_DIR/clipflow_benchmark_$TIMESTAMP.log"
        echo "パフォーマンス測定ログ保存: $BENCH_FILE"
        echo "以下のキーワードをフィルタします:"
        echo "  - Camera initialization"
        echo "  - Recording started/stopped"
        echo "  - Segment saved"
        echo "  - Composition"
        echo "  - Duration"
        echo ""
        echo "監視開始（Ctrl+Cで終了）..."
        echo ""
        adb logcat -c  # ログクリア
        adb logcat -v time | grep --line-buffered -E '(Camera|Recording|Segment|Composition|Duration|initialize)' | tee "$BENCH_FILE" | while IFS= read -r line; do
            if echo "$line" | grep -q "started"; then
                echo -e "${GREEN}$line${NC}"
            elif echo "$line" | grep -q "stopped\|saved\|complete"; then
                echo -e "${BLUE}$line${NC}"
            elif echo "$line" | grep -q "Duration"; then
                echo -e "${MAGENTA}$line${NC}"
            else
                echo "$line"
            fi
        done
        ;;

    *)
        echo "エラー: 無効なモード: $MODE"
        echo ""
        echo "使用可能なモード:"
        echo "  realtime  : リアルタイムでClipFlow関連ログを表示"
        echo "  file      : ファイルに保存"
        echo "  error     : エラーのみ表示"
        echo "  benchmark : パフォーマンス測定用"
        exit 1
        ;;
esac
