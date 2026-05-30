package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.api.*
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatViewModel(
    application: Application,
    private val repository: ChatRepository
) : AndroidViewModel(application) {

    val allSessions: StateFlow<List<ChatSession>> = repository.allSessions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeSession = MutableStateFlow<ChatSession?>(null)

    val selectedPersona = MutableStateFlow(PersonaType.DOST)

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentMessages: StateFlow<List<ChatMessage>> = activeSession
        .flatMapLatest { session ->
            if (session != null) {
                repository.getMessages(session.id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val isApiKeyConfigured: Boolean
        get() {
            val key = BuildConfig.GEMINI_API_KEY
            return key.isNotEmpty() && 
                   key != "MY_GEMINI_API_KEY" && 
                   !key.startsWith("placeholder", ignoreCase = true)
        }

    init {
        // Automatically set selected persona matching the active session
        viewModelScope.launch {
            activeSession.collect { session ->
                if (session != null) {
                    val pType = try {
                        PersonaType.valueOf(session.persona)
                    } catch (e: Exception) {
                        PersonaType.DOST
                    }
                    selectedPersona.value = pType
                }
            }
        }
    }

    fun selectPersona(personaType: PersonaType) {
        selectedPersona.value = personaType
        val session = activeSession.value
        if (session != null && session.persona != personaType.name) {
            // Update the current session's persona if we switch inside an active session
            viewModelScope.launch {
                val updatedSession = session.copy(persona = personaType.name)
                withContext(Dispatchers.IO) {
                    repository.insertSession(updatedSession)
                }
                activeSession.value = updatedSession
            }
        }
    }

    fun selectSession(session: ChatSession) {
        activeSession.value = session
    }

    fun createNewSession(personaType: PersonaType) {
        viewModelScope.launch {
            val title = "Nayi Guftagu (${personaType.displayName.split(" ")[0]})"
            val session = ChatSession(
                title = title,
                persona = personaType.name
            )
            val id = withContext(Dispatchers.IO) {
                repository.insertSession(session)
            }
            val fullSession = session.copy(id = id)
            activeSession.value = fullSession
            selectedPersona.value = personaType

            // Insert initial warm greeting from this persona
            withContext(Dispatchers.IO) {
                repository.insertMessage(
                    ChatMessage(
                        sessionId = id,
                        role = "model",
                        text = personaType.greeting
                    )
                )
            }
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteSession(sessionId)
            }
            if (activeSession.value?.id == sessionId) {
                activeSession.value = null
            }
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        _errorMessage.value = null

        viewModelScope.launch {
            // 1. Create session if none is active
            var session = activeSession.value
            val isNewChat = session == null
            if (session == null) {
                val title = if (text.length > 25) text.take(22) + "..." else text
                val newSession = ChatSession(
                    title = title,
                    persona = selectedPersona.value.name
                )
                val id = withContext(Dispatchers.IO) {
                    repository.insertSession(newSession)
                }
                session = newSession.copy(id = id)
                activeSession.value = session
            }

            val currentSessionId = session.id

            // 2. Insert User message first
            val userMsg = ChatMessage(sessionId = currentSessionId, role = "user", text = text)
            withContext(Dispatchers.IO) {
                repository.insertMessage(userMsg)
            }

            // Update session title for first message in default-titled session
            if (isNewChat) {
                val updatedTitle = if (text.length > 25) text.take(22) + "..." else text
                withContext(Dispatchers.IO) {
                    repository.updateSessionTitle(currentSessionId, updatedTitle)
                }
            }

            // 3. Perform Offline Safeguard Check
            if (!isApiKeyConfigured) {
                _isGenerating.value = true
                kotlinx.coroutines.delay(1000)
                val offlineWarning = "⚠️ **API Key Missing!**\n\nApka Dost AI active nahi ho saka kyunki Gemini API Key configure nahi hui hai.\n\n👉 **Please set up your key**: Go to the **Secrets panel in Google AI Studio** and add a secret named `GEMINI_API_KEY` with your official key, then restart or refresh the application."
                withContext(Dispatchers.IO) {
                    repository.insertMessage(
                        ChatMessage(
                            sessionId = currentSessionId,
                            role = "model",
                            text = offlineWarning
                        )
                    )
                }
                _isGenerating.value = false
                return@launch
            }

            // 4. Request from API inside background dispatchers
            _isGenerating.value = true
            try {
                // Collect history from reactive live flow values to pass to Gemini
                val messagesHistory = currentMessages.value.filter { it.role == "user" || it.role == "model" }
                val apiContents = messagesHistory.map { msg ->
                    Content(
                        role = msg.role,
                        parts = listOf(Part(text = msg.text))
                    )
                }

                val currentPersona = try {
                    PersonaType.valueOf(session.persona)
                } catch (e: Exception) {
                    PersonaType.DOST
                }

                val request = GenerateContentRequest(
                    contents = apiContents,
                    systemInstruction = Content(parts = listOf(Part(text = currentPersona.systemPrompt))),
                    generationConfig = GenerationConfig(
                        temperature = 0.7f
                    )
                )

                val response = withContext(Dispatchers.IO) {
                    RetrofitClient.service.generateContent(BuildConfig.GEMINI_API_KEY, request)
                }

                val replyText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?: "Maaf kijiye, main is baat ka jawab nahi dhoond saka. Koshish karein dobara poochne ki."

                withContext(Dispatchers.IO) {
                    repository.insertMessage(
                        ChatMessage(
                            sessionId = currentSessionId,
                            role = "model",
                            text = replyText
                        )
                    )
                }
            } catch (e: Exception) {
                val errText = "⚠️ Khata (Error) peish aayi: ${e.localizedMessage ?: "Unknown Network Error"}.\nKoshish karein ke apka internet aur configuration theek ho."
                withContext(Dispatchers.IO) {
                    repository.insertMessage(
                        ChatMessage(
                            sessionId = currentSessionId,
                            role = "model",
                            text = errText
                        )
                    )
                }
                _errorMessage.value = e.localizedMessage
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun clearActiveMessages() {
        val session = activeSession.value ?: return
        viewModelScope.launch {
            val newId = withContext(Dispatchers.IO) {
                repository.deleteSession(session.id)
                repository.insertSession(session.copy(id = 0))
            }
            val fullSession = session.copy(id = newId)
            activeSession.value = fullSession
            withContext(Dispatchers.IO) {
                repository.insertMessage(
                    ChatMessage(
                        sessionId = newId,
                        role = "model",
                        text = selectedPersona.value.greeting
                    )
                )
            }
        }
    }
}
