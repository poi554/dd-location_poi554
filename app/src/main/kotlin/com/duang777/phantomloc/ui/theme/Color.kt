package com.duang777.phantomloc.ui.theme

import androidx.compose.ui.graphics.Color

/** Ink / Paper / Volt。只有这三种角色色，其余都是它们的明度变化。 */
val InkLight = Color(0xFF111318)
val InkDark = Color(0xFFF2F3EE)

val PaperLight = Color(0xFFFFFFFF)
val PaperDark = Color(0xFF15171C)

/** 荧光黄绿，只表示「正在模拟」。必须配 Ink 字，白字在它上面看不清。 */
val Volt = Color(0xFFD7FF3F)

/** 只用于停止。 */
val StopLight = Color(0xFFFF5A36)
val StopDark = Color(0xFFFF6A4A)

/** 不随主题变化的深色 Ink，放在 Volt 和 Stop 上面当文字和图标。 */
val OnAccent = Color(0xFF111318)
