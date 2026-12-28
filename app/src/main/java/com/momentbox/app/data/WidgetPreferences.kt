package com.momentbox.app.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.momentbox.app.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "momentbox_prefs")

enum class QuoteAlign(val id: String, val label: String) {
    LEFT("left", "Kiri"),
    CENTER("center", "Tengah"),
    RIGHT("right", "Kanan");

    companion object {
        fun fromId(id: String?): QuoteAlign = entries.firstOrNull { it.id == id } ?: CENTER
    }
}

enum class DrawerTab(val id: String) {
    TASKS("tasks"),
    NOTES("notes");

    companion object {
        fun fromId(id: String?): DrawerTab = entries.firstOrNull { it.id == id } ?: TASKS
    }
}

enum class ThemeArchetype {
    EDITORIAL,
    MASTHEAD,
    VINYL_SPLIT,
    SMOKE_GLASS,
    BENTO_MODULAR
}

enum class EditorialPalette(
    val id: String,
    val num: String,
    val displayName: String,
    val badge: String,
    val isLight: Boolean,
    val archetype: ThemeArchetype,
    val cardHex: Int,
    val card2Hex: Int,
    val borderHex: Int,
    val dividerHex: Int,
    val textHex: Int,
    val mutedHex: Int,
    val lyricActiveHex: Int,
    val pillBgHex: Int,
    val pillBorderHex: Int,
    val pillTextHex: Int,
    val btnPrimaryBgHex: Int,
    val btnPrimaryTextHex: Int,
    val btnSecBgHex: Int,
    val btnSecTextHex: Int,
    val rowBgHex: Int,
    val dotActiveHex: Int,
    val checkHex: Int,
    val spotifyHex: Int,
    val tabActiveTextHex: Int,
    val cardRadiusDp: Int,
    val photoRadiusDp: Int,
    val cardRes: Int,
    val card2Res: Int,
    val pillRes: Int,
    val rowRes: Int,
    val tabActRes: Int,
    val priBtnRes: Int,
    val secBtnRes: Int,
    val photoClipRes: Int
) {
    POLAROID(
        id = "polaroid",
        num = "01",
        displayName = "Polaroid Editorial",
        badge = "Klasik Gelap",
        isLight = false,
        archetype = ThemeArchetype.EDITORIAL,
        cardHex = 0xFF0F172A.toInt(),
        card2Hex = 0xFF162033.toInt(),
        borderHex = 0xFF1E293B.toInt(),
        dividerHex = 0xFF1E293B.toInt(),
        textHex = 0xFFF1F5F9.toInt(),
        mutedHex = 0xFF94A3B8.toInt(),
        lyricActiveHex = 0xFFFFFFFF.toInt(),
        pillBgHex = 0xFF1E293B.toInt(),
        pillBorderHex = 0xFF334155.toInt(),
        pillTextHex = 0xFFE2E8F0.toInt(),
        btnPrimaryBgHex = 0xFFE2E8F0.toInt(),
        btnPrimaryTextHex = 0xFF0F172A.toInt(),
        btnSecBgHex = 0xFF1E293B.toInt(),
        btnSecTextHex = 0xFFCBD5E1.toInt(),
        rowBgHex = 0xFF162033.toInt(),
        dotActiveHex = 0xFF93C5FD.toInt(),
        checkHex = 0xFF38BDF8.toInt(),
        spotifyHex = 0xFF4ADE80.toInt(),
        tabActiveTextHex = 0xFF090A0D.toInt(),
        cardRadiusDp = 16,
        photoRadiusDp = 10,
        cardRes = R.drawable.th_polaroid_card,
        card2Res = R.drawable.th_polaroid_card2,
        pillRes = R.drawable.th_polaroid_pill,
        rowRes = R.drawable.th_polaroid_row,
        tabActRes = R.drawable.th_polaroid_tab_act,
        priBtnRes = R.drawable.th_polaroid_pri,
        secBtnRes = R.drawable.th_polaroid_sec,
        photoClipRes = R.drawable.th_polaroid_clip
    ),
    LEICA(
        id = "leica",
        num = "02",
        displayName = "Leica 35mm Film",
        badge = "#1 Gelap",
        isLight = false,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFF0C0C0D.toInt(),
        card2Hex = 0xFF161411.toInt(),
        borderHex = 0xFF2A2620.toInt(),
        dividerHex = 0xFF26221C.toInt(),
        textHex = 0xFFF3F0E8.toInt(),
        mutedHex = 0xFFA39B8B.toInt(),
        lyricActiveHex = 0xFFF6E2B3.toInt(),
        pillBgHex = 0xFF171512.toInt(),
        pillBorderHex = 0xFF3B3327.toInt(),
        pillTextHex = 0xFFDEC48F.toInt(),
        btnPrimaryBgHex = 0xFFC8A96E.toInt(),
        btnPrimaryTextHex = 0xFF0C0C0D.toInt(),
        btnSecBgHex = 0xFF1B1916.toInt(),
        btnSecTextHex = 0xFFDFD7C8.toInt(),
        rowBgHex = 0xFF161411.toInt(),
        dotActiveHex = 0xFFC8A96E.toInt(),
        checkHex = 0xFFC8A96E.toInt(),
        spotifyHex = 0xFFC8A96E.toInt(),
        tabActiveTextHex = 0xFF0C0C0D.toInt(),
        cardRadiusDp = 14,
        photoRadiusDp = 7,
        cardRes = R.drawable.th_leica_card,
        card2Res = R.drawable.th_leica_card2,
        pillRes = R.drawable.th_leica_pill,
        rowRes = R.drawable.th_leica_row,
        tabActRes = R.drawable.th_leica_tab_act,
        priBtnRes = R.drawable.th_leica_pri,
        secBtnRes = R.drawable.th_leica_sec,
        photoClipRes = R.drawable.th_leica_clip
    ),
    VINYL(
        id = "vinyl",
        num = "03",
        displayName = "Vinyl Sleeve Split",
        badge = "Split Gelap",
        isLight = false,
        archetype = ThemeArchetype.VINYL_SPLIT,
        cardHex = 0xFF131218.toInt(),
        card2Hex = 0xFF1C1A26.toInt(),
        borderHex = 0xFF272433.toInt(),
        dividerHex = 0xFF262333.toInt(),
        textHex = 0xFFF3F1F8.toInt(),
        mutedHex = 0xFF9CA3AF.toInt(),
        lyricActiveHex = 0xFFFFFFFF.toInt(),
        pillBgHex = 0xFF211E2E.toInt(),
        pillBorderHex = 0xFF342F47.toInt(),
        pillTextHex = 0xFFDDD6FE.toInt(),
        btnPrimaryBgHex = 0xFFDDD6FE.toInt(),
        btnPrimaryTextHex = 0xFF131218.toInt(),
        btnSecBgHex = 0xFF211E2E.toInt(),
        btnSecTextHex = 0xFFD1D5DB.toInt(),
        rowBgHex = 0xFF1C1A26.toInt(),
        dotActiveHex = 0xFFC4B5FD.toInt(),
        checkHex = 0xFFC4B5FD.toInt(),
        spotifyHex = 0xFFA78BFA.toInt(),
        tabActiveTextHex = 0xFF131218.toInt(),
        cardRadiusDp = 18,
        photoRadiusDp = 11,
        cardRes = R.drawable.th_vinyl_card,
        card2Res = R.drawable.th_vinyl_card2,
        pillRes = R.drawable.th_vinyl_pill,
        rowRes = R.drawable.th_vinyl_row,
        tabActRes = R.drawable.th_vinyl_tab_act,
        priBtnRes = R.drawable.th_vinyl_pri,
        secBtnRes = R.drawable.th_vinyl_sec,
        photoClipRes = R.drawable.th_vinyl_clip
    ),
    GLASS(
        id = "glass",
        num = "04",
        displayName = "HyperOS Smoke Glass",
        badge = "Kaca Gelap",
        isLight = false,
        archetype = ThemeArchetype.SMOKE_GLASS,
        cardHex = 0xCC0B0F14.toInt(),
        card2Hex = 0xB80B0F14.toInt(),
        borderHex = 0x33FFFFFF.toInt(),
        dividerHex = 0x24FFFFFF.toInt(),
        textHex = 0xFFF8FAFC.toInt(),
        mutedHex = 0xFFCBD5E1.toInt(),
        lyricActiveHex = 0xFFFFFFFF.toInt(),
        pillBgHex = 0x29FFFFFF.toInt(),
        pillBorderHex = 0x38FFFFFF.toInt(),
        pillTextHex = 0xFFFFFFFF.toInt(),
        btnPrimaryBgHex = 0xFFFFFFFF.toInt(),
        btnPrimaryTextHex = 0xFF090D12.toInt(),
        btnSecBgHex = 0x29FFFFFF.toInt(),
        btnSecTextHex = 0xFFFFFFFF.toInt(),
        rowBgHex = 0x1FFFFFFF.toInt(),
        dotActiveHex = 0xFF86EFAC.toInt(),
        checkHex = 0xFF86EFAC.toInt(),
        spotifyHex = 0xFF4ADE80.toInt(),
        tabActiveTextHex = 0xFF090A0D.toInt(),
        cardRadiusDp = 16,
        photoRadiusDp = 22,
        cardRes = R.drawable.th_glass_card,
        card2Res = R.drawable.th_glass_card2,
        pillRes = R.drawable.th_glass_pill,
        rowRes = R.drawable.th_glass_row,
        tabActRes = R.drawable.th_glass_tab_act,
        priBtnRes = R.drawable.th_glass_pri,
        secBtnRes = R.drawable.th_glass_sec,
        photoClipRes = R.drawable.th_glass_clip
    ),
    GALLERY(
        id = "gallery",
        num = "05",
        displayName = "Gallery Passepartout",
        badge = "Museum Gelap",
        isLight = false,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFF1B1917.toInt(),
        card2Hex = 0xFF141210.toInt(),
        borderHex = 0xFF35302A.toInt(),
        dividerHex = 0xFF2E2924.toInt(),
        textHex = 0xFFF2ECE1.toInt(),
        mutedHex = 0xFFA69D90.toInt(),
        lyricActiveHex = 0xFFFAF6EE.toInt(),
        pillBgHex = 0xFF26221E.toInt(),
        pillBorderHex = 0xFF443D34.toInt(),
        pillTextHex = 0xFFE5D5BC.toInt(),
        btnPrimaryBgHex = 0xFFDEC8A4.toInt(),
        btnPrimaryTextHex = 0xFF1B1917.toInt(),
        btnSecBgHex = 0xFF292521.toInt(),
        btnSecTextHex = 0xFFD6CEC2.toInt(),
        rowBgHex = 0xFF24201C.toInt(),
        dotActiveHex = 0xFFD4B996.toInt(),
        checkHex = 0xFFDEC8A4.toInt(),
        spotifyHex = 0xFFDEC8A4.toInt(),
        tabActiveTextHex = 0xFF1B1917.toInt(),
        cardRadiusDp = 12,
        photoRadiusDp = 3,
        cardRes = R.drawable.th_gallery_card,
        card2Res = R.drawable.th_gallery_card2,
        pillRes = R.drawable.th_gallery_pill,
        rowRes = R.drawable.th_gallery_row,
        tabActRes = R.drawable.th_gallery_tab_act,
        priBtnRes = R.drawable.th_gallery_pri,
        secBtnRes = R.drawable.th_gallery_sec,
        photoClipRes = R.drawable.th_gallery_clip
    ),
    NOTHING(
        id = "nothing",
        num = "06",
        displayName = "Nothing Mono-Tech",
        badge = "AMOLED",
        isLight = false,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFF08080A.toInt(),
        card2Hex = 0xFF121215.toInt(),
        borderHex = 0xFF26262B.toInt(),
        dividerHex = 0xFF222227.toInt(),
        textHex = 0xFFF4F4F5.toInt(),
        mutedHex = 0xFFA1A1AA.toInt(),
        lyricActiveHex = 0xFFFFFFFF.toInt(),
        pillBgHex = 0xFF18181B.toInt(),
        pillBorderHex = 0xFF3F3F46.toInt(),
        pillTextHex = 0xFFE4E4E7.toInt(),
        btnPrimaryBgHex = 0xFFFFFFFF.toInt(),
        btnPrimaryTextHex = 0xFF08080A.toInt(),
        btnSecBgHex = 0xFF18181B.toInt(),
        btnSecTextHex = 0xFFE4E4E7.toInt(),
        rowBgHex = 0xFF121215.toInt(),
        dotActiveHex = 0xFFEF4444.toInt(),
        checkHex = 0xFFEF4444.toInt(),
        spotifyHex = 0xFFEF4444.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 16,
        photoRadiusDp = 10,
        cardRes = R.drawable.th_nothing_card,
        card2Res = R.drawable.th_nothing_card2,
        pillRes = R.drawable.th_nothing_pill,
        rowRes = R.drawable.th_nothing_row,
        tabActRes = R.drawable.th_nothing_tab_act,
        priBtnRes = R.drawable.th_nothing_pri,
        secBtnRes = R.drawable.th_nothing_sec,
        photoClipRes = R.drawable.th_nothing_clip
    ),
    BENTO(
        id = "bento",
        num = "07",
        displayName = "Architectural Bento",
        badge = "2 Modul Gelap",
        isLight = false,
        archetype = ThemeArchetype.BENTO_MODULAR,
        cardHex = 0xFF10161E.toInt(),
        card2Hex = 0xFF151E29.toInt(),
        borderHex = 0xFF212D3B.toInt(),
        dividerHex = 0xFF1E2936.toInt(),
        textHex = 0xFFEFF6FF.toInt(),
        mutedHex = 0xFF94A3B8.toInt(),
        lyricActiveHex = 0xFFFFFFFF.toInt(),
        pillBgHex = 0xFF1E2B3A.toInt(),
        pillBorderHex = 0xFF2F4359.toInt(),
        pillTextHex = 0xFFBAE6FD.toInt(),
        btnPrimaryBgHex = 0xFFE0F2FE.toInt(),
        btnPrimaryTextHex = 0xFF0C131B.toInt(),
        btnSecBgHex = 0xFF1F2C3C.toInt(),
        btnSecTextHex = 0xFFCBD5E1.toInt(),
        rowBgHex = 0xFF17202B.toInt(),
        dotActiveHex = 0xFF7DD3FC.toInt(),
        checkHex = 0xFF38BDF8.toInt(),
        spotifyHex = 0xFF38BDF8.toInt(),
        tabActiveTextHex = 0xFF090A0D.toInt(),
        cardRadiusDp = 15,
        photoRadiusDp = 11,
        cardRes = R.drawable.th_bento_card,
        card2Res = R.drawable.th_bento_card2,
        pillRes = R.drawable.th_bento_pill,
        rowRes = R.drawable.th_bento_row,
        tabActRes = R.drawable.th_bento_tab_act,
        priBtnRes = R.drawable.th_bento_pri,
        secBtnRes = R.drawable.th_bento_sec,
        photoClipRes = R.drawable.th_bento_clip
    ),
    KINFOLK(
        id = "kinfolk",
        num = "08",
        displayName = "Kinfolk Magazine",
        badge = "Print Gelap",
        isLight = false,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFF181615.toInt(),
        card2Hex = 0xFF221F1D.toInt(),
        borderHex = 0xFF2E2A27.toInt(),
        dividerHex = 0xFF3A342F.toInt(),
        textHex = 0xFFF5F0E8.toInt(),
        mutedHex = 0xFFA89F94.toInt(),
        lyricActiveHex = 0xFFFAF6EE.toInt(),
        pillBgHex = 0xFF262220.toInt(),
        pillBorderHex = 0xFF3A342F.toInt(),
        pillTextHex = 0xFFE7D8C5.toInt(),
        btnPrimaryBgHex = 0xFFEFE6D8.toInt(),
        btnPrimaryTextHex = 0xFF181615.toInt(),
        btnSecBgHex = 0xFF262320.toInt(),
        btnSecTextHex = 0xFFD6CCC0.toInt(),
        rowBgHex = 0xFF221F1D.toInt(),
        dotActiveHex = 0xFFE7D8C5.toInt(),
        checkHex = 0xFFE7D8C5.toInt(),
        spotifyHex = 0xFF4ADE80.toInt(),
        tabActiveTextHex = 0xFF181615.toInt(),
        cardRadiusDp = 14,
        photoRadiusDp = 6,
        cardRes = R.drawable.th_kinfolk_card,
        card2Res = R.drawable.th_kinfolk_card2,
        pillRes = R.drawable.th_kinfolk_pill,
        rowRes = R.drawable.th_kinfolk_row,
        tabActRes = R.drawable.th_kinfolk_tab_act,
        priBtnRes = R.drawable.th_kinfolk_pri,
        secBtnRes = R.drawable.th_kinfolk_sec,
        photoClipRes = R.drawable.th_kinfolk_clip
    ),
    BRAUN(
        id = "braun",
        num = "09",
        displayName = "Braun Hi-Fi Deck",
        badge = "Audio Gelap",
        isLight = false,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFF22252A.toInt(),
        card2Hex = 0xFF0F1013.toInt(),
        borderHex = 0xFF363A42.toInt(),
        dividerHex = 0xFF2D3138.toInt(),
        textHex = 0xFFF4F4F6.toInt(),
        mutedHex = 0xFF9CA3AF.toInt(),
        lyricActiveHex = 0xFFFDBA74.toInt(),
        pillBgHex = 0xFF2B2F36.toInt(),
        pillBorderHex = 0xFF3E434D.toInt(),
        pillTextHex = 0xFFE4E4E7.toInt(),
        btnPrimaryBgHex = 0xFFEA580C.toInt(),
        btnPrimaryTextHex = 0xFFFFFFFF.toInt(),
        btnSecBgHex = 0xFF2A2E35.toInt(),
        btnSecTextHex = 0xFFE4E4E7.toInt(),
        rowBgHex = 0xFF242830.toInt(),
        dotActiveHex = 0xFFFB923C.toInt(),
        checkHex = 0xFFFB923C.toInt(),
        spotifyHex = 0xFFEA580C.toInt(),
        tabActiveTextHex = 0xFF090A0D.toInt(),
        cardRadiusDp = 16,
        photoRadiusDp = 8,
        cardRes = R.drawable.th_braun_card,
        card2Res = R.drawable.th_braun_card2,
        pillRes = R.drawable.th_braun_pill,
        rowRes = R.drawable.th_braun_row,
        tabActRes = R.drawable.th_braun_tab_act,
        priBtnRes = R.drawable.th_braun_pri,
        secBtnRes = R.drawable.th_braun_sec,
        photoClipRes = R.drawable.th_braun_clip
    ),
    ZEN(
        id = "zen",
        num = "10",
        displayName = "Zen Wabi-Sabi",
        badge = "Tenang Gelap",
        isLight = false,
        archetype = ThemeArchetype.EDITORIAL,
        cardHex = 0xFF171714.toInt(),
        card2Hex = 0xFF20211C.toInt(),
        borderHex = 0xFF2B2B25.toInt(),
        dividerHex = 0xFF262722.toInt(),
        textHex = 0xFFE7E2D8.toInt(),
        mutedHex = 0xFF9E9A8E.toInt(),
        lyricActiveHex = 0xFFFFFFFF.toInt(),
        pillBgHex = 0xFF22231E.toInt(),
        pillBorderHex = 0xFF353830.toInt(),
        pillTextHex = 0xFFC8D5CB.toInt(),
        btnPrimaryBgHex = 0xFFD8D2C5.toInt(),
        btnPrimaryTextHex = 0xFF171714.toInt(),
        btnSecBgHex = 0xFF242520.toInt(),
        btnSecTextHex = 0xFFCFCAC0.toInt(),
        rowBgHex = 0xFF20211C.toInt(),
        dotActiveHex = 0xFF84A98C.toInt(),
        checkHex = 0xFF84A98C.toInt(),
        spotifyHex = 0xFF84A98C.toInt(),
        tabActiveTextHex = 0xFF171714.toInt(),
        cardRadiusDp = 24,
        photoRadiusDp = 16,
        cardRes = R.drawable.th_zen_card,
        card2Res = R.drawable.th_zen_card2,
        pillRes = R.drawable.th_zen_pill,
        rowRes = R.drawable.th_zen_row,
        tabActRes = R.drawable.th_zen_tab_act,
        priBtnRes = R.drawable.th_zen_pri,
        secBtnRes = R.drawable.th_zen_sec,
        photoClipRes = R.drawable.th_zen_clip
    ),
    ALABASTER(
        id = "alabaster",
        num = "11",
        displayName = "Alabaster Polaroid",
        badge = "Klasik Terang",
        isLight = true,
        archetype = ThemeArchetype.EDITORIAL,
        cardHex = 0xFFF8F6F1.toInt(),
        card2Hex = 0xFFEFECE5.toInt(),
        borderHex = 0xFFDCD6CA.toInt(),
        dividerHex = 0xFFE6E1D7.toInt(),
        textHex = 0xFF1C1917.toInt(),
        mutedHex = 0xFF57534E.toInt(),
        lyricActiveHex = 0xFF09090B.toInt(),
        pillBgHex = 0xFFECE7DE.toInt(),
        pillBorderHex = 0xFFD6CFC3.toInt(),
        pillTextHex = 0xFF292524.toInt(),
        btnPrimaryBgHex = 0xFF1C1917.toInt(),
        btnPrimaryTextHex = 0xFFF8F6F1.toInt(),
        btnSecBgHex = 0xFFEAE5DC.toInt(),
        btnSecTextHex = 0xFF292524.toInt(),
        rowBgHex = 0xFFEFECE5.toInt(),
        dotActiveHex = 0xFF1C1917.toInt(),
        checkHex = 0xFF1C1917.toInt(),
        spotifyHex = 0xFF16A34A.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 16,
        photoRadiusDp = 10,
        cardRes = R.drawable.th_alabaster_card,
        card2Res = R.drawable.th_alabaster_card2,
        pillRes = R.drawable.th_alabaster_pill,
        rowRes = R.drawable.th_alabaster_row,
        tabActRes = R.drawable.th_alabaster_tab_act,
        priBtnRes = R.drawable.th_alabaster_pri,
        secBtnRes = R.drawable.th_alabaster_sec,
        photoClipRes = R.drawable.th_alabaster_clip
    ),
    LEICA_SILVER(
        id = "leica_silver",
        num = "12",
        displayName = "Leica Silver Chrome",
        badge = "#1 Terang",
        isLight = true,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFFF5F6F8.toInt(),
        card2Hex = 0xFFE2E6EC.toInt(),
        borderHex = 0xFFC8CFD9.toInt(),
        dividerHex = 0xFFD5DAE2.toInt(),
        textHex = 0xFF111317.toInt(),
        mutedHex = 0xFF4B5563.toInt(),
        lyricActiveHex = 0xFFB91C1C.toInt(),
        pillBgHex = 0xFFDFE3EA.toInt(),
        pillBorderHex = 0xFFC3C9D4.toInt(),
        pillTextHex = 0xFF111317.toInt(),
        btnPrimaryBgHex = 0xFF111317.toInt(),
        btnPrimaryTextHex = 0xFFF9FAFB.toInt(),
        btnSecBgHex = 0xFFDCE0E7.toInt(),
        btnSecTextHex = 0xFF1F2937.toInt(),
        rowBgHex = 0xFFE4E7ED.toInt(),
        dotActiveHex = 0xFFDC2626.toInt(),
        checkHex = 0xFFB91C1C.toInt(),
        spotifyHex = 0xFFDC2626.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 14,
        photoRadiusDp = 7,
        cardRes = R.drawable.th_leica_silver_card,
        card2Res = R.drawable.th_leica_silver_card2,
        pillRes = R.drawable.th_leica_silver_pill,
        rowRes = R.drawable.th_leica_silver_row,
        tabActRes = R.drawable.th_leica_silver_tab_act,
        priBtnRes = R.drawable.th_leica_silver_pri,
        secBtnRes = R.drawable.th_leica_silver_sec,
        photoClipRes = R.drawable.th_leica_silver_clip
    ),
    IVORY_VINYL(
        id = "ivory_vinyl",
        num = "13",
        displayName = "Ivory Vinyl Sleeve",
        badge = "Split Terang",
        isLight = true,
        archetype = ThemeArchetype.VINYL_SPLIT,
        cardHex = 0xFFFAF7F1.toInt(),
        card2Hex = 0xFFF0EBE0.toInt(),
        borderHex = 0xFFDFD7C5.toInt(),
        dividerHex = 0xFFE8E1D5.toInt(),
        textHex = 0xFF1F1D1A.toInt(),
        mutedHex = 0xFF6B6359.toInt(),
        lyricActiveHex = 0xFF09090B.toInt(),
        pillBgHex = 0xFFEFE9DD.toInt(),
        pillBorderHex = 0xFFDDD4C3.toInt(),
        pillTextHex = 0xFF292524.toInt(),
        btnPrimaryBgHex = 0xFF24201C.toInt(),
        btnPrimaryTextHex = 0xFFFAF7F1.toInt(),
        btnSecBgHex = 0xFFECE5D8.toInt(),
        btnSecTextHex = 0xFF292524.toInt(),
        rowBgHex = 0xFFF0EBE0.toInt(),
        dotActiveHex = 0xFF8C6D46.toInt(),
        checkHex = 0xFF8C6D46.toInt(),
        spotifyHex = 0xFF16A34A.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 18,
        photoRadiusDp = 11,
        cardRes = R.drawable.th_ivory_vinyl_card,
        card2Res = R.drawable.th_ivory_vinyl_card2,
        pillRes = R.drawable.th_ivory_vinyl_pill,
        rowRes = R.drawable.th_ivory_vinyl_row,
        tabActRes = R.drawable.th_ivory_vinyl_tab_act,
        priBtnRes = R.drawable.th_ivory_vinyl_pri,
        secBtnRes = R.drawable.th_ivory_vinyl_sec,
        photoClipRes = R.drawable.th_ivory_vinyl_clip
    ),
    DAYLIGHT_FROST(
        id = "daylight_frost",
        num = "14",
        displayName = "HyperOS Daylight Frost",
        badge = "Kaca Putih",
        isLight = true,
        archetype = ThemeArchetype.SMOKE_GLASS,
        cardHex = 0xE0FFFFFF.toInt(),
        card2Hex = 0xD6FFFFFF.toInt(),
        borderHex = 0xFFFFFFFF.toInt(),
        dividerHex = 0x1A000000.toInt(),
        textHex = 0xFF111827.toInt(),
        mutedHex = 0xFF4B5563.toInt(),
        lyricActiveHex = 0xFF09090B.toInt(),
        pillBgHex = 0x1718181B.toInt(),
        pillBorderHex = 0x2618181B.toInt(),
        pillTextHex = 0xFF18181B.toInt(),
        btnPrimaryBgHex = 0xFF18181B.toInt(),
        btnPrimaryTextHex = 0xFFFFFFFF.toInt(),
        btnSecBgHex = 0x1A18181B.toInt(),
        btnSecTextHex = 0xFF18181B.toInt(),
        rowBgHex = 0x1218181B.toInt(),
        dotActiveHex = 0xFF18181B.toInt(),
        checkHex = 0xFF18181B.toInt(),
        spotifyHex = 0xFF16A34A.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 16,
        photoRadiusDp = 22,
        cardRes = R.drawable.th_daylight_frost_card,
        card2Res = R.drawable.th_daylight_frost_card2,
        pillRes = R.drawable.th_daylight_frost_pill,
        rowRes = R.drawable.th_daylight_frost_row,
        tabActRes = R.drawable.th_daylight_frost_tab_act,
        priBtnRes = R.drawable.th_daylight_frost_pri,
        secBtnRes = R.drawable.th_daylight_frost_sec,
        photoClipRes = R.drawable.th_daylight_frost_clip
    ),
    LOUVRE_MAT(
        id = "louvre_mat",
        num = "15",
        displayName = "Louvre Museum Mat",
        badge = "Galeri Eropa",
        isLight = true,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFFF4EFE6.toInt(),
        card2Hex = 0xFFFDFBF7.toInt(),
        borderHex = 0xFFD6CCBC.toInt(),
        dividerHex = 0xFFE2DACB.toInt(),
        textHex = 0xFF1E1B18.toInt(),
        mutedHex = 0xFF6E665C.toInt(),
        lyricActiveHex = 0xFF09090B.toInt(),
        pillBgHex = 0xFFEAE2D3.toInt(),
        pillBorderHex = 0xFFD2C7B4.toInt(),
        pillTextHex = 0xFF2B2620.toInt(),
        btnPrimaryBgHex = 0xFF2B2620.toInt(),
        btnPrimaryTextHex = 0xFFF4EFE6.toInt(),
        btnSecBgHex = 0xFFE6DEC9.toInt(),
        btnSecTextHex = 0xFF2B2620.toInt(),
        rowBgHex = 0xFFEAE3D6.toInt(),
        dotActiveHex = 0xFF2B2620.toInt(),
        checkHex = 0xFF2B2620.toInt(),
        spotifyHex = 0xFF16A34A.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 12,
        photoRadiusDp = 3,
        cardRes = R.drawable.th_louvre_mat_card,
        card2Res = R.drawable.th_louvre_mat_card2,
        pillRes = R.drawable.th_louvre_mat_pill,
        rowRes = R.drawable.th_louvre_mat_row,
        tabActRes = R.drawable.th_louvre_mat_tab_act,
        priBtnRes = R.drawable.th_louvre_mat_pri,
        secBtnRes = R.drawable.th_louvre_mat_sec,
        photoClipRes = R.drawable.th_louvre_mat_clip
    ),
    TE_PAPER(
        id = "te_paper",
        num = "16",
        displayName = "Field Paper Mono",
        badge = "Tech Terang",
        isLight = true,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFFF5F5F4.toInt(),
        card2Hex = 0xFFE7E5E4.toInt(),
        borderHex = 0xFFD1D1CE.toInt(),
        dividerHex = 0xFFDDDDDA.toInt(),
        textHex = 0xFF18181B.toInt(),
        mutedHex = 0xFF57534E.toInt(),
        lyricActiveHex = 0xFFC2410C.toInt(),
        pillBgHex = 0xFFE4E4E7.toInt(),
        pillBorderHex = 0xFFD1D1D6.toInt(),
        pillTextHex = 0xFF18181B.toInt(),
        btnPrimaryBgHex = 0xFFEA580C.toInt(),
        btnPrimaryTextHex = 0xFFFFFFFF.toInt(),
        btnSecBgHex = 0xFFE4E4E7.toInt(),
        btnSecTextHex = 0xFF18181B.toInt(),
        rowBgHex = 0xFFE7E5E4.toInt(),
        dotActiveHex = 0xFFEA580C.toInt(),
        checkHex = 0xFFEA580C.toInt(),
        spotifyHex = 0xFFEA580C.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 16,
        photoRadiusDp = 10,
        cardRes = R.drawable.th_te_paper_card,
        card2Res = R.drawable.th_te_paper_card2,
        pillRes = R.drawable.th_te_paper_pill,
        rowRes = R.drawable.th_te_paper_row,
        tabActRes = R.drawable.th_te_paper_tab_act,
        priBtnRes = R.drawable.th_te_paper_pri,
        secBtnRes = R.drawable.th_te_paper_sec,
        photoClipRes = R.drawable.th_te_paper_clip
    ),
    NORDIC_BENTO(
        id = "nordic_bento",
        num = "17",
        displayName = "Nordic Bento Light",
        badge = "2 Modul Terang",
        isLight = true,
        archetype = ThemeArchetype.BENTO_MODULAR,
        cardHex = 0xFFF8FAFC.toInt(),
        card2Hex = 0xFFEEF3F8.toInt(),
        borderHex = 0xFFD5E0EC.toInt(),
        dividerHex = 0xFFE2E8F0.toInt(),
        textHex = 0xFF0F172A.toInt(),
        mutedHex = 0xFF475569.toInt(),
        lyricActiveHex = 0xFF1D4ED8.toInt(),
        pillBgHex = 0xFFFFFFFF.toInt(),
        pillBorderHex = 0xFFCBD5E1.toInt(),
        pillTextHex = 0xFF1E3A8A.toInt(),
        btnPrimaryBgHex = 0xFF1D4ED8.toInt(),
        btnPrimaryTextHex = 0xFFFFFFFF.toInt(),
        btnSecBgHex = 0xFFDCE5F0.toInt(),
        btnSecTextHex = 0xFF1E293B.toInt(),
        rowBgHex = 0xFFEEF2F6.toInt(),
        dotActiveHex = 0xFF1D4ED8.toInt(),
        checkHex = 0xFF1D4ED8.toInt(),
        spotifyHex = 0xFF2563EB.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 15,
        photoRadiusDp = 11,
        cardRes = R.drawable.th_nordic_bento_card,
        card2Res = R.drawable.th_nordic_bento_card2,
        pillRes = R.drawable.th_nordic_bento_pill,
        rowRes = R.drawable.th_nordic_bento_row,
        tabActRes = R.drawable.th_nordic_bento_tab_act,
        priBtnRes = R.drawable.th_nordic_bento_pri,
        secBtnRes = R.drawable.th_nordic_bento_sec,
        photoClipRes = R.drawable.th_nordic_bento_clip
    ),
    KINFOLK_CREAM(
        id = "kinfolk_cream",
        num = "18",
        displayName = "Kinfolk Cream Print",
        badge = "Majalah Pagi",
        isLight = true,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFFF7F2E8.toInt(),
        card2Hex = 0xFFEDE5D6.toInt(),
        borderHex = 0xFFDDD3C1.toInt(),
        dividerHex = 0xFFDDD3C1.toInt(),
        textHex = 0xFF231F1C.toInt(),
        mutedHex = 0xFF6E655A.toInt(),
        lyricActiveHex = 0xFF09090B.toInt(),
        pillBgHex = 0xFFEAE1D0.toInt(),
        pillBorderHex = 0xFFD5C9B4.toInt(),
        pillTextHex = 0xFF231F1C.toInt(),
        btnPrimaryBgHex = 0xFF231F1C.toInt(),
        btnPrimaryTextHex = 0xFFF7F2E8.toInt(),
        btnSecBgHex = 0xFFE9E0CF.toInt(),
        btnSecTextHex = 0xFF231F1C.toInt(),
        rowBgHex = 0xFFEDE5D6.toInt(),
        dotActiveHex = 0xFF231F1C.toInt(),
        checkHex = 0xFF231F1C.toInt(),
        spotifyHex = 0xFF16A34A.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 14,
        photoRadiusDp = 6,
        cardRes = R.drawable.th_kinfolk_cream_card,
        card2Res = R.drawable.th_kinfolk_cream_card2,
        pillRes = R.drawable.th_kinfolk_cream_pill,
        rowRes = R.drawable.th_kinfolk_cream_row,
        tabActRes = R.drawable.th_kinfolk_cream_tab_act,
        priBtnRes = R.drawable.th_kinfolk_cream_pri,
        secBtnRes = R.drawable.th_kinfolk_cream_sec,
        photoClipRes = R.drawable.th_kinfolk_cream_clip
    ),
    RAMS_SNOW(
        id = "rams_snow",
        num = "19",
        displayName = "Braun Snow Hi-Fi",
        badge = "Audio Putih",
        isLight = true,
        archetype = ThemeArchetype.MASTHEAD,
        cardHex = 0xFFFAFAFB.toInt(),
        card2Hex = 0xFFDFE2E7.toInt(),
        borderHex = 0xFFCFD4DC.toInt(),
        dividerHex = 0xFFDCDFE5.toInt(),
        textHex = 0xFF18181B.toInt(),
        mutedHex = 0xFF52525B.toInt(),
        lyricActiveHex = 0xFFC2410C.toInt(),
        pillBgHex = 0xFFFFFFFF.toInt(),
        pillBorderHex = 0xFFD1D5DB.toInt(),
        pillTextHex = 0xFF18181B.toInt(),
        btnPrimaryBgHex = 0xFF18181B.toInt(),
        btnPrimaryTextHex = 0xFFFFFFFF.toInt(),
        btnSecBgHex = 0xFFDFE2E7.toInt(),
        btnSecTextHex = 0xFF18181B.toInt(),
        rowBgHex = 0xFFE6E8EC.toInt(),
        dotActiveHex = 0xFFEA580C.toInt(),
        checkHex = 0xFFEA580C.toInt(),
        spotifyHex = 0xFFEA580C.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 16,
        photoRadiusDp = 8,
        cardRes = R.drawable.th_rams_snow_card,
        card2Res = R.drawable.th_rams_snow_card2,
        pillRes = R.drawable.th_rams_snow_pill,
        rowRes = R.drawable.th_rams_snow_row,
        tabActRes = R.drawable.th_rams_snow_tab_act,
        priBtnRes = R.drawable.th_rams_snow_pri,
        secBtnRes = R.drawable.th_rams_snow_sec,
        photoClipRes = R.drawable.th_rams_snow_clip
    ),
    KYOTO_WASHI(
        id = "kyoto_washi",
        num = "20",
        displayName = "Kyoto Washi Matcha",
        badge = "Zen Terang",
        isLight = true,
        archetype = ThemeArchetype.EDITORIAL,
        cardHex = 0xFFF4F2EA.toInt(),
        card2Hex = 0xFFEAE8DE.toInt(),
        borderHex = 0xFFDAD6C8.toInt(),
        dividerHex = 0xFFE3E1D6.toInt(),
        textHex = 0xFF23241F.toInt(),
        mutedHex = 0xFF63665A.toInt(),
        lyricActiveHex = 0xFF2F5E3D.toInt(),
        pillBgHex = 0xFFE6E8DF.toInt(),
        pillBorderHex = 0xFFCFD4C5.toInt(),
        pillTextHex = 0xFF2F5E3D.toInt(),
        btnPrimaryBgHex = 0xFF2F5E3D.toInt(),
        btnPrimaryTextHex = 0xFFF4F2EA.toInt(),
        btnSecBgHex = 0xFFE5E3D8.toInt(),
        btnSecTextHex = 0xFF23241F.toInt(),
        rowBgHex = 0xFFEAE8DE.toInt(),
        dotActiveHex = 0xFF2F5E3D.toInt(),
        checkHex = 0xFF2F5E3D.toInt(),
        spotifyHex = 0xFF3F7A52.toInt(),
        tabActiveTextHex = 0xFFFFFFFF.toInt(),
        cardRadiusDp = 24,
        photoRadiusDp = 16,
        cardRes = R.drawable.th_kyoto_washi_card,
        card2Res = R.drawable.th_kyoto_washi_card2,
        pillRes = R.drawable.th_kyoto_washi_pill,
        rowRes = R.drawable.th_kyoto_washi_row,
        tabActRes = R.drawable.th_kyoto_washi_tab_act,
        priBtnRes = R.drawable.th_kyoto_washi_pri,
        secBtnRes = R.drawable.th_kyoto_washi_sec,
        photoClipRes = R.drawable.th_kyoto_washi_clip
    );

    companion object {
        fun fromId(id: String?): EditorialPalette {
            return when (id) {
                "navy" -> POLAROID
                "forest" -> ZEN
                "slate" -> NOTHING
                "espresso" -> GALLERY
                else -> entries.firstOrNull { it.id == id } ?: LEICA
            }
        }
    }
}

