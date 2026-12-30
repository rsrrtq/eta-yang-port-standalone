package io.github.mangi.eta.ui.screens.selfcheck

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.Group
import io.github.mangi.eta.R
import io.github.mangi.eta.data.model.AppearanceUiStyle
import io.github.mangi.eta.ui.app.LocalUiStyle
import io.github.mangi.eta.ui.components.MiuixScaffoldPage
import io.github.mangi.eta.ui.components.coui.CouiIconDivider
import io.github.mangi.eta.ui.components.coui.CouiPageBottomSpacer
import io.github.mangi.eta.ui.components.coui.CouiPreference
import io.github.mangi.eta.ui.components.coui.CouiScaffoldPage
import io.github.mangi.eta.ui.components.coui.CouiSettingsIcon
import io.github.mangi.eta.ui.model.FeatureSelfCheckAction
import io.github.mangi.eta.ui.model.FeatureSelfCheckItemUi
import io.github.mangi.eta.ui.model.FeatureSelfCheckState
import io.github.mangi.eta.ui.model.FeatureSelfCheckUiState
import io.github.mangi.eta.ui.model.buildFeatureSelfCheckState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private object SelfCheckColors {
    val Ok = Color(0xFF34A853)
    val Missing = Color(0xFFEA4335)
    val Builtin = Color(0xFF4285F4)
}

/**
 * 设置 → 关于 → 功能自检：把权限、数据与已内置功能过一遍。
 * 支持 COUI 与 MIUIX 两套界面风格；不修改任何数据或 Room schema。
 */
