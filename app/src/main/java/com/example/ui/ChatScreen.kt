package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChatMessage
import com.example.data.ChatSession
import com.example.data.PersonaType
import kotlinx.coroutines.launch

// Color definition tokens for unique personas
object PersonaColors {
    data class Tone(val primary: Color, val container: Color, val onContainer: Color)

    val colorsMap = mapOf(
        PersonaType.DOST to Tone(
            primary = Color(0xFF00796B),
            container = Color(0xFFE0F2F1),
            onContainer = Color(0xFF004D40)
        ),
        PersonaType.USTAD to Tone(
            primary = Color(0xFF0277BD),
            container = Color(0xFFE1F5FE),
            onContainer = Color(0xFF01579B)
        ),
        PersonaType.SHAYAR to Tone(
            primary = Color(0xFF6A1B9A),
            container = Color(0xFFF3E5F5),
            onContainer = Color(0xFF4A148C)
        ),
        PersonaType.TAJURBA_KAAR to Tone(
            primary = Color(0xFFD84315),
            container = Color(0xFFFBE9E7),
            onContainer = Color(0xFF5D4037)
        )
    )

    fun getTone(type: PersonaType): Tone = colorsMap[type] ?: Tone(
        primary = Color(0xFF673AB7),
        container = Color(0xFFEDE7F6),
        onContainer = Color(0xFF311B92)
    )
}

// Preset Prompts helper list
data class PresetPrompt(val title: String, val text: String, val icon: String, val category: String)

val presetPromptsList = listOf(
    PresetPrompt(
        title = "Roman Urdu Grammar",
        text = "Mera ye sentence correct karein: 'He speak English very good.' Iska behtar option Roman Urdu mein samjhaen.",
        icon = "✍️",
        category = "Education"
    ),
    PresetPrompt(
        title = "Beautiful Shayari",
        text = "Mujhe pakiza dosti ke ehsaas par ek khoobsurat shayarana gazal ya kavita likh kar sunaen.",
        icon = "✨",
        category = "Shayari"
    ),
    PresetPrompt(
        title = "Explaining Physics",
        text = "Quantum Physics ko ek 8 saal ke bache ke liye aasan tareeqe se ek roz-marra ki misal ke sath samjhaen.",
        icon = "💡",
        category = "Explain"
    ),
    PresetPrompt(
        title = "Business Pitch Outline",
        text = "Naye chai stall startup ke liye marketing aur customer acquisition plan ki actionable check-list banayen.",
        icon = "💼",
        category = "Business"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    val sessions by viewModel.allSessions.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val messages by viewModel.currentMessages.collectAsState()
    val isGenerating by viewModel.isGenerating.collectAsState()
    val selectedPersona by viewModel.selectedPersona.collectAsState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Automatically scroll to the bottom of the feed whenever messages update
    LaunchedEffect(messages.size, isGenerating) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Adaptive design check - displays lateral menu if width is expanded
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTablet = maxWidth > 680.dp

        if (isTablet) {
            // Adaptive Dual-Pane Layout: Left Fixed Sidebar, Right Chat view
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .width(280.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 2.dp
                ) {
                    SidebarContent(
                        sessions = sessions,
                        activeSession = activeSession,
                        selectedPersona = selectedPersona,
                        onSessionSelect = { session ->
                            viewModel.selectSession(session)
                        },
                        onSessionDelete = { id ->
                            viewModel.deleteSession(id)
                        },
                        onNewChatClick = { persona ->
                            viewModel.createNewSession(persona)
                        }
                    )
                }

                Divider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                )

                Box(modifier = Modifier.weight(1f)) {
                    MainChatArea(
                        activeSession = activeSession,
                        messages = messages,
                        isGenerating = isGenerating,
                        selectedPersona = selectedPersona,
                        inputText = inputText,
                        isApiKeyConfigured = viewModel.isApiKeyConfigured,
                        onInputTextChanged = { inputText = it },
                        onSendMessage = {
                            viewModel.sendMessage(inputText)
                            inputText = ""
                        },
                        onClearChat = {
                            viewModel.clearActiveMessages()
                            Toast.makeText(context, "Guftagu saaf kar di gayi", Toast.LENGTH_SHORT).show()
                        },
                        onSelectPersona = { viewModel.selectPersona(it) },
                        onPromptTap = { promptText ->
                            inputText = promptText
                        },
                        toggleNavigation = {
                            // No-op or notification in dual pane mode as navigation sidebar is permanently open
                        },
                        isTabletMode = true,
                        clipboardManager = clipboardManager
                    )
                }
            }
        } else {
            // Mobile Mode Layout: Drawer + Active Screen (Standard M3 Navigation layout)
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        SidebarContent(
                            sessions = sessions,
                            activeSession = activeSession,
                            selectedPersona = selectedPersona,
                            onSessionSelect = { session ->
                                viewModel.selectSession(session)
                                coroutineScope.launch { drawerState.close() }
                            },
                            onSessionDelete = { id ->
                                viewModel.deleteSession(id)
                            },
                            onNewChatClick = { persona ->
                                viewModel.createNewSession(persona)
                                coroutineScope.launch { drawerState.close() }
                            }
                        )
                    }
                }
            ) {
                MainChatArea(
                    activeSession = activeSession,
                    messages = messages,
                    isGenerating = isGenerating,
                    selectedPersona = selectedPersona,
                    inputText = inputText,
                    isApiKeyConfigured = viewModel.isApiKeyConfigured,
                    onInputTextChanged = { inputText = it },
                    onSendMessage = {
                        viewModel.sendMessage(inputText)
                        inputText = ""
                    },
                    onClearChat = {
                        viewModel.clearActiveMessages()
                        Toast.makeText(context, "Guftagu saaf kar di gayi", Toast.LENGTH_SHORT).show()
                    },
                    onSelectPersona = { viewModel.selectPersona(it) },
                    onPromptTap = { promptText ->
                        inputText = promptText
                    },
                    toggleNavigation = {
                        coroutineScope.launch {
                            if (drawerState.isClosed) drawerState.open() else drawerState.close()
                        }
                    },
                    isTabletMode = false,
                    clipboardManager = clipboardManager
                )
            }
        }
    }
}