enum class DynamicColorMode(val id: String, val label: String) {
    OFF("off", "Mati"),
    PHOTO("photo", "Dari Foto"),
    SPOTIFY("spotify", "Cover Spotify");

    companion object {
        fun fromId(id: String?): DynamicColorMode = entries.firstOrNull { it.id == id } ?: OFF
    }
}

data class WidgetConfig(
    val quote: String = "Lari sebentar, pulang waras",
    val quoteAlign: QuoteAlign = QuoteAlign.CENTER,
    val palette: EditorialPalette = EditorialPalette.LEICA,
    val zoom: Float = 1.0f,
    val panX: Float = 0.5f,
    val panY: Float = 0.48f,
    val dimPercent: Int = 4,
    val hasCustomPhoto: Boolean = false,
    val photoFiles: List<String> = emptyList(),
    val activePhotoIndex: Int = 0,
    val autoSlideOnTrack: Boolean = false,
    val lyricsEnabled: Boolean = true,
    val drawerOpen: Boolean = false,
    val drawerTab: DrawerTab = DrawerTab.TASKS,
    val dynamicColorMode: DynamicColorMode = DynamicColorMode.OFF,
    val autoSwitchEnabled: Boolean = false,
    val dayPaletteId: String = EditorialPalette.LEICA_SILVER.id,
    val nightPaletteId: String = EditorialPalette.LEICA.id,
    val dayPhotoIndex: Int = 0,
    val nightPhotoIndex: Int = 0,
    val dayStartHour: Int = 6,
    val nightStartHour: Int = 18
) {
    fun isDaytime(hourOfDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): Boolean {
        return hourOfDay in dayStartHour until nightStartHour
    }

    fun effectivePalette(hourOfDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): EditorialPalette {
        if (!autoSwitchEnabled) return palette
        return if (isDaytime(hourOfDay)) {
            EditorialPalette.fromId(dayPaletteId)
        } else {
            EditorialPalette.fromId(nightPaletteId)
        }
    }

    fun effectivePhotoIndex(
        totalPhotos: Int,
        hourOfDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    ): Int {
        if (totalPhotos <= 0) return 0
        if (!autoSwitchEnabled || totalPhotos == 1) return activePhotoIndex.coerceIn(0, totalPhotos - 1)
        val chosen = if (isDaytime(hourOfDay)) dayPhotoIndex else nightPhotoIndex
        return chosen.coerceIn(0, totalPhotos - 1)
    }

    fun resolvedForNow(
        totalPhotos: Int = photoFiles.size,
        hourOfDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    ): WidgetConfig {
        if (!autoSwitchEnabled) return this
        return copy(
            palette = effectivePalette(hourOfDay),
            activePhotoIndex = effectivePhotoIndex(totalPhotos, hourOfDay)
        )
    }
}

