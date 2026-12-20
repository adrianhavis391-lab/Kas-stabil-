package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.util.CurrencyFormatter
import com.example.ui.AppDestination
import com.example.ui.theme.KasStabilThemeTokens
import com.example.ui.theme.MoneySmallStyle

enum class SidebarSection(@param:StringRes val titleRes: Int) {
    FINANCE(R.string.sidebar_group_finance),
    BASE(R.string.sidebar_group_base)
}

/**
 * Single declarative configuration entry for sidebar items.
 * Future modules (e.g. Tugas, Planning) can be appended here cleanly.
 */
data class SidebarNavItem(
    val id: String,
    val section: SidebarSection,
    val destination: AppDestination,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val openBackupSection: Boolean = false
)

val SIDEBAR_NAV_ITEMS: List<SidebarNavItem> = listOf(
    SidebarNavItem(
        id = "home",
        section = SidebarSection.FINANCE,
        destination = AppDestination.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "sidebar_home"
    ),
    SidebarNavItem(
        id = "history",
        section = SidebarSection.FINANCE,
        destination = AppDestination.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
        testTag = "sidebar_history"
    ),
    SidebarNavItem(
        id = "summary",
        section = SidebarSection.FINANCE,
        destination = AppDestination.SUMMARY,
        labelRes = R.string.nav_summary,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "sidebar_summary"
    ),
    SidebarNavItem(
        id = "debts",
        section = SidebarSection.FINANCE,
        destination = AppDestination.DEBTS,
        labelRes = R.string.nav_debts,
        selectedIcon = Icons.Filled.Handshake,
        unselectedIcon = Icons.Outlined.Handshake,
        testTag = "sidebar_debts"
    ),
    SidebarNavItem(
        id = "fixed_costs",
        section = SidebarSection.BASE,
        destination = AppDestination.FIXED_COSTS,
        labelRes = R.string.nav_fixed,
        selectedIcon = Icons.Filled.Savings,
        unselectedIcon = Icons.Outlined.Savings,
        testTag = "sidebar_fixed_costs"
    ),
    SidebarNavItem(
        id = "backup",
        section = SidebarSection.BASE,
        destination = AppDestination.SETTINGS,
        labelRes = R.string.nav_backup,
        selectedIcon = Icons.Filled.CloudUpload,
        unselectedIcon = Icons.Outlined.CloudUpload,
        testTag = "sidebar_backup",
        openBackupSection = true
    ),
    SidebarNavItem(
        id = "settings",
        section = SidebarSection.BASE,
        destination = AppDestination.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "sidebar_settings"
    )
)

@Composable
fun KasStabilDrawerSheet(
    currentDestination: AppDestination,
    backupShortcutActive: Boolean,
    safeBudgetToday: Long,
    dueDebtBadgeCount: Int,
    onSelectItem: (SidebarNavItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ledger = KasStabilThemeTokens.ledger
    val grouped = SidebarSection.entries.map { section ->
        section to SIDEBAR_NAV_ITEMS.filter { it.section == section }
    }

    ModalDrawerSheet(
        modifier = modifier.widthIn(max = 316.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            // Drawer Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.sidebar_safe_budget_summary,
                                CurrencyFormatter.formatRupiah(safeBudgetToday)
                            ),
                            style = MoneySmallStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = ledger.hairline, thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            grouped.forEachIndexed { sectionIndex, (section, items) ->
                if (sectionIndex > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(
                        color = ledger.hairline,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = stringResource(section.titleRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                )

                items.forEach { item ->
                    val selected = when {
                        item.openBackupSection ->
                            currentDestination == AppDestination.SETTINGS && backupShortcutActive
                        item.destination == AppDestination.SETTINGS ->
                            currentDestination == AppDestination.SETTINGS && !backupShortcutActive
                        else -> currentDestination == item.destination
                    }
                    val badgeCount = if (item.destination == AppDestination.DEBTS) dueDebtBadgeCount else 0
                    val badgeDesc = if (badgeCount > 0) {
                        stringResource(R.string.sidebar_due_badge_desc, badgeCount)
                    } else null

                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = stringResource(item.labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = selected,
                        onClick = { onSelectItem(item) },
                        icon = {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        badge = if (badgeCount > 0) {
                            {
                                Badge(
                                    containerColor = ledger.expense,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                    modifier = if (badgeDesc != null) {
                                        Modifier.semantics { contentDescription = badgeDesc }
                                    } else {
                                        Modifier
                                    }
                                ) {
                                    Text(
                                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        } else null,
                        shape = RoundedCornerShape(12.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .testTag(item.testTag)
                    )
                }
            }
        }
    }
}

@Composable
fun SidebarMenuButton(
    dueDebtBadgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ledger = KasStabilThemeTokens.ledger
    Box(modifier = modifier) {
        androidx.compose.material3.IconButton(
            onClick = onClick,
            modifier = Modifier.testTag("sidebar_menu_button")
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Rounded.Menu,
                contentDescription = stringResource(R.string.sidebar_open_menu),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
        }
        if (dueDebtBadgeCount > 0) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = ledger.expense,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(8.dp)
            ) {}
        }
    }
}