// Side Drawers / Panels Layout
@Composable
fun SidebarContent(
    sessions: List<ChatSession>,
    activeSession: ChatSession?,
    selectedPersona: PersonaType,
    onSessionSelect: (ChatSession) -> Unit,
    onSessionDelete: (Long) -> Unit,
    onNewChatClick: (PersonaType) -> Unit,
    modifier: Modifier = Modifier
) {
    var isNewChatDropdownExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        // App Identity Brand
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ChatBubble,
                contentDescription = "Dost AI Logo",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Dost AI Threads",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // New Chat Dropdown trigger
        Box {
            Button(
                onClick = { isNewChatDropdownExpanded = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_chat_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Nayi Guftagu"
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Nayi Guftagu Karein", fontWeight = FontWeight.Bold)
            }

            DropdownMenu(
                expanded = isNewChatDropdownExpanded,
                onDismissRequest = { isNewChatDropdownExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Dost (Friendly Companion)") },
                    onClick = {
                        isNewChatDropdownExpanded = false
                        onNewChatClick(PersonaType.DOST)
                    },
                    leadingIcon = { Icon(Icons.Default.Face, contentDescription = "Dost") }
                )
                DropdownMenuItem(
                    text = { Text("Ustad (Expert Teacher)") },
                    onClick = {
                        isNewChatDropdownExpanded = false
                        onNewChatClick(PersonaType.USTAD)
                    },
                    leadingIcon = { Icon(Icons.Default.School, contentDescription = "Ustad") }
                )
                DropdownMenuItem(
                    text = { Text("Shayar (Creative Poet)") },
                    onClick = {
                        isNewChatDropdownExpanded = false
                        onNewChatClick(PersonaType.SHAYAR)
                    },
                    leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = "Shayar") }
                )
                DropdownMenuItem(
                    text = { Text("Tajurba-kaar (Expert Advisor)") },
                    onClick = {
                        isNewChatDropdownExpanded = false
                        onNewChatClick(PersonaType.TAJURBA_KAAR)
                    },
                    leadingIcon = { Icon(Icons.Default.BusinessCenter, contentDescription = "Tajurba-kaar") }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Yadasht / Chat Tape (History)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (sessions.isEmpty()) {
                item {
                    Text(
                        text = "Koi purani guftagu nahi mili. Nayi chat shuru karein!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    val isActive = activeSession?.id == session.id
                    val pType = try {
                        PersonaType.valueOf(session.persona)
                    } catch (e: Exception) {
                        PersonaType.DOST
                    }
                    val currentTone = PersonaColors.getTone(pType)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSessionSelect(session) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) currentTone.container else MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(10.dp),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = if (isActive) 2.dp else 0.dp
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(0.85f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (pType) {
                                        PersonaType.DOST -> Icons.Default.Face
                                        PersonaType.USTAD -> Icons.Default.School
                                        PersonaType.SHAYAR -> Icons.Default.AutoAwesome
                                        PersonaType.TAJURBA_KAAR -> Icons.Default.BusinessCenter
                                    },
                                    contentDescription = pType.displayName,
                                    tint = currentTone.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isActive) currentTone.onContainer else MaterialTheme.colorScheme.onSurface
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { onSessionDelete(session.id) },
                                modifier = Modifier
                                    .size(24.dp)
                                    .weight(0.15f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Del Thread",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // App Footer Metadata
        Spacer(modifier = Modifier.height(12.dp))
        Divider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Dost AI Mobile • Ver 1.0",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

// Main Window containing TopBar, Chat lists, Custom Persona bar, User inputs
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainChatArea(
    activeSession: ChatSession?,
    messages: List<ChatMessage>,
    isGenerating: Boolean,
    selectedPersona: PersonaType,
    inputText: String,
    isApiKeyConfigured: Boolean,
    onInputTextChanged: (String) -> Unit,
    onSendMessage: () -> Unit,
    onClearChat: () -> Unit,
    onSelectPersona: (PersonaType) -> Unit,
    onPromptTap: (String) -> Unit,
    toggleNavigation: () -> Unit,
    isTabletMode: Boolean,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    modifier: Modifier = Modifier
) {
    val tone = PersonaColors.getTone(selectedPersona)
    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Dost AI Companion",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(tone.primary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = selectedPersona.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = tone.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (!isTabletMode) {
                        IconButton(onClick = toggleNavigation) {
                            Icon(Icons.Default.Menu, contentDescription = "Show Threads list")
                        }
                    } else {
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Dost Active")
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Restart Chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        )
                    )
                )
        ) {
            // Horizontal Persona Selection Bar
            PersonaSelectionRow(
                selectedPersona = selectedPersona,
                onSelectPersona = onSelectPersona
            )

            Divider(color = MaterialTheme.colorScheme.outlineVariant)

            // Alert warning banner if key is not configured yet
            if (!isApiKeyConfigured) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Warning API Key missing",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "API Key Missing",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Prototyping mode: App will show a setup guide. Go to Studio's Secrets panel to insert GEMINI_API_KEY.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            // Main Chat messages list or Quick prompts list if empty
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty()) {
                    // Empty state showing custom Quick Prompt ideas
                    OnboardingView(
                        selectedPersona = selectedPersona,
                        onPromptTap = onPromptTap
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(messages, key = { it.id }) { message ->
                            ChatBubbleItem(
                                message = message,
                                toneColors = PersonaColors.getTone(selectedPersona),
                                onCopyClick = {
                                    clipboardManager.setText(AnnotatedString(message.text))
                                }
                            )
                        }

                        if (isGenerating) {
                            item {
                                ThinkingBubbleItem(toneColors = PersonaColors.getTone(selectedPersona))
                            }
                        }
                    }
                }
            }

            Divider(color = MaterialTheme.colorScheme.outlineVariant)

            // Bottom Input Entry Box
            InputBar(
                inputText = inputText,
                onInputTextChanged = onInputTextChanged,
                onSendMessage = onSendMessage,
                isGenerating = isGenerating
            )
        }
    }
}

