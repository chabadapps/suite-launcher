package com.labkowski.launcher

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory

/** Pictures already seen come straight from the box, without asking the server again. */
class SuiteApp : Application(), ImageLoaderFactory {
    override fun newImageLoader() = ImageLoader.Builder(this).respectCacheHeaders(false).build()
}
