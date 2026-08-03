package com.example.keepaccount.ui

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val ToolTextPrimary = Color(0xFF202423)
internal val ToolInputHint = Color(0xFF8C928E)
internal val ToolInputBorder = Color(0xFFD4D9D6)

@Composable
internal fun toolOutlinedTextFieldColors(
    containerColor: Color = Color.White,
    unfocusedBorderColor: Color = ToolInputBorder,
) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = ToolTextPrimary,
    unfocusedTextColor = ToolTextPrimary,
    disabledTextColor = ToolTextPrimary.copy(alpha = 0.55f),
    focusedContainerColor = containerColor,
    unfocusedContainerColor = containerColor,
    disabledContainerColor = containerColor,
    cursorColor = BrandGreen,
    focusedBorderColor = BrandGreen,
    unfocusedBorderColor = unfocusedBorderColor,
    disabledBorderColor = ToolInputBorder.copy(alpha = 0.7f),
    focusedLabelColor = BrandGreen,
    unfocusedLabelColor = ToolInputHint,
    disabledLabelColor = ToolInputHint.copy(alpha = 0.7f),
    focusedPlaceholderColor = ToolInputHint,
    unfocusedPlaceholderColor = ToolInputHint,
    disabledPlaceholderColor = ToolInputHint.copy(alpha = 0.7f),
)
