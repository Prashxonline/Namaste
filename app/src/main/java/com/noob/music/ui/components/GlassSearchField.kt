package com.noob.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.noob.music.R
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens

/** Matching Capsule Pill search field shared by Search and Settings (amber focus border). */
@Composable
fun GlassSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
) {
    val colors = AppTheme.colors
    val focusManager: FocusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val borderColor = if (focused) colors.accent.copy(alpha = 0.65f) else colors.divider
    Row(
        modifier
            .fillMaxWidth()
            .height(Dimens.searchFieldHeight)
            .clip(CircleShape)
            .background(colors.surface)
            .border(Dimens.hairline, borderColor, CircleShape)
            .padding(start = Dimens.md, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = if (focused) colors.accent else colors.textSecondary,
            modifier = Modifier.size(Dimens.iconInline),
        )
        Box(
            Modifier
                .weight(1f)
                .padding(horizontal = Dimens.sm),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                AppText(hint, AppTheme.type.body, color = colors.textSecondary)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = AppTheme.type.body.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(); focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = hint },
            )
        }
        if (query.isNotEmpty()) {
            IconAction(
                icon = R.drawable.ic_close,
                description = stringResource(R.string.cd_clear_text),
                onClick = { onQueryChange("") },
                tint = colors.textSecondary,
                size = 42.dp,
                iconSize = Dimens.iconInline,
                container = colors.surfaceHigh,
            )
        }
    }
}
