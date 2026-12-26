package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.blur.Backdrop

@Stable
private class CombinedDockBackdrop(
    private val page: Backdrop,
    private val tabs: Backdrop,
) : Backdrop {
    override val isCoordinatesDependent: Boolean =
        page.isCoordinatesDependent || tabs.isCoordinatesDependent

    override val offsetResidualX: Float get() = page.offsetResidualX
    override val offsetResidualY: Float get() = page.offsetResidualY

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {
        with(page) {
            drawBackdrop(density, coordinates, layerBlock, downscaleFactor)
        }
        with(tabs) {
            drawBackdrop(density, coordinates, layerBlock, downscaleFactor)
        }
    }
}

@Composable
fun rememberCombinedDockBackdrop(page: Backdrop, tabs: Backdrop): Backdrop =
    remember(page, tabs) { CombinedDockBackdrop(page, tabs) }
