# Motivnavi Link

Motivnavi OS の端末と Bluetooth でつながると、**自動で** スマホの位置（GPS）を送る Android アプリです。
送った位置は、Motivnavi OS の対応アプリ（アプリ内の「対応アプリ一覧」を参照）で使われます。

製作: **エノキ電気 ENOKI ELECTRONICS** — https://enoki.xyz

## 使い方

1. タブレット（Motivnavi OS）とスマホを Bluetooth でペアリングしておく
2. Motivnavi Link を開き、表示に従って権限を許可
   - 位置情報（正確な位置）→ 位置情報「常に許可」→ 付近のデバイス → 通知
   - 「電池の最適化をオフにする」もおすすめ
3. 「接続先を選ぶ」でタブレットを選び、表示される確認画面で許可（コンパニオン端末として登録）
4. 以後は、タブレットと Bluetooth がつながるたびに自動で送信が始まり、切れると止まります
   - 送信中は通知が出ます（通知の「停止」で止められます）
   - タブレット側の対応アプリに 5 分つながらなければ自動で止まります

## 対応アプリ

| アプリ | ID | 使いみち |
|---|---|---|
| レー探（Linux Radar） | `xyz.enoki.motivnavi.radar` | オービス・取締りポイントの警報 |

アプリ内の一覧は `SupportedAppsActivity.kt` の `apps` に追加すると増やせます。

## 仕組み

- 自動開始のきっかけ
  - Bluetooth の接続（ACL / A2DP / ハンズフリー）の通知を受け取る `BtReceiver`
  - Android 12 以降は、コンパニオン端末の接続を OS が知らせる `LinkPresenceService`
- コンパニオン登録（CompanionDeviceManager）をしているので、アプリを開いていなくても
  裏から送信（フォアグラウンドサービス）を始められます
- 送信：`GpsShareService` がタブレットの RFCOMM（UUID `5a1d7e2c-8b3f-4c6a-9e0d-6d6f74697667`）に接続し、
  1 秒ごとに NMEA（`$GPRMC`・`$GPGGA`）を送ります。接続している間だけ GPS を使います
- 位置情報はつながったタブレットにだけ送り、インターネットには送信しません

## ビルド

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # 公開用（署名設定を app/build.gradle.kts に追加してから）
```

必要なもの：JDK 17 以上、Android SDK（compileSdk 36）。対応は Android 8.0（API 26）以上。
