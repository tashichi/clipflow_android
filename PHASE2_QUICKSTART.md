# ClipFlow Android - Phase 2: クイックスタートガイド

このガイドは、Phase 2実機テストを素早く開始するための簡易版手順です。

---

## 🚀 5分でスタート

### 前提条件

- Flutter SDK インストール済み
- Android SDK インストール済み（ADB含む）
- AQUOS sense5G をUSBケーブルで接続
- デバイスでUSBデバッグ有効化

---

## ステップ 1: ビルド & インストール（自動）

```bash
# プロジェクトディレクトリへ移動
cd /Users/tanizawakenji/AndroidStudioProjects/ClipFlowVideo

# 自動ビルド & インストールスクリプト実行
./scripts/phase2_build_and_test.sh
```

このスクリプトは以下を自動実行します：
- Flutter環境確認
- APKビルド
- 実機接続確認
- APKインストール
- 権限付与
- アプリ起動

---

## ステップ 2: Logcat監視（別ターミナル）

```bash
# リアルタイム監視
./scripts/phase2_logcat_monitor.sh realtime

# または、ファイルに保存
./scripts/phase2_logcat_monitor.sh file
```

---

## ステップ 3: テスト実行

デバイス画面で以下をテストします：

### 3.1 プロジェクト作成
1. 「+」ボタンをタップ
2. 名前を入力: `Test Project 1`
3. 保存

### 3.2 カメラテスト
1. プロジェクトをタップ
2. 「Camera」ボタンをタップ
3. 権限を許可

### 3.3 1秒録画テスト
1. 「REC」ボタンをタップ
2. 約1秒後に自動停止
3. トースト表示確認
4. 5回繰り返す

### 3.4 再生テスト
1. 「戻る」ボタン
2. 「Play」ボタンをタップ
3. ギャップレス再生確認
4. ループ再生確認

### 3.5 データ永続化テスト
1. アプリを完全終了
2. アプリを再起動
3. プロジェクトとセグメントが保持されているか確認

---

## ステップ 4: テスト結果記録

```bash
# テスト結果をPHASE2_TEST_REPORT.mdに記録
vi PHASE2_TEST_REPORT.md
```

---

## 便利コマンド集

### テストヘルパー読み込み

```bash
# ヘルパー関数を読み込む
source scripts/phase2_test_helpers.sh

# デバイス情報表示
get_device_info

# セグメントファイル一覧
show_segments

# メモリ使用量
show_memory

# ヘルプ表示
show_help
```

### よく使うコマンド

```bash
# アプリ再起動
source scripts/phase2_test_helpers.sh
restart_app

# データクリア（テストリセット）
clear_app_data

# セグメントファイル取得（分析用）
pull_segments ./my_segments

# ログ収集
collect_logs
```

---

## トラブルシューティング

### ビルド失敗

```bash
flutter clean
flutter pub get
./scripts/phase2_build_and_test.sh
```

### ADB接続失敗

```bash
adb kill-server
adb start-server
adb devices
```

### 権限エラー

```bash
source scripts/phase2_test_helpers.sh
grant_permissions
```

---

## 詳細ドキュメント

詳しいテスト手順は以下を参照：
- **詳細テスト計画**: `PHASE2_TEST_PLAN.md`
- **テスト結果レポート**: `PHASE2_TEST_REPORT.md`

---

## Phase 2 完了チェックリスト

- [ ] APKビルド成功
- [ ] 実機インストール成功
- [ ] プロジェクト作成成功
- [ ] カメラ起動成功
- [ ] 1秒録画成功（5セグメント）
- [ ] ギャップレス再生成功
- [ ] データ永続化確認
- [ ] Logcatエラー0件
- [ ] テストレポート記録

---

**Phase 2 完了後、Phase 3（UI改善・最適化）へ進行してください。**
