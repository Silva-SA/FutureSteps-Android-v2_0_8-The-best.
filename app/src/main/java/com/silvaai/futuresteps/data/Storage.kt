package com.silvaai.futuresteps.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import java.util.UUID

/**
 * Real storage engine for task attachments (v1.6).
 *
 * The user picks ONE folder in Settings (Storage Access Framework — works with whatever
 * the device offers: internal memory, memory card, USB OTG…). Every task then gets its
 * own subfolder named after the task title, created automatically in the background
 * when its first file is attached, and every picked document (PDF, image, video,
 * anything) is COPIED into it — the copy survives even if the original is deleted.
 *
 * Because the folder comes from ACTION_OPEN_DOCUMENT_TREE, the copy itself works with
 * whatever the system grants for that one folder. The classic runtime storage permission
 * dialogs are still asked first (restored at the owner's request), after a plain-language
 * notice, so the user always knows what the access means.
 */
object Storage {

    /** True once the user has chosen a real storage folder (a SAF tree Uri). */
    fun hasFolder(settings: Settings): Boolean = settings.storagePath.startsWith("content://")

    /** The chosen folder as a tree Uri (null while not configured). */
    fun folder(settings: Settings): Uri? =
        if (hasFolder(settings)) runCatching { Uri.parse(settings.storagePath) }.getOrNull() else null

    /**
     * The classic runtime permission set of this Android version (the familiar
     * "allow access?" dialogs). To REMOVE a permission later (for example if Google Play
     * refuses the photo/video declaration) delete its line here AND its line in
     * AndroidManifest.xml — nothing else needs to change.
     */
    fun permissionSet(): Array<String> = when {
        Build.VERSION.SDK_INT >= 33 -> arrayOf(
            android.Manifest.permission.READ_MEDIA_IMAGES,
            android.Manifest.permission.READ_MEDIA_VIDEO,
            android.Manifest.permission.READ_MEDIA_AUDIO
        )
        Build.VERSION.SDK_INT >= 29 -> arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)
        else -> arrayOf(
            android.Manifest.permission.READ_EXTERNAL_STORAGE,
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
    }

    /** The Activity behind a (possibly wrapped) Context — needed to ask "may I show the dialog again?". */
    fun findActivity(context: Context): Activity? {
        var c: Context? = context
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }

    /** True when every permission of [permissionSet] is already granted. */
    fun permissionsGranted(context: Context): Boolean =
        permissionSet().all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    // ------------------------------------------------------------------
    // Source pickers that open the device's OWN apps, per manufacturer
    // ------------------------------------------------------------------

    /** First-party gallery apps shipped by the manufacturers. */
    private val GalleryPackages = listOf(
        "com.sec.android.gallery3d",          // Samsung Gallery
        "com.google.android.apps.photos",     // Google Photos (Pixel + many OEMs)
        "com.miui.gallery",                   // Xiaomi / MIUI / HyperOS Gallery
        "com.huawei.gallery",                 // Huawei Gallery
        "com.hihonor.gallery",                // Honor Gallery
        "com.oplus.gallery",                  // OPPO / OnePlus Gallery (newer ColorOS)
        "com.oppo.gallery",                   // OPPO Gallery (older ColorOS)
        "com.oneplus.gallery",                // OnePlus Gallery (older OxygenOS)
        "com.vivo.gallery",                   // vivo Gallery
        "com.google.android.apps.photosgo",   // Gallery Go (Android Go devices)
        "com.android.gallery3d"               // AOSP Gallery (older devices)
    )

    /** File-manager apps shipped by the manufacturers (best-effort list; every miss falls back). */
    private val FileManagerPackages = listOf(
        "com.sec.android.app.myfiles",        // Samsung My Files
        "com.mi.android.globalFileexplorer",  // Xiaomi / POCO File Manager (global)
        "com.android.fileexplorer",           // Xiaomi MIUI File Manager
        "com.huawei.hidisk",                  // Huawei Files
        "com.hihonor.filemanager",            // Honor Files
        "com.coloros.filemanager",            // OPPO / realme ColorOS Files
        "com.oplus.filemanager",              // OPPO / OnePlus Files (newer)
        "com.oneplus.filemanager",            // OnePlus File Manager (older)
        "com.android.filemanager",            // vivo / iQOO File Manager
        "com.vivo.filemanager",               // vivo File Manager (alt. package)
        "com.asus.filemanager",               // ASUS File Manager
        "com.lenovo.FileBrowser2",            // Lenovo File Manager
        "com.google.android.apps.nbu.files"   // Files by Google (Android One / Pixel-like)
    )