@Composable
internal fun FeatureSelfCheckScreen(
    onBack: () -> Unit,
    onOpenSystemEnhance: () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    var state by remember { mutableStateOf<FeatureSelfCheckUiState?>(null) }
    var round by remember { mutableIntStateOf(0) }
    var checking by remember { mutableStateOf(true) }

    LaunchedEffect(round) {
        checking = true
        state = withContext(Dispatchers.IO) {
            buildFeatureSelfCheckState(collectFeatureSelfCheckSnapshot(context))
        }
        checking = false
    }

    val onAction: (FeatureSelfCheckAction) -> Unit = { action ->
        if (action == FeatureSelfCheckAction.SystemEnhance) {
            onOpenSystemEnhance()
        } else {
            openSelfCheckAction(context, action)
        }
    }
    val onRefresh: () -> Unit = {
        if (!checking) {
            checking = true
            round += 1
        }
    }
    val current = state
    val summary = selfCheckSummary(current, checking)

    when (LocalUiStyle.current) {
        AppearanceUiStyle.COUI -> {
            CouiScaffoldPage(
                title = stringResource(R.string.feature_self_check_title),
                onBack = onBack,
            ) {
                Group {
                    CouiPreference(
                        title = stringResource(R.string.feature_self_check_refresh),
                        summary = summary,
                        icon = { CouiSettingsIcon(Icons.Rounded.Refresh, SelfCheckColors.Builtin) },
                        onClick = onRefresh,
                    )
                }
                if (current == null) {
                    Group {
                        CouiPreference(
                            title = stringResource(R.string.feature_self_check_checking),
                            showChevron = false,
                        )
                    }
                } else {
                    current.sections.forEach { section ->
                        Group(title = stringResource(section.titleRes)) {
                            section.items.forEachIndexed { index, item ->
                                if (index > 0) CouiIconDivider()
                                CouiPreference(
                                    title = "${selfCheckStateLabel(item.state)}  ${stringResource(item.titleRes)}",
                                    summary = stringResource(
                                        item.detailRes,
                                        *item.detailArgs.toTypedArray(),
                                    ),
                                    icon = {
                                        CouiSettingsIcon(
                                            icon = iconForSelfCheckItem(item),
                                            tint = tintForSelfCheckItem(item),
                                        )
                                    },
                                    onClick = item.action?.let { action -> { onAction(action) } },
                                )
                            }
                        }
                    }
                }
                CouiPageBottomSpacer()
            }
        }

        AppearanceUiStyle.MIUIX -> {
            MiuixScaffoldPage(
                title = stringResource(R.string.feature_self_check_title),
                onBack = onBack,
            ) {
                item(key = "selfcheck-head") {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(top = 8.dp, bottom = 12.dp),
                    ) {
                        ArrowPreference(
                            title = stringResource(R.string.feature_self_check_refresh),
                            summary = summary,
                            startAction = {
                                SelfCheckMiuixIcon(Icons.Rounded.Refresh, SelfCheckColors.Builtin)
                            },
                            onClick = onRefresh,
                        )
                    }
                }
                if (current == null) {
                    item(key = "selfcheck-loading") {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                        ) {
                            BasicComponent(
                                title = stringResource(R.string.feature_self_check_checking),
                            )
                        }
                    }
                } else {
                    current.sections.forEach { section ->
                        item(key = "selfcheck-${section.id}") {
                            SmallTitle(stringResource(section.titleRes))
                            Card(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                            ) {
                                section.items.forEach { item ->
                                    val title = "${selfCheckStateLabel(item.state)}  ${stringResource(item.titleRes)}"
                                    val detail = stringResource(
                                        item.detailRes,
                                        *item.detailArgs.toTypedArray(),
                                    )
                                    val action = item.action
                                    if (action != null) {
                                        ArrowPreference(
                                            title = title,
                                            summary = detail,
                                            startAction = {
                                                SelfCheckMiuixIcon(
                                                    iconForSelfCheckItem(item),
                                                    tintForSelfCheckItem(item),
                                                )
                                            },
                                            onClick = { onAction(action) },
                                        )
                                    } else {
                                        BasicComponent(
                                            title = title,
                                            summary = detail,
                                            startAction = {
                                                SelfCheckMiuixIcon(
                                                    iconForSelfCheckItem(item),
                                                    tintForSelfCheckItem(item),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun selfCheckStateLabel(state: FeatureSelfCheckState): String = stringResource(
    when (state) {
        FeatureSelfCheckState.Ok -> R.string.feature_self_check_state_ok
        FeatureSelfCheckState.Missing -> R.string.feature_self_check_state_missing
        FeatureSelfCheckState.Builtin -> R.string.feature_self_check_state_builtin
    },
)

@Composable
private fun selfCheckSummary(current: FeatureSelfCheckUiState?, checking: Boolean): String = when {
    current == null || checking -> stringResource(R.string.feature_self_check_checking)
    current.allReady -> stringResource(R.string.feature_self_check_summary_ok, current.totalCount)
    else -> stringResource(
        R.string.feature_self_check_summary_problems,
        current.totalCount,
        current.problemCount,
    )
}

private fun iconForSelfCheckItem(item: FeatureSelfCheckItemUi): ImageVector = when (item.id) {
    "overlay" -> Icons.Rounded.Layers
    "notifications", "notification_history" -> Icons.Rounded.Notifications
    "accessibility" -> Icons.Rounded.AccessibilityNew
    "background" -> Icons.Rounded.PowerSettingsNew
    "usage_access" -> Icons.Rounded.Visibility
    "root" -> Icons.Rounded.Security
    "database" -> Icons.Rounded.Inventory2
    "crash" -> Icons.Rounded.BugReport
    "memory" -> Icons.Rounded.Psychology
    "shared_folders" -> Icons.Rounded.Folder
    else -> Icons.Rounded.VerifiedUser
}

private fun tintForSelfCheckItem(item: FeatureSelfCheckItemUi): Color = when (item.state) {
    FeatureSelfCheckState.Ok -> SelfCheckColors.Ok
    FeatureSelfCheckState.Missing -> SelfCheckColors.Missing
    FeatureSelfCheckState.Builtin -> SelfCheckColors.Builtin
}

@Composable
private fun SelfCheckMiuixIcon(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .padding(end = 8.dp)
            .size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = tint,
        )
    }
}

private fun openSelfCheckAction(context: Context, action: FeatureSelfCheckAction) {
    val intent = when (action) {
        FeatureSelfCheckAction.Overlay -> Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
        FeatureSelfCheckAction.Notifications -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        FeatureSelfCheckAction.NotificationHistory -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        FeatureSelfCheckAction.Accessibility -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        FeatureSelfCheckAction.BatteryOptimization -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        FeatureSelfCheckAction.UsageAccess -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        FeatureSelfCheckAction.SystemEnhance -> return
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
