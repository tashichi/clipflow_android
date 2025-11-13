# ClipFlow Android - Phase 2: 実機テスト計画書

**作成日**: 2025-11-13
**対象デバイス**: AQUOS sense5G
**プロジェクトパス**: `/Users/tanizawakenji/AndroidStudioProjects/ClipFlowVideo`

---

## 📋 目標

Phase 2では以下の目標を達成します：

✅ AQUOS sense5G での実機動作確認
✅ 1秒録画機能の正確性検証（Logcat時間測定）
✅ ビデオ再生のギャップレス動作確認
✅ SharedPreferences データ永続化検証
✅ リグレッションテスト（既存機能）
✅ エラー・警告ゼロ達成

---

## 🏗️ Phase 1実装状況の確認

### ✅ 実装済み機能

**Flutter側（Dart）**:
- ✅ `lib/main.dart`: アプリエントリーポイント、画面管理
- ✅ `lib/screens/camera_screen.dart`: Camera機能（1秒自動録画）
- ✅ `lib/screens/player_screen.dart`: VideoPlayer機能（ループ再生）
- ✅ `lib/screens/project_list_screen.dart`: プロジェクト一覧
- ✅ `lib/managers/project_manager.dart`: SharedPreferences統合
- ✅ `lib/services/video_composer_service.dart`: MethodChannel通信
- ✅ `lib/models/project.dart`: データモデル

**Kotlin側（Android Native）**:
- ✅ `MainActivity.kt`: MethodChannel設定
- ✅ `VideoComposer.kt`: MediaMuxerでギャップレス動画合成
- ✅ `VideoRecorder.kt`: MediaRecorder（予備実装）

**依存関係（pubspec.yaml）**:
- ✅ `camera: ^0.11.2` - カメラ録画
- ✅ `video_player: ^2.10.0` - ビデオ再生
- ✅ `shared_preferences: ^2.5.3` - データ永続化
- ✅ `permission_handler: ^12.0.1` - 権限管理
- ✅ `path_provider: ^2.1.5` - ファイルパス取得

**権限設定（AndroidManifest.xml）**:
- ✅ `CAMERA`
- ✅ `RECORD_AUDIO`
- ✅ `WRITE_EXTERNAL_STORAGE`
- ✅ `READ_EXTERNAL_STORAGE`

---

## 🧪 Phase 2: 実機テスト詳細計画

---

## ステップ 1: ビルド環境準備

### 1.1 Flutter環境確認

```bash
# Flutter SDKバージョン確認
flutter --version

# Flutter Doctor実行（環境診断）
flutter doctor -v

# 依存関係更新
cd /home/user/clipflow_android
flutter pub get
```

### 1.2 Gradle環境確認

```bash
# Gradle Wrapper確認
cd /home/user/clipflow_android/android
./gradlew --version

# プロジェクトクリーン
./gradlew clean
```

**期待結果**:
- Flutter SDK 3.x以上
- Android toolchain正常
- Gradle 7.x以上

---

## ステップ 2: APKビルド

### 2.1 デバッグAPKビルド

```bash
cd /home/user/clipflow_android

# Flutter経由でデバッグAPKビルド
flutter build apk --debug

# または Gradle直接実行
cd android
./gradlew assembleDebug
```

### 2.2 APK出力確認

```bash
# APKファイル確認
ls -lh /home/user/clipflow_android/build/app/outputs/flutter-apk/app-debug.apk

# APK情報表示
file /home/user/clipflow_android/build/app/outputs/flutter-apk/app-debug.apk
```

**期待結果**:
- ✅ `app-debug.apk` 生成成功
- ✅ ファイルサイズ 20MB～50MB程度
- ✅ ビルドエラー0件

---

## ステップ 3: 実機接続・インストール

### 3.1 ADB接続確認

```bash
# ADB デバイス確認
adb devices

# デバイス詳細情報
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
```

**期待結果**:
```
List of devices attached
<device-id>    device

AQUOS sense5G
Android 11 or later
```