// Horizontal Persona quick-toggle row
@Composable
fun PersonaSelectionRow(
    selectedPersona: PersonaType,
    onSelectPersona: (PersonaType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Asan Persona:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 4.dp)
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PersonaType.values().forEach { type ->
                val isSelected = selectedPersona == type
                val toneColors = PersonaColors.getTone(type)

                InputChip(
                    selected = isSelected,
                    onClick = { onSelectPersona(type) },
                    label = {
                        Text(
                            text = type.displayName.split(" ")[0],
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = InputChipDefaults.inputChipColors(
                        selectedContainerColor = toneColors.primary,
                        selectedLabelColor = Color.White
                    ),
                    leadingIcon = {
                        Icon(
                            imageVector = when (type) {
                                PersonaType.DOST -> Icons.Default.Face
                                PersonaType.USTAD -> Icons.Default.School
                                PersonaType.SHAYAR -> Icons.Default.AutoAwesome
                                PersonaType.TAJURBA_KAAR -> Icons.Default.BusinessCenter
                            },
                            contentDescription = type.displayName,
                            tint = if (isSelected) Color.White else toneColors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }
    }
}

// Modern Asymmetrical Chat bubble
@Composable
fun ChatBubbleItem(
    message: ChatMessage,
    toneColors: PersonaColors.Tone,
    onCopyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == "user"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(0.9f),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!isUser) {
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(toneColors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (toneColors.primary == Color(0xFFD84315)) "💼" else if (toneColors.primary == Color(0xFF6A1B9A)) "✍️" else if (toneColors.primary == Color(0xFF0277BD)) "📚" else "😊",
                        fontSize = 14.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(
                        RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isUser) 16.dp else 2.dp,
                            bottomEnd = if (isUser) 2.dp else 16.dp
                        )
                    )
                    .background(
                        if (isUser) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            toneColors.container
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Column {
                    Text(
                        text = message.text,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary else toneColors.onContainer,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isUser) "Aap" else "Dost AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f) else toneColors.onContainer.copy(alpha = 0.6f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Iqtibaas (Copy)",
                            tint = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f) else toneColors.onContainer.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(11.dp)
                                .clickable { onCopyClick() }
                        )
                    }
                }
            }
        }
    }
}

