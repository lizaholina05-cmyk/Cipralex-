package app.octocon.app.ui.compose.components.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Button
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.octocon.app.ui.model.main.MainAppComponent
import app.octocon.app.utils.compose
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.arkivanov.decompose.router.stack.ChildStack
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.back
import octoconapp.shared.generated.resources.cipracon_name
import octoconapp.shared.generated.resources.home
import octoconapp.shared.generated.resources.profile
import octoconapp.shared.generated.resources.settings
import octoconapp.shared.generated.resources.cipracon_drawer_logo
import org.jetbrains.compose.resources.painterResource

@Composable
fun NavigationItem(
  isSelected: Boolean,
  navigate: () -> Unit,
  label: String,
  icon: ImageVector,
  toggleDrawer: ((Boolean) -> Unit)?,
  navigateAfterClose: (((() -> Unit) -> Unit))? = null
) {
  NavigationDrawerItem(
    selected = isSelected,
    onClick = {
      if (toggleDrawer != null && navigateAfterClose != null) {
        navigateAfterClose(navigate)
      } else {
        navigate()
        toggleDrawer?.invoke(false)
      }
    },
    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
    label = { Text(label) },
    icon = { Icon(imageVector = icon, contentDescription = label) }
  )
}

@Composable
fun OctoconFixedNavigationDrawer(
  component: MainAppComponent,
  content: @Composable () -> Unit
) {
  val stack by component.stack.subscribeAsState()
  PermanentNavigationDrawer(
    drawerContent = {
      PermanentDrawerSheet(modifier = Modifier.fillMaxHeight()) {
        CommonNavigationDrawer(component, stack, null) {
          NavigationItem(
            stack.active.instance is MainAppComponent.Child.HomeTabsChild,
            component::navigateToHomeTabs,
            Res.string.home.compose,
            Icons.Rounded.Home,
            null
          )
        }
      }
    },
    content = content
  )
}

@Composable
fun OctoconModalNavigationDrawer(
  drawerState: DrawerState,
  toggleDrawer: (Boolean) -> Unit,
  component: MainAppComponent,
  gesturesEnabled: Boolean = true,
  content: @Composable () -> Unit
) {
  val stack by component.stack.subscribeAsState()
  ModalNavigationDrawer(
    drawerContent = {
      ModalDrawerSheet(
        drawerState = drawerState,
        modifier = Modifier.padding(end = 32.dp)
      ) {
        CommonNavigationDrawer(component, stack, toggleDrawer) {
          NavigationItem(
            stack.active.instance is MainAppComponent.Child.HomeTabsChild,
            { component.navigateToHomeTabs() },
            Res.string.home.compose,
            Icons.Rounded.Home,
            toggleDrawer,
            component::closeDrawerAndNavigate
          )
        }
      }
    },
    drawerState = drawerState,
    gesturesEnabled = gesturesEnabled,
    content = content
  )
}

@Composable
fun ColumnScope.CommonNavigationDrawer(
  component: MainAppComponent,
  stack: ChildStack<*, MainAppComponent.Child>,
  toggleDrawer: ((Boolean) -> Unit)?,
  homeContents: @Composable () -> Unit
) {
  CommonNavigationDrawer(
    component = component,
    stack = stack,
    toggleDrawer = toggleDrawer,
    homeContents = homeContents,
    modifier = Modifier.weight(1.0f)
  )
}

@Composable
fun CommonNavigationDrawer(
  component: MainAppComponent,
  stack: ChildStack<*, MainAppComponent.Child>,
  toggleDrawer: ((Boolean) -> Unit)?,
  modifier: Modifier,
  homeContents: @Composable () -> Unit
) {
  val uriHandler = LocalUriHandler.current
  Column(modifier = modifier) {
    Column(
      modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
    ) {
      Spacer(Modifier.height(24.dp))
      Row(
        modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp)
      ) {
        Image(
          painter = painterResource(Res.drawable.cipracon_drawer_logo),
          contentDescription = null,
          modifier = Modifier.size(80.dp)
        )
        Text(Res.string.cipracon_name.compose, style = MaterialTheme.typography.headlineLarge)
        if (toggleDrawer != null) {
          Spacer(Modifier.weight(1f))
          IconButton(onClick = { toggleDrawer(false) }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = Res.string.back.compose)
          }
        }
      }
      Spacer(Modifier.height(24.dp))
      homeContents()
      Spacer(Modifier.height(12.dp))
      androidx.compose.material3.HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
      Spacer(Modifier.height(12.dp))
      NavigationItem(
        stack.active.instance is MainAppComponent.Child.ProfileChild,
        { component.navigateToProfile() },
        Res.string.profile.compose,
        Icons.Rounded.Person,
        toggleDrawer,
        if (toggleDrawer != null) component::closeDrawerAndNavigate else null
      )
      NavigationItem(
        stack.active.instance is MainAppComponent.Child.SettingsChild,
        { component.navigateToSettings() },
        Res.string.settings.compose,
        Icons.Rounded.Settings,
        toggleDrawer,
        if (toggleDrawer != null) component::closeDrawerAndNavigate else null
      )
      Spacer(Modifier.height(16.dp))
    }
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Button(
        onClick = { uriHandler.openUri("https://t.me/anonaskbot?start=pjw8xjo") },
        modifier = Modifier.fillMaxWidth(0.84f),
        shape = RoundedCornerShape(50)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Start,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Анонимные доносы")
        }
      }
      Button(
        onClick = { uriHandler.openUri("https://github.com/CupsOhJoe") },
        modifier = Modifier.fillMaxWidth(0.84f),
        shape = RoundedCornerShape(50)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Start,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Об авторе Octocon")
        }
      }
    }
  }
}
