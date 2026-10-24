package br.com.paravoce.launcher

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import coil3.svg.SvgDecoder

class ParaVoceApp : Application(), SingletonImageLoader.Factory {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        MarcadorInicio.marcar("Application.onCreate")
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            // Aparelho com pouca RAM: cache de memória pequeno; os escudos ficam no disco.
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.10).build() }
            .diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("imagens")).maxSizeBytes(20L * 1024 * 1024).build() }
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { container.okHttp }))
                add(SvgDecoder.Factory())
            }
            .crossfade(false)
            .build()
}
