package com.pixdroid.app.ui.icons

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.pixdroid.app.R
import java.util.concurrent.ConcurrentHashMap

private const val GlyphScale = 0.885f

private object SymbolsFont {
    private val cache = ConcurrentHashMap<String, FontFamily>()
    private var fallback: FontFamily? = null
    private val lock = Any()

    fun fallback(context: Context): FontFamily {
        fallback?.let { return it }
        synchronized(lock) {
            fallback?.let { return it }
            val typeface = runCatching {
                ResourcesCompat.getFont(context, R.font.material_symbols_outlined)
            }.getOrNull()
            val family = if (typeface != null) FontFamily(typeface)
            else FontFamily(Font(R.font.material_symbols_outlined))
            fallback = family
            return family
        }
    }

    fun forStyle(context: Context, filled: Boolean, weight: Int, grade: Float, opsz: Float): FontFamily {
        val manufacturer = Build.MANUFACTURER.lowercase()
        if (manufacturer.contains("xiaomi") || manufacturer.contains("redmi") || manufacturer.contains("poco")) {
            return fallback(context)
        }
        return cache.getOrPut("$filled-$weight-$grade-$opsz") {
            runCatching {
                FontFamily(
                    Font(
                        resId = R.font.material_symbols_outlined,
                        variationSettings = FontVariation.Settings(
                            FontVariation.weight(weight),
                            FontVariation.Setting("FILL", if (filled) 1f else 0f),
                            FontVariation.Setting("GRAD", grade),
                            FontVariation.Setting("opsz", opsz)
                        )
                    )
                )
            }.getOrElse { fallback(context) }
        }
    }
}

/** Material Symbols glyph rendered through OpenType ligatures. */
@Composable
fun PixIcon(
    name: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = 24.dp,
    filled: Boolean = false,
    weight: Int = 400,
    grade: Float = 0f
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val family = remember(filled, weight, grade, size) {
        SymbolsFont.forStyle(context, filled, weight, grade, size.value)
    }
    Box(
        modifier = modifier.size(size).semantics(mergeDescendants = true) {
            if (contentDescription != null) this.contentDescription = contentDescription
            role = Role.Image
        },
        contentAlignment = Alignment.Center
    ) {
        val glyph = size * GlyphScale
        androidx.compose.material3.Text(
            text = name,
            fontFamily = family,
            fontSize = glyph.value.sp,
            color = tint,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            style = TextStyle(
                lineHeight = glyph.value.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
        )
    }
}

/** Frequently used Material Symbols names, centralised to avoid typos. */
object PixSymbols {
    const val Home = "home"
    const val Create = "add_photo_alternate"
    const val Results = "photo_library"
    const val Settings = "settings"

    const val AutoAwesome = "auto_awesome"
    const val Sparkle = "flare"
    const val Enhance = "auto_fix_high"
    const val Photo = "image"
    const val Photos = "photo_library"
    const val Add = "add"
    const val Remove = "remove"
    const val Close = "close"
    const val Check = "check"
    const val CheckCircle = "check_circle"
    const val ArrowBack = "arrow_back"
    const val ArrowForward = "arrow_forward"
    const val ChevronRight = "chevron_right"
    const val ExpandMore = "expand_more"
    const val MoreVert = "more_vert"
    const val MoreHoriz = "more_horiz"
    const val Search = "search"
    const val Filter = "filter_list"
    const val Sort = "sort"
    const val Favorite = "favorite"
    const val FavoriteBorder = "favorite_border"
    const val Delete = "delete"
    const val Share = "share"
    const val Download = "download"
    const val Upload = "upload"
    const val Folder = "folder"
    const val Zip = "folder_zip"
    const val Info = "info"
    const val Warning = "warning"
    const val Error = "error"
    const val Key = "key"
    const val Lock = "lock"
    const val Shield = "verified_user"
    const val Visibility = "visibility"
    const val VisibilityOff = "visibility_off"
    const val Palette = "palette"
    const val Tune = "tune"
    const val Speed = "speed"
    const val Storage = "storage"
    const val Cloud = "cloud"
    const val Notifications = "notifications"
    const val Battery = "battery_saver"
    const val Wifi = "wifi"
    const val Credit = "toll"
    const val Developer = "code"
    const val Person = "person"
    const val Analytics = "analytics"
    const val History = "history"
    const val Queue = "queue"
    const val Pause = "pause"
    const val Play = "play_arrow"
    const val Stop = "stop"
    const val Refresh = "refresh"
    const val Retry = "replay"
    const val Compare = "compare"
    const val Reference = "collections"
    const val ZoomIn = "zoom_in"
    const val Crop = "crop"
    const val Image = "image"
    const val Layers = "layers"
    const val Link = "link"
    const val Text = "text_fields"
    const val CropFree = "crop_free"
    const val Drag = "drag_indicator"
    const val Edit = "edit"
    const val Save = "save"
    const val Restore = "restore"
    const val UploadFile = "upload_file"
    const val Left = "first_page"
    const val Right = "last_page"
    const val Grid = "grid_view"
    const val ViewAgenda = "view_agenda"
    const val Star = "star"
    const val Help = "help"
    const val Logout = "logout"
    const val Fingerprint = "fingerprint"
    const val Phone = "smartphone"
    const val Timer = "timer"
    const val Bolt = "bolt"
    const val Diamond = "diamond"
    const val TouchApp = "touch_app"
    const val ChevronLeft = "chevron_left"
    const val ExpandLess = "expand_less"
    const val Description = "description"
    const val Contrast = "contrast"
    const val Animation = "animation"
    const val TextFields = "text_fields"
    const val AspectRatio = "aspect_ratio"
    const val HighQuality = "high_quality"
    const val Memory = "memory"
    const val Merge = "merge"
    const val PhotoSizeSelectLarge = "photo_size_select_large"
    const val SelectAll = "select_all"
    const val Deselect = "deselect"
}

