package com.zeoncre.livewallpaper

import android.content.Context
import android.opengl.Matrix
import android.util.Log
import android.view.Surface
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.gltfio.Animator
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Filament で「部屋」と「キャラ」を描く係。
 * - 部屋もキャラも GLB ファイルから読む（config.json でファイル名を指定）
 * - キャラは config の height に合わせて自動で大きさをそろえ、床の上に立たせる
 */
class SceneRenderer(private val context: Context, private val config: WallpaperConfig) {

    private val engine: Engine = Engine.create()
    private val renderer: Renderer = engine.createRenderer()
    private val scene: Scene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)

    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)

    private var room: FilamentAsset? = null
    private var character: FilamentAsset? = null
    private var animator: Animator? = null
    private var player: ActionPlayer? = null

    private val sun = EntityManager.get().create()
    private val lamp = EntityManager.get().create()
    private var indirectLight: IndirectLight? = null

    private var swapChain: SwapChain? = null
    private var width = 1
    private var height = 1
    private var offsetX = 0.5f

    init {
        view.scene = scene
        view.camera = camera
        view.antiAliasing = View.AntiAliasing.FXAA
        renderer.clearOptions = renderer.clearOptions.apply {
            clear = true
            clearColor = floatArrayOf(0.93f, 0.89f, 0.80f, 1f)
        }
        setupLights()
        room = config.roomFile?.let { loadAsset(it) }?.also { setShadows(it, cast = true, receive = true) }
        character = loadAsset(config.characterFile)?.also { asset ->
            placeCharacter(asset)
            setShadows(asset, cast = true, receive = true)
            setupAnimations(asset)
        }
    }

    private fun setupLights() {
        // 窓からの光（太陽）
        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.95f, 0.86f)
            .intensity(70_000f)
            .direction(-0.35f, -1.0f, -0.55f)
            .sunAngularRadius(1.9f)
            .castShadows(true)
            .shadowOptions(LightManager.ShadowOptions().apply { mapSize = 1024 })
            .build(engine, sun)
        scene.addEntity(sun)

        // 部屋の明かり（あたたかい色の電球）
        LightManager.Builder(LightManager.Type.POINT)
            .color(1.0f, 0.82f, 0.6f)
            .intensity(9_000f)
            .position(0.6f, 2.6f, 1.2f)
            .falloff(7f)
            .build(engine, lamp)
        scene.addEntity(lamp)

        // 部屋全体のやわらかい明るさ（環境光）
        indirectLight = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(1.0f, 0.96f, 0.9f))
            .intensity(22_000f)
            .build(engine)
        scene.indirectLight = indirectLight
    }

    private fun loadAsset(path: String): FilamentAsset? = try {
        val bytes = context.assets.open(path).use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes)
        buffer.rewind()
        assetLoader.createAsset(buffer)?.also { asset ->
            resourceLoader.loadResources(asset)
            asset.releaseSourceData()
            scene.addEntities(asset.entities)
        } ?: run { Log.w(TAG, "$path を3Dモデルとして読めませんでした"); null }
    } catch (e: Exception) {
        Log.w(TAG, "$path を読み込めませんでした", e)
        null
    }

    private fun setShadows(asset: FilamentAsset, cast: Boolean, receive: Boolean) {
        val rm = engine.renderableManager
        for (e in asset.renderableEntities) {
            if (!rm.hasComponent(e)) continue
            val i = rm.getInstance(e)
            rm.setCastShadows(i, cast)
            rm.setReceiveShadows(i, receive)
        }
    }

    /** キャラの大きさを height にそろえ、足元を床(y=0)に合わせて position に置く。 */
    private fun placeCharacter(asset: FilamentAsset) {
        val box = asset.boundingBox
        val c = box.center
        val h = box.halfExtent
        val modelHeight = h[1] * 2f
        val scale = if (modelHeight > 1e-4f && modelHeight.isFinite()) config.characterHeight / modelHeight else 1f
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        val p = config.characterPosition
        Matrix.translateM(m, 0, p[0], p[1], p[2])
        Matrix.rotateM(m, 0, config.characterRotationY, 0f, 1f, 0f)
        Matrix.scaleM(m, 0, scale, scale, scale)
        Matrix.translateM(m, 0, -c[0], -(c[1] - h[1]), -c[2])
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(asset.root), m)

        // 動くキャラは見切れ判定で消えないようにする
        val rm = engine.renderableManager
        for (e in asset.renderableEntities) {
            if (rm.hasComponent(e)) rm.setCulling(rm.getInstance(e), false)
        }
    }

    private fun setupAnimations(asset: FilamentAsset) {
        val anim = asset.instance.animator
        val count = anim.animationCount
        if (count == 0) return
        val names = (0 until count).map { anim.getAnimationName(it) ?: "" }
        val durations = (0 until count).map { anim.getAnimationDuration(it) }
        Log.i(TAG, "このモデルのアニメーション: $names")
        val actions = ActionPlayer.resolve(config.actions, names, durations)
        animator = anim
        player = ActionPlayer(actions, config.randomOrder, config.crossFadeSeconds)
    }

    // ---- 画面（Surface）の出し入れ ----

    fun attachSurface(surface: Surface) {
        detachSurface()
        swapChain = engine.createSwapChain(surface)
    }

    fun resize(w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        view.viewport = Viewport(0, 0, width, height)
        val aspect = width.toDouble() / height
        // 縦長画面では横の見える範囲を基準にする（部屋が狭く見えすぎないように）
        val fovDir = if (aspect < 1.0) Camera.Fov.HORIZONTAL else Camera.Fov.VERTICAL
        camera.setProjection(config.cameraFov.toDouble(), aspect, 0.05, 50.0, fovDir)
    }

    fun detachSurface() {
        swapChain?.let {
            engine.destroySwapChain(it)
            engine.flushAndWait()
        }
        swapChain = null
    }

    /** ホーム画面を左右にめくったときの位置（0〜1）。少しだけカメラを動かして奥行きを出す。 */
    fun setOffset(x: Float) {
        offsetX = x
    }

    fun render(frameTimeNanos: Long, dt: Float) {
        val sc = swapChain ?: return

        val anim = animator
        val pose = player?.update(dt)
        if (anim != null && pose != null) {
            anim.applyAnimation(pose.index, pose.time)
            if (pose.prevIndex >= 0) anim.applyCrossFade(pose.prevIndex, pose.prevTime, pose.fadeAlpha)
            anim.updateBoneMatrices()
        }

        val e = config.cameraEye
        val t = config.cameraTarget
        val shift = (offsetX - 0.5f) * config.parallax
        camera.lookAt(
            (e[0] + shift).toDouble(), e[1].toDouble(), e[2].toDouble(),
            (t[0] + shift * 0.3f).toDouble(), t[1].toDouble(), t[2].toDouble(),
            0.0, 1.0, 0.0,
        )

        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    fun destroy() {
        detachSurface()
        room?.let { assetLoader.destroyAsset(it) }
        character?.let { assetLoader.destroyAsset(it) }
        resourceLoader.destroy()
        assetLoader.destroy()
        materialProvider.destroyMaterials()
        materialProvider.destroy()
        engine.destroyEntity(sun)
        engine.destroyEntity(lamp)
        EntityManager.get().destroy(sun)
        EntityManager.get().destroy(lamp)
        indirectLight?.let { engine.destroyIndirectLight(it) }
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }

    companion object {
        private const val TAG = "SceneRenderer"
    }
}
