package com.pawneyes.app

import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources
import com.pawneyes.chess.PieceLetters
import com.pawneyes.engine.EngineException
import java.util.Locale

/**
 * Idioma de la app (#48): español o inglés, el que el móvil prefiera de los dos; si no prefiere
 * ninguno, inglés. Desde Android 13 se puede elegir otro solo para la app, aquí o en los ajustes
 * del sistema: lo guarda el propio Android.
 */
object Language {
    /** Los idiomas que hay, con su nombre en el propio idioma. Los mismos que en xml/locales_config. */
    val AVAILABLE = listOf("es" to "Español", "en" to "English")

    /**
     * La configuración regional de los textos que se ven, para que los números y las fechas vayan
     * con ellos: con el móvil en francés, los textos salen en inglés y las fechas también.
     */
    fun locale(resources: Resources): Locale {
        val language = resources.getString(R.string.language)
        return resources.configuration.locales[0].takeIf { it.language == language } ?: Locale.forLanguageTag(language)
    }

    /** Las letras de las piezas mientras no se elijan otras en los ajustes. */
    fun letters(locale: Locale): PieceLetters =
        if (locale.language == "es") PieceLetters.SPANISH else PieceLetters.ENGLISH

    @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
    val canChoose: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** El idioma elegido para la app; null si es el del móvil. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun chosen(context: Context): String? =
        context.getSystemService(LocaleManager::class.java).applicationLocales.takeIf { !it.isEmpty }?.get(0)?.language

    /** Android vuelve a crear la pantalla en el idioma nuevo, sin perder lo que haya en ella. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun choose(context: Context, language: String?) {
        context.getSystemService(LocaleManager::class.java).applicationLocales =
            if (language == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language)
    }
}

@Composable
@ReadOnlyComposable
fun textLocale(): Locale = Language.locale(LocalResources.current)

/** Lo que se le dice al usuario de un error: en su idioma si es de los nuestros; si no, lo que diga Android. */
fun Context.errorText(e: Throwable): String = when (e) {
    is EngineException -> getString(when (e.reason) {
        EngineException.Reason.UNAVAILABLE -> R.string.engine_unavailable
        EngineException.Reason.NO_ANSWER -> R.string.engine_no_answer
        EngineException.Reason.STORAGE -> R.string.engine_storage
    })
    is PhotoLoader.UnreadableImage -> getString(R.string.error_image)
    else -> e.message ?: e.javaClass.simpleName
}