### 3.2 既存アプリアンインストール（初回のみ）

```bash
# 既存インストール確認
adb shell pm list packages | grep clipflow

# アンインストール（既存がある場合）
adb uninstall com.example.clipflow_android
```

### 3.3 APKインストール

```bash
# APKインストール
adb install -r /home/user/clipflow_android/build/app/outputs/flutter-apk/app-debug.apk

# インストール確認
adb shell pm list packages | grep clipflow
adb shell pm path com.example.clipflow_android
```

**期待結果**:
- ✅ `Success` メッセージ
- ✅ パッケージ登録確認

---

## ステップ 4: Logcat監視準備

### 4.1 Logcatフィルタ設定

```bash
# ClipFlow専用ログフィルタ
adb logcat -c  # ログクリア

# フィルタ1: Flutter + VideoComposer + Camera
adb logcat flutter:V VideoComposer:V VideoRecorder:V CameraScreen:V *:E > /tmp/clipflow_test.log &

# フィルタ2: リアルタイム監視（別ターミナル）
adb logcat | grep -E '(flutter|VideoComposer|Camera|clipflow)'
```

### 4.2 タイムスタンプ付きログ

```bash
# タイムスタンプ付きログ保存
adb logcat -v time > /tmp/clipflow_test_timestamped.log &
```

---

## ステップ 5: 機能テスト実施

---

### テスト 5.1: アプリ起動確認

**手順**:
1. AQUOS sense5G でアプリアイコンをタップ
2. スプラッシュ画面表示確認
3. プロジェクト一覧画面表示確認

**Logcat確認コマンド**:
```bash
adb logcat | grep -i "MainActivity\|flutter"
```

**期待結果**:
- ✅ クラッシュなし
- ✅ プロジェクト一覧画面表示
- ✅ Logcat: `MainActivity: configureFlutterEngine` 確認

---

### テスト 5.2: プロジェクト作成・保存

**手順**:
1. 「+」ボタンをタップ
2. プロジェクト名入力: `Test Project 1`
3. 保存確認

**Logcat確認コマンド**:
```bash
adb logcat | grep -i "SharedPreferences\|saveProjects"
```

**検証ポイント**:
- ✅ プロジェクト作成成功
- ✅ 一覧に表示
- ✅ SharedPreferences保存ログ確認

**データ永続化確認**:
```bash
# SharedPreferencesファイル確認
adb shell run-as com.example.clipflow_android ls /data/data/com.example.clipflow_android/shared_prefs/

# データ内容確認
adb shell run-as com.example.clipflow_android cat /data/data/com.example.clipflow_android/shared_prefs/FlutterSharedPreferences.xml
```

---

### テスト 5.3: カメラ起動確認

**手順**:
1. 作成したプロジェクトをタップ
2. 「Camera」ボタンをタップ
3. 権限ダイアログで「許可」をタップ
4. カメラプレビュー表示確認

**Logcat確認コマンド**:
```bash
adb logcat | grep -i "camera\|permission"
```

**検証ポイント**:
- ✅ カメラ権限要求
- ✅ プレビュー表示
- ✅ 背面カメラ選択
- ✅ Logcat: `Camera initialized` 確認

---

### テスト 5.4: 1秒録画機能テスト（重要）

**手順**:
1. カメラ画面で「REC」ボタンをタップ
2. ボタンが赤く変わり「...」表示確認
3. 約1秒後に自動停止確認
4. トースト表示確認: `Segment 1 recorded (XXX KB)`

**Logcat時間測定コマンド**:
```bash
# 録画開始～終了の時間を測定
adb logcat -v time | grep -E '(startRecording|stopRecording|Recording started|Recording stopped)'
```

**検証ポイント**:
- ✅ 録画開始即座に実行
- ✅ 正確に1秒で自動停止（±100ms許容）
- ✅ セグメントファイル作成確認
- ✅ ファイルサイズ確認（100KB～500KB程度）