data class MediaPlaybackState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val packageName: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val positionElapsedRealtimeMs: Long = 0L,
    val playbackSpeed: Float = 1.0f
) {
    fun currentPositionMs(): Long {
        if (!isActive) return 0L
        if (!isPlaying || positionElapsedRealtimeMs <= 0L) return positionMs.coerceAtLeast(0L)
        val delta = (SystemClock.elapsedRealtime() - positionElapsedRealtimeMs).coerceAtLeast(0L)
        val speed = if (playbackSpeed > 0f) playbackSpeed else 1.0f
        val est = positionMs + (delta * speed).toLong()
        return if (durationMs > 0L) est.coerceIn(0L, durationMs) else est.coerceAtLeast(0L)
    }

    fun progressPercent(): Int {
        if (!isActive || durationMs <= 0L) return 0
        return ((currentPositionMs() * 100L) / durationMs).toInt().coerceIn(0, 100)
    }

    fun hasMeaningfulChangeFrom(other: MediaPlaybackState): Boolean {
        if (isActive != other.isActive ||
            isPlaying != other.isPlaying ||
            title != other.title ||
            artist != other.artist ||
            album != other.album ||
            packageName != other.packageName ||
            durationMs != other.durationMs
        ) {
            return true
        }
        // Detect seek / scrub / track-restart position jumps (> 2.2s drift from previous estimate)
        val drift = kotlin.math.abs(currentPositionMs() - other.currentPositionMs())
        return drift > 2200L
    }
}

