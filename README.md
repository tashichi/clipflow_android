# ClipFlow Android

純粋なネイティブAndroidアプリ - Kotlin + Jetpack Composeのみ

## 概要

ClipFlowは複数の短い動画クリップを録画して、ギャップレスに結合するネイティブAndroidアプリです。

## 技術スタック

- **言語**: Kotlin 100%
- **UI**: Jetpack Compose
- **録画**: MediaRecorder API
- **動画結合**: MediaMuxer API
- **最小SDK**: 26 (Android 8.0)
- **ターゲットSDK**: 35 (Android 15)

## 機能

1. **動画録画**: MediaRecorderを使用した高品質な動画録画
2. **クリップ管理**: 複数のクリップを録画して保存
3. **動画結合**: MediaMuxerを使用したギャップレスな動画結合
4. **Compose UI**: モダンなJetpack Composeベースのインターフェース

## プロジェクト構造

```
clipflow_android/
├── app/
│   ├── src/
│   │   └── main/
│   │       ├── kotlin/com/example/clipflow_android/
│   │       │   ├── MainActivity.kt          # Jetpack Compose Activity
│   │       │   ├── VideoRecorder.kt         # 録画機能
│   │       │   ├── VideoComposer.kt         # 動画結合機能
│   │       │   └── ui/theme/                # Composeテーマ
│   │       ├── res/                         # Androidリソース
│   │       └── AndroidManifest.xml
│   └── build.gradle.kts                     # アプリレベルのビルド設定
├── build.gradle.kts                         # プロジェクトレベルのビルド設定
├── settings.gradle.kts
└── gradle/
```

## ビルド方法

```bash
# デバッグビルド
./gradlew assembleDebug

# リリースビルド
./gradlew assembleRelease

# インストールして実行
./gradlew installDebug
```

## 必要な権限

- `CAMERA`: カメラアクセス
- `RECORD_AUDIO`: 音声録音
- `WRITE_EXTERNAL_STORAGE`: ストレージ書き込み (Android 12以下)
- `READ_EXTERNAL_STORAGE`: ストレージ読み込み (Android 12以下)

## iOS版との互換性

このアプリはiOS版のClipFlowと同等の機能を持っています:
- ネイティブコードのみ使用
- 高品質な動画録画
- ギャップレスな動画結合

## ライセンス

MIT License
