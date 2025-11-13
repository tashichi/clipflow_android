# ClipFlow Android

ClipFlow - 動画セグメント録画 & ギャップレス再生アプリ

## プロジェクト概要

ClipFlowは、複数の動画セグメントを録画し、ギャップレスで再生できるAndroidアプリケーションです。
Flutter + Kotlinネイティブのハイブリッド構成で開発されています。

## Phase 1 実装完了 ✅

**Phase 1: 基盤実装 - ExoPlayerギャップレス再生 & データモデル**

### 実装内容
- ✅ ネイティブAndroid UI (3画面構成)
  - プロジェクト一覧画面
  - カメラ録画画面
  - ギャップレス再生画面
- ✅ データモデル & 永続化 (SharedPreferences)
- ✅ ExoPlayerギャップレス再生エンジン
- ✅ CameraX録画機能
- ✅ 依存関係 & ビルド設定

### 詳細ドキュメント
- [Phase 1実装レポート](PHASE1_IMPLEMENTATION.md)
- [ExoPlayer技術ドキュメント](android/app/src/main/kotlin/com/example/clipflow_android/player/README_EXOPLAYER.md)

## 技術スタック

### Frontend
- **Flutter**: クロスプラットフォームUI
- **Kotlin**: Androidネイティブ実装

### Android Native
- **ExoPlayer (Media3)**: ギャップレス動画再生
- **CameraX**: カメラ録画
- **Material Design 3**: UIデザイン
- **SharedPreferences + Gson**: データ永続化

## プロジェクト構造

```
clipflow_android/
├── lib/ (Flutter)
│   ├── main.dart
│   ├── models/
│   ├── screens/
│   └── managers/
├── android/
│   └── app/src/main/kotlin/com/example/clipflow_android/
│       ├── activities/ (Phase 1: ネイティブUI)
│       │   ├── ProjectListActivity.kt
│       │   ├── CameraActivity.kt
│       │   └── PlayerActivity.kt
│       ├── models/ (Phase 1: データモデル)
│       │   └── Models.kt
│       ├── managers/ (Phase 1: 永続化)
│       │   └── SharedPreferencesManager.kt
│       └── player/ (Phase 1: ExoPlayer)
│           └── ExoPlayerManager.kt
└── PHASE1_IMPLEMENTATION.md
```

## Getting Started

### 前提条件
- Flutter SDK
- Android Studio
- JDK 11+

### セットアップ
```bash
# 依存関係のインストール
flutter pub get

# Androidビルド
flutter build apk

# 実行
flutter run
```

### Phase 1ネイティブアプリの起動
```bash
# Android Studio で android/ フォルダを開く
# ProjectListActivity がLAUNCHERとして設定されています
```

## ブランチ

- **main**: 安定版
- **claude/clipflow-android-phase1-011CV55GKNsH8x3pu8GURjRs**: Phase 1実装完了ブランチ

## ドキュメント

- [Phase 1実装レポート](PHASE1_IMPLEMENTATION.md) - 詳細な実装内容
- [ExoPlayer技術ドキュメント](android/app/src/main/kotlin/com/example/clipflow_android/player/README_EXOPLAYER.md)

## ライセンス

TBD

## コントリビューター

- Phase 1実装: Claude (4サブエージェント並行実装)
