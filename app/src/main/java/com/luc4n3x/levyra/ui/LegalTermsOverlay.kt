package com.luc4n3x.levyra.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.ui.i18n.LEGAL_NOTICE_URL
import com.luc4n3x.levyra.ui.i18n.LegalTermsCopy
import com.luc4n3x.levyra.ui.i18n.LevyraLegalTermsStrings
import com.luc4n3x.levyra.ui.theme.LevyraMotion
import com.luc4n3x.levyra.ui.theme.LevyraTypeRhythm
import com.luc4n3x.levyra.ui.tv.LevyraOverlayVisibility
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import timber.log.Timber

@Composable
internal fun LegalTermsOverlay(
    viewModel: LevyraViewModel,
    languageCode: String,
    onDecline: () -> Unit
) {
    val visible by viewModel.termsRequired.collectAsStateWithLifecycle()
    val animated = LocalAnimationsEnabled.current
    LevyraOverlayVisibility(
        visible = visible,
        enter = LevyraMotion.overlayEnter(animated),
        exit = LevyraMotion.overlayExit(animated),
        modifier = Modifier.zIndex(LegalTermsZIndex)
    ) {
        LegalTermsScreen(languageCode = languageCode, onAccept = viewModel::acceptTerms, onDecline = onDecline)
    }
}

private const val LegalTermsZIndex = 100f
private const val LegalTermsLargeFontScale = 1.3f
private val LegalTermsCompactHeight = 520.dp
private val LegalTermsMaxWidth = 560.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LegalTermsScreen(languageCode: String, onAccept: () -> Unit, onDecline: () -> Unit) {
    val copy = remember(languageCode) { LevyraLegalTermsStrings.forCode(languageCode) }
    var accepted by rememberSaveable { mutableStateOf(false) }
    val layoutDirection = if (LevyraLanguageCatalog.isRtl(languageCode)) LayoutDirection.Rtl else LayoutDirection.Ltr
    val colors = MaterialTheme.colorScheme
    BackHandler(enabled = true) {}
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(colors.primary.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.15f, 0f),
                            radius = size.width * 1.1f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(colors.tertiary.copy(alpha = 0.10f), Color.Transparent),
                            center = Offset(size.width, size.height * 0.55f),
                            radius = size.width * 0.8f
                        )
                    )
                }
                .pointerInput(Unit) {}
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = LegalTermsMaxWidth)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(LevyraHorizontalSafeInsets)
            ) {
                val compact = maxHeight < LegalTermsCompactHeight || LocalDensity.current.fontScale > LegalTermsLargeFontScale
                if (compact) {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        LegalTermsBody(copy = copy, modifier = Modifier)
                        LegalTermsFooter(
                            copy = copy,
                            accepted = accepted,
                            onAcceptedChange = { accepted = it },
                            onAccept = onAccept,
                            onDecline = onDecline
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LegalTermsBody(
                            copy = copy,
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                        )
                        LegalTermsFooter(
                            copy = copy,
                            accepted = accepted,
                            onAcceptedChange = { accepted = it },
                            onAccept = onAccept,
                            onDecline = onDecline
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LegalTermsBody(copy: LegalTermsCopy, modifier: Modifier) {
    val uriHandler = LocalUriHandler.current
    val colors = MaterialTheme.colorScheme
    var linkFailed by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(36.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(Brush.linearGradient(listOf(colors.primary, colors.primaryContainer))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(26.dp))
            }
            Text(
                text = copy.title,
                color = colors.onBackground,
                fontSize = 30.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(30.sp),
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = copy.subtitle,
            color = colors.onSurfaceVariant,
            fontSize = 15.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(15.sp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(20.dp))
        LegalTermsSummary(copy.summary)
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
            color = colors.primary.copy(alpha = 0.07f).compositeOver(colors.surfaceContainer),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                copy.sections.forEachIndexed { index, section ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.outlineVariant.copy(alpha = 0.5f))
                        )
                    }
                    LegalTermsSectionRow(number = index + 1, title = section.title, body = section.body)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = {
                linkFailed = try {
                    uriHandler.openUri(LEGAL_NOTICE_URL)
                    false
                } catch (error: RuntimeException) {
                    Timber.w(error, "Unable to open legal notice link")
                    true
                }
            },
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(copy.fullNotice, color = colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (linkFailed) {
            SelectionContainer {
                Text(text = LEGAL_NOTICE_URL, color = colors.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun LegalTermsSummary(text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.primaryContainer.copy(alpha = 0.35f),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.primary)
            )
            Text(
                text = text,
                color = colors.onSurface,
                fontSize = 15.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(15.sp),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LegalTermsSectionRow(number: Int, title: String, body: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(text = number.toString(), color = colors.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.onSurface,
                fontSize = 16.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(16.sp),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                color = colors.onSurfaceVariant,
                fontSize = 14.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(14.sp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LegalTermsFooter(
    copy: LegalTermsCopy,
    accepted: Boolean,
    onAcceptedChange: (Boolean) -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.outlineVariant.copy(alpha = 0.5f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .toggleable(value = accepted, role = Role.Checkbox, onValueChange = onAcceptedChange)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = accepted,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.primary,
                    uncheckedColor = colors.onSurfaceVariant,
                    checkmarkColor = colors.onPrimary
                )
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = copy.acceptCheck,
                color = colors.onSurface,
                fontSize = 14.sp,
                lineHeight = LevyraTypeRhythm.lineHeight(14.sp),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onAccept,
            enabled = accepted,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                disabledContainerColor = colors.onSurface.copy(alpha = 0.10f),
                disabledContentColor = colors.onSurfaceVariant
            ),
            contentPadding = PaddingValues(horizontal = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
        ) {
            Text(
                text = copy.acceptButton,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(22.dp))
        }
        TextButton(onClick = onDecline, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(copy.declineButton, color = colors.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}
