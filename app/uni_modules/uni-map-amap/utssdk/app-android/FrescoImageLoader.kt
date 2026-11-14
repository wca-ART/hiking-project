package uts.sdk.modules.uniMapAmap

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import com.facebook.common.executors.UiThreadImmediateExecutorService
import com.facebook.common.references.CloseableReference
import com.facebook.datasource.DataSource
import com.facebook.drawee.backends.pipeline.Fresco
import com.facebook.imagepipeline.common.ResizeOptions
import com.facebook.imagepipeline.datasource.BaseBitmapDataSubscriber
import com.facebook.imagepipeline.image.CloseableImage
import com.facebook.imagepipeline.request.ImageRequestBuilder

/**
 * 图片加载器（Fresco，与腾讯插件一致）
 * 支持网络地址与本地文件路径；返回 [LoadHandle] 以便在销毁时取消未完成的请求。
 * onSuccess 回传的是位图副本（copy），调用方拥有并可自行回收。
 */
object FrescoImageLoader {

    /**
     * 加载句柄：调用 cancel 关闭底层 DataSource，取消未完成的请求
     */
    class LoadHandle internal constructor(private val dataSource: DataSource<*>?) {
        fun cancel() {
            try {
                dataSource?.close()
            } catch (e: Exception) {
            }
        }
    }

    fun loadBitmap(
        context: Context,
        path: String,
        width: Int?,
        height: Int?,
        onSuccess: (Bitmap) -> Unit,
        onFailure: () -> Unit
    ): LoadHandle {
        initialize(context)
        // uni-app x 的静态图（/static/...）在 APK 里不是文件系统路径：要么是
        // assets/apps/<appid>/www/static/...，要么压根拿不到文件句柄。Fresco 直接
        // File(path) 必然失败，于是所有 marker 都退回同一个蓝色兜底图钉。
        // 这里按三级解析：① 随本模块打包的 drawable（最稳）② APK assets ③ 交给 Fresco。
        if (!path.contains("://")) {
            val fromDrawable = loadFromDrawable(context, path, width, height)
            if (fromDrawable != null) {
                onSuccess(fromDrawable)
                return LoadHandle(null)
            }
            val assetBitmap = loadFromAssets(context, path, width, height)
            if (assetBitmap != null) {
                onSuccess(assetBitmap)
                return LoadHandle(null)
            }
        }
        val source = if (path.startsWith("/")) Uri.fromFile(File(path)) else Uri.parse(path)
        val requestBuilder = ImageRequestBuilder.newBuilderWithSource(source)
        if (width != null && height != null) {
            requestBuilder.setResizeOptions(ResizeOptions(width, height))
        }
        val dataSource = Fresco.getImagePipeline().fetchDecodedImage(requestBuilder.build(), null)
        dataSource.subscribe(
            object : BaseBitmapDataSubscriber() {
                override fun onNewResultImpl(bitmap: Bitmap?) {
                    if (bitmap == null) {
                        onFailure()
                    } else {
                        try {
                            onSuccess(bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, false))
                        } catch (e: Exception) {
                            onFailure()
                        }
                    }
                }

                override fun onFailureImpl(dataSource: DataSource<CloseableReference<CloseableImage>>) {
                    onFailure()
                }
            },
            UiThreadImmediateExecutorService.getInstance()
        )
        return LoadHandle(dataSource)
    }

    /**
     * 从本模块 res/drawable-* 里取图：/static/map/risk-low.png → hiking_map_risk_low。
     * 这条路径不依赖 APK 里 www 资源的具体位置，release 包也一定命中。
     */
    private fun loadFromDrawable(context: Context, path: String, width: Int?, height: Int?): Bitmap? {
        try {
            val file = path.substringAfterLast('/')
            if (!file.endsWith(".png")) {
                return null
            }
            val base = file.removeSuffix(".png").replace('-', '_').replace('.', '_').replace(' ', '_')
            val name = "hiking_map_" + base
            val id = context.resources.getIdentifier(name, "drawable", context.packageName)
            if (id == 0) {
                return null
            }
            val raw = android.graphics.BitmapFactory.decodeResource(context.resources, id) ?: return null
            val w = width ?: raw.width
            val h = height ?: raw.height
            if (w > 0 && h > 0 && (raw.width != w || raw.height != h)) {
                return Bitmap.createScaledBitmap(raw, w, h, true)
            }
            return raw
        } catch (e: Exception) {
            return null
        }
    }

    /** 从 APK assets 里解码 uni-app x 的 /static 图；按目标宽高缩放 */
    private fun loadFromAssets(context: Context, path: String, width: Int?, height: Int?): Bitmap? {
        try {
            val rel = if (path.startsWith("/")) path else "/" + path
            val apps = context.assets.list("apps") ?: return null
            for (id in apps) {
                val assetPath = "apps/" + id + "/www" + rel
                val bytes = try {
                    context.assets.open(assetPath).use { input -> input.readBytes() }
                } catch (e: Exception) {
                    null
                } ?: continue
                val raw = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
                val w = width ?: raw.width
                val h = height ?: raw.height
                if (w > 0 && h > 0 && (raw.width != w || raw.height != h)) {
                    return Bitmap.createScaledBitmap(raw, w, h, true)
                }
                return raw
            }
        } catch (e: Exception) {
            return null
        }
        return null
    }

    private fun initialize(context: Context) {
        synchronized(this) {
            if (!Fresco.hasBeenInitialized()) {
                Fresco.initialize(context.applicationContext)
            }
        }
    }
}
