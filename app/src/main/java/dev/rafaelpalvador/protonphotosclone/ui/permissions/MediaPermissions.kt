package dev.rafaelpalvador.protonphotosclone.ui.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Permissões de mídia por versão do Android:
 *  - 13+ (API 33): READ_MEDIA_IMAGES + READ_MEDIA_VIDEO
 *  - 14+ (API 34): + READ_MEDIA_VISUAL_USER_SELECTED (acesso parcial)
 *  - 12- (API <= 32): READ_EXTERNAL_STORAGE
 */
object MediaPermissions {

    fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    enum class Access { FULL, PARTIAL, NONE }

    fun currentAccess(context: Context): Access {
        fun granted(permission: String): Boolean =
            ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED

        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val images = granted(Manifest.permission.READ_MEDIA_IMAGES)
                val videos = granted(Manifest.permission.READ_MEDIA_VIDEO)
                when {
                    images && videos -> Access.FULL
                    // Acesso parcial do Android 14+ ou só um dos tipos liberado.
                    images || videos ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                            granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)) ->
                        Access.PARTIAL
                    else -> Access.NONE
                }
            }
            granted(Manifest.permission.READ_EXTERNAL_STORAGE) -> Access.FULL
            else -> Access.NONE
        }
    }
}