// Loading/Thinking indicator item with pulsing dots
@Composable
fun ThinkingBubbleItem(
    toneColors: PersonaColors.Tone,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition()
    val dotAlphaScale1 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val dotAlphaScale2 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val dotAlphaScale3 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .padding(end = 8.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(toneColors.primary.copy(alpha = 0.8f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "Thinking",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp))
                .background(toneColors.container)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Dost soch raha hai",
                    style = MaterialTheme.typography.bodyMedium,
                    color = toneColors.onContainer,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.width(4.dp))

                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(toneColors.primary.copy(alpha = dotAlphaScale1))
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(toneColors.primary.copy(alpha = dotAlphaScale2))
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(toneColors.primary.copy(alpha = dotAlphaScale3))
                )
            }
        }
    }
}

// Initial onboarding view showing welcoming guide & quick presets
@Composable
fun OnboardingView(
    selectedPersona: PersonaType,
    onPromptTap: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tone = PersonaColors.getTone(selectedPersona)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(tone.container),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "✨",
                fontSize = 36.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = selectedPersona.displayName,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = tone.primary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = selectedPersona.description,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(0.85f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            colors = CardDefaults.cardColors(
                containerColor = tone.container.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Ashaaraat (Quick starter prompts):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = tone.onContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Aap niche di gayi misalon par tap kar ke conversation shuru kar sakte hain:",
                    style = MaterialTheme.typography.bodySmall,
                    color = tone.onContainer.copy(alpha = 0.8f)
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            presetPromptsList.forEach { prompt ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPromptTap(prompt.text) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(tone.container),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = prompt.icon, fontSize = 18.sp)
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = prompt.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = prompt.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

// Modern floating bar for inputting and sending chat prompts safely
@Composable
fun InputBar(
    inputText: String,
    onInputTextChanged: (String) -> Unit,
    onSendMessage: () -> Unit,
    isGenerating: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextField(
            value = inputText,
            onValueChange = onInputTextChanged,
            placeholder = { Text("Dost se guftagu karein (Ask anything)...") },
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .testTag("username_input"), // Matches structural tag guideline for inputs
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            ),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Send
            ),
            keyboardActions = KeyboardActions(
                onSend = {
                    if (inputText.isNotBlank() && !isGenerating) {
                        onSendMessage()
                    }
                }
            )
        )

        Spacer(modifier = Modifier.width(8.dp))

        IconButton(
            onClick = onSendMessage,
            enabled = inputText.isNotBlank() && !isGenerating,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (inputText.isNotBlank() && !isGenerating) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    }
                )
                .testTag("submit_button") // Matches structural accessibility guidelines
        ) {
            Icon(
                imageVector = Icons.Default.Send,
                contentDescription = "Bhejein (Send Prompt)",
                tint = if (inputText.isNotBlank() && !isGenerating) {
                    Color.White
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
        }
    }
}
