# StudyScope

基本情報技術者試験の勉強量（学習時間・問題数・正答率）を記録し、前の期間と比べてグラフで見る Android アプリ。

## できること

- **記録**: 「開始」「停止」だけ。停止するとすぐ時間が保存され、そのあと解いた問題数・正解数を入力できる（なしでもよい）。アプリを閉じても計測は続く。時間・問題数の手入力もできる。
- **分析**: 今日／3日／7日／14日。学習時間・問題数・正答率の3つを小さいグラフで並べ、タップすると1つを大きく見られる。前の同じ長さの期間（点線）と比べる。
- **履歴**: 日ごとの一覧。タップで修正・削除。
- **設定**: 試験日（「試験まで◯日」を表示）。
- **ウィジェット（4×2）**: 上に今日の勉強時間と開始／停止。下に直近7日の学習時間・問題数・正答率を色分けした1つのグラフと、右に色の説明（合計と前の7日との比較）。停止を押すとアプリが開き、すぐ時間を保存して問題数を聞く。

記録は端末内（Room）に保存し、設定すると自宅 PC のサーバーと同期する（記録の直後と15分ごと。オフラインのときはつながってから）。

## 構成

- `app/`: Android アプリ（Kotlin、Jetpack Compose、Room、DataStore）。グラフは Compose の Canvas で描画。
  - `analytics/Analytics.kt`: 期間の集計と前期間比（Android に依存しない。`app/src/test` に単体テスト）
- `server/`: 同期用 API サーバー（Go、PostgreSQL、Docker Compose）。使い方は `server/README.md`。

## ビルド

- Android Studio 2025.3.4 (Panda 4) 以降。AGP 9.2、Glance 1.2、compileSdk 37.1、minSdk 26。
- Android Studio でこのフォルダを開いて実行する。
- WSL から: `scripts/gradlew.sh :app:testDebugUnitTest :app:assembleDebug`（Windows 側の Gradle と Android Studio 付属の JDK を使う）。
- 正式版: `scripts/gradlew.sh :app:assembleRelease` → `app/build/outputs/apk/release/app-release.apk`（R8 で縮小）。署名にはリポジトリ直下の `keystore.properties`（コミットしない）が要る:
  ```
  storeFile=<.jks のパス>
  storePassword=...
  keyAlias=...
  keyPassword=...
  ```
  ないときは署名なしの APK になる。
