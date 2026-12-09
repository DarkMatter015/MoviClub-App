package com.moviclub.app.features.social

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.moviclub.app.core.util.WorkoutPhotoCompressor
import com.moviclub.app.features.social.chat.SocialChatEffect
import com.moviclub.app.features.social.chat.SocialChatView
import com.moviclub.app.features.social.chat.SocialChatViewModel
import com.moviclub.app.features.social.group.create.CreateGroupEffect
import com.moviclub.app.features.social.group.create.CreateGroupView
import com.moviclub.app.features.social.group.create.CreateGroupViewModel
import com.moviclub.app.features.social.group.detail.GroupDetailEffect
import com.moviclub.app.features.social.group.detail.GroupDetailView
import com.moviclub.app.features.social.group.detail.GroupDetailViewModel
import com.moviclub.app.features.social.post.CreatePostAction
import com.moviclub.app.features.social.post.CreatePostEffect
import com.moviclub.app.features.social.post.CreatePostView
import com.moviclub.app.features.social.post.CreatePostViewModel
import com.moviclub.app.navigation.BottomNavItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

const val SOCIAL_ROUTE_PATTERN = "social?tab={tab}"

@Serializable
data class CreatePostRoute(
    val workoutId: String? = null,
    val finishedModality: String? = null,
    val finishedDurationSec: Long? = null
)

@Serializable
data object CreateGroupRoute

@Serializable
data class GroupDetailRoute(val groupId: String)

@Serializable
data class SocialChatRoute(
    val friendUid: String,
    val friendName: String = "",
    val friendUsername: String = ""
)

/**
 * Registra no grafo de navegação todas as telas da camada Social:
 * Hub Social (`social?tab={tab}`), criação de post, criação/detalhe de grupo e chat 1-a-1.
 */
fun NavGraphBuilder.socialGraph(navController: NavHostController) {
    composable(
        route = SOCIAL_ROUTE_PATTERN,
        arguments = listOf(
            navArgument("tab") {
                type = NavType.StringType
                nullable = true
                defaultValue = "feed"
            }
        )
    ) {
        SocialScreenRoute(
            onNavigateToCreatePost = { navController.navigate(CreatePostRoute()) },
            onNavigateToCreateGroup = { navController.navigate(CreateGroupRoute) },
            onNavigateToGroupDetail = { groupId -> navController.navigate(GroupDetailRoute(groupId)) },
            onNavigateToChat = { friendUid, friendName, friendUsername ->
                navController.navigate(
                    SocialChatRoute(
                        friendUid = friendUid,
                        friendName = friendName,
                        friendUsername = friendUsername
                    )
                )
            }
        )
    }

    composable<CreatePostRoute> {
        CreatePostScreenRoute(
            onPostPublished = {
                // Tenta voltar ao Hub Social já existente na pilha; caso contrário (ex.: vindo de treino), abre a aba Feed limpa.
                val poppedToSocial = navController.popBackStack(SOCIAL_ROUTE_PATTERN, inclusive = false)
                if (!poppedToSocial) {
                    navController.navigate("social?tab=feed") {
                        popUpTo(BottomNavItem.HOME.route) {
                            inclusive = false
                            saveState = false
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                }
            },
            onNavigateBack = { navController.popBackStack() }
        )
    }

    composable<CreateGroupRoute> {
        CreateGroupScreenRoute(
            onGroupCreated = { groupId ->
                // Remove a tela de criação da pilha para que "Voltar" no detalhe retorne direto ao Hub.
                navController.navigate(GroupDetailRoute(groupId)) {
                    popUpTo<CreateGroupRoute> { inclusive = true }
                }
            },
            onNavigateBack = { navController.popBackStack() }
        )
    }

    composable<GroupDetailRoute> {
        GroupDetailScreenRoute(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    composable<SocialChatRoute> {
        SocialChatScreenRoute(
            onNavigateBack = { navController.popBackStack() }
        )
    }
}

@Composable
private fun SocialScreenRoute(
    onNavigateToCreatePost: () -> Unit,
    onNavigateToCreateGroup: () -> Unit,
    onNavigateToGroupDetail: (String) -> Unit,
    onNavigateToChat: (friendUid: String, friendName: String, friendUsername: String) -> Unit,
    viewModel: SocialViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SocialEffect.NavigateToCreatePost -> onNavigateToCreatePost()
                SocialEffect.NavigateToCreateGroup -> onNavigateToCreateGroup()
                is SocialEffect.NavigateToGroupDetail -> onNavigateToGroupDetail(effect.groupId)
                is SocialEffect.NavigateToChat -> {
                    onNavigateToChat(effect.friendUid, effect.friendName, effect.friendUsername)
                }
                is SocialEffect.LaunchShareInvite -> context.launchShareSheet(effect.inviteText)
                is SocialEffect.ShowMessage -> launch { snackbarHostState.showSnackbar(effect.message) }
            }
        }
    }

    SocialView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction
    )
}

/**
 * Conector da tela de criação de postagem; gerencia o launcher da câmera e a compressão
 * assíncrona da foto capturada para Base64 em `Dispatchers.IO`.
 */
@Composable
private fun CreatePostScreenRoute(
    onPostPublished: () -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: CreatePostViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val uri = pendingPhotoUri
        pendingPhotoUri = null
        if (captured && uri != null) {
            scope.launch {
                val base64 = withContext(Dispatchers.IO) {
                    WorkoutPhotoCompressor.compressUriToBase64(context, uri)
                }
                viewModel.onAction(CreatePostAction.PhotoCapturedBase64(base64))
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                CreatePostEffect.LaunchCameraCapture -> {
                    val tempUri = WorkoutPhotoCompressor.createTempCameraPhotoUri(context)
                    pendingPhotoUri = tempUri
                    cameraLauncher.launch(tempUri)
                }
                CreatePostEffect.PostPublished -> onPostPublished()
                CreatePostEffect.NavigateBack -> onNavigateBack()
                is CreatePostEffect.ShowMessage -> launch { snackbarHostState.showSnackbar(effect.message) }
            }
        }
    }

    CreatePostView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

@Composable
private fun CreateGroupScreenRoute(
    onGroupCreated: (String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: CreateGroupViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is CreateGroupEffect.GroupCreated -> onGroupCreated(effect.groupId)
                is CreateGroupEffect.ShowMessage -> launch { snackbarHostState.showSnackbar(effect.message) }
            }
        }
    }

    CreateGroupView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

@Composable
private fun GroupDetailScreenRoute(
    onNavigateBack: () -> Unit,
    viewModel: GroupDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is GroupDetailEffect.LaunchShareCode -> context.launchShareSheet(effect.text)
                GroupDetailEffect.NavigateBack -> onNavigateBack()
                is GroupDetailEffect.ShowMessage -> launch { snackbarHostState.showSnackbar(effect.message) }
            }
        }
    }

    GroupDetailView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

@Composable
private fun SocialChatScreenRoute(
    onNavigateBack: () -> Unit,
    viewModel: SocialChatViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SocialChatEffect.ShowMessage -> launch { snackbarHostState.showSnackbar(effect.message) }
            }
        }
    }

    SocialChatView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

/** Abre o chooser nativo do Android para compartilhar textos de convite ou códigos de grupo. */
private fun Context.launchShareSheet(text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, text)
        type = "text/plain"
    }
    startActivity(Intent.createChooser(sendIntent, "Compartilhar via"))
}
