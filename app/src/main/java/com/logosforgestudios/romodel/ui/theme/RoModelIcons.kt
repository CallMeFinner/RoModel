package com.logosforgestudios.romodel.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp


object RoModelIcons {


    val Vulkan: ImageVector by lazy {
        ImageVector.Builder(
            name = "GpuAccel",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 6f)
                lineTo(18f, 6f)
                lineTo(18f, 18f)
                lineTo(6f, 18f)
                close()
                moveTo(9.5f, 9.5f)
                lineTo(14.5f, 9.5f)
                lineTo(14.5f, 14.5f)
                lineTo(9.5f, 14.5f)
                close()
                moveTo(9f, 2.5f); lineTo(9f, 6f)
                moveTo(15f, 2.5f); lineTo(15f, 6f)
                moveTo(9f, 18f); lineTo(9f, 21.5f)
                moveTo(15f, 18f); lineTo(15f, 21.5f)
                moveTo(2.5f, 9f); lineTo(6f, 9f)
                moveTo(2.5f, 15f); lineTo(6f, 15f)
                moveTo(18f, 9f); lineTo(21.5f, 9f)
                moveTo(18f, 15f); lineTo(21.5f, 15f)
            }
        }.build()
    }


    val OpenGlEs: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpenGlEs",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2.5f)
                lineTo(20.5f, 12f)
                lineTo(12f, 21.5f)
                lineTo(3.5f, 12f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2.5f)
                lineTo(15.5f, 12f)
                lineTo(12f, 21.5f)
                lineTo(8.5f, 12f)
                close()
                moveTo(3.5f, 12f)
                lineTo(20.5f, 12f)
            }
        }.build()
    }


    val AutoGpu: ImageVector by lazy {
        ImageVector.Builder(
            name = "AutoGpu",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 6f)
                horizontalLineTo(18f)
                verticalLineTo(18f)
                horizontalLineTo(6f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 8.2f)
                lineTo(13.1f, 10.9f)
                lineTo(15.8f, 12f)
                lineTo(13.1f, 13.1f)
                lineTo(12f, 15.8f)
                lineTo(10.9f, 13.1f)
                lineTo(8.2f, 12f)
                lineTo(10.9f, 10.9f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(9f, 3f); lineTo(9f, 5.5f)
                moveTo(15f, 3f); lineTo(15f, 5.5f)
                moveTo(9f, 18.5f); lineTo(9f, 21f)
                moveTo(15f, 18.5f); lineTo(15f, 21f)
                moveTo(3f, 9f); lineTo(5.5f, 9f)
                moveTo(3f, 15f); lineTo(5.5f, 15f)
                moveTo(18.5f, 9f); lineTo(21f, 9f)
                moveTo(18.5f, 15f); lineTo(21f, 15f)
            }
        }.build()
    }


    val ShadowMap: ImageVector by lazy {
        ImageVector.Builder(
            name = "ShadowMap",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {

            path(fill = SolidColor(Color.Black.copy(alpha = 0.45f))) {
                moveTo(10f, 15f)
                lineTo(21f, 15f)
                lineTo(18f, 20.5f)
                lineTo(7f, 20.5f)
                close()
            }

            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6f)
                horizontalLineTo(13f)
                verticalLineTo(15f)
                horizontalLineTo(4f)
                close()
            }

            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(16f, 4f); lineTo(19f, 7f)
                moveTo(19f, 4f); lineTo(16f, 7f)
            }
        }.build()
    }


    val Resolution: ImageVector by lazy {
        ImageVector.Builder(
            name = "Resolution",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 8f); lineTo(3f, 4f); lineTo(8f, 4f)
                moveTo(16f, 4f); lineTo(21f, 4f); lineTo(21f, 8f)
                moveTo(21f, 16f); lineTo(21f, 20f); lineTo(16f, 20f)
                moveTo(8f, 20f); lineTo(3f, 20f); lineTo(3f, 16f)
                moveTo(7.5f, 8.5f); horizontalLineTo(16.5f); verticalLineTo(15.5f); horizontalLineTo(7.5f); close()
            }
        }.build()
    }


    val RamChip: ImageVector by lazy {
        ImageVector.Builder(
            name = "RamChip",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 7f); horizontalLineTo(21f); verticalLineTo(15.5f); horizontalLineTo(3f); close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 9.5f); horizontalLineTo(9.5f); verticalLineTo(13f); horizontalLineTo(6f); close()
                moveTo(11f, 9.5f); horizontalLineTo(14.5f); verticalLineTo(13f); horizontalLineTo(11f); close()
                moveTo(16f, 9.5f); horizontalLineTo(18.5f); verticalLineTo(13f); horizontalLineTo(16f); close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6f, 16f); lineTo(6f, 19f)
                moveTo(10f, 16f); lineTo(10f, 19f)
                moveTo(14f, 16f); lineTo(14f, 19f)
                moveTo(18f, 16f); lineTo(18f, 19f)
            }
        }.build()
    }


    val GizmoMove: ImageVector by lazy {
        ImageVector.Builder(
            name = "GizmoMove",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f); lineTo(12f, 21f)
                moveTo(3f, 12f); lineTo(21f, 12f)
                moveTo(9.5f, 5.5f); lineTo(12f, 3f); lineTo(14.5f, 5.5f)
                moveTo(9.5f, 18.5f); lineTo(12f, 21f); lineTo(14.5f, 18.5f)
                moveTo(5.5f, 9.5f); lineTo(3f, 12f); lineTo(5.5f, 14.5f)
                moveTo(18.5f, 9.5f); lineTo(21f, 12f); lineTo(18.5f, 14.5f)
            }
        }.build()
    }


    val GizmoRotate: ImageVector by lazy {
        ImageVector.Builder(
            name = "GizmoRotate",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19.5f, 12f)
                arcTo(7.5f, 7.5f, 0f, true, true, 16.5f, 5.8f)
                moveTo(16.5f, 2.8f); lineTo(16.8f, 6.2f); lineTo(13.4f, 6.2f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 10.2f)
                arcTo(1.8f, 1.8f, 0f, true, true, 12f, 13.8f)
                arcTo(1.8f, 1.8f, 0f, true, true, 12f, 10.2f)
                close()
            }
        }.build()
    }


    val GizmoScale: ImageVector by lazy {
        ImageVector.Builder(
            name = "GizmoScale",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 13f); horizontalLineTo(11f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(13f, 11f); lineTo(20f, 4f)
                moveTo(15f, 4f); lineTo(20f, 4f); lineTo(20f, 9f)
            }
        }.build()
    }


    val MagnetSnap: ImageVector by lazy {
        ImageVector.Builder(
            name = "MagnetSnap",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 5f); lineTo(6f, 13f)
                arcTo(6f, 6f, 0f, false, false, 18f, 13f)
                lineTo(18f, 5f)
                moveTo(4.5f, 8.5f); lineTo(7.5f, 8.5f)
                moveTo(16.5f, 8.5f); lineTo(19.5f, 8.5f)
            }
        }.build()
    }

    private inline fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    val Extrude: ImageVector by lazy {
        icon("RoModel.Extrude") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 15f); lineTo(19f, 15f); lineTo(19f, 20f); lineTo(5f, 20f); close()
                moveTo(12f, 15f); lineTo(12f, 5f)
                moveTo(8.5f, 8.5f); lineTo(12f, 5f); lineTo(15.5f, 8.5f)
            }
        }
    }

    val Inset: ImageVector by lazy {
        icon("RoModel.Inset") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 20.5f); lineTo(3.5f, 20.5f); close()
                moveTo(8f, 8f); lineTo(16f, 8f); lineTo(16f, 16f); lineTo(8f, 16f); close()
                moveTo(3.5f, 3.5f); lineTo(8f, 8f)
                moveTo(20.5f, 3.5f); lineTo(16f, 8f)
                moveTo(20.5f, 20.5f); lineTo(16f, 16f)
                moveTo(3.5f, 20.5f); lineTo(8f, 16f)
            }
        }
    }

    val Subdivide: ImageVector by lazy {
        icon("RoModel.Subdivide") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); lineTo(20f, 4f); lineTo(20f, 20f); lineTo(4f, 20f); close()
                moveTo(12f, 4f); lineTo(12f, 20f)
                moveTo(4f, 12f); lineTo(20f, 12f)
            }
        }
    }

    val Bevel: ImageVector by lazy {
        icon("RoModel.Bevel") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 9f); lineTo(9f, 4f); lineTo(20f, 4f); lineTo(20f, 20f); lineTo(4f, 20f); close()
                moveTo(9f, 4f); lineTo(9f, 9f); lineTo(4f, 9f)
            }
        }
    }

    val Mirror: ImageVector by lazy {
        icon("RoModel.Mirror") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(12f, 21f)
                moveTo(9f, 7f); lineTo(4f, 12f); lineTo(9f, 17f); close()
                moveTo(15f, 7f); lineTo(20f, 12f); lineTo(15f, 17f); close()
            }
        }
    }

    val SmoothMesh: ImageVector by lazy {
        icon("RoModel.SmoothMesh") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 16f)
                curveTo(7f, 6f, 17f, 6f, 20f, 16f)
                moveTo(4f, 19f); lineTo(20f, 19f)
            }
        }
    }

    val VertexMode: ImageVector by lazy {
        icon("RoModel.VertexMode") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 6f); lineTo(18f, 6f); lineTo(18f, 18f); lineTo(6f, 18f); close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 4f); lineTo(8f, 4f); lineTo(8f, 8f); lineTo(4f, 8f); close()
                moveTo(16f, 4f); lineTo(20f, 4f); lineTo(20f, 8f); lineTo(16f, 8f); close()
                moveTo(16f, 16f); lineTo(20f, 16f); lineTo(20f, 20f); lineTo(16f, 20f); close()
                moveTo(4f, 16f); lineTo(8f, 16f); lineTo(8f, 20f); lineTo(4f, 20f); close()
            }
        }
    }

    val EdgeMode: ImageVector by lazy {
        icon("RoModel.EdgeMode") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 19f); lineTo(19f, 5f)
            }
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.4f, strokeLineCap = StrokeCap.Round) {
                moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f)
            }
        }
    }

    val FaceMode: ImageVector by lazy {
        icon("RoModel.FaceMode") {
            path(fill = SolidColor(Color.White), fillAlpha = 0.45f, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f); lineTo(5f, 19f); close()
            }
        }
    }

}
