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

private const val GlyphScale = 1f

private val symbolCodePoints = mapOf(
    "smartphone" to 0xE7BA,
    "restore" to 0xE8B3,
    "auto_fix_high" to 0xE65F,
    "account_balance_wallet" to 0xE850,
    "add" to 0xE145,
    "add_photo_alternate" to 0xE43E,
    "analytics" to 0xEF3E,
    "animation" to 0xE71C,
    "arrow_back" to 0xE5C4,
    "arrow_forward" to 0xE5C8,
    "aspect_ratio" to 0xE85B,
    "auto_awesome" to 0xE65F,
    "battery_charging_full" to 0xE1A3,
    "battery_saver" to 0xE1A3,
    "bolt" to 0xEA0B,
    "check" to 0xE5CA,
    "check_circle" to 0xF0BE,
    "chevron_left" to 0xE5CB,
    "chevron_right" to 0xE5CC,
    "close" to 0xE5CD,
    "cloud" to 0xF15C,
    "code" to 0xE86F,
    "collections" to 0xE413,
    "compare" to 0xE3B9,
    "contrast" to 0xEB37,
    "crop" to 0xE3BE,
    "crop_free" to 0xE3C2,
    "delete" to 0xE92E,
    "description" to 0xE873,
    "deselect" to 0xEBB6,
    "diamond" to 0xEAD5,
    "download" to 0xF090,
    "drafts" to 0xE151,
    "drag_indicator" to 0xE945,
    "edit" to 0xF097,
    "error" to 0xF8B6,
    "expand_less" to 0xE5CE,
    "expand_more" to 0xE5CF,
    "favorite" to 0xE87E,
    "favorite_border" to 0xE87E,
    "filter_list" to 0xE152,
    "fingerprint" to 0xE90D,
    "first_page" to 0xE5C4,
    "flare" to 0xE65F,
    "folder" to 0xE2C7,
    "folder_zip" to 0xE2C7,
    "format_list_bulleted" to 0xE241,
    "grid_view" to 0xE9B0,
    "height" to 0xEA16,
    "help" to 0xE8FD,
    "high_quality" to 0xE024,
    "history" to 0xE8B3,
    "home" to 0xE9B2,
    "image" to 0xE3F4,
    "info" to 0xE88E,
    "input" to 0xE890,
    "join_inner" to 0xEAF4,
    "key" to 0xE73C,
    "last_page" to 0xE5C8,
    "layers" to 0xE53B,
    "link" to 0xE250,
    "lock" to 0xE899,
    "logout" to 0xE9BA,
    "memory" to 0xE322,
    "merge" to 0xEAF4,
    "more_horiz" to 0xE5D3,
    "more_vert" to 0xE5D4,
    "notifications" to 0xE7F5,
    "output" to 0xEBBE,
    "palette" to 0xE40A,
    "pause" to 0xE1A2,
    "pause_circle" to 0xE1A2,
    "person" to 0xF0D3,
    "photo_library" to 0xE413,
    "photo_size_select_large" to 0xE433,
    "play_arrow" to 0xE1C4,
    "play_circle" to 0xE1C4,
    "privacy" to 0xF148,
    "queue" to 0xE241,
    "radio_button_checked" to 0xE837,
    "radio_button_unchecked" to 0xE836,
    "refresh" to 0xE5D5,
    "remove" to 0xE15B,
    "replay" to 0xE5D5,
    "save" to 0xE161,
    "search" to 0xE8B6,
    "select_all" to 0xE162,
    "settings" to 0xE8B8,
    "share" to 0xE80D,
    "sort" to 0xE164,
    "speed" to 0xE9E4,
    "star" to 0xF09A,
    "steps" to 0xF6DA,
    "stop" to 0xE047,
    "storage" to 0xE1DB,
    "text_fields" to 0xE262,
    "timer" to 0xE425,
    "toll" to 0xE850,
    "touch_app" to 0xE913,
    "tune" to 0xE429,
    "upload" to 0xF09B,
    "upload_file" to 0xE9FC,
    "verified_user" to 0xF013,
    "view_agenda" to 0xE8E9,
    "visibility" to 0xE8F4,
    "visibility_off" to 0xE8F5,
    "warning" to 0xF083,
    "width" to 0xF730,
    "wifi" to 0xE63E,
    "zoom_in" to 0xE8FF
)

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
    weight: Int = 500,
    grade: Float = 0f
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val family = remember(filled, weight, grade, size) {
        SymbolsFont.forStyle(context, filled, weight, grade, size.value)
    }
    Box(
        modifier = modifier.size(size).semantics(mergeDescendants = true) {
            if (contentDescription != null) this.contentDescription = contentDescription
            if (contentDescription != null) role = Role.Image
        },
        contentAlignment = Alignment.Center
    ) {
        val glyph = size * GlyphScale
        androidx.compose.material3.Text(
            text = remember(name) { String(Character.toChars(symbolCodePoints[name] ?: symbolCodePoints.getValue("help"))) },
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