**ファイル確認**:
```bash
# 保存されたセグメントファイル確認
adb shell run-as com.example.clipflow_android ls -lh /data/data/com.example.clipflow_android/app_flutter/

# ファイル詳細
adb shell run-as com.example.clipflow_android ls -lh /data/data/com.example.clipflow_android/app_flutter/segment_*.mp4
```

**録画精度測定**:
```bash
# MediaInfoでセグメント時間確認（PC側）
adb pull /data/data/com.example.clipflow_android/app_flutter/segment_*.mp4 /tmp/
ffprobe -v error -show_entries format=duration -of default=noprint_wrappers=1:nokey=1 /tmp/segment_*.mp4
```

**期待結果**:
- ✅ 録画時間: 0.9秒～1.1秒
- ✅ 解像度: 1920x1080 or デバイス対応解像度
- ✅ コーデック: H.264 + AAC

---

### テスト 5.5: 複数セグメント録画

**手順**:
1. 「REC」ボタンを5回連続でタップ
2. 各録画が1秒で自動停止することを確認
3. セグメント数表示: `5 segments` 確認

**Logcat確認コマンド**:
```bash
adb logcat | grep -i "Segment saved"
```

**検証ポイント**:
- ✅ 5個のセグメントファイル作成
- ✅ 各ファイルが正常に保存
- ✅ ファイル名の一意性（タイムスタンプ）
- ✅ order値の正確性（0, 1, 2, 3, 4）

---

### テスト 5.6: ビデオ再生テスト

**手順**:
1. カメラ画面から「戻る」ボタン
2. プロジェクト一覧で「Play」ボタンをタップ
3. ビデオ統合処理の待機
4. 自動再生開始確認

**Logcat確認コマンド**:
```bash
adb logcat | grep -i "VideoComposer\|composition\|muxer"
```

**検証ポイント**:
- ✅ 統合動画作成成功
- ✅ 自動再生開始
- ✅ ループ再生設定
- ✅ Logcat: `Composition complete` 確認

---

### テスト 5.7: ギャップレス再生検証（重要）

**手順**:
1. 再生中の動画を注視
2. セグメント間の継ぎ目確認
3. ループ再生時の継ぎ目確認

**検証ポイント**:
- ✅ セグメント間のギャップなし（黒フレームなし）
- ✅ 音声途切れなし
- ✅ ループ再生時の継ぎ目スムーズ
- ✅ フレームドロップなし

**技術詳細確認**:
```bash
# 統合動画のプロパティ確認
adb shell run-as com.example.clipflow_android ls -lh /data/data/com.example.clipflow_android/app_flutter/composition_*.mp4

# PC側で詳細分析
adb pull /data/data/com.example.clipflow_android/app_flutter/composition_*.mp4 /tmp/
ffprobe -v error -show_frames /tmp/composition_*.mp4 | grep -E '(pkt_pts_time|key_frame)'
```

---

### テスト 5.8: データ永続化確認

**手順**:
1. アプリを完全終了（スワイプで閉じる）
2. アプリを再起動
3. プロジェクトとセグメントが保持されているか確認

**検証ポイント**:
- ✅ プロジェクト名保持
- ✅ セグメント数保持
- ✅ セグメントファイル存在
- ✅ lastModified更新確認

**SharedPreferences確認**:
```bash
adb shell run-as com.example.clipflow_android cat /data/data/com.example.clipflow_android/shared_prefs/FlutterSharedPreferences.xml | grep -i "project"
```

---

### テスト 5.9: プロジェクト削除確認

**手順**:
1. プロジェクト一覧でプロジェクトを長押し
2. 削除ボタンをタップ
3. 削除確認

**検証ポイント**:
- ✅ プロジェクト削除成功
- ✅ 一覧から消える
- ✅ SharedPreferences更新

---

### テスト 5.10: リグレッションテスト

**手順**:
1. 新規プロジェクト作成: `Regression Test`
2. 10セグメント録画
3. 再生確認
4. アプリ再起動後に確認

**検証ポイント**:
- ✅ 全機能正常動作
- ✅ メモリリーク無し
- ✅ クラッシュ無し

