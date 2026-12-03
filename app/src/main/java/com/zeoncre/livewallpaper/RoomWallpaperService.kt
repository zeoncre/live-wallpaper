package com.zeoncre.livewallpaper

import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import com.google.android.filament.gltfio.Gltfio

/**
 * ライブ壁紙の本体。
 * 画面が見えているあいだだけ描画し、見えていないときは止めて電池を節約する。
 */
class RoomWallpaperService : WallpaperService() {

    override fun onCreate() {
        super.onCreate()
        Gltfio.init()
    }

    override fun onCreateEngine(): Engine = RoomEngine()

    inner class RoomEngine : Engine(), Choreographer.FrameCallback {
        private val config = WallpaperConfig.load(this@RoomWallpaperService)
        private var scene: SceneRenderer? = null
        private val choreographer = Choreographer.getInstance()
        private var visible = false
        private var running = false
        private var lastFrame = 0L
        private val minFrameInterval = 1_000_000_000L / config.fps

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            scene = SceneRenderer(this@RoomWallpaperService, config)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            scene?.attachSurface(holder.surface)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            scene?.resize(width, height)
            updateLoop()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            stopLoop()
            scene?.detachSurface()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            updateLoop()
        }

        override fun onOffsetsChanged(
            xOffset: Float, yOffset: Float, xOffsetStep: Float, yOffsetStep: Float,
            xPixelOffset: Int, yPixelOffset: Int,
        ) {
            scene?.setOffset(xOffset)
        }

        override fun onDestroy() {
            stopLoop()
            scene?.destroy()
            scene = null
            super.onDestroy()
        }

        private fun updateLoop() {
            if (visible) startLoop() else stopLoop()
        }

        private fun startLoop() {
            if (running) return
            running = true
            lastFrame = 0L
            choreographer.postFrameCallback(this)
        }

        private fun stopLoop() {
            running = false
            choreographer.removeFrameCallback(this)
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            choreographer.postFrameCallback(this)
            if (lastFrame != 0L && frameTimeNanos - lastFrame < minFrameInterval - 2_000_000L) return
            val dt = if (lastFrame == 0L) 0f else ((frameTimeNanos - lastFrame) / 1e9f).coerceAtMost(0.25f)
            lastFrame = frameTimeNanos
            scene?.render(frameTimeNanos, dt)
        }
    }
}