class WidgetPreferences(private val context: Context) {

    private object Keys {
        val QUOTE = stringPreferencesKey("quote")
        val QUOTE_ALIGN = stringPreferencesKey("quote_align")
        val PALETTE = stringPreferencesKey("editorial_palette")
        val ZOOM = floatPreferencesKey("zoom")
        val PAN_X = floatPreferencesKey("pan_x")
        val PAN_Y = floatPreferencesKey("pan_y")
        val DIM_PERCENT = intPreferencesKey("dim_percent_v3")
        val HAS_CUSTOM_PHOTO = booleanPreferencesKey("has_custom_photo")
        val PHOTO_FILES = stringPreferencesKey("photo_files_csv")
        val ACTIVE_PHOTO_INDEX = intPreferencesKey("active_photo_index")
        val AUTO_SLIDE_ON_TRACK = booleanPreferencesKey("auto_slide_on_track")
        val LYRICS_ENABLED = booleanPreferencesKey("lyrics_enabled")
        val DRAWER_OPEN = booleanPreferencesKey("drawer_open")
        val DRAWER_TAB = stringPreferencesKey("drawer_tab")
        val DYNAMIC_COLOR_MODE = stringPreferencesKey("dynamic_color_mode")
        val AUTO_SWITCH_ENABLED = booleanPreferencesKey("auto_switch_enabled")
        val DAY_PALETTE_ID = stringPreferencesKey("day_palette_id")
        val NIGHT_PALETTE_ID = stringPreferencesKey("night_palette_id")
        val DAY_PHOTO_INDEX = intPreferencesKey("day_photo_index")
        val NIGHT_PHOTO_INDEX = intPreferencesKey("night_photo_index")
        val DAY_START_HOUR = intPreferencesKey("day_start_hour")
        val NIGHT_START_HOUR = intPreferencesKey("night_start_hour")