---

## ステップ 6: パフォーマンス測定

### 6.1 CPU/メモリ使用率

```bash
# CPU使用率監視
adb shell top -n 1 | grep clipflow

# メモリ使用量
adb shell dumpsys meminfo com.example.clipflow_android

# バッテリー使用率
adb shell dumpsys batterystats | grep clipflow
```

### 6.2 録画パフォーマンス

**測定項目**:
- カメラ起動時間: 起動ボタン～プレビュー表示
- 録画開始レイテンシ: RECボタン～録画開始
- 録画停止時間: 停止～ファイル保存完了
- ファイル書き込み時間

**Logcatベンチマーク**:
```bash
adb logcat -v time | grep -E '(Camera|Recording|Segment)' | tee /tmp/benchmark.log
```

### 6.3 再生パフォーマンス

**測定項目**:
- 統合処理時間: 5セグメント→統合完了
- 再生開始時間: Play～再生開始
- フレームレート: 再生中のFPS

---

## ステップ 7: エラー・警告確認

### 7.1 Logcatエラーフィルタ

```bash
# エラーのみ表示
adb logcat *:E

# 警告以上
adb logcat *:W

# ClipFlow関連のエラー
adb logcat | grep -i "error\|exception\|crash\|fatal" | grep -i clipflow
```

### 7.2 ANR（Application Not Responding）確認

```bash
# ANR発生確認
adb shell ls /data/anr/

# ANRログ取得（発生時）
adb pull /data/anr/traces.txt /tmp/
```

### 7.3 クラッシュログ確認

```bash
# Tombstoneファイル確認
adb shell ls /data/tombstones/

# クラッシュログ取得（発生時）
adb pull /data/tombstones/ /tmp/
```

---

## ステップ 8: DoD（Definition of Done）確認

### チェックリスト

- [ ] ✅ APKビルド成功
- [ ] ✅ 実機インストール成功
- [ ] ✅ アプリ起動成功
- [ ] ✅ プロジェクト作成・保存成功
- [ ] ✅ カメラ起動成功
- [ ] ✅ 1秒録画成功（時間精度確認）
- [ ] ✅ 複数セグメント録画成功
- [ ] ✅ ビデオ統合成功
- [ ] ✅ ギャップレス再生成功
- [ ] ✅ データ永続化成功
- [ ] ✅ アプリ再起動後データ保持
- [ ] ✅ Logcatエラー0件
- [ ] ✅ ANR/クラッシュ0件
- [ ] ✅ メモリリーク無し

---

## ステップ 9: テスト結果レポート作成

### レポートテンプレート

作成ファイル: `PHASE2_TEST_REPORT.md`

```markdown
# ClipFlow Android - Phase 2 テスト結果レポート

**テスト日時**: YYYY-MM-DD HH:MM
**テストデバイス**: AQUOS sense5G
**Androidバージョン**: X.X
**APKバージョン**: 1.0.0+1

## テスト結果サマリー

| テスト項目 | 結果 | 備考 |
|-----------|------|------|
| APKビルド | ✅ PASS | - |
| 実機インストール | ✅ PASS | - |
| アプリ起動 | ✅ PASS | - |
| プロジェクト作成 | ✅ PASS | - |
| カメラ起動 | ✅ PASS | - |
| 1秒録画 | ✅ PASS | 実測: 1.02秒 |
| 複数セグメント録画 | ✅ PASS | 5セグメント成功 |
| ビデオ統合 | ✅ PASS | - |
| ギャップレス再生 | ✅ PASS | 継ぎ目なし確認 |
| データ永続化 | ✅ PASS | - |
| エラー確認 | ✅ PASS | エラー0件 |

## パフォーマンス測定結果

- カメラ起動時間: XXms
- 録画開始レイテンシ: XXms
- 統合処理時間（5セグメント）: XXms
- メモリ使用量: XXX MB

## 発見された問題

### 重大（Blocker）
- なし

### 中程度（Major）
- なし

### 軽微（Minor）
- なし

## 結論

Phase 2のすべてのテスト項目をクリアしました。
AQUOS sense5Gでの動作確認完了。Phase 3へ進行可能。
```

