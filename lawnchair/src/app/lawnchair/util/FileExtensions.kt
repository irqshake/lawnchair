/*
 * Copyright 2026, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.util

import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import app.lawnchair.LawnchairApp
import java.io.File
import okio.FileMetadata
import okio.FileSystem
import okio.Path

internal fun Path.list(
    fileSystem: FileSystem = FileSystem.SYSTEM,
    isShowHidden: Boolean = false,
    isRecursively: Boolean = false,
): Sequence<Path> {
    return runCatching {
        if (isRecursively) {
            fileSystem.listRecursively(this)
        } else {
            fileSystem.list(this).asSequence()
        }
    }.getOrDefault(emptySequence()).filter {
        if (isShowHidden) true else !it.isHidden
    }
}

internal fun Path.getMetadata(fileSystem: FileSystem = FileSystem.SYSTEM): FileMetadata? = fileSystem.metadataOrNull(this)

internal fun Path.isDirectory(fileSystem: FileSystem = FileSystem.SYSTEM): Boolean = getMetadata(fileSystem)?.isDirectory == true

internal fun Path.isFile(fileSystem: FileSystem = FileSystem.SYSTEM): Boolean = !isDirectory(fileSystem)

internal fun Path.sizeOrEmpty(fileSystem: FileSystem = FileSystem.SYSTEM): Long = getMetadata(fileSystem)?.size ?: 0

internal fun Path.isRegularFile(fileSystem: FileSystem = FileSystem.SYSTEM): Boolean = getMetadata(fileSystem)?.isRegularFile == true

internal val Path.isHidden: Boolean get() = toString().contains("/.")

internal val Path.exists: Boolean get() = toFile().exists()

internal val Path.extension: String?
    get() {
        val dotIndex = name.lastIndexOf(".")
        return if (dotIndex == -1) null else name.substring(dotIndex + 1)
    }

internal val Path.nameWithoutExtension: String get() = name.substringBeforeLast(".")

internal val Path.mimeType: String? get() = extension?.extension2MimeType()

val fileProviderAuthority: String = "${LawnchairApp.instance.packageName}.fileprovider"

fun String.path2Uri(): Uri? = File(this).file2Uri()

fun File.file2Uri(): Uri? = try {
    FileProvider.getUriForFile(LawnchairApp.instance, fileProviderAuthority, this)
} catch (e: Exception) {
    Log.w("FileExtensions", "Unable to get content URI for $this", e)
    null
}
