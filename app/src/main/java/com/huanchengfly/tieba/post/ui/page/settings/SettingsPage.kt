package com.huanchengfly.tieba.post.ui.page.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huanchengfly.tieba.post.BuildConfig
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.models.database.Account
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.AboutPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.AccountManagePageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.BlockSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.CustomSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.HabitSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.LoginPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.MoreSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.OKSignSettingsPageDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.Avatar
import com.huanchengfly.tieba.post.ui.widgets.compose.AvatarIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.Sizes
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.huanchengfly.tieba.post.utils.StringUtil
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator

@Composable
internal fun LeadingIcon(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(androidx.compose.material.LocalContentColor provides ExtendedTheme.colors.primary) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(ExtendedTheme.colors.chip),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        Spacer(modifier = Modifier.width(12.dp))
    }
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(ExtendedTheme.colors.card)
            .border(1.dp, ExtendedTheme.colors.divider, RoundedCornerShape(22.dp)),
        content = content,
    )
}

@Composable
private fun AccountRow(
    account: Account?,
    modifier: Modifier = Modifier,
) {
    val navigator = LocalNavigator.current
    SettingsCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    if (account != null) {
                        navigator.navigate(AccountManagePageDestination)
                    } else {
                        navigator.navigate(LoginPageDestination)
                    }
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (account != null) {
                Avatar(
                    data = StringUtil.getAvatarUrl(account.portrait),
                    size = 42.dp,
                    shape = RoundedCornerShape(14.dp),
                    contentDescription = null,
                )
            } else {
                AvatarIcon(
                    icon = Icons.Rounded.AccountCircle,
                    size = Sizes.Small,
                    contentDescription = stringResource(id = R.string.title_new_account),
                    color = ExtendedTheme.colors.onChip,
                    backgroundColor = ExtendedTheme.colors.chip,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.title_account_manage),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ExtendedTheme.colors.text,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (account != null) {
                        stringResource(id = R.string.summary_now_account, account.nameShow ?: account.name)
                    } else {
                        stringResource(id = R.string.summary_not_logged_in)
                    },
                    fontSize = 12.sp,
                    color = ExtendedTheme.colors.textSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100))
                    .background(ExtendedTheme.colors.chip)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(id = R.string.title_switch_account),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colors.primary,
                )
            }
        }
    }
}

@Composable
fun NowAccountItem(
    account: Account?,
    modifier: Modifier = Modifier
) {
    AccountRow(account = account, modifier = modifier)
}

@Composable
private fun SettingsRow(
    iconRes: Int,
    title: String,
    summary: String,
    onClick: () -> Unit,
    showDivider: Boolean = true,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(ExtendedTheme.colors.chip, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colors.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = ExtendedTheme.colors.text,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary,
                    fontSize = 12.sp,
                    color = ExtendedTheme.colors.textSecondary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ExtendedTheme.colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(1.dp)
                    .background(ExtendedTheme.colors.divider)
            )
        }
    }
}

@Destination
@Composable
fun SettingsPage(
    navigator: DestinationsNavigator,
) {
    ProvideNavigator(navigator = navigator) {
        Scaffold(
            backgroundColor = if (ExtendedTheme.colors.isNightMode) Color.Transparent else Color(0xFFF5F7FB),
            topBar = {
                TitleCentredToolbar(
                    title = {
                        Text(
                            text = stringResource(id = R.string.title_settings),
                            fontWeight = FontWeight.Bold, style = MaterialTheme.typography.h6
                        )
                    },
                    navigationIcon = {
                        BackNavigationIcon(onBackPressed = { navigator.navigateUp() })
                    }
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                AccountRow(account = LocalAccount.current)

                Spacer(modifier = Modifier.height(12.dp))
                SettingsCard {
                    SettingsRow(
                        iconRes = R.drawable.ic_settings_block,
                        title = stringResource(id = R.string.title_block_settings),
                        summary = stringResource(id = R.string.summary_block_settings),
                        onClick = { navigator.navigate(BlockSettingsPageDestination) },
                    )
                    SettingsRow(
                        iconRes = R.drawable.ic_brush_black_24dp,
                        title = stringResource(id = R.string.title_settings_custom),
                        summary = stringResource(id = R.string.summary_settings_custom),
                        onClick = { navigator.navigate(CustomSettingsPageDestination) },
                    )
                    SettingsRow(
                        iconRes = R.drawable.ic_dashboard_customize_black_24,
                        title = stringResource(id = R.string.title_settings_read_habit),
                        summary = stringResource(id = R.string.summary_settings_habit),
                        onClick = { navigator.navigate(HabitSettingsPageDestination) },
                    )
                    SettingsRow(
                        iconRes = R.drawable.ic_rocket_launch_black_24,
                        title = stringResource(id = R.string.title_oksign),
                        summary = stringResource(id = R.string.summary_settings_oksign),
                        onClick = { navigator.navigate(OKSignSettingsPageDestination) },
                    )
                    SettingsRow(
                        iconRes = R.drawable.ic_more_horiz_black_24,
                        title = stringResource(id = R.string.title_settings_more),
                        summary = stringResource(id = R.string.summary_settings_more),
                        onClick = { navigator.navigate(MoreSettingsPageDestination) },
                        showDivider = false,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                SettingsCard {
                    SettingsRow(
                        iconRes = R.drawable.ic_info_black_24,
                        title = stringResource(id = R.string.my_info_about),
                        summary = "LingTie · ${BuildConfig.VERSION_NAME}",
                        onClick = { navigator.navigate(AboutPageDestination) },
                        showDivider = false,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
