package com.example.ui
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassEdgeRefractionBottom
import com.example.ui.theme.GlassEdgeRefractionTop
import com.example.ui.theme.GlassRimBottom
import com.example.ui.theme.GlassRimSide
import com.example.ui.theme.GlassRimTopBright
import com.example.ui.theme.GlassRimTopDefault
import com.example.ui.theme.GlassRimTopSubtle
import com.example.ui.theme.GlassTintActive
import com.example.ui.theme.GlassTintDefault
import com.example.ui.theme.GlassTintSubtle
import com.example.ui.theme.PureBlack
import com.example.ui.theme.RefractionGraphiteBright
import com.example.ui.theme.RefractionGraphiteMid
import com.example.ui.theme.RefractionGraphiteSoft
import com.example.ui.theme.TextWhite

/**
 * Estado compartilhado para blur real do conteúdo atrás do vidro (Android 12+).
 * - `staticBackdropLayer`: fundo preto com manchas escuras em grafite (gravado uma vez por tamanho).
 * - `blurredStaticLayer`: versão JÁ desfocada do fundo estático (reaproveitada por barras e cartão do calendário).
 * - `contentBackdropLayer`: camada opcional do conteúdo rolável atrás da barra inferior flutuante.
 */
class LiquidGlassBackdropState(
    val staticBackdropLayer: GraphicsLayer,
    val blurredStaticLayer: GraphicsLayer,
) {
    var staticOriginInRoot by mutableStateOf(Offset.Zero)
    var contentBackdropLayer: GraphicsLayer? by mutableStateOf(null)
    var contentOriginInRoot by mutableStateOf(Offset.Zero)
}

val LocalLiquidGlassState = compositionLocalOf<LiquidGlassBackdropState?> { null }

