package com.example.triqx.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/**
 * Draws a Lucide (outline-only) icon as a solid, filled glyph, for "selected" states.
 *
 * It reuses the library's own vector, with no extra artwork:
 *  - closed shapes, plus the icon's largest outline (the bubble, the checkbox square, the gear), are filled;
 *  - a closed shape that sits inside another one (the gear's centre) is cut out as a hole;
 *  - open strokes inside a filled shape (the tick in the checkbox) are cut out, so they show
 *    through in the background colour, and open strokes outside stay solid (the bug's legs).
 */
@Composable
fun FilledLucideIcon(
    @DrawableRes iconRes: Int,
    color: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val vector = ImageVector.vectorResource(iconRes)
    val parts = remember(vector) { FilledIconParts.from(vector) }
    val semantics = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .then(semantics)
            // Offscreen so the cut-outs (BlendMode.DstOut) only erase this icon, not what is behind it.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val stroke = Stroke(width = parts.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(size.width / parts.viewportWidth, size.height / parts.viewportHeight, pivot = Offset.Zero) {
            parts.solids.forEach { path ->
                drawPath(path, color)
                drawPath(path, color, style = stroke)
            }
            parts.holes.forEach { path ->
                drawPath(path, Color.Black, blendMode = BlendMode.DstOut)
            }
            // Open strokes: carve them out of the filled area...
            parts.lines.forEach { path ->
                drawPath(path, Color.Black, style = stroke, blendMode = BlendMode.DstOut)
            }
            // ...and draw them normally wherever they run outside it.
            clipPath(parts.solidArea, clipOp = ClipOp.Difference) {
                parts.lines.forEach { path -> drawPath(path, color, style = stroke) }
            }
        }
    }
}

@Immutable
private class FilledIconParts(
    val solids: List<Path>,
    val holes: List<Path>,
    val lines: List<Path>,
    val solidArea: Path,
    val strokeWidth: Float,
    val viewportWidth: Float,
    val viewportHeight: Float
) {
    companion object {
        fun from(vector: ImageVector): FilledIconParts {
            val closed = mutableListOf<Path>()
            val open = mutableListOf<Path>()
            var strokeWidth = 2f
            collectPaths(vector.root) { vectorPath ->
                val path = PathParser().addPathNodes(vectorPath.pathData).toPath()
                if (vectorPath.strokeLineWidth > 0f) strokeWidth = vectorPath.strokeLineWidth
                if (vectorPath.pathData.lastOrNull() is PathNode.Close) closed += path else open += path
            }
            // Some outlines end where they start without an explicit close (Lucide's chat bubble and
            // gear). The icon's largest outline is always its body, so fill it even when it is open.
            val largest = (closed + open).maxByOrNull { it.getBounds().let { b -> b.width * b.height } }
            if (largest != null && open.remove(largest)) closed.add(0, largest)

            // A closed shape lying entirely inside another closed shape is a hole, not a solid.
            val solids = mutableListOf<Path>()
            val holes = mutableListOf<Path>()
            closed.forEach { candidate ->
                val inner = candidate.getBounds()
                val isInside = closed.any { other ->
                    other !== candidate && other.getBounds().let { outer ->
                        outer.left <= inner.left && outer.top <= inner.top &&
                            outer.right >= inner.right && outer.bottom >= inner.bottom &&
                            outer.width > inner.width
                    }
                }
                if (isInside) holes += candidate else solids += candidate
            }

            val area = Path()
            solids.forEach { area.addPath(it) }
            return FilledIconParts(
                solids = solids,
                holes = holes,
                lines = open,
                solidArea = area,
                strokeWidth = strokeWidth,
                viewportWidth = vector.viewportWidth,
                viewportHeight = vector.viewportHeight
            )
        }

        private fun collectPaths(group: VectorGroup, onPath: (VectorPath) -> Unit) {
            for (i in 0 until group.size) {
                when (val node = group[i]) {
                    is VectorPath -> onPath(node)
                    is VectorGroup -> collectPaths(node, onPath)
                }
            }
        }
    }
}
