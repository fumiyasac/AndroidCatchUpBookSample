# kakeibo_backend — ミニコラム API

TypeScript で記事の型と初期データを定義し、型チェックを通したデータから `db.json` を再生成して [JSON Server](https://github.com/typicode/json-server) で配信します。

## セットアップ

```bash
npm ci                # package-lock.json から固定バージョンで取得
npm run typecheck     # tsc --noEmit
npm run build:db      # src/columns.ts → db.json を再生成
npm run dev           # db.json を監視しつつ http://127.0.0.1:3000 で配信
npm run dev:lan       # 実機テスト用（0.0.0.0 待受）
```

## エンドポイント

| メソッド | パス | 応答 |
| --- | --- | --- |
| GET | `/columns` | 記事配列（公開日降順→ID昇順） |
| GET | `/columns/{id}` | 記事オブジェクト。存在しないIDは404 |

## 開発機への接続先

| 実行環境 | ベースURL |
| --- | --- |
| iOS Simulator | `http://127.0.0.1:3000` |
| Android Emulator（標準 AVD） | `http://10.0.2.2:3000` |
| 実機 → 開発機 | `http://<開発機のLAN IP>:3000`（`npm run dev:lan` で待受） |

> クライアント側の開発ビルドだけで平文HTTPを許可してください。本番ビルドでは常に HTTPS を使うようにします。