/**
 * Fundo preto puro OLED com manchas ESTÁTICAS bem escuras e discretas em grafite,
 * apenas para dar profundidade real ao blur do Liquid Glass (zero animação contínua).
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val staticBackdropLayer = rememberGraphicsLayer()
    val blurredStaticLayer = rememberGraphicsLayer()
    val glassState = remember(staticBackdropLayer, blurredStaticLayer) {
        LiquidGlassBackdropState(
            staticBackdropLayer = staticBackdropLayer,
            blurredStaticLayer = blurredStaticLayer,
        )
    }

    val staticBlurEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffect.createBlurEffect(
                42f,
                42f,
                Shader.TileMode.CLAMP,
            ).asComposeRenderEffect()
        } else {
            null
        }
    }

    CompositionLocalProvider(LocalLiquidGlassState provides glassState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(PureBlack)
                .onGloballyPositioned { coords ->
                    glassState.staticOriginInRoot = coords.positionInRoot()
                },
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        if (size.width <= 0f || size.height <= 0f) return@drawWithContent
                        // Grava o fundo estático em camada própria para o blur real das barras/cartões
                        if (!staticBackdropLayer.isReleased) {
                            staticBackdropLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            if (staticBlurEffect != null && !blurredStaticLayer.isReleased) {
                                blurredStaticLayer.renderEffect = staticBlurEffect
                                blurredStaticLayer.record {
                                    drawLayer(staticBackdropLayer)
                                }
                            }
                            drawLayer(staticBackdropLayer)
                        } else {
                            drawContent()
                        }
                    },
            ) {
                val w = size.width
                val h = size.height

                // Mancha grafite escura no topo esquerdo (discreta, sem branco leitoso)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            RefractionGraphiteBright,
                            RefractionGraphiteMid.copy(alpha = 0.65f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.16f, h * 0.14f),
                        radius = w * 0.78f,
                    ),
                    center = Offset(w * 0.16f, h * 0.14f),
                    radius = w * 0.78f,
                )

                // Mancha grafite no meio direito
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            RefractionGraphiteBright.copy(alpha = 0.88f),
                            RefractionGraphiteSoft.copy(alpha = 0.55f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.90f, h * 0.44f),
                        radius = w * 0.72f,
                    ),
                    center = Offset(w * 0.90f, h * 0.44f),
                    radius = w * 0.72f,
                )

                // Mancha grafite suave atrás da área inferior/barra flutuante
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            RefractionGraphiteMid,
                            RefractionGraphiteSoft.copy(alpha = 0.45f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.30f, h * 0.86f),
                        radius = w * 0.74f,
                    ),
                    center = Offset(w * 0.30f, h * 0.86f),
                    radius = w * 0.74f,
                )
            }
            content()
        }
    }
}

enum class GlassVariant {
    DEFAULT,      // Vidro neutro transparente (~3% branco)
    ACTIVE,       // Vidro em destaque (~4.7% branco + reflexo fino de topo mais forte)
    SUBTLE,       // Vidro discreto (~2% branco)
    PRIMARY_CTA,  // Ação principal em vidro transparente de alto contraste (<=5% branco + borda especular nítida)
}

/**
 * Superfície Liquid Glass estilo Apple:
 * - Transparente real: tinta branca de no máximo 5%, sem aparência leitosa ou gradientes claros.
 * - Blur real do que está atrás (Android 12+) usando o fundo estático pré-desfocado ou,
 *   quando `useDynamicContentBlur = true`, desfocando ao vivo o conteúdo rolável sob a barra flutuante.
 * - Reflexo fino de 1 px na borda (mais visível no topo) + leve refração perimetral.
 * - Texto sempre nítido, fora da camada de blur.
 * - Resposta elástica ao toque (One UI spring).
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    variant: GlassVariant = GlassVariant.DEFAULT,
    cornerRadiusForSpec: Dp = 26.dp,
    realBlur: Boolean = false,
    useDynamicContentBlur: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val glassState = LocalLiquidGlassState.current
    var surfaceOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.70f,
            stiffness = 520f,
        ),
        label = "oneUiGlassPress",
    )

    // Tinta neutra ultra-transparente (MÁX. 5% branco — zero aparência leitosa)
    val tintColor = remember(variant) {
        when (variant) {
            GlassVariant.DEFAULT -> GlassTintDefault
            GlassVariant.ACTIVE -> GlassTintActive
            GlassVariant.SUBTLE -> GlassTintSubtle
            GlassVariant.PRIMARY_CTA -> GlassTintActive
        }
    }

    // Reflexo fino de 1 px na borda: mais visível no topo, suave nas laterais e leve rebote embaixo
    val topRimColor = remember(variant) {
        when (variant) {
            GlassVariant.PRIMARY_CTA -> GlassRimTopBright
            GlassVariant.ACTIVE -> GlassRimTopBright.copy(alpha = 0.62f)
            GlassVariant.DEFAULT -> GlassRimTopDefault
            GlassVariant.SUBTLE -> GlassRimTopSubtle
        }
    }

    val dynamicBlurEffect = remember(realBlur, useDynamicContentBlur) {
        if (realBlur && useDynamicContentBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffect.createBlurEffect(
                30f,
                30f,
                Shader.TileMode.CLAMP,
            ).asComposeRenderEffect()
        } else {
            null
        }
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = TextWhite.copy(alpha = 0.18f)),
            onClick = onClick,
        )
    } else {
        Modifier
    }

    val canUseRealBlur = realBlur && glassState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                surfaceOriginInRoot = coords.positionInRoot()
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(clickModifier),
    ) {
        // Camada 1: Blur REAL do que está atrás (totalmente separada do texto!)
        if (canUseRealBlur && glassState != null) {
            val contentLayer = glassState.contentBackdropLayer
            if (useDynamicContentBlur && contentLayer != null && !contentLayer.isReleased && dynamicBlurEffect != null) {
                // Barra flutuante: desfoca ao vivo o fundo estático + os cartões roláveis atrás dela
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            clip = true
                            this.shape = shape
                            renderEffect = dynamicBlurEffect
                        }
                        .drawWithContent {
                            if (!glassState.staticBackdropLayer.isReleased &&
                                glassState.staticBackdropLayer.size.width > 0 &&
                                glassState.staticBackdropLayer.size.height > 0
                            ) {
                                val staticDx = surfaceOriginInRoot.x - glassState.staticOriginInRoot.x
                                val staticDy = surfaceOriginInRoot.y - glassState.staticOriginInRoot.y
                                translate(left = -staticDx, top = -staticDy) {
                                    drawLayer(glassState.staticBackdropLayer)
                                }
                            }
                            if (!contentLayer.isReleased &&
                                contentLayer.size.width > 0 &&
                                contentLayer.size.height > 0
                            ) {
                                val contentDx = surfaceOriginInRoot.x - glassState.contentOriginInRoot.x
                                val contentDy = surfaceOriginInRoot.y - glassState.contentOriginInRoot.y
                                translate(left = -contentDx, top = -contentDy) {
                                    drawLayer(contentLayer)
                                }
                            }
                        },
                )
            } else {
                // Barras / botões / cartão inteiro do calendário: recorta o fundo estático JÁ desfocado (zero custo extra de blur)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithContent {
                            if (!glassState.blurredStaticLayer.isReleased &&
                                glassState.blurredStaticLayer.size.width > 0 &&
                                glassState.blurredStaticLayer.size.height > 0
                            ) {
                                val dx = surfaceOriginInRoot.x - glassState.staticOriginInRoot.x
                                val dy = surfaceOriginInRoot.y - glassState.staticOriginInRoot.y
                                translate(left = -dx, top = -dy) {
                                    drawLayer(glassState.blurredStaticLayer)
                                }
                            }
                        },
                )
            }
        }

        // Camada 2: Tinta branca <=5% + reflexo fino de 1 px na borda + leve refração perimetral (sem brilho grande sobre o cartão)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(tintColor)
                .drawWithContent {
                    drawContent()
                    val rPx = cornerRadiusForSpec.toPx().coerceAtMost(size.minDimension / 2f)

                    // Refração sutil de 1 px apenas na borda interna superior/inferior (nunca invade o centro)
                    val inset = 1.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                GlassEdgeRefractionTop,
                                Color.Transparent,
                                Color.Transparent,
                                GlassEdgeRefractionBottom,
                            ),
                        ),
                        topLeft = Offset(inset, inset),
                        size = Size(
                            (size.width - inset * 2f).coerceAtLeast(0f),
                            (size.height - inset * 2f).coerceAtLeast(0f),
                        ),
                        cornerRadius = CornerRadius((rPx - inset).coerceAtLeast(0f)),
                        style = Stroke(width = 1f),
                    )

                    // Reflexo especular fino de 1 px na borda externa, mais forte no topo
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                topRimColor,
                                GlassRimSide,
                                GlassRimSide.copy(alpha = 0.05f),
                                GlassRimBottom,
                            ),
                        ),
                        topLeft = Offset(0.5f, 0.5f),
                        size = Size(
                            (size.width - 1f).coerceAtLeast(0f),
                            (size.height - 1f).coerceAtLeast(0f),
                        ),
                        cornerRadius = CornerRadius((rPx - 0.5f).coerceAtLeast(0f)),
                        style = Stroke(width = 1f),
                    )
                },
        )

        // Camada 3: Conteúdo 100% nítido, totalmente fora do blur
        content()
    }
}