---

## ステップ 10: Git コミット＆プッシュ

### 10.1 変更確認

```bash
cd /home/user/clipflow_android
git status
git diff
```

### 10.2 コミット

```bash
git add .
git commit -m "Phase 2完了 - 実機テスト・検証完了

- AQUOS sense5G での動作確認完了
- 1秒録画機能テスト成功
- ギャップレス再生確認完了
- データ永続化検証完了
- エラー0件達成
- Phase 2テスト計画書作成"
```

### 10.3 プッシュ

```bash
git push -u origin claude/clipflow-phase2-device-testing-011CV5B1GRJGJbTuQxzqQxP8
```

---

## 📊 成功基準

### 必須要件（Must Have）

- ✅ APKビルド成功率 100%
- ✅ 実機起動成功率 100%
- ✅ 1秒録画精度 ±100ms
- ✅ ギャップレス再生（黒フレーム0）
- ✅ データ永続化成功率 100%
- ✅ クラッシュ率 0%

### 推奨要件（Should Have）

- ✅ カメラ起動時間 < 2秒
- ✅ 録画開始レイテンシ < 500ms
- ✅ 統合処理時間（5セグメント）< 3秒
- ✅ メモリ使用量 < 200MB

---

## 🔧 トラブルシューティング

### 問題1: APKビルド失敗

**症状**: `flutter build apk` 失敗

**解決策**:
```bash
flutter clean
flutter pub get
flutter build apk --debug --verbose
```

### 問題2: ADB接続失敗

**症状**: `adb devices` で表示されない

**解決策**:
1. USB デバッグ有効化確認
2. USBケーブル再接続
3. ADB再起動: `adb kill-server && adb start-server`

### 問題3: カメラ権限拒否

**症状**: カメラが起動しない

**解決策**:
```bash
# 権限を手動付与
adb shell pm grant com.example.clipflow_android android.permission.CAMERA
adb shell pm grant com.example.clipflow_android android.permission.RECORD_AUDIO
```

### 問題4: 録画時間が不正確

**症状**: 1秒より短い/長い

**調査**:
```bash
adb logcat | grep -E '(startRecording|stopRecording)' -A 5 -B 5
```

**解決策**:
- `camera_screen.dart:100` の `Duration(seconds: 1)` を調整
- デバイス固有の遅延を考慮

### 問題5: ギャップレス再生失敗

**症状**: セグメント間に黒フレーム

**調査**:
```bash
adb logcat | grep VideoComposer
```

**解決策**:
- `VideoComposer.kt:61` の `setOrientationHint(90)` 確認
- タイムスタンプ調整確認（`copyTrack`関数）

---

## 📚 参考資料

### ドキュメント

- [Flutter Camera Plugin](https://pub.dev/packages/camera)
- [Flutter Video Player](https://pub.dev/packages/video_player)
- [Android MediaMuxer](https://developer.android.com/reference/android/media/MediaMuxer)
- [Android CameraX](https://developer.android.com/training/camerax)

### ログ分析コマンド集

```bash
# 全ログ保存
adb logcat > /tmp/full_log.txt

# タグ別フィルタ
adb logcat -s flutter VideoComposer

# 時間範囲フィルタ
adb logcat -v time | awk '/13:00:00/,/13:10:00/'

# エラーのみカウント
adb logcat *:E | wc -l
```

---

## ✅ Phase 2完了条件

Phase 2は以下の条件をすべて満たした場合に完了とします：

1. ✅ APKビルド成功
2. ✅ 実機インストール成功
3. ✅ 全機能テスト成功（5.1～5.10）
4. ✅ Logcatエラー0件
5. ✅ パフォーマンス基準達成
6. ✅ テスト結果レポート作成
7. ✅ Git コミット＆プッシュ完了

---

**次のステップ**: Phase 3（UI改善・最適化）へ進行

---

*End of Phase 2 Test Plan*
