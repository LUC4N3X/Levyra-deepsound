package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.desktop.app.ui.components.CookieShape
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.ui.i18n.LEGAL_NOTICE_URL
import com.luc4n3x.levyra.ui.i18n.LevyraLegalTermsStrings

@Composable
fun LegalTermsScreen(language: AppLanguage, onAccept: () -> Unit, onDecline: () -> Unit) {
    val copy = remember(language) { LevyraLegalTermsStrings.forCode(language.tag) }
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    var accepted by remember { mutableStateOf(false) }
    var linkFailed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(colors.primary.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.2f, 0f),
                        radius = size.width * 0.6f
                    )
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp)
            ) {
                Spacer(modifier = Modifier.height(40.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CookieShape)
                            .background(Brush.linearGradient(listOf(colors.primary, colors.primaryContainer))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(OfflineIcons.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(26.dp))
                    }
                    Text(
                        text = copy.title,
                        color = colors.onBackground,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp,
                        modifier = Modifier.weight(1f).semantics { heading() }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = copy.subtitle, color = colors.onSurfaceVariant, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(20.dp))
                Surface(color = colors.primaryContainer.copy(alpha = 0.35f), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Min).padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(modifier = Modifier.width(4.dp).fillMaxHeight().clip(CircleShape).background(colors.primary))
                        Text(
                            text = copy.summary,
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = colors.primary.copy(alpha = 0.07f).compositeOver(colors.surfaceContainer),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                        copy.sections.forEachIndexed { index, section ->
                            if (index > 0) {
                                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.5f)))
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Box(
                                    modifier = Modifier.size(28.dp).clip(CircleShape).background(colors.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${index + 1}", color = colors.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = section.title,
                                        color = colors.onSurface,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = section.body, color = colors.onSurfaceVariant, fontSize = 14.sp, lineHeight = 21.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        linkFailed = try {
                            uriHandler.openUri(LEGAL_NOTICE_URL)
                            false
                        } catch (error: Exception) {
                            true
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(copy.fullNotice, color = colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                if (linkFailed) {
                    SelectionContainer {
                        Text(text = LEGAL_NOTICE_URL, color = colors.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .padding(horizontal = 32.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.5f)))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .toggleable(value = accepted, role = Role.Checkbox, onValueChange = { accepted = it })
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
                    Text(text = copy.acceptCheck, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAccept,
                    enabled = accepted,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        disabledContainerColor = colors.onSurface.copy(alpha = 0.10f),
                        disabledContentColor = colors.onSurfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) {
                    Text(copy.acceptButton, fontSize = 17.sp, fontWeight = FontWeight.Black)
                }
                TextButton(onClick = onDecline, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(copy.declineButton, color = colors.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
