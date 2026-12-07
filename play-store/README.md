# Google Play ストア掲載用の素材

Motivnavi Link を Google Play に掲載するための画像と説明文です。

## 画像

| ファイル                                  | 用途                             | サイズ・形式                       |
| ----------------------------------------- | -------------------------------- | ---------------------------------- |
| `icon-512.png`                            | アプリのアイコン                 | 512×512、PNG（32ビット）           |
| `feature-graphic.png`                     | フィーチャー グラフィック（サムネイル） | 1024×500、PNG（透過なし）    |
| `screenshots/01-main.png` 〜 `06-privacy.png` | スマートフォンのスクリーンショット（説明文入り） | 1080×1920、PNG（9:16） |
| `screenshots/raw/*.png`                   | 説明文なしの画面だけの版         | 1080×1920、PNG                     |

- アイコンは角を丸めずに正方形のまま作っています（角の丸めは Google Play が自動で行います）。
- スクリーンショットは、アプリの画面（`Ui.kt`・`MainActivity.kt`・`SupportedAppsActivity.kt`）の文言・色・余白をそのまま HTML で再現したものです。端末名・MACアドレス・速度などは見本の値です。実機で撮った画面に差し替える場合は、`screenshots/raw/` と同じ場面を撮ると説明文とずれません。
- 掲載するスクリーンショットは 2〜8 枚です。おすすめの順番はファイル名の番号順です。
- `src/` に元の HTML と SVG があります。`python3 src/render.py` で全部作り直せます（Python の playwright と Chrome が必要）。

## ストアの掲載情報

### アプリ名（30文字以内）

```
Motivnavi Link
```

### 簡単な説明（80文字以内）

```
車に乗るだけで、スマホのGPS位置をBluetoothでカーナビタブレットへ自動転送
```

### 詳しい説明（4000文字以内）

```
Motivnavi Link は、Androidスマホの位置（GPS）を、Bluetoothでつないだ「Motivnavi OS」のタブレットへ自動で送るアプリです。

中古の2 in 1タブレットをカーナビにする Motivnavi OS では、タブレットにGPSが付いていないことがほとんどです。Motivnavi Link を入れておくと、車に乗ってタブレットとBluetoothでつながるたびに、スマホが自動で位置を送ります。タブレット側のオービス警報アプリ「レー探」が、この位置を使ってオービスや取締りスポットをお知らせします。

■ 主な特長
・乗るだけで自動で送信
　Bluetoothでタブレットとつながると自動で送信を始め、切れると自動で止まります。アプリを開く必要はありません。
・裏で動いても電池にやさしく
　GPSを使うのは、タブレットとつながっている間だけです。送信中は通知でお知らせし、通知から止めることもできます。
・インターネットには送信しません
　位置は、Bluetoothでつながった、あなたが選んだタブレットにだけ送ります。開発者のサーバーなどには一切送りません。広告もありません。
・設定はかんたん
　画面の手順どおりに権限を許可して、ペアリング済みのタブレットを選ぶだけです。

■ 対応アプリ（Motivnavi OS 側）
・レー探（Linux Radar）… 固定オービスや取締りスポットに近づくと、音と画面で知らせるオービス警報アプリ
対応アプリは今後増やしていきます。

■ 使い方
1. タブレットでレー探を開き、「スマホ連携」→「Bluetoothを準備する」を押します。
2. スマホの「設定 → Bluetooth」で、タブレットとペアリングします。
3. Motivnavi Link を開き、表示に従って権限を許可します。
4. 「接続先を選ぶ」でタブレットを選び、確認画面で許可します。
あとは、タブレットとBluetoothでつながるたびに自動で位置が届きます。

■ 必要な権限について
・位置情報（「常に許可」）… アプリを開いていないときも、タブレットに位置を送るために使います。位置はタブレットにだけ送り、保存やインターネットへの送信はしません。
・付近のデバイス … 登録したタブレットとBluetoothでつなぐために使います。
・通知 … 送信中であることを通知でお知らせするために使います。
「電池の最適化」をオフにすると、より安定して自動で送信できます（任意）。

■ 動作環境
・Android 8.0 以上（Bluetooth が必要です）
・送信先：Motivnavi OS と対応アプリが入ったタブレットやパソコン

Motivnavi OS について：https://motivnavi.enoki.xyz/
ソースコード：https://github.com/jikantoki/motivnavi-link

製作：エノキ電気 ENOKI ELECTRONICS
```