    /** The stock system files UI (DocumentsUI): the last resort before the plain system contract. */
    private val DocsUiPackages = listOf("com.google.android.documentsui", "com.android.documentsui")

    /**
     * Only PRE-INSTALLED apps are ever pinned. Package names are not unique to a
     * manufacturer: an app the user installed could carry the name of a gallery that is
     * missing on this phone and then receive the "choose a file" request. A system-app
     * check closes that door.
     */
    private fun isSystemApp(pm: PackageManager, pkg: String): Boolean = try {
        (pm.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM) != 0
    } catch (e: Exception) {
        false
    }

    /**
     * An image + video pick that opens the DEVICE'S OWN gallery app directly
     * (Samsung Gallery, Google Photos, MIUI Gallery…): setPackage() pins the intent so no
     * generic chooser shows up. Falls back to the classic media pick (the gallery is its
     * default handler on most devices); null means "none found" and the caller falls
     * back to the plain system contract.
     */
    fun galleryPickIntent(context: Context): Intent? {
        val pm = context.packageManager
        for (pkg in GalleryPackages) {
            if (!isSystemApp(pm, pkg)) continue
            val pick = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                setPackage(pkg)
            }
            if (pick.resolveActivity(pm) != null) return pick
        }
        val media = Intent(Intent.ACTION_PICK).apply {
            setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
        }
        if (media.resolveActivity(pm) != null) return media
        return null
    }

    /**
     * A multi-select "choose a file" intent that opens the DEVICE'S OWN file-manager app
     * (Samsung My Files, MIUI File Manager, Huawei Files…), not the generic documents
     * screen. Order: the manufacturer's file manager → the stock system files UI → null
     * (the caller then uses the plain system contract).
     */
    fun filesPickIntent(context: Context): Intent? {
        val pm = context.packageManager
        for (pkg in FileManagerPackages) {
            if (!isSystemApp(pm, pkg)) continue
            val pick = Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                setPackage(pkg)
            }
            if (pick.resolveActivity(pm) != null) return pick
        }
        for (pkg in DocsUiPackages) {
            if (!isSystemApp(pm, pkg)) continue
            val open = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                setPackage(pkg)
            }
            if (open.resolveActivity(pm) != null) return open
        }
        return null
    }

    /**
     * Where a picked file may come from: a provider (content://), or — only for old file
     * managers that still answer with a plain path — a file:// that lives on SHARED
     * storage and not inside this app's own folders (a misbehaving picker could otherwise
     * make the app copy its own private data out into the open).
     */
    private fun isAcceptableSource(uri: Uri): Boolean {
        if (uri.scheme == "content") return true
        if (uri.scheme != "file") return false
        val raw = uri.path ?: return false
        return runCatching {
            val path = java.io.File(raw).canonicalPath
            val shared = path.startsWith("/storage/") ||
                path.startsWith(Environment.getExternalStorageDirectory().canonicalPath + "/")
            shared && !path.contains("/Android/data/") && !path.contains("/Android/obb/")
        }.getOrDefault(false)
    }

    /** Keeps the chosen folder accessible after reboots. */
    fun keepPermission(context: Context, tree: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    /** Short human label of the chosen folder ("Download", "Docs", "128C-2E9A", …). */
    fun folderLabel(tree: Uri): String = runCatching {
        val id = DocumentsContract.getTreeDocumentId(tree)   // e.g. "primary:Download"
        id.substringAfterLast(':').ifBlank { id.substringBefore(':') }
    }.getOrNull() ?: "Folder"

    /** Characters no file system likes become underscores; stays short and readable.
     *  Leading dots are dropped so a title can never become "." / ".." / a hidden name. */
    fun sanitizeFolderName(title: String): String =
        title.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimStart('.')
            .take(80)
            .trim()
            .ifBlank { "Task" }

    /** Same rules for a file name, but a long name keeps its extension. */
    fun sanitizeFileName(name: String): String {
        val clean = name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trimStart('.')
        if (clean.isBlank()) return "file"
        if (clean.length <= 120) return clean
        val ext = clean.substringAfterLast('.', "")
        return if (ext.length in 1..10) clean.take(110 - ext.length) + "." + ext else clean.take(120)
    }

    /** The task's own subfolder, created on demand and named after the task title. */
    fun ensureTaskDir(context: Context, tree: Uri, taskTitle: String): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, tree) ?: return null
        val name = sanitizeFolderName(taskTitle)
        root.findFile(name)?.takeIf { it.isDirectory }?.let { return it }
        return runCatching { root.createDirectory(name) }.getOrNull()
    }

    /**
     * The monthly-days-table export folder (v1.8). Lives INSIDE the folder the user
     * picked in Settings and is named in the app's current language at export time
     * (e.g. "جدول الأيام الشهري" / "Monthly Days Table"), exactly like the task folders.
     */
    fun ensureMonthDir(context: Context, tree: Uri, folderName: String): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, tree) ?: return null
        val name = sanitizeFolderName(folderName)
        root.findFile(name)?.takeIf { it.isDirectory }?.let { return it }
        return runCatching { root.createDirectory(name) }.getOrNull()
    }

    /** Writes generated bytes (a built PDF) as a new file into [dir]; null on failure. */
    fun writeBytes(context: Context, dir: DocumentFile, fileName: String, mime: String, bytes: ByteArray): DocumentFile? {
        val f = runCatching { dir.createFile(mime, fileName) }.getOrNull() ?: return null
        val ok = runCatching {
            context.contentResolver.openOutputStream(f.uri)?.use { it.write(bytes) } != null
        }.getOrDefault(false)
        return if (ok) f else {
            runCatching { f.delete() }
            null
        }
    }

    /** Display name of a picked document (queried from its provider). */
    fun queryName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment

    private fun extMime(name: String): String? {
        val ext = name.substringAfterLast('.', "").lowercase()
        return if (ext.length in 1..5) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
    }

    private fun kindOf(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return if (ext.isEmpty() || ext.length > 5) "file" else ext
    }

    /**
     * Copies a picked document into the task folder (created in the background).
     * Returns the new attachment pointing at the COPY, or null on failure.
     */
    fun copyDoc(context: Context, tree: Uri, taskTitle: String, src: Uri): Attachment? {
        // providers (content://) and, for old file managers, plain files on shared storage —
        // never a path that could point at this app's own private data
        if (!isAcceptableSource(src)) return null
        val dir = ensureTaskDir(context, tree, taskTitle) ?: return null
        val name = sanitizeFileName(queryName(context, src) ?: return null)
        val mime = runCatching { context.contentResolver.getType(src) }.getOrNull()
            ?: extMime(name) ?: "application/octet-stream"
        val dest = runCatching { dir.createFile(mime, name) }.getOrNull() ?: return null
        val ok = runCatching {
            context.contentResolver.openInputStream(src)?.use { input ->
                context.contentResolver.openOutputStream(dest.uri)?.use { output ->
                    input.copyTo(output)
                }
            } != null
        }.getOrDefault(false)
        return if (ok) Attachment(UUID.randomUUID().toString(), name, kindOf(name), dest.uri.toString())
        else {
            runCatching { dest.delete() }
            null
        }
    }

    /**
     * Opens an attachment exactly like any other Android app: links in the browser
     * (the system picks the right app), copied files in whatever viewer handles them.
     */
    fun open(context: Context, att: Attachment): Boolean {
        return try {
            val intent = if (att.kind == "link") {
                val url = att.uri.ifBlank { att.name }.trim()
                val web = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
                val uri = Uri.parse(if (web) url else "https://$url")
                if (uri.host.isNullOrBlank()) return false
                Intent(Intent.ACTION_VIEW, uri)
            } else {
                // attachments can also arrive through an imported backup file, which is
                // untrusted input: only content:// documents are ever handed to a viewer
                val uri = Uri.parse(att.uri)
                if (uri.scheme != "content") return false
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }
}
