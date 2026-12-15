/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

private val base = Typography()

val Typography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = FontFamily.Default),
    displayMedium = base.displayMedium.copy(fontFamily = FontFamily.Default),
    displaySmall = base.displaySmall.copy(fontFamily = FontFamily.Default),
    headlineLarge = base.headlineLarge.copy(fontFamily = FontFamily.Default),
    headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Default),
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Default),
    titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Default),
    titleMedium = base.titleMedium.copy(fontFamily = FontFamily.Default),
    titleSmall = base.titleSmall.copy(fontFamily = FontFamily.Default),
    bodyLarge = base.bodyLarge.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = FontFamily.Default, letterSpacing = 0.1.sp),
    bodySmall = base.bodySmall.copy(fontFamily = FontFamily.Default),
    labelLarge = base.labelLarge.copy(fontFamily = FontFamily.Default),
    labelMedium = base.labelMedium.copy(fontFamily = FontFamily.Default),
    labelSmall = base.labelSmall.copy(fontFamily = FontFamily.Default),
    displayLargeEmphasized = base.displayLargeEmphasized.copy(fontFamily = FontFamily.Default),
    displayMediumEmphasized = base.displayMediumEmphasized.copy(fontFamily = FontFamily.Default),
    displaySmallEmphasized = base.displaySmallEmphasized.copy(fontFamily = FontFamily.Default),
    headlineLargeEmphasized = base.headlineLargeEmphasized.copy(fontFamily = FontFamily.Default),
    headlineMediumEmphasized = base.headlineMediumEmphasized.copy(fontFamily = FontFamily.Default),
    headlineSmallEmphasized = base.headlineSmallEmphasized.copy(fontFamily = FontFamily.Default),
    titleLargeEmphasized = base.titleLargeEmphasized.copy(fontFamily = FontFamily.Default),
    titleMediumEmphasized = base.titleMediumEmphasized.copy(fontFamily = FontFamily.Default),
    titleSmallEmphasized = base.titleSmallEmphasized.copy(fontFamily = FontFamily.Default),
    bodyLargeEmphasized = base.bodyLargeEmphasized.copy(fontFamily = FontFamily.Default),
    bodyMediumEmphasized = base.bodyMediumEmphasized.copy(fontFamily = FontFamily.Default),
    bodySmallEmphasized = base.bodySmallEmphasized.copy(fontFamily = FontFamily.Default),
    labelLargeEmphasized = base.labelLargeEmphasized.copy(fontFamily = FontFamily.Default),
    labelMediumEmphasized = base.labelMediumEmphasized.copy(fontFamily = FontFamily.Default),
    labelSmallEmphasized = base.labelSmallEmphasized.copy(fontFamily = FontFamily.Default),
)
