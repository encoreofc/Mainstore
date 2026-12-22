package com.mainstore.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Mainstore's own icons, drawn as SVG path data on a 24 x 24 grid. */
object Glyph {
    // Solid: tab bar.
    val today = solid("today", "M6 3h12a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3z M7.5 6.5a1 1 0 0 0 0 2h5a1 1 0 0 0 0-2z M7.5 11a1.5 1.5 0 0 0-1.5 1.5v4A1.5 1.5 0 0 0 7.5 18h9a1.5 1.5 0 0 0 1.500-1.500v-4a1.500 1.500 0 0 0-1.500-1.500z")
    val games = solid("games", "M7.500 5.500h9a5.500 5.500 0 0 1 5.400 6.500l-.8 4.400a2.900 2.900 0 0 1-5 1.500L14.200 16H9.800l-1.900 1.900a2.900 2.900 0 0 1-5-1.500L2.100 12a5.500 5.500 0 0 1 5.400-6.500z M7.250 8.500v1.750H5.500v1.500h1.750v1.750h1.500v-1.750h1.750v-1.500H8.750V8.500z M15.500 8.400a1.200 1.200 0 1 0 0 2.400a1.200 1.200 0 0 0 0-2.400z M17.800 11.200a1.200 1.200 0 1 0 0 2.400a1.200 1.200 0 0 0 0-2.400z")
    val apps = solid("apps", "M5 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M15 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M5 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z M17 13a4 4 0 1 1 0 8a4 4 0 0 1 0-8z")
    // Line: everything else.
    val search = line("search", "M10.500 4a6.500 6.500 0 1 1 0 13a6.500 6.500 0 0 1 0-13z M15.400 15.400L20 20", 2.3f)
    val person = line("person", "M12 4a4 4 0 1 1 0 8a4 4 0 0 1 0-8z M4.500 20c.9-3.600 3.900-5.500 7.500-5.500s6.600 1.900 7.500 5.500")
    val back = line("back", "M14.500 5.500L8 12l6.500 6.500", 2.4f)
    val next = line("next", "M9.500 6l6 6-6 6")
    val shield = line("shield", "M12 3l7.500 2.800v5.700c0 4.600-3.100 8-7.500 9.500-4.400-1.500-7.500-4.900-7.500-9.500V5.800z M8.700 11.800l2.300 2.300 4.300-4.500")
    val offline = line("offline", "M7.500 18.500H17a4 4 0 0 0 1-7.900A6 6 0 0 0 9.500 6.200 M6.700 9.300A4.700 4.700 0 0 0 7.500 18.500 M4 4l16 16")
    val box = line("box", "M12 3l8 4.400v9.200L12 21l-8-4.400V7.400z M4.300 7.600L12 12l7.700-4.400 M12 12v8.600 M8 5.200l8 4.500", 1.7f)
    val spark = line("spark", "M11 4c.8 4.300 2.700 6.200 7 7-4.300.8-6.200 2.700-7 7-.8-4.300-2.700-6.200-7-7 4.300-.8 6.200-2.700 7-7z M18.500 3.500v4 M16.500 5.500h4", 1.7f)
    val signOut = line("signOut", "M10 4H7a3 3 0 0 0-3 3v10a3 3 0 0 0 3 3h3 M15.500 8l4 4-4 4 M19 12H9.500")
    val trash = line("trash", "M4.500 7h15 M9.500 7V4.500h5V7 M6.500 7l.9 11.200a2 2 0 0 0 2 1.800h5.200a2 2 0 0 0 2-1.800L17.500 7 M10 11v5 M14 11v5")

    val camera = line("camera", "M4 8h3l2-2.5h6L17 8h3v11H4z M12 10a3.5 3.5 0 1 1 0 7a3.5 3.5 0 0 1 0-7z")
    val mic = line("mic", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z M5.5 11a6.5 6.5 0 0 0 13 0 M12 17.5V21")
    val pin = line("pin", "M12 21s-6.5-5.6-6.5-11a6.5 6.5 0 0 1 13 0c0 5.4-6.5 11-6.5 11z M12 7.5a2.5 2.5 0 1 1 0 5a2.5 2.5 0 0 1 0-5z")
    val folder = line("folder", "M3.5 6.5h6l2 2.5h9v10h-17z")
    val phone = line("phone", "M6 3.5h3l1.5 4.5-2 1.5a12 12 0 0 0 6 6l1.5-2 4.5 1.5v3a2 2 0 0 1-2 2C10.5 20 4 13.500 4 5.5a2 2 0 0 1 2-2z")
    val message = line("message", "M4 5h16v11H9l-5 4z")
    val bell = line("bell", "M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15z M10 21h4")
    val globe = line("globe", "M12 3a9 9 0 1 1 0 18a9 9 0 0 1 0-18z M3 12h18 M12 3c2.5 2.5 3.5 5.5 3.5 9s-1 6.5-3.5 9c-2.5-2.5-3.5-5.5-3.5-9s1-6.5 3.5-9z")
    val bluetooth = line("bluetooth", "M7 7.5l10 9-5 4.5V3l5 4.5-10 9")
    val calendar = line("calendar", "M4 5.5h16V20H4z M4 10h16 M8 3v4 M16 3v4")
    val pulse = line("pulse", "M3 12h4l2.5-6 5 12 2.5-6h4")
    val download = line("download", "M12 4v11 M7.5 10.5L12 15l4.5-4.5 M5 20h14")
    val layers = line("layers", "M12 4l9 5-9 5-9-5z M3 14l9 5 9-5")
    val key = line("key", "M8 10a4 4 0 1 1 0 8a4 4 0 0 1 0-8z M11 11l8.5-8 M16.5 6l3 3")

    private fun solid(name: String, data: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(data), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black)).build()

    private fun line(name: String, data: String, width: Float = 2f) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(data), stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
}
