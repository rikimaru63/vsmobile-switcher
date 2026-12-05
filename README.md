# VS Switcher (Android)

ガンダムVS.モバイルの複数アカウント（バンダイナムコID）を、1つのAndroidアプリ内で**プロファイルごとにCookie完全分離して即切替**できる個人用ブラウザアプリです。

## 主な機能

- **プロファイルごとのCookie / ストレージ完全分離**（AndroidX WebView `MULTI_PROFILE` / `ProfileStore`）
  - 20垢・30垢以上でも裏でWebViewを常駐させず（表示中1プロファイルのみ生成）、メモリ消費を抑えつつ全アカウントのログイン状態を維持
  - バンダイナムコIDのログイン画面を開くと、**現在選択中のプロファイルのメアドと1タップコピーボタン**を自動表示（垢の入れ間違い防止）
- **複数アカウント巡回向けUI**
  - 上部バーの `◀ / ▶` で1タップ巡回
  - 検索・ステータス絞り込み（使用OK / 要注意 / 月曜封印 / 未記録 / アーカイブ）・並び替え対応
  - 20垢以上を一気に登録できる **一括登録（テキスト貼り付け）**
  - 今開いているVS.モバイルの戦績ページを **「共通ホームURL」** に1タップ設定可能
- **ユーザーデータのエクスポート／インポート（ユーザー管理）**
  - 「設定・バックアップ」から `.json` ファイルとして端末ストレージやGoogleドライブへ直接保存・復元可能（クリップボードでのJSONコピー／貼り付けにも対応）
- **月曜リセット＆強制昇格ライン（20戦・70%）管理メモ**
  - 毎週月曜（設定で `7:00 JST` / `0:00 JST` 切替可）に自動で今週カウントをリセット
  - **19戦時点で70%超（14勝5敗など）** や **20戦以上70%以上** を自動で「月曜まで封印（次かざすと昇格）」表示
  - 「勝・敗」入力だけでなく、VS.モバイルの表示どおり「試合数・勝率(%)」からも入力可能

## 端末要件

- Android 8.0 (API 26) 以降
- 端末の **Android System WebView**（または Chrome）が v119 以降（Playストアで通常更新されていれば対応）
- バンダイナムコIDのログイン方式：**メールアドレス＋パスワード**（Google等のSNS連携ログインはGoogle側の仕様でWebView内でブロックされます）

## MacにAndroid SDKを入れずにAPKをビルドする方法（GitHub Actions）

### 1. プライベートリポジトリにpush

GitHubにプライベートリポジトリを作成し、このディレクトリの中身を `main` ブランチへpushします。

### 2. （重要）固定の署名キーをGitHub Secretsに登録

毎回デバッグ署名でビルドすると、将来のアップデート時に上書きインストールできず**20垢のログインCookieが消えてしまいます**。初回だけ個人用の署名キーを作ってSecretsに登録しておくと、ずっと上書き更新できます。

macOS標準の `openssl` だけで（Java不要で）PKCS12キーストアを作成できます：

```bash
openssl req -x509 -newkey rsa:2048 -nodes \
  -keyout release.key -out release.crt -days 10000 \
  -subj "/CN=VSMobileSwitcher"

openssl pkcs12 -export \
  -in release.crt -inkey release.key \
  -out release.keystore -name vsswitcher \
  -passout pass:CHANGE_THIS_PASSWORD

base64 -i release.keystore | pbcopy
```

GitHubリポジトリの **Settings → Secrets and variables → Actions** に以下4つを登録します：

| Secret名 | 値 |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | 上記 `base64` の出力 |
| `ANDROID_KEYSTORE_PASSWORD` | 設定したパスワード（例: `CHANGE_THIS_PASSWORD`） |
| `ANDROID_KEY_ALIAS` | `vsswitcher` |
| `ANDROID_KEY_PASSWORD` | `ANDROID_KEYSTORE_PASSWORD` と同じ値 |

※ローカルの `release.key` / `release.crt` / `release.keystore` はリポジトリにコミットしないでください（`.gitignore` で除外済み）。安全な場所に控えるか、Secrets登録後に削除してください。

### 3. APKをダウンロードしてAndroidへインストール

1. GitHubリポジトリの **Actions** タブ → **Build Android APK** の最新実行を開く
2. 下部の **Artifacts** から `vsmobile-switcher-apk` をAndroidスマホでダウンロード
3. ZIPを解凍し、中の `.apk` をタップしてインストール（「不明なアプリのインストール」を許可）
