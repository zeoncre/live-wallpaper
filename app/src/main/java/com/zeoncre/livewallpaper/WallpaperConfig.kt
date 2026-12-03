package com.zeoncre.livewallpaper

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * assets/config.json の中身。
 * キャラのモデル・部屋のモデル・カメラ・動きの順番をここで決める。
 * モデルや動きを差し替えるときは config.json を書きかえるだけでよい。
 */
data class WallpaperConfig(
    val characterFile: String = "models/character.glb",
    val characterHeight: Float = 1.4f,
    val characterPosition: FloatArray = floatArrayOf(0f, 0f, 0f),
    val characterRotationY: Float = 0f,
    val roomFile: String? = "models/room.glb",
    val cameraEye: FloatArray = floatArrayOf(0f, 1.35f, 4.2f),
    val cameraTarget: FloatArray = floatArrayOf(0f, 0.85f, 0f),
    val cameraFov: Float = 58f,
    val parallax: Float = 0.35f,
    val fps: Int = 30,
    val randomOrder: Boolean = false,
    val crossFadeSeconds: Float = 0.4f,
    val actions: List<ActionSpec> = emptyList(),
) {
    companion object {
        private const val TAG = "WallpaperConfig"

        fun load(context: Context, path: String = "config.json"): WallpaperConfig = try {
            val text = context.assets.open(path).bufferedReader().use { it.readText() }
            parse(JSONObject(text))
        } catch (e: Exception) {
            Log.w(TAG, "config.json を読めなかったので標準設定を使います", e)
            WallpaperConfig()
        }

        fun parse(json: JSONObject): WallpaperConfig {
            val d = WallpaperConfig()
            val ch = json.optJSONObject("character") ?: JSONObject()
            val room = json.optJSONObject("room")
            val cam = json.optJSONObject("camera") ?: JSONObject()
            val acts = json.optJSONArray("actions") ?: JSONArray()
            return WallpaperConfig(
                characterFile = ch.optString("file", d.characterFile),
                characterHeight = ch.optDouble("height", d.characterHeight.toDouble()).toFloat(),
                characterPosition = ch.optJSONArray("position").toVec3(d.characterPosition),
                characterRotationY = ch.optDouble("rotationY", 0.0).toFloat(),
                roomFile = if (json.has("room") && room == null) null
                    else room?.optString("file")?.takeIf { it.isNotBlank() } ?: d.roomFile,
                cameraEye = cam.optJSONArray("eye").toVec3(d.cameraEye),
                cameraTarget = cam.optJSONArray("target").toVec3(d.cameraTarget),
                cameraFov = cam.optDouble("fov", d.cameraFov.toDouble()).toFloat(),
                parallax = cam.optDouble("parallax", d.parallax.toDouble()).toFloat(),
                fps = json.optInt("fps", d.fps).coerceIn(5, 60),
                randomOrder = json.optString("order", "sequence") == "random",
                crossFadeSeconds = json.optDouble("crossFadeSeconds", d.crossFadeSeconds.toDouble()).toFloat(),
                actions = (0 until acts.length()).mapNotNull { i ->
                    acts.optJSONObject(i)?.let { a ->
                        ActionSpec(
                            animation = a.optString("animation"),
                            seconds = if (a.has("seconds")) a.optDouble("seconds").toFloat() else null,
                            loop = a.optBoolean("loop", false),
                        )
                    }
                },
            )
        }

        private fun JSONArray?.toVec3(default: FloatArray): FloatArray {
            if (this == null || length() < 3) return default
            return FloatArray(3) { optDouble(it, default[it].toDouble()).toFloat() }
        }
    }
}

/**
 * 1つの「行動」。animation はモデルに入っているアニメーション名。
 * seconds を省くとアニメーション1回分の長さになる。
 * loop=false のときは最後のポーズのまま seconds が過ぎるのを待つ（座ったまま、など）。
 */
data class ActionSpec(
    val animation: String,
    val seconds: Float? = null,
    val loop: Boolean = false,
)
