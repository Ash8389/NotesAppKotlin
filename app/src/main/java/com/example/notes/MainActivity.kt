package com.example.notes

import android.annotation.SuppressLint
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.notes.data.model.NotesDataModel
import com.example.notes.data.model.viewmodel.AuthViewModel
import com.example.notes.data.model.viewmodel.AuthState
import com.example.notes.data.model.viewmodel.NotesViewModel
import com.example.notes.screens.HomeScreen
import com.example.notes.screens.LoginScreen
import com.example.notes.screens.NotesDetailScreen
import com.example.notes.screens.ResetPasswordScreen
import com.example.notes.screens.SignupScreen
import com.example.notes.screens.InputScreen
import com.example.notes.ui.theme.NotesTheme
import com.example.notes.widget.AppBar
import com.example.notes.widget.BottomBar
import com.example.notes.widget.ColorCards
import com.example.notes.widget.DeletePopUp
import com.example.notes.widget.LogoutDialog
import com.example.notes.widget.share
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.max
import kotlin.math.min
import androidx.navigation.compose.currentBackStackEntryAsState

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NotesTheme {
                val focusManager = LocalFocusManager.current
                Surface(
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { focusManager.clearFocus() }
                ) {
                    var title = rememberSaveable { mutableStateOf("") }
                    var description = rememberSaveable { mutableStateOf("") }
                    val notesViewModel: NotesViewModel by viewModels()
                    val authViewModel: AuthViewModel by viewModels()

                    ChangeScreen(
                        notesViewModel = notesViewModel,
                        authViewModel = authViewModel,
                        title = title,
                        description = description,
                        onTitleChange = { title.value = it },
                        onDesChange = { description.value = it },
                    )
                }
            }
        }
    }
}

enum class ScreenName {
    LoginScreen,
    SignupScreen,
    HomeScreen,
    DetailScreen,
    InputScreen,
    ResetPasswordScreen,
    LoadingScreen
}

fun pinned(note: List<NotesDataModel>) : Boolean{
    note.forEach { if(it.isPinned) return true }

    return false
}

fun saveData(notesViewModel: NotesViewModel, title: String, description: String, note: NotesDataModel, colorIndex: Int) {
    if(title == "" && description == "")
        return;
    val currentTime = System.currentTimeMillis()
    if(title == "" || description == "") {
        if(title == ""){
            notesViewModel.addNotes(note.copy(title = description.substring(0, max(1, min(5, description.length))), description = description, date = currentTime, colorIndex = colorIndex))
        }else{
            notesViewModel.addNotes(note.copy(title = title, description = description, date = currentTime, colorIndex = colorIndex))
        }
    }else {
        notesViewModel.addNotes(note.copy(title = title, description = description, date = currentTime, colorIndex = colorIndex))
    }
}

@Composable
fun Toaster(message: String){
    Toast.makeText( LocalContext.current, message , Toast.LENGTH_SHORT).show()
}


