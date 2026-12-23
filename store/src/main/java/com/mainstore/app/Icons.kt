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
    val today = ImageVector.Builder("today", 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes("M5 6h11a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-11a2 2 0 0 1-2-2v-11a2 2 0 0 1 2-2z"), fill = SolidColor(Color.Black))
        .addPath(addPathNodes("M8 3.5h10.5a2 2 0 0 1 2 2v10.5"), stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round)
        .build()
    val games = glass("games", "M10 3h8a3 3 0 0 1 3 3v3a3 3 0 0 1-3 3h-8a3 3 0 0 1-3-3v-3a3 3 0 0 1 3-3z", "M7 9h8a5 5 0 0 1 4.9 6l-.6 3a2.5 2.5 0 0 1-4.3 1.2L13.5 17.5h-5L7 19.2A2.5 2.5 0 0 1 2.7 18l-.6-3A5 5 0 0 1 7 9z M6.5 12v1.2H5.3v1.6h1.2V16h1.6v-1.2h1.2v-1.6H8.1V12z M15.5 12.3a1.4 1.4 0 1 0 0 2.8a1.4 1.4 0 0 0 0-2.8z")
    val apps = solid("apps", "M5 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2zM15 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2zM5 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2zM15 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z")
    // Line: everything else.
    val search = line("search", "M10.5 4a6.5 6.5 0 1 1 0 13a6.5 6.5 0 0 1 0-13z M15.4 15.4L20.5 20.5", 2.6f)
    val person = line("person", "M12 4a4 4 0 1 1 0 8a4 4 0 0 1 0-8z M4.500 20c.9-3.600 3.900-5.500 7.500-5.500s6.600 1.900 7.500 5.500")
    val back = line("back", "M14.500 5.500L8 12l6.500 6.500", 2.4f, mirror = true)
    val next = line("next", "M9.500 6l6 6-6 6", mirror = true)
    val shield = line("shield", "M12 3l7.500 2.800v5.700c0 4.600-3.100 8-7.500 9.500-4.400-1.500-7.500-4.900-7.500-9.500V5.800z M8.700 11.800l2.300 2.300 4.300-4.400", 1.7f)
    val offline = line("offline", "M7.500 18.500H17a4 4 0 0 0 1-7.900A6 6 0 0 0 9.500 6.200 M6.700 9.300A4.700 4.700 0 0 0 7.500 18.500 M4 4l16 16")
    val box = line("box", "M12 3l8 4.400v9.200L12 21l-8-4.400V7.400z M4.300 7.600L12 12l7.700-4.400 M12 12v8.600 M8 5.200l8 4.500", 1.7f)
    val spark = line("spark", "M11 4c.8 4.300 2.700 6.200 7 7-4.300.8-6.200 2.700-7 7-.8-4.300-2.700-6.200-7-7 4.300-.8 6.200-2.700 7-7z M18.500 3.500v4 M16.500 5.500h4", 1.7f)
    val signOut = line("signOut", "M10 4H7a3 3 0 0 0-3 3v10a3 3 0 0 0 3 3h3 M15.500 8l4 4-4 4 M19 12H9.500")
    val trash = line("trash", "M4.500 7h15 M9.500 7V4.500h5V7 M6.500 7l.9 11.200a2 2 0 0 0 2 1.800h5.200a2 2 0 0 0 2-1.800L17.500 7 M10 11v5 M14 11v5")

    val camera = line("camera", "M4 7.5h3.2L9 5h6l1.8 2.5H20a1.5 1.5 0 0 1 1.5 1.5v9a1.5 1.5 0 0 1-1.5 1.5H4A1.5 1.5 0 0 1 2.5 18V9A1.5 1.5 0 0 1 4 7.5z M12 10a3.5 3.5 0 1 1 0 7a3.5 3.5 0 0 1 0-7z", 1.7f)
    val mic = line("mic", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z M5.5 11a6.5 6.5 0 0 0 13 0 M12 17.5V21 M8.5 21h7", 1.7f)
    val pin = line("pin", "M12 21.5C8 17.6 5 14 5 10a7 7 0 0 1 14 0c0 4-3 7.6-7 11.500z M12 7.500a2.500 2.500 0 1 1 0 5a2.500 2.500 0 0 1 0-5z", 1.7f)
    val folder = line("folder", "M3 6.500A1.500 1.500 0 0 1 4.500 5h4.700l2 2.500h8.300A1.500 1.500 0 0 1 21 9v8.500a1.500 1.500 0 0 1-1.500 1.500h-15A1.500 1.500 0 0 1 3 17.500z", 1.7f)
    val phone = line("phone", "M6.600 3.500h2.700l1.500 4.300-2.200 1.500a12 12 0 0 0 6.100 6.100l1.500-2.200 4.300 1.500v2.700a2.100 2.100 0 0 1-2.200 2.100C10.500 19 5 13.500 4.500 5.700a2.100 2.100 0 0 1 2.100-2.200z", 1.7f)
    val message = line("message", "M4.500 4.500h15A1.500 1.500 0 0 1 21 6v9.500a1.500 1.500 0 0 1-1.500 1.500H8l-5 3.500V6a1.500 1.500 0 0 1 1.500-1.500z M7.500 9h9 M7.500 12.500h6", 1.7f)
    val bell = line("bell", "M6 10a6 6 0 0 1 12 0c0 4 .8 5.500 2 7H4c1.200-1.500 2-3 2-7z M10 20a2.200 2.200 0 0 0 4 0", 1.7f)
    val globe = line("globe", "M12 3a9 9 0 1 1 0 18a9 9 0 0 1 0-18z M3.500 9h17 M3.500 15h17 M12 3c-5 5-5 13 0 18 M12 3c5 5 5 13 0 18", 1.7f)
    val bluetooth = line("bluetooth", "M7 7.5l10 9-5 4.5V3l5 4.5-10 9")
    val calendar = line("calendar", "M5 5h14a1.500 1.500 0 0 1 1.500 1.500V19a1.500 1.500 0 0 1-1.500 1.500H5A1.500 1.500 0 0 1 3.500 19V6.500A1.500 1.500 0 0 1 5 5z M3.500 10h17 M8 3v4 M16 3v4", 1.7f)
    val pulse = line("pulse", "M3 12h4l2.5-6 5 12 2.5-6h4")
    val download = line("download", "M12 4v11 M7.5 10.5L12 15l4.5-4.5 M5 20h14")
    val layers = line("layers", "M12 4l9 5-9 5-9-5z M3 14l9 5 9-5")
    val key = line("key", "M7.500 11.500a4.500 4.500 0 1 1 0 9a4.500 4.500 0 0 1 0-9z M10.700 12.800L20 3.500 M16.500 7l3 3 M14 9.500l2 2", 1.7f)

    val star = ImageVector.Builder("star", 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes("M12 3.6l2.5 5.2 5.7.8-4.1 4 1 5.7L12 16.6l-5.1 2.7 1-5.7-4.1-4 5.7-.8z"), fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round).build()

    /** Mainstore's mark in every main icon: a clear pane behind a solid shape. */
    private fun glass(name: String, pane: String, front: String, width: Float = 0f) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(pane), fill = SolidColor(Color.Black), fillAlpha = .32f)
        .addPath(addPathNodes(front), pathFillType = PathFillType.EvenOdd,
            fill = if (width == 0f) SolidColor(Color.Black) else null,
            stroke = if (width > 0f) SolidColor(Color.Black) else null, strokeLineWidth = width, strokeLineCap = StrokeCap.Round).build()

    private fun solid(name: String, data: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(data), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black)).build()

    private fun line(name: String, data: String, width: Float = 2f, mirror: Boolean = false) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror)
        .addPath(addPathNodes(data), stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
}
