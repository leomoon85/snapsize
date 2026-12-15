package com.peerloomlabs.snapsize.app.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.peerloomlabs.snapsize.app.data.ResizerMode
import com.peerloomlabs.snapsize.app.ui.EditorScreen
import com.peerloomlabs.snapsize.app.ui.HomeScreen
import com.peerloomlabs.snapsize.app.ui.ImagePickerScreen
import com.peerloomlabs.snapsize.app.ui.PreviewScreen
import com.peerloomlabs.snapsize.app.ui.SettingsScreen
import com.peerloomlabs.snapsize.app.viewmodel.EditorViewModel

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
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    NavHost(
        navController = navController,
        startDestination = SnapSizeRoutes.HOME
    ) {
        composable(SnapSizeRoutes.HOME) {
            HomeScreen(
                isPro = billingState.isProOwned || userSettings.isProUnlocked,
                onPhotoResizerClick = {
                    viewModel.startWithMode(ResizerMode.PHOTO)
                    navController.navigate(SnapSizeRoutes.PICKER)
                },
                onSignatureResizerClick = {
                    viewModel.startWithMode(ResizerMode.SIGNATURE)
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
                billingState = billingState,
                onBack = { navController.popBackStack() },
                onThemeModeChanged = viewModel::setThemeMode,
                onDefaultPhotoMaxKbChanged = viewModel::setDefaultPhotoMaxKb,
                onDefaultSignatureMaxKbChanged = viewModel::setDefaultSignatureMaxKb,
                onAutoWhitenSignatureChanged = viewModel::setAutoWhitenSignature,
                onEnsureMinKbRangeChanged = viewModel::setEnsureMinKbRange,
                onUpgradeProClick = {
                    context.findActivity()?.let { activity ->
                        viewModel.launchProPurchase(activity)
                    }
                },
                onRestorePurchaseClick = viewModel::restoreProPurchases,
                onDismissBillingMessage = viewModel::dismissBillingMessage
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
