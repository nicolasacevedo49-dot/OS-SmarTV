package br.com.paravoce.launcher.data.favoritos

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Lista ordenada de pacotes do dock. */
interface FavoritosRepository {
    /** Pacotes na ordem do dock (pode conter apps não instalados: eles só não aparecem). */
    val favoritos: Flow<List<String>>
    suspend fun salvar(pacotes: List<String>)
    suspend fun restaurarPadrao()
}

/** Dock padrão. Só aparecem os que estiverem instalados; os demais entram sozinhos quando instalados. */
val FAVORITOS_PADRAO = listOf(
    "com.netflix.ninja",                       // Netflix
    "com.google.android.youtube.tv",           // YouTube
    "com.amazon.amazonvideo.livingroom",       // Prime Video
    "com.disney.disneyplus",                   // Disney+
    "com.wbd.stream",                          // Max
    "com.hbo.hbonow",                          // HBO Max (app antigo)
    "com.apple.atve.androidtv.appletv",        // Apple TV
    "com.globo.globotv",                       // Globoplay
    "com.spotify.tv.android",                  // Spotify
)

private val Context.dataStore by preferencesDataStore(name = "preferencias")

class DataStoreFavoritosRepository(private val context: Context) : FavoritosRepository {

    private val chave = stringPreferencesKey("favoritos")

    override val favoritos: Flow<List<String>> = context.dataStore.data
        .map { prefs -> prefs[chave]?.split('\n')?.filter { it.isNotBlank() } ?: FAVORITOS_PADRAO }
        .distinctUntilChanged()

    override suspend fun salvar(pacotes: List<String>) {
        context.dataStore.edit { it[chave] = pacotes.distinct().joinToString("\n") }
    }

    override suspend fun restaurarPadrao() {
        context.dataStore.edit { it.remove(chave) }
    }
}
