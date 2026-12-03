# おへや壁紙（ライブ壁紙の試作品）

お部屋の中で3Dキャラクターが過ごす、Android（Pixel 8a）用のライブ壁紙です。
自分専用のアプリで、Google Play には公開しません。

## APKのダウンロード

main ブランチが更新されるたびに、GitHub Actions が自動でAPKを作り、
[リリース「最新版」](../../releases/tag/latest) に `ohe-ya-kabegami.apk` を置きます。
スマホでこのページを開いてタップすればダウンロードできます。

## しくみ

| 部分 | ファイル |
|---|---|
| 設定（キャラ・部屋・カメラ・動きの順番） | `app/src/main/assets/config.json` |
| キャラの3Dモデル | `app/src/main/assets/models/character.glb` |
| 部屋の3Dモデル | `app/src/main/assets/models/room.glb`（`tools/make_room.py` で作成） |
| 行動の切り替え | `ActionPlayer.kt` |
| 3D描画（Filament） | `SceneRenderer.kt` |
| ライブ壁紙本体 | `RoomWallpaperService.kt` |

3D描画には Google の [Filament](https://github.com/google/filament)（gltfio）を使っています。
GLB形式のモデルとアニメーションをそのまま再生できます。

## キャラや動きを差し替えるには

1. 新しいキャラの GLB（Tripo AI などで作り、骨とアニメーション入りで書き出したもの）を
   `app/src/main/assets/models/` に置く
2. `config.json` の `character.file` をそのファイル名にする
3. `actions` に、モデルに入っているアニメーション名と秒数を並べる

```json
"actions": [
  { "animation": "Idle",     "seconds": 8, "loop": true },
  { "animation": "ReadBook", "seconds": 20, "loop": true },
  { "animation": "DrinkTea" }
]
```

- `seconds` を省くと、アニメーション1回分だけ再生します
- `loop: false` のときは、最後のポーズのまま `seconds` が終わるまで待ちます（座ったまま、など）
- `order` を `"random"` にすると、ランダムな順番になります
- モデルにない名前は飛ばします。キャラは `height`（メートル）に合わせて自動で大きさがそろいます

## 見本モデルのクレジット

- `character.glb`：RobotExpressive — Tomás Laulhé（Quaternius）作、Don McCurdy 改変。CC0 1.0
  （three.js の examples より）
- `room.glb`：このリポジトリの `tools/make_room.py` で生成
