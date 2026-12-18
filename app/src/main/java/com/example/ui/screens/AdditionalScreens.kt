package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.default.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.viewmodel.VaultViewModel

fun categoryColor(category: String): Color {
    return when (category.lowercase()) {
        "images", "image", "photo" -> Color(0xFF4CAF50)
        "documents", "document", "pdf" -> Color(0xFF2196F3)
        "videos", "video", "media" -> Color(0xFFFF9800)
        "audio", "music" -> Color(0xFFE91E63)
        "archives", "zip" -> Color(0xFF9C27B0)
        else -> Color(0xFF607D8B)
    }
}

fun categoryIcon(category: String): ImageVector {
    return when (category.lowercase()) {
        "images", "image", "photo" -> Icons.Default.Image
        "documents", "document", "pdf" -> Icons.Default.Description
        "videos", "video", "media" -> Icons.Default.Movie
        "audio", "music" -> Icons.Default.MusicNote
        "archives", "zip" -> Icons.Default.FolderZip
        else -> Icons.Default.InsertDriveFile
    }
}

fun folderAccentColor(index: Int): Color {
    val colors = listOf(
        Color(0xFF00E5FF),
        Color(0xFF00C853),
        Color(0xFFFFAB00),
        Color(0xFFAB47BC),
        Color(0xFF29B6F6),
        Color(0xFFFF5252)
    )
    return colors[index % colors.size]
}

@Composable
fun ExplorerScreen(viewModel: VaultViewModel, onFileClicked: (String) -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Local Explorer & Folders", style = MaterialTheme.colorScheme.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = "",
                onValueChange = {},
                label = { Text("Search local storage...") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item {
                    ListItem(
                        headlineContent = { Text("Camera Folders") },
                        leadingContent = { Icon(Icons.Default.Folder, contentDescription = null) },
                        trailingContent = { Text("42 items") }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Documents") },
                        leadingContent = { Icon(Icons.Default.Folder, contentDescription = null) },
                        trailingContent = { Text("15 items") }
                    )
                }
            }
        }
    }
}

@Composable
fun FileViewerScreen(fileId: String, viewModel: VaultViewModel, onBack: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
                Text("File Viewer: $fileId", style = MaterialTheme.colorScheme.titleLarge)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(96.dp))
            }
        }
    }
}

@Composable
fun FormatConversionUtilityScreen(viewModel: VaultViewModel) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Format Conversion & Compression", style = MaterialTheme.colorScheme.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { /* convert */ }, modifier = Modifier.fillMaxWidth()) {
                Text("Convert Images to PDF / Compress")
            }
        }
    }
}

@Composable
fun GalleryScreen(viewModel: VaultViewModel) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Vault Media Gallery", style = MaterialTheme.colorScheme.headlineMedium)
        }
    }
}

@Composable
fun OfflineCacheManagerScreen(viewModel: VaultViewModel) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Offline Cache & Pinned Files", style = MaterialTheme.colorScheme.headlineMedium)
        }
    }
}

@Composable
fun ScannerStudioScreen(viewModel: VaultViewModel) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Document Scanner Studio", style = MaterialTheme.colorScheme.headlineMedium)
        }
    }
}

@Composable
fun ToolsHubScreen(viewModel: VaultViewModel, onNavigate: (String) -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Tools & Utilities Hub", style = MaterialTheme.colorScheme.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { onNavigate("format_converter") }, modifier = Modifier.fillMaxWidth()) {
                Text("Format Conversion Tool")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = { onNavigate("cloud_trash_bin") }, modifier = Modifier.fillMaxWidth()) {
                Text("Cloud Trash Bin")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = { onNavigate("cache_manager") }, modifier = Modifier.fillMaxWidth()) {
                Text("Offline Cache Manager")
            }
        }
    }
}
