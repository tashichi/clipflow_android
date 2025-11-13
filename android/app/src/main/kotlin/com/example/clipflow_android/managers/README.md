# データモデル & 永続化実装

## 概要
FlutterプロジェクトのDartコードをKotlinに移植し、SharedPreferencesで永続化する機能を実装しました。

## 実装ファイル

### 1. Models.kt
`/home/user/clipflow_android/android/app/src/main/kotlin/com/example/clipflow_android/models/Models.kt`

#### VideoSegment data class
- **フィールド:**
  - `id: Long` - セグメント識別子
  - `uri: String` - 動画ファイルのパス
  - `timestamp: Date` - 作成日時
  - `cameraPosition: String` - カメラ位置（front/back）
  - `order: Int` - 表示順序（可変）

#### Project data class
- **フィールド:**
  - `id: Long` - プロジェクト識別子
  - `name: String` - プロジェクト名（可変）
  - `segments: MutableList<VideoSegment>` - セグメントリスト（可変）
  - `createdAt: Date` - 作成日時
  - `lastModified: Date` - 最終更新日時（可変）

#### JSON シリアライズ機能
- `toJson()`: オブジェクトをJSONに変換
- `fromJson()`: JSONからオブジェクトを生成
- ISO8601形式で日時をシリアライズ（iOS版と互換性あり）

### 2. SharedPreferencesManager.kt
`/home/user/clipflow_android/android/app/src/main/kotlin/com/example/clipflow_android/managers/SharedPreferencesManager.kt`

#### 主要機能

**基本操作:**
- `loadProjects()` - プロジェクト一覧を読み込み
- `saveProjects()` - プロジェクト一覧を保存

**プロジェクト管理:**
- `createProject(name: String): Project` - 新規プロジェクト作成
- `deleteProject(project: Project)` - プロジェクト削除
- `deleteProjectById(projectId: Long): Boolean` - IDでプロジェクト削除
- `renameProject(project: Project, newName: String)` - プロジェクト名変更
- `renameProjectById(projectId: Long, newName: String): Boolean` - IDでプロジェクト名変更

**検索・更新:**
- `getProjectById(projectId: Long): Project?` - IDでプロジェクトを検索
- `updateProject(project: Project)` - プロジェクトを更新（セグメント追加時など）

**ソート機能:**
- `getProjectsSortedByLastModified(): List<Project>` - 最終更新日時でソート
- `getProjectsSortedByCreated(): List<Project>` - 作成日時でソート

**その他:**
- `clearAllProjects()` - 全プロジェクトをクリア（デバッグ用）

## 使用例

```kotlin
// 初期化（MainActivityなどで）
val prefsManager = SharedPreferencesManager(context)

// プロジェクト一覧を読み込み
prefsManager.loadProjects()

// 新規プロジェクト作成
val project = prefsManager.createProject("My First Project")

// セグメント追加
val segment = VideoSegment(
    id = System.currentTimeMillis(),
    uri = "/path/to/video.mp4",
    timestamp = Date(),
    cameraPosition = "back",
    order = 0
)
project.segments.add(segment)
prefsManager.updateProject(project)

// プロジェクト名変更
prefsManager.renameProject(project, "Updated Project Name")

// プロジェクト削除
prefsManager.deleteProject(project)

// プロジェクト一覧を取得（最終更新日時でソート）
val sortedProjects = prefsManager.getProjectsSortedByLastModified()
```

## データ構造の互換性

- iOS版と同じJSON構造を使用
- ISO8601形式で日時を保存
- SharedPreferencesキー: `"projects"`
- すべてのフィールドがDart版と一致

## 依存関係

- `com.google.code.gson:gson:2.10.1` (すでにbuild.gradle.ktsに追加済み)
- Android SharedPreferences API

## 注意事項

1. SharedPreferencesManagerは初期化後に`loadProjects()`を呼び出す必要があります
2. プロジェクトを変更した後は自動的に保存されます
3. IDは現在時刻のミリ秒を使用（Dart版と同じ）
4. スレッドセーフではないため、メインスレッドでの使用を推奨
