package com.snapsize.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.snapsize.app.ui.EditorScreen
import com.snapsize.app.ui.HomeScreen
import com.snapsize.app.ui.ImagePickerScreen
import com.snapsize.app.ui.PreviewScreen
import com.snapsize.app.ui.SettingsScreen
import com.snapsize.app.viewmodel.EditorViewModel

object SnapSizeRoutes {
    const val HOME = "home"
    const val PICKER = "picker"
    const val EDITOR = "editor"
    const val PREVIEW = "preview"
    const val SETTINGS = "settings"
}

@Composable
fun AppNavigation(
    viewModel: EditorViewModel,
    navController: NavHostController = rememberNavController()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    NavHost(
        navController = navController,
        startDestination = SnapSizeRoutes.HOME
    ) {
        composable(SnapSizeRoutes.HOME) {
            HomeScreen(
                onPhotoResizerClick = {
                    viewModel.startWithMode(com.snapsize.app.data.ResizerMode.PHOTO)
                    navController.navigate(SnapSizeRoutes.PICKER)
                },
                onSignatureResizerClick = {
                    viewModel.startWithMode(com.snapsize.app.data.ResizerMode.SIGNATURE)
                    navController.navigate(SnapSizeRoutes.PICKER)
                },
                onPresetClick = { preset ->
                    viewModel.startWithPreset(preset)
                    navController.navigate(SnapSizeRoutes.PICKER)
                },
                onCustomResizeClick = {
                    viewModel.startCustomResize()
                    navController.navigate(SnapSizeRoutes.PICKER)
                },
                onSettingsClick = {
                    navController.navigate(SnapSizeRoutes.SETTINGS)
                }
            )
        }

        composable(SnapSizeRoutes.PICKER) {
            ImagePickerScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onImageUriPicked = { uri ->
                    viewModel.onImageSelected(uri) {
                        navController.navigate(SnapSizeRoutes.EDITOR)
                    }
                },
                onDismissError = viewModel::dismissMessages
            )
        }

        composable(SnapSizeRoutes.EDITOR) {
            EditorScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onPickDifferentImage = { navController.popBackStack() },
                onPresetSelected = viewModel::selectPresetInEditor,
                onCustomModeSelected = viewModel::clearPresetToCustom,
                onWidthChanged = viewModel::updateWidthInput,
                onHeightChanged = viewModel::updateHeightInput,
                onMinKbChanged = viewModel::updateMinKbInput,
                onMaxKbChanged = viewModel::updateMaxKbInput,
                onFormatChanged = viewModel::updateOutputFormat,
                onWhiteningChanged = viewModel::updateWhiteningLevel,
                onLockAspectChanged = viewModel::setLockAspectRatio,
                onCropRectChanged = viewModel::updateCropRect,
                onResetCrop = viewModel::resetCrop,
                onRotate90 = viewModel::rotateSourceImage90,
                onDismissError = viewModel::dismissMessages,
                onContinueClick = {
                    viewModel.processImage {
                        navController.navigate(SnapSizeRoutes.PREVIEW)
                    }
                }
            )
        }

        composable(SnapSizeRoutes.PREVIEW) {
            PreviewScreen(
                uiState = uiState,
                onBackToEditor = { navController.popBackStack() },
                onDoneHome = {
                    navController.popBackStack(SnapSizeRoutes.HOME, inclusive = false)
                },
                onSaveToGallery = viewModel::saveOutputToGallery,
                onSaveToCustomUri = viewModel::saveOutputToCustomUri,
                onShareClick = {
                    viewModel.shareProcessedOutput { chooserIntent ->
                        context.startActivity(chooserIntent)
                    }
                },
                onDismissMessages = viewModel::dismissMessages
            )
        }

        composable(SnapSizeRoutes.SETTINGS) {
            SettingsScreen(
                settings = userSettings,
                onBack = { navController.popBackStack() },
                onThemeModeChanged = viewModel::setThemeMode,
                onDefaultPhotoMaxKbChanged = viewModel::setDefaultPhotoMaxKb,
                onDefaultSignatureMaxKbChanged = viewModel::setDefaultSignatureMaxKb,
                onAutoWhitenSignatureChanged = viewModel::setAutoWhitenSignature,
                onEnsureMinKbRangeChanged = viewModel::setEnsureMinKbRange
            )
        }
    }
}
