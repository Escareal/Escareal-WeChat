package com.github.wekite.ui.content

import coil3.ImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.request.CachePolicy
import com.github.wekite.utils.HostInfo

val GlobalImageLoader by lazy {
    ImageLoader.Builder(HostInfo.application)
        .components {
            add(AnimatedImageDecoder.Factory())
        }
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .build()
}
