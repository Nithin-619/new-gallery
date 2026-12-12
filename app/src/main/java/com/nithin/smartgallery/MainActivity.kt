package com.nithin.smartgallery

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

private data class MediaEntry(val uri: Uri, val isVideo: Boolean, val date: Long, val name: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { SmartGalleryApp() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartGalleryApp() {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var permissionGranted by remember { mutableStateOf(hasMediaPermission(context)) }
    var media by remember { mutableStateOf(emptyList<MediaEntry>()) }
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    val permissions = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        permissionGranted = result.values.any { it } || hasMediaPermission(context)
        if (permissionGranted) media = loadMedia(context)
    }
    LaunchedEffect(Unit) { if (permissionGranted) media = loadMedia(context) }
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFB7C8FF), background = Color(0xFF101116), surface = Color(0xFF1B1C22))) {
        Scaffold(
            topBar = { TopAppBar(title = { Column { Text("Smart Gallery", fontWeight = FontWeight.Bold); Text("Your photos, organised privately", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, actions = { Text("⋮  ", fontSize = 22.sp) }) },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0; selectedVideo = null }, icon = { Icon(Icons.Default.PhotoLibrary, null) }, label = { Text("Photos") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1; selectedVideo = null }, icon = { Icon(Icons.Default.Face, null) }, label = { Text("People") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2; selectedVideo = null }, icon = { Icon(Icons.Default.Collections, null) }, label = { Text("Albums") })
                    NavigationBarItem(selected = tab == 3, onClick = { tab = 3; selectedVideo = null }, icon = { Icon(Icons.Default.Movie, null) }, label = { Text("Videos") })
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp)) {
                if (!permissionGranted) {
                    Spacer(Modifier.height(40.dp)); Text("Allow access to photos and videos", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Your media stays on this phone. Smart Gallery does not upload your photos.", modifier = Modifier.padding(vertical = 12.dp))
                    Button(onClick = { permissionLauncher.launch(permissions) }) { Text("Grant access") }
                } else if (selectedVideo != null) {
                    VideoPlayer(uri = selectedVideo!!, onClose = { selectedVideo = null })
                } else when (tab) {
                    0 -> MediaGrid(media.filter { !it.isVideo }, onVideo = { selectedVideo = it })
                    1 -> PeopleInfo(media.filter { !it.isVideo })
                    2 -> AlbumsInfo(media)
                    else -> MediaGrid(media.filter { it.isVideo }, onVideo = { selectedVideo = it })
                }
            }
        }
    }
}

@Composable
private fun MediaGrid(items: List<MediaEntry>, onVideo: (Uri) -> Unit) {
    Text(if (items.firstOrNull()?.isVideo == true) "Videos" else "Recent", fontSize = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 12.dp))
    if (items.isEmpty()) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No media found") }; return }
    LazyVerticalGrid(columns = GridCells.Fixed(3), contentPadding = PaddingValues(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items(items, key = { it.uri.toString() }) { item ->
            AsyncImage(model = item.uri, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(5.dp)).clickable { if (item.isVideo) onVideo(item.uri) })
        }
    }
}

@Composable
private fun PeopleInfo(images: List<MediaEntry>) {
    var scanned by remember { mutableIntStateOf(0) }
    var faces by remember { mutableIntStateOf(0) }
    var scanning by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val detector = remember { FaceDetection.getClient(FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE).build()) }
    DisposableEffect(Unit) { onDispose { detector.close() } }
    Column(Modifier.fillMaxSize()) {
        Text("People", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Text("Face scan runs on this device. Face detection finds faces; matching the same person across different photos requires a separate recognition model.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 10.dp))
        Button(enabled = !scanning && images.isNotEmpty(), onClick = {
            scanning = true; scanned = 0; faces = 0
            val sample = images.take(60)
            fun next(index: Int) {
                if (index >= sample.size) { scanning = false; return }
                try {
                    val image = InputImage.fromFilePath(context, sample[index].uri)
                    detector.process(image).addOnSuccessListener { found -> faces += found.size; scanned = index + 1; next(index + 1) }.addOnFailureListener { scanned = index + 1; next(index + 1) }
                } catch (_: Exception) { scanned = index + 1; next(index + 1) }
            }
            next(0)
        }) { Text(if (scanning) "Scanning…" else "Scan for faces") }
        if (scanning || scanned > 0) Text("Scanned $scanned / ${minOf(images.size, 60)} photos · $faces faces detected", modifier = Modifier.padding(top = 12.dp))
        Card(Modifier.fillMaxWidth().padding(top = 18.dp)) { Column(Modifier.padding(16.dp)) {
            Text("People albums — next stage", fontWeight = FontWeight.Bold)
            Text("The app foundation is ready for face embeddings, automatic same-person clustering, rename, merge and manual corrections. This starter build deliberately does not label different faces as the same person.", fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        } }
    }
}

@Composable
private fun AlbumsInfo(media: List<MediaEntry>) {
    val photos = media.count { !it.isVideo }; val videos = media.count { it.isVideo }
    Column(Modifier.fillMaxSize()) {
        Text("Albums", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 14.dp))
        AlbumRow("All photos", "$photos items", Icons.Default.PhotoLibrary)
        AlbumRow("All videos", "$videos items", Icons.Default.Movie)
        AlbumRow("Favourites", "Coming soon", Icons.Default.Favorite)
    }
}

@Composable
private fun AlbumRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, modifier = Modifier.size(34.dp).padding(4.dp)); Column(Modifier.padding(start = 12.dp)) { Text(title, fontWeight = FontWeight.SemiBold); Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
    }
}

@Composable
private fun VideoPlayer(uri: Uri, onClose: () -> Unit) {
    val context = LocalContext.current
    val player = remember(uri) { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(uri)); prepare(); playWhenReady = true } }
    DisposableEffect(player) { onDispose { player.release() } }
    Column(Modifier.fillMaxSize()) {
        Text("‹  Back", modifier = Modifier.clickable { onClose() }.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.primary)
        AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player = player } }, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
    }
}

private fun hasMediaPermission(context: android.content.Context): Boolean {
    return if (Build.VERSION.SDK_INT >= 33) ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    else ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}

private fun loadMedia(context: android.content.Context): List<MediaEntry> {
    val resolver = context.contentResolver
    val result = mutableListOf<MediaEntry>()
    fun read(collection: Uri, isVideo: Boolean) {
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.DISPLAY_NAME)
        val sort = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        val cursor: Cursor? = try { resolver.query(collection, projection, null, null, sort) } catch (_: SecurityException) { null }
        cursor?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID); val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED); val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            while (c.moveToNext()) { val id = c.getLong(idCol); result += MediaEntry(ContentUris.withAppendedId(collection, id), isVideo, c.getLong(dateCol), c.getString(nameCol) ?: "") }
        }
    }
    read(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false); read(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
    return result.sortedByDescending { it.date }
}
