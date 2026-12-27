package com.cihat.egitim.lottieanimation.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
fun AppDrawer(
    isLoggedIn: Boolean,
    onClose: () -> Unit,
    onProfile: () -> Unit,
    onAuth: () -> Unit,
    onSettings: () -> Unit,
    onCategories: () -> Unit,
    onRate: () -> Unit,
    onLogout: () -> Unit
) {
    ModalDrawerSheet {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Menü", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Kapat") }
        }
        Spacer(Modifier.height(8.dp))
        DrawerItem(Icons.Default.Folder, "Kategorilerim", onCategories)
        if (isLoggedIn) {
            DrawerItem(Icons.Default.Person, "Profilim", onProfile)
        } else {
            DrawerItem(Icons.AutoMirrored.Filled.Login, "Giriş yap veya kaydol", onAuth)
        }
        DrawerItem(Icons.Default.Settings, "Ayarlar", onSettings)
        DrawerItem(Icons.Default.ThumbUp, "Google Play'de oy ver", onRate)
        if (isLoggedIn) DrawerItem(Icons.AutoMirrored.Filled.Logout, "Çıkış yap", onLogout)
    }
}

@Composable
private fun DrawerItem(icon: ImageVector, text: String, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(text) },
        icon = { Icon(icon, contentDescription = null) },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}
