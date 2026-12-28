package com.henry.rostros

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).personaDao()
    val personas = dao.todas().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun registrar(nombre: String, contacto: String, embedding: FloatArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching { dao.insertar(Persona(nombre = nombre.trim(), contacto = contacto.trim(), embedding = embedding)) }
                .map { Unit }
        }

    fun borrar(persona: Persona) = viewModelScope.launch(Dispatchers.IO) { dao.borrar(persona) }
    fun borrarTodas() = viewModelScope.launch(Dispatchers.IO) { dao.borrarTodas() }

    fun identificar(embedding: FloatArray, umbral: Float = 0.42f): Persona? {
        var mejor: Persona? = null
        var mejorScore = umbral
        for (p in personas.value) {
            val s = FaceEngine.cosine(embedding, p.embedding)
            if (s > mejorScore) { mejorScore = s; mejor = p }
        }
        return mejor
    }
}