        val MEDIA_ACTIVE = booleanPreferencesKey("media_active")
        val MEDIA_PLAYING = booleanPreferencesKey("media_playing")
        val MEDIA_TITLE = stringPreferencesKey("media_title")
        val MEDIA_ARTIST = stringPreferencesKey("media_artist")
        val MEDIA_ALBUM = stringPreferencesKey("media_album")
        val MEDIA_PACKAGE = stringPreferencesKey("media_package")
        val MEDIA_DURATION_MS = longPreferencesKey("media_duration_ms")
        val MEDIA_POSITION_MS = longPreferencesKey("media_position_ms")
        val MEDIA_POS_ELAPSED_MS = longPreferencesKey("media_pos_elapsed_ms")
    }

    private fun widgetConfigKey(widgetId: Int) = stringPreferencesKey("widget_cfg_$widgetId")

    private fun readGlobalConfig(prefs: Preferences): WidgetConfig {
        val files = prefs[Keys.PHOTO_FILES]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val hasPhoto = files.isNotEmpty() || (prefs[Keys.HAS_CUSTOM_PHOTO] ?: false)
        val rawIdx = prefs[Keys.ACTIVE_PHOTO_INDEX] ?: 0
        val safeIdx = if (files.isEmpty()) 0 else rawIdx.coerceIn(0, files.lastIndex)

        return WidgetConfig(
            quote = prefs[Keys.QUOTE] ?: "Lari sebentar, pulang waras",
            quoteAlign = QuoteAlign.fromId(prefs[Keys.QUOTE_ALIGN]),
            palette = EditorialPalette.fromId(prefs[Keys.PALETTE]),
            zoom = prefs[Keys.ZOOM] ?: 1.0f,
            panX = prefs[Keys.PAN_X] ?: 0.5f,
            panY = prefs[Keys.PAN_Y] ?: 0.48f,
            dimPercent = prefs[Keys.DIM_PERCENT] ?: 4,
            hasCustomPhoto = hasPhoto,
            photoFiles = files,
            activePhotoIndex = safeIdx,
            autoSlideOnTrack = prefs[Keys.AUTO_SLIDE_ON_TRACK] ?: false,
            lyricsEnabled = prefs[Keys.LYRICS_ENABLED] ?: true,
            drawerOpen = prefs[Keys.DRAWER_OPEN] ?: false,
            drawerTab = DrawerTab.fromId(prefs[Keys.DRAWER_TAB]),
            dynamicColorMode = DynamicColorMode.fromId(prefs[Keys.DYNAMIC_COLOR_MODE]),
            autoSwitchEnabled = prefs[Keys.AUTO_SWITCH_ENABLED] ?: false,
            dayPaletteId = prefs[Keys.DAY_PALETTE_ID] ?: EditorialPalette.LEICA_SILVER.id,
            nightPaletteId = prefs[Keys.NIGHT_PALETTE_ID] ?: EditorialPalette.LEICA.id,
            dayPhotoIndex = prefs[Keys.DAY_PHOTO_INDEX] ?: 0,
            nightPhotoIndex = prefs[Keys.NIGHT_PHOTO_INDEX] ?: 0,
            dayStartHour = prefs[Keys.DAY_START_HOUR] ?: 6,
            nightStartHour = prefs[Keys.NIGHT_START_HOUR] ?: 18
        )
    }