### そのほかの項目

| 項目                   | 入力する内容                                       |
| ---------------------- | -------------------------------------------------- |
| アプリのカテゴリ       | 地図／ナビ                                         |
| タグ                   | ナビ、GPS、ドライブ など                           |
| ウェブサイト           | https://motivnavi.enoki.xyz/link/                  |
| プライバシーポリシー   | https://enoki.xyz/privacy （Motivnavi Link の項目があるか確認してください） |
| 広告                   | 含まない                                           |
| アプリのアクセス権     | 制限なし（ログイン不要）                           |
| 対象年齢               | 18歳以上を推奨（運転者向けのため）                 |
| コンテンツのレーティング | アンケートでは暴力・性的表現などすべて「いいえ」、位置情報の共有は「はい」 |

## データ セーフティ（入力の目安）

Google Play では、アプリが端末の外へデータを送ることを「収集」と呼びます。送り先が自分の別の端末（Bluetooth）でも端末の外に出るため、正直に申告しておくのが無難です。

| 質問                                       | 回答                                         |
| ------------------------------------------ | -------------------------------------------- |
| ユーザーデータを収集または共有するか       | はい                                         |
| 送信時に暗号化されているか                 | はい（Bluetooth のセキュア接続で送信）       |
| ユーザーがデータの削除をリクエストできるか | いいえ（開発者側でデータを保存しないため）   |
| 位置情報 › 正確な位置情報                  | 収集：はい／共有：いいえ                     |
| 　一時的な処理か                           | はい（メモリ上でのみ使い、保存しない）       |
| 　必須か任意か                             | 必須（アプリの中心となる機能のため）         |
| 　目的                                     | アプリの機能                                 |
| そのほかのデータ                           | すべて「収集しない」                         |

## 審査で必要になる申告

### バックグラウンドでの位置情報（ACCESS_BACKGROUND_LOCATION）

「アプリのコンテンツ → 位置情報の権限」で申告します。審査用の動画（YouTube の限定公開リンクなど、30秒程度）が必要です。動画では次を映してください。

1. アプリ内の説明（「位置情報を『常に許可』にしてください」のダイアログ）と、OS の権限画面で「常に許可」を選ぶところ
2. スマホの画面を消した（アプリを閉じた）状態で、タブレットとBluetoothがつながると通知が出て送信が始まるところ
3. タブレットのレー探で、スマホの位置が使われているところ

申告文の例（英語での入力が通りやすいです）：

```
Motivnavi Link sends the phone's GPS location to the user's own in-car tablet running Motivnavi OS over Bluetooth, so that the tablet (which has no GPS) can show speed camera alerts in the "Linux Radar" app.
Sharing starts automatically when the phone connects to the registered tablet via Bluetooth, usually while the phone is in a pocket or bag with the app closed. Background location is required to start sending the location without the user opening the app every time they get in the car.
The location is sent only to the tablet selected by the user over a Bluetooth connection. It is never sent to the internet or to the developer, and it is not stored. Sharing stops automatically when the Bluetooth connection is lost, and an ongoing notification is shown while sharing.
```

### フォアグラウンド サービス（location / connectedDevice）

「アプリのコンテンツ → フォアグラウンド サービスの権限」で、`FOREGROUND_SERVICE_LOCATION` と `FOREGROUND_SERVICE_CONNECTED_DEVICE` の用途を申告します。上の動画を使い回せます。用途は「位置情報の共有（Bluetoothでつながった車載機器への送信）」です。

### 電池の最適化の除外（REQUEST_IGNORE_BATTERY_OPTIMIZATIONS）

Google Play のポリシーでは、この権限は「中心となる機能が電池の最適化で動かなくなるアプリ」にだけ認められています。審査で指摘された場合は、マニフェストからこの権限を外し、ボタンでは `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`（電池の最適化の一覧画面）を開くようにすると通りやすくなります。
