package com.duang777.phantomloc.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** 进程内的数据入口，由 Application 创建。 */
class AppGraph(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dir = File(context.filesDir, "data")

    val settings = SettingsRepo(JsonStore(File(dir, "settings.json"), Settings.serializer(), Settings(), scope))
    val flags = FlagsRepo(JsonStore(File(dir, "flags.json"), AppFlags.serializer(), AppFlags(), scope))
    val favorites = FavoritesRepo(JsonStore(File(dir, "favorites.json"), ListSerializer(Place.serializer()), emptyList(), scope))
    val history = HistoryRepo(JsonStore(File(dir, "history.json"), ListSerializer(Place.serializer()), emptyList(), scope))
    val routes = RoutesRepo(JsonStore(File(dir, "routes.json"), ListSerializer(SavedRoute.serializer()), emptyList(), scope))
}