    private fun encodeConfigJson(config: WidgetConfig): String {
        val cleanFiles = config.photoFiles.map { it.trim() }.filter { it.isNotEmpty() }
        val safeIdx = if (cleanFiles.isEmpty()) 0 else config.activePhotoIndex.coerceIn(0, cleanFiles.lastIndex)
        val filesArr = JSONArray()
        for (f in cleanFiles) filesArr.put(f)
        return JSONObject().apply {
            put("quote", config.quote.take(72))
            put("quoteAlign", config.quoteAlign.id)
            put("palette", config.palette.id)
            put("zoom", config.zoom.coerceIn(1.0f, 2.0f).toDouble())
            put("panX", config.panX.coerceIn(0f, 1f).toDouble())
            put("panY", config.panY.coerceIn(0f, 1f).toDouble())
            put("dimPercent", config.dimPercent.coerceIn(0, 65))
            put("photoFiles", filesArr)
            put("hasCustomPhoto", cleanFiles.isNotEmpty() || config.hasCustomPhoto)
            put("activePhotoIndex", safeIdx)
            put("autoSlideOnTrack", config.autoSlideOnTrack)
            put("lyricsEnabled", config.lyricsEnabled)
            put("drawerOpen", config.drawerOpen)
            put("drawerTab", config.drawerTab.id)
            put("dynamicColorMode", config.dynamicColorMode.id)
            put("autoSwitchEnabled", config.autoSwitchEnabled)
            put("dayPaletteId", config.dayPaletteId)
            put("nightPaletteId", config.nightPaletteId)
            put("dayPhotoIndex", config.dayPhotoIndex)
            put("nightPhotoIndex", config.nightPhotoIndex)
            put("dayStartHour", config.dayStartHour)
            put("nightStartHour", config.nightStartHour)
        }.toString()
    }

