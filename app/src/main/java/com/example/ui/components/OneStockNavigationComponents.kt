package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.ui.draw.scale
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.share.ShareListingHelper
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.theme.OneStockThemeMode
import com.example.ui.viewmodel.ProfitSummary

@Composable
fun OneStockTopBar(
    userEmail: String?,
    userDisplayName: String?,
    isLocalMode: Boolean,
    isCollaboratorMode: Boolean,
    activeWorkspaceLabel: String,
    pendingInvitesCount: Int,
    pendingShipmentsCount: Int = 0,
    newWebOrdersCount: Int = 0,
    onOpenPendingShipments: () -> Unit = {},
    onOpenWebOrders: () -> Unit = {},
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ext.topBarSurface)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                OneStockLogoMark(modifier = Modifier.size(28.dp))
                OneStockWordmark()
                if (isCollaboratorMode) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.successContainer,
                        border = BorderStroke(0.75.dp, ext.success.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = activeWorkspaceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.onSuccessContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            val bothPillsVisible = !isCollaboratorMode && newWebOrdersCount > 0 && pendingShipmentsCount > 0
            val pillHorizontalPadding = if (bothPillsVisible) 7.dp else 10.dp
            val pillGap = if (bothPillsVisible) 3.dp else 5.dp
            val pillSpacer = if (bothPillsVisible) 2.dp else 4.dp

            if (newWebOrdersCount > 0 && !isCollaboratorMode) {
                val webBadgeText = if (newWebOrdersCount > 99) "99+" else newWebOrdersCount.toString()
                Surface(
                    onClick = onOpenWebOrders,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .semantics {
                            contentDescription = "$newWebOrdersCount pedidos web nuevos"
                        }
                        .testTag("topbar_web_orders_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = pillHorizontalPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(pillGap)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ShoppingBag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = webBadgeText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(pillSpacer))
            }

            if (pendingShipmentsCount > 0 && !isCollaboratorMode) {
                val shipBadgeText = if (pendingShipmentsCount > 99) "99+" else pendingShipmentsCount.toString()
                Surface(
                    onClick = onOpenPendingShipments,
                    shape = RoundedCornerShape(999.dp),
                    color = ext.warningContainer,
                    border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .semantics {
                            contentDescription = "$pendingShipmentsCount pedidos por enviar"
                        }
                        .testTag("topbar_pending_shipments_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = pillHorizontalPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(pillGap)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = ext.warning,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = shipBadgeText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            color = ext.onWarningContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(pillSpacer))
            }

            BadgedBox(
                badge = {
                    if (pendingInvitesCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ) {
                            Text(pendingInvitesCount.toString())
                        }
                    }
                }
            ) {
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier
                        .semantics { contentDescription = "Abrir menú" }
                        .testTag("account_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Abrir menú",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
fun OneStockBottomBar(
    isCatalogSelected: Boolean,
    isSalesSelected: Boolean,
    showSalesAction: Boolean,
    onSelectCatalog: () -> Unit,
    onAddClick: () -> Unit,
    onCreateSaleClick: () -> Unit,
    onCreateSaleLongPress: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ext.topBarSurface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            // Left: Inventario
            BottomBarNavTab(
                label = "Inventario",
                icon = if (isCatalogSelected) Icons.Rounded.Inventory2 else Icons.Outlined.Inventory2,
                selected = isCatalogSelected,
                onClick = onSelectCatalog,
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_catalog")
            )

            // Center: Elevated + Agregar button with ripple, tonal shadow & press scale
            val addHaptic = LocalHapticFeedback.current
            val addInteraction = remember { MutableInteractionSource() }
            val isAddPressed by addInteraction.collectIsPressedAsState()
            val addScale by animateFloatAsState(
                targetValue = if (isAddPressed) 0.92f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
                label = "add_fab_scale"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("catalog_main_fab")
            ) {
                Surface(
                    onClick = {
                        addHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddClick()
                    },
                    interactionSource = addInteraction,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 6.dp,
                    border = BorderStroke(3.dp, ext.topBarSurface),
                    modifier = Modifier
                        .offset(y = (-14).dp)
                        .scale(addScale)
                        .size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Agregar repuesto",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Text(
                    text = "Agregar",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier.offset(y = (-12).dp)
                )
            }

            // Right: Vender (tap for quick sale, long-press to pick multiple)
            if (showSalesAction) {
                BottomBarNavTab(
                    label = "Vender",
                    icon = if (isSalesSelected) Icons.Rounded.PointOfSale else Icons.Outlined.PointOfSale,
                    selected = isSalesSelected,
                    onClick = onCreateSaleClick,
                    onLongClick = onCreateSaleLongPress,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_sales")
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomBarNavTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    )
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                    else Color.Transparent
                )
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OneStockMenuDrawerOverlay(
    visible: Boolean,
    isLocalMode: Boolean,
    userEmail: String?,
    userDisplayName: String?,
    isCollaboratorMode: Boolean,
    activeWorkspaceLabel: String,
    pendingInvitesCount: Int,
    pendingShipmentsCount: Int = 0,
    newWebOrdersCount: Int = 0,
    livePortalEnabled: Boolean = false,
    hasSavedLocation: Boolean = false,
    onDismiss: () -> Unit,
    onOpenStatsTab: () -> Unit,
    onOpenSalesHistory: () -> Unit,
    onOpenPortableCatalog: () -> Unit,
    onOpenLocationShare: () -> Unit = {},
    onOpenCollaborators: () -> Unit,
    onSwitchToOwnCatalog: () -> Unit,
    onCreateQuotation: () -> Unit,
    onCreateDeliveryNote: () -> Unit,
    onOpenDocumentsHistory: () -> Unit = {},
    onOpenPendingShipments: () -> Unit = {},
    onOpenWebOrders: () -> Unit = {},
    onOpenCustomers: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onConnectGoogleClick: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val ext = LocalOneStockColors.current
    var showCreateDocOptions by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (!visible) showCreateDocOptions = false
    }
    val initialText = remember(userDisplayName, userEmail, isLocalMode) {
        if (isLocalMode) null
        else (userDisplayName?.trim()?.firstOrNull() ?: userEmail?.trim()?.firstOrNull())
            ?.uppercaseChar()?.toString() ?: "G"
    }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
            initialOffsetX = { it }
        ) + fadeIn(),
        exit = slideOutHorizontally(
            animationSpec = spring(dampingRatio = 0.92f, stiffness = 480f),
            targetOffsetX = { it }
        ) + fadeOut()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                color = ext.topBarSurface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .width(296.dp)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OneStockLogoMark(modifier = Modifier.size(24.dp))
                            OneStockWordmark()
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar menú",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isCollaboratorMode) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.successContainer,
                                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Colaborador: $activeWorkspaceLabel",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ext.onSuccessContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onSwitchToOwnCatalog()
                                        },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("Volver a mi inventario")
                                    }
                                }
                            }
                        }

                        if (!isCollaboratorMode) {
                            DrawerSectionHeader("Operaciones")

                            DrawerNavItem(
                                icon = Icons.Outlined.ShoppingBag,
                                iconTint = if (newWebOrdersCount > 0) {
                                    ext.warning
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                label = "Pedidos web",
                                badgeText = newWebOrdersCount.takeIf { it > 0 }?.toString(),
                                badgeContainerColor = ext.warningContainer,
                                badgeContentColor = ext.onWarningContainer,
                                onClick = {
                                    onDismiss()
                                    onOpenWebOrders()
                                },
                                modifier = Modifier.testTag("menu_web_orders_item")
                            )

                            DrawerNavItem(
                                icon = Icons.Outlined.LocalShipping,
                                iconTint = if (pendingShipmentsCount > 0) {
                                    ext.warning
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                label = "Pedidos por enviar",
                                badgeText = pendingShipmentsCount.takeIf { it > 0 }?.toString(),
                                badgeContainerColor = ext.warningContainer,
                                badgeContentColor = ext.onWarningContainer,
                                onClick = {
                                    onDismiss()
                                    onOpenPendingShipments()
                                },
                                modifier = Modifier.testTag("menu_pending_shipments_item")
                            )

                            DrawerNavItem(
                                icon = Icons.Outlined.CheckCircleOutline,
                                iconTint = ext.success,
                                label = "Ventas concretadas",
                                onClick = {
                                    onDismiss()
                                    onOpenSalesHistory()
                                },
                                modifier = Modifier.testTag("menu_sales_item")
                            )

                            DrawerNavItem(
                                icon = Icons.Outlined.Contacts,
                                iconTint = MaterialTheme.colorScheme.primary,
                                label = "Clientes",
                                onClick = {
                                    onDismiss()
                                    onOpenCustomers()
                                },
                                modifier = Modifier.testTag("menu_customers_item")
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }

                        DrawerSectionHeader("Negocio")

                        if (!isCollaboratorMode) {
                            DrawerNavItem(
                                icon = Icons.Outlined.BarChart,
                                iconTint = MaterialTheme.colorScheme.primary,
                                label = "Estadísticas",
                                onClick = {
                                    onDismiss()
                                    onOpenStatsTab()
                                },
                                modifier = Modifier.testTag("menu_stats_item")
                            )
                        }

                        DrawerNavItem(
                            icon = Icons.Outlined.Description,
                            iconTint = MaterialTheme.colorScheme.primary,
                            label = "Documentos",
                            trailingIcon = if (showCreateDocOptions) {
                                Icons.Rounded.ExpandLess
                            } else {
                                Icons.Rounded.ExpandMore
                            },
                            onClick = { showCreateDocOptions = !showCreateDocOptions },
                            modifier = Modifier.testTag("menu_create_item")
                        )

                        AnimatedVisibility(
                            visible = showCreateDocOptions,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            showCreateDocOptions = false
                                            onDismiss()
                                            onCreateQuotation()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 64.dp)
                                            .testTag("menu_create_quotation_button")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Description,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Crear cotización",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = {
                                            showCreateDocOptions = false
                                            onDismiss()
                                            onCreateDeliveryNote()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 64.dp)
                                            .testTag("menu_create_delivery_note_button")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Receipt,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Crear nota de entrega",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (!isCollaboratorMode) {
                                    Surface(
                                        onClick = {
                                            showCreateDocOptions = false
                                            onDismiss()
                                            onOpenDocumentsHistory()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = ext.surfaceInput,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("menu_documents_history_button")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.FolderOpen,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Historial de documentos",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        DrawerNavItem(
                            icon = Icons.Outlined.Language,
                            iconTint = MaterialTheme.colorScheme.primary,
                            label = "Catálogo web",
                            badgeText = if (!isCollaboratorMode) {
                                if (livePortalEnabled) "En vivo" else "Apagado"
                            } else null,
                            badgeContainerColor = if (livePortalEnabled) {
                                ext.successContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            badgeContentColor = if (livePortalEnabled) {
                                ext.onSuccessContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            onClick = {
                                onDismiss()
                                onOpenPortableCatalog()
                            },
                            modifier = Modifier.testTag("portable_catalog_menu_item")
                        )

                        DrawerNavItem(
                            icon = Icons.Outlined.LocationOn,
                            iconTint = if (hasSavedLocation) ext.success else MaterialTheme.colorScheme.primary,
                            label = "Ubicación GPS",
                            badgeText = if (hasSavedLocation) "Guardada" else null,
                            badgeContainerColor = ext.successContainer,
                            badgeContentColor = ext.onSuccessContainer,
                            onClick = {
                                onDismiss()
                                onOpenLocationShare()
                            },
                            modifier = Modifier.testTag("menu_location_item")
                        )

                        DrawerNavItem(
                            icon = Icons.Outlined.Group,
                            iconTint = MaterialTheme.colorScheme.primary,
                            label = if (pendingInvitesCount > 0) "Equipo ($pendingInvitesCount)" else "Equipo",
                            onClick = {
                                onDismiss()
                                onOpenCollaborators()
                            },
                            modifier = Modifier.testTag("collaborators_menu_item")
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        DrawerSectionHeader("Cuenta y ajustes")

                        DrawerNavItem(
                            icon = Icons.Outlined.Settings,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "Ajustes",
                            onClick = {
                                onDismiss()
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("settings_menu_item")
                        )

                        if (isLocalMode) {
                            DrawerNavItem(
                                icon = Icons.AutoMirrored.Rounded.Login,
                                iconTint = MaterialTheme.colorScheme.primary,
                                label = "Conectar cuenta Google",
                                onClick = {
                                    onDismiss()
                                    onConnectGoogleClick()
                                },
                                modifier = Modifier.testTag("connect_google_menu_item")
                            )
                        } else {
                            DrawerNavItem(
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                iconTint = MaterialTheme.colorScheme.error,
                                label = "Cerrar sesión",
                                onClick = {
                                    onDismiss()
                                    onSignOutClick()
                                },
                                modifier = Modifier.testTag("sign_out_menu_item")
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    // Google email pinned last at the bottom
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.surfaceInput,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_google_email_footer")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (initialText != null) {
                                        Text(
                                            text = initialText,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = if (isLocalMode) "Modo local" else "Cuenta Google",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (isLocalMode) "Sin correo conectado" else (userEmail ?: "Cuenta Google"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneStockSettingsSheet(
    themeMode: OneStockThemeMode,
    maskedGeminiKey: String?,
    businessSubtitle: String? = null,
    onOpenBusinessProfile: (() -> Unit)? = null,
    onThemeModeChange: (OneStockThemeMode) -> Unit,
    onOpenGeminiKeySetup: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.topBarSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Ajustes",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar ajustes"
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.surfaceInput,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tema de la app",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(ext.topBarSurface)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OneStockThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            Surface(
                                onClick = { onThemeModeChange(mode) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("theme_mode_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (onOpenBusinessProfile != null) {
                Surface(
                    onClick = {
                        onDismiss()
                        onOpenBusinessProfile()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceInput,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("business_profile_menu_item")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Datos de la empresa",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = businessSubtitle ?: "Nombre, RIF, logo y comisión ML",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = {
                    onDismiss()
                    onOpenGeminiKeySetup()
                },
                shape = RoundedCornerShape(14.dp),
                color = ext.surfaceInput,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gemini_key_menu_item")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = null,
                        tint = if (maskedGeminiKey != null) ext.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clave Gemini",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = maskedGeminiKey ?: "Usando configuración por defecto",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DrawerSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun DrawerNavItem(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    badgeText: String? = null,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeContainerColor,
                    contentColor = badgeContentColor
                ) {
                    Text(
                        text = badgeText,
                        style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeContentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickStockAdjustSheet(
    product: Product,
    showSellButton: Boolean,
    onApplyDelta: (Long) -> Unit,
    onRegisterSale: () -> Unit,
    onOpenDetail: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var deltaText by remember(product.id) { mutableStateOf("1") }
    val parsedDelta = deltaText.toLongOrNull() ?: 0L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.topBarSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val skuLine = listOfNotNull(
                        product.sku.takeIf { it.isNotBlank() },
                        product.warehouseLocation.takeIf { it.isNotBlank() },
                        product.vehicleCompatibility.takeIf { it.isNotBlank() }
                    ).joinToString(" · ").ifBlank { "Repuesto" }
                    Text(
                        text = skuLine,
                        style = OneStockMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = product.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ext.surfaceInput),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.surfaceInput,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Stock actual",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${product.stock} uds",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { deltaText = (parsedDelta - 1L).toString() },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Restar uno")
                }

                OutlinedTextField(
                    value = deltaText,
                    onValueChange = { raw ->
                        if (raw.isEmpty() || raw == "-" || raw.toLongOrNull() != null) {
                            deltaText = raw
                        }
                    },
                    singleLine = true,
                    textStyle = OneStockMonoMedium.copy(textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(8.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )

                OutlinedButton(
                    onClick = { deltaText = (parsedDelta + 1L).toString() },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Sumar uno")
                }
            }

            Button(
                onClick = {
                    if (parsedDelta != 0L) {
                        onApplyDelta(parsedDelta)
                    }
                    onDismiss()
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Aplicar ajuste",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenDetail()
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Ver ficha")
                }
                if (showSellButton) {
                    Button(
                        onClick = {
                            onDismiss()
                            onRegisterSale()
                        },
                        enabled = product.stock > 0L,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.success,
                            contentColor = ext.onSuccess
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("card_sell_${product.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PointOfSale,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Vender")
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QuickSalePickerSheet(
    availableProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    todaySummary: ProfitSummary,
    startInMultiSelect: Boolean = false,
    onSelectProductForSale: (Product) -> Unit,
    onSelectMultipleForSale: (List<Pair<Product, Int>>) -> Unit = {},
    onOpenSalesStats: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var multiSelectMode by remember(startInMultiSelect) { mutableStateOf(startInMultiSelect) }
    var selectedQuantities by remember(startInMultiSelect) { mutableStateOf<Map<String, Int>>(emptyMap()) }

    val filtered = remember(availableProducts, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) availableProducts
        else availableProducts.filter {
            it.title.lowercase().contains(q) ||
                it.sku.lowercase().contains(q) ||
                it.warehouseLocation.lowercase().contains(q) ||
                it.vehicleCompatibility.lowercase().contains(q)
        }
    }

    val selectedEntries = remember(selectedQuantities, availableProducts) {
        val byId = availableProducts.associateBy { it.id }
        selectedQuantities.entries.mapNotNull { (id, qty) ->
            val p = byId[id]
            if (p != null && p.stock > 0L) p to qty.coerceIn(1, p.stock.toInt()) else null
        }
    }
    val selectedTotalUsd = selectedEntries.sumOf { (p, qty) -> p.salePriceUsd * qty }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.topBarSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (multiSelectMode) "Vender (varios)" else "Vender",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (multiSelectMode) {
                            "Toca artículos o la cajita para añadir"
                        } else {
                            "Toca la cajita o mantén pulsado para elegir varios"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (multiSelectMode) {
                    TextButton(
                        onClick = {
                            multiSelectMode = false
                            selectedQuantities = emptyMap()
                        }
                    ) {
                        Text("Cancelar varios")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenSalesStats()
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ganancias",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (!multiSelectMode) {
                Surface(
                    onClick = {
                        onDismiss()
                        onOpenSalesStats()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = ext.successContainer,
                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hoy (${todaySummary.salesCount} ventas)",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.onSuccessContainer
                        )
                        Text(
                            text = ShareListingHelper.formatSignedUsd(todaySummary.totalProfitUsd),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = ext.onSuccessContainer
                        )
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar repuesto o SKU...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar") },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                colors = studioOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay repuestos disponibles para vender.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (multiSelectMode) 300.dp else 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { product ->
                        val localThumb = localPhotosByProduct[product.id]?.firstOrNull()?.imageBase64
                        val qtyInCart = selectedQuantities[product.id] ?: 0
                        val inCart = qtyInCart > 0
                        val maxQty = product.stock.toInt().coerceAtLeast(1)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (inCart) ext.successContainer.copy(alpha = 0.55f) else ext.cardSurface,
                            border = BorderStroke(
                                width = if (inCart) 1.5.dp else 1.dp,
                                color = if (inCart) ext.success else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (multiSelectMode) {
                                            selectedQuantities = if (inCart) {
                                                selectedQuantities - product.id
                                            } else {
                                                selectedQuantities + (product.id to 1)
                                            }
                                        } else {
                                            onDismiss()
                                            onSelectProductForSale(product)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        multiSelectMode = true
                                        selectedQuantities = if (inCart) {
                                            selectedQuantities
                                        } else {
                                            selectedQuantities + (product.id to 1)
                                        }
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProductThumbnailImage(
                                    remoteUrl = product.photoUrls.firstOrNull(),
                                    localBase64 = localThumb,
                                    contentDescription = product.title,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    targetSizePx = 160
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val isLowStock = product.stock <= product.lowStockThreshold
                                    Text(
                                        text = buildString {
                                            append("${product.stock} uds")
                                            if (isLowStock) append(if (product.stock == 1L) " · Última" else " · Stock bajo")
                                            append(" · ${ShareListingHelper.formatUsd(product.salePriceUsd)}")
                                        },
                                        style = OneStockMonoSmall,
                                        color = if (isLowStock) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // Cash-register box button: tapping or holding activates/adds to multi-select
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (inCart) ext.success else ext.successContainer
                                        )
                                        .border(
                                            1.dp,
                                            if (inCart) ext.success else ext.success.copy(alpha = 0.45f),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                multiSelectMode = true
                                                val next = (qtyInCart + 1).coerceAtMost(maxQty)
                                                selectedQuantities = selectedQuantities + (product.id to next)
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                multiSelectMode = true
                                                val next = (qtyInCart + 1).coerceAtMost(maxQty)
                                                selectedQuantities = selectedQuantities + (product.id to next)
                                            }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("quick_sale_box_${product.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PointOfSale,
                                            contentDescription = "Añadir a venta múltiple",
                                            tint = if (inCart) ext.onSuccess else ext.onSuccessContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        if (inCart) {
                                            Text(
                                                text = "${qtyInCart}x",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = InstrumentSansFontFamily,
                                                    fontFeatureSettings = "tnum",
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = ext.onSuccess
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (multiSelectMode && selectedEntries.isNotEmpty()) {
                val totalUnits = selectedEntries.sumOf { it.second }
                Button(
                    onClick = {
                        onDismiss()
                        onSelectMultipleForSale(selectedEntries)
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.success,
                        contentColor = ext.onSuccess
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("quick_sale_continue_multi_button")
                ) {
                    Icon(Icons.Rounded.PointOfSale, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Registrar (${selectedEntries.size} art. · $totalUnits uds · ${ShareListingHelper.formatUsd(selectedTotalUsd)})",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
