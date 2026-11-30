# StudyScope

基本情報技術者試験の勉強量（学習時間・問題数・正答率）を記録し、前の期間と比べてグラフで見る Android アプリ。

## できること（v0.1）

- **記録**: 分野を選んでストップウォッチで計測。止めたら解いた数・正解数を入力。アプリを閉じても計測は続く（開始時刻を保存し、通知に経過時間を表示）。あとからの手入力もできる。
- **分析**: 今日／3日／7日／14日 で切り替え。学習時間・問題数・正答率を前の同じ長さの期間と比べる（今日は昨日と時間ごと、それ以外は日ごと）。分野別の内訳も出す。
- **履歴**: 日ごとの一覧。タップで修正・削除。
- **設定**: 試験日（「試験まで あと◯日」を表示）。

記録は端末内（Room）に保存する。サーバーとの同期とホーム画面のウィジェットは今後追加する。

## 構成

- `app/`: Android アプリ（Kotlin、Jetpack Compose、Room、DataStore）。グラフは Compose の Canvas で描画。
  - `analytics/Analytics.kt`: 期間の集計と前期間比（Android に依存しない。`app/src/test` に単体テスト）
- `server/`: 同期用 API サーバー（Go、PostgreSQL）。未作成。

## ビルド

- Android Studio 2025.3.4 (Panda 4) 以降。AGP 9.2、compileSdk 37.1、minSdk 26。
- Android Studio でこのフォルダを開いて実行する。
- WSL から: `scripts/gradlew.sh :app:testDebugUnitTest :app:assembleDebug`（Windows 側の Gradle と Android Studio 付属の JDK を使う）。
