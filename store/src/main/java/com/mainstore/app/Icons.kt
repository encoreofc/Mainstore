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

    private fun solid(name: String, data: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(data), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black)).build()

    private fun line(name: String, data: String, width: Float = 2f) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(data), stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
}
