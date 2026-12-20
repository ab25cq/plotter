# プライバシーポリシー

Android 版 Plotter（com.ab25cq.plotter） · 開発者 ab25cq · 2026年12月13日制定 · 2026年12月20日更新

## カメラと文字認識

Plotter は、カメラの使用を許可すると映像をプレビューに表示します。記録中は、指定した間隔で枠内の画像から数値を読み取ります。「文字列も読み取る」をオンにすると、文字や記号も記録します。カメラの許可は Android のアプリ設定でいつでも取り消せます。

文字認識は Google ML Kit を使って端末内で行います。Plotter はカメラ映像を写真や動画として保存しません。認識のために画像や読み取り結果を開発者や Google のサーバーへ送信することもありません。

## 端末での保存と削除

読み取り結果と記録時刻は、履歴の表示と CSV 出力のため、削除するまでアプリ専用の領域に保存します。記録を停止して「記録を消去」を選び、確認すると、アプリ内の記録をすべて削除できます。

記録間隔、読み取り角度、文字列と日本語の読み取り設定、カメラの許可を求めたかどうかも端末に保存します。Android の設定でアプリのストレージを消去すると、記録と設定の両方を削除できます。端末の設定によっては、Android がこれらのデータをバックアップまたは別の端末に転送する場合があります。

## CSV ファイル

「CSVを保存」を選ぶと、記録時刻と読み取り結果を指定した場所に保存します。クラウドを選んだ場合は、保存先のサービスがファイルを扱います。アプリ内の記録を消去しても、出力したファイルは残ります。削除する場合は保存先で操作してください。

## 任意の寄付（Google Play）

回転を含むすべての機能を無料で利用できます。寄付ボタンから、1回限りの購入（商品ID「donate」）で開発を支援できます。

Google Play が決済を処理します。Plotter は、購入済みかどうかの確認、購入の承認、再インストール時の購入状態の復元のため、Google Play から商品 ID、購入状態、購入トークンなどを受け取ります。これらはアプリの記録や CSV には保存しません。開発者はアプリを通じてカード番号を取得しません。

アプリの記録を消去しても Google Play の購入履歴は残ります。注文の確認や払い戻しについては [Google Play ヘルプ](https://support.google.com/googleplay/answer/2479637?hl=ja)をご覧ください。

## Google ML Kit の診断情報

ML Kit は、端末や OS の情報、アプリと機能のバージョン、インストールごとの識別子、画像の形式や解像度、入出力のサイズ、処理時間、利用状況、エラーコードなどを HTTPS で Google に送信します。Google はこれらを障害の調査、利用状況の分析、機能の維持・改善、不正利用の検出に使用します。

[ML Kit が収集するデータ](https://developers.google.com/ml-kit/android-data-disclosure?hl=ja) · [Google プライバシーポリシー](https://policies.google.com/privacy?hl=ja)

## お問い合わせと改定

ご質問は開発者 ab25cq の [Plotter の GitHub Issues](https://github.com/ab25cq/plotter/issues) で受け付けます。投稿は公開されますので、個人情報や読み取り履歴の掲載はお控えください。改定時はこのページに変更内容と日付を掲載します。

# Privacy Policy

Plotter for Android (com.ab25cq.plotter) · Developer ab25cq · Effective December 13, 2026 · Updated December 20, 2026

## Camera access and text recognition

With your permission, Plotter displays a live camera preview. While recording, it reads numbers inside the frame at the interval you choose. Turn on “Include text” to record letters and symbols as well. You can revoke camera access at any time in Android’s app settings.

Google ML Kit recognizes text on your device. Plotter does not save camera frames as photos or videos. Neither images nor recognized content are sent to the developer or Google for recognition.

## Storage and deletion

Plotter keeps readings and their timestamps in private app storage until you delete them. It uses these records to display readings and export CSV files. To delete all in-app readings, stop recording, tap “Clear data” and confirm.

Plotter also remembers the recording interval, reading angle, text and Japanese recognition settings, and whether it has requested camera permission. Clearing app storage in Android settings removes both readings and preferences. Depending on your device settings, Android may back up this data or transfer it to another device.

## CSV files

When you tap “Save CSV,” Plotter writes timestamps and readings to the location you choose. If you select a cloud service, that provider handles the file under its own policies. Exported files remain after you clear the in-app readings. Delete those files separately where you saved them.

## Optional donation through Google Play

All features, including rotation, are free. Tap Donate to support development with an optional one-time purchase (product ID “donate”).

Google Play processes the payment. Plotter receives information such as the product ID, purchase status and purchase token from Google Play to check ownership, acknowledge the purchase and restore its status when you reinstall the app. Plotter keeps this information out of your readings and CSV files. The developer does not receive your card number through the app.

Clearing readings leaves your Google Play purchase history intact. See [Google Play Help](https://support.google.com/googleplay/answer/2479637?hl=en) for order and refund information.

## Google ML Kit diagnostics

ML Kit sends technical data to Google over HTTPS. This includes device and operating system details, app and feature versions, installation identifiers, image format and resolution, input and output sizes, processing times, usage events and error codes. Google uses these data to diagnose problems, analyze usage, maintain and improve ML Kit, and detect misuse.

[ML Kit data disclosures](https://developers.google.com/ml-kit/android-data-disclosure) · [Google Privacy Policy](https://policies.google.com/privacy)

## Contact and changes

Contact the developer, ab25cq, through [Plotter’s GitHub Issues](https://github.com/ab25cq/plotter/issues). Posts are public, so please keep personal information and recorded data out of your message. Updates to this policy will appear here with the date of the change.
