package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.octocon.app.utils.compose
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.chats
import octoconapp.shared.generated.resources.local_chat_coming_soon

@Composable
fun ChatsScreen() {
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(Res.string.chats.compose, style = MaterialTheme.typography.headlineSmall)
    Text(
      Res.string.local_chat_coming_soon.compose,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}