@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun ChangeScreen(
    modifier: Modifier = Modifier,
    title: MutableState<String>,
    description: MutableState<String>,
    onTitleChange: (String) -> Unit,
    onDesChange: (String) -> Unit,
    navController: NavHostController = rememberNavController(),
    notesViewModel: NotesViewModel,
    authViewModel: AuthViewModel
) {
    val notesData = notesViewModel.notes.collectAsStateWithLifecycle().value
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val searchQuery by notesViewModel.searchQuery.collectAsStateWithLifecycle()
    var isSearchActive = rememberSaveable { mutableStateOf(false) }

    var selectedNote = rememberSaveable { mutableStateOf<List<NotesDataModel>>(emptyList()) }
    var showHomeScreenBottomBar = rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog = rememberSaveable { mutableStateOf(false) }
    var showToaster = rememberSaveable { mutableStateOf(false) }
    var showColorOptions = rememberSaveable { mutableStateOf(false) }
    var colorIndex = rememberSaveable { mutableStateOf(0) }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val activity = context as? ComponentActivity
    val intent = activity?.intent
    val data = intent?.data
    val isDeepLink =
        data != null && data.scheme == "notesapp" && data.host == "auth" && data.path == "/callback"

    var showResetPassword = rememberSaveable { mutableStateOf(isDeepLink) }

    // Handle deep link logic
    LaunchedEffect(Unit) {
        if (isDeepLink) {
            val fragment = data?.fragment
            if (fragment != null) {
                authViewModel.handlePasswordResetLink(fragment)
            }
        }
    }

    if (selectedNote.value.isEmpty()) {
        showHomeScreenBottomBar.value = false
    }

    BackHandler(enabled = selectedNote.value.isNotEmpty()) {
        selectedNote.value = emptyList()
    }

    LaunchedEffect(authState) {
        if (authState is AuthState.Unauthenticated) {
            navController.navigate(ScreenName.LoginScreen.name) {
                popUpTo(0)
            }
        }
    }

    // Determine start destination based on auth state
    val startDestination = ScreenName.LoadingScreen.name

    LaunchedEffect(authState, showResetPassword.value) {
        if (showResetPassword.value) {
            navController.navigate(ScreenName.ResetPasswordScreen.name) {
                popUpTo(ScreenName.LoadingScreen.name) { inclusive = true }
            }
        } else if (authState is AuthState.Authenticated) {
            if (navController.currentDestination?.route != ScreenName.HomeScreen.name) {
                navController.navigate(ScreenName.HomeScreen.name) {
                    popUpTo(ScreenName.LoadingScreen.name) { inclusive = true }
                    launchSingleTop = true
                }
            }
        } else if (authState is AuthState.Unauthenticated) {
            if (navController.currentDestination?.route != ScreenName.LoginScreen.name) {
                navController.navigate(ScreenName.LoginScreen.name) {
                    popUpTo(ScreenName.LoadingScreen.name) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

// ... inside ChangeScreen ...

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Reset color options when navigating to Home Screen
    LaunchedEffect(currentRoute) {
        if (currentRoute == ScreenName.HomeScreen.name) {
            showColorOptions.value = false
        }
    }

    Scaffold(
        topBar = {
            // Only show AppBar on Home, Detail, and Input screens
            if (currentRoute != ScreenName.LoginScreen.name &&
                currentRoute != ScreenName.SignupScreen.name &&
                currentRoute != ScreenName.ResetPasswordScreen.name &&
                currentRoute != null
            ) {
                AppBar(
                    navController = navController,
                    selectedNotes = selectedNote.value.size,
                    goBack = {
                        if (navController.previousBackStackEntry != null) {
                            title.value = ""
                            description.value = ""
                            navController.popBackStack()
                        } else {
                            selectedNote.value = emptyList()
                        }
                    },
                    saveNote = {
                        val currentNote = if (currentRoute == ScreenName.InputScreen.name) {
                            NotesDataModel()
                        } else {
                            navController.previousBackStackEntry?.savedStateHandle?.get<NotesDataModel>(
                                "note"
                            ) ?: NotesDataModel()
                        }
                        saveData(
                            notesViewModel = notesViewModel,
                            title = title.value,
                            description = description.value,
                            note = currentNote,
                            colorIndex = colorIndex.value
                        )
                        title.value = ""
                        description.value = ""
                        navController.popBackStack()
                    },
                    showColorToggle = {
                        showColorOptions.value = !showColorOptions.value
                        if (showColorOptions.value) {
                            focusManager.clearFocus()
                        }
                    },
                    onSignOut = {
                        isSearchActive.value = false
                        notesViewModel.onSearchQueryChange("")
                        focusManager.clearFocus()
                        showLogoutDialog.value = true
                    },
                    searchQuery = searchQuery,
                    onSearchQueryChange = notesViewModel::onSearchQueryChange,
                    isSearchActive = isSearchActive.value,
                    onSearchActiveChange = { isSearchActive.value = it }
                )
            }
        },
        bottomBar = {
            if (currentRoute != ScreenName.LoginScreen.name &&
                currentRoute != ScreenName.SignupScreen.name &&
                currentRoute != ScreenName.ResetPasswordScreen.name &&
                currentRoute != null
            ) {
                val context = LocalContext.current
                val pinned = pinned(selectedNote.value)
                AnimatedVisibility(
                    visible = (selectedNote.value.isNotEmpty() || showColorOptions.value)
                ) {
                    if (showToaster.value) {
                        Toaster(message = "Deleted")
                        showToaster.value = false
                    }
                    if (showHomeScreenBottomBar.value) {
                        DeletePopUp(
                            totalSelected = selectedNote.value.size,
                            delete = {
                                showHomeScreenBottomBar.value = false
                                notesViewModel.deleteAllNotes(selectedNote.value)
                                selectedNote.value = emptyList()
                                showToaster.value = true
                            },
                            cancel = {
                                showHomeScreenBottomBar.value = false
                            }
                        )
                    }


                    if (showColorOptions.value)
                        ColorCards(onColorSelected = { selectedColorIndex ->
                            if (selectedNote.value.isNotEmpty()) {
                                // Update multiple notes
                                notesViewModel.updateNotesColor(
                                    selectedNote.value,
                                    selectedColorIndex
                                )
                                selectedNote.value = emptyList()
                                showColorOptions.value = false
                            } else {
                                // Update current editing note state
                                colorIndex.value = selectedColorIndex
                            }
                        })
                    else if (!showHomeScreenBottomBar.value && selectedNote.value.isNotEmpty())
                        BottomBar(
                            pinned = pinned,
                            delete = {
                                showHomeScreenBottomBar.value = true
                            },
                            share = {
                                share(context = context, notesList = selectedNote.value)
                            },
                            pin = {
                                notesViewModel.pinNotes(selectedNote.value, pinned)
                                selectedNote.value = emptyList()
                            }
                        )
                }
                if (showLogoutDialog.value) {
                    LogoutDialog(
                        onConfirm = {
                            showLogoutDialog.value = false
                            authViewModel.logout()
                        },
                        onCancel = {
                            showLogoutDialog.value = false
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(navController = navController, startDestination = startDestination) {
            composable(route = ScreenName.LoadingScreen.name) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            composable(
                route = ScreenName.LoginScreen.name,
                enterTransition = { slideInHorizontally { it } + fadeIn() },
                exitTransition = { slideOutHorizontally { -it } + fadeOut() },
                popEnterTransition = { slideInHorizontally { -it } + fadeIn() },
                popExitTransition = { slideOutHorizontally { it } + fadeOut() }
            ) {
                LoginScreen(
                    authViewModel = authViewModel,
                    onLoginSuccess = {
                        navController.navigate(ScreenName.HomeScreen.name) {
                            popUpTo(ScreenName.LoginScreen.name) { inclusive = true }
                        }
                    },
                    onNavigateToSignup = {
                        navController.navigate(ScreenName.SignupScreen.name)
                    }
                )
            }
            composable(
                route = ScreenName.SignupScreen.name,
                enterTransition = { slideInHorizontally { it } + fadeIn() },
                exitTransition = { slideOutHorizontally { -it } + fadeOut() },
                popEnterTransition = { slideInHorizontally { -it } + fadeIn() },
                popExitTransition = { slideOutHorizontally { it } + fadeOut() }
            ) {
                SignupScreen(
                    authViewModel = authViewModel,
                    onSignupSuccess = {
                        navController.navigate(ScreenName.HomeScreen.name) {
                            popUpTo(ScreenName.SignupScreen.name) { inclusive = true }
                            // Also remove Login from backstack if we came from there
                            popUpTo(ScreenName.LoginScreen.name) { inclusive = true }
                        }
                    },
                    onNavigateToLogin = {
                        navController.popBackStack()
                    }
                )
            }
            composable(
                route = ScreenName.ResetPasswordScreen.name,
                enterTransition = { slideInHorizontally { it } + fadeIn() },
                exitTransition = { slideOutHorizontally { -it } + fadeOut() },
                popEnterTransition = { slideInHorizontally { -it } + fadeIn() },
                popExitTransition = { slideOutHorizontally { it } + fadeOut() }
            ) {
                ResetPasswordScreen(
                    authViewModel = authViewModel,
                    onPasswordResetSuccess = {
                        navController.navigate(ScreenName.HomeScreen.name) {
                            popUpTo(0)
                        }
                    }
                )
            }
            composable(
                route = ScreenName.HomeScreen.name,
                enterTransition = { slideInHorizontally { it } + fadeIn() },
                exitTransition = { slideOutHorizontally { -it } + fadeOut() },
                popEnterTransition = { slideInHorizontally { -it } + fadeIn() },
                popExitTransition = { slideOutHorizontally { it } + fadeOut() }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(
                        modifier = Modifier.padding(innerPadding),
                        listOfNotes = notesData,
                        totalSelected = selectedNote.value.size,
                        goToDetailScreen = {
                            navController.currentBackStackEntry?.savedStateHandle?.set("note", it)
                            navController.navigate(route = ScreenName.DetailScreen.name)
                            selectedNote.value = emptyList()
                        },
                        goToInputScreen = {
                            title.value = ""
                            description.value = ""
                            navController.navigate(route = ScreenName.InputScreen.name)
                        },
                        cardSelected = {
                            val isContain = selectedNote.value.contains(it)
                            if (isContain)
                                selectedNote.value -= it;
                            else
                                selectedNote.value += it;
                        },
                    )
                    if (isSearchActive.value && searchQuery.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f))
                                .clickable(enabled = true, onClick = { isSearchActive.value = false }) // Consume clicks and close search
                        )
                    }
                }
            }
            composable(
                route = ScreenName.DetailScreen.name,
                enterTransition = { slideInHorizontally { it } + fadeIn() },
                exitTransition = { slideOutHorizontally { -it } + fadeOut() },
                popEnterTransition = { slideInHorizontally { -it } + fadeIn() },
                popExitTransition = { slideOutHorizontally { it } + fadeOut() }
            ) {
                val currentNote =
                    navController.previousBackStackEntry?.savedStateHandle?.get<NotesDataModel>(
                        "note"
                    )
                if (currentNote != null) {
                    LaunchedEffect(Unit) {
                        if (title.value == "" && description.value == "") {
                            title.value = currentNote.title
                            description.value = currentNote.description
                            colorIndex.value = currentNote.colorIndex
                        }
                    }
                    NotesDetailScreen(
                        modifier = modifier.padding(innerPadding),
                        title = title.value,
                        description = description.value,
                        onTitleChange = onTitleChange,
                        onDesChange = onDesChange,
                        data = currentNote,
                        colorIndex = colorIndex.value,
                        saveData = {
                            saveData(
                                notesViewModel = notesViewModel,
                                title = title.value,
                                description = description.value,
                                note = currentNote,
                                colorIndex = colorIndex.value
                            )
                            //                            newNote -> notesViewModel.addNotes(newNote)
                            navController.previousBackStackEntry?.savedStateHandle?.remove<NotesDataModel>(
                                "note"
                            )
                            title.value = ""
                            description.value = ""
                            showColorOptions.value = false
                            navController.popBackStack()
                        },
                        onNoteContentFocus = { showColorOptions.value = false }
                    )
                }
            }
            composable(
                route = ScreenName.InputScreen.name,
                enterTransition = { slideInHorizontally { it } + fadeIn() },
                exitTransition = { slideOutHorizontally { -it } + fadeOut() },
                popEnterTransition = { slideInHorizontally { -it } + fadeIn() },
                popExitTransition = { slideOutHorizontally { it } + fadeOut() }
            ) {
                val newNote = NotesDataModel()
                LaunchedEffect(Unit) {
                    if (title.value == "" && description.value == "") {
                        title.value = newNote.title
                        description.value = newNote.description
                        colorIndex.value = newNote.colorIndex
                    }
                }
                InputScreen(
                    modifier = modifier.padding(innerPadding),
                    title = title.value,
                    description = description.value,
                    onTitleChange = onTitleChange,
                    onDesChange = onDesChange,
                    currNote = newNote,
                    colorIndex = colorIndex.value,
                    saveData = {
                        saveData(
                            notesViewModel = notesViewModel,
                            title = title.value,
                            description = description.value,
                            note = newNote,
                            colorIndex = colorIndex.value
                        )
                        title.value = ""
                        description.value = ""
                        showColorOptions.value = false
                        navController.popBackStack()
                    },
                    onNoteContentFocus = { showColorOptions.value = false }
                )

            }
        }
    }
}
