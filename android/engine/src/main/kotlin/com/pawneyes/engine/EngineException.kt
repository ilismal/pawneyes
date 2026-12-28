package com.pawneyes.engine

/** Un fallo del motor; el texto para el usuario lo pone la app, en su idioma (#48). */
class EngineException(val reason: Reason, detail: String) : IllegalStateException("$reason: $detail") {
    enum class Reason { UNAVAILABLE, NO_ANSWER, STORAGE }
}