    private fun decodeConfigJson(raw: String?, fallback: WidgetConfig): WidgetConfig {
        if (raw.isNullOrBlank()) return fallback
        return try {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("photoFiles")
            val files = if (arr != null) {
                val list = ArrayList<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "").trim()
                    if (s.isNotEmpty()) list.add(s)
                }
                list
            } else {
                fallback.photoFiles
            }
            val safeIdx = if (files.isEmpty()) 0 else obj.optInt("activePhotoIndex", 0).coerceIn(0, files.lastIndex)
            WidgetConfig(
                quote = obj.optString("quote", fallback.quote),
                quoteAlign = QuoteAlign.fromId(obj.optString("quoteAlign", fallback.quoteAlign.id)),
                palette = EditorialPalette.fromId(obj.optString("palette", fallback.palette.id)),
                zoom = obj.optDouble("zoom", fallback.zoom.toDouble()).toFloat().coerceIn(1.0f, 2.0f),
                panX = obj.optDouble("panX", fallback.panX.toDouble()).toFloat().coerceIn(0f, 1f),
                panY = obj.optDouble("panY", fallback.panY.toDouble()).toFloat().coerceIn(0f, 1f),
                dimPercent = obj.optInt("dimPercent", fallback.dimPercent).coerceIn(0, 65),
                hasCustomPhoto = files.isNotEmpty() || obj.optBoolean("hasCustomPhoto", fallback.hasCustomPhoto),
                photoFiles = files,
                activePhotoIndex = safeIdx,
                autoSlideOnTrack = obj.optBoolean("autoSlideOnTrack", fallback.autoSlideOnTrack),
                lyricsEnabled = obj.optBoolean("lyricsEnabled", fallback.lyricsEnabled),
                drawerOpen = obj.optBoolean("drawerOpen", fallback.drawerOpen),
                drawerTab = DrawerTab.fromId(obj.optString("drawerTab", fallback.drawerTab.id)),
                dynamicColorMode = DynamicColorMode.fromId(obj.optString("dynamicColorMode", fallback.dynamicColorMode.id)),
                autoSwitchEnabled = obj.optBoolean("autoSwitchEnabled", fallback.autoSwitchEnabled),
                dayPaletteId = obj.optString("dayPaletteId", fallback.dayPaletteId),
                nightPaletteId = obj.optString("nightPaletteId", fallback.nightPaletteId),
                dayPhotoIndex = obj.optInt("dayPhotoIndex", fallback.dayPhotoIndex),
                nightPhotoIndex = obj.optInt("nightPhotoIndex", fallback.nightPhotoIndex),
                dayStartHour = obj.optInt("dayStartHour", fallback.dayStartHour).coerceIn(4, 11),
                nightStartHour = obj.optInt("nightStartHour", fallback.nightStartHour).coerceIn(15, 22)
            )
        } catch (_: Exception) {
            fallback
        }
    }

    val configFlow: Flow<WidgetConfig> = context.dataStore.data.map { prefs ->
        readGlobalConfig(prefs)
    }

    fun configFlowForWidget(widgetId: Int?): Flow<WidgetConfig> = context.dataStore.data.map { prefs ->
        val fallback = readGlobalConfig(prefs)
        if (widgetId == null || widgetId <= 0) {
            fallback
        } else {
            decodeConfigJson(prefs[widgetConfigKey(widgetId)], fallback)
        }
    }

    fun allWidgetConfigsFlow(widgetIds: List<Int>): Flow<Map<Int, WidgetConfig>> = context.dataStore.data.map { prefs ->
        val fallback = readGlobalConfig(prefs)
        widgetIds.associateWith { id ->
            decodeConfigJson(prefs[widgetConfigKey(id)], fallback)
        }
    }

    val mediaFlow: Flow<MediaPlaybackState> = context.dataStore.data.map { prefs ->
        MediaPlaybackState(
            isActive = prefs[Keys.MEDIA_ACTIVE] ?: false,
            isPlaying = prefs[Keys.MEDIA_PLAYING] ?: false,
            title = prefs[Keys.MEDIA_TITLE] ?: "",
            artist = prefs[Keys.MEDIA_ARTIST] ?: "",
            album = prefs[Keys.MEDIA_ALBUM] ?: "",
            packageName = prefs[Keys.MEDIA_PACKAGE] ?: "",
            durationMs = prefs[Keys.MEDIA_DURATION_MS] ?: 0L,
            positionMs = prefs[Keys.MEDIA_POSITION_MS] ?: 0L,
            positionElapsedRealtimeMs = prefs[Keys.MEDIA_POS_ELAPSED_MS] ?: 0L
        )
    }

    suspend fun getConfig(): WidgetConfig = configFlow.first()

    suspend fun getConfigForWidget(widgetId: Int?): WidgetConfig = configFlowForWidget(widgetId).first()

    suspend fun getMediaState(): MediaPlaybackState = mediaFlow.first()

    suspend fun saveConfig(config: WidgetConfig) {
        saveConfigForWidget(null, config)
    }

    suspend fun saveConfigForWidget(widgetId: Int?, config: WidgetConfig) {
        context.dataStore.edit { prefs ->
            if (widgetId != null && widgetId > 0) {
                prefs[widgetConfigKey(widgetId)] = encodeConfigJson(config)
            } else {
                val cleanFiles = config.photoFiles.map { it.trim() }.filter { it.isNotEmpty() }
                val safeIdx = if (cleanFiles.isEmpty()) 0 else config.activePhotoIndex.coerceIn(0, cleanFiles.lastIndex)
                prefs[Keys.QUOTE] = config.quote.take(72)
                prefs[Keys.QUOTE_ALIGN] = config.quoteAlign.id
                prefs[Keys.PALETTE] = config.palette.id
                prefs[Keys.ZOOM] = config.zoom.coerceIn(1.0f, 2.0f)
                prefs[Keys.PAN_X] = config.panX.coerceIn(0f, 1f)
                prefs[Keys.PAN_Y] = config.panY.coerceIn(0f, 1f)
                prefs[Keys.DIM_PERCENT] = config.dimPercent.coerceIn(0, 65)
                prefs[Keys.PHOTO_FILES] = cleanFiles.joinToString("|")
                prefs[Keys.HAS_CUSTOM_PHOTO] = cleanFiles.isNotEmpty() || config.hasCustomPhoto
                prefs[Keys.ACTIVE_PHOTO_INDEX] = safeIdx
                prefs[Keys.AUTO_SLIDE_ON_TRACK] = config.autoSlideOnTrack
                prefs[Keys.LYRICS_ENABLED] = config.lyricsEnabled
                prefs[Keys.DRAWER_OPEN] = config.drawerOpen
                prefs[Keys.DRAWER_TAB] = config.drawerTab.id
                prefs[Keys.DYNAMIC_COLOR_MODE] = config.dynamicColorMode.id
                prefs[Keys.AUTO_SWITCH_ENABLED] = config.autoSwitchEnabled
                prefs[Keys.DAY_PALETTE_ID] = config.dayPaletteId
                prefs[Keys.NIGHT_PALETTE_ID] = config.nightPaletteId
                prefs[Keys.DAY_PHOTO_INDEX] = config.dayPhotoIndex
                prefs[Keys.NIGHT_PHOTO_INDEX] = config.nightPhotoIndex
                prefs[Keys.DAY_START_HOUR] = config.dayStartHour
                prefs[Keys.NIGHT_START_HOUR] = config.nightStartHour
            }
        }
        com.momentbox.app.widget.ThemeAutoSwitchScheduler.scheduleNextBlocking(context)
    }

    suspend fun stepPhoto(delta: Int) {
        stepPhotoForWidget(null, delta)
    }

    suspend fun stepPhotoForWidget(widgetId: Int?, delta: Int) {
        context.dataStore.edit { prefs ->
            val fallback = readGlobalConfig(prefs)
            if (widgetId != null && widgetId > 0) {
                val current = decodeConfigJson(prefs[widgetConfigKey(widgetId)], fallback)
                if (current.photoFiles.size >= 2) {
                    val cur = current.activePhotoIndex.coerceIn(0, current.photoFiles.lastIndex)
                    val next = ((cur + delta) % current.photoFiles.size + current.photoFiles.size) % current.photoFiles.size
                    prefs[widgetConfigKey(widgetId)] = encodeConfigJson(current.copy(activePhotoIndex = next))
                }
            } else {
                val files = fallback.photoFiles
                if (files.size >= 2) {
                    val cur = fallback.activePhotoIndex.coerceIn(0, files.lastIndex)
                    val next = ((cur + delta) % files.size + files.size) % files.size
                    prefs[Keys.ACTIVE_PHOTO_INDEX] = next
                }
            }
        }
    }

    suspend fun toggleDrawer(): Boolean = toggleDrawerForWidget(null)

    suspend fun toggleDrawerForWidget(widgetId: Int?): Boolean {
        var nowOpen = false
        context.dataStore.edit { prefs ->
            val fallback = readGlobalConfig(prefs)
            if (widgetId != null && widgetId > 0) {
                val current = decodeConfigJson(prefs[widgetConfigKey(widgetId)], fallback)
                nowOpen = !current.drawerOpen
                prefs[widgetConfigKey(widgetId)] = encodeConfigJson(current.copy(drawerOpen = nowOpen))
            } else {
                nowOpen = !(prefs[Keys.DRAWER_OPEN] ?: false)
                prefs[Keys.DRAWER_OPEN] = nowOpen
            }
        }
        return nowOpen
    }

    suspend fun setDrawerTab(tab: DrawerTab) = setDrawerTabForWidget(null, tab)

    suspend fun setDrawerTabForWidget(widgetId: Int?, tab: DrawerTab) {
        context.dataStore.edit { prefs ->
            val fallback = readGlobalConfig(prefs)
            if (widgetId != null && widgetId > 0) {
                val current = decodeConfigJson(prefs[widgetConfigKey(widgetId)], fallback)
                prefs[widgetConfigKey(widgetId)] = encodeConfigJson(current.copy(drawerOpen = true, drawerTab = tab))
            } else {
                prefs[Keys.DRAWER_OPEN] = true
                prefs[Keys.DRAWER_TAB] = tab.id
            }
        }
    }

    suspend fun removeWidgetConfig(widgetId: Int) {
        if (widgetId <= 0) return
        context.dataStore.edit { prefs ->
            prefs.remove(widgetConfigKey(widgetId))
        }
        com.momentbox.app.widget.ThemeAutoSwitchScheduler.scheduleNextBlocking(context)
    }

    suspend fun exportBackupJson(): JSONObject {
        val prefs = context.dataStore.data.first()
        val global = readGlobalConfig(prefs)
        val widgetsObj = JSONObject()
        for ((key, value) in prefs.asMap()) {
            if (key.name.startsWith("widget_cfg_") && value is String) {
                widgetsObj.put(key.name.removePrefix("widget_cfg_"), value)
            }
        }
        return JSONObject().apply {
            put("globalConfig", JSONObject(encodeConfigJson(global)))
            put("widgetConfigs", widgetsObj)
        }
    }

    suspend fun importBackupJson(root: JSONObject) {
        val fallback = getConfig()
        val globalObj = root.optJSONObject("globalConfig")
        if (globalObj != null) {
            val restoredGlobal = decodeConfigJson(globalObj.toString(), fallback)
            saveConfigForWidget(null, restoredGlobal)
        }
        val widgetsObj = root.optJSONObject("widgetConfigs")
        if (widgetsObj != null) {
            context.dataStore.edit { prefs ->
                val keys = widgetsObj.keys()
                while (keys.hasNext()) {
                    val idStr = keys.next()
                    val id = idStr.toIntOrNull() ?: continue
                    val raw = widgetsObj.optString(idStr, "")
                    if (raw.isNotBlank()) {
                        prefs[widgetConfigKey(id)] = raw
                    }
                }
            }
        }
        com.momentbox.app.widget.ThemeAutoSwitchScheduler.scheduleNextBlocking(context)
    }

    suspend fun saveMediaState(state: MediaPlaybackState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEDIA_ACTIVE] = state.isActive
            prefs[Keys.MEDIA_PLAYING] = state.isPlaying
            prefs[Keys.MEDIA_TITLE] = state.title
            prefs[Keys.MEDIA_ARTIST] = state.artist
            prefs[Keys.MEDIA_ALBUM] = state.album
            prefs[Keys.MEDIA_PACKAGE] = state.packageName
            prefs[Keys.MEDIA_DURATION_MS] = state.durationMs
            prefs[Keys.MEDIA_POSITION_MS] = state.positionMs
            prefs[Keys.MEDIA_POS_ELAPSED_MS] = state.positionElapsedRealtimeMs
        }
    }
}
