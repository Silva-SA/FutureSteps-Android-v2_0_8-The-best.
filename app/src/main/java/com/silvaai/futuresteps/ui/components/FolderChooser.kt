package com.silvaai.futuresteps.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.silvaai.futuresteps.data.Storage
import com.silvaai.futuresteps.state.t

/**
 * The ONE place that decides how the attachments-folder chooser behaves (it used to be
 * copied into four screens). Returns a function: call it from any button.
 *
 *   1. the plain-language notice card (always)
 *   2. if the storage permission is NOT granted yet -> Android's permission dialogs
 *        · granted                 -> the system folder picker opens
 *        · denied (can ask again)  -> the user STAYS where he is with a short message;
 *                                     the next tap shows the notice and asks again — and so
 *                                     on until he allows it
 *        · denied for good (Android no longer shows its dialog) -> a card that opens the
 *                                     app's page in the system settings
 *   3. if the permission is ALREADY granted (also when the user switched it on himself in
 *      the system settings) it is not asked again: notice -> folder picker.
 *
 * [onPicked] receives the chosen folder; [onAbort] is called whenever the flow ends
 * WITHOUT a folder (declined notice, denied permission, cancelled picker).
 */
@Composable
fun rememberFolderChooser(onAbort: () -> Unit = {}, onPicked: (Uri) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val pickedNow by rememberUpdatedState(onPicked)
    val abortNow by rememberUpdatedState(onAbort)
    val deniedText = t("storagePermDenied")
    var showNotice by remember { mutableStateOf(false) }
    var showBlocked by remember { mutableStateOf(false) }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            Storage.keepPermission(ctx, uri)   // stay accessible after reboots
            pickedNow(uri)
        } else abortNow()
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (Storage.permissionsGranted(ctx)) {
            folderLauncher.launch(null)
        } else {
            // "may I still show Android's dialog for the ones that were denied?" — if none of
            // them can be asked again, Android has blocked the dialog for good
            val activity = Storage.findActivity(ctx)
            val canAskAgain = result.filterValues { granted -> !granted }.keys
                .any { perm -> activity?.shouldShowRequestPermissionRationale(perm) == true }
            if (canAskAgain) Toast.makeText(ctx, deniedText, Toast.LENGTH_LONG).show()
            else showBlocked = true
            abortNow()
        }
    }

    if (showNotice) {
        FolderExplainCard(
            onContinue = {
                showNotice = false
                if (Storage.permissionsGranted(ctx)) folderLauncher.launch(null)
                else permLauncher.launch(Storage.permissionSet())
            },
            onDismiss = { showNotice = false; abortNow() }
        )
    }
    if (showBlocked) {
        PermissionBlockedCard(
            onOpenSettings = {
                showBlocked = false
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onDismiss = { showBlocked = false }
        )
    }

    return { showNotice = true }
}
