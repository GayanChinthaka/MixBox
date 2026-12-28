package com.pokerlanka.mixbox

import android.app.Application
import android.content.Context
import com.pokerlanka.mixbox.data.AppRepository
import com.pokerlanka.mixbox.data.LauncherPrefs
import com.pokerlanka.mixbox.data.TvRowsRepository
import com.pokerlanka.mixbox.image.CardArtLoader
import com.pokerlanka.mixbox.image.ImageStore
import com.pokerlanka.mixbox.image.OnlineWallpaper
import com.pokerlanka.mixbox.image.PosterLoader

class LauncherApp : Application() {
    val prefs by lazy { LauncherPrefs(this) }
    val apps by lazy { AppRepository(this) }
    val tvRows by lazy { TvRowsRepository(this) }
    val posters by lazy { PosterLoader(this) }
    val art by lazy { CardArtLoader(this) }
    val images by lazy { ImageStore(this) }
    val online by lazy { OnlineWallpaper(this, prefs, images) }
}

val Context.launcherApp: LauncherApp get() = applicationContext as LauncherApp
